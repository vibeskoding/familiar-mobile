'use strict';
// Config, ids and clock, job records and their rows, scenarios, transcript writer and the socket framing.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { resolveConfig, DEFAULTS } = require('../src/config');
const { createSource, uuidFrom } = require('../src/determinism');
const { createStore, alive, isJobId, shortIdOf } = require('../src/store');
const { toRow } = require('../src/rows');
const { validateScenario, loadScenario, chooseScenarioName, listScenarios } = require('../src/scenario');
const { createTranscript, lastUuidOf, transcriptPath } = require('../src/transcript');
const { createReader, MAX_LINE_BYTES } = require('../src/ipc');
const { buildPayload, EVENTS } = require('../src/payloads');
const { validateHookPayload, validateTranscriptRow } = require('../../contract/validate');
const { scratchDir } = require('../../test/scratch');

test('config: defaults, overrides, and a bad number or scenario name is refused', () => {
  const c = resolveConfig({}, '/home/u');
  assert.deepEqual([c.configDir, c.stateDir, c.version, c.timeScale, c.dialogTimeoutMs, c.maxLifetimeMs], ['/home/u/.claude', '/home/u/.fake-claude', DEFAULTS.version, 1, 300000, 900000]);
  const o = resolveConfig({ CLAUDE_CONFIG_DIR: '/c', FAKE_CLAUDE_STATE: '/s', FAKE_CLAUDE_TIME_SCALE: '0', FAKE_CLAUDE_VERSION: '9.9.9', FAKE_CLAUDE_SCENARIO: 'approve-rm', FAKE_CLAUDE_SEED: 'x' }, '/home/u');
  assert.deepEqual([o.configDir, o.stateDir, o.timeScale, o.version, o.scenario, o.seed], ['/c', '/s', 0, '9.9.9', 'approve-rm', 'x']);
  for (const bad of ['-1', 'abc', 'NaN', 'Infinity']) assert.throws(() => resolveConfig({ FAKE_CLAUDE_TIME_SCALE: bad }), /must be a number/, bad);
  assert.equal(resolveConfig({ FAKE_CLAUDE_TIME_SCALE: '' }).timeScale, 1, 'empty means unset');
  assert.deepEqual([resolveConfig({}, '/h').attachTimeoutMs, resolveConfig({ FAKE_CLAUDE_ATTACH_TIMEOUT_S: '0.5' }, '/h').attachTimeoutMs], [10000, 500]);
  assert.throws(() => resolveConfig({ FAKE_CLAUDE_ATTACH_TIMEOUT_S: '-3' }), /must be a number/);
  for (const bad of ['../x', 'A', 'a b', '', '1a', 'a'.repeat(42)]) assert.throws(() => resolveConfig({ FAKE_CLAUDE_SCENARIO: bad }), /scenario name/, JSON.stringify(bad));
  assert.doesNotThrow(() => resolveConfig({ FAKE_CLAUDE_SCENARIO: 'a'.repeat(41) }));
});

test('config: the scenario folder defaults to the shipped one; a custom one must be absolute; the trust file is in the state folder', () => {
  assert.equal(resolveConfig({}, '/h').scenarioDir, path.join(__dirname, '..', 'scenarios'));
  assert.equal(resolveConfig({ FAKE_CLAUDE_SCENARIO_DIR: '/custom' }, '/h').scenarioDir, '/custom');
  assert.equal(resolveConfig({ FAKE_CLAUDE_SCENARIO_DIR: '' }, '/h').scenarioDir, path.join(__dirname, '..', 'scenarios'));
  for (const bad of ['relative/dir', '../x', '/a\0b']) assert.throws(() => resolveConfig({ FAKE_CLAUDE_SCENARIO_DIR: bad }), /absolute path/, JSON.stringify(bad));
  assert.equal(resolveConfig({ FAKE_CLAUDE_STATE: '/s' }, '/h').trustFile, '/s/trusted-folders');
});

