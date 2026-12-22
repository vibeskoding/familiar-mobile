'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { moveTranscript, createDetachedTranscript } = require('../src/transcript');
const { createSource } = require('../src/determinism');
const { scratchDir } = require('../../test/scratch');

const rowsOf = (file) => fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((l) => JSON.parse(l));

function transcriptWith(text) {
  const dir = scratchDir('move');
  const from = path.join(dir, 'old', 's.jsonl');
  fs.mkdirSync(path.dirname(from));
  fs.writeFileSync(from, text);
  return { from, to: path.join(dir, 'new', 's.jsonl') };
}

test('a transcript larger than the chunk moves intact: every row, every cwd rewritten, rows without cwd untouched (Q6)', () => {
  const ROWS = 4000;
  const lines = [];
  for (let i = 0; i < ROWS; i += 1) lines.push(JSON.stringify(i % 10 === 0 ? { type: 'custom-title', customTitle: `t${i}` } : { type: 'user', n: i, cwd: '/old', text: `row ${i} ${'é😀'.repeat(8)}` }));
  const { from, to } = transcriptWith(`${lines.join('\n')}\n`);
  assert.ok(fs.statSync(from).size > 4 * 64 * 1024, 'larger than several default chunks');
  moveTranscript(from, to, '/new');
  const moved = rowsOf(to);
  assert.equal(moved.length, ROWS);
  assert.ok(moved.every((r, i) => (i % 10 === 0 ? r.cwd === undefined : r.cwd === '/new' && r.n === i)));
  assert.equal(fs.existsSync(from), false);
  assert.equal(fs.statSync(to).mode & 0o777, 0o600);
});

test('rows that straddle chunk boundaries, multi-byte characters cut by a boundary and a missing last newline all survive', () => {
  const text = `${JSON.stringify({ cwd: '/old', t: 'é😀 日本語' })}\n\n${JSON.stringify({ cwd: '/old', t: 'second' })}`;
  for (const chunkBytes of [1, 2, 3, 5, 7, 16, 64]) {
    const { from, to } = transcriptWith(text);
    moveTranscript(from, to, '/n', { chunkBytes });
    assert.deepEqual(rowsOf(to), [{ cwd: '/n', t: 'é😀 日本語' }, { cwd: '/n', t: 'second' }], `chunk of ${chunkBytes} bytes`);
  }
});

test('an empty transcript moves to an empty file', () => {
  const { from, to } = transcriptWith('');
  moveTranscript(from, to, '/n');
  assert.equal(fs.readFileSync(to, 'utf8'), '');
});

test('moving a transcript onto itself is a no-op: it is not deleted (Q1)', () => {
  const { from } = transcriptWith(`${JSON.stringify({ cwd: '/old', t: 1 })}\n`);
  assert.equal(moveTranscript(from, from, '/old'), from);
  assert.deepEqual(rowsOf(from), [{ cwd: '/old', t: 1 }]);
  assert.equal(moveTranscript(from, path.join(path.dirname(from), '..', 'old', 's.jsonl'), '/old'), path.join(path.dirname(from), '..', 'old', 's.jsonl'), 'a different spelling of the same path too');
  assert.equal(fs.existsSync(from), true);
});

test('a row over the cap is refused, the source stays whole and no temporary file is left (Q6)', () => {
  const big = JSON.stringify({ cwd: '/old', pad: 'x'.repeat(5000) });
  const { from, to } = transcriptWith(`${JSON.stringify({ cwd: '/old', a: 1 })}\n${big}\n`);
  assert.throws(() => moveTranscript(from, to, '/n', { chunkBytes: 256, maxRowBytes: 4096 }), /over 4096 bytes/);
  assert.equal(rowsOf(from).length, 2, 'the source is untouched');
  assert.equal(fs.existsSync(to), false);
  assert.deepEqual(fs.readdirSync(path.dirname(to)).filter((f) => f.endsWith('.tmp')), []);
  const { from: ok, to: okTo } = transcriptWith(`${JSON.stringify({ cwd: '/old', pad: 'y'.repeat(3000) })}\n`);
  assert.doesNotThrow(() => moveTranscript(ok, okTo, '/n', { chunkBytes: 256, maxRowBytes: 4096 }), 'a row under the cap passes');
});

test('a row that is not JSON stops the move and leaves the source whole', () => {
  const { from, to } = transcriptWith(`${JSON.stringify({ cwd: '/old' })}\nnot json\n`);
  assert.throws(() => moveTranscript(from, to, '/n'), SyntaxError);
  assert.equal(fs.existsSync(from), true);
  assert.equal(fs.existsSync(to), false);
});

test('a detached transcript keeps its file and writes nothing', () => {
  const dir = scratchDir('detached');
  const file = path.join(dir, 't.jsonl');
  const t = createDetachedTranscript(file, createSource('d'));
  t.user('x');
  t.assistant([{ type: 'text', text: 'y' }]);
  t.toolResult('id', 'out');
  t.system('s');
  t.compact({});
  t.title('n');
  t.lastPrompt('p');
  assert.equal(t.file, file);
  assert.equal(fs.existsSync(file), false);
  assert.match(t.toolUse('Bash', {}).id, /^toolu_/);
  assert.equal(t.moveTo('/c', '/n'), file);
});
