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
