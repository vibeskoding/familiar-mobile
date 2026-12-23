(function (Fam) {
  'use strict';
  /*
   * system-12: plan review with comments (US-207, DEC-176). Exposes Fam.lib.system.planReview. The message "Send feedback" carries is byte for byte
   * the one familiar-vscode builds (src/core/plan-review.js, feat/plan-review 3a6dbc9): the header, the comments numbered in the order of the text
   * they quote ("On:", the excerpt with each line prefixed "> ", a blank line, the comment) and an optional "General note:".
   *
   *   planReview.message(comments, note) -> string, '' when there is neither       comments = [{start, quote, text}]; O(n log n + length)
   *   planReview.cleanText(value) -> string without control, bidi, zero-width and tag characters, outer blank removed
   *   planReview.read(cardId) -> {comments, note}; add(cardId, {start, quote, text}) -> comment | null; edit(cardId, id, text); remove(cardId, id);
   *   planReview.setNote(cardId, note)        kept in ui.cards.<cardId>.review, so a new delivery of the card starts empty
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const FEEDBACK_HEADER = 'Feedback on the plan (keep planning, revise it and present it again):';
  const NOTE_HEADER = 'General note:\n';
  const UNSAFE = /[\u0000-\u0008\u000B-\u001F\u007F-\u009F\u061C\u200B-\u200F\u202A-\u202E\u2060-\u2064\u2066-\u2069\uFEFF\u{E0000}-\u{E007F}]/gu;

  const cleanText = (value) => String(value === undefined || value === null ? '' : value).replace(/\r\n?/g, '\n').replace(UNSAFE, '').trim();
  const quoted = (text) => text.split('\n').map((line) => '> ' + line).join('\n');

  function message(comments, note) {
    const items = comments.slice().sort((a, b) => a.start - b.start).map((c, i) => (i + 1) + '. On:\n' + quoted(c.quote.trim()) + '\n\n' + c.text);
    const base = items.length ? [FEEDBACK_HEADER].concat(items).join('\n\n') : '';
    const extra = cleanText(note);
    return extra ? (base || FEEDBACK_HEADER) + '\n\n' + NOTE_HEADER + extra : base;
  }

  const path = (cardId) => 'ui.cards.' + cardId + '.review';
  const read = (cardId) => Object.assign({ comments: [], note: '' }, Fam.store.get(path(cardId)));
  const write = (cardId, partial) => Fam.store.set(path(cardId), Object.assign(read(cardId), partial));

  function add(cardId, { start, quote, text }) {
    const body = cleanText(text);
    if (!body || !String(quote || '').trim() || !Number.isInteger(start) || start < 0) return null;
    const comment = { id: Fam.id('comment'), start, quote: String(quote), text: body };
    write(cardId, { comments: read(cardId).comments.concat([comment]) });
    return comment;
  }

  function edit(cardId, id, text) {
    const body = cleanText(text);
    if (body) write(cardId, { comments: read(cardId).comments.map((c) => (c.id === id ? Object.assign({}, c, { text: body }) : c)) });
  }

  const remove = (cardId, id) => write(cardId, { comments: read(cardId).comments.filter((c) => c.id !== id) });
  const setNote = (cardId, note) => write(cardId, { note: String(note) });

  Fam.lib.system.planReview = { FEEDBACK_HEADER, message, cleanText, read, add, edit, remove, setNote };
}(window.Fam = window.Fam || {}));
