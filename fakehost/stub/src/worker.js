'use strict';
// The process behind one background job: it plays scenario turns, serves `claude attach` terminals over a Unix socket, and
// ends on SIGTERM (`claude stop`), on its lifetime cap, or never on a client disconnect (a job outlives its viewers).
// Nothing it starts outlives it: running hooks are killed with their process group, timers are cleared, the socket is removed.
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { cleanName } = require('../../../conformance/reference/model');
const { createDialogs } = require('./dialogs');
const { createEngine } = require('./engine');
const { createSource } = require('./determinism');
const { createHooks, loadHookConfig } = require('./hooks');
const ipc = require('./ipc');
const { logPathOf, socketEndpointOf } = require('./paths');
const { buildPayload } = require('./payloads');
const { chooseScenarioName, loadScenario } = require('./scenario');
const { spawnWorker } = require('./spawn');
const { createStore, shortIdOf } = require('./store');
const { createTranscript, transcriptPath } = require('./transcript');
const { isFolderTrusted } = require('./trust');

const MAX_LOG_BYTES = 256 * 1024;
const MAX_PROMPT_BYTES = 1024 * 1024;
const RECENT_LINES = 200;
const SESSION_END_TIMEOUT_S = 1.5;
const COMPACT_PRE_TOKENS = 120_000;
const COMPACT_POST_TOKENS = 8_000;
const COMPACT_DURATION_MS = 1000;
const MAX_PATH_CHARS = 4096;
const ANSI_LINE_START = '\x1b[1G\x1b[2K';

class Stopped extends Error {}

/** A queue of prompts with one waiting consumer; `close()` rejects the waiting and every later `next()`. */
function createInbox() {
  const queue = [];
  let waiting = null;
  let closed = false;
  return {
    push(text) {
      if (closed) return;
      if (waiting) {
        const { resolve } = waiting;
        waiting = null;
        resolve(text);
      } else queue.push(text);
    },
    next() {
      if (queue.length) return Promise.resolve(queue.shift());
      if (closed) return Promise.reject(new Stopped('stopped'));
      return new Promise((resolve, reject) => {
        waiting = { resolve, reject };
      });
    },
    close() {
      closed = true;
      if (waiting) waiting.reject(new Stopped('stopped'));
      waiting = null;
    },
  };
}

const appendJsonl = (file, record) => fs.appendFileSync(file, `${JSON.stringify(record)}\n`);