test('determinism: a seed repeats ids and timestamps exactly, another seed differs, no seed is random', () => {
  const a = createSource('seed');
  const b = createSource('seed');
  assert.deepEqual([a.uuid(), a.token('t_'), a.now(), a.now()], [b.uuid(), b.token('t_'), b.now(), b.now()]);
  assert.notEqual(createSource('other').uuid(), createSource('seed').uuid());
  assert.match(createSource('s').uuid(), /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
  const clock = createSource('s');
  assert.equal(clock.now() + 1000, clock.now(), 'one second per call');
  const random = createSource(undefined);
  assert.notEqual(random.uuid(), random.uuid());
  assert.ok(Math.abs(random.now() - Date.now()) < 1000);
  assert.equal(uuidFrom(Buffer.alloc(16))[14], '4');
});

test('store: records are read, listed oldest first, found by job id or newest session id; damage is skipped', () => {
  const dir = scratchDir('store');
  const store = createStore(path.join(dir, 'sessions'));
  assert.deepEqual(store.list(), []);
  assert.equal(store.get('abcdef12'), undefined);
  assert.equal(store.get(''), undefined);
  store.save({ id: 'bbbbbbbb', sessionId: 's-1', startedAt: 2, state: 'done' });
  store.save({ id: 'aaaaaaaa', sessionId: 's-1', startedAt: 1, state: 'done' });
  store.save({ id: 'cccccccc', sessionId: 's-2', startedAt: 3, state: 'done' });
  fs.writeFileSync(path.join(dir, 'sessions', 'dddddddd.json'), '{broken');
  fs.writeFileSync(path.join(dir, 'sessions', 'not-a-job.json'), '{}');
  assert.deepEqual(store.list().map((r) => r.id), ['aaaaaaaa', 'bbbbbbbb', 'cccccccc']);
  assert.equal(store.get('aaaaaaaa').startedAt, 1);
  assert.equal(store.get('s-1').id, 'bbbbbbbb', 'the newest job of a session');
  assert.throws(() => store.save({ id: 'xx', sessionId: 's' }), /valid job id/);
  assert.equal(store.update('aaaaaaaa', (r) => ({ ...r, state: 'stopped' })).state, 'stopped');
  assert.equal(store.get('aaaaaaaa').state, 'stopped');
  assert.equal(store.update('aaaaaaaa', (r) => { r.name = 'n'; }).name, 'n', 'mutating in place also saves');
  store.remove('aaaaaaaa');
  assert.equal(store.get('aaaaaaaa'), undefined);
  assert.equal(fs.readdirSync(path.join(dir, 'sessions')).some((f) => f.endsWith('.tmp')), false, 'no temporary file is left');
});

test('job ids: 6 to 64 lowercase hex digits; the short id is the first 8 characters of the session id', () => {
  for (const good of ['abcdef', 'a'.repeat(64), '0123abcd']) assert.equal(isJobId(good), true, good);
  for (const bad of ['abcde', 'a'.repeat(65), 'ABCDEF12', 'abcdefg1', '', null, 5]) assert.equal(isJobId(bad), false, String(bad));
  assert.equal(shortIdOf('e9f6747c-659d-425e-bff8-341d0f9d65d7'), 'e9f6747c');
  assert.equal(alive(process.pid), true);
  assert.equal(alive(0), false);
  assert.equal(alive(-1), false);
  assert.equal(alive(undefined), false);
  assert.equal(alive(2 ** 22 + 12345), false);
});

test('rows: a live job shows pid and a status by state; a dead one loses pid and status, and a live state becomes stopped', () => {
  const base = { kind: 'background', id: 'abc12345', sessionId: 'u', cwd: '/w', startedAt: 1, name: 'n' };
  const live = () => true;
  const dead = () => false;
  assert.deepEqual(toRow({ ...base, state: 'working', pid: 7 }, live), { ...base, state: 'working', pid: 7, status: 'busy' });
  assert.deepEqual(toRow({ ...base, state: 'done', pid: 7 }, live), { ...base, state: 'done', pid: 7, status: 'idle' });
  assert.deepEqual(toRow({ ...base, state: 'blocked', pid: 7, waitingFor: 'input needed' }, live), { ...base, state: 'blocked', pid: 7, status: 'waiting', waitingFor: 'input needed' });
  assert.deepEqual(toRow({ ...base, state: 'working', pid: 7 }, dead), { ...base, state: 'stopped' });
  assert.deepEqual(toRow({ ...base, state: 'blocked', pid: 7, waitingFor: 'x' }, dead), { ...base, state: 'stopped' });
  assert.deepEqual(toRow({ ...base, state: 'done', pid: 7, status: 'idle' }, dead), { ...base, state: 'done' });
  assert.deepEqual(toRow({ ...base, state: 'stopped' }, dead), { ...base, state: 'stopped' });
  assert.deepEqual(toRow({ ...base, state: 'failed', pid: 7 }, live), { ...base, state: 'failed', pid: 7 }, 'an unmapped state has no status');
  assert.equal('fake' in toRow({ ...base, state: 'done', fake: { prompt: 'secret' } }, dead), false, 'private fields never leave');
  const interactive = { kind: 'interactive', sessionId: 'u', cwd: '/w', startedAt: 1, pid: 5, status: 'busy', extra: 1 };
  assert.deepEqual(toRow(interactive, dead), { kind: 'interactive', sessionId: 'u', cwd: '/w', startedAt: 1, pid: 5, status: 'busy' });
});

test('scenarios: every shipped file is valid and named after its file; the catalogue is the documented one', () => {
  assert.deepEqual(listScenarios(), ['agents', 'approve-rm', 'busy', 'compaction', 'context-62', 'context-96', 'disconnect', 'echo', 'edit', 'long-work', 'plan', 'question']);
  for (const name of listScenarios()) assert.equal(loadScenario(name).name, name);
});

test('scenarios: each invalid shape is refused with the step named', () => {
  const doc = (steps, extra = {}) => ({ schema: 1, name: 'x', permissionMode: 'default', steps, ...extra });
  assert.doesNotThrow(() => validateScenario(doc([{ op: 'say', text: 'a' }]), 'x'));
  assert.throws(() => validateScenario({ ...doc([{ op: 'say', text: 'a' }]), schema: 2 }, 'x'), /schema/);
  assert.throws(() => validateScenario(doc([{ op: 'say', text: 'a' }]), 'y'), /name field/);
  assert.throws(() => validateScenario(doc([{ op: 'say', text: 'a' }], { permissionMode: 'root' }), 'x'), /permissionMode/);
  assert.throws(() => validateScenario(doc([]), 'x'), /steps/);
  assert.throws(() => validateScenario(doc(Array(2001).fill({ op: 'say', text: 'a' })), 'x'), /steps/);
  assert.throws(() => validateScenario(doc([{ op: 'rm' }]), 'x'), /step 0/);
  assert.throws(() => validateScenario(doc([{ op: 'say', text: 1 }]), 'x'), /step 0/);
  assert.throws(() => validateScenario(doc([{ op: 'say', text: 'a' }, { op: 'tool', name: 'B', input: {}, permission: 'sometimes', result: '' }]), 'x'), /step 1/);
  assert.throws(() => validateScenario(doc([{ op: 'numbered', count: 1001, everyMs: 0, text: 't' }]), 'x'), /step 0/);
  assert.doesNotThrow(() => validateScenario(doc([{ op: 'numbered', count: 1000, everyMs: 0, text: 't' }]), 'x'));
  assert.throws(() => validateScenario(doc([{ op: 'sleep', ms: -1 }]), 'x'), /step 0/);
  assert.throws(() => validateScenario(doc([{ op: 'ask', questions: [] }]), 'x'), /step 0/);
  assert.throws(() => validateScenario(doc([{ op: 'compact', trigger: 'sometimes', preTokens: 1, postTokens: 0, summary: 's' }]), 'x'), /step 0/);
  assert.doesNotThrow(() => validateScenario(doc([{ op: 'compact', trigger: 'auto', preTokens: 10, postTokens: 10, summary: 's' }]), 'x'), 'no tokens freed is allowed');
  assert.throws(() => validateScenario(doc([{ op: 'compact', trigger: 'auto', preTokens: 10, postTokens: 11, summary: 's' }]), 'x'), /step 0/, 'a compaction cannot grow the context');
  assert.throws(() => validateScenario(doc([{ op: 'compact', trigger: 'auto', preTokens: 10, summary: 's' }]), 'x'), /step 0/, 'postTokens is required');
  assert.throws(() => validateScenario(doc([{ op: 'compact', trigger: 'auto', preTokens: 10, postTokens: 1, durationMs: -1, summary: 's' }]), 'x'), /step 0/);
  assert.throws(() => validateScenario(null, 'x'), /schema/);
  assert.doesNotThrow(() => validateScenario(doc([{ op: 'say', text: 'a' }], { trustsCwd: true }), 'x'));
  assert.doesNotThrow(() => validateScenario(doc([{ op: 'say', text: 'a' }], { trustsCwd: false }), 'x'));
  for (const bad of ['yes', 1, null]) assert.throws(() => validateScenario(doc([{ op: 'say', text: 'a' }], { trustsCwd: bad }), 'x'), /trustsCwd/, String(bad));
  assert.equal(loadScenario('echo').trustsCwd, undefined, 'shipped scenarios do not trust their folder');
  assert.throws(() => loadScenario('../etc/passwd'), /not a scenario name/);
  assert.throws(() => loadScenario('nope'), /unknown scenario/);
});

test('scenario choice: the environment beats the control file beats echo', () => {
  const dir = scratchDir('scenario-choice');
  const config = { scenario: undefined, scenarioFile: path.join(dir, 'scenario') };
  assert.equal(chooseScenarioName(config), 'echo');
  fs.writeFileSync(config.scenarioFile, ' plan \n');
  assert.equal(chooseScenarioName(config), 'plan');
  assert.equal(chooseScenarioName({ ...config, scenario: 'question' }), 'question');
  fs.writeFileSync(config.scenarioFile, '\n');
  assert.equal(chooseScenarioName(config), 'echo', 'an empty control file is no choice');
});

test('transcript: rows chain by parentUuid, one message spans rows with one id, and every row satisfies the contract', () => {
  const dir = scratchDir('transcript');
  const source = createSource('t');
  const file = transcriptPath(dir, '/w/my repo', 'sess-1');
  assert.ok(file.endsWith(path.join('projects', '-w-my-repo', 'sess-1.jsonl')));
  const t = createTranscript({ file, sessionId: 'sess-1', cwd: '/w/my repo', version: '2.1.348', source });
  const first = t.user('hi', 'p1');
  const rows = t.assistant([{ type: 'thinking', thinking: '' }, { type: 'text', text: 'ok' }]);
  const call = t.toolUse('Bash', { command: 'ls' });
  const result = t.toolResult(call.id, 'out', { toolUseResult: { stdout: 'out' }, permissionDecision: { decision: 'accept' }, sourceUuid: call.rowUuid });
  t.title('name');
  t.lastPrompt('hi');
  const written = fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l));
  assert.equal(written.length, 7);
  assert.equal(rows[0].message.id, rows[1].message.id);
  assert.equal(rows[0].parentUuid, first.uuid);
  assert.equal(rows[1].parentUuid, rows[0].uuid);
  assert.equal(result.parentUuid, call.rowUuid);
  assert.equal(written.find((r) => r.type === 'last-prompt').leafUuid, result.uuid);
  assert.deepEqual(written.flatMap((r) => validateTranscriptRow(r)), []);
  assert.equal(written[0].parentUuid, null);
  assert.equal(lastUuidOf(file), result.uuid, 'a reopened transcript continues the chain');
  const again = createTranscript({ file, sessionId: 'sess-1', cwd: '/w/my repo', version: '2.1.348', source });
  assert.equal(again.user('more').parentUuid, result.uuid);
});

