'use strict';
// Starting and stopping a job's worker process. A worker is a detached process of its own (like a background job of the real
// CLI): it outlives the ssh session that started it, so a client disconnect never ends it, and it carries none of the
// FAMILIAR_* markers of the session, so a leftover-process scan does not mistake a legitimate job for Familiar's orphan.
const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');
const ipc = require('./ipc');
const { alive, createStore, isWorkerAlive } = require('./store');
const { resolveConfig } = require('./config');
const { socketEndpointOf } = require('./paths');
const { poll } = require('../../lib/wait');

const WORKER_ENTRY = path.join(__dirname, '..', 'bin', 'claude');
const READY_TIMEOUT_MS = 5000;
const STOP_TIMEOUT_MS = 5000;
const POLL_MS = 20;
/** The terminal a session starts with (FAKE_CLAUDE_PTY). */
const SESSION_ROWS = 40;
const SESSION_COLUMNS = 100;
// What a worker keeps of the environment of the command that started it. FAMILIAR_RUN and SSH_* are deliberately not kept.
const KEPT_ENV = /^(PATH|HOME|USER|LOGNAME|SHELL|LANG|LC_[A-Z_]+|TZ|TMPDIR|CLAUDE_CONFIG_DIR|FAKE_CLAUDE_[A-Z_]+)$/;

/** The environment of a worker: the allow-listed variables of `env`. */
const workerEnv = (env) => Object.fromEntries(Object.entries(env).filter(([k]) => KEPT_ENV.test(k)));

const quoted = (word) => `'${word.replaceAll("'", "'\\''")}'`;

/** FAKE_CLAUDE_PTY=1, or a file `terminal` in the state folder for sessions that the app itself starts over SSH. */
const wantsTerminal = (env) => env.FAKE_CLAUDE_PTY === '1' || fs.existsSync(resolveConfig(env).terminalFile);

/**
 * The command of a worker. When it `wantsTerminal` it runs inside `script` (util-linux), so that, as with the real CLI, the input of
 * the session's process is a terminal with a size; the phone attaches with that size. `script` ends with the worker.
 */
function workerCommand(id, env) {
  const worker = [process.execPath, WORKER_ENTRY, '__worker', id];
  if (!wantsTerminal(env)) return worker;
  return ['script', '-qec', `stty rows ${SESSION_ROWS} cols ${SESSION_COLUMNS} && exec ${worker.map(quoted).join(' ')}`, '/dev/null'];
}

/** Starts the worker of job `id` (detached, no stdio) and returns the pid of what was started: the worker, or `script` around it. */
function spawnWorker(id, env = process.env) {
  const [file, ...args] = workerCommand(id, env);
  const child = spawn(file, args, { detached: true, stdio: 'ignore', env: workerEnv(env) });
  child.on('error', () => {}); // `script` is missing: waitReady reports that no worker came up
  child.unref();
  return child.pid;
}

/** True when a worker accepts connections at `{dir, name}`. */
const listening = (endpoint) => ipc.connect(endpoint).then((c) => c.close().then(() => true), () => false);

/** Resolves when the worker of job `id` listens and has recorded its pid; rejects after READY_TIMEOUT_MS or when the worker dies. */
async function waitReady(config, id, pid) {
  const store = createStore(config.sessionsDir);
  const { timedOut } = await poll(async () => {
    const record = store.get(id);
    if (record && isWorkerAlive(record) && (await listening(socketEndpointOf(config, id)))) return true;
    if (pid === undefined || !alive(pid)) throw new Error(`the worker of ${id} exited before it was ready`);
    return false;
  }, { timeoutMs: READY_TIMEOUT_MS, intervalMs: POLL_MS });
  if (timedOut) throw new Error(`the worker of ${id} was not ready in ${READY_TIMEOUT_MS} ms`);
}

/**
 * Asks the worker of the job `record` to stop (SIGTERM) and waits until it is gone; false when it ignored the request for
 * STOP_TIMEOUT_MS. Only the job's own worker is ever signalled: a record whose pid belongs to another process (a stale record,
 * a reused pid) counts as stopped.
 */
async function stopWorker(record) {
  if (!isWorkerAlive(record)) return true;
  try {
    process.kill(record.pid, 'SIGTERM');
  } catch (err) {
    if (err.code === 'ESRCH') return true;
    throw err;
  }
  const { timedOut } = await poll(() => !isWorkerAlive(record), { timeoutMs: STOP_TIMEOUT_MS, intervalMs: POLL_MS });
  return !timedOut;
}

module.exports = { spawnWorker, waitReady, stopWorker, workerCommand, workerEnv };
