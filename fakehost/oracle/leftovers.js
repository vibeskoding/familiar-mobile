'use strict';
// The zero-leftover-process assertion (TE-132). After a test, and after a forced disconnect, no process of the test may remain.
// A process is a leftover when, among the processes of the test user (any process group, any session):
//   1. its environment carries the test's marker (default FAMILIAR_RUN=<run id>, read from /proc/<pid>/environ): this finds an
//      orphan that called setsid and was reparented to init;
//   2. it is a descendant of an sshd session of the test: the sshd session that is the ancestor of a marked process, or one
//      named by --session-pid; the session process itself counts, because a session still open after the test is a leak;
//   3. it is a zombie (state Z) whose parent is a leftover under rules 1-2 (`--zombies marked`, the default in the CLI and in
//      `findLeftovers`), or, with `--zombies all`, any zombie of the test user whose parent is not PID 1 (a parent that does not
//      reap is a bug; use `all` in the container, where only the test runs, as the harness does).
// A process of another run (a different marker value) is not counted by rule 1.
//
//   node leftovers.js --marker FAMILIAR_RUN=<id> [--user <name> | --uid <n>] [--session-pid <pid>]... [--zombies marked|all] [--wait <s>] [--json]
// Exit 0: none left. Exit 1: leftovers (listed). Exit 2: usage. `--wait` polls every 100 ms for at most that many seconds
// (a cut connection ends its sshd session only after the keepalive interval), then reports.
const fs = require('fs');
const { snapshot } = require('./procscan');
const { MS_PER_S, poll } = require('../lib/wait');

const OK = 0;
const FOUND = 1;
const USAGE = 2;
const POLL_MS = 100;
const MAX_WAIT_S = 120;
const INIT_PID = 1;
const MAX_SHOWN_CMDLINE = 200;
const SSHD_SESSION = /^sshd(-session)?: /;
const SSHD_LISTENER = /\[listener\]/;
const MARKER = /^([A-Z][A-Z0-9_]*)=(.*)$/;
const NOOP = () => {};

const isSshdSession = (p) => SSHD_SESSION.test(p.cmdline) && !SSHD_LISTENER.test(p.cmdline);

/**
 * The topmost sshd session process above `proc` (its monitor), or undefined. Walks the parent chain; stops at a process that is
 * not an sshd session. Cycles cannot occur in a ppid chain, but the walk is bounded by the table size anyway.
 */
function sessionRootOf(proc, byPid) {
  let root;
  let current = proc;
  for (let steps = 0; current && steps < byPid.size; steps += 1) {
    if (isSshdSession(current)) root = current;
    else if (root) break;
    current = byPid.get(current.ppid);
  }
  return root;
}

/** Appends `item` to the list of `key` in `map`, creating it: O(1), where copying the list on every insert is quadratic. */
function pushTo(map, key, item, tick = NOOP) {
  tick(1); // one element touched: a copying implementation would have to tick the whole list
  const list = map.get(key);
  if (list) list.push(item);
  else map.set(key, [item]);
}

/** Pure: the leftovers among `processes`. `options = {marker: {name, value}, uid, sessionPids, selfPid, zombies, tick}`; `zombies` is `marked` (default) or `all`; `tick(n)` (optional) is called for every unit of work, so a test can count operations instead of timing. O(processes). */
function findLeftovers(processes, options) {
  const { marker, uid, sessionPids = [], selfPid, zombies = 'marked', tick = NOOP } = options;
  const byPid = new Map(processes.map((p) => [p.pid, p]));
  const children = new Map();
  for (const p of processes) pushTo(children, p.ppid, p, tick);
  const reasons = new Map();
  const add = (p, reason) => {
    if (p.pid !== selfPid) pushTo(reasons, p.pid, reason, tick);
  };
  const ours = (p) => uid === undefined || p.uid === uid;

  const marked = processes.filter((p) => {
    tick(1);
    return ours(p) && p.environ && p.environ.get(marker.name) === marker.value;
  });
  marked.forEach((p) => add(p, `marker ${marker.name}=${marker.value}`));

  const roots = new Map();
  for (const p of marked) {
    const root = sessionRootOf(p, byPid);
    if (root) roots.set(root.pid, root);
  }
  for (const pid of sessionPids) if (byPid.has(pid)) roots.set(pid, byPid.get(pid));
  const walk = (p) => {
    for (const child of children.get(p.pid) || []) {
      tick(1);
      add(child, `descendant of sshd session ${[...roots.keys()].join(',')}`);
      walk(child);
    }
  };
  for (const root of roots.values()) {
    add(root, 'sshd session still open');
    walk(root);
  }

  for (const p of processes) {
    tick(1);
    if (p.state !== 'Z') continue;
    const ofLeftover = reasons.has(p.ppid);
    const ofTestUser = zombies === 'all' && uid !== undefined && p.uid === uid && p.ppid !== INIT_PID;
    if (ofLeftover || ofTestUser) add(p, `zombie of parent ${p.ppid}`);
  }
  return [...reasons.entries()]
    .map(([pid, why]) => ({ ...summary(byPid.get(pid)), reasons: why }))
    .sort((a, b) => a.pid - b.pid);
}

