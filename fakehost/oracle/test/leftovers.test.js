'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');
const { findLeftovers, sessionRootOf, parseArgs, scanUntilClean, UsageError, isSshdSession } = require('../leftovers');
const { parseStat, parseUid, parseEnviron, parseCmdline, readProcess, snapshot } = require('../procscan');
const { scratchDir } = require('../../test/scratch');
const { pollUntil } = require('../../lib/wait');

const RUN = { name: 'FAMILIAR_RUN', value: 'run-1' };
const USER = 1000;
const P = (pid, ppid, extra = {}) => ({
  pid, ppid, pgid: pid, sid: pid, state: 'S', uid: USER, comm: 'x', cmdline: 'x', environ: null, ...extra,
});
const marked = (value = RUN.value) => new Map([[RUN.name, value], ['PATH', '/bin']]);
const pidsOf = (list) => list.map((p) => p.pid);
const find = (table, extra = {}) => findLeftovers(table, { marker: RUN, uid: USER, selfPid: 999, ...extra });

const LISTENER = P(10, 1, { uid: 0, cmdline: 'sshd: /usr/sbin/sshd -D [listener] 0 of 10-100 startups' });
const sshdTree = (name = 'sshd') => [
  LISTENER,
  P(11, 10, { uid: 0, cmdline: `${name}: famtest [priv]` }),
  P(12, 11, { cmdline: `${name}: famtest@notty` }),
];

test('a table with no marker, no session and no zombie has no leftover', () => {
  assert.deepEqual(find([P(1, 0), P(20, 1), P(21, 20, { environ: marked('other') })]), []);
  assert.deepEqual(find([]), []);
});

test('rule 1: a setsid orphan reparented to init is found by its marker alone', () => {
  const orphan = P(50, 1, { sid: 50, pgid: 50, comm: 'sleep', cmdline: 'sleep 600', environ: marked() });
  const found = find([P(1, 0), orphan]);
  assert.deepEqual(pidsOf(found), [50]);
  assert.match(found[0].reasons[0], /marker FAMILIAR_RUN=run-1/);
});

test('rule 1: a process of another run, another user or with an unreadable environ is not counted', () => {
  const table = [
    P(50, 1, { environ: marked('run-2') }),
    P(51, 1, { environ: marked(), uid: 1001 }),
    P(52, 1, { environ: null }),
    P(53, 1, { environ: new Map([['FAMILIAR_RUN_X', 'run-1']]) }),
    P(54, 1, { environ: new Map([['FAMILIAR_RUN', 'run-10']]) }),
  ];
  assert.deepEqual(find(table), [], 'a value that only starts with the run id is another run');
  assert.deepEqual(pidsOf(find([P(51, 1, { environ: marked(), uid: 1001 })], { uid: undefined })), [51], 'without a user filter any user counts');
});

test('rule 2: the sshd session above a marked process is a leak with every descendant, marked or not', () => {
  const table = [...sshdTree(), P(13, 12, { environ: marked() }), P(14, 13, { cmdline: 'tail -F /x' }), P(15, 12, { cmdline: 'env -i sleep 9' })];
  const found = find(table);
  assert.deepEqual(pidsOf(found), [11, 12, 13, 14, 15], 'the listener (10) is never a leftover');
  assert.match(found[0].reasons[0], /sshd session still open/);
  assert.match(found.find((p) => p.pid === 14).reasons[0], /descendant of sshd session 11/);
});

test('rule 2 works with the sshd-session process name of OpenSSH 9.8 and later', () => {
  const found = find([...sshdTree('sshd-session'), P(13, 12, { environ: marked() })]);
  assert.deepEqual(pidsOf(found), [11, 12, 13]);
});

test('rule 2: an explicit session pid names the root; an absent pid is ignored', () => {
  const table = [...sshdTree(), P(13, 12, { cmdline: 'tail' })];
  assert.deepEqual(pidsOf(find(table, { sessionPids: [11] })), [11, 12, 13]);
  assert.deepEqual(find(table, { sessionPids: [4242] }), []);
});

test('limit, on record: an unmarked process that was reparented away from its session cannot be tied to it', () => {
  const table = [...sshdTree(), P(13, 12, { environ: marked() }), P(60, 1, { sid: 12, pgid: 12, cmdline: 'env -i setsid sleep 9' })];
  assert.deepEqual(pidsOf(find(table)), [11, 12, 13], 'pid 60 is not found: this is why the wrapper must put the marker in every command (TE-20)');
});

