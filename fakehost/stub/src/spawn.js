'use strict';
// Starting and stopping a job's worker process. A worker is a detached process of its own (like a background job of the real
// CLI): it outlives the ssh session that started it, so a client disconnect never ends it, and it carries none of the
// FAMILIAR_* markers of the session, so a leftover-process scan does not mistake a legitimate job for Familiar's orphan.
const path = require('path');
const { spawn } = require('child_process');
const ipc = require('./ipc');
const { alive, createStore } = require('./store');
const { socketEndpointOf } = require('./paths');

const WORKER_ENTRY = path.join(__dirname, '..', 'bin', 'claude');
const READY_TIMEOUT_MS = 5000;
const STOP_TIMEOUT_MS = 5000;
const POLL_MS = 20;
// What a worker keeps of the environment of the command that started it. FAMILIAR_RUN and SSH_* are deliberately not kept.
const KEPT_ENV = /^(PATH|HOME|USER|LOGNAME|SHELL|LANG|LC_[A-Z_]+|TZ|TMPDIR|CLAUDE_CONFIG_DIR|FAKE_CLAUDE_[A-Z_]+)$/;

const pause = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/** The environment of a worker: the allow-listed variables of `env`. */
const workerEnv = (env) => Object.fromEntries(Object.entries(env).filter(([k]) => KEPT_ENV.test(k)));

/** Starts the worker of job `id` (detached, no stdio) and returns its pid. */
function spawnWorker(id, env = process.env) {
  const child = spawn(process.execPath, [WORKER_ENTRY, '__worker', id], { detached: true, stdio: 'ignore', env: workerEnv(env) });
  child.unref();
  return child.pid;
}

/** True when a worker accepts connections at `{dir, name}`. */
const listening = (endpoint) => ipc.connect(endpoint).then((c) => (c.close(), true), () => false);

/** Resolves when the worker of job `id` listens and has recorded its pid; rejects after READY_TIMEOUT_MS or when the worker dies. */
async function waitReady(config, id, pid) {
  const store = createStore(config.sessionsDir);
  const deadline = Date.now() + READY_TIMEOUT_MS;
  while (Date.now() < deadline) {
    const record = store.get(id);
    if (record && record.pid === pid && (await listening(socketEndpointOf(config, id)))) return;
    if (!alive(pid)) throw new Error(`the worker of ${id} exited before it was ready`);
    await pause(POLL_MS);
  }
  throw new Error(`the worker of ${id} was not ready in ${READY_TIMEOUT_MS} ms`);
}

/** Asks the worker with `pid` to stop (SIGTERM) and waits until it is gone; false when it ignored the request for STOP_TIMEOUT_MS. */
async function stopWorker(pid) {
  if (!alive(pid)) return true;
  process.kill(pid, 'SIGTERM');
  const deadline = Date.now() + STOP_TIMEOUT_MS;
  while (Date.now() < deadline) {
    if (!alive(pid)) return true;
    await pause(POLL_MS);
  }
  return false;
}

module.exports = { spawnWorker, waitReady, stopWorker, workerEnv };
