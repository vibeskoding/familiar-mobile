'use strict';
// The demo kit on this machine: the fake CLI, a home folder of the test and no container. Every test ends what it
// started and checks that no process with its run marker is left.
const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('crypto');
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const { pollUntil } = require('../../lib/wait');
const { scanUntilClean } = require('../../oracle/leftovers');
const { scratchDir } = require('../../test/scratch');
const { writeDemoFiles, PROVENANCE, EDIT_BYTES, CSV_ROWS } = require('../files');
const { createKit, SCENARIOS, closePanel, writeConflict, reset } = require('../seed');
const { main, MARKER } = require('../familiar-demo');

const WAIT_S = 10;
const read = (file) => fs.readFileSync(file);
const sha = (file) => crypto.createHash('sha256').update(read(file)).digest('hex');
const rowsOf = (file) => read(file).toString('utf8').split('\n').filter(Boolean).map((line) => JSON.parse(line));

/** Every file of `dir` outside `.git`, by its path from there. */
const filesOf = (dir) => fs.readdirSync(dir, { recursive: true }).map(String)
  .filter((name) => !name.split(path.sep).includes('.git') && fs.statSync(path.join(dir, name)).isFile())
  .sort();

/** A kit in a home folder of its own, and `end()` that resets it and removes the folder. */
function box(t) {
  const home = scratchDir('demo');
  const run = `demo-${crypto.randomBytes(4).toString('hex')}`;
  const env = { PATH: process.env.PATH, HOME: home, FAMILIAR_RUN: run, FAKE_CLAUDE_TIME_SCALE: '0.001' };
  const kit = createKit({ env, home });
  t.after(async () => {
    await reset(kit);
    const { leftovers } = await scanUntilClean({ marker: { name: 'FAMILIAR_RUN', value: run }, uid: process.getuid() }, WAIT_S);
    assert.deepEqual(leftovers, []);
    fs.rmSync(home, { recursive: true, force: true });
  });
  return kit;
}

const rowsOfAgents = (kit) => JSON.parse(kit.cli(['agents', '--json', '--all']));
const transcriptsOf = (kit) => fs.readdirSync(path.join(kit.config.configDir, 'projects'), { recursive: true })
  .map(String).filter((name) => name.endsWith('.jsonl')).map((name) => path.join(kit.config.configDir, 'projects', name));
const transcriptOf = (kit, sessionId) => transcriptsOf(kit).find((file) => file.endsWith(`${sessionId}.jsonl`));

test('the demo files are the same bytes every time and name how each was made', (t) => {
  const first = scratchDir('demo-files');
  const second = scratchDir('demo-files');
  t.after(() => [first, second].forEach((dir) => fs.rmSync(dir, { recursive: true, force: true })));
  const provenance = writeDemoFiles(path.join(first, 'out'));
  writeDemoFiles(path.join(second, 'out'));
  const names = filesOf(path.join(first, 'out'));
  assert.deepEqual(filesOf(path.join(second, 'out')), names);
  names.forEach((name) => assert.equal(sha(path.join(first, 'out', name)), sha(path.join(second, 'out', name)), name));
  assert.equal(provenance.synthetic, true);
  provenance.files.forEach((file) => assert.equal(sha(path.join(first, 'out', file.name)), file.sha256, file.name));
  const unlisted = names.filter((name) => !name.startsWith(`repo${path.sep}`) && name !== PROVENANCE && !name.startsWith('other'));
  assert.deepEqual(unlisted.sort(), provenance.files.map((file) => file.name).sort(), 'every plain file has a provenance entry');
});

