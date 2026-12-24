'use strict';
// The process behind one background job: it plays scenario turns, serves `claude attach` terminals over a Unix socket, and
// ends on SIGTERM (`claude stop`), on its lifetime cap, or never on a client disconnect (a job outlives its viewers).
// Nothing it starts outlives it: running hooks are killed with their process group, timers are cleared, the socket is removed.
const { createDialogs } = require('./dialogs');
const { createEngine } = require('./engine');
const { createSource } = require('./determinism');
const { appendJsonl } = require('./files');
const { createHooks, loadHookConfig } = require('./hooks');
const { createInbox, Stopped } = require('./inbox');
const ipc = require('./ipc');
const { createLocalCommands } = require('./local-commands');
const { socketEndpointOf } = require('./paths');
const { buildPayload } = require('./payloads');
const { chooseScenarioName, loadScenario } = require('./scenario');
const { createSessionIo } = require('./session-io');
const { createStore } = require('./store');
const { createTranscript, transcriptPath } = require('./transcript');
const { isFolderTrusted } = require('./trust');
const { createTerminalState } = require('./terminal-state');

const MAX_PROMPT_BYTES = 1024 * 1024;
const SESSION_END_TIMEOUT_S = 1.5;
const STOP_SIGNALS = ['SIGTERM', 'SIGINT', 'SIGHUP'];

/** A scaled delay that rejects with Stopped as soon as `signal` aborts. */
const scaledSleep = (signal, timeScale) => (ms) => new Promise((resolve, reject) => {
  if (signal.aborted) return reject(new Stopped('stopped'));
  const timer = setTimeout(() => {
    signal.removeEventListener('abort', onAbort);
    resolve();
  }, ms * timeScale);
  function onAbort() {
    clearTimeout(timer);
    reject(new Stopped('stopped'));
  }
  signal.addEventListener('abort', onAbort, { once: true });
  return undefined;
});

/** The hook runner of the job: the config folder's hooks, plus the project's own only in a trusted folder. */
function createJobHooks({ config, id, session, env }) {
  const { entries, skipped } = loadHookConfig(config.configDir, session.cwd, { projectTrusted: isFolderTrusted(config, session) });
  if (skipped) appendJsonl(config.hookLog, { at: new Date().toISOString(), job: id, skippedProjectHooks: skipped, reason: 'folder not trusted', cwd: session.cwd });
  return createHooks({
    entries,
    cwd: session.cwd,
    env: { ...env, CLAUDE_PROJECT_DIR: session.cwd },
    log: (line) => appendJsonl(config.hookLog, { at: new Date().toISOString(), job: id, ...line }),
  });
}

/** Serves attached terminals: the screen on connect, `submit` into the inbox, `answer` into the dialog, `mode` and `rewind` into the terminal state. */
function serve({ io, dialogs, inbox, id, terminal, disowned }) {
  return (connection) => {
    io.addClient(connection);
    connection.send({ t: 'screen', id, state: io.session().state, dialog: dialogs.pending(), recent: io.recent, ui: terminal.view() });
    connection.onMessage((message) => {
      if (message.t === 'own') return void connection.onClose(disowned);
      if (message.t === 'submit' && typeof message.text === 'string' && Buffer.byteLength(message.text) <= MAX_PROMPT_BYTES) inbox.push(message.text);
      else if (message.t === 'answer' && typeof message.dialogId === 'string') dialogs.answer(message.dialogId, { behavior: message.behavior, answers: message.answers });
      else if (message.t === 'mode') terminal.setMode(message.mode);
      else if (message.t === 'rewind') terminal.rewind(message);
    });
  };
}

/** Runs job `id` until it stops. Resolves when everything it started has ended. */
async function runWorker(config, id, env = process.env) {
  const store = createStore(config.sessionsDir);
  const initial = store.get(id);
  if (!initial) throw new Error(`no job record for ${id}`);
  const source = createSource(config.seed === undefined ? undefined : `${config.seed}:${id}`);
  const abort = new AbortController();
  const inbox = createInbox();
  const io = createSessionIo({ config, id, store, record: initial });
  let transcript = createTranscript({ file: transcriptPath(config.configDir, initial.cwd, initial.sessionId), sessionId: initial.sessionId, cwd: initial.cwd, version: config.version, source });
  const hooks = createJobHooks({ config, id, session: initial, env });
  const dialogs = createDialogs({ timeoutMs: config.dialogTimeoutMs, newId: () => source.uuid(), onChange: (dialog) => io.broadcast({ t: 'dialog', dialog }) });
  const engine = createEngine({
    session: initial,
    source,
    dialogs,
    setState: io.setState,
    emit: io.emit,
    sleep: scaledSleep(abort.signal, config.timeScale),
    abortSignal: abort.signal,
    timeScale: config.timeScale,
    transcript: () => transcript,
    fire: (event, payload, opts) => hooks.fire(event, payload, opts),
    recordReceived: io.receive,
    changed: (input) => terminal.changed(input),
    mode: () => terminal.chosenMode(),
  });
  const commands = createLocalCommands({ config, env, store, source, io, transcript: { get: () => transcript, set: (t) => { transcript = t; } } });
  const terminal = createTerminalState({ io, transcript: () => transcript, allowed: config.modes });
  const lifecyclePayload = (event, fields) => buildPayload(event, io.session(), transcript.file, undefined, fields);
  let stopping = null;

  async function handlePrompt(text) {
    io.setState('working');
    try {
      if (text.startsWith('/')) commands.run(text);
      else {
        terminal.remember(text);
        await engine.runTurn(loadScenario(chooseScenarioName(config), config.scenarioDir), text);
      }
    } catch (err) {
      if (err instanceof Stopped) throw err;
      io.emit(`stub error: ${err.message}`);
      return io.setState('failed');
    }
    return io.setState('done');
  }

  function shutdown(reason) {
    if (stopping) return;
    stopping = reason;
    abort.abort(new Stopped('stopped'));
    dialogs.close(abort.signal.reason);
    hooks.abortAll();
    inbox.close();
  }

  const server = await ipc.listen(socketEndpointOf(config, id), serve({ io, dialogs, inbox, id, terminal, disowned: () => shutdown('owner') }));
  const lifetime = setTimeout(() => shutdown('lifetime'), config.maxLifetimeMs);
  for (const signal of STOP_SIGNALS) process.on(signal, () => shutdown('stop'));

  try {
    io.setRecord(() => ({ pid: process.pid, state: 'working', waitingFor: undefined }));
    const fake = io.session().fake || {};
    await hooks.fire('SessionStart', lifecyclePayload('SessionStart', { source: fake.resumed ? 'resume' : 'startup' }), { timeoutS: SESSION_END_TIMEOUT_S });
    if (fake.prompt) await handlePrompt(fake.prompt);
    else io.setState('done');
    for (;;) await handlePrompt(await inbox.next());
  } catch (err) {
    if (!(err instanceof Stopped)) throw err;
  } finally {
    clearTimeout(lifetime);
    hooks.abortAll();
    await hooks.fireFinal('SessionEnd', lifecyclePayload('SessionEnd', { reason: 'other', promptId: engine.lastPromptId() }), { capS: SESSION_END_TIMEOUT_S });
    await hooks.settle();
    io.setRecord(() => ({ pid: undefined, waitingFor: undefined, state: stopping === 'lifetime' ? 'done' : 'stopped' }));
    await server.close();
  }
}

module.exports = { runWorker, createInbox, Stopped };
