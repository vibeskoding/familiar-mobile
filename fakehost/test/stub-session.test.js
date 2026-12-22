'use strict';
// The stub as a whole, on this machine: real processes, real files, no container. Each test uses its own sandbox and ends with
// the zero-leftover check of the sandbox (cleanup fails the test if any process of the stub is still alive).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { attachIdFrom } = require('../../conformance/reference/model');
const { validateAgentRow, validateHookPayload, validateTranscriptRow } = require('../contract/validate');
const { createSandbox, readJsonl, waitFor, writeScript, CLAUDE_BIN } = require('./support');

const ANSWER_ALLOW = '1';
const lines = (text) => text.split('\n').filter(Boolean);
const ANSWER_DENY = 'n';

/** Settings with one hook per event that records its payload and optionally prints a decision. */
function installHooks(box, events, decisions = {}) {
  const hooksDir = path.join(box.root, 'hooks');
  const hooks = {};
  for (const event of events) {
    const out = path.join(box.root, 'payloads', event);
    const reply = decisions[event] ? `printf '%s' '${JSON.stringify(decisions[event])}'` : ':';
    const script = writeScript(path.join(hooksDir, `${event}.sh`), `mkdir -p "${out}"\ncat > "${out}/$$.json"\n${reply}`);
    hooks[event] = [{ hooks: [{ type: 'command', command: script }] }];
  }
  fs.writeFileSync(path.join(box.dirs.config, 'settings.json'), JSON.stringify({ hooks }));
  return (event) => (fs.existsSync(path.join(box.root, 'payloads', event)) ? fs.readdirSync(path.join(box.root, 'payloads', event)).map((f) => JSON.parse(fs.readFileSync(path.join(box.root, 'payloads', event, f), 'utf8'))) : []);
}

const permissionAllow = { hookSpecificOutput: { hookEventName: 'PermissionRequest', decision: { behavior: 'allow' } } };
const permissionDeny = { hookSpecificOutput: { hookEventName: 'PermissionRequest', decision: { behavior: 'deny', message: 'not on a phone' } } };

async function startJob(box, scenario, prompt = 'go', extra = []) {
  const { code, stdout, stderr } = await box.run(['--bg', ...extra, '--', prompt], { env: { FAKE_CLAUDE_SCENARIO: scenario } });
  assert.equal(code, 0, stderr);
  const id = attachIdFrom(stdout);
  assert.ok(id, `attach id in: ${stdout}`);
  return id;
}

const rowOf = async (box, id) => (await box.rows()).find((r) => r.id === id);
const waitState = (box, id, state) => waitFor(async () => { const r = await rowOf(box, id); return r && r.state === state ? r : false; }, { what: `job ${id} in state ${state}` });
const sessionIdOf = (box, id) => JSON.parse(fs.readFileSync(path.join(box.dirs.state, 'sessions', `${id}.json`), 'utf8')).sessionId;
const allRows = (box, id) => box.transcriptsOf(sessionIdOf(box, id)).flatMap(readJsonl);
const toolResult = (rows) => rows.find((r) => r.type === 'user' && Array.isArray(r.message.content) && r.message.content[0].type === 'tool_result');

test('--version prints the pinned CLI version and honours FAKE_CLAUDE_VERSION', async (t) => {
  const box = createSandbox('version');
  t.after(box.cleanup);
  assert.equal((await box.run(['--version'])).stdout, '2.1.348 (Claude Code)\n');
  assert.equal((await box.run(['--version'], { env: { FAKE_CLAUDE_VERSION: '2.1.353' } })).stdout, '2.1.353 (Claude Code)\n');
});

test('an unknown verb is a usage error and a bad knob is refused', async (t) => {
  const box = createSandbox('usage');
  t.after(box.cleanup);
  const unknown = await box.run(['frobnicate']);
  assert.equal(unknown.code, 2);
  assert.match(unknown.stderr, /unsupported command/);
  assert.equal((await box.run(['--bg', '--nope', '--', 'x'])).code, 2);
  assert.equal((await box.run(['stop'])).code, 2);
  assert.equal((await box.run(['stop', 'abcdef12'])).code, 1, 'an unknown id is refused, not a crash');
  const bad = await box.run(['--version'], { env: { FAKE_CLAUDE_TIME_SCALE: '-1' } });
  assert.notEqual(bad.code, 0);
});

test('echo: the prompt reaches received.txt and the transcript untouched, and every record matches the contract schema', async (t) => {
  const box = createSandbox('echo');
  t.after(box.cleanup);
  const prompt = 'héllo 👋🏽 مرحبا\nsecond line';
  const start = await box.run(['--bg', '--name', 'my job', '--', prompt], { env: { FAKE_CLAUDE_SCENARIO: 'echo' } });
  assert.match(start.stdout, /^backgrounded · [0-9a-f]{8} · my job\n {2}claude agents {13}list sessions\n/);
  const id = attachIdFrom(start.stdout);
  const row = await waitState(box, id, 'done');
  assert.deepEqual([row.kind, row.name, row.status, row.cwd], ['background', 'my job', 'idle', box.dirs.project]);
  assert.ok(Number.isInteger(row.pid), 'a finished job keeps its process while idle (observed F6)');
  assert.deepEqual(validateAgentRow(row), []);
  assert.equal(fs.readFileSync(box.receivedFile, 'utf8'), `${prompt}\n`);
  const rows = allRows(box, id);
  assert.deepEqual(rows.filter((r) => r.type === 'user').map((r) => r.message.content), [prompt]);
  assert.equal(rows.find((r) => r.type === 'assistant').message.content[0].text, 'ok');
  assert.deepEqual(rows.flatMap((r) => validateTranscriptRow(r)), []);
  const chat = rows.filter((r) => r.uuid);
  chat.slice(1).forEach((r, i) => assert.equal(r.parentUuid, chat[i].uuid, 'rows are chained by parentUuid'));
});

test('stop leaves a stopped row without pid or status; respawn wakes it; rm removes it', async (t) => {
  const box = createSandbox('lifecycle');
  t.after(box.cleanup);
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  assert.equal((await box.run(['stop', id])).stdout, `stopped · ${id}\n`);
  const stopped = await rowOf(box, id);
  assert.deepEqual([stopped.state, 'pid' in stopped, 'status' in stopped], ['stopped', false, false]);
  assert.equal((await box.run(['respawn', id])).code, 0);
  const awake = await waitState(box, id, 'done');
  assert.ok(awake.pid);
  assert.equal((await box.run(['respawn', id])).code, 1, 'a running job cannot be respawned');
  assert.equal((await box.run(['rm', id])).stdout, `removed · ${id}\n`);
  assert.equal(await rowOf(box, id), undefined);
});