test('transcript: lastUuidOf copes with a missing file, an empty file and a cut last line', () => {
  const dir = scratchDir('last-uuid');
  assert.equal(lastUuidOf(path.join(dir, 'none.jsonl')), null);
  fs.writeFileSync(path.join(dir, 'empty.jsonl'), '');
  assert.equal(lastUuidOf(path.join(dir, 'empty.jsonl')), null);
  fs.writeFileSync(path.join(dir, 'cut.jsonl'), '{"uuid":"keep"}\n{"uuid":"cut-off');
  assert.equal(lastUuidOf(path.join(dir, 'cut.jsonl')), 'keep');
  const long = `{"uuid":"head"}\n${JSON.stringify({ uuid: 'tail', pad: 'x'.repeat(70000) })}\n`;
  fs.writeFileSync(path.join(dir, 'long.jsonl'), long);
  assert.equal(lastUuidOf(path.join(dir, 'long.jsonl')), null, 'a last row longer than the 64 KiB tail window cannot be read: no parent');
});

test('transcript: compaction writes a boundary and a summary; moveTo rewrites the cwd and removes the old file', () => {
  const dir = scratchDir('transcript-move');
  const file = transcriptPath(dir, '/old', 's2');
  const t = createTranscript({ file, sessionId: 's2', cwd: '/old', version: '2', source: createSource('m') });
  t.user('hi');
  t.compact({ trigger: 'manual', preTokens: 50, postTokens: 20, durationMs: 7, summary: 'sum' });
  const moved = t.moveTo(dir, '/new/dir');
  assert.equal(fs.existsSync(file), false);
  const rows = fs.readFileSync(moved, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l));
  assert.deepEqual(rows.map((r) => r.cwd), ['/new/dir', '/new/dir', '/new/dir']);
  assert.deepEqual([rows[1].subtype, rows[1].compactMetadata, rows[2].isCompactSummary], ['compact_boundary', { trigger: 'manual', preTokens: 50, postTokens: 20, cumulativeDroppedTokens: 30, durationMs: 7 }, true]);
  assert.deepEqual([rows[1].parentUuid, rows[1].logicalParentUuid, rows[1].level, rows[1].content], [null, rows[0].uuid, 'info', 'Conversation compacted'], 'as the real CLI wrote it (SPK-43)');
  assert.deepEqual([rows[2].parentUuid, rows[2].isVisibleInTranscriptOnly], [rows[1].uuid, true]);
  assert.match(rows[2].message.content, /^This session is being continued from a previous conversation that ran out of context\..*Summary:\nsum$/s);
});

