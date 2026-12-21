'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('crypto');
const { createInput, replyFor, partialSuffix, MAX_PASTE_BYTES } = require('../src/tui');

const BEGIN = '\x1b[200~';
const END = '\x1b[201~';
const sha = (text) => crypto.createHash('sha256').update(text).digest('hex');

/** An input machine with recorded events, submits and answers; `dialog` may be swapped by the test. */
function machine(dialog = null) {
  const state = { dialog, events: [], submits: [], answers: [] };
  state.input = createInput({
    getDialog: () => state.dialog,
    emit: (e) => state.events.push(e),
    submit: (text) => state.submits.push(text),
    answer: (d, reply) => state.answers.push(reply),
  });
  return state;
}
const kinds = (m) => m.events.map((e) => e.k);
const feedBytewise = (m, text) => Buffer.from(text).forEach((b) => m.input.write(Buffer.from([b])));

const permission = { id: 'd1', kind: 'permission', tool: 'Bash', input: { command: 'rm -rf x' } };
const question = { id: 'd2', kind: 'question', tool: 'AskUserQuestion', input: { questions: [{ question: 'Colour?', options: [{ label: 'Red' }, { label: 'Blue' }] }] } };

test('typed text and Enter submit the composer once; Enter on an empty composer submits nothing', () => {
  const m = machine();
  m.input.write(Buffer.from('hello\r'));
  m.input.write(Buffer.from('\r'));
  assert.deepEqual(m.submits, ['hello']);
  assert.deepEqual(kinds(m), ['submit', 'enter-empty']);
  assert.equal(m.events[0].sha256, sha('hello'));
});

test('a complete paste with newlines is one paste; only the Enter after it submits, with every byte intact', () => {
  const m = machine();
  const text = 'héllo 👋🏽\nline two\r\n\ttab';
  m.input.write(Buffer.from(`${BEGIN}${text}${END}`));
  assert.deepEqual(m.submits, [], 'Enter inside a paste is text');
  m.input.write(Buffer.from('\r'));
  assert.deepEqual(m.submits, [text]);
  assert.deepEqual(kinds(m), ['paste-begin', 'paste-end', 'submit']);
  assert.deepEqual([m.events[1].bytes, m.events[1].sha256, m.events[1].controlBytes], [Buffer.byteLength(text), sha(text), 0], 'CR, LF and Tab are not control bytes');
});

test('feeding the same stream one byte at a time gives the same events as one chunk (markers and UTF-8 split anywhere)', () => {
  const stream = `abc${BEGIN}x\ny 😀${END}\rtail\r`;
  const whole = machine();
  whole.input.write(Buffer.from(stream));
  const bytewise = machine();
  feedBytewise(bytewise, stream);
  assert.deepEqual(bytewise.events, whole.events);
  assert.deepEqual(bytewise.submits, whole.submits);
  assert.deepEqual(whole.submits, ['abcx\ny 😀', 'tail']);
});

test('a paste that never ends is reported at end of input and never submitted', () => {
  const m = machine();
  m.input.write(Buffer.from(`${BEGIN}first line\nsecond li`));
  m.input.end();
  assert.deepEqual(kinds(m), ['paste-begin', 'paste-incomplete', 'eof']);
  assert.equal(m.events[1].bytes, Buffer.byteLength('first line\nsecond li'));
  assert.equal(m.events[1].sha256, sha('first line\nsecond li'));
  assert.deepEqual(m.submits, []);
});

test('a cut inside the end marker counts the held bytes as paste bytes', () => {
  const m = machine();
  m.input.write(Buffer.from(`${BEGIN}data${END.slice(0, 3)}`));
  m.input.end();
  const incomplete = m.events.find((e) => e.k === 'paste-incomplete');
  assert.equal(incomplete.bytes, 4 + 3);
});

test('composer text typed before a cut is dropped at end of input and reported', () => {
  const m = machine();
  m.input.write(Buffer.from('half typed'));
  m.input.end();
  assert.deepEqual(m.events.at(-1), { k: 'eof', composerBytes: 10 });
  assert.deepEqual(m.submits, []);
});

test('control bytes are counted and removed; CR, LF, Tab and Esc are not controls; DEL is', () => {
  const m = machine();
  m.input.write(Buffer.from('a\x01b\x07c\x7fd\te\r'));
  assert.deepEqual(m.events.find((e) => e.k === 'control'), { k: 'control', count: 3 });
  assert.deepEqual(m.submits, ['abcd\te']);
});

test('control bytes inside a paste are counted in the paste-end event', () => {
  const m = machine();
  m.input.write(Buffer.from(`${BEGIN}a\x00b\x1fc${END}`));
  assert.equal(m.events.find((e) => e.k === 'paste-end').controlBytes, 2);
});

test('escape sequences are keys, not text: an arrow key never reaches the composer', () => {
  const m = machine();
  m.input.write(Buffer.from('\x1b[A\x1b[1;5Cx\r'));
  assert.deepEqual(m.events.filter((e) => e.k === 'key').map((e) => e.hex), ['1b5b41', '1b5b313b3543']);
  assert.deepEqual(m.submits, ['x']);
});

test('a lone Esc waits for a sequence and becomes the Esc key on flush', () => {
  const m = machine();
  m.input.write(Buffer.from('\x1b'));
  assert.deepEqual(m.events, []);
  m.input.flush();
  assert.deepEqual(m.events, [{ k: 'key', input: 'esc', hex: '1b' }]);
});

