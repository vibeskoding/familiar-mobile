(function (Fam) {
  'use strict';
  /*
   * sessions-09: session search core (owner b05-background). Pure text logic, no DOM, ports familiar-vscode
   * `src/core/search.js`. Call at render time. Exposes on Fam.lib.sessions:
   *   MAX_QUERY_CHARS                 256; the 257th character is refused (input maxlength and clampQuery).
   *   clampQuery(query)               query cut to MAX_QUERY_CHARS.
   *   tokenize(query)                 folded words; case- and accent-insensitive ("Café" -> "cafe").
   *   highlightRanges(text, tokens)   merged [start, end) ranges of `text` (original offsets) that hold a token.
   *   splitByRanges(text, ranges)     [{text, match}] parts for rendering <mark> with textContent.
   *   transcriptMessages(transcript)  [{role:'you'|'claude', text, id, ts}] (id and ts of the entry, as stored) from a transcript (user and assistant text only).
   *   searchSessions(entries, query, {scope})  -> [{key, titleParts, matchedIn, count, hits:[{role, parts, id, ts}]}]
   *       entries = [{key, title, messages}]; scope 'titles' | 'messages' (titles and messages).
   *       A session matches when EVERY word is in its title or in its messages (words may be spread). Hits are the
   *       messages that hold every word (single word: that word), newest first, at most HITS_PER_SESSION, one
   *       sentence each; more hits first.
   * Complexity: folding is O(L) per text of L characters. highlightRanges is O(T * L) for T words (indexOf scans).
   * searchSessions is O(E * (L_title + M * L_message) * T) for E entries and M messages each; space O(E + hits).
   */
  const MAX_QUERY_CHARS = 256;
  const HITS_PER_SESSION = 5;
  const MAX_SNIPPET_CHARS = 160;
  const SNIPPET_LEAD_CHARS = 40;
  const ELLIPSIS = '…';
  const COMBINING_MARKS = /[\u0300-\u036f]/g;
  const COMBINING_MARK = /[\u0300-\u036f]/;
  const COMMAND_ECHO = /^\s*<(command-|local-command|system-reminder)/;
  const MARKDOWN_MARKS = /\*\*|__|`/g;
  const LINE_PREFIX = /^\s*(?:[#>*-]+|\d+\.|\|)\s*/;
  const SENTENCE_SPLIT = /\n+|(?<=[.!?])\s+/;
  const ROLE_BY_TYPE = Object.freeze({ user: 'you', assistant: 'claude' });
  const SCOPE_TITLES = 'titles';

  function foldChar(ch) {
    return ch.normalize('NFD').replace(COMBINING_MARKS, '').toLowerCase();
  }

  /** Folded copy of `text` plus, per folded character, the [start, end) offsets of its source character. O(L). */
  function foldMapped(text) {
    const source = String(text === undefined || text === null ? '' : text);
    const starts = [];
    const ends = [];
    let folded = '';
    let pos = 0;
    for (const ch of source) {
      const part = foldChar(ch);
      for (let i = 0; i < part.length; i += 1) {
        starts.push(pos);
        ends.push(pos + ch.length);
      }
      folded += part;
      pos += ch.length;
    }
    return { folded, starts, ends };
  }

  function fold(text) {
    return foldMapped(text).folded;
  }

  function clampQuery(query) {
    return String(query === undefined || query === null ? '' : query).slice(0, MAX_QUERY_CHARS);
  }

  function tokenize(query) {
    return fold(clampQuery(query)).split(/\s+/).filter(Boolean);
  }

  function mergeRanges(ranges) {
    const sorted = ranges.slice().sort((a, b) => a[0] - b[0] || a[1] - b[1]);
    const merged = [];
    sorted.forEach((range) => {
      const last = merged[merged.length - 1];
      if (last && range[0] <= last[1]) last[1] = Math.max(last[1], range[1]);
      else merged.push([range[0], range[1]]);
    });
    return merged;
  }

  /** `end` moved past combining accents that follow the matched letter, so a highlight never leaves an accent behind. */
  function endWithMarks(text, end) {
    let cursor = end;
    while (cursor < text.length && COMBINING_MARK.test(text[cursor])) cursor += 1;
    return cursor;
  }

  function highlightRanges(text, tokens) {
    const source = String(text === undefined || text === null ? '' : text);
    const { folded, starts, ends } = foldMapped(source);
    const found = [];
    tokens.forEach((token) => {
      for (let at = folded.indexOf(token); at !== -1; at = folded.indexOf(token, at + token.length)) {
        found.push([starts[at], endWithMarks(source, ends[at + token.length - 1])]);
      }
    });
    return mergeRanges(found);
  }

  function splitByRanges(text, ranges) {
    const parts = [];
    let cursor = 0;
    ranges.forEach(([start, end]) => {
      if (start > cursor) parts.push({ text: text.slice(cursor, start), match: false });
      parts.push({ text: text.slice(start, end), match: true });
      cursor = end;
    });
    if (cursor < text.length) parts.push({ text: text.slice(cursor), match: false });
    return parts;
  }

  function coversAll(foldedText, tokens) {
    return tokens.every((token) => foldedText.includes(token));
  }

  /** Sentences of a message: line breaks and sentence ends split it; markdown marks and list prefixes dropped. */
  function sentencesOf(text) {
    return String(text || '').replace(MARKDOWN_MARKS, '').split(SENTENCE_SPLIT)
      .map((s) => s.replace(LINE_PREFIX, '').replace(/\s+/g, ' ').trim())
      .filter(Boolean);
  }

  /** The sentence that shows the match: one holding every word, else the first holding the first word. */
  function bestSentence(text, tokens) {
    const sentences = sentencesOf(text);
    return sentences.find((s) => coversAll(fold(s), tokens))
      || sentences.find((s) => fold(s).includes(tokens[0]))
      || '';
  }

  /** A sentence cut to a window around its first match, with an ellipsis at each cut end. */
  function snippetOf(sentence, tokens) {
    const safe = Fam.text.safe(sentence);
    if (safe.length <= MAX_SNIPPET_CHARS) return safe;
    const first = highlightRanges(safe, tokens)[0];
    const start = first ? Math.max(0, first[0] - SNIPPET_LEAD_CHARS) : 0;
    const end = Math.min(safe.length, start + MAX_SNIPPET_CHARS);
    return (start > 0 ? ELLIPSIS : '') + safe.slice(start, end) + (end < safe.length ? ELLIPSIS : '');
  }

  function hitOf(message, tokens) {
    const snippet = snippetOf(bestSentence(message.text, tokens), tokens);
    return { role: message.role, parts: splitByRanges(snippet, highlightRanges(snippet, tokens)), id: message.id, ts: message.ts };
  }

  function entryText(entry) {
    if (typeof entry.text === 'string') return entry.text;
    return typeof entry.content === 'string' ? entry.content : '';
  }

  function transcriptMessages(transcript) {
    const entries = Array.isArray(transcript) ? transcript : (transcript && transcript.entries) || [];
    return entries
      .filter((e) => e && ROLE_BY_TYPE[e.type] && entryText(e).trim() && !COMMAND_ECHO.test(entryText(e)))
      .map((e) => ({ role: ROLE_BY_TYPE[e.type], text: entryText(e), id: e.id, ts: e.ts }));
  }

  function matchEntry(entry, tokens, scope) {
    const title = String(entry.title || '');
    const foldedTitle = fold(title);
    const messages = scope === SCOPE_TITLES ? [] : (entry.messages || []).map((m) => ({ message: m, folded: fold(m.text) }));
    const covered = tokens.every((t) => foldedTitle.includes(t) || messages.some((m) => m.folded.includes(t)));
    if (!covered) return null;
    const holding = messages.filter((m) => coversAll(m.folded, tokens)).reverse();
    return {
      key: entry.key,
      titleParts: splitByRanges(Fam.text.safe(title), highlightRanges(Fam.text.safe(title), tokens)),
      matchedIn: holding.length ? 'messages' : 'title',
      count: holding.length,
      hits: holding.slice(0, HITS_PER_SESSION).map((m) => hitOf(m.message, tokens)),
    };
  }

  function searchSessions(entries, query, options) {
    const tokens = tokenize(query);
    if (!tokens.length) return [];
    const scope = (options && options.scope) || 'messages';
    return entries.map((entry) => matchEntry(entry, tokens, scope)).filter(Boolean)
      .sort((a, b) => b.count - a.count);
  }

  Fam.lib = Fam.lib || {};
  Fam.lib.sessions = Object.assign(Fam.lib.sessions || {}, {
    MAX_QUERY_CHARS, clampQuery, tokenize, highlightRanges, splitByRanges, transcriptMessages, searchSessions,
  });
}(window.Fam = window.Fam || {}));