test('payloads: every builder produces a schema-valid payload; an unknown event is a programming error', () => {
  const session = { sessionId: 's', cwd: '/w' };
  const turn = { promptId: 'p', permissionMode: 'default' };
  const fields = { source: 'startup', reason: 'other', toolName: 'Bash', toolInput: { command: 'ls' }, toolUseId: 'toolu_1', toolResponse: { stdout: '' }, durationMs: 3, lastAssistantMessage: 'm' };
  for (const event of EVENTS) {
    const payload = buildPayload(event, session, '/t.jsonl', turn, fields);
    assert.equal(payload.hook_event_name, event);
    assert.deepEqual(validateHookPayload(payload), [], event);
  }
  assert.throws(() => buildPayload('Nope', session, '/t', turn), /no payload builder/);
  assert.equal('prompt_id' in buildPayload('SessionStart', session, '/t', undefined, fields), false, 'SessionStart is outside any prompt turn');
  const notification = buildPayload('Notification', session, '/t', turn, fields);
  assert.deepEqual(Object.keys(notification).sort(), ['cwd', 'hook_event_name', 'message', 'notification_type', 'prompt_id', 'session_id', 'transcript_path'], 'the real Notification carries the prompt id and no turn context');
  assert.equal(buildPayload('SessionEnd', session, '/t', undefined, { ...fields, promptId: 'p9' }).prompt_id, 'p9');
  assert.equal('prompt_id' in buildPayload('SessionEnd', session, '/t', undefined, { ...fields, promptId: undefined }), false, 'no prompt ran, so no prompt id');
});

