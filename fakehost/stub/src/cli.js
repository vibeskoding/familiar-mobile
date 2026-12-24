'use strict';
// The verbs of the fake `claude` CLI. Only the documented ones Familiar uses (architecture 4.1):
//   --version | agents [--json] [--all] | --bg [--name n] -- prompt | --resume <id> --bg [--name n] [-- prompt]
//   attach <id> | logs <id> | stop <id> | respawn <id> | rm <id>
// and, on a terminal, `claude` without a verb: a session of its own in the current folder, after the question whether the
// folder is trusted when the trust gate is on.
// Output formats of `--version` and `--bg` are those observed on CLI 2.1.348 (SPK-12). Exit codes: 0 ok, 1 refused, 2 usage.
const crypto = require('crypto');
const fs = require('fs');
const { isSessionId } = require('../../../conformance/reference/model');
const { attach, AttachError } = require('./attach');
const { resolveConfig } = require('./config');
const { appendJsonl, appendPrivate, ensureStateDir } = require('./files');
const { logPathOf, socketEndpointOf } = require('./paths');
const { toRow } = require('./rows');
const { spawnWorker, stopWorker, waitReady } = require('./spawn');
const { createStore, isJobId, isWorkerAlive, shortIdOf } = require('./store');
const { isFolderTrusted, isGateOn, scenarioTrustedCwd, trustFolder } = require('./trust');
const { askTrust } = require('./trust-dialog');
const { runWorker } = require('./worker');
const ipc = require('./ipc');

const LOG_TAIL_BYTES = 64 * 1024;
const OK = 0;
const REFUSED = 1;
const USAGE = 2;
const NAME_FLAG = '--name=';

class UsageError extends Error {}
class Refused extends Error {}

/**
 * Splits start arguments into `{bg, resume, name, prompt}`; text after `--` is the prompt, verbatim. The name is ONE element,
 * `--name=<value>`: everything after the first `=`, so it may be empty, start with `-` or hold another `=` (as the real CLI).
 */
function parseStart(args) {
  const out = { bg: false, resume: undefined, name: undefined, prompt: undefined };
  for (let i = 0; i < args.length; i += 1) {
    const arg = args[i];
    if (arg === '--') {
      out.prompt = args.slice(i + 1).join(' ');
      break;
    }
    if (arg === '--bg') out.bg = true;
    else if (arg.startsWith(NAME_FLAG)) out.name = arg.slice(NAME_FLAG.length);
    else if (arg === '--resume') {
      if (i + 1 >= args.length) throw new UsageError(`${arg} needs a value`);
      out.resume = args[i + 1];
      i += 1;
    } else throw new UsageError(`unknown option: ${arg}`);
  }
  if (!out.bg) throw new UsageError('only background sessions are supported: use --bg');
  return out;
}

/** The three lines the real CLI prints after it backgrounds a job. */
function backgrounded(record) {
  const id = record.id;
  return [
    `backgrounded · ${id}${record.name ? ` · ${record.name}` : ''}`,
    '  claude agents             list sessions',
    `  claude attach ${id}    open in this terminal`,
    `  claude logs ${id}      show recent output`,
    `  claude stop ${id}      stop this session`,
  ].join('\n');
}

function createContext(env, out) {
  const config = resolveConfig(env);
  return { config, store: createStore(config.sessionsDir), env, out, now: () => Date.now() };
}

function requireJob(ctx, key) {
  const record = ctx.store.get(key);
  if (!record) throw new Refused(`no such session: ${key}`);
  return record;
}

/**
 * Starts (or restarts) the worker of `record` with `prompt` as its first turn. A NEW session started under a scenario that marks
 * its folder trusted records the real path of that folder as the one folder it is trusted in (see trust.js). A restart keeps
 * the grant the job already has and never makes a new one, so `respawn` cannot turn an untrusted folder into a trusted one.
 */
