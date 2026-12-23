/*
 * files-20: the messages of one chat, for "Chat history" (SC-104) and prompt recall in the composer (familiar-vscode F-087, F-089).
 * Exposes Fam.lib.chat.messageHistory. Pure reads of the store: nothing is written.
 *
 *   messageHistory.of(sessionId)        -> [{id, role: 'you'|'ai', ts, text, pics}] oldest first: your messages (shell records aside) and
 *                                          the reply text of the assistant; never thinking, tool input or output, or a compaction.
 *   messageHistory.prompts(sessionId)   -> your messages with text, newest first, a message sent twice in a row once.
 *   messageHistory.search(sessionId, query, limit) -> {total, rows: [{message, parts: [{text, hit}], cut}]} newest first: with no
 *                                          query your messages (first line), else the messages holding every word, case and accents
 *                                          aside, with a snippet around the first hit. `rows` holds at most `limit`; `total` counts all.
 *
 * Time O(L) per call over the L characters of the chat (each entry is folded once, then kept by entry), space O(L). The app builds
 * the same index on the computer (the familiar-vscode chat index), so the phone holds one page of rows.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const LEAD_CHARS = 24;
  const SNIPPET_CHARS = 140;
  const LINE_CHARS = 200;
  const PICTURE_ONLY = 'Picture';
  const ELLIPSIS = '…';
  // NFC reorders a long run of combining marks in quadratic time; no written language needs 256 of them.
  const MARK_FLOOD = /(?<!\p{M})\p{M}{256}/u;
  const ACCENTS = /[̀-ͯ]/g;
  const ASCII = /^[\x00-\x7F]*$/;

  const canonical = (text) => (MARK_FLOOD.test(text) ? text : text.normalize('NFC'));
  // Same length as the input, so an offset in the folded text is the offset in the text that is read.
  function foldPoint(point) {
    const plain = point.normalize('NFKD').replace(ACCENTS, '').toLowerCase();
    if (plain.length === point.length) return plain;
    const lower = point.toLowerCase();
    return lower.length === point.length ? lower : point;
  }
  const fold = (text) => (ASCII.test(text) ? text.toLowerCase() : Array.from(text, foldPoint).join(''));

  const known = new WeakMap(); // entry -> message (entries are replaced, never changed)

  function messageOf(entry) {
    let message = known.get(entry);
    if (message) return message;
    const you = entry.type === 'user';
    const parsed = you ? Fam.lib.system.images.parse(entry) : null;
    const text = canonical(String((you ? parsed.text : entry.text) || ''));
    message = { id: entry.id, role: you ? 'you' : 'ai', ts: entry.ts, text, pics: parsed ? parsed.pictures.length : 0, folded: fold(text) };
    known.set(entry, message);
    return message;
  }

  function isMessage(entry) {
    if (entry.rewound) return false;
    if (entry.type === 'user') return !Fam.lib.system.shellMode.isRecord(entry);
    return entry.type === 'assistant' && !entry.error && !entry.streaming;
  }

  const of = (sessionId) => Fam.lib.system.transcriptAllow.project(Fam.store.get('transcripts.' + sessionId) || []).filter(isMessage).map(messageOf);

  function prompts(sessionId) {
    const out = [];
    of(sessionId).reverse().forEach((m) => {
      if (m.role === 'you' && m.text && !(out.length && out[out.length - 1].text === m.text)) out.push(m);
    });
    return out;
  }

  const oneLine = (text) => text.replace(/\s/g, ' ');

  function lineRow(message) {
    const line = message.text.slice(0, LINE_CHARS).split('\n', 1)[0];
    return { message, cut: false, parts: [{ text: line || (message.pics ? PICTURE_ONLY : ''), hit: false }] };
  }

  // Where the words stand in [from, to), overlaps joined.
  function hitsIn(folded, words, from, to) {
    const window = folded.slice(from, to);
    const found = [];
    words.forEach((word) => {
      for (let at = window.indexOf(word); at >= 0; at = window.indexOf(word, at + word.length)) found.push([at, at + word.length]);
    });
    return found.sort((a, b) => a[0] - b[0]).reduce((joined, [start, end]) => {
      const last = joined[joined.length - 1];
      if (last && start <= last[1]) last[1] = Math.max(last[1], end);
      else joined.push([start, end]);
      return joined;
    }, []);
  }

  function snippetRow(message, words) {
    const first = Math.min(...words.map((word) => message.folded.indexOf(word)));
    let from = Math.max(0, first - LEAD_CHARS);
    if (/[\uDC00-\uDFFF]/.test(message.text[from] || '')) from += 1; // never half of a pair
    const to = from + SNIPPET_CHARS;
    const shown = oneLine(message.text.slice(from, to));
    const parts = [];
    let done = 0;
    hitsIn(message.folded, words, from, to).forEach(([start, end]) => {
      if (start > done) parts.push({ text: shown.slice(done, start), hit: false });
      parts.push({ text: shown.slice(start, end), hit: true });
      done = end;
    });
    if (done < shown.length) parts.push({ text: shown.slice(done) + (to < message.text.length ? ELLIPSIS : ''), hit: false });
    return { message, cut: from > 0, parts };
  }

  function search(sessionId, query, limit) {
    const words = Array.from(new Set(fold(canonical(String(query))).split(/\s+/).filter(Boolean)));
    const matches = of(sessionId).reverse()
      .filter((m) => (words.length ? words.every((word) => m.folded.includes(word)) : m.role === 'you'));
    return { total: matches.length, rows: matches.slice(0, limit).map((m) => (words.length ? snippetRow(m, words) : lineRow(m))) };
  }

  Fam.lib.chat.messageHistory = { of, prompts, search, fold };
}(window.Fam = window.Fam || {}));