test('the demo files have the sizes and encodings the demo steps count on', (t) => {
  const dir = scratchDir('demo-files');
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  writeDemoFiles(path.join(dir, 'out'), { canary: 'http://canary.invalid' });
  const of = (name) => read(path.join(dir, 'out', name));
  const edit = of('edit.txt');
  assert.equal(edit.length, EDIT_BYTES);
  assert.ok(edit.includes(0x80) && edit.includes(Buffer.from('\r\n')));
  assert.ok(!['\r', '\n'].includes(edit.subarray(-1).toString()), 'no final line end');
  assert.equal(edit.toString('latin1').replaceAll('\r\n', '').search(/[\r\n]/), -1, 'every line end is CRLF');
  assert.equal(of('data.csv').toString().split('\r\n').filter(Boolean).length, CSV_ROWS + 1);
  assert.equal(of('prompt.txt').toString(), 'héllo 👋🏽 مرحبا');
  assert.equal(of('notes.txt').subarray(1, 4).toString(), 'PNG');
  assert.equal(of('page.html').toString().split('http://canary.invalid/').length - 1, 3);
  const status = execFileSync('git', ['status', '--porcelain', '--ignored'], { cwd: path.join(dir, 'out', 'repo'), encoding: 'utf8' });
  assert.deepEqual(status.trimEnd().split('\n').sort(), [
    ' D src/remove-me.js', ' M docs/guide.md', ' M src/app.js', '!! .env', '!! ignored/', '?? notes-untracked.txt', 'A  src/added.js',
  ]);
  assert.throws(() => writeDemoFiles(path.join(dir, 'out')), /not empty/);
});

test('`states` gives one session in each state of the list', async (t) => {
  const kit = box(t);
  await SCENARIOS.states(kit);
  const rows = rowsOfAgents(kit);
  const state = (name) => rows.find((row) => row.name === name)?.state;
  assert.equal(state('Remove the build folder'), 'blocked');
  assert.equal(rows.find((row) => row.name === 'Remove the build folder').waitingFor, 'permission prompt');
  assert.equal(state('Index the sources'), 'working');
  assert.equal(state('Explain the parser'), 'done');
  assert.equal(state('Failed migration'), 'failed');
  assert.equal(state('Old refactor'), 'stopped');
  assert.equal(rows.length, 5);
  assert.equal(transcriptsOf(kit).length, 6, 'the sixth is saved only');
});

test('`panel` holds a session by a process whose parent is an editor window, until close-panel', async (t) => {
  const kit = box(t);
  await SCENARIOS.panel(kit);
  const [row] = rowsOfAgents(kit);
  assert.equal(row.kind, 'interactive');
  const parent = fs.readFileSync(`/proc/${row.pid}/status`, 'utf8').match(/^PPid:\s+(\d+)/m)[1];
  assert.ok(fs.readFileSync(`/proc/${parent}/cmdline`, 'utf8').split('\0').includes('--type=extensionHost'));
  await closePanel(kit);
  assert.deepEqual(rowsOfAgents(kit), []);
  await pollUntil(() => !fs.existsSync(`/proc/${row.pid}`), { timeoutMs: 5000, intervalMs: 50, what: 'the held process to end' });
  await assert.rejects(closePanel(kit), /no editor window/);
});

test('`echo` has three turns of the person in one conversation', async (t) => {
  const kit = box(t);
  await SCENARIOS.echo(kit);
  const [row] = rowsOfAgents(kit);
  const prompts = rowsOf(transcriptOf(kit, row.sessionId)).filter((r) => r.type === 'user').map((r) => r.message.content);
  assert.deepEqual(prompts, ['first turn: what is here', 'second turn: list the files', 'third turn: héllo 👋🏽 مرحبا']);
});

test('`modes` gives two sessions that step through their own modes', async (t) => {
  const kit = box(t);
  await SCENARIOS.modes(kit);
  assert.deepEqual(rowsOfAgents(kit).map((row) => row.name).sort(), ['m1', 'm2']);
});

test('`agents` writes the files of a finished and of a running agent', async (t) => {
  const kit = box(t);
  await SCENARIOS.agents(kit);
  const [row] = rowsOfAgents(kit);
  const main = transcriptOf(kit, row.sessionId);
  const dir = path.join(main.replace(/\.jsonl$/, ''), 'subagents');
  const files = fs.readdirSync(dir).filter((name) => name.endsWith('.jsonl'));
  assert.equal(files.length, 2);
  const launches = rowsOf(main).filter((r) => r.toolUseResult?.isAsync).map((r) => r.toolUseResult.agentId);
  assert.deepEqual(files.map((name) => name.slice('agent-'.length, -'.jsonl'.length)).sort(), launches.sort());
  const agents = files.map((name) => {
    const meta = JSON.parse(read(path.join(dir, name.replace(/jsonl$/, 'meta.json'))));
    const rows = rowsOf(path.join(dir, name));
    const calls = rows.filter((r) => r.message.content[0]?.type === 'tool_use').length;
    return { type: meta.agentType, calls, end: rows.at(-1).message.stop_reason, side: rows.every((r) => r.isSidechain) };
  }).sort((a, b) => a.type.localeCompare(b.type));
  assert.deepEqual(agents, [
    { type: 'Explore', calls: 6, end: 'end_turn', side: true },
    { type: 'general-purpose', calls: 1, end: 'tool_use', side: true },
  ]);
  assert.ok(rowsOf(main).some((r) => r.toolUseResult?.backgroundTaskId));
});

