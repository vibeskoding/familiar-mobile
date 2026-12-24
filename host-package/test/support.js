'use strict';
// A scratch computer for the hook: its folders, two phone keys, and a phone that signs answers with the real ssh-keygen.
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { execFileSync, spawn } = require('child_process');

const HOOK = path.join(__dirname, '..', 'bundle', 'familiar-hook');
const SCRATCH = path.join(__dirname, '..', '..', '.cache', 'host-package-tests');
const HOST_ID = 'c0ffee00-1111-4222-8333-444455556666';
const SESSION = '7b0c1a52-9f3e-4d21-8a77-0123456789ab';
const PREFIX = '{"hookSpecificOutput":{"hookEventName":"PermissionRequest","decision":{"behavior":';
const ALLOW = `${PREFIX}"allow"}}}`;
const FIXED_DENY = `${PREFIX}"deny","message":"The user denied this request."}}}`;
const POLL_MS = 20;
const WAIT_LIMIT_MS = 10_000;
const LEASE_S = 40;
const EXPIRY_S = 30;

const sha256 = (data) => crypto.createHash('sha256').update(data).digest('hex');
const nowS = () => Math.floor(Date.now() / 1000);
const pause = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function until(check, what) {
  const deadline = Date.now() + WAIT_LIMIT_MS;
  while (Date.now() < deadline) {
    const value = check();
    if (value) return value;
    await pause(POLL_MS);
  }
  throw new Error(`timed out: ${what}`);
}

/** The shells that a supported computer can have as /bin/sh and that exist here. */
function shells() {
  const known = [['dash', ['/usr/bin/dash']], ['bash', ['/usr/bin/bash', '--posix']], ['busybox', ['/usr/bin/busybox', 'sh']]];
  return known.filter(([, argv]) => fs.existsSync(argv[0]));
}

function makeKey(folder, name) {
  const file = path.join(folder, name);
  execFileSync('ssh-keygen', ['-q', '-t', 'ecdsa', '-b', '256', '-N', '', '-C', name, '-f', file]);
  const [type, data] = fs.readFileSync(`${file}.pub`, 'utf8').split(' ');
  return { file, line: (namespace) => `familiar-phone namespaces="${namespace}" ${type} ${data} test phone` };
}

/** A computer with the hook installed in a scratch folder. `close()` removes it. */
function createComputer(shell = ['/bin/sh']) {
  fs.mkdirSync(SCRATCH, { recursive: true });
  const root = fs.mkdtempSync(path.join(fs.realpathSync(SCRATCH), 'c-'));
  const home = path.join(root, 'config', 'familiar');
  const spool = path.join(root, 'runtime');
  const state = path.join(root, 'state');
  const keys = path.join(root, 'keys');
  const bundle = path.join(home, 'hooks', sha256(fs.readFileSync(HOOK)));
  for (const folder of [bundle, spool, state, keys]) fs.mkdirSync(folder, { recursive: true, mode: 0o700 });
  for (const folder of ['payload', 'decision', 'cancel', 'signature']) fs.mkdirSync(path.join(spool, folder), { mode: 0o700 });
  fs.copyFileSync(HOOK, path.join(bundle, 'familiar-hook'));
  fs.symlinkSync(path.basename(bundle), path.join(home, 'hooks', 'current'));
  const approval = makeKey(keys, 'approval');
  const denial = makeKey(keys, 'denial');
  const stranger = makeKey(keys, 'stranger');
  fs.writeFileSync(path.join(home, 'allowed_signers'), `${approval.line('familiar-decision')}\n${denial.line('familiar-deny')}\n`, { mode: 0o600 });

  const lease = (seconds = LEASE_S) => fs.writeFileSync(path.join(spool, 'lease'), `${nowS() + seconds}\n`, { mode: 0o600 });
  const events = () => {
    const file = path.join(state, 'events.jsonl');
    return fs.existsSync(file) ? fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l)) : [];
  };
  const children = new Set();

  /** Starts the hook; `ended` resolves `{code, stdout, ms}`. */
  function start(event, stdin, { waitS = 8 } = {}) {
    const argv = ['-i', ...shell, path.join(home, 'hooks', 'current', 'familiar-hook'), event, spool, state, home, HOST_ID, String(waitS)];
    const began = Date.now();
    const child = spawn('/usr/bin/env', argv, { stdio: ['pipe', 'pipe', 'inherit'] });
    children.add(child);
    let stdout = '';
    child.stdout.setEncoding('utf8').on('data', (chunk) => { stdout += chunk; });
    child.stdin.on('error', () => {});
    child.stdin.end(stdin);
    const ended = new Promise((resolve) => {
      child.on('close', (code) => {
        children.delete(child);
        resolve({ code, stdout, ms: Date.now() - began });
      });
    });
    return { child, ended };
  }

  /** The next request that the hook announced, with the bytes a phone would read. */
  async function nextRequest(skip = 0) {
    const event = await until(() => events().filter((e) => e.what === 'request')[skip], 'request event');
    return { ...event, bytes: fs.readFileSync(path.join(spool, 'payload', event.id)) };
  }

  return {
    root, home, spool, state, approval, denial, stranger, lease, events, start, nextRequest,
    decisionFile: (id) => path.join(spool, 'decision', id),
    close: () => {
      for (const child of children) child.kill('SIGKILL');
      fs.rmSync(root, { recursive: true, force: true });
    },
  };
}

