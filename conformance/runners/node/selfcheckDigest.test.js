'use strict';
// The digest cases must be able to fail: each mutant of the reference below breaks one rule of FORMAT.md ("Digest") and must be caught by
// the named cases. The unmodified reference is checked by selfcheck.test.js (no case fails).
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const reference = require('../../reference/model');
const { needsReview } = require('../../reference/digest');
const { loadCorpus } = require('./corpus');
const { failures } = require('./harness');

const suites = loadCorpus(path.resolve(__dirname, '..', '..'));
const failedIds = (adapter) => failures(adapter, suites).map((f) => `${f.function}/${f.id}`).sort();
const caughtAll = (adapter, ids) => {
  const caught = failedIds(adapter);
  for (const id of ids) assert.ok(caught.includes(id), `${id} did not catch the mutant`);
  return caught;
};

test('mutant: a reader that keeps the last of two equal member names is caught by the duplicate-key cases', () => {
  const lastWins = (text) => {
    try {
      return JSON.stringify(JSON.parse(text));
    } catch {
      return text;
    }
  };
  const mutant = { ...reference, digestParse: (text) => reference.digestParse(typeof text === 'string' ? lastWins(text) : text), digestBlock: (text) => reference.digestBlock(typeof text === 'string' ? text.replace(/(\{"v":1,"v":1,"items":\[\],"items":\[\]\})/, '{"v":1,"items":[]}') : text) };
  caughtAll(mutant, [
    'digestParse/duplicate-key-at-top-level-rejects-the-block',
    'digestParse/duplicate-key-inside-an-item-rejects-the-block',
    'digestParse/duplicate-key-in-an-ignored-extra-field-rejects-the-block',
    'digestParse/duplicate-key-written-with-an-escape-rejects-the-block',
    'digestParse/duplicate-items-key-rejects-the-block',
    'digestParse/duplicate-empty-key-rejects-the-block',
  ]);
});

test('mutant: a reader that refuses 7.0 and 1e1 as integers is caught by the number cases', () => {
  const strict = (text) => (typeof text === 'string' && /"(?:v|n)":\s*-?\d+(?:\.|[eE])/.test(text) ? { status: 'invalid', items: [], invalid: [], skipped: 0 } : reference.digestParse(text));
  caughtAll({ ...reference, digestParse: strict }, [
    'digestParse/version-1-point-0-is-version-1',
    'digestParse/version-1e0-is-version-1',
    'digestParse/decision-number-1e1-uppercase-exponent',
    'digestParse/decision-number-0-point-7e1-is-7',
  ]);
});

test('mutant: an unsafe class that stops at the zero-width and bidi controls is caught by the invisible-character cases', () => {
  const OLD = /[\u0000-\u001f\u007f-\u009f\u200b-\u200f\u202a-\u202e\u2060-\u2064\u2066-\u2069\ufeff]/;
  const narrow = (text) => {
    const r = reference.digestParse(text);
    for (const item of r.items) for (const o of item.options || []) if (o.safe === false && !OLD.test(o.label)) Object.assign(o, { safe: true });
    return r;
  };
  caughtAll({ ...reference, digestParse: narrow }, [
    'digestParse/invisible-ranges-boundaries-part-1',
    'digestParse/invisible-ranges-boundaries-part-2',
    'digestParse/invisible-reserved-code-points-inside-the-ranges',
    'digestParse/other-variation-selectors-are-unsafe-even-after-an-emoji',
    'digestParse/emoji-selector-after-anything-else-is-unsafe',
  ]);
});

test('mutant: ASCII-only trimming is caught by the Unicode white-space cases', () => {
  const trim = String.prototype.trim;
  String.prototype.trim = function asciiTrim() {
    return this.replace(/^[ \t\n\r]+|[ \t\n\r]+$/g, '');
  };
  try {
    caughtAll(reference, [
      'digestParse/text-of-an-ideographic-space-only-is-empty',
      'digestParse/text-of-a-bom-only-is-empty',
      'digestParse/label-of-a-bom-only-fails-the-item',
      'digestBlock/info-string-with-trailing-no-break-space-is-the-tag',
      'digestBlock/list-items-text-is-trimmed-with-the-white-space-set',
    ]);
  } finally {
    String.prototype.trim = trim;
  }
});

