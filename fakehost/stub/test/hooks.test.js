'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { loadHookConfig, matches, interpret, combine, runCommand, createHooks } = require('../src/hooks');
const { scratchDir } = require('../../test/scratch');
const { readProcess } = require('../../oracle/procscan');
const { pollUntil } = require('../../lib/wait');

const allow = { behavior: 'allow' };
const ok = (stdout, extra = {}) => ({ exitCode: 0, stdout: JSON.stringify(stdout), stderr: '', timedOut: false, ...extra });

test('matcher: empty and * select every tool; an exact list needs an exact name; anything else is a regular expression', () => {
  assert.equal(matches(undefined, 'Bash'), true);
  assert.equal(matches('', 'Bash'), true);
  assert.equal(matches('*', 'Bash'), true);
  assert.equal(matches('Bash', 'Bash'), true);
  assert.equal(matches('Bash', 'BashX'), false, 'exact, not a prefix');
  assert.equal(matches('Edit|Write', 'Write'), true);
  assert.equal(matches('Edit, Write', 'Write'), true);
  assert.equal(matches('Edit|Write', 'Read'), false);
  assert.equal(matches('mcp__.*', 'mcp__github__get_issue'), true);
  assert.equal(matches('mcp__.*', 'Bash'), false);
  assert.equal(matches('(', 'Bash'), false, 'an invalid expression matches nothing');
  assert.equal(matches('Bash', undefined), false, 'an event without a tool name cannot match a named matcher');
  assert.equal(matches('*', undefined), true);
});

test('loadHookConfig merges user, project and local settings; a damaged file is skipped', () => {
  const root = scratchDir('hooks-config');
  const configDir = path.join(root, 'config');
  const project = path.join(root, 'project');
  fs.mkdirSync(path.join(project, '.claude'), { recursive: true });
  fs.mkdirSync(configDir, { recursive: true });
  const group = (command, matcher) => [{ matcher, hooks: [{ type: 'command', command }, { type: 'prompt', prompt: 'ignored' }, { type: 'command' }] }];
  fs.writeFileSync(path.join(configDir, 'settings.json'), JSON.stringify({ hooks: { Stop: group('user-stop'), PreToolUse: group('user-pre', 'Bash') } }));
  fs.writeFileSync(path.join(project, '.claude', 'settings.json'), JSON.stringify({ hooks: { Stop: group('project-stop') } }));
  fs.writeFileSync(path.join(project, '.claude', 'settings.local.json'), 'not json');
  const { entries, skipped } = loadHookConfig(configDir, project, { projectTrusted: true });
  assert.deepEqual(entries.map((e) => [e.event, e.hook.command, e.matcher]), [['Stop', 'user-stop', undefined], ['PreToolUse', 'user-pre', 'Bash'], ['Stop', 'project-stop', undefined]]);
  assert.equal(skipped, 0);
  const missing = path.join(root, 'missing');
  assert.deepEqual(loadHookConfig(missing, missing, { projectTrusted: true }), { entries: [], skipped: 0 });
  fs.writeFileSync(path.join(configDir, 'settings.json'), JSON.stringify({ hooks: { Stop: 'not a list' } }));
  assert.deepEqual(loadHookConfig(configDir, missing), { entries: [], skipped: 0 });
});

test('loadHookConfig: project hooks of an untrusted folder are left out and counted; the user hooks stay', () => {
  const root = scratchDir('hooks-trust');
  const configDir = path.join(root, 'config');
  const project = path.join(root, 'project');
  fs.mkdirSync(path.join(project, '.claude'), { recursive: true });
  fs.mkdirSync(configDir, { recursive: true });
  const group = (command) => [{ hooks: [{ type: 'command', command }] }];
  fs.writeFileSync(path.join(configDir, 'settings.json'), JSON.stringify({ hooks: { Stop: group('user-stop') } }));
  fs.writeFileSync(path.join(project, '.claude', 'settings.json'), JSON.stringify({ hooks: { Stop: group('project-stop'), SessionStart: group('project-start') } }));
  fs.writeFileSync(path.join(project, '.claude', 'settings.local.json'), JSON.stringify({ hooks: { Stop: group('local-stop') } }));
  for (const options of [undefined, {}, { projectTrusted: false }]) {
    const { entries, skipped } = loadHookConfig(configDir, project, options);
    assert.deepEqual(entries.map((e) => e.hook.command), ['user-stop'], 'untrusted is the default');
    assert.equal(skipped, 3);
  }
  assert.deepEqual(loadHookConfig(configDir, project, { projectTrusted: true }).entries.map((e) => e.hook.command), ['user-stop', 'project-stop', 'project-start', 'local-stop']);
});