/** The signature of `text` as one line of base64, made by the real ssh-keygen. */
function sign(key, namespace, text) {
  const armored = execFileSync('ssh-keygen', ['-q', '-Y', 'sign', '-f', key.file, '-n', namespace], { input: text, stdio: ['pipe', 'pipe', 'ignore'] }).toString();
  return armored.split('\n').filter((line) => line && !line.startsWith('-----')).join('');
}

/**
 * The decision file for `request` with `token`. Every part can be replaced through `over`, which is how the negative
 * tests forge one: `signedNamespace` is what the key signs, `namespace` is what the file claims.
 */
function answer(computer, request, token, output, over = {}) {
  const namespace = over.namespace ?? 'familiar-decision';
  const key = over.key ?? (namespace === 'familiar-deny' ? computer.denial : computer.approval);
  const expiry = over.expiry ?? nowS() + EXPIRY_S;
  const changed = over.changed === undefined ? '-' : sha256(over.changed);
  const head = ['v1', over.hash ?? sha256(request.bytes), over.id ?? request.id, over.host ?? HOST_ID, over.signedToken ?? token];
  const tail = namespace === 'familiar-deny' ? [expiry] : [changed, sha256(over.signedOutput ?? output), expiry];
  const signature = over.signature ?? sign(key, over.signedNamespace ?? namespace, `${[...head, ...tail].join('\n')}\n`);
  return `${['v1', namespace, token, changed, over.fileExpiry ?? expiry, signature].join('\n')}\n${output}`;
}

/** Writes a decision the way the phone does: a new file under another name, then a rename. */
function deliver(computer, id, content) {
  const target = computer.decisionFile(id);
  fs.writeFileSync(`${target}.tmp`, content, { mode: 0o600 });
  fs.renameSync(`${target}.tmp`, target);
}

const SUGGESTIONS = '[{"type":"addRules","rules":[{"toolName":"Bash","ruleContent":"npm test:*"}],"behavior":"allow","destination":"localSettings"}]';

/** A request as the CLI writes it; `extra` is raw JSON text that follows the tool input. */
function request({ tool = 'Bash', input = '{"command":"npm test"}', extra = '', session = SESSION, mode = 'default' } = {}) {
  return `{"session_id":"${session}","transcript_path":"/t/x.jsonl","cwd":"/srv/app","permission_mode":"${mode}","hook_event_name":"PermissionRequest","tool_name":"${tool}","tool_input":${input}${extra}}`;
}

module.exports = {
  ALLOW, FIXED_DENY, HOOK, HOST_ID, PREFIX, SESSION, SUGGESTIONS, answer, createComputer, deliver, nowS, pause, request, sha256, shells, until,
};
