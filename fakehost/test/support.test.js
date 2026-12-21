'use strict';
// The sandbox helper must keep its evidence when a test leaks a process (Q10).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');
const { createSandbox, waitFor, CACHE } = require('./support');

test('cleanup with a leaked process keeps the sandbox folder as evidence, kills the leak and fails (Q10)', async () => {
  const box = createSandbox('leak');
  const leaked = spawn('sleep', ['60'], { env: { PATH: process.env.PATH, FAKE_CLAUDE_STATE: box.dirs.state }, stdio: 'ignore', detached: true });
  fs.writeFileSync(path.join(box.dirs.state, 'evidence.txt'), 'the log of the failing test');
  await waitFor(() => box.leftovers().length === 1, { what: 'the leaked process to be visible' });
  const evidence = path.join(CACHE, `failed-${path.basename(box.root)}`);
  try {
    await assert.rejects(box.cleanup(), /leftover processes after the test.*sleep 60.*evidence kept in/s);
    assert.equal(fs.readFileSync(path.join(evidence, 'state', 'evidence.txt'), 'utf8'), 'the log of the failing test', 'the folder was not deleted');
    assert.equal(fs.existsSync(box.root), false, 'it was moved, not copied');
    await waitFor(() => leaked.exitCode !== null || leaked.signalCode !== null, { what: 'the leaked process to be killed' });
    assert.equal(leaked.signalCode, 'SIGKILL', 'it is not left running against a folder that no longer matches its state');
  } finally {
    leaked.kill('SIGKILL');
    fs.rmSync(evidence, { recursive: true, force: true });
  }
});

test('cleanup of a clean sandbox removes it', async () => {
  const box = createSandbox('clean');
  await box.cleanup();
  assert.equal(fs.existsSync(box.root), false);
  assert.equal(fs.existsSync(path.join(CACHE, `failed-${path.basename(box.root)}`)), false);
});
