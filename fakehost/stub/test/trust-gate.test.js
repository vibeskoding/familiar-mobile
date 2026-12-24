'use strict';
// The trust gate (TE-39): no session starts in a folder nobody trusted, and only the person's "Yes" trusts one.
const assert = require('node:assert/strict');
const { spawn, spawnSync } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('node:test');
const { pollUntil } = require('../../lib/wait');
const { createSandbox } = require('../../test/support');

const CLAUDE = path.join(__dirname, '..', 'bin', 'claude');
const WAIT = { timeoutMs: 10_000, intervalMs: 25 };
const skip = spawnSync('script', ['--version']).status !== 0 && 'util-linux `script` is not installed';

const events = (box) => {
  const file = path.join(box.dirs.state, 'tui-events.jsonl');
  return fs.existsSync(file) ? fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((line) => JSON.parse(line)) : [];
};

/** `claude` without a verb in the project folder, on a terminal of 80 columns and 24 rows. */
function claudeInTerminal(box) {
  const child = spawn('script', ['-qec', `stty rows 24 cols 80 && exec '${process.execPath}' '${CLAUDE}'`, '/dev/null'], { cwd: box.dirs.project, env: { ...process.env, ...box.env }, stdio: ['pipe', 'pipe', 'ignore'] });
  const exited = new Promise((resolve) => child.on('exit', resolve));
  let output = '';
  child.stdout.setEncoding('utf8').on('data', (text) => {
    output += text;
  });
  const shows = (part) => pollUntil(() => output.includes(part), { ...WAIT, what: part });
  return { press: (keys) => child.stdin.write(keys), shows, exited, close: () => (child.kill('SIGTERM'), exited) };
}

test('with the gate on, a background session is refused until the folder is trusted', async (t) => {
  const box = createSandbox('trust-gate', { FAKE_CLAUDE_TRUST_GATE: '1' });
  t.after(() => box.cleanup());
  const refused = await box.run(['--bg', '--', 'first']);
  assert.equal(refused.code, 1);
  assert.match(refused.stderr, /Workspace not trusted/);
  assert.equal((await box.run(['agents', '--json', '--all'])).stdout.trim(), '[]', 'nothing was recorded');
  fs.writeFileSync(path.join(box.dirs.state, 'trusted-folders'), `${fs.realpathSync(box.dirs.project)}\n`);
  assert.equal((await box.run(['--bg', '--', 'first'])).code, 0);
});

test('the file in the state folder turns the gate on too, and without it nothing changes', async (t) => {
  const box = createSandbox('trust-gate-file');
  t.after(() => box.cleanup());
  assert.equal((await box.run(['--bg', '--', 'first'])).code, 0);
  fs.writeFileSync(path.join(box.dirs.state, 'trust-gate'), '');
  assert.equal((await box.run(['--bg', '--', 'second'])).code, 1);
});

test('"No, exit" ends the process and trusts nothing', { skip }, async (t) => {
  const box = createSandbox('trust-no', { FAKE_CLAUDE_TRUST_GATE: '1' });
  let terminal = null;
  t.after(async () => {
    await terminal?.close();
    await box.cleanup();
  });
  terminal = claudeInTerminal(box);
  await terminal.shows('Do you trust the files in this folder?');
  terminal.press('\x1b[B');
  await terminal.shows('❯ 2. No, exit');
  terminal.press('\r');
  assert.equal(await terminal.exited, 1);
  assert.equal(fs.existsSync(path.join(box.dirs.state, 'trusted-folders')), false);
  assert.deepEqual(events(box).filter((e) => e.k === 'trust-answer').map((e) => e.trusted), [false]);
});

test('"Yes" trusts the folder and opens the session', { skip }, async (t) => {
  const box = createSandbox('trust-yes', { FAKE_CLAUDE_TRUST_GATE: '1' });
  let terminal = null;
  t.after(async () => {
    await terminal?.close();
    await box.cleanup();
  });
  terminal = claudeInTerminal(box);
  await terminal.shows('Do you trust the files in this folder?');
  assert.equal(events(box).some((e) => e.k === 'trust-input'), false, 'nothing is typed by itself');
  terminal.press('1');
  const trusted = path.join(box.dirs.state, 'trusted-folders');
  await pollUntil(() => fs.existsSync(trusted) && fs.readFileSync(trusted, 'utf8').includes(fs.realpathSync(box.dirs.project)), { ...WAIT, what: 'the trust file' });
  await pollUntil(async () => (await box.run(['agents', '--json'])).stdout.includes('"pid"'), { ...WAIT, what: 'the session' });
});
