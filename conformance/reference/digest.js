'use strict';
// Reference implementation of the corpus area `digest`: digestParse (JSON text of one block to items), digestBlock (an assistant reply to
// the blocks and the numbered "Decided for you" list it holds) and digestRows (replies and prompts in, the rows out). Plain JavaScript, no
// dependency and nothing that belongs to one host. Derived from familiar-vscode's MIT digest core (spec: its decision-digest.md); the corpus
// (FORMAT.md, "Digest") is the authority and this file only has to agree with it.
//
// Text is untrusted and is only read. Complexity: every function is O(n) in the size of its input (digestRows: O(total text + items); the
// id trie makes a prompt cost O(min(prompt, longest open id))); every regular expression is anchored or a single character class, with no
// nested quantifier and no backreference; a numbered line is read by a hand scan (itemText), because the pattern `\s+(.+)$` is quadratic. There is no cap on a block, id, label, text or count; the one structural safeguard is the JSON
// nesting depth (digestJson.js).
const { parseJson } = require('./digestJson');

const FENCE_TAG = 'familiar-digest';
const VERSION = 1;
const HEADING_MARK = 'decided for you';
/** A reading threshold, not a limit: a label longer than this (in UTF-16 code units) goes to the composer for the user to read, and is never cut. */
const REVIEW_LABEL_CHARS = 200;

// ---- Characters -------------------------------------------------------------------------------------------------------------------

/** An identifier format, not a size cap. `$` without the `m` flag matches only at the very end, so a trailing line feed does not pass. */
const ID_RE = /^[A-Za-z0-9][A-Za-z0-9._:-]*$/;
/**
 * What may not appear in an id, a label or sent text: C0 and C1 controls and DEL, U+2028 and U+2029, a lone surrogate, the Braille blank
 * U+2800, the interlinear annotation marks U+FFF9 to U+FFFB, every code point with the Unicode property Default_Ignorable_Code_Point
 * (soft hyphen, fillers, zero-width and bidi controls, word joiner and invisible operators, variation selectors, tag characters ...),
 * and the emoji and text presentation selectors U+FE0E and U+FE0F unless they follow an Extended_Pictographic code point directly.
 */