test('ipc framing: messages are split on newlines across chunks; a bad line or an overlong one stops the reader', () => {
  const messages = [];
  const errors = [];
  const read = createReader((m) => messages.push(m), (e) => errors.push(e.message));
  read(Buffer.from('{"t":"a"}\n{"t":'));
  read(Buffer.from('"b","n":1}\n'));
  assert.deepEqual(messages, [{ t: 'a' }, { t: 'b', n: 1 }]);
  read(Buffer.from('not json\n'));
  assert.equal(errors.length, 1);
  read(Buffer.from('{"t":"never"}\n'));
  assert.equal(messages.length, 2, 'after a failure nothing more is delivered');
  for (const bad of ['[]\n', '{"x":1}\n', '{"t":5}\n', 'null\n']) {
    const e = [];
    createReader(() => {}, (err) => e.push(err.message))(Buffer.from(bad));
    assert.equal(e.length, 1, JSON.stringify(bad));
  }
  const long = [];
  createReader(() => {}, (err) => long.push(err.message))(Buffer.alloc(MAX_LINE_BYTES + 1, 0x61));
  assert.deepEqual(long, ['message line too long']);
  const exact = [];
  createReader(() => {}, (err) => exact.push(err.message))(Buffer.alloc(MAX_LINE_BYTES, 0x61));
  assert.deepEqual(exact, [], 'a partial line at exactly the cap is still waiting for its newline');
});