test('sessionRootOf stops at the listener and finds nothing above a non-sshd chain', () => {
  const table = [...sshdTree(), P(13, 12)];
  const byPid = new Map(table.map((p) => [p.pid, p]));
  assert.equal(sessionRootOf(byPid.get(13), byPid).pid, 11);
  assert.equal(sessionRootOf(byPid.get(10), byPid), undefined);
  assert.equal(sessionRootOf(P(70, 1), new Map([[70, P(70, 1)]])), undefined);
  assert.equal(isSshdSession(LISTENER), false);
  assert.equal(isSshdSession(P(1, 0, { cmdline: 'sshd-keygen' })), false);
});

test('rule 3, marked scope: a zombie of a leftover is found; a zombie of an unrelated parent is not', () => {
  const table = [P(50, 1, { environ: marked() }), P(51, 50, { state: 'Z', comm: 'sh', cmdline: '' }), P(20, 1), P(52, 20, { state: 'Z', cmdline: '' })];
  assert.deepEqual(pidsOf(find(table)), [50, 51]);
});

test('rule 3, all scope: any zombie of the test user whose parent is not init; init-parented, other users and no user filter are exempt', () => {
  const z = (pid, ppid, extra = {}) => P(pid, ppid, { state: 'Z', cmdline: '', ...extra });
  const table = [P(20, 1), z(51, 20), z(52, 1), z(53, 20, { uid: 1001 })];
  assert.deepEqual(pidsOf(find(table, { zombies: 'all' })), [51]);
  assert.deepEqual(find(table, { zombies: 'all', uid: undefined }), [], 'the scope needs a user');
  assert.deepEqual(find(table), [], 'default scope is marked');
});

test('the scanner never reports itself', () => {
  assert.deepEqual(find([P(999, 1, { environ: marked() })]), []);
});

test('results are sorted by pid and the command line is cut at 200 characters', () => {
  const found = find([P(90, 1, { environ: marked(), cmdline: 'x'.repeat(500) }), P(80, 1, { environ: marked() })]);
  assert.deepEqual(pidsOf(found), [80, 90]);
  assert.equal(found[1].cmdline.length, 200);
});

test('parseArgs: valid forms and each rejection', () => {
  const ok = parseArgs(['--marker', 'FAMILIAR_RUN=abc', '--uid', '1000', '--session-pid', '5', '--session-pid', '6', '--wait', '2.5', '--zombies', 'marked', '--json']);
  assert.deepEqual(ok, { sessionPids: [5, 6], waitS: 2.5, json: true, zombies: 'marked', marker: { name: 'FAMILIAR_RUN', value: 'abc' }, uid: 1000 });
  assert.equal(parseArgs(['--marker', 'A=b=c']).marker.value, 'b=c', 'the value may contain =');
  assert.equal(parseArgs(['--marker', 'A_1=x', '--wait', '120']).waitS, 120);
  for (const bad of [[], ['--marker'], ['--marker', 'noequals'], ['--marker', 'lower=x'], ['--marker', 'A='], ['--marker', 'A=x', '--wait', '121'], ['--marker', 'A=x', '--wait', '-1'],
    ['--marker', 'A=x', '--wait', 'soon'], ['--marker', 'A=x', '--uid', 'abc'], ['--marker', 'A=x', '--session-pid', '1.5'], ['--marker', 'A=x', '--zombies', 'some'], ['--marker', 'A=x', '--frobnicate'], ['--marker', 'A=x', '--user', 'no-such-user-xyz']]) {
    assert.throws(() => parseArgs(bad), UsageError, JSON.stringify(bad));
  }
  assert.equal(parseArgs(['--marker', 'A=x', '--user', 'root']).uid, 0);
});

test('scanUntilClean: one scan without --wait; polls until clean with --wait; gives up at the bound', async () => {
  const dirty = [P(50, 1, { environ: marked() })];
  let calls = 0;
  const once = await scanUntilClean({ marker: RUN, uid: USER }, 0, () => { calls += 1; return dirty; });
  assert.deepEqual([calls, pidsOf(once.leftovers), once.scanned], [1, [50], 1]);
  calls = 0;
  const heals = await scanUntilClean({ marker: RUN, uid: USER }, 5, () => { calls += 1; return calls < 3 ? dirty : []; });
  assert.deepEqual([calls, heals.leftovers], [3, []]);
  const started = Date.now();
  const stuck = await scanUntilClean({ marker: RUN, uid: USER }, 0.35, () => dirty);
  assert.equal(stuck.leftovers.length, 1);
  assert.ok(Date.now() - started >= 300 && Date.now() - started < 3000, 'waited about the bound, not forever');
});

