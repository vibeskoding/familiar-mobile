'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const { CorpusError, loadCorpus, loadSuite, resolveDirectives, fixturePath, MAX_FILE_BYTES } = require('./corpus');
const { scratchDir, writeTree, cleanup } = require('./scratch');

test.after(cleanup);

const suite = (extra = {}) => JSON.stringify({ schema: 1, function: 'f', cases: [{ id: 'a', input: [1], expect: { ok: 1 } }], ...extra });
const rootWith = (files) => writeTree(scratchDir(), files);
const loadF = (text, files = {}) => loadSuite(rootWith({ 'cases/f.json': text, ...files }), 'cases/f.json');

test('the shipped corpus loads: 11 suites, unique ids, every directive resolved', () => {
  const suites = loadCorpus(path.resolve(__dirname, '..', '..'));
  assert.equal(suites.length, 11);
  assert.ok(suites.every((s) => s.cases.length > 0));
  const parse = suites.find((s) => s.function === 'parseAgents').cases.find((c) => c.id === 'fixture-eight-rows');
  assert.equal(typeof parse.input[0], 'string', '$file becomes text');
  assert.equal(parse.expect.ok.length, 8, '$json becomes parsed data');
});

test('a subfolder of cases/ is an error, not silently ignored', () => {
  const root = rootWith({ 'cases/f.json': suite(), 'cases/sub/g.json': suite() });
  assert.throws(() => loadCorpus(root), /subfolder/);
});

test('a valid minimal suite loads', () => {
  assert.deepEqual(loadF(suite()).cases.map((c) => c.id), ['a']);
});

test('rejects: wrong schema, name mismatch, no cases, bad ids, duplicate ids, bad expect', () => {
  assert.throws(() => loadF(suite({ schema: 2 })), CorpusError);
  assert.throws(() => loadF(suite({ function: 'g' })), /file name/);
  assert.throws(() => loadF(suite({ function: '1f' })), /function name/);
  assert.throws(() => loadF(suite({ cases: [] })), /no cases/);
  assert.throws(() => loadF(suite({ cases: [{ id: 'A', input: [], expect: { ok: 1 } }] })), /bad id/);
  assert.throws(() => loadF(suite({ cases: [{ id: 'a', input: [], expect: { ok: 1 } }, { id: 'a', input: [], expect: { ok: 2 } }] })), /duplicate/);
  assert.throws(() => loadF(suite({ cases: [{ id: 'a', input: 'x', expect: { ok: 1 } }] })), /input must be an array/);
  assert.throws(() => loadF(suite({ cases: [{ id: 'a', input: [], expect: {} }] })), /exactly one/);
  assert.throws(() => loadF(suite({ cases: [{ id: 'a', input: [], expect: { ok: 1, error: 'not-array' } }] })), /exactly one/);
  assert.throws(() => loadF(suite({ cases: [{ id: 'a', input: [], expect: { ok: 1, extra: 1 } }] })), /exactly one/);
  assert.throws(() => loadF(suite({ cases: [{ id: 'a', input: [], expect: { error: 'boom' } }] })), /unknown error code/);
});

test('a null ok value is a valid expectation (not "missing")', () => {
  assert.deepEqual(loadF(suite({ cases: [{ id: 'a', input: [], expect: { ok: null } }] })).cases[0].expect, { ok: null });
});

test('directives: $file gives text, $json gives data, nested inside arrays and objects', () => {
  const root = rootWith({ 'fixtures/t.txt': 'héllo\n', 'fixtures/d.json': '{"k":[1,2]}' });
  assert.deepEqual(resolveDirectives(root, [{ $file: 'fixtures/t.txt' }, { a: { $json: 'fixtures/d.json' } }]), ['héllo\n', { a: { k: [1, 2] } }]);
});

test('directives: rejects traversal, absolute paths, missing files, directories, unknown and mixed directives', () => {
  const root = rootWith({ 'fixtures/t.txt': 'x', 'outside.txt': 'y' });
  for (const bad of ['../outside.txt', 'fixtures/../../x', '/etc/hostname', 'fixtures/missing.txt', 'fixtures', '', 'fixtures/t.txt\0']) {
    assert.throws(() => resolveDirectives(root, { $file: bad }), CorpusError, JSON.stringify(bad));
  }
  assert.throws(() => resolveDirectives(root, { $env: 'HOME' }), /unknown or mixed/);
  assert.throws(() => resolveDirectives(root, { $file: 'fixtures/t.txt', other: 1 }), /unknown or mixed/);
  assert.throws(() => resolveDirectives(root, { $file: 5 }), CorpusError);
});

test('directives: a fixture whose name starts with two dots is inside the corpus; a real escape is not', () => {
  const root = rootWith({ '..odd.txt': 'ok', 'outside.txt': 'x' });
  assert.equal(resolveDirectives(root, { $file: '..odd.txt' }), 'ok');
  assert.throws(() => resolveDirectives(root, { $file: '../outside.txt' }), CorpusError);
});

test('directives: a fixture of the size cap loads, one byte more does not', () => {
  const root = rootWith({ 'fixtures/at.txt': 'a'.repeat(MAX_FILE_BYTES), 'fixtures/over.txt': 'a'.repeat(MAX_FILE_BYTES + 1) });
  assert.doesNotThrow(() => fixturePath(root, 'fixtures/at.txt'));
  assert.throws(() => fixturePath(root, 'fixtures/over.txt'), /over/);
});