test('agents without --all lists live jobs only', async (t) => {
  const box = createSandbox('agents');
  t.after(box.cleanup);
  const live = await startJob(box, 'echo');
  const gone = await startJob(box, 'echo', 'other');
  await waitState(box, live, 'done');
  await waitState(box, gone, 'done');
  await box.run(['stop', gone]);
  const shown = JSON.parse((await box.run(['agents', '--json'])).stdout).map((r) => r.id);
  assert.deepEqual(shown, [live]);
  assert.equal(JSON.parse((await box.run(['agents', '--json', '--all'])).stdout).length, 2);
});

test('logs prints the raw terminal stream of the job', async (t) => {
  const box = createSandbox('logs');
  t.after(box.cleanup);
  const id = await startJob(box, 'echo', 'hello logs');
  await waitState(box, id, 'done');
  const { stdout } = await box.run(['logs', id]);
  assert.match(stdout, /\x1b\[2K> hello logs\r\n/);
  assert.match(stdout, /\x1b\[2Kok\r\n/);
});

test('approve-rm answered by a hook: hooks fire in order with schema-valid payloads and the tool runs', async (t) => {
  const box = createSandbox('hook-allow');
  t.after(box.cleanup);
  const seen = installHooks(box, ['SessionStart', 'PreToolUse', 'PermissionRequest', 'PostToolUse', 'Stop', 'SessionEnd'], { PermissionRequest: permissionAllow });
  const id = await startJob(box, 'approve-rm');
  await waitState(box, id, 'done');
  const calls = readJsonl(box.hookLog).filter((h) => h.job === id).map((h) => h.event);
  assert.deepEqual(calls, ['SessionStart', 'PreToolUse', 'PermissionRequest', 'PostToolUse', 'Stop']);
  for (const event of ['SessionStart', 'PreToolUse', 'PermissionRequest', 'PostToolUse', 'Stop']) {
    const [payload] = seen(event);
    assert.deepEqual(validateHookPayload(payload), [], event);
  }
  const [request] = seen('PermissionRequest');
  assert.deepEqual([request.tool_name, request.tool_input.command, 'tool_use_id' in request], ['Bash', 'rm -rf build', false], 'PermissionRequest carries no tool_use_id (F3)');
  const result = toolResult(allRows(box, id));
  assert.equal(result.permissionDecision.decision, 'accept');
  assert.equal(result.permissionDecision.source, 'hook');
  assert.notEqual(result.message.content[0].is_error, true);
  assert.equal(readJsonl(box.hookLog).find((h) => h.event === 'PermissionRequest').decision, 'allow');
});

test('approve-rm denied by a hook: the tool result is an error carrying the reason, and there is no PostToolUse', async (t) => {
  const box = createSandbox('hook-deny');
  t.after(box.cleanup);
  const seen = installHooks(box, ['PreToolUse', 'PermissionRequest', 'PostToolUse'], { PermissionRequest: permissionDeny });
  const id = await startJob(box, 'approve-rm');
  await waitState(box, id, 'done');
  const result = toolResult(allRows(box, id));
  assert.equal(result.message.content[0].is_error, true);
  assert.match(result.message.content[0].content, /rejected\. not on a phone$/);
  assert.equal(result.permissionDecision.decision, 'reject');
  assert.deepEqual(seen('PostToolUse'), []);
});

test('approve-rm with no hook decision opens a dialog: the row is blocked, and the terminal answers it', async (t) => {
  const box = createSandbox('dialog');
  t.after(box.cleanup);
  const id = await startJob(box, 'approve-rm');
  const blocked = await waitState(box, id, 'blocked');
  assert.deepEqual([blocked.status, blocked.waitingFor], ['waiting', 'permission prompt']);
  assert.deepEqual(validateAgentRow(blocked), []);
  const attached = await box.run(['attach', id], { input: ANSWER_ALLOW });
  assert.equal(attached.code, 0);
  await waitState(box, id, 'done');
  const events = readJsonl(box.tuiLog).filter((e) => e.job === id);
  const keys = events.filter((e) => e.k === 'dialog-input');
  assert.equal(keys.length, 1);
  assert.deepEqual([keys[0].dialogKind, keys[0].input, keys[0].hex], ['permission', 'key', '31']);
  const result = toolResult(allRows(box, id));
  assert.deepEqual([result.permissionDecision.decision, result.permissionDecision.source], ['accept', 'user_temporary']);
});

test('a dialog answered with n is denied; one nobody answers is denied after its timeout', async (t) => {
  const box = createSandbox('dialog-deny', { FAKE_CLAUDE_DIALOG_TIMEOUT_S: '0.3' });
  t.after(box.cleanup);
  const first = await startJob(box, 'approve-rm');
  await waitState(box, first, 'blocked');
  await box.run(['attach', first], { input: ANSWER_DENY });
  await waitState(box, first, 'done');
  assert.equal(toolResult(allRows(box, first)).message.content[0].is_error, true);
  const second = await startJob(box, 'approve-rm', 'again');
  await waitState(box, second, 'done');
  assert.equal(toolResult(allRows(box, second)).permissionDecision.decision, 'reject', 'timeout denies');
});

test('a Notification hook fires while a dialog is pending', async (t) => {
  const box = createSandbox('notification');
  t.after(box.cleanup);
  const seen = installHooks(box, ['Notification']);
  const id = await startJob(box, 'approve-rm');
  await waitState(box, id, 'blocked');
  await waitFor(() => seen('Notification').length === 1, { what: 'Notification hook' });
  const [payload] = seen('Notification');
  assert.deepEqual(validateHookPayload(payload), []);
  assert.equal(payload.notification_type, 'permission_prompt');
});

test('question: a hook answers with updatedInput.answers; without one the terminal picks an option', async (t) => {
  const box = createSandbox('question');
  t.after(box.cleanup);
  const questions = [{ question: 'Pick a colour?', header: 'Colour', multiSelect: false, options: [{ label: 'Red', description: 'Choose Red' }, { label: 'Blue', description: 'Choose Blue' }] }];
  const byHook = { hookSpecificOutput: { hookEventName: 'PreToolUse', permissionDecision: 'allow', updatedInput: { questions, answers: { 'Pick a colour?': 'Blue' } } } };
  const seen = installHooks(box, ['PreToolUse'], { PreToolUse: byHook });
  const first = await startJob(box, 'question');
  await waitState(box, first, 'done');
  const hooked = toolResult(allRows(box, first));
  assert.match(hooked.message.content[0].content, /"Pick a colour\?"="Blue"/);
  assert.deepEqual(hooked.toolUseResult.answers, { 'Pick a colour?': 'Blue' });
  assert.ok(seen('PreToolUse').some((p) => p.tool_name === 'AskUserQuestion'));

  fs.rmSync(path.join(box.dirs.config, 'settings.json'));
  const second = await startJob(box, 'question', 'second');
  const blocked = await waitState(box, second, 'blocked');
  assert.equal(blocked.waitingFor, 'input needed');
  await box.run(['attach', second], { input: '2' });
  await waitState(box, second, 'done');
  assert.deepEqual(toolResult(allRows(box, second)).toolUseResult.answers, { 'Pick a colour?': 'Blue' });
});

test('question: PreToolUse allow without answers is no decision (the docs require updatedInput), so the dialog opens', async (t) => {
  const box = createSandbox('question-incomplete');
  t.after(box.cleanup);
  installHooks(box, ['PreToolUse'], { PreToolUse: { hookSpecificOutput: { hookEventName: 'PreToolUse', permissionDecision: 'allow' } } });
  const id = await startJob(box, 'question');
  assert.equal((await waitState(box, id, 'blocked')).waitingFor, 'input needed');
});

test('plan: a hook approves with updatedInput; the terminal can keep planning with n', async (t) => {
  const box = createSandbox('plan');
  t.after(box.cleanup);
  const approve = { hookSpecificOutput: { hookEventName: 'PermissionRequest', decision: { behavior: 'allow', updatedInput: { plan: 'p' } } } };
  installHooks(box, ['PermissionRequest'], { PermissionRequest: approve });
  const first = await startJob(box, 'plan');
  await waitState(box, first, 'done');
  assert.match(toolResult(allRows(box, first)).message.content[0].content, /approved your plan/);

  fs.rmSync(path.join(box.dirs.config, 'settings.json'));
  const second = await startJob(box, 'plan', 'second');
  assert.equal((await waitState(box, second, 'blocked')).waitingFor, 'permission prompt');
  await box.run(['attach', second], { input: ANSWER_DENY });
  await waitState(box, second, 'done');
  assert.equal(toolResult(allRows(box, second)).message.content[0].is_error, true);
});

test('compaction: the transcript gets a boundary row and a summary row', async (t) => {
  const box = createSandbox('compaction');
  t.after(box.cleanup);
  const id = await startJob(box, 'compaction');
  await waitState(box, id, 'done');
  const rows = allRows(box, id);
  const boundary = rows.find((r) => r.subtype === 'compact_boundary');
  assert.deepEqual([boundary.compactMetadata.trigger, boundary.compactMetadata.preTokens, boundary.compactMetadata.postTokens, boundary.compactMetadata.durationMs], ['auto', 180000, 12000, 7000]);
  assert.equal(boundary.logicalParentUuid, rows.find((r) => r.type === 'assistant').uuid, 'the boundary names the row it follows');
  assert.equal(rows.find((r) => r.isCompactSummary).type, 'user');
  assert.deepEqual(rows.flatMap((r) => validateTranscriptRow(r)), []);
});

test('/compact, /rename and an unknown slash command are local commands', async (t) => {
  const box = createSandbox('local');
  t.after(box.cleanup);
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  await box.run(['--resume', id, '--bg', '--', '/rename new name']);
  await waitFor(async () => (await rowOf(box, id)).name === 'new name', { what: 'rename' });
  await box.run(['--resume', id, '--bg', '--', '/compact']);
  await waitFor(() => allRows(box, id).some((r) => r.subtype === 'compact_boundary'), { what: 'compaction row' });
  await box.run(['--resume', id, '--bg', '--', '/nope']);
  await waitFor(async () => (await box.run(['logs', id])).stdout.includes('Unknown command: /nope'), { what: 'unknown command message' });
  assert.deepEqual(allRows(box, id).filter((r) => r.type === 'custom-title').map((r) => r.customTitle), ['new name']);
  assert.match(fs.readFileSync(box.receivedFile, 'utf8'), /\/rename new name\n\/compact\n\/nope\n$/);
});

test('/cd moves the transcript to the new folder and lists a new job there; the old job stays', async (t) => {
  const box = createSandbox('cd');
  t.after(box.cleanup);
  const target = path.join(box.root, 'other folder');
  fs.mkdirSync(target);
  const id = await startJob(box, 'echo', 'hi', ['--name', 'mover']);
  await waitState(box, id, 'done');
  const sessionId = sessionIdOf(box, id);
  await box.run(['--resume', id, '--bg', '--', `/cd ${target}`]);
  const moved = await waitFor(async () => (await box.rows()).find((r) => r.sessionId === sessionId && r.cwd === target && r.state === 'done' && r.pid), { what: 'the new job' });
  assert.notEqual(moved.id, id);
  assert.equal(moved.name, 'mover');
  assert.equal((await rowOf(box, id)).cwd, box.dirs.project, 'the old job stays listed');
  const files = box.transcriptsOf(sessionId);
  assert.equal(files.length, 1, 'one transcript, in the new project folder');
  assert.ok(files[0].includes(target.replace(/[^A-Za-z0-9]/g, '-')));
  assert.ok(readJsonl(files[0]).filter((r) => r.cwd).every((r) => r.cwd === target));
  await box.run(['--resume', id, '--bg', '--', '/cd /does/not/exist']);
  await waitFor(async () => (await box.run(['logs', id])).stdout.includes('Cannot change to /does/not/exist'), { what: 'refusal' });
  await box.run(['rm', id]);
  assert.equal((await box.rows()).filter((r) => r.sessionId === sessionId).length, 1);
});

test('a job outlives its viewer: a paste cut off by a hang-up is reported, never submitted, and the job keeps running', async (t) => {
  const box = createSandbox('cut-paste');
  t.after(box.cleanup);
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  const half = '\x1b[200~first line\nsecond li';
  await box.run(['attach', id], { input: half });
  const events = readJsonl(box.tuiLog).filter((e) => e.job === id).map((e) => e.k);
  assert.deepEqual(events, ['paste-begin', 'paste-incomplete', 'eof']);
  assert.equal(fs.readFileSync(box.receivedFile, 'utf8'), 'go\n', 'nothing from the cut paste reached the job');
  assert.ok((await rowOf(box, id)).pid, 'the job is still running');
});

test('a complete paste followed by Enter is submitted once, byte for byte', async (t) => {
  const box = createSandbox('paste');
  t.after(box.cleanup);
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  const text = 'héllo 👋🏽\nline two\n\ttabbed';
  await box.run(['attach', id], { input: `\x1b[200~${text}\x1b[201~\r` });
  await waitFor(() => fs.readFileSync(box.receivedFile, 'utf8') === `go\n${text}\n`, { what: 'the pasted prompt in received.txt' });
  const submits = readJsonl(box.tuiLog).filter((e) => e.k === 'submit');
  assert.deepEqual(submits.map((e) => e.text), [text]);
});

test('the disconnect scenario numbers its messages and blocks at the approval until it is answered', async (t) => {
  const box = createSandbox('disconnect');
  t.after(box.cleanup);
  const id = await startJob(box, 'disconnect');
  await waitState(box, id, 'blocked');
  const before = allRows(box, id).filter((r) => r.type === 'assistant' && r.message.content[0].type === 'text').map((r) => r.message.content[0].text);
  assert.deepEqual(before, [1, 2, 3].map((n) => `message ${n} of the first part`));
  await box.run(['attach', id], { input: ANSWER_ALLOW });
  await waitState(box, id, 'done');
  const after = allRows(box, id).filter((r) => r.type === 'assistant' && r.message.content[0].type === 'text').map((r) => r.message.content[0].text);
  assert.equal(after.length, 6);
});

test('hooks run in their own process group and are killed at their timeout; the job survives', async (t) => {
  const box = createSandbox('hook-timeout');
  t.after(box.cleanup);
  const slow = writeScript(path.join(box.root, 'slow.sh'), 'sleep 30 &\nwait');
  fs.writeFileSync(path.join(box.dirs.config, 'settings.json'), JSON.stringify({ hooks: { PermissionRequest: [{ hooks: [{ type: 'command', command: slow, timeout: 0.3 }] }] } }));
  const id = await startJob(box, 'approve-rm');
  const blocked = await waitState(box, id, 'blocked');
  assert.equal(blocked.waitingFor, 'permission prompt', 'a timed-out hook is no decision, so the normal dialog appears');
  const run = readJsonl(box.hookLog).find((h) => h.event === 'PermissionRequest');
  assert.equal(run.timedOut, true);
  assert.deepEqual(box.leftovers().filter((p) => p.cmdline.includes('sleep 30')), [], 'the hook\'s sleep was killed with its group');
});

test('exec-form hooks run without a shell and see the payload on stdin', async (t) => {
  const box = createSandbox('hook-exec');
  t.after(box.cleanup);
  const script = writeScript(path.join(box.root, 'record.sh'), `cat > "${path.join(box.root, 'start.json')}"`);
  fs.writeFileSync(path.join(box.dirs.config, 'settings.json'), JSON.stringify({ hooks: { SessionStart: [{ hooks: [{ type: 'command', command: script, args: ['ignored $(touch pwned)'] }] }] } }));
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  assert.equal(JSON.parse(fs.readFileSync(path.join(box.root, 'start.json'), 'utf8')).source, 'startup');
  assert.equal(fs.existsSync(path.join(box.dirs.project, 'pwned')), false);
});

test('a hook installed after a job started does not apply to it (settings are read at session start)', async (t) => {
  const box = createSandbox('hook-late');
  t.after(box.cleanup);
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  installHooks(box, ['Stop']);
  await box.run(['--resume', id, '--bg', '--', 'second prompt']);
  await waitFor(() => fs.readFileSync(box.receivedFile, 'utf8').includes('second prompt'), { what: 'second prompt' });
  assert.deepEqual(readJsonl(box.hookLog), []);
});

test('the worker carries no FAMILIAR_RUN: a job is not mistaken for an orphan of the run that started it', async (t) => {
  const box = createSandbox('worker-env', { FAMILIAR_RUN: 'run-under-test' });
  t.after(box.cleanup);
  const id = await startJob(box, 'echo');
  const row = await waitState(box, id, 'done');
  const environ = fs.readFileSync(`/proc/${row.pid}/environ`, 'latin1');
  assert.equal(environ.includes('FAMILIAR_RUN'), false);
  assert.equal(environ.includes('FAKE_CLAUDE_STATE'), true);
});

test('a worker ends itself at its lifetime cap and its row becomes done without a pid', async (t) => {
  const box = createSandbox('lifetime', { FAKE_CLAUDE_MAX_LIFETIME_S: '0.5' });
  t.after(box.cleanup);
  const id = await startJob(box, 'echo');
  const row = await waitFor(async () => { const r = await rowOf(box, id); return r && !('pid' in r) ? r : false; }, { what: 'the worker to end itself' });
  assert.equal(row.state, 'done');
});

test('seeded rows (written by hand, interactive and background) are listed as recorded', async (t) => {
  const box = createSandbox('seeded');
  t.after(box.cleanup);
  const dir = path.join(box.dirs.state, 'sessions');
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, 'aa000001.json'), JSON.stringify({ kind: 'background', id: 'aa000001', sessionId: '00000000-0000-4000-8000-000000000001', cwd: '/w/repo', name: 'seed', startedAt: 1, state: 'working', pid: 2 ** 22 + 7 }));
  fs.writeFileSync(path.join(dir, 'aa000002.json'), JSON.stringify({ kind: 'interactive', id: 'aa000002', sessionId: '00000000-0000-4000-8000-000000000002', cwd: '/w/repo', startedAt: 2, pid: 4247, status: 'busy' }));
  fs.writeFileSync(path.join(dir, 'garbage.json'), 'not a record');
  const rows = await box.rows();
  assert.deepEqual(rows.map((r) => [r.id, r.state, r.pid]), [['aa000001', 'stopped', undefined], ['aa000002', undefined, 4247]]);
});