/** Runs job `id` until it stops. Resolves when everything it started has ended. */
async function runWorker(config, id, env = process.env) {
  const store = createStore(config.sessionsDir);
  const initial = store.get(id);
  if (!initial) throw new Error(`no job record for ${id}`);
  const source = createSource(config.seed === undefined ? undefined : `${config.seed}:${id}`);
  const abort = new AbortController();
  const inbox = createInbox();
  const clients = new Set();
  const recent = [];
  let logBytes = 0;
  let stopping = null;
  let session = initial;
  let transcript = createTranscript({ file: transcriptPath(config.configDir, session.cwd, session.sessionId), sessionId: session.sessionId, cwd: session.cwd, version: config.version, source });
  fs.mkdirSync(config.stateDir, { recursive: true });
  fs.mkdirSync(path.dirname(logPathOf(config, id)), { recursive: true });

  const { entries, skipped } = loadHookConfig(config.configDir, session.cwd, { projectTrusted: isFolderTrusted(config, session) });
  if (skipped) appendJsonl(config.hookLog, { at: new Date().toISOString(), job: id, skippedProjectHooks: skipped, reason: 'folder not trusted', cwd: session.cwd });
  const hooks = createHooks({
    entries,
    cwd: session.cwd,
    env: { ...env, CLAUDE_PROJECT_DIR: session.cwd },
    log: (line) => appendJsonl(config.hookLog, { at: new Date().toISOString(), job: id, ...line }),
  });

  const broadcast = (message) => clients.forEach((c) => c.send(message));
  const setRecord = (change) => {
    session = store.update(id, (r) => ({ ...r, ...change(r) }));
    return session;
  };

  function setState(state, waitingFor) {
    setRecord(() => ({ state, waitingFor }));
    broadcast({ t: 'state', state, waitingFor: waitingFor || null });
  }

  function emit(text) {
    recent.push(text);
    if (recent.length > RECENT_LINES) recent.shift();
    const line = `${ANSI_LINE_START}${text.replaceAll('\n', '\r\n')}\r\n`;
    if (logBytes + line.length <= MAX_LOG_BYTES) {
      fs.appendFileSync(logPathOf(config, id), line);
      logBytes += line.length;
    }
    broadcast({ t: 'output', text });
  }

  const dialogs = createDialogs({ timeoutMs: config.dialogTimeoutMs, newId: () => source.uuid(), onChange: (dialog) => broadcast({ t: 'dialog', dialog }) });
  const sleep = (ms) => new Promise((resolve, reject) => {
    if (abort.signal.aborted) return reject(new Stopped('stopped'));
    const timer = setTimeout(() => {
      abort.signal.removeEventListener('abort', onAbort);
      resolve();
    }, ms * config.timeScale);
    function onAbort() {
      clearTimeout(timer);
      reject(new Stopped('stopped'));
    }
    abort.signal.addEventListener('abort', onAbort, { once: true });
    return undefined;
  });

  const engine = createEngine({
    session,
    source,
    dialogs,
    setState,
    emit,
    sleep,
    abortSignal: abort.signal,
    timeScale: config.timeScale,
    transcript: () => transcript,
    fire: (event, payload, opts) => hooks.fire(event, payload, opts),
    recordReceived: (text) => fs.appendFileSync(config.receivedFile, `${text}\n`),
  });

  const lifecyclePayload = (event, fields) => buildPayload(event, session, transcript.file, undefined, fields);

  /** `/rename`, `/cd` and `/compact`: handled by the job itself, never by a model. */
  function localCommand(text) {
    const [command, ...rest] = text.split(' ');
    const argument = rest.join(' ');
    fs.appendFileSync(config.receivedFile, `${text}\n`);
    if (command === '/rename' && cleanName(argument)) {
      const name = cleanName(argument);
      setRecord(() => ({ name }));
      transcript.title(name);
      emit(`Renamed to ${name}`);
    } else if (command === '/cd') {
      changeFolder(argument);
    } else if (command === '/compact') {
      transcript.compact({
        trigger: 'manual', preTokens: COMPACT_PRE_TOKENS, postTokens: COMPACT_POST_TOKENS, durationMs: COMPACT_DURATION_MS, summary: 'Summary of the earlier conversation.',
      });
      emit('Conversation compacted');
    } else {
      emit(`Unknown command: ${command}`);
    }
  }

  /** `/cd <folder>`: the transcript moves to the folder's project and a NEW job of the session starts there; this job stays listed. */
  function changeFolder(folder) {
    const valid = folder.startsWith('/') && folder.length <= MAX_PATH_CHARS && !folder.includes('\0') && fs.existsSync(folder) && fs.statSync(folder).isDirectory();
    if (!valid) return emit(`Cannot change to ${folder}`);
    const file = transcript.moveTo(config.configDir, folder);
    transcript = createTranscript({ file, sessionId: session.sessionId, cwd: session.cwd, version: config.version, source });
    const newId = crypto.createHash('sha1').update(`${session.sessionId}:${folder}`).digest('hex').slice(0, shortIdOf(session.sessionId).length);
    // No `trustedCwd`: a scenario's trust belongs to the folder the session started in and never follows `/cd`.
    store.save({
      kind: 'background', id: newId, sessionId: session.sessionId, cwd: folder, name: session.name, startedAt: source.now(), state: 'done', fake: { resumed: true },
    });
    spawnWorker(newId, env);
    return emit(`Moved to ${folder}`);
  }

  async function handlePrompt(text) {
    setState('working');
    try {
      if (text.startsWith('/')) localCommand(text);
      else await engine.runTurn(loadScenario(chooseScenarioName(config), config.scenarioDir), text);
    } catch (err) {
      if (err instanceof Stopped) throw err;
      emit(`stub error: ${err.message}`);
      return setState('failed');
    }
    return setState('done');
  }

  function onConnection(connection) {
    clients.add(connection);
    connection.onClose(() => clients.delete(connection));
    connection.send({ t: 'screen', id, state: session.state, dialog: dialogs.pending(), recent });
    connection.onMessage((message) => {
      if (message.t === 'submit' && typeof message.text === 'string' && Buffer.byteLength(message.text) <= MAX_PROMPT_BYTES) inbox.push(message.text);
      else if (message.t === 'answer' && typeof message.dialogId === 'string') dialogs.answer(message.dialogId, { behavior: message.behavior, answers: message.answers });
    });
  }

  function shutdown(reason) {
    if (stopping) return;
    stopping = reason;
    abort.abort(new Stopped('stopped'));
    dialogs.cancel();
    hooks.abortAll();
    inbox.close();
  }

  const server = await ipc.listen(socketEndpointOf(config, id), onConnection);
  const lifetime = setTimeout(() => shutdown('lifetime'), config.maxLifetimeMs);
  for (const signal of ['SIGTERM', 'SIGINT', 'SIGHUP']) process.on(signal, () => shutdown('stop'));

  try {
    setRecord(() => ({ pid: process.pid, state: 'working', waitingFor: undefined }));
    await hooks.fire('SessionStart', lifecyclePayload('SessionStart', { source: session.fake && session.fake.resumed ? 'resume' : 'startup' }), { timeoutS: SESSION_END_TIMEOUT_S });
    const first = session.fake && session.fake.prompt;
    if (first) await handlePrompt(first);
    else setState('done');
    for (;;) await handlePrompt(await inbox.next());
  } catch (err) {
    if (!(err instanceof Stopped)) throw err;
  } finally {
    clearTimeout(lifetime);
    hooks.abortAll();
    await hooks.fireFinal('SessionEnd', lifecyclePayload('SessionEnd', { reason: 'other', promptId: engine.lastPromptId() }), { capS: SESSION_END_TIMEOUT_S });
    await hooks.settle();
    setRecord(() => ({ pid: undefined, waitingFor: undefined, state: stopping === 'lifetime' ? 'done' : 'stopped' }));
    await server.close();
  }
}

module.exports = { runWorker, createInbox, Stopped };
