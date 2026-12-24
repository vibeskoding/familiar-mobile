'use strict';
// TE-07 and TE-132 against the three real images: every scenario runs over ssh to 127.0.0.1, every record is checked against
// the contract schema, and the zero-leftover oracle is run after each step and proved on seeded orphans.
// Needs docker and an ssh client. The three variants run side by side (3 light containers).
const test = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('child_process');
const { attachIdFrom } = require('../../conformance/reference/model');
const { validateAgentRow, validateHookPayload, validateTranscriptRow } = require('../contract/validate');
const hostApi = require('../harness/host');
const { waitFor } = require('./support');

const { VARIANTS, CLAUDE_PATH, TEST_HOME, claudeCommand } = hostApi;
const RUN_ID = `it${process.pid}`;
const POLL_MS = 150;
const WAIT_MS = 40000;
const HAS_DOCKER = spawnSync('docker', ['version', '--format', '{{.Server.Version}}'], { timeout: 15000 }).status === 0;
const ANSWER_ALLOW = '1';

const lines = (text) => text.split('\n').filter(Boolean);

const until = (read, what) => waitFor(read, { timeoutMs: WAIT_MS, intervalMs: POLL_MS, what });

const rows = async (host) => JSON.parse((await host.claude(['agents', '--json', '--all'])).stdout);
const waitRow = (host, id, state) => until(async () => (await rows(host)).find((r) => r.id === id && r.state === state), `job ${id} in state ${state}`);

async function start(host, scenario, prompt) {
  const { code, stdout, stderr } = await host.claude(['--bg', '--', prompt], { env: { FAKE_CLAUDE_SCENARIO: scenario } });
  assert.equal(code, 0, stderr);
  const id = attachIdFrom(stdout);
  assert.ok(id, `no attach id in ${JSON.stringify(stdout)}`);
  return id;
}

const attachWith = (host, id, keys) => host.exec(claudeCommand(['attach', id]), { input: keys });
const transcript = async (host, sessionId) => lines((await host.exec(`cat ${TEST_HOME}/.claude/projects/*/${sessionId}.jsonl`)).stdout).map((l) => JSON.parse(l));
const toolResult = (all) => all.find((r) => r.type === 'user' && Array.isArray(r.message.content) && r.message.content[0].type === 'tool_result');
const texts = (all) => all.filter((r) => r.type === 'assistant' && r.message.content[0].type === 'text').map((r) => r.message.content[0].text);

/** The per-step assertion of TE-132: nothing of this run is left on the host. */
async function assertClean(host, step) {
  const scan = await host.leftovers({ wait: 3 });
  assert.equal(scan.ok, true, `leftover processes after "${step}": ${JSON.stringify(scan.leftovers)}`);
}

async function stopEveryJob(host) {
  for (const row of await rows(host)) if (row.pid) await host.claude(['stop', row.id]);
}

async function installHooks(host, events, decisions = {}) {
  const hooks = {};
  for (const event of events) {
    const reply = decisions[event] ? `; printf '%s' '${JSON.stringify(decisions[event])}'` : '';
    hooks[event] = [{ hooks: [{ type: 'command', command: `cat >> "$HOME/payloads.jsonl"; echo >> "$HOME/payloads.jsonl"${reply}` }] }];
  }
  const written = await host.exec(`mkdir -p ${TEST_HOME}/.claude && cat > ${TEST_HOME}/.claude/settings.json`, { input: JSON.stringify({ hooks }) });
  assert.equal(written.code, 0, written.stderr);
}