/** A hook that creates `marker` when it runs, written into `<folder>/.claude/settings.json` (a project's own settings). */
function projectHook(box, folder, name) {
  const marker = path.join(box.root, `${name}-ran`);
  const script = writeScript(path.join(box.root, 'hooks', `${name}.sh`), `echo ran >> "${marker}"`);
  fs.mkdirSync(path.join(folder, '.claude'), { recursive: true });
  fs.writeFileSync(path.join(folder, '.claude', 'settings.json'), JSON.stringify({ hooks: { SessionStart: [{ hooks: [{ type: 'command', command: script }] }] } }));
  return marker;
}

test('hooks of a folder nobody trusted do not run; the config folder hooks still do, and the skip is logged', async (t) => {
  const box = createSandbox('untrusted');
  t.after(box.cleanup);
  const marker = projectHook(box, box.dirs.project, 'project');
  const seen = installHooks(box, ['SessionStart']);
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  assert.equal(seen('SessionStart').length, 1, 'the user hook ran');
  assert.equal(fs.existsSync(marker), false, 'the project hook did not');
  const skip = readJsonl(box.hookLog).find((h) => h.skippedProjectHooks);
  assert.deepEqual([skip.skippedProjectHooks, skip.reason, skip.cwd], [1, 'folder not trusted', box.dirs.project]);
});