const UNSAFE_RE = /[\u0000-\u001f\u007f-\u009f\u2028\u2029\u2800\ufff9-\ufffb\ud800-\udfff]|(?![\ufe0e\ufe0f])\p{Default_Ignorable_Code_Point}|(?<!\p{Extended_Pictographic})[\ufe0e\ufe0f]/u;
/** An `@` that is not inside a word or an address followed by a non-space, or the CLI's `[Image #n]` token. */
const MENTION_RE = /(^|[^\p{L}\p{N}_.])@\S|\[Image #\d/u;
/** A first character (after white space) that the CLI treats as a command or a shell line. */
const COMMAND_RE = /^\s*[!/]/;

const isObject = (v) => typeof v === 'object' && v !== null && !Array.isArray(v);
const has = (o, k) => Object.prototype.hasOwnProperty.call(o, k);
const hasUnsafe = (text) => UNSAFE_RE.test(text);
const isSpace = (code) => /\s/.test(String.fromCharCode(code));
const isDigit = (code) => code >= 48 && code <= 57;

// ---- Items (digestParse) ----------------------------------------------------------------------------------------------------------

const key = {
  question: (id) => `q:${id}`,
  decision: (n) => `d:${n}`,
};
const bad = (index, field, reason) => ({ index, field, reason });

/** An optional display string: undefined when absent or null, `null` when it is present but not a string. */
function optionalText(item, name) {
  if (!has(item, name) || item[name] === undefined || item[name] === null) return undefined;
  return typeof item[name] === 'string' ? item[name] : null;
}

/** `{ options } | { failure }`. An option that cannot be read fails the whole item (no partial button set). */
function readOptions(item, index) {
  if (!has(item, 'options') || item.options === undefined || item.options === null) return { options: [] };
  if (!Array.isArray(item.options)) return { failure: bad(index, 'options', 'type') };
  const options = [];
  let marked = false;
  for (let j = 0; j < item.options.length; j += 1) {
    const o = item.options[j];
    if (!isObject(o) || typeof o.label !== 'string' || !o.label.trim()) return { failure: bad(index, `options[${j}].label`, 'label') };
    const safe = !hasUnsafe(o.label);
    // Only the first option that says true is the recommended one; an unsafe option is never recommended.
    const recommended = o.recommended === true && !marked && safe;
    if (o.recommended === true && !marked) marked = true;
    options.push({ label: o.label, recommended, safe });
  }
  return { options };
}

function readQuestion(item, index) {
  if (typeof item.id !== 'string' || !ID_RE.test(item.id)) return { failure: bad(index, 'id', 'id') };
  if (typeof item.text !== 'string' || !item.text.trim()) return { failure: bad(index, 'text', 'text') };
  if (item.multi === true) return { failure: bad(index, 'multi', 'multi') };
  const { options, failure } = readOptions(item, index);
  if (failure) return { failure };
  return { item: { kind: 'question', key: key.question(item.id), id: item.id, text: item.text, options } };
}

function readDecision(item, index) {
  if (!Number.isSafeInteger(item.n) || item.n < 1) return { failure: bad(index, 'n', 'n') };
  if (typeof item.text !== 'string' || !item.text.trim()) return { failure: bad(index, 'text', 'text') };
  const choice = optionalText(item, 'choice');
  const evidence = optionalText(item, 'evidence');
  const undoNote = optionalText(item, 'undoNote');
  if (choice === null) return { failure: bad(index, 'choice', 'type') };
  if (evidence === null) return { failure: bad(index, 'evidence', 'type') };
  if (undoNote === null) return { failure: bad(index, 'undoNote', 'type') };
  if (has(item, 'undoable') && item.undoable !== undefined && typeof item.undoable !== 'boolean') return { failure: bad(index, 'undoable', 'type') };
  const out = { kind: 'decision', key: key.decision(item.n), n: item.n, text: item.text, undoable: item.undoable !== false };
  if (choice !== undefined) out.choice = choice;
  if (evidence !== undefined) out.evidence = evidence;
  if (undoNote !== undefined) out.undoNote = undoNote;
  return { item: out };
}

/**
 * The items of an `items` array: `{ items, invalid, skipped }`. A kind other than `question` or `decision` is skipped and counted; an item that
 * fails a rule is dropped and listed in `invalid` (in item order); a key that two items share is ambiguous, so every item with it is dropped and
 * listed as a duplicate while the rest of the block stays. O(total size).
 */
function readItems(list) {
  const invalid = [];
  let skipped = 0;
  const read = [];
  const uses = new Map();
  for (let index = 0; index < list.length; index += 1) {
    const raw = list[index];
    if (!isObject(raw) || typeof raw.kind !== 'string') {
      invalid.push(bad(index, 'kind', 'kind'));
      continue;
    }
    if (raw.kind !== 'question' && raw.kind !== 'decision') {
      skipped += 1;
      continue;
    }
    const result = raw.kind === 'question' ? readQuestion(raw, index) : readDecision(raw, index);
    if (result.failure) {
      invalid.push(result.failure);
      continue;
    }
    read.push({ index, item: result.item });
    uses.set(result.item.key, (uses.get(result.item.key) || 0) + 1);
  }
  const items = [];
  for (const { index, item } of read) {
    if (uses.get(item.key) > 1) invalid.push(bad(index, 'key', 'duplicate'));
    else items.push(item);
  }
  return { items, invalid: invalid.sort((a, b) => a.index - b.index), skipped };
}

/**
 * The corpus function `digestParse(text)`: the text of one `familiar-digest` block to `{ status, version?, items, invalid, skipped }`.
 *  - `ok`: an object whose `v` is the integer 1 and whose `items` is an array (maybe empty);
 *  - `version`: `v` is an integer other than 1; the block is not read and `version` says which;
 *  - `invalid`: not accepted JSON (digestJson.js), not an object, `v` missing or not an integer (`7.0` and `1e0` are integers), or `items` not an array.
 * Never throws; text that is not a string is `invalid`.
 */
function digestParse(text) {
  const none = { items: [], invalid: [], skipped: 0 };
  const parsed = typeof text === 'string' ? parseJson(text) : { ok: false };
  if (!parsed.ok || !isObject(parsed.value) || !Number.isInteger(parsed.value.v)) return { status: 'invalid', ...none };
  const doc = parsed.value;
  // `v + 0` turns a negative zero into 0: the corpus has one zero.
  if (doc.v !== VERSION) return { status: 'version', version: doc.v + 0, ...none };
  if (!Array.isArray(doc.items)) return { status: 'invalid', ...none };
  return { status: 'ok', ...readItems(doc.items) };
}

// ---- Blocks and the "Decided for you" list (digestBlock) --------------------------------------------------------------------------

const OPEN_FENCE_RE = /^ {0,3}(`{3,}|~{3,})(.*)$/;
const CLOSE_FENCE_RE = /^ {0,3}(`{3,}|~{3,})[ \t]*$/;
const HEADING_RE = /^\s{0,3}(?:#{1,6}\s+|\*\*)?decided for you(?:\*\*)?:?\s*$/i;
/** The tag of an item read from the numbered list. */
const SOURCE_TEXT = 'text';

/** The fences of `lines` and which lines belong to one (opening, content, closing). A fence that never closes runs to the end and is `closed: false`. O(lines). */
function fences(lines) {
  const found = [];
  const inside = new Array(lines.length).fill(false);
  let open;
  for (let i = 0; i < lines.length; i += 1) {
    const line = lines[i];
    if (!open) {
      const m = OPEN_FENCE_RE.exec(line);
      if (m && !(m[1][0] === '`' && m[2].includes('`'))) {
        open = { char: m[1][0], size: m[1].length, info: m[2].trim(), body: [] };
        inside[i] = true;
      }
      continue;
    }
    inside[i] = true;
    const close = CLOSE_FENCE_RE.exec(line);
    if (close && close[1][0] === open.char && close[1].length >= open.size) {
      found.push({ info: open.info, body: open.body.join('\n'), closed: true });
      open = undefined;
    } else {
      open.body.push(line);
    }
  }
  if (open) found.push({ info: open.info, body: open.body.join('\n'), closed: false });
  return { found, inside };
}

const isLineSeparator = (c) => c === '\u2028' || c === '\u2029';
const isSpaceChar = (c) => /\s/.test(c);

/**
 * The text of a numbered line after its marker: white space, then a text with no U+2028 or U+2029 (they count as white space, so the text
 * may start inside the run but only after the last of them). Returns the trimmed text (`''` when blank) or null when the rest is no item.
 * A linear scan: the regular expression `\s+(.+)$` backtracks quadratically on spaces followed by a separator. O(n).
 */
function itemText(rest) {
  if (!rest.length || !isSpaceChar(rest[0])) return null;
  let lastSeparator = -1;
  for (let i = rest.length - 1; i >= 0; i -= 1) {
    if (isLineSeparator(rest[i])) {
      lastSeparator = i;
      break;
    }
  }
  const start = lastSeparator < 0 ? 1 : lastSeparator + 1;
  if (start >= rest.length) return null;
  for (let i = 0; i < start; i += 1) if (!isSpaceChar(rest[i])) return null;
  return rest.slice(start).trim();
}

/** `{ n, text }` for a numbered line (`#N`, `N.`, `N)`, `N:`; N is 1 to 9 ASCII digits), else null. O(n). */
function numberedLine(line) {
  let at = 0;
  while (at < line.length && isSpaceChar(line[at])) at += 1;
  const hashed = line[at] === '#';
  if (hashed) at += 1;
  let end = at;
  while (end < line.length && line.charCodeAt(end) >= 48 && line.charCodeAt(end) <= 57) end += 1;
  const digits = end - at;
  const mark = line[end];
  let restStart = -1;
  if (digits >= 1 && digits <= 9) {
    if (mark === '.' || mark === ')' || mark === ':') restStart = end + 1;
    else if (hashed && mark !== undefined && isSpaceChar(mark)) restStart = end;
  }
  const text = restStart < 0 ? null : itemText(line.slice(restStart));
  return text === null ? null : { n: Number(line.slice(at, end)), text };
}

/** Decided items of the first "Decided for you" list outside a fence, or []. The last line of a number wins (and takes its place); a number below 1 or a blank text is skipped. O(lines). */
function decidedList(lines, inside) {
  const items = new Map();
  for (let i = 0; i < lines.length; i += 1) {
    if (inside[i] || !HEADING_RE.test(lines[i])) continue;
    for (let j = i + 1; j < lines.length && !inside[j]; j += 1) {
      const numbered = numberedLine(lines[j]);
      if (!numbered) break;
      const { n, text } = numbered;
      if (n < 1 || !text) continue;
      items.delete(key.decision(n));
      items.set(key.decision(n), { kind: 'decision', key: key.decision(n), n, text, undoable: true, source: SOURCE_TEXT });
    }
    if (items.size) break;
  }
  return [...items.values()];
}

/**
 * The corpus function `digestBlock(text)`: what one assistant reply holds, `{ items, invalid, skipped, notes, source }`.
 *  - `source` is `fence` when a `familiar-digest` block was present (it wins over the list even when it is unreadable), `text` for the numbered
 *    list (also when the heading is there and no item follows), else `none`;
 *  - `notes` has one entry per block that could not be used: `{ status: 'version', version }`, `{ status: 'invalid' }` or `{ status: 'open' }`.
 * The same key in two blocks of one reply: none of its items is kept. Never throws; a value that is not a string is an empty reply.
 */
function digestBlock(text) {
  const empty = { items: [], invalid: [], skipped: 0, notes: [], source: 'none' };
  const source = typeof text === 'string' ? text : '';
  const wantsBlock = source.includes(FENCE_TAG);
  const wantsList = source.toLowerCase().includes(HEADING_MARK);
  if (!wantsBlock && !wantsList) return empty;
  const lines = source.split(/\r\n|\n|\r/);
  const { found, inside } = fences(lines);
  const blocks = found.filter((f) => f.info === FENCE_TAG);
  if (!blocks.length) return wantsList ? { ...empty, items: decidedList(lines, inside), source: 'text' } : empty;
  const out = { ...empty, source: 'fence' };
  const read = [];
  const uses = new Map();
  for (const block of blocks) {
    if (!block.closed) {
      out.notes.push({ status: 'open' });
      continue;
    }
    const result = digestParse(block.body);
    if (result.status !== 'ok') {
      out.notes.push(result.status === 'version' ? { status: 'version', version: result.version } : { status: 'invalid' });
      continue;
    }
    for (const badItem of result.invalid) out.invalid.push(badItem);
    out.skipped += result.skipped;
    for (const item of result.items) {
      read.push(item);
      uses.set(item.key, (uses.get(item.key) || 0) + 1);
    }
  }
  for (const item of read) {
    if (uses.get(item.key) > 1) out.invalid.push({ index: -1, field: 'key', reason: 'duplicate' });
    else out.items.push(item);
  }
  return out;
}

// ---- The texts a click sends and the routing --------------------------------------------------------------------------------------

/** `{id}: {label}` for option `index` of a question, or undefined when it is not clickable (unsafe or blank label, bad id, no such option). */
function answerText(item, index) {
  if (item.kind !== 'question' || !Number.isInteger(index) || index < 0 || index >= item.options.length) return undefined;
  const option = item.options[index];
  if (!ID_RE.test(item.id) || !option.label.trim() || hasUnsafe(option.label)) return undefined;
  return `${item.id}: ${option.label}`;
}

/**
 * True when a label must go to the composer for the user to read and send, never at once: longer than REVIEW_LABEL_CHARS code units, holding a
 * line feed, an `@` mention token, an `[Image #n]` token, or starting (after white space) as a slash command or a shell line. O(length).
 */
function needsReview(label) {
  return label.length > REVIEW_LABEL_CHARS || label.includes('\n') || MENTION_RE.test(label) || COMMAND_RE.test(label);
}

/** `undo #{n}` for a decision that can be undone, else undefined. */
function undoText(item) {
  if (item.kind !== 'decision' || item.undoable === false || !Number.isSafeInteger(item.n) || item.n < 1) return undefined;
  return `undo #${item.n}`;
}

// ---- The index of a session (digestRows) ------------------------------------------------------------------------------------------

/** A trie over ids (ASCII by the id format). `match` follows a text and gives the longest id that is followed by optional blanks and a colon. */
class IdTrie {
  constructor() {
    this.root = { next: new Map(), end: false };
  }

  insert(id) {
    let node = this.root;
    for (const ch of id) {
      let child = node.next.get(ch);
      if (!child) {
        child = { next: new Map(), end: false };
        node.next.set(ch, child);
      }
      node = child;
    }
    node.end = true;
  }

  /** Forgets `id` and prunes the nodes only it used. */
  remove(id) {
    const path = [];
    let node = this.root;
    for (const ch of id) {
      const child = node.next.get(ch);
      if (!child) return;
      path.push([node, ch, child]);
      node = child;
    }
    node.end = false;
    for (let i = path.length - 1; i >= 0; i -= 1) {
      const [parent, ch, child] = path[i];
      if (child.end || child.next.size) break;
      parent.next.delete(ch);
    }
  }

  /** `{ id, after }` (`after`: the index after the colon) for the longest id that `text` starts with at `from` and a colon follows, else undefined. */
  match(text, from) {
    let node = this.root;
    let found;
    let at = from;
    while (at < text.length) {
      node = node.next.get(text[at]);
      if (!node) break;
      at += 1;
      if (node.end) {
        let k = at;
        while (k < text.length && (text.charCodeAt(k) === 32 || text.charCodeAt(k) === 9)) k += 1;
        if (text[k] === ':') found = { end: at, after: k + 1 };
      }
    }
    return found ? { id: text.slice(from, found.end), after: found.after } : undefined;
  }
}

/** The number of an undo prompt: `undo` in any case, white space, an optional `#`, digits (all of them); 0 when it is not one or the number is not a safe integer of at least 1. */
function undoNumber(text, from) {
  if (text.length - from < 6 || text.slice(from, from + 4).toLowerCase() !== 'undo') return 0;
  let at = from + 4;
  if (!isSpace(text.charCodeAt(at))) return 0;
  while (at < text.length && isSpace(text.charCodeAt(at))) at += 1;
  if (text[at] === '#') at += 1;
  const start = at;
  while (at < text.length && isDigit(text.charCodeAt(at))) at += 1;
  if (at === start) return 0;
  const n = Number(text.slice(start, at));
  return Number.isSafeInteger(n) && n >= 1 ? n : 0;
}

function skipBlanks(text) {
  let at = 0;
  while (at < text.length && isSpace(text.charCodeAt(at))) at += 1;
  return at;
}

/** One version of one item: what one reply wrote and what became of it. States: open, answered, elsewhere, undone, superseded. */
class Revision {
  constructor(item, msg) {
    this.item = item;
    this.msg = msg;
    this.superseded = false;
    this.answer = undefined;
  }

  get state() {
    if (this.answer) return this.item.kind === 'decision' ? 'undone' : this.answer.own ? 'answered' : 'elsewhere';
    return this.superseded ? 'superseded' : 'open';
  }
}

class DigestIndex {
  constructor() {
    this.messages = [];
    this.latest = new Map();
    this.open = new Set();
    /** key -> the revision that a send made for an older one was refused as an answer to. */
    this.stale = new Map();
    this.ids = new IdTrie();
  }

  /** Adds a reply `{ id, text }`: its items become the latest revisions of their keys; one that is still open is superseded, one that was answered stays answered. */
  addAssistant({ id, text }) {
    const parsed = digestBlock(text);
    if (!parsed.items.length) return;
    const message = { revs: [] };
    for (const item of parsed.items) {
      const rev = new Revision(item, id);
      const before = this.latest.get(item.key);
      if (before) {
        if (!before.answer) before.superseded = true;
        this.open.delete(before);
      }
      this.latest.set(item.key, rev);
      this.open.add(rev);
      if (item.kind === 'question') this.ids.insert(item.id);
      message.revs.push(rev);
    }
    this.messages.push(message);
  }

  /** `{ rev, shown }` for the open latest revision that `text` would answer, or undefined. A question is answered by `{id}:` at the start, a decision by `undo #{n}`. */
  match(text) {
    if (!this.open.size || typeof text !== 'string') return undefined;
    const from = skipBlanks(text);
    const hit = this.ids.match(text, from);
    const question = hit ? this.latest.get(`q:${hit.id}`) : undefined;
    if (question && !question.answer && !question.superseded) return { rev: question, shown: text.slice(hit.after).replace(/^[ \t]+/, '') };
    const n = undoNumber(text, from);
    const decision = n ? this.latest.get(`d:${n}`) : undefined;
    if (decision && !decision.answer && !decision.superseded) return { rev: decision, shown: text.slice(from) };
    return undefined;
  }

  /**
   * A user prompt `{ id, text, own }`. `sentMsg(key)` gives, for an item this client sent an answer for that is still on its way, the reply whose
   * revision the user clicked. A prompt written for another reply than the latest open revision does not answer it: that revision is marked stale.
   * Returns the revision answered, or undefined.
   */
  addUser({ id, text, own, sentMsg }) {
    const found = this.match(text);
    if (!found) return undefined;
    const { rev, shown } = found;
    const sent = sentMsg(rev.item.key);
    if (sent !== undefined && sent !== rev.msg) {
      this.stale.set(rev.item.key, rev);
      return undefined;
    }
    rev.answer = { msg: id, own: own === true, text: shown };
    this.open.delete(rev);
    if (rev.item.kind === 'question') this.ids.remove(rev.item.id);
    return rev;
  }

  counts(seen) {
    let waiting = 0;
    let decided = 0;
    for (const rev of this.open) {
      if (rev.item.kind === 'question') waiting += 1;
      else if (!seen(rev.item.key, rev.msg)) decided += 1;
    }
    return { waiting, decided };
  }

  /** The row of one revision as the corpus pins it (`rev`, the id of a revision, is client-local and not part of it). */
  rowOf(rev, seen) {
    const { item } = rev;
    let state = rev.state;
    if (state === 'open' && item.kind === 'decision' && seen(item.key, rev.msg)) state = 'seen';
    const section = state === 'open' ? (item.kind === 'question' ? 'waiting' : 'decided') : 'earlier';
    const row = { key: item.key, kind: item.kind, section, state, msg: rev.msg, text: item.text };
    if (rev.answer) row.answer = rev.answer.text;
    if (state === 'open' && this.stale.get(item.key) === rev) row.stale = true;
    if (item.source) row.tag = item.source;
    if (item.kind === 'question') {
      row.safe = item.options.map((o) => o.safe);
      row.rec = item.options.map((o) => o.recommended);
      row.sends = item.options.map((_, i) => answerText(item, i) || '');
      row.draft = item.options.map((o) => needsReview(o.label));
    } else {
      row.undoText = undoText(item) || '';
    }
    return row;
  }

  /** Every row, newest reply first, the items of one reply in the order of their block. */
  rows(seen) {
    const out = [];
    for (let m = this.messages.length - 1; m >= 0; m -= 1) for (const rev of this.messages[m].revs) out.push(this.rowOf(rev, seen));
    return out;
  }
}

/**
 * The corpus function `digestRows(events)`: events in transcript order in, `{ counts: { waiting, decided }, rows }` out.
 *  - `{ role: 'assistant', id, text }` is a reply; `{ role: 'user', id, text, own }` is a prompt (`own`: this client sent it by a click);
 *  - `{ sent: { key, msg } }` records a click of this client still on its way (`msg`: the reply whose revision the user clicked); it is
 *    forgotten once a prompt for that key matched an open revision, whether it answered or was refused as stale;
 *  - `{ seen: [{ key, rev }] }` marks decisions Seen on this client (`rev`: the id of the reply, a row's `msg`).
 * Any other event is ignored, and so is one whose required strings (`id` of a reply, `key` and `msg` of `sent`, `key` and `rev` of a `seen`
 * entry) are not strings; an argument that is not an array is an empty session. Timestamps are not part of a case.
 */
function digestRows(events) {
  const index = new DigestIndex();
  const seen = new Set();
  const sent = new Map();
  for (const event of Array.isArray(events) ? events : []) {
    if (!isObject(event)) continue;
    if (Array.isArray(event.seen)) {
      for (const s of event.seen) if (isObject(s) && typeof s.key === 'string' && typeof s.rev === 'string') seen.add(`${s.key}@${s.rev}`);
    } else if (isObject(event.sent)) {
      if (typeof event.sent.key === 'string' && typeof event.sent.msg === 'string') sent.set(event.sent.key, event.sent.msg);
    } else if (event.role === 'assistant') {
      if (typeof event.id === 'string') index.addAssistant(event);
    } else if (event.role === 'user') {
      const hit = index.match(event.text);
      const rev = index.addUser({ ...event, sentMsg: (k) => sent.get(k) });
      if (hit && (rev || index.stale.get(hit.rev.item.key) === hit.rev)) sent.delete(hit.rev.item.key);
    }
  }
  const isSeen = (k, msg) => seen.has(`${k}@${msg}`);
  return { counts: index.counts(isSeen), rows: index.rows(isSeen) };
}

module.exports = { digestParse, digestBlock, digestRows, needsReview, REVIEW_LABEL_CHARS };