test('mutants: a mention rule that is too narrow, too wide or by code point is caught by the routing cases', () => {
  const withDraft = (adapter, draftOf) => ({
    ...adapter,
    digestRows: (events) => {
      const out = reference.digestRows(events);
      const labels = new Map();
      for (const e of events) if (e && e.role === 'assistant') for (const row of reference.digestBlock(e.text).items) if (row.kind === 'question') labels.set(`${e.id}/${row.key}`, row.options.map((o) => o.label));
      for (const row of out.rows) if (row.kind === 'question') row.draft = labels.get(`${row.msg}/${row.key}`).map(draftOf);
      return out;
    },
  });
  const original = (label) => needsReview(label);
  const spaceOnly = withDraft(reference, (l) => /(^|\s)@\S|\[Image #\d|^\s*[!/]|\n/u.test(l) || l.length > 200);
  caughtAll(spaceOnly, ['digestRows/route-mention-counts-after-a-comma-bracket-or-quote']);
  const wide = withDraft(reference, (l) => original(l) || /@\S/.test(l));
  caughtAll(wide, ['digestRows/route-mention-does-not-count-inside-a-word-or-address', 'digestRows/route-mention-after-a-letter-or-digit-of-another-script']);
  const byCodePoint = withDraft(reference, (l) => [...l].length > 200 || original(l.slice(0, 200)) || /\n|@\S|\[Image #\d|^\s*[!/]/.test(l) && original(l));
  caughtAll(byCodePoint, ['digestRows/route-length-counts-code-units-not-code-points']);
  const noImage = withDraft(reference, (l) => original(l.replace(/\[Image #/g, '[Im #')));
  caughtAll(noImage, ['digestRows/route-image-token']);
  const asciiLetters = withDraft(reference, (l) => original(l) || /(^|[^A-Za-z0-9_.])@\S/.test(l));
  caughtAll(asciiLetters, ['digestRows/route-mention-after-a-letter-or-digit-of-another-script']);
  const byUnit = (l) => {
    for (let i = 0; i < l.length - 1; i += 1) if (l[i + 1] !== undefined && l[i] === '@' && !/\s/.test(l[i + 1]) && (i === 0 || !/[\p{L}\p{N}_.]/u.test(l[i - 1]))) return true;
    return /\[Image #\d|^\s*[!/]|\n/.test(l) || l.length > 200;
  };
  const bmpOnly = withDraft(reference, byUnit);
  caughtAll(bmpOnly, ['digestRows/route-mention-after-an-astral-letter-or-digit']);
});

test('mutants: a fence reader that looks inside quotes, indented code or tabs is caught by the fence cases', () => {
  const unquote = { ...reference, digestBlock: (text) => reference.digestBlock(typeof text === 'string' ? text.replace(/^> ?(- ?)?/gm, '') : text) };
  caughtAll(unquote, ['digestBlock/fence-inside-a-block-quote-is-not-read', 'digestBlock/fence-inside-a-quoted-list-is-not-read']);
  const deindent = { ...reference, digestBlock: (text) => reference.digestBlock(typeof text === 'string' ? text.replace(/^[ \t]+/gm, '') : text) };
  caughtAll(deindent, ['digestBlock/fence-indented-four-spaces-under-a-list-item-is-code', 'digestBlock/fence-indented-with-a-tab-is-not-read']);
  const crOnly = { ...reference, digestBlock: (text) => reference.digestBlock(typeof text === 'string' ? text.replace(/\r(?!\n)/g, ' ') : text) };
  caughtAll(crOnly, ['digestBlock/lone-carriage-return-line-endings']);
});

test('mutants: a list reader that keeps the first of a repeated number or ends at a blank item is caught', () => {
  const first = { ...reference, digestBlock: (text) => {
    const r = reference.digestBlock(text);
    if (r.source === 'text') r.items.sort((a, b) => a.n - b.n);
    return r;
  } };
  caughtAll(first, ['digestBlock/list-items-duplicate-number-moves-to-the-end']);
  const stop = { ...reference, digestBlock: (text) => reference.digestBlock(typeof text === 'string' ? text.replace(/^2\.  $/gm, '') : text) };
  caughtAll(stop, ['digestBlock/list-items-with-two-spaces-after-the-marker-are-skipped-and-the-list-goes-on']);
});

test('mutants: an index that ignores a click on its way or answers the first id it finds is caught by the row cases', () => {
  const noSent = { ...reference, digestRows: (events) => reference.digestRows(events.filter((e) => !(e && e.sent))) };
  caughtAll(noSent, ['digestRows/a-queued-click-for-a1-lands-after-a2-replaced-the-item-it-does-not-answer-a2-a2-stays-open-and-says-it-changed-a1-is-superseded', 'digestRows/sent-click-of-a-decision-for-an-older-reply-is-stale']);
  const noSeen = { ...reference, digestRows: (events) => reference.digestRows(events.filter((e) => !(e && e.seen))) };
  caughtAll(noSeen, ['digestRows/seen-moves-a-decision-to-earlier-and-out-of-the-count-a-newer-revision-is-unseen-again']);
});
