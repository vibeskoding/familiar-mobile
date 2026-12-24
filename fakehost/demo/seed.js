'use strict';
// The demo kit (TE-160): puts the fake computer into the state a demo step names (docs/plan/03-milestones.md). It drives
// the stub CLI where a running session is needed, and writes records and transcripts where only history is.
const { execFileSync, spawn } = require('child_process');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { pollUntil } = require('../lib/wait');
const { resolveConfig } = require('../stub/src/config');
const { createSource } = require('../stub/src/determinism');
const { createStore, isWorkerAlive, shortIdOf } = require('../stub/src/store');
const { createTranscript, transcriptPath } = require('../stub/src/transcript');
const { trustFolder } = require('../stub/src/trust');
const { writeDemoFiles } = require('./files');

const CLI = path.join(__dirname, '..', 'stub', 'bin', 'claude');
const PANEL = path.join(__dirname, 'panel.js');
const CLI_TIMEOUT_MS = 30000;
const WAIT_MS = 30000;
const POLL_MS = 100;
const EDIT_LINE = 10;
// What the read-only views of the set-up show: two MCP servers, one hook, permission rules and a memory file.
const DEMO_SETTINGS = Object.freeze({
  permissions: { allow: ['Bash(ls:*)'], deny: ['Read(./.env)'] },
  hooks: { PostToolUse: [{ matcher: 'Edit', hooks: [{ type: 'command', command: 'true' }] }] },
});
const DEMO_SERVERS = Object.freeze({
  'demo-files': { type: 'stdio', command: 'true', args: [] },
  'demo-web': { type: 'http', url: 'http://10.0.2.2:8477/mcp' },
});
const DEMO_MEMORY = '# Demo memory\n\nAnswer in short sentences.\n';
// A seeded session waits for the person for as long as a demo takes, not the minutes a test gives it.
const DEMO_LIMITS = Object.freeze({ FAKE_CLAUDE_MAX_LIFETIME_S: '14400', FAKE_CLAUDE_DIALOG_TIMEOUT_S: '14400' });

/** What every step works with: the folders of the user and the stub the sessions run with. */
function createKit({ env = process.env, home = env.HOME } = {}) {
  const config = resolveConfig(env, home);
  const store = createStore(config.sessionsDir);
  const root = path.join(home, 'demo');
  const files = path.join(root, 'demo-files');

  const folder = () => {
    if (!fs.existsSync(files)) writeDemoFiles(files, { repo: hasGit() });
    return files;
  };

  const cli = (args, { cwd = folder(), extra = {} } = {}) => execFileSync(process.execPath, [CLI, ...args], {
    cwd, env: { ...env, HOME: home, ...DEMO_LIMITS, ...extra }, timeout: CLI_TIMEOUT_MS, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'],
  });

  const waitFor = (id, state) => pollUntil(() => store.get(id)?.state === state, {
    timeoutMs: WAIT_MS, intervalMs: POLL_MS, what: `session ${id} to be ${state}`,
  });

  /** Starts a background session that plays `scenario` and waits until it is `state`. Resolves its job id. */
  async function start(name, { prompt = name, scenario = 'echo', state = 'done', modes, cwd } = {}) {
    const extra = { FAKE_CLAUDE_SCENARIO: scenario, ...(modes ? { FAKE_CLAUDE_MODES: modes.join(',') } : {}) };
    const where = cwd ?? folder();
    fs.mkdirSync(config.stateDir, { recursive: true, mode: 0o700 });
    trustFolder(config, where);
    const id = /backgrounded · ([0-9a-f]+)/.exec(cli(['--bg', `--name=${name}`, '--', prompt], { cwd: where, extra }))[1];
    await waitFor(id, state);
    return id;
  }

  /** Writes the transcript of a conversation that no process holds. Returns its session id. */
  function history(name, turns, { cwd = folder() } = {}) {
    const sessionId = crypto.randomUUID();
    const source = createSource();
    const transcript = createTranscript({ file: transcriptPath(config.configDir, cwd, sessionId), sessionId, cwd, version: config.version, source });
    for (const [prompt, answer] of turns) {
      transcript.user(prompt, source.uuid());
      transcript.assistant([{ type: 'text', text: answer }]);
    }
    transcript.title(name);
    return sessionId;
  }

  /** A job record of `sessionId` that no worker made. */
  const record = (sessionId, fields, { cwd = folder() } = {}) => store.save({
    id: shortIdOf(sessionId), sessionId, cwd, startedAt: Date.now(), fake: {}, ...fields,
  });

  return { config, store, home, root, env, folder, cli, start, history, record, waitFor };
}