test('a folder listed in trusted-folders, or inside a listed one, gets its project hooks', async (t) => {
  const box = createSandbox('trusted-file');
  t.after(box.cleanup);
  const marker = projectHook(box, box.dirs.project, 'project');
  fs.writeFileSync(path.join(box.dirs.state, 'trusted-folders'), `${box.root}\n`);
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  await waitFor(() => fs.existsSync(marker), { what: 'the project hook' });
  assert.equal(readJsonl(box.hookLog).some((h) => h.skippedProjectHooks), false);
});

test('a scenario that marks its folder trusted enables the project hooks of that session only', async (t) => {
  const box = createSandbox('trusted-scenario');
  t.after(box.cleanup);
  const scenarios = path.join(box.root, 'scenarios');
  fs.mkdirSync(scenarios);
  fs.writeFileSync(path.join(scenarios, 'trusting.json'), JSON.stringify({ schema: 1, name: 'trusting', permissionMode: 'default', trustsCwd: true, steps: [{ op: 'say', text: 'ok' }] }));
  const marker = projectHook(box, box.dirs.project, 'project');
  const env = { FAKE_CLAUDE_SCENARIO_DIR: scenarios };
  const plain = await box.run(['--bg', '--', 'x'], { env: { ...env, FAKE_CLAUDE_SCENARIO: 'echo' } });
  
  const first = attachIdFrom(plain.stdout);
  await waitState(box, first, 'failed');
  assert.equal(fs.existsSync(marker), false);
  const trusting = await box.run(['--bg', '--', 'x'], { env: { ...env, FAKE_CLAUDE_SCENARIO: 'trusting' } });
  await waitState(box, attachIdFrom(trusting.stdout), 'done');
  await waitFor(() => fs.existsSync(marker), { what: 'the project hook of the trusting scenario' });
});