test('procscan parsing: a command name with spaces and parentheses, and malformed input', () => {
  assert.deepEqual(parseStat('123 (my (odd) name) S 1 123 123 0 -1 4194560'), { comm: 'my (odd) name', state: 'S', ppid: 1, pgid: 123, sid: 123 });
  assert.deepEqual(parseStat('9 (sh) Z 5 9 9'), { comm: 'sh', state: 'Z', ppid: 5, pgid: 9, sid: 9 });
  assert.equal(parseStat('garbage'), null);
  assert.equal(parseStat('1 (x) S notanumber 1 1'), null);
  assert.equal(parseUid('Name:\tx\nUid:\t1000\t1000\t1000\t1000\nGid:\t5\n'), 1000);
  assert.equal(parseUid('Name:\tx\n'), null);
  assert.deepEqual([...parseEnviron(Buffer.from('A=1\0B=two words\0C=\0=bad\0NOEQ\0D=cut'))], [['A', '1'], ['B', 'two words'], ['C', ''], ['D', 'cut']]);
  assert.equal(parseCmdline(Buffer.from('sleep\u0000600\u0000')), 'sleep 600');
  assert.equal(parseCmdline(Buffer.alloc(0)), '');
});

test('readProcess and snapshot read a /proc-shaped tree; a vanished or half-readable process is handled', () => {
  const root = scratchDir('procfs');
  const proc = (pid, { stat, status, environ, cmdline }) => {
    const dir = path.join(root, String(pid));
    fs.mkdirSync(dir);
    if (stat) fs.writeFileSync(path.join(dir, 'stat'), stat);
    if (status) fs.writeFileSync(path.join(dir, 'status'), status);
    if (environ !== undefined) fs.writeFileSync(path.join(dir, 'environ'), environ);
    if (cmdline !== undefined) fs.writeFileSync(path.join(dir, 'cmdline'), cmdline);
  };
  proc(100, { stat: '100 (sleep) S 1 100 100 0', status: 'Uid:\t1000\t1000\t1000\t1000\n', environ: 'FAMILIAR_RUN=r\0', cmdline: 'sleep\u0000600\u0000' });
  proc(101, { stat: '101 (sh) Z 100 101 101 0', status: 'Uid:\t1000\t1000\t1000\t1000\n', environ: '', cmdline: '' });
  proc(102, { stat: '102 (gone) S 1 1 1 0' });
  proc(103, { stat: '103 (noenv) S 1 1 1 0', status: 'Uid:\t0\t0\t0\t0\n' });
  fs.mkdirSync(path.join(root, 'self'));
  assert.deepEqual(readProcess(100, root), { pid: 100, comm: 'sleep', state: 'S', ppid: 1, pgid: 100, sid: 100, uid: 1000, cmdline: 'sleep 600', environ: new Map([['FAMILIAR_RUN', 'r']]) });
  assert.equal(readProcess(101, root).environ, null, 'a zombie has no environ');
  assert.equal(readProcess(102, root), null, 'no status file: not a usable process');
  assert.equal(readProcess(103, root).environ, null);
  assert.equal(readProcess(4040, root), null);
  assert.deepEqual(snapshot(root).map((p) => p.pid), [100, 101, 103]);
});

test('on this machine: a marked process started with setsid is found, a process of another run is not, and both are gone after SIGKILL', async (t) => {
  const run = `unit-${process.pid}-${Date.now()}`;
  const start = (value) => new Promise((resolve, reject) => {
    const child = spawn('setsid', ['-f', 'sh', '-c', 'exec sleep 60'], { env: { PATH: process.env.PATH, FAMILIAR_RUN: value }, stdio: 'ignore' });
    child.on('error', reject);
    child.on('exit', resolve);
  });
  await start(run);
  await start(`${run}-other`);
  const mine = { name: 'FAMILIAR_RUN', value: run };
  const found = await pollUntil(() => { const hit = findLeftovers(snapshot(), { marker: mine, selfPid: process.pid }); return hit.length ? hit : false; }, { timeoutMs: 5000, intervalMs: 20, what: 'the seeded orphan' });
  t.after(() => {
    for (const value of [run, `${run}-other`]) for (const p of findLeftovers(snapshot(), { marker: { name: 'FAMILIAR_RUN', value }, selfPid: process.pid })) process.kill(p.pid, 'SIGKILL');
  });
  assert.equal(found.length, 1, `exactly the seeded orphan: ${JSON.stringify(found)}`);
  assert.equal(found[0].comm, 'sleep');
  assert.equal(found[0].sid, found[0].pid, 'it leads its own session: setsid took it out of every process group of the test');
  process.kill(found[0].pid, 'SIGKILL');
  const result = await scanUntilClean({ marker: mine }, 5);
  assert.deepEqual(result.leftovers, []);
});