test('interpret: PermissionRequest decision, PreToolUse permissionDecision, exit 2 on PreToolUse, and everything else is no decision', () => {
  const request = (decision) => ({ hookSpecificOutput: { hookEventName: 'PermissionRequest', decision } });
  const pre = (fields) => ({ hookSpecificOutput: { hookEventName: 'PreToolUse', ...fields } });
  assert.deepEqual(interpret('PermissionRequest', ok(request({ behavior: 'allow', updatedInput: { a: 1 } }))), { behavior: 'allow', updatedInput: { a: 1 }, message: undefined });
  assert.deepEqual(interpret('PermissionRequest', ok(request({ behavior: 'deny', message: 'no' }))), { behavior: 'deny', updatedInput: undefined, message: 'no' });
  assert.equal(interpret('PermissionRequest', ok(request({ behavior: 'maybe' }))), undefined);
  assert.equal(interpret('PermissionRequest', ok(pre({ permissionDecision: 'allow' }))), undefined, 'the event name must match');
  assert.deepEqual(interpret('PreToolUse', ok(pre({ permissionDecision: 'deny', permissionDecisionReason: 'r' }))), { behavior: 'deny', updatedInput: undefined, message: 'r' });
  assert.equal(interpret('PreToolUse', ok(pre({ permissionDecision: 'ask' }))), undefined, 'ask is not a decision the stub can take');
  assert.deepEqual(interpret('PreToolUse', { exitCode: 2, stdout: '', stderr: ' blocked \n', timedOut: false }), { behavior: 'deny', message: 'blocked' });
  assert.equal(interpret('PermissionRequest', { exitCode: 2, stdout: '', stderr: 'x', timedOut: false }), undefined, 'exit 2 is not a decision on PermissionRequest');
  assert.equal(interpret('PreToolUse', { exitCode: 1, stdout: '', stderr: 'x', timedOut: false }), undefined);
  assert.equal(interpret('PermissionRequest', { exitCode: 0, stdout: 'not json', stderr: '', timedOut: false }), undefined);
  assert.equal(interpret('PermissionRequest', { exitCode: 0, stdout: '', stderr: '', timedOut: false }), undefined);
  assert.equal(interpret('PermissionRequest', ok(request({ behavior: 'allow' }), { timedOut: true })), undefined, 'a timed-out hook decides nothing');
  assert.equal(interpret('PermissionRequest', ok(null)), undefined);
});

test('combine: deny beats allow, an allow with updatedInput beats a bare allow, nothing stays undefined', () => {
  assert.equal(combine([]), undefined);
  assert.equal(combine([undefined, undefined]), undefined);
  assert.deepEqual(combine([allow, { behavior: 'deny' }]), { behavior: 'deny' });
  assert.deepEqual(combine([allow, { behavior: 'allow', updatedInput: { x: 1 } }]), { behavior: 'allow', updatedInput: { x: 1 } });
  assert.deepEqual(combine([undefined, allow]), allow);
});

const spec = (body, extra = {}) => ({ command: '/bin/sh', args: ['-c', body], ...extra });
const opts = { cwd: process.cwd(), env: { PATH: process.env.PATH }, timeoutS: 5 };

test('runCommand: the payload arrives on stdin; exit code, stdout and stderr come back', async () => {
  const result = await runCommand(spec('cat; echo err >&2; exit 3'), 'payload-bytes', opts);
  assert.deepEqual([result.exitCode, result.stdout, result.stderr.trim(), result.timedOut], [3, 'payload-bytes', 'err', false]);
});

test('runCommand: a hook past its timeout is killed with its whole process group and its output is discarded', async () => {
  const marker = path.join(scratchDir('hook-kill'), 'child-ran');
  const started = Date.now();
  const result = await runCommand(spec(`echo partial; sleep 30 & echo $! > "${marker}"; wait`), '', { ...opts, timeoutS: 0.3 });
  assert.equal(result.timedOut, true);
  assert.equal(result.stdout, '');
  assert.ok(Date.now() - started < 5000, 'returned long before the 30 s sleep');
  const childPid = Number(fs.readFileSync(marker, 'utf8'));
  // A killed process stays visible as a zombie until its parent (init, after the shell died) reaps it: it is dead once it is gone or a zombie.
  const dead = () => pollUntil(() => { const proc = readProcess(childPid); return !proc || proc.state === 'Z'; }, { timeoutMs: 3000, intervalMs: 20, what: 'the sleep to die' });
  await dead();
});

test('runCommand: a command that cannot start is an error result, not a rejection', async () => {
  const result = await runCommand({ command: '/does/not/exist', args: [] }, '', opts);
  assert.equal(result.exitCode, null);
  assert.match(result.stderr, /ENOENT/);
});

test('runCommand: a hook that closes stdin without reading is not an error', async () => {
  const result = await runCommand(spec('exec 0<&-; echo done'), 'x'.repeat(200000), opts);
  assert.equal(result.stdout.trim(), 'done');
});