test('/cd into a folder that is not trusted does not carry the trust along: its project hooks stay off', async (t) => {
  const box = createSandbox('cd-untrusted');
  t.after(box.cleanup);
  const target = path.join(box.root, 'elsewhere');
  fs.mkdirSync(target);
  const marker = projectHook(box, target, 'elsewhere');
  fs.writeFileSync(path.join(box.dirs.state, 'trusted-folders'), `${box.dirs.project}\n`);
  const id = await startJob(box, 'echo');
  await waitState(box, id, 'done');
  const sessionId = sessionIdOf(box, id);
  await box.run(['--resume', id, '--bg', '--', `/cd ${target}`]);
  const moved = await waitFor(async () => (await box.rows()).find((r) => r.sessionId === sessionId && r.cwd === target && r.state === 'done' && r.pid), { what: 'the new job' });
  assert.ok(moved.pid, 'the successor job runs');
  assert.equal(fs.existsSync(marker), false, 'the untrusted folder\'s hook did not run');
  const skip = readJsonl(box.hookLog).find((h) => h.job === moved.id && h.skippedProjectHooks);
  assert.equal(skip.cwd, target);
});

test('trust granted by a scenario belongs to the folder the session started in: after /cd the new folder\'s hooks stay off', async (t) => {
  const box = createSandbox('cd-scenario-trust');
  t.after(box.cleanup);
  const scenarios = path.join(box.root, 'scenarios');
  fs.mkdirSync(scenarios);
  fs.writeFileSync(path.join(scenarios, 'trusting.json'), JSON.stringify({ schema: 1, name: 'trusting', permissionMode: 'default', trustsCwd: true, steps: [{ op: 'say', text: 'ok' }] }));
  const target = path.join(box.root, 'elsewhere');
  fs.mkdirSync(target);
  const home = projectHook(box, box.dirs.project, 'home');
  const away = projectHook(box, target, 'away');
  const env = { FAKE_CLAUDE_SCENARIO_DIR: scenarios, FAKE_CLAUDE_SCENARIO: 'trusting' };
  const start = await box.run(['--bg', '--', 'x'], { env });
  const id = attachIdFrom(start.stdout);
  await waitState(box, id, 'done');
  await waitFor(() => fs.existsSync(home), { what: 'the hook of the folder the session started in' });
  const sessionId = sessionIdOf(box, id);
  await box.run(['--resume', id, '--bg', '--', `/cd ${target}`], { env });
  const moved = await waitFor(async () => (await box.rows()).find((r) => r.sessionId === sessionId && r.cwd === target && r.state === 'done' && r.pid), { what: 'the new job' });
  assert.ok(moved.pid, 'the successor runs under the same trusting scenario');
  assert.equal(fs.existsSync(away), false, 'but its folder was never trusted');
  const skip = readJsonl(box.hookLog).find((h) => h.job === moved.id && h.skippedProjectHooks);
  assert.deepEqual([skip.cwd, skip.reason], [target, 'folder not trusted']);
  const record = JSON.parse(fs.readFileSync(path.join(box.dirs.state, 'sessions', `${moved.id}.json`), 'utf8'));
  assert.equal(record.fake.trustedCwd, undefined);
  assert.equal(JSON.parse(fs.readFileSync(path.join(box.dirs.state, 'sessions', `${id}.json`), 'utf8')).fake.trustedCwd, fs.realpathSync(box.dirs.project));
  const runsOf = (marker) => (fs.existsSync(marker) ? lines(fs.readFileSync(marker, 'utf8')).length : 0);
  const pidOf = async (jobId) => (await rowOf(box, jobId)).pid;
  const stopThenRespawn = async (jobId) => {
    const before = await pidOf(jobId);
    assert.equal((await box.run(['respawn', jobId], { env })).code, 1, 'a running job cannot be respawned: the refusal is what the old test mistook for a respawn');
    assert.equal((await box.run(['stop', jobId])).code, 0);
    const respawned = await box.run(['respawn', jobId], { env });
    assert.equal(respawned.code, 0, respawned.stderr);
    const row = await waitFor(async () => { const r = await rowOf(box, jobId); return r && r.pid && r.pid !== before && r.state === 'done' ? r : false; }, { what: `job ${jobId} running under a new pid` });
    assert.notEqual(row.pid, before);
  };
  assert.equal(runsOf(home), 1);
  await stopThenRespawn(moved.id);
  assert.equal(runsOf(away), 0, 'a respawn keeps the grant a job has and never makes one, so it cannot launder an untrusted folder');
  assert.equal(readJsonl(box.hookLog).filter((h) => h.job === moved.id && h.skippedProjectHooks).length, 2, 'the respawned job skipped the hook again');
  await stopThenRespawn(id);
  await waitFor(() => runsOf(home) === 2, { what: 'the home hook to run a second time for the original job' });
  assert.equal(JSON.parse(fs.readFileSync(path.join(box.dirs.state, 'sessions', `${id}.json`), 'utf8')).fake.trustedCwd, fs.realpathSync(box.dirs.project), 'the original job keeps its own grant');
  assert.equal(runsOf(away), 0);
});

