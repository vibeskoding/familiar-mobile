'use strict';
// Shared helpers of the fake host tests. Scratch folders live under <repo>/.cache/ (git-ignored), never in a system temp folder.
const { execFile } = require('child_process');
const fs = require('fs');
const path = require('path');
const { findLeftovers } = require('../oracle/leftovers');
const { snapshot } = require('../oracle/procscan');
const { pollUntil } = require('../lib/wait');

const REPO = path.resolve(__dirname, '..', '..');
const CACHE = path.join(REPO, '.cache', 'fakehost-tests');
const CLAUDE_BIN = path.join(REPO, 'fakehost', 'stub', 'bin', 'claude');
const DEFAULT_TIMEOUT_MS = 15000;
const DEFAULT_INTERVAL_MS = 20;

/** Polls `read()` until it returns a truthy value; throws after `timeoutMs`. The only waiting the tests do, always bounded. */
const waitFor = (read, { timeoutMs = DEFAULT_TIMEOUT_MS, intervalMs = DEFAULT_INTERVAL_MS, what = 'condition' } = {}) => pollUntil(read, { timeoutMs, intervalMs, what });

const readJsonl = (file) => (fs.existsSync(file) ? fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l)) : []);

/**
 * A private world for the stub: state folder, config folder and a project folder, with the stub environment pointing at them.
 * Every process the sandbox started is found by its FAKE_CLAUDE_STATE value, so `cleanup` can stop and check them.
 */
function createSandbox(name, extraEnv = {}) {
  fs.mkdirSync(CACHE, { recursive: true });
  const root = fs.mkdtempSync(path.join(CACHE, `${name}-`));
  const dirs = { state: path.join(root, 'state'), config: path.join(root, 'config'), project: path.join(root, 'project') };
  Object.values(dirs).forEach((d) => fs.mkdirSync(d, { recursive: true }));
  const env = {
    PATH: process.env.PATH,
    HOME: root,
    CLAUDE_CONFIG_DIR: dirs.config,
    FAKE_CLAUDE_STATE: dirs.state,
    FAKE_CLAUDE_TIME_SCALE: '0',
    FAKE_CLAUDE_SEED: name,
    ...extraEnv,
  };

  function run(args, { cwd = dirs.project, input, timeoutMs = DEFAULT_TIMEOUT_MS, env: more = {} } = {}) {
    return new Promise((resolve) => {
      const child = execFile(process.execPath, [CLAUDE_BIN, ...args], { cwd, env: { ...env, ...more }, timeout: timeoutMs, encoding: 'utf8' }, (error, stdout, stderr) => {
        resolve({ code: error ? (typeof error.code === 'number' ? error.code : 1) : 0, stdout, stderr });
      });
      if (input !== undefined) child.stdin.end(input);
      else child.stdin.end();
    });
  }

  const rows = async () => JSON.parse((await run(['agents', '--json', '--all'])).stdout);
  const marker = { name: 'FAKE_CLAUDE_STATE', value: dirs.state };
  const leftovers = () => findLeftovers(snapshot(), { marker, selfPid: process.pid, zombies: 'marked' });

  /**
   * Stops every job of the sandbox, then checks that no process carrying its state folder is still alive. A clean sandbox is
   * removed. With a leak the folder is kept, renamed `failed-<name>` (its logs are the evidence), the leaked processes are killed
   * (they would run on against a folder that no longer matches), and the test fails.
   */
  async function cleanup() {
    const jobs = await rows().catch(() => []);
    for (const row of jobs) if (row.pid) await run(['stop', row.id]);
    const left = await waitFor(() => (leftovers().length === 0 ? [] : false), { timeoutMs: 5000, what: 'no leftover process' }).then(() => [], () => leftovers());
    if (path.dirname(root) !== CACHE) return;
    if (!left.length) {
      fs.rmSync(root, { recursive: true, force: true });
      return;
    }
    const evidence = path.join(CACHE, `failed-${path.basename(root)}`);
    fs.renameSync(root, evidence);
    for (const p of left) {
      try {
        process.kill(p.pid, 'SIGKILL');
      } catch {
        // Gone already.
      }
    }
    throw new Error(`leftover processes after the test: ${JSON.stringify(left.map((p) => `${p.pid} ${p.cmdline}`))}; evidence kept in ${evidence}`);
  }

  return {
    root, dirs, env, run, rows, cleanup, leftovers, marker,
    receivedFile: path.join(dirs.state, 'received.txt'),
    hookLog: path.join(dirs.state, 'hooks.jsonl'),
    tuiLog: path.join(dirs.state, 'tui-events.jsonl'),
    transcriptsOf: (sessionId) => {
      const projects = path.join(dirs.config, 'projects');
      if (!fs.existsSync(projects)) return [];
      return fs.readdirSync(projects).map((d) => path.join(projects, d, `${sessionId}.jsonl`)).filter((f) => fs.existsSync(f));
    },
  };
}

/** Writes an executable shell script at `file` and returns its path. */
function writeScript(file, body) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, `#!/bin/sh\n${body}\n`, { mode: 0o755 });
  return file;
}

module.exports = { createSandbox, waitFor, readJsonl, writeScript, REPO, CACHE, CLAUDE_BIN };