test('fire runs every matching hook, logs a payload hash and never the payload, and combines the decisions', async () => {
  const log = [];
  const decide = JSON.stringify({ hookSpecificOutput: { hookEventName: 'PermissionRequest', decision: { behavior: 'allow' } } });
  const entries = [
    { event: 'PermissionRequest', matcher: 'Bash', hook: spec(`echo '${decide}'`) },
    { event: 'PermissionRequest', matcher: 'Write', hook: spec('echo should-not-run > /dev/null; exit 9') },
    { event: 'Stop', matcher: undefined, hook: spec('exit 0') },
  ];
  const hooks = createHooks({ entries, cwd: process.cwd(), env: { PATH: process.env.PATH }, log: (l) => log.push(l) });
  const fired = await hooks.fire('PermissionRequest', { secret: 'tool-input' }, { toolName: 'Bash' });
  assert.equal(fired.ran, 1);
  assert.deepEqual(fired.decision, { behavior: 'allow', updatedInput: undefined, message: undefined });
  assert.equal(log.length, 1);
  assert.match(log[0].payloadSha256, /^[0-9a-f]{64}$/);
  assert.equal(JSON.stringify(log).includes('tool-input'), false, 'the payload itself is never logged');
  assert.equal((await hooks.fire('SessionStart', {}, {})).ran, 0);
});

test('async hooks do not block and never decide; settle waits for them; abortAll kills running ones', async () => {
  const entries = [{ event: 'Stop', hook: spec('sleep 0.3; echo late', { async: true }) }, { event: 'SessionEnd', hook: spec('sleep 30') }];
  const log = [];
  const hooks = createHooks({ entries, cwd: process.cwd(), env: { PATH: process.env.PATH }, log: (l) => log.push(l) });
  const started = Date.now();
  const fired = await hooks.fire('Stop', {}, {});
  assert.ok(Date.now() - started < 250, 'fire returned before the async hook ended');
  assert.equal(fired.decision, undefined);
  await hooks.settle();
  assert.equal(log[0].async, true);
  const running = hooks.fire('SessionEnd', {}, {});
  setTimeout(() => hooks.abortAll(), 100).unref();
  const result = await running;
  assert.equal(result.results[0].result.exitCode === 0, false, 'the hook did not finish normally');
});

const { validTimeout, MAX_HOOK_TIMEOUT_S } = require('../src/hooks');

test('validTimeout: a finite number above 0 and at most a day; everything else is ignored (Q8)', () => {
  for (const good of [0.2, 1, 1.5, 600, MAX_HOOK_TIMEOUT_S]) assert.equal(validTimeout(good), good, String(good));
  for (const bad of ['abc', '5', -1, 0, NaN, Infinity, -Infinity, 3e6, MAX_HOOK_TIMEOUT_S + 1, null, undefined, {}, [], true]) assert.equal(validTimeout(bad), undefined, String(bad));
});

test('a hook with an invalid timeout runs under the default and the log says its timeout was ignored (Q8)', async () => {
  const log = [];
  const entries = ['abc', -1, 3e6].map((timeout) => ({ event: 'Stop', hook: { command: '/bin/sh', args: ['-c', 'exit 0'], timeout } }));
  const hooks = createHooks({ entries, cwd: process.cwd(), env: { PATH: process.env.PATH }, log: (l) => log.push(l), defaultTimeoutS: 5 });
  await hooks.fire('Stop', {}, {});
  assert.deepEqual(log.map((l) => [l.timedOut, l.exitCode, l.timeoutIgnored]).sort((a, b) => a[2].localeCompare(b[2])), [[false, 0, '-1'], [false, 0, '3000000'], [false, 0, 'abc']], 'none was killed at once, as setTimeout does with an overflowing value');
});

const slowEntry = (event, extra = {}) => ({ event, hook: { command: '/bin/sh', args: ['-c', 'sleep 30'], ...extra } });

test('after abortAll no hook starts: fire runs nothing and resolves at once (Q2)', async () => {
  const log = [];
  const hooks = createHooks({ entries: [slowEntry('Stop')], cwd: process.cwd(), env: { PATH: process.env.PATH }, log: (l) => log.push(l) });
  hooks.abortAll();
  const started = Date.now();
  assert.deepEqual(await hooks.fire('Stop', {}, {}), { ran: 0, decision: undefined, results: [] });
  assert.ok(Date.now() - started < 500);
  assert.deepEqual(log, []);
});

test('fireFinal still runs after abortAll but no hook runs longer than the cap, whatever its own timeout says (Q2)', async () => {
  const log = [];
  const entries = [slowEntry('SessionEnd', { timeout: 600 }), slowEntry('SessionEnd')];
  const hooks = createHooks({ entries, cwd: process.cwd(), env: { PATH: process.env.PATH }, log: (l) => log.push(l) });
  hooks.abortAll();
  const started = Date.now();
  const fired = await hooks.fireFinal('SessionEnd', {}, { capS: 0.3 });
  assert.equal(fired.ran, 2);
  assert.ok(Date.now() - started < 3000, 'both were cut at 0.3 s, not at 600 s or the 600 s default');
  assert.deepEqual(log.map((l) => l.timedOut), [true, true]);
});

test('a cap never lengthens a shorter hook timeout', async () => {
  const log = [];
  const hooks = createHooks({ entries: [slowEntry('SessionEnd', { timeout: 0.2 })], cwd: process.cwd(), env: { PATH: process.env.PATH }, log: (l) => log.push(l) });
  const started = Date.now();
  await hooks.fireFinal('SessionEnd', {}, { capS: 30 });
  assert.ok(Date.now() - started < 2500);
  assert.equal(log[0].timedOut, true);
});