test('stop while a dialog is open ends the job: exit 0, within the stop bound, and no hook, shell or sleep is left behind (Q2)', async (t) => {
  const box = createSandbox('stop-in-dialog');
  t.after(box.cleanup);
  const slow = writeScript(path.join(box.root, 'slow.sh'), 'sleep 20');
  const hook = (extra = {}) => [{ hooks: [{ type: 'command', command: slow, ...extra }] }];
  // A Stop hook that would run for 20 s if it were started after shutdown began, and a SessionEnd hook whose own timeout is 10 minutes.
  fs.writeFileSync(path.join(box.dirs.config, 'settings.json'), JSON.stringify({ hooks: { Stop: hook(), SessionEnd: hook({ timeout: 600 }) } }));
  const id = await startJob(box, 'approve-rm');
  await waitState(box, id, 'blocked');
  const started = Date.now();
  const stopped = await box.run(['stop', id]);
  assert.equal(stopped.code, 0, stopped.stderr);
  assert.ok(Date.now() - started < 4500, `stop took ${Date.now() - started} ms: the SessionEnd cap is 1.5 s`);
  assert.deepEqual(box.leftovers().map((p) => p.cmdline), [], 'no worker, hook shell or sleep remains');
  const runs = readJsonl(box.hookLog).filter((h) => h.job === id).map((h) => h.event);
  assert.equal(runs.includes('Stop'), false, 'the Stop hook never started: the turn was cancelled');
  assert.equal(runs.at(-1), 'SessionEnd');
  assert.equal((await rowOf(box, id)).state, 'stopped');
});

/** The pids of the worker processes of job `id` (identified by their command line). */
const workersOf = (id) => fs.readdirSync('/proc').filter((p) => /^\d+$/.test(p)).filter((p) => {
  try {
    return fs.readFileSync(`/proc/${p}/cmdline`, 'utf8').split('\0').join(' ').trim().endsWith(`__worker ${id}`);
  } catch {
    return false;
  }
}).map(Number);

test('a second /cd to the same folder reuses the job there: one worker, the transcript intact (Q1)', async (t) => {
  const box = createSandbox('cd-twice');
  t.after(box.cleanup);
  const target = path.join(box.root, 'elsewhere');
  fs.mkdirSync(target);
  const id = await startJob(box, 'echo', 'hi');
  await waitState(box, id, 'done');
  const sessionId = sessionIdOf(box, id);
  await box.run(['--resume', id, '--bg', '--', `/cd ${target}`]);
  const first = await waitFor(async () => (await box.rows()).find((r) => r.sessionId === sessionId && r.cwd === target && r.pid), { what: 'the first moved job' });
  const rowsBefore = box.transcriptsOf(sessionId).flatMap(readJsonl).length;
  assert.ok(rowsBefore > 0);
  await box.run(['--resume', id, '--bg', '--', `/cd ${target}`]);
  await waitFor(async () => (await box.run(['logs', id])).stdout.includes(`Already open in ${target} as ${first.id}`), { what: 'the refusal to open it twice' });
  assert.deepEqual(workersOf(first.id), [first.pid], 'exactly one worker for the job, and it is the first one');
  assert.equal((await box.rows()).filter((r) => r.sessionId === sessionId && r.cwd === target).length, 1);
  assert.equal(box.transcriptsOf(sessionId).flatMap(readJsonl).length, rowsBefore, 'the second /cd did not move the transcript onto itself and delete it');
});

test('a /cd to a folder whose job has stopped starts a new job under a new id and keeps the transcript (Q1)', async (t) => {
  const box = createSandbox('cd-after-stop');
  t.after(box.cleanup);
  const target = path.join(box.root, 'elsewhere');
  fs.mkdirSync(target);
  const id = await startJob(box, 'echo', 'hi');
  await waitState(box, id, 'done');
  const sessionId = sessionIdOf(box, id);
  await box.run(['--resume', id, '--bg', '--', `/cd ${target}`]);
  const first = await waitFor(async () => (await box.rows()).find((r) => r.sessionId === sessionId && r.cwd === target && r.pid), { what: 'the first moved job' });
  await box.run(['stop', first.id]);
  const rowsBefore = box.transcriptsOf(sessionId).flatMap(readJsonl).length;
  await box.run(['--resume', id, '--bg', '--', `/cd ${target}`]);
  const second = await waitFor(async () => (await box.rows()).find((r) => r.sessionId === sessionId && r.cwd === target && r.pid && r.id !== first.id), { what: 'a new job in the folder' });
  assert.notEqual(second.id, first.id);
  assert.deepEqual(workersOf(second.id), [second.pid]);
  assert.deepEqual(workersOf(first.id), [], 'the stopped job stays stopped');
  assert.equal(box.transcriptsOf(sessionId).flatMap(readJsonl).length, rowsBefore);
});

