'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { main, parseStart } = require('../src/cli');
const { scratchDir } = require('../../test/scratch');

function run(args, { platform, root = scratchDir('cli') } = {}) {
  const out = [];
  const err = [];
  const env = { PATH: process.env.PATH, HOME: root, FAKE_CLAUDE_STATE: path.join(root, 'state'), CLAUDE_CONFIG_DIR: path.join(root, 'config') };
  const streams = { stdin: process.stdin, stdout: { write: (t) => out.push(String(t)) }, stderr: { write: (t) => err.push(String(t)) } };
  return main(args, env, streams, platform).then((code) => ({ code, out: out.join(''), err: err.join(''), root }));
}

test('the stub refuses a system other than Linux, before it creates anything (S2)', async () => {
  for (const platform of ['darwin', 'win32', 'freebsd']) {
    const result = await run(['--version'], { platform });
    assert.equal(result.code, 1);
    assert.match(result.err, /needs Linux/);
    assert.equal(fs.existsSync(path.join(result.root, 'state')), false, 'no state folder was created');
  }
  assert.equal((await run(['--version'], { platform: 'linux' })).out, '2.1.348 (Claude Code)\n');
});

test('a session id argument is a job id or a canonical UUID, nothing else of 36 characters (Q12)', async () => {
  const dashes = await run(['stop', '-'.repeat(36)]);
  assert.equal(dashes.code, 2, 'thirty-six dashes are not a session id');
  assert.match(dashes.err, /needs one session id/);
  assert.equal((await run(['stop', 'g'.repeat(36)])).code, 2, 'not hex');
  assert.equal((await run(['stop', 'a'.repeat(36)])).code, 1, 'thirty-six hex digits are a valid job id (6 to 64)');
  assert.equal((await run(['stop', '0b3f1c52-8d4e-4a67-9c21-5e7a1d9f3b4'])).code, 2, '35 characters');
  assert.equal((await run(['stop', '0b3f1c52-8d4e-4a67-9c21-5e7a1d9f3b48'])).code, 1, 'a well-formed id that does not exist is refused, not a usage error');
  assert.equal((await run(['stop', '0B3F1C52-8D4E-4A67-9C21-5E7A1D9F3B48'])).code, 1, 'a UUID in capitals is well-formed');
  assert.equal((await run(['stop', 'abcdef12'])).code, 1);
  assert.equal((await run(['stop', 'abcde'])).code, 2, 'five hex digits are too short for a job id');
});

test('parseStart: text after -- is the prompt verbatim; missing values and unknown options are usage errors', () => {
  assert.deepEqual(parseStart(['--bg', '--name=n', '--', 'a', 'b']), { bg: true, resume: undefined, name: 'n', prompt: 'a b' });
  assert.deepEqual(parseStart(['--resume', 'x', '--bg']), { bg: true, resume: 'x', name: undefined, prompt: undefined });
  assert.throws(() => parseStart(['--bg', '--resume']), /needs a value/);
  assert.throws(() => parseStart(['--bg', '--nope']), /unknown option/);
  assert.throws(() => parseStart(['--bg', '--name', 'n']), /unknown option: --name/, 'the two-element form is not the real CLI form');
  assert.throws(() => parseStart(['--', 'x']), /--bg/);
});

test('parseStart: --name=<value> is one element; the value is everything after the first =', () => {
  const name = (value) => parseStart(['--bg', `--name=${value}`, '--', 'p']).name;
  assert.equal(name('-x --bg'), '-x --bg', 'a leading dash is part of the name');
  assert.equal(name('a=b=c'), 'a=b=c', 'only the first = splits');
  assert.equal(name(''), '', 'an empty name is accepted');
  assert.equal(name('x'.repeat(5000)).length, 5000, 'no length limit');
  assert.equal(parseStart(['--resume', 'id', '--bg', '--name=n']).name, 'n');
});
