'use strict';
// `claude` on a terminal ends with that terminal, as the real one does: no worker may stay behind, however the process
// that owns the terminal dies (TE-132).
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

const isRunning = (pid) => {
  try {
    process.kill(pid, 0);
    return true;
  } catch {
    return false;
  }
};

/** Starts `claude` on a terminal and resolves the pids of that process, of its worker, and the holder of the terminal. */
async function openClaude(box) {
  const holder = spawn('script', ['-qec', `stty rows 24 cols 80 && exec '${process.execPath}' '${CLAUDE}'`, '/dev/null'], { cwd: box.dirs.project, env: { ...process.env, ...box.env }, stdio: ['pipe', 'pipe', 'ignore'] });
  let output = '';
  holder.stdout.setEncoding('utf8').on('data', (text) => {
    output += text;
  });
  await pollUntil(() => output.includes('claude '), { ...WAIT, what: 'the screen' });
  const calls = fs.readFileSync(path.join(box.dirs.state, 'calls.jsonl'), 'utf8').split('\n').filter(Boolean).map((line) => JSON.parse(line));
  const owner = calls.find((call) => call.args.length === 0).pid;
  const [session] = JSON.parse((await box.run(['agents', '--json'])).stdout);
  return { holder, owner, worker: session.pid };
}

const ENDS = {
  'the terminal is taken away': ({ holder }) => holder.kill('SIGKILL'),
  'the process on the terminal is killed': ({ owner }) => process.kill(owner, 'SIGKILL'),
  'the process is hung up twice in a row': ({ owner }) => {
    process.kill(owner, 'SIGHUP');
    setTimeout(() => isRunning(owner) && process.kill(owner, 'SIGHUP'), 5);
  },
};

for (const [name, end] of Object.entries(ENDS)) {
  test(`no worker stays behind when ${name}`, { skip }, async (t) => {
    const box = createSandbox('interactive-end');
    let opened = null;
    t.after(async () => {
      opened?.holder.kill('SIGKILL');
      await box.cleanup();
    });
    opened = await openClaude(box);
    assert.equal(isRunning(opened.worker), true);
    end(opened);
    await pollUntil(() => !isRunning(opened.worker) && !isRunning(opened.owner), { ...WAIT, what: 'both processes to end' });
  });
}