const hasGit = () => {
  try {
    execFileSync('git', ['--version'], { timeout: CLI_TIMEOUT_MS, stdio: 'ignore' });
    return true;
  } catch {
    return false;
  }
};

/** Starts the stand-in of an editor window and resolves the pid of the process it holds. */
async function openPanel(kit) {
  fs.mkdirSync(kit.config.stateDir, { recursive: true, mode: 0o700 });
  const pidFile = path.join(kit.config.stateDir, 'panel.pid');
  const host = spawn(process.execPath, [PANEL, pidFile, '--type=extensionHost'], { detached: true, stdio: 'ignore' });
  host.unref();
  await pollUntil(() => fs.existsSync(pidFile), { timeoutMs: WAIT_MS, intervalMs: POLL_MS, what: 'the editor window' });
  fs.writeFileSync(path.join(kit.config.stateDir, 'panel-host.pid'), `${host.pid}\n`);
  return Number(fs.readFileSync(pidFile, 'utf8').trim());
}

/** Ends the editor window, so that the session it held is free again. */
async function closePanel(kit) {
  const hostFile = path.join(kit.config.stateDir, 'panel-host.pid');
  const pidFile = path.join(kit.config.stateDir, 'panel.pid');
  if (!fs.existsSync(hostFile)) throw new Error('no editor window is open: seed `panel` first');
  const pid = Number(fs.readFileSync(hostFile, 'utf8').trim());
  // The pid may belong to another process by now, so it is signalled only while it still runs panel.js.
  if (isPanelHost(pid)) process.kill(pid, 'SIGTERM');
  await pollUntil(() => !fs.existsSync(pidFile), { timeoutMs: WAIT_MS, intervalMs: POLL_MS, what: 'the editor window to close' });
  fs.rmSync(hostFile, { force: true });
  kit.store.list().filter((r) => r.kind === 'interactive').forEach((r) => kit.store.remove(r.id));
}

const isPanelHost = (pid) => {
  try {
    return fs.readFileSync(`/proc/${pid}/cmdline`, 'utf8').split('\0').includes(PANEL);
  } catch {
    return false;
  }
};

/** Changes one byte of line EDIT_LINE of a demo file and keeps its size and modification time. */
function writeConflict(kit, name) {
  const file = path.resolve(kit.folder(), name);
  if (!file.startsWith(`${kit.folder()}${path.sep}`)) throw new Error(`not a demo file: ${name}`);
  const { atime, mtime } = fs.statSync(file);
  const bytes = fs.readFileSync(file);
  let at = 0;
  for (let line = 1; line < EDIT_LINE; line += 1) at = bytes.indexOf(0x0a, at) + 1;
  bytes[at] = bytes[at] === 0x4c ? 0x6c : 0x4c;
  fs.writeFileSync(file, bytes);
  fs.utimesSync(file, atime, mtime);
}

