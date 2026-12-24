'use strict';
// The renderDetect and transcriptView cases must be able to fail: each mutant of the reference below breaks one rule of FORMAT.md
// ("Renderer detection", "Transcript view") and must be caught by the named cases.
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const reference = require('../../reference/model');
const { loadCorpus } = require('./corpus');
const { failures } = require('./harness');

const suites = loadCorpus(path.resolve(__dirname, '..', '..')).filter((s) => s.function === 'renderDetect' || s.function === 'transcriptView');
const failedIds = (adapter) => failures(adapter, suites).map((f) => `${f.function}/${f.id}`);

function caughtAll(mutant, ids) {
  const caught = failedIds({ ...reference, ...mutant });
  for (const id of ids) assert.ok(caught.includes(id), `${id} did not catch the mutant`);
}

const text = (value) => (typeof value === 'string' ? value : '');
const detect = (change) => ({ renderDetect: (input) => reference.renderDetect(change(input)) });
const view = (change) => ({ transcriptView: (records) => reference.transcriptView(records.map((r) => (r !== null && typeof r === 'object' ? change(r) : r))) });
/** The record with `change` applied to every string of its message content. */
const retext = (change) => (r) => {
  const content = r.message && r.message.content;
  if (typeof content === 'string') return { ...r, message: { ...r.message, content: change(content) } };
  if (!Array.isArray(content)) return r;
  return { ...r, message: { ...r.message, content: content.map((b) => (b && typeof b.text === 'string' ? { ...b, text: change(b.text) } : b)) } };
};

test('the reference passes the renderDetect and transcriptView cases', () => {
  assert.deepEqual(failedIds(reference), []);
});

test('mutant: a named language that does not decide alone is caught', () => {
  const guesses = (input) => {
    const kind = reference.renderDetect(input);
    return kind === 'source' ? reference.renderDetect({ ...input, lang: '' }) : kind;
  };
  caughtAll({ renderDetect: guesses }, ['renderDetect/source-lang-text-name-a-mmd-head-31m', 'renderDetect/lang-of-24-characters-is-a-language-and-decides']);
});

test('mutant: Unicode case folding of the sniffed tag is caught by the long s', () => {
  caughtAll(detect((i) => ({ ...i, head: text(i.head).replace(/ſ/g, 's') })), ['renderDetect/svg-with-a-long-s-is-not-svg']);
});

test('mutant: ASCII-only white space around the language word is caught', () => {
  caughtAll(detect((i) => ({ ...i, lang: text(i.lang).replace(/[\u00a0\ufeff\u3000]/g, '_') })), ['renderDetect/lang-after-a-no-break-space-and-a-bom']);
});

test('mutant: a head read past 512 code units is caught', () => {
  const whole = (i) => (text(i.head).length > 512 && text(i.head).includes('\u001b[') ? { ...i, head: '\u001b[m' } : i);
  caughtAll(detect(whole), ['renderDetect/ansi-ending-at-character-513', 'renderDetect/ansi-past-512-after-astral-characters']);
});

test('mutant: the extension trusted before the content is caught', () => {
  const nameFirst = (i) => {
    const byName = reference.renderDetect({ name: i.name });
    return !i.lang && !i.mime && byName !== 'source' ? byName : reference.renderDetect(i);
  };
  caughtAll({ renderDetect: nameFirst }, ['renderDetect/image-name-a-json-head-gif89a']);
});

test('mutant: a meta record drawn as a prompt is caught', () => {
  caughtAll(view((r) => ({ ...r, isMeta: false })), ['transcriptView/a-meta-image-source-record-is-not-drawn', 'transcriptView/any-meta-record-of-the-user-is-not-drawn']);
});

test('mutant: a sidechain drawn is caught', () => {
  caughtAll(view((r) => ({ ...r, isSidechain: false })), ['transcriptView/a-sidechain-is-never-drawn']);
});

test('mutant: unreadable records collapsed into one row are caught', () => {
  const collapsed = (records) =>
    reference.transcriptView(records).filter((item, i, all) => item.kind !== 'unsupported' || !all[i - 1] || all[i - 1].kind !== 'unsupported');
  caughtAll({ transcriptView: collapsed }, ['transcriptView/unreadable-prompts-are-one-row-each', 'transcriptView/skipped-records-between-unreadable-ones-change-nothing']);
});

test('mutant: a block that cannot be shown dropped beside the bubble is caught', () => {
  const silent = (records) => reference.transcriptView(records).filter((item, i, all) => item.kind !== 'unsupported' || !all[i - 1] || all[i - 1].record !== item.record);
  caughtAll({ transcriptView: silent }, ['transcriptView/a-document-sent-with-text-is-not-dropped']);
});

test('mutant: hidden blocks left in the bubble are caught', () => {
  caughtAll(view(retext((t) => t.replace(/<system-reminder>/g, '<kept-reminder>'))), [
    'transcriptView/a-reminder-before-the-prompt-is-cut',
    'transcriptView/a-hidden-block-after-the-prompt-is-cut',
    'transcriptView/text-blocks-are-cleaned-one-by-one-and-joined',
  ]);
});

test('mutant: a mid-turn message dropped is caught', () => {
  caughtAll(view((r) => (r.type === 'attachment' ? {} : r)), ['transcriptView/a-mid-turn-message-is-a-bubble']);
});

test('mutant: trailing picture lines left in the text are caught', () => {
  caughtAll(view(retext((t) => t.replace(/\n@/g, '\n @_'))), ['transcriptView/a-trailing-image-line-is-taken-out', 'transcriptView/blocks-and-lines-add-up']);
});

test('mutant: the outer tag of a notice not read is caught', () => {
  caughtAll(view(retext((t) => t.replace(/^<(task-notification|command-name|local-command-stdout)>/, '.<$1>'))), [
    'transcriptView/a-task-notification-is-a-notice',
    'transcriptView/a-local-command-output-is-a-notice',
  ]);
});

test('mutant: a blank reply drawn as an empty reply is caught', () => {
  const blankText = (r) => r.type === 'assistant' && JSON.stringify(reference.transcriptView([r])) === '[]' && Boolean(r.message);
  const drawn = (records) => records.flatMap((r, record) => (r !== null && typeof r === 'object' && blankText(r)
    ? [{ kind: 'assistant', record, block: 'text', text: '' }] : reference.transcriptView([r]).map((item) => ({ ...item, record }))));
  caughtAll({ transcriptView: drawn }, ['transcriptView/a-blank-reply-text-draws-nothing']);
});