async function startWorker(ctx, record, prompt, resumed) {
  const trustedCwd = resumed ? record.fake && record.fake.trustedCwd : scenarioTrustedCwd(ctx.config, record.cwd);
  const next = { ...record, state: 'working', pid: undefined, fake: { ...record.fake, prompt, resumed, trustedCwd } };
  if (isGateOn(ctx.config) && !isFolderTrusted(ctx.config, next)) {
    throw new Refused(`Workspace not trusted. Run claude in ${next.cwd} in a terminal first.`);
  }
  const saved = ctx.store.save(next);
  const pid = spawnWorker(saved.id, ctx.env);
  await waitReady(ctx.config, saved.id, pid);
  return ctx.store.get(saved.id);
}

/** Sends `prompt` to the running worker of `record`. */
async function sendPrompt(ctx, record, prompt) {
  const connection = await ipc.connect(socketEndpointOf(ctx.config, record.id));
  connection.send({ t: 'submit', text: prompt });
  await connection.close();
}

function newRecord(ctx, name) {
  const sessionId = crypto.randomUUID();
  return {
    kind: 'background', id: shortIdOf(sessionId), sessionId, cwd: process.cwd(), ...(name ? { name } : {}), startedAt: ctx.now(), state: 'working', fake: {},
  };
}

async function startNew(ctx, args) {
  const { name, prompt } = parseStart(args);
  const record = newRecord(ctx, name);
  ctx.out.write(`${backgrounded(await startWorker(ctx, record, prompt || undefined, false))}\n`);
}

async function resume(ctx, args) {
  const { resume: key, name, prompt } = parseStart(args);
  const record = requireJob(ctx, key);
  const target = name ? { ...record, name } : record;
  if (isWorkerAlive(record)) {
    if (prompt) await sendPrompt(ctx, target, prompt);
    ctx.out.write(`${backgrounded(target)}\n`);
    return;
  }
  ctx.out.write(`${backgrounded(await startWorker(ctx, target, prompt || undefined, true))}\n`);
}

function agents(ctx, args) {
  const rows = ctx.store.list().map((r) => toRow(r, isWorkerAlive));
  const shown = args.includes('--all') ? rows : rows.filter((r) => r.pid !== undefined);
  if (args.includes('--json')) ctx.out.write(`${JSON.stringify(shown)}\n`);
  else shown.forEach((r) => ctx.out.write(`${r.id || r.kind}  ${r.state || r.status || ''}  ${r.name || ''}  ${r.cwd}\n`));
}

async function stop(ctx, key) {
  const record = requireJob(ctx, key);
  if (!(await stopWorker(record))) throw new Refused(`session ${record.id} did not stop`);
  ctx.store.update(record.id, (r) => ({ ...r, pid: undefined, waitingFor: undefined, state: 'stopped' }));
  ctx.out.write(`stopped · ${record.id}\n`);
}

async function respawn(ctx, key) {
  const record = requireJob(ctx, key);
  if (isWorkerAlive(record)) throw new Refused(`session ${record.id} is already running`);
  ctx.out.write(`${backgrounded(await startWorker(ctx, record, undefined, true))}\n`);
}

async function remove(ctx, key) {
  const record = requireJob(ctx, key);
  if (!(await stopWorker(record))) throw new Refused(`session ${record.id} did not stop`);
  ctx.store.remove(record.id);
  fs.rmSync(logPathOf(ctx.config, record.id), { force: true });
  ctx.out.write(`removed · ${record.id}\n`);
}

function logs(ctx, key) {
  const record = requireJob(ctx, key);
  const file = logPathOf(ctx.config, record.id);
  if (!fs.existsSync(file)) return;
  const { size } = fs.statSync(file);
  const length = Math.min(size, LOG_TAIL_BYTES);
  const fd = fs.openSync(file, 'r');
  try {
    const buffer = Buffer.alloc(length);
    fs.readSync(fd, buffer, 0, length, size - length);
    ctx.out.write(buffer);
  } finally {
    fs.closeSync(fd);
  }
}