/** The state each demo step starts from, by the name `03-milestones.md` gives it. */
const SCENARIOS = Object.freeze({
  async states(kit) {
    await kit.start('Remove the build folder', { scenario: 'approve-rm', state: 'blocked' });
    await kit.start('Index the sources', { scenario: 'busy', state: 'working' });
    await kit.start('Explain the parser');
    kit.record(kit.history('Failed migration', [['run the migration', 'API Error: the request could not be completed']]), {
      kind: 'background', name: 'Failed migration', state: 'failed',
    });
    const stopped = await kit.start('Old refactor');
    kit.cli(['stop', stopped]);
    kit.history('Saved notes', [['what did we decide', 'We keep the parser and replace the writer.']]);
  },
  async panel(kit) {
    const sessionId = kit.history('Held by the editor', [['fix the header', 'The header is fixed.']]);
    const pid = await openPanel(kit);
    kit.record(sessionId, { kind: 'interactive', name: 'Held by the editor', pid, status: 'idle' });
  },
  async echo(kit) {
    const id = await kit.start('Echo', { prompt: 'first turn: what is here' });
    for (const prompt of ['second turn: list the files', 'third turn: héllo 👋🏽 مرحبا']) {
      const file = kit.config.receivedFile;
      const before = fs.statSync(file).size;
      kit.cli(['--resume', id, '--bg', '--', prompt]);
      await pollUntil(() => fs.statSync(file).size > before, { timeoutMs: WAIT_MS, intervalMs: POLL_MS, what: 'the prompt' });
      await kit.waitFor(id, 'done');
    }
  },
  'approve-rm': (kit) => kit.start('Remove the build folder', { scenario: 'approve-rm', state: 'blocked' }),
  question: (kit) => kit.start('Pick a colour', { scenario: 'question', state: 'blocked' }),
  plan: (kit) => kit.start('Plan the change', { scenario: 'plan', state: 'blocked' }),
  async untrusted(kit) {
    const project = path.join(kit.root, 'untrusted-project');
    fs.mkdirSync(project, { recursive: true });
    kit.folder();
    fs.mkdirSync(kit.config.stateDir, { recursive: true, mode: 0o700 });
    fs.writeFileSync(kit.config.trustGateFile, '');
  },
  'long-work': (kit) => kit.start('Long work', { scenario: 'long-work', state: 'working' }),
  async organise(kit) {
    for (const name of ['Fix the login bug', 'Write the docs', 'Tidy the tests']) await kit.start(name);
  },
  async modes(kit) {
    const usual = ['default', 'acceptEdits', 'plan', 'auto'];
    await kit.start('m1', { modes: usual });
    await kit.start('m2', { modes: [...usual, 'bypassPermissions'] });
  },
  agents: (kit) => kit.start('Work with agents', { scenario: 'agents' }),
  async setup(kit) {
    const memory = path.join(kit.config.configDir, 'CLAUDE.md');
    fs.mkdirSync(kit.config.configDir, { recursive: true, mode: 0o700 });
    addKeys(path.join(kit.config.configDir, 'settings.json'), DEMO_SETTINGS);
    addKeys(path.join(kit.home, '.claude.json'), { mcpServers: DEMO_SERVERS });
    if (!fs.existsSync(memory)) fs.writeFileSync(memory, DEMO_MEMORY, { mode: 0o600 });
  },
  async context(kit) {
    await kit.start('Context at 62 percent', { scenario: 'context-62' });
    await kit.start('Context at 96 percent', { scenario: 'context-96' });
  },
});

/** Writes the top-level keys of `added` that the JSON file does not have yet, so what is there is kept. */
function addKeys(file, added) {
  const present = fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : {};
  fs.writeFileSync(file, `${JSON.stringify({ ...added, ...present }, null, 2)}\n`, { mode: 0o600 });
}

/** Stops every session that still runs and closes the editor window, so that nothing the kit started stays. */
async function reset(kit) {
  if (fs.existsSync(path.join(kit.config.stateDir, 'panel-host.pid'))) await closePanel(kit);
  kit.store.list().filter((r) => r.kind === 'background' && isWorkerAlive(r)).forEach((r) => kit.cli(['stop', r.id], { cwd: kit.home }));
  fs.rmSync(kit.config.stateDir, { recursive: true, force: true });
  fs.rmSync(path.join(kit.config.configDir, 'projects'), { recursive: true, force: true });
  [path.join(kit.config.configDir, 'settings.json'), path.join(kit.config.configDir, 'CLAUDE.md'), path.join(kit.home, '.claude.json')]
    .forEach((file) => fs.rmSync(file, { force: true }));
  fs.rmSync(kit.root, { recursive: true, force: true });
}

module.exports = { createKit, SCENARIOS, closePanel, writeConflict, reset };