test('a partial paste-begin marker is held, and completed by the next chunk', () => {
  const m = machine();
  m.input.write(Buffer.from('\x1b[20'));
  assert.deepEqual(m.events, []);
  m.input.write(Buffer.from('0~in\x1b[201~'));
  assert.deepEqual(kinds(m), ['paste-begin', 'paste-end']);
});

test('a paste over the cap is flagged and never reaches the composer', () => {
  const m = machine();
  m.input.write(Buffer.from(BEGIN));
  m.input.write(Buffer.alloc(MAX_PASTE_BYTES + 1, 0x61));
  m.input.write(Buffer.from(`${END}\r`));
  assert.equal(m.events.find((e) => e.k === 'paste-end').overflow, true);
  assert.deepEqual(m.submits, []);
});

test('a paste of exactly the cap is accepted', () => {
  const m = machine();
  m.input.write(Buffer.from(BEGIN));
  m.input.write(Buffer.alloc(MAX_PASTE_BYTES, 0x61));
  m.input.write(Buffer.from(`${END}\r`));
  assert.equal(m.events.find((e) => e.k === 'paste-end').overflow, false);
  assert.equal(m.submits[0].length, MAX_PASTE_BYTES);
});

test('with a dialog pending every byte reaches the dialog and is recorded; nothing reaches the composer', () => {
  const m = machine(permission);
  m.input.write(Buffer.from('xz'));
  assert.deepEqual(m.events.map((e) => [e.k, e.input, e.hex]), [['dialog-input', 'key', '78'], ['dialog-input', 'key', '7a']]);
  assert.deepEqual(m.answers, [], 'keys that mean nothing to the dialog answer nothing');
  m.input.write(Buffer.from('\r'));
  assert.deepEqual(m.answers, [{ behavior: 'allow' }], 'Enter is the dialog default, not a submit');
  assert.deepEqual(m.submits, []);
});

test('dialog keys: 1, y and Enter allow; n, N, Esc and 2 deny', () => {
  const reply = (key) => replyFor(permission, Buffer.from(key));
  for (const allow of ['1', 'y', 'Y', '\r']) assert.deepEqual(reply(allow), { behavior: 'allow' }, JSON.stringify(allow));
  for (const deny of ['n', 'N', '\x1b', '2', '3']) assert.deepEqual(reply(deny), { behavior: 'deny' }, JSON.stringify(deny));
  for (const none of ['x', '0', ' ', '\x1b[A']) assert.equal(reply(none), undefined, JSON.stringify(none));
});

test('question dialog: a digit picks that option of the first question; out of range answers nothing', () => {
  assert.deepEqual(replyFor(question, Buffer.from('2')), { behavior: 'allow', answers: { 'Colour?': 'Blue' } });
  assert.deepEqual(replyFor(question, Buffer.from('1')), { behavior: 'allow', answers: { 'Colour?': 'Red' } });
  assert.equal(replyFor(question, Buffer.from('3')), undefined);
  assert.equal(replyFor(question, Buffer.from('0')), undefined);
  assert.deepEqual(replyFor(question, Buffer.from('\r')), { behavior: 'allow', answers: { 'Colour?': 'Red' } });
  assert.deepEqual(replyFor(question, Buffer.from('n')), { behavior: 'deny' });
});

test('a paste into a dialog is recorded as a paste (with its size) and answers nothing, even if it holds a yes', () => {
  const m = machine(permission);
  m.input.write(Buffer.from(`${BEGIN}1${END}`));
  assert.deepEqual(m.answers, []);
  const [event] = m.events.filter((e) => e.k === 'dialog-input');
  assert.deepEqual([event.input, event.bytes, event.dialogId], ['paste', 1, 'd1']);
});

test('a dialog answer is delivered through the answer callback', () => {
  const m = machine(question);
  m.input.write(Buffer.from('2'));
  assert.deepEqual(m.answers, [{ behavior: 'allow', answers: { 'Colour?': 'Blue' } }]);
});

test('partialSuffix finds the longest start of a marker at the end of a buffer', () => {
  const marker = Buffer.from(END);
  assert.equal(partialSuffix(Buffer.from('abc'), 0, marker), 0);
  assert.equal(partialSuffix(Buffer.from('abc\x1b'), 0, marker), 1);
  assert.equal(partialSuffix(Buffer.from('abc\x1b[20'), 0, marker), 4);
  assert.equal(partialSuffix(Buffer.from('abc\x1b[201'), 0, marker), 5);
  assert.equal(partialSuffix(Buffer.from('\x1b[201~'), 0, marker), 0, 'a whole marker is not a partial one');
  assert.equal(partialSuffix(Buffer.from('x\x1b[2'), 3, marker), 0, 'bytes before `from` are not looked at');
});

test('a dialog input event keeps the first 16 bytes as hex and the full size (Q12)', () => {
  const m = machine(permission);
  m.input.write(Buffer.from(`${BEGIN}${'ab'.repeat(20)}${END}`));
  const [event] = m.events.filter((e) => e.k === 'dialog-input');
  assert.deepEqual([event.bytes, event.hex.length, event.hex], [40, 32, '6162'.repeat(8)]);
});