/** Runs `fn` counting every element an array iterator (spread, for-of) yields; throws when the count passes `limit`. Deterministic: no clock. */
function countIterations(fn, limit) {
  const original = Array.prototype[Symbol.iterator];
  let count = 0;
  Array.prototype[Symbol.iterator] = function counted() {
    const iterator = original.call(this);
    return {
      next() {
        const step = iterator.next();
        if (!step.done && (count += 1) > limit) throw new Error(`more than ${limit} iterations`);
        return step;
      },
      [Symbol.iterator]() { return this; },
    };
  };
  try {
    fn();
  } finally {
    Array.prototype[Symbol.iterator] = original;
  }
  return count;
}

test('findLeftovers is linear: the work grows with the number of processes, not with its square (D5)', () => {
  const tableOf = (count) => [P(1, 0), ...Array.from({ length: count }, (_, i) => P(1000 + i, 1, { environ: marked() }))];
  const SMALL = 5000;
  const LARGE = 30000;
  const PER_PROCESS_BUDGET = 20;
  const small = tableOf(SMALL);
  const large = tableOf(LARGE);
  let found;
  const smallWork = countIterations(() => find(small), PER_PROCESS_BUDGET * SMALL);
  const largeWork = countIterations(() => { found = find(large); }, PER_PROCESS_BUDGET * LARGE);
  assert.equal(found.length, LARGE);
  assert.ok(largeWork / smallWork < (LARGE / SMALL) * 1.5, `work grew ${largeWork / smallWork}x for ${LARGE / SMALL}x the processes`);
});

test('the zombie scope has one default, marked, in the CLI and in findLeftovers', () => {
  assert.equal(parseArgs(['--marker', 'A=x']).zombies, 'marked');
  const z = P(51, 20, { state: 'Z', cmdline: '' });
  assert.deepEqual(find([P(20, 1), z], { uid: USER }), [], 'findLeftovers: an unrelated zombie is not counted by default');
  assert.deepEqual(pidsOf(find([P(20, 1), z], { zombies: 'all' })), [51]);
});

test('an environment cut by the read cap never matches a marker: a cut "FAMILIAR_RUN=r1" is not run r1', () => {
  const { MAX_ENVIRON_BYTES } = require('../procscan');
  const filler = `PAD=${'x'.repeat(MAX_ENVIRON_BYTES - 'FAMILIAR_RUN=r1'.length - 'PAD='.length - 1)}`;
  const block = Buffer.from(`${filler}\u0000FAMILIAR_RUN=r10\u0000`).subarray(0, MAX_ENVIRON_BYTES);
  assert.equal(block.length, MAX_ENVIRON_BYTES);
  assert.equal(parseEnviron(block).get('FAMILIAR_RUN'), undefined, 'the cut entry is dropped');
  assert.equal(parseEnviron(Buffer.from('A=1\u0000FAMILIAR_RUN=r1\u0000')).get('FAMILIAR_RUN'), 'r1', 'a complete block keeps its last entry');
  assert.equal(parseEnviron(Buffer.from('A=1\u0000B=2'), 7).get('B'), undefined, 'the cap is a parameter: a block that fills it loses the last entry');
  const root = scratchDir('procfs-cap');
  fs.mkdirSync(path.join(root, '7'));
  fs.writeFileSync(path.join(root, '7', 'stat'), '7 (sleep) S 1 7 7 0');
  fs.writeFileSync(path.join(root, '7', 'status'), 'Uid:\t1000\t1000\t1000\t1000\n');
  fs.writeFileSync(path.join(root, '7', 'environ'), Buffer.concat([Buffer.from(`${filler}\u0000FAMILIAR_RUN=r10\u0000`)]));
  const proc = readProcess(7, root);
  assert.equal(proc.environ.get('FAMILIAR_RUN'), undefined);
  assert.deepEqual(find([proc], { marker: { name: 'FAMILIAR_RUN', value: 'r1' } }), [], 'run r1 does not own the process of run r10');
});
