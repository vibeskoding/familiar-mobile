'use strict';
// The corpus must be able to fail: each mutant of the reference implementation below must be caught by the named cases
// (true positives), and the unmodified reference must be caught by none (no false positives).
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const reference = require('../../reference/model');
const { loadCorpus } = require('./corpus');
const { failures } = require('./harness');

const suites = loadCorpus(path.resolve(__dirname, '..', '..'));
const failedIds = (adapter) => failures(adapter, suites).map((f) => `${f.function}/${f.id}`).sort();

test('the reference implementation passes every case', () => {
  assert.deepEqual(failedIds(reference), []);
});

test('mutant: project dir encoding by code point is caught by the astral cases', () => {
  const mutant = { ...reference, encodeProjectDir: (dir) => String(dir).replace(/[^A-Za-z0-9]/gu, '-') };
  assert.deepEqual(failedIds(mutant), ['encodeProjectDir/astral-emoji-is-two-dashes', 'encodeProjectDir/mixed-unicode']);
});

test('mutant: ASCII-only whitespace in cleanName is caught by the Unicode whitespace cases', () => {
  const clean = (name) => String(name ?? '').replace(/[ \t\n\r\f\v]+/g, ' ').replace(/[\u0000-\u001f\u007f-\u009f]/g, '').trim();
  const mutant = { ...reference, cleanName: clean };
  const caught = failedIds(mutant);
  for (const id of ['no-break-space-is-whitespace', 'ideographic-space-is-whitespace', 'line-separator-is-whitespace', 'bom-is-whitespace', 'zero-width-space-removed']) {
    assert.ok(caught.includes(`cleanName/${id}`), id);
  }
});

test('mutant: a raw failed state mapped to working is caught', () => {
  const mutant = { ...reference, stateOf: (s) => (s && s.state === 'failed' ? 'working' : reference.stateOf(s)) };
  assert.deepEqual(failedIds(mutant), ['stateOf/raw-failed', 'stateOf/raw-failed-with-pid', 'stateOf/rewound-ignored-for-background']);
});

test('mutant: a raw failed or stopped state overruled by the process id is caught', () => {
  const overruled = (s) => s && s.kind === 'background' && (s.state === 'failed' || s.state === 'stopped') && s.pid;
  const mutant = { ...reference, stateOf: (s) => (overruled(s) ? 'working' : reference.stateOf(s)) };
  assert.deepEqual(failedIds(mutant), ['stateOf/raw-failed-with-pid', 'stateOf/raw-stopped-with-pid']);
});

test('mutant: a Unicode-aware word boundary after the attach id is caught', () => {
  const mutant = { ...reference, attachIdFrom: (text) => (/claude attach ([0-9a-f]{6,64})(?![\p{L}\p{N}_])/u.exec(String(text || '')) || [])[1] };
  assert.deepEqual(failedIds(mutant), ['attachIdFrom/non-ascii-letter-after-id-ends-it']);
});

test('mutant: an unbounded attach id is caught at 65 digits', () => {
  const mutant = { ...reference, attachIdFrom: (text) => (/claude attach ([0-9a-f]{6,})/.exec(String(text || '')) || [])[1] };
  assert.deepEqual(failedIds(mutant), ['attachIdFrom/embedded-in-longer-word-rejected', 'attachIdFrom/sixty-five-too-long']);
});

test('mutant: a name that may start with a dash is caught by the flag cases', () => {
  const mutant = { ...reference, newSessionArgs: (prompt, name) => ['--bg', ...(reference.cleanName(name) ? ['--name', reference.cleanName(name)] : []), '--', prompt] };
  assert.deepEqual(failedIds(mutant), ['newSessionArgs/name-dash-after-trim-rejected', 'newSessionArgs/name-dash-rejected']);
});

test('mutant: parseAgents that keeps non-object entries is caught', () => {
  const mutant = { ...reference, parseAgents: (out) => (reference.parseAgents(out), JSON.parse(out)) };
  assert.deepEqual(failedIds(mutant), ['parseAgents/drops-non-objects']);
});

test('an error the corpus does not know is raised, not counted as a mismatch', () => {
  const mutant = { ...reference, parseAgents: (out) => JSON.parse(out) };
  assert.throws(() => failures(mutant, suites), SyntaxError);
});