/** Starts a named test per variant, concurrently, each with one container. */
test('fake host images: scenarios over ssh and the zero-leftover assertion', { skip: !HAS_DOCKER && 'no docker daemon', concurrency: VARIANTS.length }, async (t) => {
  t.after(async () => assert.deepEqual(await hostApi.removeRun(RUN_ID), [], 'every container was removed by its own test'));
  await Promise.all(VARIANTS.map((variant) => t.test(variant.name, async (v) => {
    await hostApi.ensureImage(variant);
    const host = await hostApi.startHost(variant, { runId: `${RUN_ID}-${variant.name}`.replaceAll('.', '-') });
    v.after(() => host.stop());

    await v.test('the server reports the pinned OpenSSH version and runs under tini', async () => {
      // OpenSSH 10 no longer puts the portable `p1` suffix in the SSH banner.
      assert.ok(host.banner.startsWith(`OpenSSH_${variant.openssh.replace(/p\d+$/, '')}`), host.banner);
      assert.equal((await host.dockerExec(['cat', '/proc/1/comm'])).stdout.trim(), 'tini');
      assert.equal((await host.exec('echo $SHELL')).stdout.trim(), variant.loginShell);
    });

    await v.test('a terminal opens and keeps its connection', async () => {
      const result = await host.exec('tty && echo open', { tty: true });
      assert.equal(result.code, 0, result.stderr);
      assert.match(result.stdout, /^\/dev\/pts\/\d+\r?\nopen/);
    });

    await v.test('claude is found through the login shell and the known install folder, not through a plain ssh command', async () => {
      assert.notEqual((await host.exec('command -v claude')).code, 0);
      assert.equal((await host.exec('$SHELL -lc "command -v claude"')).stdout.trim(), CLAUDE_PATH);
      assert.equal((await host.exec(`${CLAUDE_PATH} --version`)).stdout, '2.1.348 (Claude Code)\n');
      assert.equal((await host.exec('$SHELL -lc "claude --version"')).stdout, '2.1.348 (Claude Code)\n');
    });

    await v.test('echo: the prompt arrives untouched in received.txt and the transcript', async () => {
      const prompt = 'héllo 👋🏽 مرحبا';
      const id = await start(host, 'echo', prompt);
      const row = await waitRow(host, id, 'done');
      assert.deepEqual(validateAgentRow(row), []);
      assert.equal((await host.exec(`cat ${TEST_HOME}/.fake-claude/received.txt`)).stdout, `${prompt}\n`);
      const all = await transcript(host, row.sessionId);
      assert.deepEqual(all.filter((r) => r.type === 'user').map((r) => r.message.content), [prompt]);
      assert.deepEqual(all.flatMap((r) => validateTranscriptRow(r)), []);
      assert.match((await host.claude(['logs', id])).stdout, /> héllo/);
      await stopEveryJob(host);
      await assertClean(host, 'echo');
    });

    await v.test('approve-rm: hooks fire with schema-valid payloads; a hook allow runs the tool', async () => {
      const allow = { hookSpecificOutput: { hookEventName: 'PermissionRequest', decision: { behavior: 'allow' } } };
      await installHooks(host, ['SessionStart', 'PreToolUse', 'PermissionRequest', 'PostToolUse', 'Stop'], { PermissionRequest: allow });
      const id = await start(host, 'approve-rm', 'remove the build folder');
      const row = await waitRow(host, id, 'done');
      const payloads = lines((await host.exec(`cat ${TEST_HOME}/payloads.jsonl`)).stdout).map((l) => JSON.parse(l));
      assert.deepEqual(new Set(payloads.map((p) => p.hook_event_name)), new Set(['SessionStart', 'PreToolUse', 'PermissionRequest', 'PostToolUse', 'Stop']));
      assert.deepEqual(payloads.flatMap((p) => validateHookPayload(p)), []);
      assert.equal(toolResult(await transcript(host, row.sessionId)).permissionDecision.source, 'hook');
      await host.exec(`rm ${TEST_HOME}/.claude/settings.json ${TEST_HOME}/payloads.jsonl`);
      await stopEveryJob(host);
      await assertClean(host, 'approve-rm by hook');
    });

    await v.test('approve-rm without a hook: the row is blocked and the attach terminal answers; its keystroke is on the oracle', async () => {
      const id = await start(host, 'approve-rm', 'remove it');
      const blocked = await waitRow(host, id, 'blocked');
      assert.deepEqual([blocked.status, blocked.waitingFor], ['waiting', 'permission prompt']);
      assert.equal((await attachWith(host, id, ANSWER_ALLOW)).code, 0);
      const row = await waitRow(host, id, 'done');
      assert.equal(toolResult(await transcript(host, row.sessionId)).permissionDecision.source, 'user_temporary');
      const events = lines((await host.exec(`cat ${TEST_HOME}/.fake-claude/tui-events.jsonl`)).stdout).map((l) => JSON.parse(l)).filter((e) => e.job === id);
      assert.deepEqual(events.filter((e) => e.k === 'dialog-input').map((e) => [e.dialogKind, e.hex]), [['permission', '31']]);
      await stopEveryJob(host);
      await assertClean(host, 'approve-rm by terminal');
    });

    await v.test('question, plan, compaction, disconnect and long-work each run to completion over ssh', async () => {
      const question = await start(host, 'question', 'ask me');
      assert.equal((await waitRow(host, question, 'blocked')).waitingFor, 'input needed');
      await attachWith(host, question, '2');
      const questionRow = await waitRow(host, question, 'done');
      assert.deepEqual(toolResult(await transcript(host, questionRow.sessionId)).toolUseResult.answers, { 'Pick a colour?': 'Blue' });

      const plan = await start(host, 'plan', 'plan it');
      assert.equal((await waitRow(host, plan, 'blocked')).waitingFor, 'permission prompt');
      await attachWith(host, plan, ANSWER_ALLOW);
      const planRow = await waitRow(host, plan, 'done');
      assert.match(toolResult(await transcript(host, planRow.sessionId)).message.content[0].content, /approved your plan/);

      const compaction = await start(host, 'compaction', 'long task');
      const compactionRow = await waitRow(host, compaction, 'done');
      const compacted = await transcript(host, compactionRow.sessionId);
      assert.equal(compacted.find((r) => r.subtype === 'compact_boundary').compactMetadata.preTokens, 180000);
      assert.deepEqual(compacted.flatMap((r) => validateTranscriptRow(r)), []);

      const disconnect = await start(host, 'disconnect', 'numbers');
      await waitRow(host, disconnect, 'blocked');
      await attachWith(host, disconnect, ANSWER_ALLOW);
      const disconnectRow = await waitRow(host, disconnect, 'done');
      assert.equal(texts(await transcript(host, disconnectRow.sessionId)).length, 6);

      const longWork = await start(host, 'long-work', 'work');
      const longRow = await waitRow(host, longWork, 'done');
      assert.deepEqual(texts(await transcript(host, longRow.sessionId)), Array.from({ length: 40 }, (_, i) => `message ${i + 1}`));
      for (const row of await rows(host)) assert.deepEqual(validateAgentRow(row), [], row.id);
      await stopEveryJob(host);
      await assertClean(host, 'question, plan, compaction, disconnect, long-work');
    });

    await v.test('/cd and /rename over ssh: the transcript moves, a new job is listed, the old one stays', async () => {
      await host.exec(`mkdir -p ${TEST_HOME}/work/second`);
      const id = await start(host, 'echo', 'hi');
      const row = await waitRow(host, id, 'done');
      await host.claude(['--resume', id, '--bg', '--', '/rename renamed over ssh']);
      await until(async () => (await rows(host)).find((r) => r.id === id && r.name === 'renamed over ssh'), 'rename');
      await host.claude(['--resume', id, '--bg', '--', `/cd ${TEST_HOME}/work/second`]);
      const moved = await until(async () => (await rows(host)).find((r) => r.sessionId === row.sessionId && r.cwd === `${TEST_HOME}/work/second` && r.state === 'done'), 'the new job');
      assert.notEqual(moved.id, id);
      assert.equal((await host.exec(`ls ${TEST_HOME}/.claude/projects | grep -c second`)).stdout.trim(), '1');
      await stopEveryJob(host);
      await assertClean(host, '/cd');
    });

    await v.test('forced disconnect: a clean command ends with the channel; an unwrapped long command is found as an orphan', async () => {
      const clean = `${host.runId}-clean`;
      const cat = host.spawnSsh('cat', { run: clean });
      await until(async () => (await host.leftovers({ run: clean })).leftovers.some((p) => p.comm === 'cat'), 'cat to start');
      cat.kill('SIGKILL');
      const scan = await host.leftovers({ run: clean, wait: 20 });
      assert.equal(scan.ok, true, `a command that reads stdin ends when the channel closes: ${JSON.stringify(scan.leftovers)}`);

      const dirty = `${host.runId}-dirty`;
      const sleeper = host.spawnSsh('sleep 600', { run: dirty });
      const running = await until(async () => (await host.leftovers({ run: dirty })).leftovers.find((p) => p.comm === 'sleep'), 'sleep to start');
      sleeper.kill('SIGKILL');
      await until(async () => (await host.leftovers({ run: dirty })).leftovers.every((p) => p.comm === 'sleep'), 'the sshd session to end');
      const left = await host.leftovers({ run: dirty });
      assert.equal(left.ok, false, 'sshd does not signal a command without a terminal: this is the orphan TE-20 prevents');
      assert.deepEqual(left.leftovers.map((p) => [p.comm, p.pid]), [['sleep', running.pid]]);
      await host.dockerExec(['kill', '-9', String(running.pid)]);
      assert.equal((await host.leftovers({ run: dirty, wait: 5 })).ok, true);
    });

    await v.test('seeded orphan: setsid, own session, carrying the marker, is found and fails; another run\'s process is not counted', async () => {
      const mine = `${host.runId}-seeded`;
      const other = `${host.runId}-other`;
      // `setsid cmd &` works with util-linux and with BusyBox (which has no -f): the forked child is not a group leader, so it gets its own session.
      const seed = (marker) => host.dockerExec(['sh', '-c', `setsid env FAMILIAR_RUN=${marker} sleep 600 </dev/null >/dev/null 2>&1 &`], { user: 'famtest' });
      assert.equal((await seed(mine)).code, 0);
      assert.equal((await seed(other)).code, 0);
      const scan = await until(async () => { const s = await host.leftovers({ run: mine }); return s.leftovers.length ? s : false; }, 'the seeded orphan');
      assert.equal(scan.ok, false);
      assert.equal(scan.leftovers.length, 1, 'only the process of this run');
      const [orphan] = scan.leftovers;
      assert.deepEqual([orphan.comm, orphan.sid === orphan.pid, orphan.uid], ['sleep', true, 1000]);
      assert.match(orphan.reasons[0], new RegExp(`marker FAMILIAR_RUN=${mine}`));
      const theirs = await host.leftovers({ run: other });
      assert.equal(theirs.leftovers.length, 1);
      assert.notEqual(theirs.leftovers[0].pid, orphan.pid);
      await host.dockerExec(['kill', '-9', String(orphan.pid), String(theirs.leftovers[0].pid)]);
      assert.equal((await host.leftovers({ run: mine, wait: 5 })).ok, true);
      assert.equal((await host.leftovers({ run: other, wait: 5 })).ok, true);
    });

    await v.test('at the end no process of the stub is left: every job was stopped and nothing carries its state folder', async () => {
      await stopEveryJob(host);
      const scan = await host.leftovers({ marker: `FAKE_CLAUDE_STATE=${TEST_HOME}/.fake-claude`, wait: 5 });
      assert.equal(scan.ok, true, JSON.stringify(scan.leftovers));
    });
  })));
});