function summary(p) {
  return { pid: p.pid, ppid: p.ppid, pgid: p.pgid, sid: p.sid, state: p.state, uid: p.uid, comm: p.comm, cmdline: p.cmdline.slice(0, MAX_SHOWN_CMDLINE) };
}

/** Resolves the uid of user `name` from /etc/passwd, or undefined. */
function uidOfUser(name, passwd = '/etc/passwd') {
  for (const line of fs.readFileSync(passwd, 'utf8').split('\n')) {
    const [user, , id] = line.split(':');
    if (user === name) return Number(id);
  }
  return undefined;
}

class UsageError extends Error {}

/** Command-line options as `{marker, uid, sessionPids, waitS, json}`. */
function parseArgs(argv) {
  const out = { sessionPids: [], waitS: 0, json: false, zombies: 'marked' };
  for (let i = 0; i < argv.length; i += 1) {
    const flag = argv[i];
    const value = () => {
      i += 1;
      if (i >= argv.length) throw new UsageError(`${flag} needs a value`);
      return argv[i];
    };
    if (flag === '--marker') {
      const m = MARKER.exec(value());
      if (!m || !m[2]) throw new UsageError('--marker must look like NAME=value with a non-empty value');
      out.marker = { name: m[1], value: m[2] };
    } else if (flag === '--user') {
      out.uid = uidOfUser(value());
      if (out.uid === undefined) throw new UsageError('unknown user');
    } else if (flag === '--uid') out.uid = Number(value());
    else if (flag === '--session-pid') out.sessionPids.push(Number(value()));
    else if (flag === '--wait') out.waitS = Number(value());
    else if (flag === '--zombies') out.zombies = value();
    else if (flag === '--json') out.json = true;
    else throw new UsageError(`unknown option: ${flag}`);
  }
  if (!out.marker) throw new UsageError('--marker is required');
  const bad = [out.uid, ...out.sessionPids].some((n) => n !== undefined && !Number.isInteger(n));
  if (bad) throw new UsageError('--uid and --session-pid need integers');
  if (!['marked', 'all'].includes(out.zombies)) throw new UsageError('--zombies must be marked or all');
  if (!(out.waitS >= 0 && out.waitS <= MAX_WAIT_S)) throw new UsageError(`--wait must be 0-${MAX_WAIT_S} seconds`);
  return out;
}

/** Scans until clean or `waitS` elapsed. Resolves `{leftovers, scanned}` from the last scan. */
async function scanUntilClean(options, waitS, read = snapshot) {
  const { value } = await poll(() => {
    const processes = read();
    return { leftovers: findLeftovers(processes, { ...options, selfPid: process.pid }), scanned: processes.length };
  }, { timeoutMs: waitS * MS_PER_S, intervalMs: POLL_MS, done: (scan) => scan.leftovers.length === 0 });
  return value;
}

async function main(argv, out = process.stdout, err = process.stderr) {
  let args;
  try {
    args = parseArgs(argv);
  } catch (e) {
    if (!(e instanceof UsageError)) throw e;
    err.write(`leftovers: ${e.message}\n`);
    return USAGE;
  }
  const { leftovers, scanned } = await scanUntilClean(args, args.waitS);
  const ok = leftovers.length === 0;
  if (args.json) out.write(`${JSON.stringify({ ok, scanned, leftovers })}\n`);
  else if (ok) out.write(`no leftover process (scanned ${scanned})\n`);
  else for (const p of leftovers) out.write(`LEFTOVER pid=${p.pid} ppid=${p.ppid} sid=${p.sid} state=${p.state} ${p.comm}: ${p.cmdline} [${p.reasons.join('; ')}]\n`);
  return ok ? OK : FOUND;
}

if (require.main === module) main(process.argv.slice(2)).then((code) => process.exit(code));

module.exports = { pushTo, findLeftovers, sessionRootOf, parseArgs, scanUntilClean, uidOfUser, UsageError, isSshdSession };