/** `claude` on a terminal: the trust question when needed, then a session that ends with this terminal. */
async function interactive(ctx, streams) {
  const record = newRecord(ctx);
  if (isGateOn(ctx.config) && !isFolderTrusted(ctx.config, record)) {
    if (!(await askTrust(ctx.config, record.cwd, terminalIo(streams.stdin, streams.stdout)))) throw new Refused('the folder was not trusted');
    trustFolder(ctx.config, record.cwd);
  }
  const started = await startWorker(ctx, record, undefined, false);
  try {
    await attach(ctx.config, started.id, terminalIo(streams.stdin, streams.stdout), { owns: true });
  } finally {
    await stop({ ...ctx, out: { write: () => {} } }, started.id);
  }
}

/** The terminal of this process as the `io` object attach() wants; `detach` removes every listener and releases the tty. */
function terminalIo(stdin, stdout) {
  const raw = Boolean(stdin.isTTY);
  const listeners = [];
  const on = (target, event, handler) => {
    target.on(event, handler);
    listeners.push([target, event, handler]);
  };
  if (raw) stdin.setRawMode(true);
  stdin.resume();
  return {
    stdout,
    onData: (fn) => on(stdin, 'data', fn),
    onEnd: (fn) => {
      on(stdin, 'end', fn);
      on(stdin, 'close', fn);
    },
    onSignal: (fn) => {
      for (const signal of ['SIGHUP', 'SIGTERM', 'SIGINT']) on(process, signal, fn);
    },
    detach: () => {
      for (const [target, event, handler] of listeners.splice(0)) target.removeListener(event, handler);
      if (raw) stdin.setRawMode(false);
      stdin.pause();
    },
  };
}

function usage(message) {
  return `claude: ${message}\n`;
}

/** Runs one command line. Resolves the exit code. */
async function main(args, env = process.env, streams = { stdin: process.stdin, stdout: process.stdout, stderr: process.stderr }, platform = process.platform) {
  if (platform !== 'linux') {
    streams.stderr.write(usage(`the fake claude needs Linux (it binds sockets through /proc/self/fd), not ${platform}`));
    return REFUSED;
  }
  const ctx = createContext(env, streams.stdout);
  const [verb, ...rest] = args;
  try {
    ensureStateDir(ctx.config);
    if (verb === '__worker') {
      await runWorker(ctx.config, rest[0], env).catch((err) => {
        appendPrivate(ctx.config.workerErrorLog, `${new Date().toISOString()} ${rest[0]} ${err.stack}\n`); // the worker has no stderr
        throw err;
      });
      return OK;
    }
    appendJsonl(ctx.config.callLog, { at: new Date().toISOString(), pid: process.pid, args });
    if (verb === undefined && streams.stdin.isTTY) await interactive(ctx, streams);
    else if (verb === '--version') streams.stdout.write(`${ctx.config.version} (Claude Code)\n`);
    else if (verb === 'agents') agents(ctx, rest);
    else if (verb === '--bg') await startNew(ctx, args);
    else if (verb === '--resume') await resume(ctx, args);
    else if (['attach', 'logs', 'stop', 'respawn', 'rm'].includes(verb)) await byId(ctx, verb, rest, streams);
    else throw new UsageError(`unsupported command: ${args.join(' ')}`);
    return OK;
  } catch (err) {
    if (err instanceof UsageError) {
      streams.stderr.write(usage(err.message));
      return USAGE;
    }
    if (err instanceof Refused || err instanceof AttachError) {
      streams.stderr.write(usage(err.message));
      return REFUSED;
    }
    throw err;
  }
}

/** The verbs that take one job id. */
async function byId(ctx, verb, rest, streams) {
  if (rest.length !== 1 || !(isJobId(rest[0]) || isSessionId(rest[0]))) throw new UsageError(`${verb} needs one session id`);
  const [key] = rest;
  if (verb === 'attach') await attach(ctx.config, key, terminalIo(streams.stdin, streams.stdout));
  else if (verb === 'logs') logs(ctx, key);
  else if (verb === 'stop') await stop(ctx, key);
  else if (verb === 'respawn') await respawn(ctx, key);
  else await remove(ctx, key);
}

module.exports = { main, parseStart, backgrounded, UsageError };
