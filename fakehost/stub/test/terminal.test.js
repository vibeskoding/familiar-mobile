'use strict';
// The stub on real terminals (through `script` of util-linux): what the driver of the phone sees when it attaches.
const assert = require('node:assert/strict');
const { spawn, spawnSync } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('node:test');
const { attachIdFrom } = require('../../../conformance/reference/model');
const { pollUntil } = require('../../lib/wait');
const { createSandbox } = require('../../test/support');
const { workerCommand } = require('../src/spawn');

const CLAUDE = path.join(__dirname, '..', 'bin', 'claude');
const WAIT = { timeoutMs: 10_000, intervalMs: 25 };
const skip = spawnSync('script', ['--version']).status !== 0 && 'util-linux `script` is not installed';

/** Attaches in a terminal of 80 columns and 24 rows. `screen()` is the text after the last whole redraw. */
function attachInTerminal(box, id) {
  const child = spawn('script', ['-qec', `stty rows 24 cols 80 && exec '${process.execPath}' '${CLAUDE}' attach ${id}`, '/dev/null'], { cwd: box.dirs.project, env: { ...process.env, ...box.env }, stdio: ['pipe', 'pipe', 'ignore'] });
  const exited = new Promise((resolve) => child.on('exit', resolve));
  let output = '';
  child.stdout.setEncoding('utf8').on('data', (text) => {
    output += text;
  });
  const screen = () => output.slice(output.lastIndexOf('\x1b[H\x1b[2J') + '\x1b[H\x1b[2J'.length).split(/\r*\n/); // the terminal itself adds a CR to every LF
  return {
    screen,
    press: (keys) => child.stdin.write(keys),
    shows: (what, done) => pollUntil(() => done(screen()), { ...WAIT, what }).catch((error) => {
      throw new Error(`${error.message}; the screen was:\n${screen().join('\n')}`);
    }),
    close: () => {
      child.kill('SIGTERM');
      return exited;
    },
  };
}

test('a session gets a terminal by the variable or by the file in the state folder, and has none otherwise', async (t) => {
  const box = createSandbox('terminal-switch');
  t.after(() => box.cleanup());
  const command = (env) => workerCommand('0123abcd', { ...box.env, ...env })[0];
  assert.deepEqual([command({}), command({ FAKE_CLAUDE_PTY: '0' }), command({ FAKE_CLAUDE_PTY: '1' })], [process.execPath, process.execPath, 'script']);
  fs.writeFileSync(path.join(box.dirs.state, 'terminal'), '');
  assert.equal(command({}), 'script');
});

test('a session has a terminal with a size, and an attached one shows the box, sends, and rewinds', { skip }, async (t) => {
  const box = createSandbox('terminal', { FAKE_CLAUDE_PTY: '1' });
  let terminal = null;
  t.after(async () => {
    await terminal?.close();
    await box.cleanup();
  });
  const id = attachIdFrom((await box.run(['--bg', '--', 'first prompt'])).stdout);
  const [record] = fs.readdirSync(path.join(box.dirs.state, 'sessions')).map((f) => JSON.parse(fs.readFileSync(path.join(box.dirs.state, 'sessions', f), 'utf8')));
  const device = fs.readlinkSync(`/proc/${record.pid}/fd/0`);
  assert.match(device, /^\/dev\/pts\/\d+$/);
  assert.equal(spawnSync('stty', ['-F', device, 'size'], { encoding: 'utf8' }).stdout.trim(), '40 100');

  terminal = attachInTerminal(box, id);
  const isIdle = (rows) => rows.at(-1).trim() === '⏸ manual mode on' && rows.at(-3) === '❯ ';
  await terminal.shows('the empty message box', isIdle);
  terminal.press('\x1b[200~second prompt\x1b[201~');
  await terminal.shows('the draft', (rows) => rows.at(-3) === '❯ second prompt');
  terminal.press('\r');
  await terminal.shows('the turn and an empty box', (rows) => isIdle(rows) && rows.some((r) => r.includes('> second prompt')));

  terminal.press('\x1b\x1b');
  await terminal.shows('the list of prompts', (rows) => rows.includes('    second prompt') && rows.includes('  ❯ (current)'));
  terminal.press('\x1b[A');
  await terminal.shows('the cursor on the last prompt', (rows) => rows.includes('  ❯ second prompt'));
  terminal.press('\r');
  await terminal.shows('the question', (rows) => rows.some((r) => r.endsWith('2. Restore conversation')));
  terminal.press('2');
  await terminal.shows('the prompt back in the box', (rows) => rows.at(-3) === '❯ second prompt');
  terminal.press('\r');
  const file = path.join(box.dirs.config, 'projects');
  const rows = () => fs.readdirSync(file, { recursive: true }).filter((f) => f.endsWith('.jsonl')).flatMap((f) => fs.readFileSync(path.join(file, f), 'utf8').trim().split('\n').map((l) => JSON.parse(l)));
  const twins = await pollUntil(() => {
    const found = rows().filter((r) => r.type === 'user' && r.message.content === 'second prompt');
    return found.length === 2 && found;
  }, { ...WAIT, what: 'the prompt sent again' });
  assert.equal(twins[0].parentUuid, twins[1].parentUuid, 'both hang on the row before the prompt');
});