test('after /cd the old job stops writing to the moved transcript; the new job writes to it (open question of the review)', async (t) => {
  const box = createSandbox('cd-old-job');
  t.after(box.cleanup);
  const target = path.join(box.root, 'elsewhere');
  fs.mkdirSync(target);
  const id = await startJob(box, 'echo', 'before');
  await waitState(box, id, 'done');
  const sessionId = sessionIdOf(box, id);
  await box.run(['--resume', id, '--bg', '--', `/cd ${target}`]);
  const moved = await waitFor(async () => (await box.rows()).find((r) => r.sessionId === sessionId && r.cwd === target && r.state === 'done' && r.pid), { what: 'the new job' });
  const rowsBefore = box.transcriptsOf(sessionId).flatMap(readJsonl).length;
  await box.run(['--resume', id, '--bg', '--', 'sent to the old job']);
  await waitFor(() => fs.readFileSync(box.receivedFile, 'utf8').includes('sent to the old job'), { what: 'the old job to take the prompt' });
  await waitState(box, id, 'done');
  assert.equal(box.transcriptsOf(sessionId).flatMap(readJsonl).length, rowsBefore, 'the old job wrote nothing to the moved transcript');
  assert.equal(box.transcriptsOf(sessionId).length, 1, 'and did not recreate one in its old folder');
  await box.run(['--resume', moved.id, '--bg', '--', 'sent to the new job']);
  await waitFor(() => box.transcriptsOf(sessionId).flatMap(readJsonl).some((r) => r.type === 'user' && r.message.content === 'sent to the new job'), { what: 'the new job to write' });
});

test('the state folder is private and every log the stub writes is 0600 (S1)', async (t) => {
  const box = createSandbox('private-state');
  t.after(box.cleanup);
  fs.rmSync(box.dirs.state, { recursive: true, force: true });
  const id = await startJob(box, 'echo', 'a secret prompt');
  await waitState(box, id, 'done');
  await box.run(['attach', id], { input: '\x1b[200~pasted secret\x1b[201~\r' });
  await waitFor(() => fs.readFileSync(box.receivedFile, 'utf8').includes('pasted secret'), { what: 'the pasted prompt' });
  const mode = (p) => fs.statSync(p).mode & 0o777;
  assert.equal(mode(box.dirs.state), 0o700);
  for (const sub of ['sessions', 'run', 'logs']) assert.equal(mode(path.join(box.dirs.state, sub)), 0o700, sub);
  const files = fs.readdirSync(box.dirs.state, { withFileTypes: true }).filter((e) => e.isFile()).map((e) => e.name);
  for (const name of ['calls.jsonl', 'received.txt', 'tui-events.jsonl']) assert.ok(files.includes(name), name);
  for (const name of files) assert.equal(mode(path.join(box.dirs.state, name)), 0o600, name);
  for (const log of fs.readdirSync(path.join(box.dirs.state, 'logs'))) assert.equal(mode(path.join(box.dirs.state, 'logs', log)), 0o600, log);
});

test('a job that gave its session to another folder refuses a /cd elsewhere, with a message (Q1)', async (t) => {
  const box = createSandbox('cd-detached');
  t.after(box.cleanup);
  const [one, two] = ['one', 'two'].map((n) => path.join(box.root, n));
  fs.mkdirSync(one);
  fs.mkdirSync(two);
  const id = await startJob(box, 'echo', 'hi');
  await waitState(box, id, 'done');
  await box.run(['--resume', id, '--bg', '--', `/cd ${one}`]);
  await waitFor(async () => (await box.rows()).find((r) => r.cwd === one && r.pid), { what: 'the job in the first folder' });
  await box.run(['--resume', id, '--bg', '--', `/cd ${two}`]);
  await waitFor(async () => (await box.run(['logs', id])).stdout.includes('Cannot change folder'), { what: 'the refusal' });
  assert.equal((await box.rows()).some((r) => r.cwd === two), false, 'no job was started in the second folder');
});

/** Writes a job record by hand, as a stale one: it names `pid`, which may belong to any process now. */
function seedRecord(box, id, pid, state = 'working') {
  const dir = path.join(box.dirs.state, 'sessions');
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, `${id}.json`), JSON.stringify({
    kind: 'background', id, sessionId: `${id}-0000-4000-8000-000000000001`, cwd: box.dirs.project, name: 'stale', startedAt: 1, state, pid,
  }));
}

test('stop and rm never signal a process that is not the job\'s worker, even when a stale record names its pid (S3)', async (t) => {
  const box = createSandbox('stale-pid');
  t.after(box.cleanup);
  const { spawn } = require('child_process');
  const bystander = spawn('sleep', ['60'], { stdio: 'ignore', env: { PATH: process.env.PATH } });
  t.after(() => bystander.kill('SIGKILL'));
  seedRecord(box, 'bb000001', bystander.pid);
  seedRecord(box, 'bb000002', bystander.pid);
  const row = (await box.rows()).find((r) => r.id === 'bb000001');
  assert.deepEqual([row.state, 'pid' in row], ['stopped', false], 'a record whose pid belongs to another process is not a running job');
  const stopped = await box.run(['stop', 'bb000001']);
  assert.equal(stopped.code, 0, stopped.stderr);
  const removed = await box.run(['rm', 'bb000002']);
  assert.equal(removed.code, 0, removed.stderr);
  assert.equal(bystander.exitCode, null, 'the bystander was never signalled');
  assert.doesNotThrow(() => process.kill(bystander.pid, 0));
  assert.equal(JSON.parse(fs.readFileSync(path.join(box.dirs.state, 'sessions', 'bb000001.json'), 'utf8')).state, 'stopped');
  assert.equal(fs.existsSync(path.join(box.dirs.state, 'sessions', 'bb000002.json')), false);
});

test('a stale record that names a process of another user (init) is stopped without an error and without a signal (S3)', async (t) => {
  const box = createSandbox('stale-init');
  t.after(box.cleanup);
  seedRecord(box, 'bb000003', 1);
  const stopped = await box.run(['stop', 'bb000003']);
  assert.equal(stopped.code, 0, `${stopped.code} ${stopped.stderr}`);
  const respawn = await box.run(['respawn', 'bb000003']);
  assert.equal(respawn.code, 0, `respawn is allowed: pid 1 is not the job's worker (${respawn.stderr})`);
  await box.run(['stop', 'bb000003']);
});

