'use strict';
// Starts and stops fake host containers for tests, and runs commands on them over ssh to 127.0.0.1.
//
// Hygiene (CLAUDE.md section 6): every container is named `fam-fakehost-<variant>-<random>`, labelled `fam-fakehost.run=<run id>`,
// and removed by `stop()`; `removeRun(runId)` removes whatever a crashed test left under its label. Nothing here creates a
// network or a volume. Keys are generated per run, into a folder under <repo>/.cache/ (git-ignored), never committed.
// Host keys are checked: the public host key is read from the container itself and written to a per-run known_hosts file, so
// ssh runs with StrictHostKeyChecking=yes against that one key.
const crypto = require('crypto');
const { execFile } = require('child_process');
const fs = require('fs');
const path = require('path');
const { poll } = require('../lib/wait');

const REPO = path.resolve(__dirname, '..', '..');
const VARIANTS = JSON.parse(fs.readFileSync(path.join(REPO, 'fakehost', 'images', 'variants.json'), 'utf8')).variants;
const NAME_PREFIX = 'fam-fakehost-';
const RUN_LABEL = 'fam-fakehost.run';
const TEST_USER = 'famtest';
const TEST_HOME = `/home/${TEST_USER}`;
const CLAUDE_PATH = `${TEST_HOME}/.local/bin/claude`;
const STATE_DIR = `${TEST_HOME}/.fake-claude`;
const ORACLE_SCRIPT = '/opt/familiar/fakehost/oracle/leftovers.js';
const KEY_ROOT = path.join(REPO, '.cache', 'fakehost-keys');
const DOCKER_TIMEOUT_MS = 120000;
const DOCKER_PROBE_TIMEOUT_MS = 15000;
const SSH_PROBE_TIMEOUT_MS = 10000;
const PIDS_LIMIT = 256;
const MEMORY_LIMIT = '256m';
const BUILD_TIMEOUT_MS = 600000;
const READY_TIMEOUT_MS = 40000;
const SSH_TIMEOUT_MS = 60000;
const READY_POLL_MS = 250;
const MAX_BUFFER = 8 * 1024 * 1024;
const RANDOM_BYTES = 3;
// What sshd needs and nothing else: privilege separation, pty ownership, port 22, reading the home folder as root.
// AUDIT_WRITE is for terminals: the sshd of Debian and Ubuntu writes an audit record when one opens and ends the connection when it cannot.
const CAPABILITIES = ['AUDIT_WRITE', 'CHOWN', 'DAC_OVERRIDE', 'FOWNER', 'SETUID', 'SETGID', 'SYS_CHROOT', 'KILL', 'NET_BIND_SERVICE'];
const SAFE_NAME = /^[a-z0-9][a-z0-9.-]*$/;

/** Runs `file args` without a shell. Resolves `{code, stdout, stderr}`; never rejects (a timeout gives code 124). */
function run(file, args, { timeoutMs = DOCKER_TIMEOUT_MS, input, env, killSignal = 'SIGKILL' } = {}) {
  return new Promise((resolve) => {
    const child = execFile(file, args, {
      timeout: timeoutMs, maxBuffer: MAX_BUFFER, encoding: 'utf8', env: env || process.env, killSignal,
    }, (error, stdout, stderr) => {
      let code = 0;
      if (error) code = error.killed ? 124 : (typeof error.code === 'number' ? error.code : 1);
      resolve({ code, stdout, stderr });
    });
    if (input !== undefined) child.stdin.end(input);
  });
}

const docker = (args, options) => run('docker', args, options);

/** True when a docker daemon answers. */
async function dockerAvailable() {
  return (await docker(['version', '--format', '{{.Server.Version}}'], { timeoutMs: DOCKER_PROBE_TIMEOUT_MS })).code === 0;
}

const variantNamed = (name) => {
  const variant = VARIANTS.find((v) => v.name === name);
  if (!variant) throw new Error(`unknown fake host variant ${name}`);
  return variant;
};

/** True when the image of `variant` exists locally. */
async function imageExists(variant) {
  return (await docker(['image', 'inspect', '--format', '{{.Id}}', variant.tag])).code === 0;
}

/** Builds the image of `variant` from the repository root (a no-op build when its layers are cached). */
async function buildImage(variant) {
  const built = await docker(['build', '-f', variant.dockerfile, '-t', variant.tag, '.'], { timeoutMs: BUILD_TIMEOUT_MS });
  if (built.code !== 0) throw new Error(`building ${variant.name} failed (${built.code}): ${built.stderr.split('\n').slice(-12).join('\n')}`);
}

/** Builds the image when it does not exist yet. */
async function ensureImage(variant) {
  if (!(await imageExists(variant))) await buildImage(variant);
}

