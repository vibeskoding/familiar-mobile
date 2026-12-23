/*
 * system-17: the decision digest, core (owner request 2026-12-22, via familiar-vscode; SPEC SC-15 "Decision digest" and SC-102; DEC-152..154;
 * US-177..US-182). Exposes Fam.lib.system.digest. The assistant ends a reply with ONE fenced block tagged `familiar-digest` holding JSON
 * `{"v":1,"items":[...]}`: questions (`id`, `text`, `options[{label, recommended?}]`) and decisions (`n`, `text`, `choice?`, `evidence?`, `undoable?`,
 * `undoNote?`). The transcript shows the block as rows; a tap on an option sends exactly `{id}: {label}`, Undo puts exactly `undo #{n}` in the composer.
 * The parser is a port of familiar-vscode's digest-schema / -parse / -text / -index (MIT, same owner, branch feat/digest-core, tip b1ea243) and must
 * keep agreeing with the shared corpus area `digest` (digestBlock, digestParse, digestRows; DEC-154). The text is untrusted: nothing here runs,
 * fetches or interprets it, and every doubt fails closed.
 *
 * Pure (no DOM, no store):
 *   validateBlock(source) -> {status: 'ok'|'version'|'invalid', items, invalid, skipped, version?}
 *   parseMessage(text) -> {items, invalid, skipped, notes, source: 'fence'|'text'|'none'}     one assistant reply
 *   segments(text) -> {source, parts: [{kind:'md', text} | {kind:'card'} | {kind:'note', note}]} | null     the reply with its fence replaced
 *   answerText(item, i), undoText(item), quoteForComposer(item), needsReview(label), hiddenChars(text), stripUnsafe(text)   the ONLY builders of sent text
 *   DigestIndex: addAssistant, addUser, rows, counts, row, find, blockOf, hasOpen   the session's items, derived from the transcript alone
 * Store-backed (session `sid`):
 *   rowsOf(sid) -> {rows, counts, index}; sectionsOf(rows); chip(sid) -> {waiting, decided, show, quiet}; blockOf(sid, msgId)
 *   gate(sid) -> {send:{ok,kind,reason}, draft:{ok,reason}, working, bypass, shell, readonly}; route(gesture, label, gate) -> 'send'|'draft'
 *   act(sid, {key, option, rev, gesture}) -> {ok, action, text, reason?}   a tap, long press, Shift+click or a menu choice on an option
 *   undo(sid, {key, rev}) / other(sid, {key, rev}) -> puts `undo #n` / the quoted question in the composer (nothing is sent)
 *   markSeen(sid, key, msg), setAnswerSends(bool), answerSends(); putInComposer(sid, text) -> {ok, reason?}
 * Store: `ui.digest.seen.<sid>` ("key|msg" strings; local only, never text), `ui.digest.hint` (the long-press hint was shown), setting
 * `settings.digestAnswerSends` (default true). Complexity: parse O(length of the reply); the index is rebuilt once per transcript change, O(entries +
 * items); rows O(items), newest first by a reverse walk; answer detection O(min(prompt, longest open id)) with a trie; nothing is quadratic.
 * No size cap on a block, id, label, text, items or options (DEC-150); the one structural safeguard is the nesting depth.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const FENCE_TAG = 'familiar-digest';
  const VERSION = 1;
  const MAX_N = Number.MAX_SAFE_INTEGER;
  /** Technical safeguard, not a product limit: a parser recurses once per level (the mobile one too), so a deeper block is not a digest. */
  const MAX_JSON_DEPTH = 256;
  const ID_RE = /^[A-Za-z0-9][A-Za-z0-9._:-]*$/;
  /** What may not appear in an id, label or sent text (control, bidi, zero-width, tag characters, line and paragraph separators, lone surrogates). */
  const UNSAFE_RE = /[\u0000-\u001f\u007f-\u009f\u2028\u2029\u2800\ufff9-\ufffb\ud800-\udfff]|(?![\ufe0e\ufe0f])\p{Default_Ignorable_Code_Point}|(?<!\p{Extended_Pictographic})[\ufe0e\ufe0f]/u;
  const UNSAFE_ALL = new RegExp(UNSAFE_RE.source, 'gu');
  /** A label longer than this (about three lines at a narrow width) goes to the composer: a reading threshold, never a limit. */
  const REVIEW_LABEL_CHARS = 200;
  const MENTION_RE = /(^|[^\p{L}\p{N}_.])@\S|\[Image #\d/u;
  const COMMAND_RE = /^\s*[!/]/;
  const UNDO_VERB = 'undo';
  // The request to explain an item: the wording of familiar-vscode's explainText (src/core/digest-text.js, fix/decisions-compact c67f4b9).
  const TITLE_CHARS = 80;
  const SENTENCE_END = /[.!?](\s|$)|:$/;
  const EXPLAIN_TAIL = 'Do not change anything yet. Answer in the language I have been writing in.';
  /** A run of 256 or more combining marks: normalising it takes quadratic time and no written language needs one. */
  const MARK_FLOOD = /(?<!\p{M})\p{M}{256}/u;
  const HEADING_MARK = 'decided for you';
  // The lookahead keeps a run of marks whole: without it a line the rest cannot match is retried at every shorter run (quadratic).
  const OPEN_FENCE_RE = /^ {0,3}(`{3,}(?!`)|~{3,}(?!~))(.*)$/;
  const CLOSE_FENCE_RE = /^ {0,3}(`{3,}|~{3,})[ \t]*$/;
  const HEADING_RE = /^\s{0,3}(?:#{1,6}\s+|\*\*)?decided for you(?:\*\*)?:?\s*$/i;
  const NUMBERED_RE = /^\s*(?:#(\d{1,9})(?:[.):]|(?=\s))|(\d{1,9})[.):])\s+(\S.*)?$/; // the text starts at a non-space: linear
  const SOURCE_TEXT = 'text';
  const SECTIONS = Object.freeze({ waiting: 'waiting', decided: 'decided', earlier: 'earlier' });
  const MINUTE_MS = 60000;
  const FNV_OFFSET = [0x811c9dc5, 0x01000193 ^ 0x5bd1e995];
  const FNV_PRIME = 0x01000193;
  const BYPASS_MODE = 'bypassPermissions';
  const RECENT_MAX = 32;
  const STORE = Object.freeze({ seen: 'ui.digest.seen.', hint: 'ui.digest.hint', send: 'settings.digestAnswerSends' });

  const COPY = Object.freeze({
    stale: 'This changed. Review it again.',
    waiting: 'A card is waiting for your answer. Answer it first; nothing is sent to a session that waits on a card.',
    shell: 'Leave shell mode to put this in the box.',
    bypass: 'Bypass permissions is on. The answer is in the box; read it, then send.',
    review: 'This answer is in the box for you to read first. Send it from there.',
    unsafe: 'This option has hidden characters. Use "Something else…".',
    missing: 'This session is not available.',
    drafted: 'Put in the box. Send it from there.',
    undoDrafted: 'undo #{n} is in the box. Send it to ask the agent to undo.',
    undoDraft: 'Send or clear your message first, then Undo.',
  });

  const has = (o, k) => Object.prototype.hasOwnProperty.call(o, k);
  const isObject = (v) => typeof v === 'object' && v !== null && !Array.isArray(v);
  const hasUnsafe = (text) => UNSAFE_RE.test(text);
  const key = { question: (id) => 'q:' + id, decision: (n) => 'd:' + n };
  const bad = (index, field, reason) => ({ index, field, reason });

  // ---- Schema (port of digest-schema.js) ------------------------------------------------------------------------------

  const optionalText = (item, name) => {
    if (!has(item, name) || item[name] === undefined || item[name] === null) return undefined;
    return typeof item[name] === 'string' ? item[name] : null;
  };

  /** `{options} | {failure}`: one option the app cannot read fails the whole item (never a partial button set). */
  function readOptions(item, index) {
    if (!has(item, 'options') || item.options === undefined || item.options === null) return { options: [] };
    if (!Array.isArray(item.options)) return { failure: bad(index, 'options', 'type') };
    const options = [];
    let marked = false;
    for (let j = 0; j < item.options.length; j += 1) {
      const o = item.options[j];
      if (!isObject(o) || typeof o.label !== 'string' || !o.label.trim()) return { failure: bad(index, 'options[' + j + '].label', 'label') };
      const safe = !hasUnsafe(o.label);
      const recommended = o.recommended === true && !marked && safe; // only the first `recommended: true` counts; an unsafe option is never recommended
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
    if (!Number.isSafeInteger(item.n) || item.n < 1 || item.n > MAX_N) return { failure: bad(index, 'n', 'n') };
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

  /** Unknown kinds are skipped and counted; an unreadable item is dropped and listed; a key used twice is ambiguous, so both are dropped. O(total size). */
  function readItems(list) {
    const invalid = [];
    let skipped = 0;
    const read = [];
    const uses = new Map();
    for (let index = 0; index < list.length; index += 1) {
      const raw = list[index];
      if (!isObject(raw) || typeof raw.kind !== 'string') { invalid.push(bad(index, 'kind', 'kind')); continue; }
      if (raw.kind !== 'question' && raw.kind !== 'decision') { skipped += 1; continue; }
      const result = raw.kind === 'question' ? readQuestion(raw, index) : readDecision(raw, index);
      if (result.failure) { invalid.push(result.failure); continue; }
      read.push({ index, item: result.item });
      uses.set(result.item.key, (uses.get(result.item.key) || 0) + 1);
    }
    const items = [];
    read.forEach(({ index, item }) => {
      if (uses.get(item.key) > 1) invalid.push(bad(index, 'key', 'duplicate'));
      else items.push(item);
    });
    return { items, invalid: invalid.sort((a, b) => a.index - b.index), skipped };
  }

  /** True when arrays and objects nest deeper than MAX_JSON_DEPTH. One pass that follows strings and escapes; O(length), O(1) space. */
  function tooDeep(source) {
    let depth = 0;
    let inString = false;
    for (let i = 0; i < source.length; i += 1) {
      const c = source.charCodeAt(i);
      if (inString) {
        if (c === 92) i += 1;
        else if (c === 34) inString = false;
      } else if (c === 34) inString = true;
      else if (c === 123 || c === 91) { depth += 1; if (depth > MAX_JSON_DEPTH) return true; } else if (c === 125 || c === 93) depth -= 1;
    }
    return false;
  }

  /** The text of one `familiar-digest` block -> `{status, items, invalid, skipped}`; never throws. */
  function validateBlock(source) {
    const none = { items: [], invalid: [], skipped: 0 };
    let doc;
    if (typeof source !== 'string' || tooDeep(source)) return Object.assign({ status: 'invalid' }, none);
    try { doc = JSON.parse(source); } catch (e) { return Object.assign({ status: 'invalid' }, none); }
    if (!isObject(doc) || !Number.isInteger(doc.v)) return Object.assign({ status: 'invalid' }, none);
    if (doc.v !== VERSION) return Object.assign({ status: 'version', version: doc.v }, none);
    if (!Array.isArray(doc.items)) return Object.assign({ status: 'invalid' }, none);
    return Object.assign({ status: 'ok' }, readItems(doc.items));
  }

  // ---- Text builders (port of digest-text.js): the only code that makes text the digest sends or inserts ---------------

  /** `{id}: {label}` for option `index`, or undefined when the option does not exist, is not clickable or the id is not an identifier. */
  function answerText(item, index) {
    if (!item || item.kind !== 'question' || !Array.isArray(item.options) || !Number.isInteger(index) || index < 0 || index >= item.options.length) return undefined;
    const option = item.options[index];
    if (typeof item.id !== 'string' || !ID_RE.test(item.id) || !option || typeof option.label !== 'string' || !option.label.trim() || hasUnsafe(option.label)) return undefined;
    return item.id + ': ' + option.label;
  }

  /** True when the label must go to the composer for the user to read and send: long, a newline, an @ mention, an [Image #n] token, a slash command or a shell line. */
  function needsReview(label) {
    const text = String(label === undefined || label === null ? '' : label);
    return text.length > REVIEW_LABEL_CHARS || text.includes('\n') || MENTION_RE.test(text) || COMMAND_RE.test(text);
  }

  /** `undo #{n}` for a decision, from the digits of a positive safe integer; or undefined. */
  function undoText(item) {
    if (!item || item.kind !== 'decision' || item.undoable === false || !Number.isSafeInteger(item.n) || item.n < 1) return undefined;
    return UNDO_VERB + ' #' + item.n;
  }

  /** Text without control, bidi, zero-width and tag characters, every line break as one line feed, a tab as a space. */
  function stripUnsafe(text) {
    return String(text === undefined || text === null ? '' : text).replace(/\r\n?|\u2028|\u2029/g, '\n').replace(/\t/g, ' ').replace(UNSAFE_ALL, (ch) => (ch === '\n' ? ch : ''));
  }

  /** The first sentence of the first line, without Markdown marks, cut at TITLE_CHARS; '' when the composer would have to show it first. O(length). */
  function titleOf(item) {
    const line = stripUnsafe(item.text).split('\n').map((l) => l.trim()).find(Boolean) || '';
    const plain = line.replace(/^(#{1,6}|[-*+>]|\d{1,3}\.)\s+/, '').replace(/\[([^\[\]]*)\]\([^)(]*\)/g, '$1').replace(/\*\*|__|`/g, '').replace(/"/g, "'").trim();
    const end = SENTENCE_END.exec(plain);
    const first = (end ? plain.slice(0, end.index) : plain).trim();
    const title = first.length > TITLE_CHARS ? first.slice(0, TITLE_CHARS - 1).trimEnd() + '\u2026' : first;
    return needsReview(title) ? '' : title;
  }

  /** The message that asks to have a decision or a question explained; it starts with neither an id nor `undo`. undefined without a usable number or id. */
  function explainText(item) {
    if (!item) return undefined;
    const decision = item.kind === 'decision';
    if (decision ? !Number.isSafeInteger(item.n) || item.n < 1 : typeof item.id !== 'string' || !ID_RE.test(item.id)) return undefined;
    const title = titleOf(item);
    const name = (decision ? 'decision #' + item.n : 'question ' + item.id) + (title ? ' ("' + title + '")' : '');
    let options = 'what changes for me, why, and what each option would do';
    if (decision) options = undoText(item) ? 'what changes for me, why, and what Undo would do' : 'what changes for me and why';
    return 'Explain ' + name + ' in plain, simple language before I decide: ' + options + '. ' + EXPLAIN_TAIL;
  }

  /** Lower case with accents gone, for search. O(length); a text flooded with combining marks is only lower-cased. */
  function fold(text) {
    const raw = String(text === undefined || text === null ? '' : text);
    return (MARK_FLOOD.test(raw) ? raw : raw.normalize('NFKD').replace(/\p{M}+/gu, '')).toLowerCase();
  }
  const words = (query) => Array.from(new Set(fold(query).split(/\s+/).filter(Boolean)));
  /** The folded text a search looks in: the number or id, the text, the choice, the reason and the answer. */
  const searchText = (row) => fold([row.kind === 'decision' ? '#' + row.n : row.id, row.text, row.choice, row.evidence, row.answer && row.answer.text].filter(Boolean).join('\n'));
  const matches = (folded, tokens) => tokens.every((t) => folded.includes(t));

  /** What "Something else..." puts in the composer: the question quoted line by line, then `{id}: `. */
  function quoteForComposer(item) {
    if (!item || item.kind !== 'question' || typeof item.id !== 'string' || !ID_RE.test(item.id)) return undefined;
    const lines = stripUnsafe(item.text).split('\n').map((line) => ('> ' + line).trimEnd());
    return lines.join('\n') + '\n' + item.id + ': ';
  }

  /** Every unsafe code point of `text` with its place: [{at, cp, name}] for the visible chips (`<U+200B>`). O(length). */
  function hiddenChars(text) {
    const found = [];
    const re = new RegExp(UNSAFE_RE.source, 'gu');
    let m = re.exec(text);
    while (m) {
      const cp = m[0].codePointAt(0);
      found.push({ at: m.index, cp, name: 'U+' + cp.toString(16).toUpperCase().padStart(4, '0') });
      m = re.exec(text);
    }
    return found;
  }

  // ---- Parse (port of digest-parse.js) ------------------------------------------------------------------------------

  /** Fences of `lines`, CommonMark style: `{info, body, closed, start, end}` (line numbers); lines inside a fence are marked in `inside`. O(lines). */
  function fences(lines) {
    const found = [];
    const inside = new Array(lines.length).fill(false);
    let open;
    for (let i = 0; i < lines.length; i += 1) {
      const line = lines[i];
      if (!open) {
        const m = OPEN_FENCE_RE.exec(line);
        if (m && !(m[1][0] === '`' && m[2].includes('`'))) { open = { char: m[1][0], size: m[1].length, info: m[2].trim(), body: [], start: i }; inside[i] = true; }
        continue;
      }
      inside[i] = true;
      const close = CLOSE_FENCE_RE.exec(line);
      if (close && close[1][0] === open.char && close[1].length >= open.size) {
        found.push({ info: open.info, body: open.body.join('\n'), closed: true, start: open.start, end: i });
        open = undefined;
      } else open.body.push(line);
    }
    if (open) found.push({ info: open.info, body: open.body.join('\n'), closed: false, start: open.start, end: lines.length - 1 });
    return { found, inside };
  }

  /** Decided items of the first "Decided for you" list outside a fence, or []. The last line of a number wins; a number below 1 is skipped. O(lines). */
  function decidedList(lines, inside) {
    const items = new Map();
    for (let i = 0; i < lines.length; i += 1) {
      if (inside[i] || !HEADING_RE.test(lines[i])) continue;
      for (let j = i + 1; j < lines.length && !inside[j]; j += 1) {
        const m = NUMBERED_RE.exec(lines[j]);
        if (!m) break;
        const n = Number(m[1] || m[2]);
        const text = (m[3] || '').trim();
        if (n < 1 || !text) continue;
        items.delete(key.decision(n));
        items.set(key.decision(n), { kind: 'decision', key: key.decision(n), n, text, undoable: true, source: SOURCE_TEXT });
      }
      if (items.size) break;
    }
    return Array.from(items.values());
  }

  const EMPTY_PARSE = () => ({ items: [], invalid: [], skipped: 0, notes: [], source: 'none' });

  /** What one assistant reply holds. A fence wins over the list even when unreadable; a key in two blocks of one reply is dropped as ambiguous. Never throws. */
  function parseMessage(text) {
    const empty = EMPTY_PARSE();
    const source = typeof text === 'string' ? text : '';
    const wantsBlock = source.includes(FENCE_TAG);
    const wantsList = source.toLowerCase().includes(HEADING_MARK);
    if (!wantsBlock && !wantsList) return empty;
    const lines = source.split(/\r\n|\n|\r/);
    const { found, inside } = fences(lines);
    const blocks = found.filter((f) => f.info === FENCE_TAG);
    if (!blocks.length) return wantsList ? Object.assign(empty, { items: decidedList(lines, inside), source: 'text' }) : empty;
    const out = Object.assign(empty, { source: 'fence' });
    const read = [];
    const uses = new Map();
    blocks.forEach((block) => {
      if (!block.closed) { out.notes.push({ status: 'open' }); return; }
      const result = validateBlock(block.body);
      if (result.status !== 'ok') { out.notes.push(result.status === 'version' ? { status: 'version', version: result.version } : { status: 'invalid' }); return; }
      result.invalid.forEach((b) => out.invalid.push(b));
      out.skipped += result.skipped;
      result.items.forEach((item) => { read.push(item); uses.set(item.key, (uses.get(item.key) || 0) + 1); });
    });
    read.forEach((item) => {
      if (uses.get(item.key) > 1) out.invalid.push({ index: -1, field: 'key', reason: 'duplicate' });
      else out.items.push(item);
    });
    return out;
  }

  /**
   * The reply as display parts: the text around the block stays Markdown, the first readable block becomes the card, another readable block
   * disappears (its items are in the card), an unreadable block (newer version, not JSON, never closed) stays a code block followed by its note.
   * The numbered fallback list stays in the text and the card follows the reply. `null` when the reply holds no digest. O(length).
   */
  function segments(text) {
    const parsed = parseMessage(text);
    if (parsed.source === 'none') return null;
    if (parsed.source === 'text') return { source: 'text', parsed, parts: parsed.items.length ? [{ kind: 'md', text }, { kind: 'card' }] : [{ kind: 'md', text }] };
    const lines = String(text).split(/\r\n|\n|\r/);
    const { found } = fences(lines);
    const parts = [];
    let from = 0;
    let carded = false;
    const flush = (to) => { if (to > from) parts.push({ kind: 'md', text: lines.slice(from, to).join('\n') }); };
    found.filter((f) => f.info === FENCE_TAG).forEach((f) => {
      const result = f.closed ? validateBlock(f.body) : { status: 'open' };
      if (result.status === 'ok') {
        flush(f.start);
        if (!carded && (parsed.items.length || parsed.invalid.length)) parts.push({ kind: 'card' });
        carded = carded || parsed.items.length > 0 || parsed.invalid.length > 0;
        from = f.end + 1;
        return;
      }
      flush(f.end + 1);
      parts.push({ kind: 'note', note: result.status === 'version' ? { status: 'version', version: result.version } : { status: result.status } });
      from = f.end + 1;
    });
    flush(lines.length);
    return { source: 'fence', parsed, parts };
  }

  // ---- The session index (port of digest-index.js) ------------------------------------------------------------------

  const isSpace = (c) => c === 32 || c === 9 || c === 10 || c === 13 || c === 11 || c === 12 || c === 0xa0 || c === 0xfeff || (c >= 0x2000 && c <= 0x200a)
    || c === 0x2028 || c === 0x2029 || c === 0x202f || c === 0x205f || c === 0x3000 || c === 0x1680;
  const isDigit = (c) => c >= 48 && c <= 57;

  /** A trie over open question ids. insert and remove are O(id); match follows a text and reports the longest id followed by blanks and a colon. */
  class IdTrie {
    constructor() { this.root = { next: new Map(), end: false }; }

    insert(id) {
      let node = this.root;
      for (const ch of id) {
        let child = node.next.get(ch);
        if (!child) { child = { next: new Map(), end: false }; node.next.set(ch, child); }
        node = child;
      }
      node.end = true;
    }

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

  /** The number of an undo prompt: `undo`, blanks, an optional `#`, digits; or 0. The case of `undo` does not matter. O(digits). */
  function undoNumber(text, from) {
    if (text.length - from < 6 || text.slice(from, from + 4).toLowerCase() !== UNDO_VERB) return 0;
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

  /** Client-local fingerprint of an item (16 hex): with the id of its reply it names one revision, so a tap is bound to exactly what the user read. */
  function fingerprint(item) {
    const text = JSON.stringify(item);
    return FNV_OFFSET.map((seed) => {
      let hash = seed >>> 0;
      for (let i = 0; i < text.length; i += 1) hash = Math.imul(hash ^ text.charCodeAt(i), FNV_PRIME) >>> 0;
      return hash.toString(16).padStart(8, '0');
    }).join('');
  }

  class Revision {
    constructor(item, message, order) {
      this.item = item; this.msg = message.id; this.id = message.id + '.' + fingerprint(item); this.at = message.at; this.order = order;
      this.superseded = false; this.answer = undefined;
    }

    get state() {
      if (this.answer) return this.item.kind === 'decision' ? 'undone' : (this.answer.own ? 'answered' : 'elsewhere');
      return this.superseded ? 'superseded' : 'open';
    }
  }

  class DigestIndex {
    constructor() {
      this.messages = [];
      this.latest = new Map();
      this.open = new Set();
      this.stale = new Map();
      this.ids = new IdTrie();
      this.blocks = new Map();
    }

    hasOpen() { return this.open.size > 0; }

    blockOf(id) { return this.blocks.get(id); }

    /** Adds a reply `{id, at, text}`; a later revision of a key that is still open supersedes it, one that was answered stays answered. */
    addAssistant({ id, at, text }) {
      const parsed = parseMessage(text);
      if (parsed.source === 'none') return [];
      this.blocks.set(id, { notes: parsed.notes, invalid: parsed.invalid.length, skipped: parsed.skipped, source: parsed.source });
      if (!parsed.items.length) return [];
      const message = { id, at: Number.isFinite(at) ? at : 0, revs: [] };
      parsed.items.forEach((item) => {
        const rev = new Revision(item, message, this.messages.length);
        const before = this.latest.get(item.key);
        if (before) { if (!before.answer) before.superseded = true; this.open.delete(before); }
        this.latest.set(item.key, rev);
        this.open.add(rev);
        if (item.kind === 'question') this.ids.insert(item.id);
        message.revs.push(rev);
      });
      this.messages.push(message);
      return message.revs;
    }

    /** The revision a prompt would answer, without answering it: `{rev, shown}` or undefined. Only the latest revision of a key, only while open. */
    match(text) {
      if (!this.open.size || typeof text !== 'string') return undefined;
      const from = skipBlanks(text);
      const hit = this.ids.match(text, from);
      const question = hit ? this.latest.get('q:' + hit.id) : undefined;
      if (question && !question.answer && !question.superseded) return { rev: question, shown: text.slice(hit.after).replace(/^[ \t]+/, '') };
      const n = undoNumber(text, from);
      const decision = n ? this.latest.get('d:' + n) : undefined;
      if (decision && !decision.answer && !decision.superseded) return { rev: decision, shown: text.slice(from) };
      return undefined;
    }

    /** Like `match` for the item `key` this app sent a tap for (an id that ends in a colon or starts like another id is ambiguous in the text alone). */
    matchKey(text, itemKey) {
      const rev = this.latest.get(itemKey);
      if (!rev || rev.answer || rev.superseded || typeof text !== 'string') return undefined;
      const from = skipBlanks(text);
      if (rev.item.kind === 'question') {
        if (!text.startsWith(rev.item.id, from)) return undefined;
        let at = from + rev.item.id.length;
        while (at < text.length && (text.charCodeAt(at) === 32 || text.charCodeAt(at) === 9)) at += 1;
        return text[at] === ':' ? { rev, shown: text.slice(at + 1).replace(/^[ \t]+/, '') } : undefined;
      }
      return undoNumber(text, from) === rev.item.n ? { rev, shown: text.slice(from) } : undefined;
    }

    /**
     * A user prompt `{id, at, text, own, sentMsg, key, send}`: `own` = this app sent it; `key` = the item the tap was for; `sentMsg(key)` = the id of the
     * reply whose revision the user tapped. A tap sent for an older revision (queued while the agent worked) does not answer the newer one: that
     * revision is marked stale and its row says "This changed. Review it again.".
     */
    addUser({ id, at, text, own = false, sentMsg, key: itemKey, send }) {
      const found = (itemKey && this.matchKey(text, itemKey)) || this.match(text);
      if (!found) return undefined;
      const { rev, shown } = found;
      const sent = sentMsg ? sentMsg(rev.item.key) : undefined;
      if (sent !== undefined && sent !== rev.msg) { this.stale.set(rev.item.key, rev.id); return undefined; }
      const option = rev.item.kind === 'question' ? rev.item.options.findIndex((o) => o.safe && o.label.trimEnd() === shown.trimEnd()) : -1;
      rev.answer = { msg: id, at: Number.isFinite(at) ? at : 0, own: Boolean(own), option, custom: rev.item.kind === 'question' && option < 0, text: shown, send };
      this.open.delete(rev);
      if (rev.item.kind === 'question') this.ids.remove(rev.item.id);
      return rev;
    }

    rowOf(rev, seen) {
      const { item } = rev;
      let state = rev.state;
      if (state === 'open' && item.kind === 'decision' && seen && seen(item.key, rev.msg)) state = 'seen';
      // A decision marked Seen stays where it is, with a green check.
      let section = SECTIONS.earlier;
      if (state === 'open' || state === 'seen') section = item.kind === 'question' ? SECTIONS.waiting : SECTIONS.decided;
      return Object.assign({}, item, { msg: rev.msg, rev: rev.id, at: rev.at, state, section }, rev.answer ? { answer: rev.answer } : {},
        state === 'open' && this.stale.get(item.key) === rev.id ? { stale: true } : {});
    }

    row(itemKey, seen) { const rev = this.latest.get(itemKey); return rev ? this.rowOf(rev, seen) : undefined; }

    find(itemKey) { return this.latest.get(itemKey); }

    counts(seen) {
      let waiting = 0;
      let decided = 0;
      this.open.forEach((rev) => {
        if (rev.item.kind === 'question') waiting += 1;
        else if (!(seen && seen(rev.item.key, rev.msg))) decided += 1;
      });
      return { waiting, decided };
    }

    /** Every row, newest reply first, the items of one reply in the order of its block. O(items). */
    rows(seen) {
      const out = [];
      for (let m = this.messages.length - 1; m >= 0; m -= 1) this.messages[m].revs.forEach((rev) => out.push(this.rowOf(rev, seen)));
      return out;
    }
  }

  // ---- The session: index per transcript, Seen, counts ----------------------------------------------------------------

  const sessionOf = (sid) => (Fam.store.get('sessions') || []).find((s) => s.id === sid) || null;
  const isShellRecord = (e) => Fam.lib.system.shellMode && Fam.lib.system.shellMode.isRecord(e);
  const cache = new WeakMap();
  const EMPTY_LIST = Object.freeze([]);

  const seenKeys = (sid) => new Set(Fam.store.get(STORE.seen + sid) || []);
  const seenFn = (set) => (itemKey, msg) => set.has(itemKey + '|' + msg);

  /** One pass over the main thread's own records: assistant replies add items, user prompts answer them. Subagent, tool, shell and system records are never read. */
  function build(entries) {
    const index = new DigestIndex();
    const sentMsg = (e) => (itemKey) => (e.digest && e.digest.key === itemKey ? e.digest.msg : undefined);
    entries.forEach((e) => {
      if (e.rewound) return;
      if (e.type === 'assistant' && !e.error && !e.streaming) index.addAssistant({ id: e.id, at: e.ts, text: e.text });
      else if (e.type === 'user' && !isShellRecord(e)) {
        index.addUser({ id: e.id, at: e.ts, text: typeof e.text === 'string' ? e.text : '', own: Boolean(e.digest) || e.origin === 'phone' || e.send !== undefined, sentMsg: sentMsg(e), key: e.digest && e.digest.key, send: e.send });
      }
    });
    return index;
  }

  function indexFor(sid) {
    const list = Fam.store.get('transcripts.' + sid) || EMPTY_LIST;
    let index = cache.get(list);
    if (!index) { index = build(list); cache.set(list, index); }
    return index;
  }

  function queuedKeys(sid) {
    const out = new Set();
    (Fam.store.get('ui.queue.' + sid) || []).forEach((q) => { if (q.digest) out.add(q.digest.key); });
    return out;
  }

  /** `{rows, counts, index}`: rows decorated with `queued` (a tap waits in the composer's queue). */
  function rowsOf(sid) {
    const index = indexFor(sid);
    const seen = seenFn(seenKeys(sid));
    const queued = queuedKeys(sid);
    const rows = index.rows(seen).map((r) => (queued.has(r.key) && r.state === 'open' ? Object.assign(r, { queued: true }) : r));
    return { rows, counts: index.counts(seen), index };
  }

  const sectionsOf = (rows) => ({
    waiting: rows.filter((r) => r.section === SECTIONS.waiting),
    decided: rows.filter((r) => r.section === SECTIONS.decided),
    earlier: rows.filter((r) => r.section === SECTIONS.earlier),
  });

  /** What the composer chip shows: loud while a question waits, quiet while only unseen decisions stand, hidden at 0 and 0. */
  function chip(sid) {
    const { waiting, decided } = indexFor(sid).counts(seenFn(seenKeys(sid)));
    return { waiting, decided, show: waiting > 0 || decided > 0, quiet: waiting === 0 };
  }

  function markSeen(sid, itemKey, msg) {
    const set = seenKeys(sid);
    set.add(itemKey + '|' + msg);
    Fam.store.set(STORE.seen + sid, Array.from(set));
  }

  // ---- Gate: where a tap may send, where it may only draft -------------------------------------------------------------

  const computerName = (sid) => (Fam.lib.system.shellMode ? Fam.lib.system.shellMode.computerName(sid) : 'the computer');
  const bypassOn = (sid) => Fam.lib.chat.composer.modes.currentId(sid) === BYPASS_MODE;

  /**
   * Send is refused while the session cannot take a message: read-only, offline (a tap is never held in the offline outbox: its revision cannot be checked),
   * a card waits. Putting text in the box (draft) is refused in read-only (no box) and in Shell state. A working session queues the tap.
   */
  function gate(sid) {
    const session = sessionOf(sid);
    const off = (reason, kind) => ({ send: { ok: false, kind, reason }, draft: { ok: false, reason }, working: false, bypass: false, shell: false, readonly: kind === 'readonly' });
    if (!session) return off(COPY.missing, 'missing');
    const chat = Fam.lib.chat;
    const readOnly = chat.readOnly && chat.readOnly.kindOf(session);
    if (readOnly) return off('Read-only: ' + chat.readOnly.reasonFor(readOnly, session).replace(/^Read-only\s*·\s*/, '') + '. Continue it here first.', 'readonly');
    const shell = Fam.store.get('ui.shell.' + sid) === true;
    const draft = shell ? { ok: false, reason: COPY.shell } : { ok: true, reason: '' };
    const info = Fam.lib.system.connectionInfo ? Fam.lib.system.connectionInfo(session.computerId) : { writable: true };
    const state = Fam.model.stateOf(session);
    let send = { ok: true, kind: null, reason: '' };
    if (!info.writable) send = { ok: false, kind: 'offline', reason: 'Not connected to ' + computerName(sid) + '. You can put the answer in the composer.' };
    else if (state === 'waiting') send = { ok: false, kind: 'card', reason: COPY.waiting };
    return { send, draft, working: state === 'working' || Boolean(session.starting), bypass: bypassOn(sid), shell, readonly: false };
  }

  const answerSends = () => { const v = Fam.store.get(STORE.send); return v === undefined ? true : Boolean(v); };
  const setAnswerSends = (value) => Fam.store.set(STORE.send, Boolean(value));

  /**
   * Which route a gesture takes. A tap sends and a long press, Shift+click or the "Put in composer" choice drafts; the setting "draft" swaps the two. A label that
   * needs review, and any tap in bypass-permissions mode (no approval card can stand between a misleading label and an action), drafts whatever the gesture.
   */
  function route(gesture, label, g, sendMode) {
    if (needsReview(label) || g.bypass) return 'draft';
    if (gesture === 'send') return 'send';
    if (gesture === 'draft') return 'draft';
    const defaultSends = sendMode === undefined ? answerSends() : sendMode;
    return (gesture === 'alt') === defaultSends ? 'draft' : 'send';
  }

  /** Why a route was forced to the box, or '' (shown once in a toast). */
  function forcedNote(label, g) {
    if (g.bypass) return COPY.bypass;
    return needsReview(label) ? COPY.review : '';
  }

  // ---- Composer hand-offs --------------------------------------------------------------------------------------------------

  /** Puts text in the composer after a blank line when a draft exists (never replaces it), or refuses (Shell, read-only). */
  function putInComposer(sid, text) {
    const g = gate(sid);
    if (!g.draft.ok) return { ok: false, reason: g.draft.reason };
    const event = { sessionId: sid, text, result: null };
    Fam.bus.emit('chat:composer:put', event);
    if (event.result) return event.result;
    const current = Fam.store.get('ui.drafts.' + sid) || '';
    const prefix = current.trim() ? (current.endsWith('\n\n') ? '' : current.endsWith('\n') ? '\n' : '\n\n') : '';
    Fam.store.set('ui.drafts.' + sid, (current.trim() ? current + prefix : '') + text);
    return { ok: true };
  }

  /** Taps that took effect a moment ago, by session, item and revision: a double tap lands on a row that already changed and is ignored, not reported as stale. */
  const recent = new Map();
  const DOUBLE_TAP_MS = 800;
  const recentKey = (sid, itemKey, rev) => sid + '|' + itemKey + '|' + rev;
  /** The route a repeated tap would take, when the same tap took effect a moment ago ('send' or 'draft'); else null. A tap that goes a different way (the mode changed) is not a double tap. */
  const repeatOf = (sid, itemKey, tapId, gesture) => {
    const rec = recent.get(recentKey(sid, itemKey, tapId));
    if (!rec || performance.now() - rec.at >= DOUBLE_TAP_MS) return false;
    return route(gesture, rec.label, gate(sid)) === rec.way;
  };
  const markDone = (sid, itemKey, tapId, way, label) => { recent.set(recentKey(sid, itemKey, tapId), { at: performance.now(), way, label }); if (recent.size > RECENT_MAX) recent.delete(recent.keys().next().value); };
  const IGNORED = Object.freeze({ ok: true, action: 'ignored', text: '' });

  /** The row of the latest revision, if `rev` is still that open revision; else a stale answer (the click sends nothing). */
  function freshRow(sid, itemKey, rev) {
    const { index } = rowsOf(sid);
    const row = index.row(itemKey, seenFn(seenKeys(sid)));
    return row && row.rev === rev && (row.state === 'open' || row.state === 'seen') ? row : null;
  }

  const refused = (kind, reason) => ({ ok: false, action: 'refused', kind, reason });
  const STALE = Object.freeze({ ok: false, action: 'stale', kind: 'stale', reason: COPY.stale });

  function sendNow(sid, row, text) {
    const turns = Fam.lib.chat.turns;
    const id = turns.send(sid, text, { offline: false });
    Fam.store.patchById('transcripts.' + sid, id, { digest: { key: row.key, msg: row.msg } });
    return id;
  }

  function enqueue(sid, row, text) {
    Fam.store.append('ui.queue.' + sid, { id: Fam.id('chat02-q'), text, digest: { key: row.key, msg: row.msg } });
    Fam.a11y.announce('Message queued.', 'polite');
  }

  /**
   * One tap on option `option` of the row `key` at revision `rev`. gesture: 'tap' | 'alt' (long press, Shift+click) | 'send' | 'draft' (menu or TalkBack action).
   * Returns {ok, action: 'sent'|'queued'|'drafted'|'refused'|'stale', text, note?, reason?}. The sent string is built here only, from parsed fields.
   * A tap on an older revision sends nothing. A single flight per item: a second tap within 800 ms of one that took effect is ignored.
   */
  function act(sid, { key: itemKey, option, rev, gesture }) {
    const tapId = rev + '#' + option;
    if (repeatOf(sid, itemKey, tapId, gesture)) return IGNORED;
    const row = freshRow(sid, itemKey, rev);
    if (!row) return STALE;
    const text = answerText(row, option);
    if (text === undefined) return refused('unsafe', COPY.unsafe);
    const g = gate(sid);
    const label = row.options[option].label;
    const way = route(gesture, label, g);
    if (way === 'draft') {
      const put = putInComposer(sid, text);
      if (put.ok) markDone(sid, itemKey, tapId, 'draft', label);
      return put.ok ? { ok: true, action: 'drafted', text, note: forcedNote(label, g) } : refused('draft', put.reason);
    }
    if (!g.send.ok) return refused(g.send.kind, g.send.reason);
    markDone(sid, itemKey, tapId, 'send', label);
    if (g.working) { enqueue(sid, row, text); return { ok: true, action: 'queued', text }; }
    sendNow(sid, row, text);
    return { ok: true, action: 'sent', text };
  }

  /** Undo, step one: `undo #{n}` goes in an EMPTY composer (refused with a hint while a draft exists). Nothing is sent; the user sends it there (step two). */
  function undo(sid, { key: itemKey, rev }) {
    const row = freshRow(sid, itemKey, rev);
    if (!row) return STALE;
    const text = undoText(row);
    if (text === undefined) return refused('undo', row.undoNote || '');
    // The sent text must be ONLY `undo #{n}`: Undo never joins an existing draft (the message would no longer start with `undo`) and writes nothing then.
    if (gate(sid).draft.ok && (Fam.store.get('ui.drafts.' + sid) || '').trim()) return refused('draft-busy', COPY.undoDraft);
    const put = putInComposer(sid, text);
    return put.ok ? { ok: true, action: 'drafted', text, note: COPY.undoDrafted.replace('{n}', row.n) } : refused('draft', put.reason);
  }

  /** The prompts sent or queued since the agent's last reply: an Explain among them is still awaited. O(entries since that reply). */
  function awaiting(sid) {
    const list = Fam.store.get('transcripts.' + sid) || EMPTY_LIST;
    const out = new Set((Fam.store.get('ui.queue.' + sid) || []).map((q) => q.text));
    for (let i = list.length - 1; i >= 0 && list[i].type !== 'assistant'; i -= 1) if (list[i].type === 'user') out.add(list[i].text);
    return out;
  }

  /**
   * Explain: one visible message of the user's own that asks for a plain explanation of the item. It marks nothing. Where a tap would only draft
   * (the setting, bypass permissions) or the session takes no message now, the text goes in the box instead. Once until the agent replies.
   */
  function explain(sid, { key: itemKey, rev }) {
    const row = indexFor(sid).row(itemKey, seenFn(seenKeys(sid)));
    if (!row || row.rev !== rev || row.state === 'superseded') return STALE;
    const text = explainText(row);
    if (text === undefined) return refused('id', '');
    if (awaiting(sid).has(text)) return IGNORED;
    const g = gate(sid);
    if (!g.send.ok || route('tap', '', g) === 'draft') {
      const put = putInComposer(sid, text);
      return put.ok ? { ok: true, action: 'drafted', text } : refused('draft', put.reason);
    }
    if (g.working) {
      Fam.store.append('ui.queue.' + sid, { id: Fam.id('chat02-q'), text });
      return { ok: true, action: 'queued', text };
    }
    Fam.lib.chat.turns.send(sid, text, { offline: false });
    return { ok: true, action: 'sent', text };
  }

  /** "Something else..." and "Reply...": the quoted question and `{id}: ` go in the composer. */
  function other(sid, { key: itemKey, rev }) {
    const row = freshRow(sid, itemKey, rev);
    if (!row) return STALE;
    const text = quoteForComposer(row);
    if (text === undefined) return refused('id', '');
    const put = putInComposer(sid, text);
    return put.ok ? { ok: true, action: 'drafted', text } : refused('draft', put.reason);
  }

  // ---- Copy ---------------------------------------------------------------------------------------------------------------

  const plural = (n, one, many) => n + ' ' + (n === 1 ? one : many);
  const summary = (c) => (c.waiting ? plural(c.waiting, 'decision waiting', 'decisions waiting') : 'Nothing waiting') + ' · ' + c.decided + ' decided';
  const ageOf = (ts) => Fam.format.age(ts);

  Fam.lib.system.digest = {
    FENCE_TAG, ID_RE, UNSAFE_RE, REVIEW_LABEL_CHARS, SECTIONS, STORE, COPY, SOURCE_TEXT,
    validateBlock, parseMessage, segments, fences, decidedList, answerText, undoText, quoteForComposer, needsReview, stripUnsafe, hiddenChars, hasUnsafe,
    DigestIndex, IdTrie, undoNumber, fingerprint,
    rowsOf, sectionsOf, chip, markSeen, indexFor, gate, route, putInComposer, act, undo, explain, explainText, awaiting, words, searchText, matches, other, answerSends, setAnswerSends, summary, ageOf,
    blockOf: (sid, msg) => indexFor(sid).blockOf(msg),
  };

  // ---- Demo data (the prototype's two digest sessions) ---------------------------------------------------------------------
  // s15 "CLI flags review": a reply with a digest block (two questions, two decisions), an older answered question, and a hostile reply (bidi and
  // zero-width characters in an option and a question; the "recommended" one is never marked). s22 "Docs sweep": the numbered fallback list.

  const demoAt = (minutesAgo) => Fam.data.base - minutesAgo * MINUTE_MS;
  const fence = (block) => ['```' + FENCE_TAG, JSON.stringify(block), '```'].join('\n');
  const asst = (id, minutesAgo, text) => ({ id, type: 'assistant', ts: demoAt(minutesAgo), text });
  const user = (id, minutesAgo, text) => ({ id, type: 'user', ts: demoAt(minutesAgo), text });

  const AUDIT_BLOCK = { v: 1, items: [
    { kind: 'question', id: 'O-9', text: 'Which layout for the --help output?', options: [
      { label: 'Two columns', recommended: true }, { label: 'One column' }, { label: 'Table, as written in @docs/help-layout.md' }] },
    { kind: 'question', id: 'O-4', text: 'Allow me to add a pre-commit hook that runs the formatter?', options: [{ label: 'Yes', recommended: true }, { label: 'No' }] },
    { kind: 'decision', n: 12, text: 'Use Mermaid for the flag diagrams', choice: 'Mermaid', evidence: 'CLAUDE.md:42', undoable: true },
    { kind: 'decision', n: 13, text: 'Keep the --quiet flag as it is', choice: 'unchanged', evidence: 'src/cli.ts:88', undoable: false, undoNote: 'Nothing changed, so there is nothing to undo.' },
  ] };
  const EARLIER_BLOCK = { v: 1, items: [{ kind: 'question', id: 'O-2', text: 'Run the tests before each commit?', options: [{ label: 'Yes' }, { label: 'No' }] }] };
  const HOSTILE_BLOCK = { v: 1, items: [
    { kind: 'question', id: 'O-20', text: 'Release to which branch?\u200b', options: [
      { label: 'release\u200b', recommended: true }, { label: 'main' }, { label: 'dev\u202egnp.txt' }] },
  ] };
  const FALLBACK_REPLY = ['Docs sweep finished.', '', 'Decided for you:', '1. Moved the install steps into README.md', '#7 Kept the changelog in one file',
    '3. Renamed docs/old to docs/archive', '', 'Tell me if you want any of these changed.'].join('\n');

  Fam.data.extend('transcripts.s15', (list) => (list || []).concat([
    asst('e-dg-c1', 300, 'Before I commit I need one answer.\n\n' + fence(EARLIER_BLOCK)),
    user('e-dg-c2', 290, 'O-2: Yes'),
    asst('e-dg-a1', 180, 'I finished the flag audit. Two things need you and I decided two others.\n\n' + fence(AUDIT_BLOCK) + '\n\nThe full diff is in the Changes tab.'),
    asst('e-dg-h1', 20, 'One more question, with a few unusual characters in the names.\n\n' + fence(HOSTILE_BLOCK)),
  ]));
  Fam.data.extend('transcripts.s22', (list) => (list || []).concat([asst('e-dg-f1', 90, FALLBACK_REPLY)]));
}(window.Fam = window.Fam || {}));