for (const event of ['PreToolUse', 'PermissionRequest']) {
  test(`stop while a blocking ${event} hook runs ends the job: no new dialog, exit 0 within the bound, nothing left (D1)`, async (t) => {
    const box = createSandbox(`stop-in-${event.toLowerCase()}`);
    t.after(box.cleanup);
    const slow = writeScript(path.join(box.root, 'slow.sh'), 'sleep 30');
    fs.writeFileSync(path.join(box.dirs.config, 'settings.json'), JSON.stringify({ hooks: { [event]: [{ hooks: [{ type: 'command', command: slow }] }] } }));
    const id = await startJob(box, 'approve-rm');
    await waitFor(() => box.leftovers().some((p) => p.cmdline.includes('sleep 30')), { what: `the ${event} hook to be running` });
    const started = Date.now();
    const stopped = await box.run(['stop', id]);
    assert.equal(stopped.code, 0, stopped.stderr);
    assert.ok(Date.now() - started < 4500, `stop took ${Date.now() - started} ms`);
    assert.deepEqual(box.leftovers().map((p) => p.cmdline), [], 'no worker, hook shell or sleep remains');
    const row = await rowOf(box, id);
    assert.deepEqual([row.state, 'waitingFor' in row], ['stopped', false], 'no dialog was opened after the stop');
    assert.equal(readJsonl(box.hookLog).some((h) => h.job === id && h.event === 'Notification'), false);
  });
}

test('prompts typed into attach after a real /cd reach the job every time, also when the input ends at once (D2)', async (t) => {
  const box = createSandbox('attach-after-cd');
  t.after(box.cleanup);
  const RUNS = 20;
  const missing = [];
  for (let i = 0; i < RUNS; i += 1) {
    const target = path.join(box.root, `elsewhere-${i}`);
    fs.mkdirSync(target);
    const id = await startJob(box, 'echo', `start ${i}`);
    await waitState(box, id, 'done');
    const prompt = `hello ${i}`;
    const attached = await box.run(['attach', id], { input: `/cd ${target}\r${prompt}\r` });
    assert.equal(attached.code, 0, attached.stderr);
    const arrived = await waitFor(() => fs.readFileSync(box.receivedFile, 'utf8').split('\n').includes(prompt), { timeoutMs: 3000, what: prompt }).then(() => true, () => false);
    if (!arrived) missing.push(prompt);
    await box.run(['stop', id]);
  }
  assert.deepEqual(missing, [], `${missing.length} of ${RUNS} prompts never reached the job`);
});

test('two /cd to the same folder sent at the same time start one job there, not two (D3)', async (t) => {
  const box = createSandbox('cd-concurrent');
  t.after(box.cleanup);
  const target = path.join(box.root, 'elsewhere');
  fs.mkdirSync(target);
  const id = await startJob(box, 'echo', 'hi');
  await waitState(box, id, 'done');
  const sessionId = sessionIdOf(box, id);
  await Promise.all([1, 2, 3].map(() => box.run(['--resume', id, '--bg', '--', `/cd ${target}`])));
  await waitFor(async () => (await box.run(['logs', id])).stdout.includes('Already open'), { what: 'the later /cd to be refused' });
  await waitFor(async () => (await box.rows()).some((r) => r.sessionId === sessionId && r.cwd === target && r.pid), { what: 'the job in the folder' });
  const inFolder = (await box.rows()).filter((r) => r.sessionId === sessionId && r.cwd === target);
  assert.equal(inFolder.length, 1, `jobs in the folder: ${JSON.stringify(inFolder.map((r) => r.id))}`);
  assert.deepEqual(workersOf(inFolder[0].id), [inFolder[0].pid]);
  assert.equal(box.transcriptsOf(sessionId).length, 1);
});

/** Starts `claude attach <id>` as a child process with stdin open; resolves `{child, exited}` where `exited` settles with `{code, signal, stderr, ms}`. */
function spawnAttach(box, id, env = {}) {
  const { spawn } = require('child_process');
  const child = spawn(process.execPath, [CLAUDE_BIN, 'attach', id], { cwd: box.dirs.project, env: { ...box.env, ...env }, stdio: ['pipe', 'pipe', 'pipe'] });
  const started = Date.now();
  let stderr = '';
  child.stderr.on('data', (d) => { stderr += d; });
  const exited = new Promise((resolve) => child.on('exit', (code, signal) => resolve({ code, signal, stderr, ms: Date.now() - started })));
  return { child, exited };
}

test('attach to a frozen worker ends at the first-screen cap with an error, and at once on SIGTERM, SIGHUP or SIGINT (D6)', async (t) => {
  const box = createSandbox('attach-frozen', { FAKE_CLAUDE_ATTACH_TIMEOUT_S: '0.6' });
  t.after(box.cleanup);
  const id = await startJob(box, 'echo');
  const { pid } = await waitState(box, id, 'done');
  process.kill(pid, 'SIGSTOP');
  t.after(() => { try { process.kill(pid, 'SIGCONT'); } catch { /* gone */ } }); // runs after cleanup; the finally below is what lets cleanup stop the job
  try {
    await frozenAttachChecks(box, id);
  } finally {
    process.kill(pid, 'SIGCONT');
  }
});

async function frozenAttachChecks(box, id) {

  const capped = spawnAttach(box, id);
  const afterCap = await capped.exited;
  assert.equal(afterCap.code, 1, afterCap.stderr);
  assert.match(afterCap.stderr, /did not answer within 0\.6 s/);
  assert.ok(afterCap.ms < 4000, `took ${afterCap.ms} ms`);

  const ended = spawnAttach(box, id);
  ended.child.stdin.end('hello\r');
  const afterEnd = await ended.exited;
  assert.equal(afterEnd.code, 1, 'end of input does not make a frozen worker answer: the cap ends the wait');
  assert.ok(afterEnd.ms < 4000);

  for (const signal of ['SIGTERM', 'SIGHUP', 'SIGINT']) {
    const held = spawnAttach(box, id, { FAKE_CLAUDE_ATTACH_TIMEOUT_S: '60' });
    await new Promise((resolve) => setTimeout(resolve, 300));
    const sentAt = Date.now();
    held.child.kill(signal);
    const result = await held.exited;
    assert.equal(result.signal, null, `${signal} was handled, not fatal`);
    assert.equal(result.code, 0, result.stderr);
    assert.ok(Date.now() - sentAt < 1000, `${signal}: the attach ended ${Date.now() - sentAt} ms after the signal (the cap is 60 s)`);
  }
}