/** A fresh ed25519 key pair in a new folder below KEY_ROOT. Resolves `{dir, privateKey, publicKey}`. */
async function newKeyPair(runId) {
  fs.mkdirSync(KEY_ROOT, { recursive: true, mode: 0o700 });
  const dir = fs.mkdtempSync(path.join(KEY_ROOT, `${runId}-`));
  const privateKey = path.join(dir, 'id_ed25519');
  const made = await run('ssh-keygen', ['-q', '-t', 'ed25519', '-N', '', '-C', 'fam-fakehost-test', '-f', privateKey]);
  if (made.code !== 0) throw new Error(`ssh-keygen failed: ${made.stderr}`);
  return { dir, privateKey, publicKey: fs.readFileSync(`${privateKey}.pub`, 'utf8').trim() };
}

/** The ssh client arguments for a host: key only, one fresh key, and the host key pinned in the run's known_hosts file. */
function sshArgs({ port, privateKey, knownHosts }, extra = []) {
  return [
    '-i', privateKey, '-p', String(port), '-o', 'BatchMode=yes', '-o', 'IdentitiesOnly=yes', '-o', 'StrictHostKeyChecking=yes',
    '-o', `UserKnownHostsFile=${knownHosts}`, '-o', 'LogLevel=ERROR', '-o', 'ConnectTimeout=5', '-o', 'SendEnv=FAMILIAR_*', ...extra, `${TEST_USER}@127.0.0.1`,
  ];
}

/** The ed25519 public host key line of the container, once its entry point has generated it; polls up to READY_TIMEOUT_MS. */
async function readHostKey(name) {
  const { value, timedOut } = await poll(async () => {
    const got = await docker(['exec', name, 'cat', '/etc/fakehost/hostkeys/ssh_host_ed25519_key.pub']);
    return got.code === 0 && got.stdout.startsWith('ssh-ed25519 ') ? got.stdout.trim().split(' ').slice(0, 2).join(' ') : '';
  }, { timeoutMs: READY_TIMEOUT_MS, intervalMs: READY_POLL_MS });
  if (timedOut) throw new Error(`${name} produced no host key in ${READY_TIMEOUT_MS} ms: ${(await docker(['logs', '--tail', '20', name])).stderr}`);
  return value;
}

/**
 * Starts a container of `variant` and waits until ssh answers. Resolves a host object:
 *   exec(command, {run, input, timeoutMs})   a command over ssh as the test user (`run` sets FAMILIAR_RUN for it)
 *   spawnSsh(command, {run})                  the ssh child process itself, for tests that cut it
 *   claude(args, options)                     the stub by its absolute path, with the stub state under the home folder
 *   leftovers({run, wait, marker, zombies})   the TE-132 scan, inside the container, as the test user
 *   dockerExec(args, options)                 `docker exec` in the container (root unless `user` is given)
 *   banner                                    the server software string the ssh handshake reported
 *   stop()                                    removes the container and its keys
 */
async function startHost(variant, {
  runId = `r${crypto.randomBytes(RANDOM_BYTES).toString('hex')}`, pathMode = 'login', memory = MEMORY_LIMIT, env = {},
} = {}) {
  if (!SAFE_NAME.test(runId)) throw new Error(`bad run id ${runId}`);
  const name = `${NAME_PREFIX}${variant.name}-${crypto.randomBytes(RANDOM_BYTES).toString('hex')}`;
  const keys = await newKeyPair(runId);
  const started = await docker([
    'run', '--detach', '--name', name, '--label', `${RUN_LABEL}=${runId}`, '--label', 'fam-fakehost=1', '--publish', '127.0.0.1::22',
    '--cap-drop', 'ALL', ...CAPABILITIES.flatMap((c) => ['--cap-add', c]), '--security-opt', 'no-new-privileges', '--pids-limit', String(PIDS_LIMIT), '--memory', memory,
    '--env', `FAKEHOST_AUTHORIZED_KEY=${keys.publicKey}`, '--env', `FAKEHOST_CLAUDE_PATH_MODE=${pathMode}`, ...Object.entries(env).flatMap(([key, value]) => ['--env', `${key}=${value}`]), variant.tag,
  ]);
  if (started.code !== 0) throw new Error(`docker run failed: ${started.stderr}`);
  const stopHost = async () => {
    await docker(['rm', '--force', '--volumes', name]);
  };
  try {
    const port = Number(/:(\d+)\s*$/m.exec((await docker(['port', name, '22/tcp'])).stdout)[1]);
    const knownHosts = path.join(keys.dir, 'known_hosts');
    fs.writeFileSync(knownHosts, `[127.0.0.1]:${port} ${await readHostKey(name)}\n`);
    const host = { name, port, variant, runId, privateKey: keys.privateKey, knownHosts };
    host.banner = await waitUntilReady(host, name);
    return withCommands(host, stopHost, keys.dir);
  } catch (err) {
    await stopHost();
    throw err;
  }
}

/** Polls ssh until the server answers; resolves the server software string from the handshake. */
async function waitUntilReady(host, name) {
  const { value: probe, timedOut } = await poll(async () => {
    const result = await run('ssh', ['-v', ...sshArgs(host), 'true'], { timeoutMs: SSH_PROBE_TIMEOUT_MS });
    return { ...result, banner: /remote software version (\S+)/.exec(result.stderr) };
  }, { timeoutMs: READY_TIMEOUT_MS, intervalMs: READY_POLL_MS, done: (r) => r.code === 0 && r.banner });
  if (timedOut) throw new Error(`${name} did not accept ssh in ${READY_TIMEOUT_MS} ms: ${probe.stderr.split('\n').slice(-5).join(' | ')}\n${(await docker(['logs', '--tail', '20', name])).stderr}`);
  return probe.banner[1];
}