test('`context` fills two contexts, and the fuller one compacts before its next turn', async (t) => {
  const kit = box(t);
  await SCENARIOS.context(kit);
  const rows = rowsOfAgents(kit);
  const tokens = (row) => rowsOf(transcriptOf(kit, row.sessionId)).findLast((r) => r.type === 'assistant').message.usage.input_tokens;
  const full = rows.find((row) => row.name === 'Context at 96 percent');
  assert.equal(tokens(rows.find((row) => row.name === 'Context at 62 percent')), 124000);
  assert.equal(tokens(full), 192000);
  kit.cli(['--resume', full.id, '--bg', '--', 'go on']);
  await pollUntil(() => rowsOf(transcriptOf(kit, full.sessionId)).some((r) => r.subtype === 'compact_boundary'), {
    timeoutMs: 10000, intervalMs: 100, what: 'the compaction',
  });
});

test('`untrusted` refuses a start in the new folder and keeps the demo folder trusted', async (t) => {
  const kit = box(t);
  await SCENARIOS.untrusted(kit);
  assert.throws(() => kit.cli(['--bg', '--', 'hi'], { cwd: path.join(kit.root, 'untrusted-project') }), /Workspace not trusted/);
  await kit.start('Still trusted');
});

test('every other scenario seeds on a computer that has nothing yet', async (t) => {
  const kit = box(t);
  for (const name of ['approve-rm', 'question', 'plan', 'long-work', 'organise']) await SCENARIOS[name](kit);
  assert.equal(rowsOfAgents(kit).length, 7);
});

test('`setup` adds the settings the set-up views show and keeps what is there', async (t) => {
  const kit = box(t);
  const settings = path.join(kit.config.configDir, 'settings.json');
  fs.mkdirSync(kit.config.configDir, { recursive: true });
  fs.writeFileSync(settings, JSON.stringify({ hooks: {}, model: 'kept' }));
  await SCENARIOS.setup(kit);
  const after = JSON.parse(read(settings));
  assert.deepEqual([after.model, after.hooks], ['kept', {}]);
  assert.deepEqual(after.permissions.allow, ['Bash(ls:*)']);
  assert.equal(Object.keys(JSON.parse(read(path.join(kit.home, '.claude.json'))).mcpServers).length, 2);
});

test('a write for the conflict step changes one byte and keeps size and time', (t) => {
  const kit = box(t);
  const file = path.join(kit.folder(), 'edit.txt');
  const before = { bytes: read(file), stat: fs.statSync(file) };
  writeConflict(kit, 'edit.txt');
  const after = read(file);
  assert.equal(after.length, before.bytes.length);
  assert.equal(after.reduce((count, byte, at) => count + (byte !== before.bytes[at] ? 1 : 0), 0), 1);
  assert.equal(Math.floor(fs.statSync(file).mtimeMs / 1000), Math.floor(before.stat.mtimeMs / 1000));
  assert.throws(() => writeConflict(kit, '../../outside'), /not a demo file/);
});

test('the command refuses a computer without the marker and an unknown scenario', async (t) => {
  const home = scratchDir('demo');
  t.after(() => fs.rmSync(home, { recursive: true, force: true }));
  const env = { PATH: process.env.PATH, HOME: home };
  await assert.rejects(main(['reset'], env), /not a demo computer/);
  await assert.rejects(main(['seed', 'toString'], env), /unknown scenario/);
  fs.writeFileSync(path.join(home, MARKER), '');
  await assert.rejects(main(['reset'], { ...env, CLAUDE_CONFIG_DIR: '/tmp/elsewhere' }), /outside the home folder/);
});