test('isWorkerOf: only a process whose command line ends with `__worker <id>` is that job\'s worker (S3)', () => {
  const { isWorkerOf, isWorkerAlive } = require('../src/store');
  const root = scratchDir('worker-identity');
  const proc = (pid, argv) => {
    fs.mkdirSync(path.join(root, String(pid)));
    fs.writeFileSync(path.join(root, String(pid), 'cmdline'), `${argv.join('\u0000')}\u0000`);
  };
  proc(10, ['/usr/bin/node', '/opt/claude', '__worker', 'abc12345']);
  proc(11, ['/usr/bin/node', '/opt/claude', '__worker', 'abc12345', 'extra']);
  proc(12, ['sleep', '60']);
  proc(13, ['/usr/bin/node', '/opt/claude', '__worker', 'abc123456']);
  proc(14, ['__worker']);
  proc(15, ['/usr/bin/node', '/opt/claude', 'attach', 'abc12345']);
  assert.equal(isWorkerOf(10, 'abc12345', root), true);
  for (const pid of [11, 12, 13, 14, 15]) assert.equal(isWorkerOf(pid, 'abc12345', root), false, String(pid));
  for (const bad of [0, -1, 1.5, NaN, undefined, null, '10']) assert.equal(isWorkerOf(bad, 'abc12345', root), false, String(bad));
  assert.equal(isWorkerOf(999, 'abc12345', root), false, 'no such process');
  assert.equal(isWorkerOf(10, 'other', root), false);
  assert.equal(isWorkerAlive({ pid: process.pid, id: 'abc12345' }), false, 'a live process that is not the worker');
  assert.equal(isWorkerAlive({ id: 'abc12345' }), false);
});

test('dialogs.close() cancels the open dialog and makes every later open() reject with the reason (D1)', async () => {
  const { createDialogs } = require('../src/dialogs');
  const dialogs = createDialogs({ timeoutMs: 60000, newId: () => 'd1', onChange: () => {} });
  const open = dialogs.open({ kind: 'permission', tool: 'Bash', input: {} });
  dialogs.close(new Error('stopping'));
  assert.deepEqual(await open, { behavior: 'deny', source: 'cancelled' });
  assert.equal(dialogs.pending(), null);
  await assert.rejects(async () => dialogs.open({ kind: 'permission', tool: 'Bash', input: {} }), /stopping/);
  assert.equal(dialogs.answer('d1', { behavior: 'allow' }), false);
});
