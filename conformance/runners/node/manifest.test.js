'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { MANIFEST, buildManifest, verifyManifest, listCovered, sha256 } = require('./manifest');
const { scratchDir, writeTree, cleanup } = require('./scratch');

test.after(cleanup);

const corpus = () => {
  const root = writeTree(scratchDir(), { 'cases/a.json': '{"a":1}\n', 'fixtures/x/y.txt': 'one\r\ntwo\n', 'README.md': 'not covered' });
  fs.writeFileSync(path.join(root, MANIFEST), `${JSON.stringify(buildManifest(root))}\n`);
  return root;
};

test('the manifest lists cases and fixtures with the SHA-256 of the raw bytes, sorted, and ignores other files', () => {
  const root = corpus();
  const manifest = buildManifest(root);
  assert.deepEqual(manifest.files.map((f) => f.path), ['cases/a.json', 'fixtures/x/y.txt']);
  assert.equal(manifest.files[1].sha256, sha256(Buffer.from('one\r\ntwo\n')), 'CRLF is hashed as is');
  assert.deepEqual(listCovered(root), ['cases/a.json', 'fixtures/x/y.txt']);
});

test('an untouched copy verifies', () => {
  assert.deepEqual(verifyManifest(corpus()), { changed: [], missing: [], unlisted: [], digestOk: true, ok: true });
});

test('a changed file is detected, even by one byte', () => {
  const root = corpus();
  fs.writeFileSync(path.join(root, 'fixtures/x/y.txt'), 'one\r\ntwo\r');
  assert.deepEqual(verifyManifest(root).changed, ['fixtures/x/y.txt']);
});

test('a missing file and an unlisted file are detected', () => {
  const root = corpus();
  fs.renameSync(path.join(root, 'cases/a.json'), path.join(root, 'cases/b.json'));
  const result = verifyManifest(root);
  assert.deepEqual([result.missing, result.unlisted, result.ok], [['cases/a.json'], ['cases/b.json'], false]);
});

test('an edited manifest entry fails the whole-corpus digest', () => {
  const root = corpus();
  const manifest = JSON.parse(fs.readFileSync(path.join(root, MANIFEST), 'utf8'));
  manifest.files[0].path = 'cases/z.json';
  fs.writeFileSync(path.join(root, MANIFEST), JSON.stringify(manifest));
  assert.equal(verifyManifest(root).digestOk, false);
});

test('an unsupported manifest is an error, not a pass', () => {
  const root = corpus();
  fs.writeFileSync(path.join(root, MANIFEST), '{"schema":9}');
  assert.throws(() => verifyManifest(root), /unsupported/);
});

test('the shipped corpus manifest verifies (run `npm run manifest:build` after changing a case)', () => {
  const root = path.resolve(__dirname, '..', '..');
  assert.deepEqual(verifyManifest(root), { changed: [], missing: [], unlisted: [], digestOk: true, ok: true });
});

test('a non-regular file in the corpus is refused', () => {
  const root = corpus();
  fs.symlinkSync(path.join(root, 'cases/a.json'), path.join(root, 'cases/link.json'));
  assert.throws(() => listCovered(root), /not a regular file/);
});

test('a manifest that lists a path twice is refused, not verified', () => {
  const root = corpus();
  const manifest = JSON.parse(fs.readFileSync(path.join(root, MANIFEST), 'utf8'));
  manifest.files.push(manifest.files[0]);
  fs.writeFileSync(path.join(root, MANIFEST), `${JSON.stringify(manifest)}\n`);
  assert.throws(() => verifyManifest(root), /listed twice/);
});
