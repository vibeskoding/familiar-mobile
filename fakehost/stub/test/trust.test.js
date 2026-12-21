'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { isTrustedFolder, trustedFolders } = require('../src/trust');
const { scratchDir } = require('../../test/scratch');

/** A world with a trust file and the folders named in `dirs` (relative to its root). */
function world(dirs, trustLines) {
  const root = fs.realpathSync(scratchDir('trust'));
  for (const d of dirs) fs.mkdirSync(path.join(root, d), { recursive: true });
  const trustFile = path.join(root, 'trusted-folders');
  if (trustLines) fs.writeFileSync(trustFile, trustLines.map((l) => l.replace('@', root)).join('\n'));
  return { root, trustFile, at: (d) => path.join(root, d) };
}

test('trustedFolders: absolute lines only; blanks, comments, relative paths and a missing file give nothing', () => {
  const w = world([], ['# comment', '', '  /abs/one  ', 'relative/two', '/abs/three']);
  assert.deepEqual(trustedFolders(w.trustFile), ['/abs/one', '/abs/three']);
  assert.deepEqual(trustedFolders(path.join(w.root, 'missing')), []);
  fs.writeFileSync(w.trustFile, `/ok\n${'/x'.repeat(2100)}\n`);
  assert.deepEqual(trustedFolders(w.trustFile), ['/ok'], 'a path over 4096 characters is ignored');
  fs.writeFileSync(w.trustFile, `/${'a'.repeat(64 * 1024)}`);
  assert.deepEqual(trustedFolders(w.trustFile), [], 'a trust file over 64 KiB is ignored whole');
});

test('a folder is trusted when it is listed or inside a listed folder; nothing else is', () => {
  const w = world(['a/b/c', 'a/bc', 'other'], ['@/a/b']);
  assert.equal(isTrustedFolder(w.trustFile, w.at('a/b')), true, 'the listed folder itself');
  assert.equal(isTrustedFolder(w.trustFile, w.at('a/b/c')), true, 'a subfolder');
  assert.equal(isTrustedFolder(w.trustFile, w.at('a')), false, 'the parent of a trusted folder is not trusted');
  assert.equal(isTrustedFolder(w.trustFile, w.at('a/bc')), false, 'a sibling that shares a name prefix is not inside');
  assert.equal(isTrustedFolder(w.trustFile, w.at('other')), false);
  assert.equal(isTrustedFolder(w.trustFile, w.at('missing')), false, 'a folder that does not exist');
  assert.equal(isTrustedFolder(path.join(w.root, 'no-file'), w.at('a/b')), false, 'no trust file: nothing is trusted');
});

test('symlinks are resolved on both sides: a link out of a trusted folder is not trusted, a link into one is', () => {
  const w = world(['trusted/inner', 'elsewhere'], ['@/trusted']);
  fs.symlinkSync(w.at('elsewhere'), w.at('trusted/escape'));
  fs.symlinkSync(w.at('trusted/inner'), w.at('shortcut'));
  assert.equal(isTrustedFolder(w.trustFile, w.at('trusted/escape')), false);
  assert.equal(isTrustedFolder(w.trustFile, w.at('shortcut')), true);
  const linked = world(['real'], null);
  fs.symlinkSync(linked.at('real'), linked.at('listed'));
  fs.writeFileSync(linked.trustFile, linked.at('listed'));
  assert.equal(isTrustedFolder(linked.trustFile, linked.at('real')), true, 'a listed symlink trusts its target');
});

test('a listed folder that does not exist trusts nothing', () => {
  const w = world(['x'], ['@/gone']);
  assert.equal(isTrustedFolder(w.trustFile, w.at('x')), false);
  assert.equal(isTrustedFolder(w.trustFile, w.at('gone')), false);
});

const { scenarioTrustedCwd, isFolderTrusted } = require('../src/trust');

/** A config whose scenario folder holds a trusting and a plain scenario. */
function scenarioWorld() {
  const w = world(['project', 'other'], null);
  const dir = w.at('scenarios');
  fs.mkdirSync(dir);
  const doc = (name, extra) => JSON.stringify({ schema: 1, name, permissionMode: 'default', steps: [{ op: 'say', text: 'x' }], ...extra });
  fs.writeFileSync(path.join(dir, 'trusting.json'), doc('trusting', { trustsCwd: true }));
  fs.writeFileSync(path.join(dir, 'plain.json'), doc('plain', {}));
  const config = (scenario) => ({ scenario, scenarioFile: w.at('none'), scenarioDir: dir, trustFile: w.trustFile });
  return { ...w, config };
}

test('scenarioTrustedCwd: the real path of the folder under a trusting scenario; nothing under a plain, unknown or broken one', () => {
  const w = scenarioWorld();
  fs.symlinkSync(w.at('project'), w.at('link'));
  assert.equal(scenarioTrustedCwd(w.config('trusting'), w.at('project')), w.at('project'));
  assert.equal(scenarioTrustedCwd(w.config('trusting'), w.at('link')), w.at('project'), 'the grant is the real path');
  assert.equal(scenarioTrustedCwd(w.config('plain'), w.at('project')), undefined);
  assert.equal(scenarioTrustedCwd(w.config('missing'), w.at('project')), undefined);
  assert.equal(scenarioTrustedCwd(w.config('trusting'), w.at('gone')), undefined, 'a folder that does not exist cannot be granted');
  fs.writeFileSync(path.join(w.at('scenarios'), 'broken.json'), '{nope');
  assert.equal(scenarioTrustedCwd(w.config('broken'), w.at('project')), undefined);
});

test('isFolderTrusted: a grant covers exactly the folder it names; a subfolder, a parent or another folder is not covered', () => {
  const w = scenarioWorld();
  const config = w.config('plain');
  const granted = { cwd: w.at('project'), fake: { trustedCwd: w.at('project') } };
  assert.equal(isFolderTrusted(config, granted), true);
  assert.equal(isFolderTrusted(config, { ...granted, cwd: w.at('other') }), false, 'a job that moved to another folder keeps nothing');
  fs.mkdirSync(w.at('project/sub'));
  assert.equal(isFolderTrusted(config, { ...granted, cwd: w.at('project/sub') }), false, 'a subfolder is not the granted folder');
  assert.equal(isFolderTrusted(config, { cwd: w.at('project'), fake: {} }), false);
  assert.equal(isFolderTrusted(config, { cwd: w.at('project') }), false, 'a record without private fields');
  assert.equal(isFolderTrusted(config, { cwd: w.at('project'), fake: { trustedCwd: 5 } }), false);
  fs.writeFileSync(w.trustFile, w.at('other'));
  assert.equal(isFolderTrusted(config, { cwd: w.at('other'), fake: {} }), true, 'the trust file still trusts a new folder');
});

test('a subfolder whose name starts with two dots is inside its parent, not outside it', () => {
  const w = world(['trusted/..hidden/deep', 'other'], ['@/trusted']);
  assert.equal(isTrustedFolder(w.trustFile, w.at('trusted/..hidden')), true);
  assert.equal(isTrustedFolder(w.trustFile, w.at('trusted/..hidden/deep')), true);
  assert.equal(isTrustedFolder(w.trustFile, w.at('other')), false, 'a real escape is still refused');
});