/** The `claude` command line for the test user: absolute path, stub state in a known folder so its workers carry the state marker. */
const claudeCommand = (args, env = {}) => {
  const vars = { FAKE_CLAUDE_STATE: STATE_DIR, FAKE_CLAUDE_TIME_SCALE: '0', ...env };
  const assignments = Object.entries(vars).map(([k, v]) => `${k}=${shellQuote(String(v))}`).join(' ');
  return `env ${assignments} ${CLAUDE_PATH} ${args.map(shellQuote).join(' ')}`;
};

/** POSIX single quoting: safe in the login shell of every variant. */
const shellQuote = (s) => `'${s.replaceAll("'", "'\\''")}'`;

function withCommands(host, stopHost, keyDir) {
  const environment = (runId) => ({ ...process.env, ...(runId ? { FAMILIAR_RUN: runId } : {}) });
  // `tty` asks for a terminal, as the app does for its terminal screen; without it the command has plain pipes.
  const exec = (command, { run: runId, input, tty = false, timeoutMs = SSH_TIMEOUT_MS } = {}) => run('ssh', [...(tty ? ['-tt'] : []), ...sshArgs(host), command], { timeoutMs, input: input === undefined ? '' : input, env: environment(runId) });
  const spawnSsh = (command, { run: runId } = {}) => {
    const { spawn } = require('child_process');
    return spawn('ssh', [...sshArgs(host), command], { env: environment(runId), stdio: ['pipe', 'pipe', 'pipe'] });
  };
  const dockerExec = (args, { user = 'root', timeoutMs, input } = {}) => docker(
    ['exec', ...(input === undefined ? [] : ['--interactive']), '--user', user, host.name, ...args], { timeoutMs, input },
  );
  async function leftovers({ run: runId = host.runId, wait = 0, marker, zombies = 'all' } = {}) {
    const flag = marker || `FAMILIAR_RUN=${runId}`;
    // Run as the test user: reading /proc/<pid>/environ of another user needs CAP_SYS_PTRACE, which the container does not have,
    // and root without it cannot read the environment of the test user's processes.
    const result = await dockerExec(['node', ORACLE_SCRIPT, '--marker', flag, '--user', TEST_USER, '--zombies', zombies, '--wait', String(wait), '--json'], { user: TEST_USER });
    if (![0, 1].includes(result.code)) throw new Error(`the leftover scan failed (${result.code}): ${result.stderr}`);
    return JSON.parse(result.stdout);
  }
  return {
    ...host,
    exec,
    spawnSsh,
    dockerExec,
    leftovers,
    claude: (args, { env, ...options } = {}) => exec(claudeCommand(args, env), options),
    logs: async () => (await docker(['logs', host.name])).stderr,
    stop: async () => {
      await stopHost();
      if (path.dirname(keyDir) === KEY_ROOT) fs.rmSync(keyDir, { recursive: true, force: true });
    },
  };
}

/**
 * Removes the key folders `<runId>-*` below `keyRoot` and returns their names. The run id must be a plain name, so it cannot match
 * other runs' folders or leave `keyRoot`. Needs no docker.
 */
function removeRunKeys(runId, keyRoot = KEY_ROOT) {
  if (!SAFE_NAME.test(runId)) throw new Error(`bad run id ${JSON.stringify(runId)}`);
  if (!fs.existsSync(keyRoot)) return [];
  const removed = fs.readdirSync(keyRoot).filter((entry) => entry.startsWith(`${runId}-`));
  for (const entry of removed) fs.rmSync(path.join(keyRoot, entry), { recursive: true, force: true });
  return removed;
}

/** Removes every container left under the run label `runId`, and the key folders of that run (a safety net for a crashed test). Resolves the container names removed. */
async function removeRun(runId) {
  removeRunKeys(runId);
  const listed = await docker(['ps', '--all', '--filter', `label=${RUN_LABEL}=${runId}`, '--format', '{{.Names}}']);
  const names = listed.stdout.split('\n').filter((n) => n.startsWith(NAME_PREFIX));
  for (const name of names) await docker(['rm', '--force', '--volumes', name]);
  return names;
}

/** Every container whose name starts with the fake host prefix (a final check that a test run left none). */
async function remainingContainers() {
  const listed = await docker(['ps', '--all', '--format', '{{.Names}}']);
  return listed.stdout.split('\n').filter((n) => n.startsWith(NAME_PREFIX));
}

module.exports = {
  VARIANTS, variantNamed, dockerAvailable, imageExists, buildImage, ensureImage, startHost, removeRun, removeRunKeys, remainingContainers, claudeCommand, shellQuote, sshArgs, run, docker,
  TEST_USER, TEST_HOME, CLAUDE_PATH, STATE_DIR, NAME_PREFIX, KEY_ROOT,
};
