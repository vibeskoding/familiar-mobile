/*
 * chat-01: transcript item renderers (owner b06-chat-render). Exposes Fam.lib.chat.*; call it at RENDER time.
 * Pure DOM builders (Fam.h, text nodes only; raw HTML in data is shown as text). Styles: css/lib/chat-01.css
 * (selectors `.fam-tx-*`, tokens only).
 *
 * ---------------------------------------------------------------------------------------------------------------
 * PUBLISHED API v1 (2026-12-21)
 * ---------------------------------------------------------------------------------------------------------------
 * 1. The transcript view (what SC-15 uses)
 *
 *   const view = Fam.lib.chat.createTranscript(opts);   // view.el is an <ol class="chat-list"> to put in ctx.body
 *   opts = {
 *     sessionId,                 // string, passed back in handler payloads
 *     windowSize,                // items rendered from the tail (default 80). Older items sit behind a
 *                                // "Show earlier items" button (view.loadEarlier()); keeps 2,000 entries cheap.
 *     scroller,                  // the scrolling element (ctx.body); used to keep the scroll anchor on prepend
 *     state,                     // {isOpen(key) -> bool, setOpen(key, bool)}; where expanded/collapsed rows live.
 *                                // Default: in memory. Use Fam.lib.chat.storeExpandState(Fam.store, 'ui.SC-15.expanded.'+id)
 *                                // so it survives re-render, fold and reset.
 *     splitDiff,                 // bool: side-by-side diffs (pass true at expanded/large in S); view.setSplitDiff(b)
 *     handlers: {                // all optional; sensible defaults (toast) exist
 *       openFile({path, line, sessionId, source}),   // file path tap or diff file-name tap -> SC-31 at the line
 *                                                    //   source: 'path' | 'diff' | 'tool'
 *       openImage(entry),                            // image thumbnail tap -> SC-69
 *       openChatImage({sessionId, entryId, n}),               // a sent bubble's image tile -> SC-69 (US-190)
 *       openLink(url),                               // already validated http(s)/mailto URL
 *       openSession(sessionId),                      // "Rewound" row link
 *       openLarge(entry, sessionId),                 // "Open" on a large item
 *       retry(entry),                                // "Retry" on a user message with send === 'failed'
 *       messageMenu(entry, buttonEl),                // the undo button left of a user bubble: SC-15 opens rewind/fork/edit/copy
 *       openWorkflow({sessionId, runId}),            // workflow row tap; default Fam.ui.open('SC-98', payload)
 *       openAgent({sessionId, agentId}),             // agent row tap; default emits bus 'chat:agent:open'
 *       renderCard(entry) -> Node | null,            // type 'card' entries: SC-15 delegates to chat-03
 *       announce(text),                              // default Fam.a11y.announce(text, 'polite')
 *     },
 *   };
 *   view.sync(entries)           // full list from the store (immutable entries). Keyed reconcile by entry id:
 *                                //   unchanged reference => DOM untouched; changed => that one item re-rendered;
 *                                //   appended => only new nodes created. O(n) compare, O(changed) DOM work.
 *   view.append(entries)         // convenience: sync(current.concat(entries)); O(n) reference compares, O(k) DOM work
 *   view.replace(entry)          // swap one entry (same id), e.g. streaming text growth or send state change
 *   view.loadEarlier()           // reveal the next windowSize older items (keeps scroll position)
 *   view.keys()                  // keys of the rendered items, in order (stable: entry.id, steps group: 'grp:'+firstId)
 *   view.itemEl(key)             // the <li data-key> of a rendered item or null
 *   view.scrollToKey(key)        // scrolls the item into view (honours reduced motion: instant), returns bool
 *   view.setSplitDiff(bool)
 *   view.destroy()               // clears DOM and internal maps (no timers or window listeners are created here)
 *   Newly appended assistant messages (not the first sync, not mid-stream) are announced once, politely.
 *
 * 2. The entry shapes the renderers accept (transcripts in the store; `id` must be unique and stable per session)
 *   common: {id, type, ts?}
 *   user        {text, fromComputer?: bool, (a text that is exactly `<bash-input>cmd</bash-input>`, or the two-tag output record, is a shell row: system-16) send?: 'sending'|'queued'|'sent'|'failed'|'queued-offline', sendProgress?: 0..1 (a chunked send of a very large message: "Sending 37 %" and Cancel)}
 *   assistant   {text (markdown subset), streaming?: bool, error?: bool}   // error: plain-text API error item
 *   thinking    {text}                                                        // collapsed by default
 *   tool        {tool: 'Bash'|'Edit'|'Write'|'Read'|'Grep'|'Web'|<other>,
 *                input: {command?, path?, line?, pattern?, glob?, url?, query?, oldText?, newText?, content?},
 *                status?: 'running'|'ok'|'failed', output?: string, diff?: string (unified), matches?: number,
 *                exitCode?: number}
 *   diff        {path, diff: string (unified text with @@ hunks) , added?, removed?}
 *   image       {path, alt?, src? (relative or data:image only, never remote), bytes?}
 *   system      {text, kind?: 'info'|'attached'|'stopped'|'rewound', link?: {label, sessionId}}
 *   compaction  {}                                                            // "Earlier messages were summarised"
 *   subagent    {title?, steps: number, status?, children?: entry[]}          // chip; expands when children exist
 *   unknown     {recordType}                                                  // "Unsupported item: <recordType>"
 *   large       {bytes}                                                       // "Large item (1.2 MiB)" + Open
 *   card        {cardId}                                                      // delegated to handlers.renderCard
 *   workflow    {runId}                                                       // one timeline row from Fam.lib.chat.workflows.get/headline
 *   Every run of consecutive `tool` and `subagent` entries is one timeline group: header "Read a file, ran 9 commands"
 *   ("N tool calls" and open while a call runs), rows (dot, tool name, description, result size or time, chevron; tap
 *   expands the input, 12 lines then "Show all"), agent rows (tap = openAgent), a "Collapse" row. Key `grp:<firstId>`.
 *   Also: user {attachments:[{label|name}], rewound}; any entry {rewound: true} is dimmed; subagent {tokens}.
 *   Fam.lib.chat.workingLine({turnId, elapsedMs, phase, tokens, hint, verb}) -> Node "Working… 51s" with the pulsing dot pair (b09 places it).
 *   Also accepted (the seed uses them): type 'error' {text} = assistant error item; type 'steps' {count, label} = a
 *   pre-grouped, static "N steps" row; unknown {rawType}; system {linkSessionId}; image {name, width, height};
 *   large {preview}; subagent {text}; Edit tool {output: "+4 -1"} gives the +/- counts when it carries no diff.
 *
 * 3. Building blocks (reusable by other screens, e.g. SC-24 inline diff, SC-27 plan, SC-60 output)
 *   Fam.lib.chat.renderEntry(entry, ctx) -> Node        // one item; ctx = {sessionId, handlers, state, splitDiff}
 *   Fam.lib.chat.groupSteps(entries) -> items[]         // [{key, kind:'entry', entry} | {key, kind:'steps', entries}]
 *   Fam.lib.chat.entryKey(entry) -> string
 *   Fam.lib.chat.summarize(entry) -> string             // one-line plain text (notification, search result, announce)
 *   Fam.lib.chat.renderMarkdown(text, handlers?, sessionId?) -> DocumentFragment   // safe subset, see below; paths link only with a sessionId
 *   Fam.lib.chat.parseMarkdown(text) -> AST             // pure, no DOM
 *   Fam.lib.chat.renderCode(text, {lang, bare?, maxLines?, env?, key?}) -> Node   // a reply's code block (system-09), or `bare` for tool rows
 *   Fam.lib.chat.tableView(block, env, key) -> Node     // the chat table for CSV and TSV rows: cells are plain text
 *   Fam.lib.chat.highlight(text, lang) -> [[{cls, text}]]   // pure: tokens per line; cls in kw|str|num|com|fn|var|op|''
 *   Fam.lib.chat.highlighter(text, lang) -> {text, start, take(state, to) -> {lines, next}}   // the same a piece at a time: `lines` are the
 *                                              tokens per line from `state` up to the offset `to` of its own `text`; `next` goes on from there
 *   Fam.lib.chat.renderDiff(unifiedText, {path, split, wrap = true, allowSplit, onOpenFile}) -> Node
 *   Fam.lib.chat.parseDiff(unifiedText) -> {hunks:[{header, oldStart, newStart, lines:[{kind, text, oldNo, newNo}]}], added, removed}
 *   Fam.lib.chat.makeUnifiedDiff(oldText, newText) -> string   // line diff with common prefix/suffix trimmed
 *   Fam.lib.chat.safeUrl(url) -> {ok, href, display, host, idn}  // http(s)/mailto only; IDN host shown as punycode
 *   Fam.lib.chat.storeExpandState(store, path) -> state
 *
 * 4. Markdown subset: headings, paragraphs, bold, italic, strike, inline code, fenced code (header with language or file name; system-09),
 *    ordered/unordered/task lists (nested by indent), blockquote, GitHub alerts, hr, GFM tables (chat-20), links, $ and $$ math.
 *    A fence of Mermaid, draw.io, Excalidraw, SVG, CSV, TSV or math is a Preview | Source box (system-10); every other language is source only.
 *    Never: raw HTML (shown as text), remote images (shown as `[image: alt] url` text), javascript:/data: links.
 *    A web link shows its real target: `label (https://full.url/path)`; an IDN host shows as `xn--...`; a tap asks first (system-08).
 *    A local path (inline code, plain text, code, or a link target) is a link only when it exists on the session's computer (system-08).
 *
 * Complexity: parsing and highlighting are single pass, O(length). Diff word highlight is O(line length) per
 * changed pair (common prefix/suffix). Transcript sync is O(n) comparisons, DOM work only for changed items.
 * ---------------------------------------------------------------------------------------------------------------
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  const chat = Fam.lib.chat = Fam.lib.chat || {};

  // ===== constants ===============================================================================================
  const WINDOW_SIZE = 80;               // items rendered from the tail
  const CODE_MAX_LINES = 40;            // a bare code block of a tool row is cut here (+ "Show all")
  const MAX_NESTING = 32;               // technical safeguard: each quote or list level recurses, so 10,000 `>` would overflow the stack
  const TOOL_OUTPUT_MAX_LINES = 12;     // tool input and output in a call's detail are cut here (+ "Show all")
  const INLINE_SCAN_MAX = 600;          // closing-delimiter search window (keeps inline parsing linear)
  const DIFF_PAGE_LINES = 500;          // a diff of more lines comes this many at a time
  const SUMMARY_PAGE_LINES = 500;       // a compaction summary likewise
  const MENTION_CHIPS = 200;            // a message naming more files keeps the later ones as text
  const QUOTE_BLOCKS = 500;             // a message with more quote blocks keeps the later ones as text, ">" marks and all
  const COMMAND_PREVIEW_CHARS = 80;
  const ANNOUNCE_PREVIEW_CHARS = 120;
  const ANNOUNCE_BATCH_MAX = 3;         // more new messages than this are announced as a count
  const SUMMARY_MAX_CHARS = 100;
  const UNKNOWN_TYPE_MAX_CHARS = 60;
  const TAB_SPACES = '  ';
  const SAFE_PROTOCOLS = new Set(['http:', 'https:', 'mailto:']);

  const isString = (v) => typeof v === 'string';
  const str = (v) => (v === null || v === undefined ? '' : String(v));
  const splitLines = (text) => str(text).replace(/\r\n/g, '\n').split('\n'); // a lone carriage return stays, to be shown
  const outputLines = (text) => str(text).replace(/\r\n?/g, '\n').split('\n'); // of a program: it redraws a line with one, and each drawing is a line here
  const stripAnsi = (text) => str(text).replace(/\u001b\[[0-9;?]*[ -/]*[@-~]/g, '').replace(/\u001b\][^\u0007\u001b]*\u0007/g, '');
  const oneLine = (text) => str(text).replace(/\s+/g, ' ').trim();
  const clip = (text, max) => Fam.text.truncate(oneLine(text), max);
  const extOf = (path) => {
    const m = /\.([A-Za-z0-9]+)$/.exec(str(path));
    return m ? m[1].toLowerCase() : '';
  };

  // ===== URL safety ==============================================================================================
  // Only http(s) and mailto are ever opened. The displayed form is the parsed, normalised URL: an IDN host appears
  // as punycode and credentials before the host stay visible, so a label can never hide the real target.
  function safeUrl(raw) {
    const text = str(raw).trim();
    const bad = { ok: false, href: '', display: Fam.text.safe(text), host: '', idn: false };
    let url;
    try { url = new URL(text); } catch (e) { return bad; }
    if (!SAFE_PROTOCOLS.has(url.protocol)) return bad;
    return {
      ok: true,
      href: url.href,
      display: Fam.text.safe(url.href),
      host: url.hostname,
      idn: /(^|\.)xn--/.test(url.hostname),
    };
  }

  // ===== Markdown: inline ========================================================================================
  const ESCAPABLE = /[\\`*_{}[\]()#+\-.!|>~<$]/;
  const URL_START = /https?:\/\/[^\s<>]+/iy;
  const ANGLE_URL = /<(https?:\/\/[^\s<>]+)>/iy;
  const BACKTICKS = /`+/y;
  const TRAILING_PUNCT = /[.,;:!?'"]/;
  const BRACKET_OPENERS = Object.freeze({ ')': '(', ']': '[', '}': '{' });

  // Trailing punctuation and unbalanced closing brackets are not part of an address. The brackets are counted once: O(length).
  function trimUrlEnd(url) {
    const count = { '(': 0, ')': 0, '[': 0, ']': 0, '{': 0, '}': 0 };
    for (let i = 0; i < url.length; i += 1) if (count[url[i]] !== undefined) count[url[i]] += 1;
    let end = url.length;
    for (;;) {
      const last = url[end - 1];
      if (TRAILING_PUNCT.test(last)) { end -= 1; continue; }
      const open = BRACKET_OPENERS[last];
      if (open && count[last] > count[open]) { count[last] -= 1; end -= 1; continue; }
      return url.slice(0, end);
    }
  }

  // A line break after two spaces or a backslash is a hard one. Trimmed by hand: ` +$` backtracks quadratically on long space runs.
  function trimBreak(buf) {
    if (buf.endsWith('\\')) return buf.slice(0, -1);
    let end = buf.length;
    while (end > 0 && buf[end - 1] === ' ') end -= 1;
    return buf.slice(0, end);
  }

  // Sticky-regex match at index i (no slicing: O(match length)).
  function matchAt(re, text, i) {
    re.lastIndex = i;
    return re.exec(text);
  }

  /**
   * The delimiter lookups of one run of text, each within INLINE_SCAN_MAX characters. O(length) over all the calls for that text: brackets
   * and parentheses are paired in one pass, and a closer is not looked for again where it is already known not to be.
   */
  function delimiters(text) {
    let pairs = null; // made on first use: most runs of text hold no delimiter
    let missed = null;
    // The index of the matching `close` of the `open` at `at`, else -1. A backslash escapes a bracket, never a parenthesis of a target.
    const partner = (open, close, escapes, at) => {
      pairs = pairs || new Map();
      let ends = pairs.get(open);
      if (!ends) {
        ends = new Int32Array(text.length).fill(-1);
        const stack = [];
        for (let i = 0; i < text.length; i += 1) {
          const c = text[i];
          if (escapes && c === '\\') i += 1;
          else if (c === open) stack.push(i);
          else if (c === close && stack.length) ends[stack.pop()] = i;
        }
        pairs.set(open, ends);
      }
      return ends[at];
    };
    const within = (end, limit) => (end >= 0 && end < limit ? end : -1);
    return {
      bracket: (at) => within(partner('[', ']', true, at), at + 1 + INLINE_SCAN_MAX),
      paren: (at) => within(partner('(', ')', false, at), at + INLINE_SCAN_MAX),
      // The next `token` from `from` that `valid` accepts, else -1. Code spans take no escapes (`literal`). `from` never goes back.
      close(token, from, literal, valid) {
        const limit = Math.min(text.length, from + INLINE_SCAN_MAX);
        let i = Math.max(from, (missed && missed.get(token)) || 0);
        for (; i < limit; i += 1) {
          if (!literal && text[i] === '\\') { i += 1; continue; }
          if (text.startsWith(token, i) && (!valid || valid(i))) return i;
        }
        missed = missed || new Map();
        missed.set(token, i);
        return -1;
      },
    };
  }

  // `(url "title")` after a link's label: {url, end} or null. text[at] === '('.
  function readLinkTarget(text, at, find) {
    const end = find.paren(at);
    return end < 0 ? null : { url: text.slice(at + 1, end).trim().split(/\s+/)[0] || '', end: end + 1 };
  }

  const isWordChar = (c) => Boolean(c) && /[A-Za-z0-9]/.test(c);

  // Returns an array of inline nodes: {t:'text'|'code'|'br'|'strong'|'em'|'del'|'link'|'image', ...}.
  function parseInline(text) {
    const nodes = [];
    let buf = '';
    const flush = () => { if (buf) { nodes.push({ t: 'text', v: buf }); buf = ''; } };
    const s = str(text);
    const find = delimiters(s);
    let i = 0;
    while (i < s.length) {
      const c = s[i];
      if (c === '$' || (c === '\\' && s[i + 1] === '(')) {
        const found = Fam.vendor.math.matchInline(s.slice(i), s[i - 1] || '');
        if (found) { flush(); nodes.push({ t: 'math', v: Fam.vendor.math.bodyOf(found.raw).tex, display: found.display }); i += found.raw.length; continue; }
      }
      if (c === '\\' && i + 1 < s.length && ESCAPABLE.test(s[i + 1])) { buf += s[i + 1]; i += 2; continue; }
      if (c === '\n') {
        // One text node per source line: the buffer stays one line long, so a huge paragraph is parsed in linear time.
        if ((s[i - 1] === ' ' && s[i - 2] === ' ') || s[i - 1] === '\\') { buf = trimBreak(buf); flush(); nodes.push({ t: 'br' }); } else { buf += ' '; flush(); }
        i += 1; continue;
      }
      if (c === '`') {
        const run = matchAt(BACKTICKS, s, i)[0];
        const close = find.close(run, i + run.length, true);
        if (close > 0) {
          flush();
          let code = s.slice(i + run.length, close).replace(/\n/g, ' ');
          if (/^ .* $/.test(code) && code.trim()) code = code.slice(1, -1);
          nodes.push({ t: 'code', v: code });
          i = close + run.length; continue;
        }
        buf += run; i += run.length; continue;
      }
      if (c === '!' && s[i + 1] === '[') {
        const end = find.bracket(i + 1);
        if (end > 0 && s[end + 1] === '(') {
          const target = readLinkTarget(s, end + 1, find);
          if (target) { flush(); nodes.push({ t: 'image', alt: s.slice(i + 2, end), url: target.url }); i = target.end; continue; }
        }
      }
      if (c === '[') {
        const end = find.bracket(i);
        if (end > 0 && s[end + 1] === '(') {
          const target = readLinkTarget(s, end + 1, find);
          if (target) { flush(); nodes.push({ t: 'link', label: parseInline(s.slice(i + 1, end)), url: target.url }); i = target.end; continue; }
        }
      }
      if (c === '<') {
        const m = matchAt(ANGLE_URL, s, i);
        if (m) { flush(); nodes.push({ t: 'link', label: null, url: m[1] }); i += m[0].length; continue; }
      }
      if ((c === 'h' || c === 'H') && !isWordChar(s[i - 1])) {
        const m = matchAt(URL_START, s, i);
        if (m) {
          const url = trimUrlEnd(m[0]);
          flush(); nodes.push({ t: 'link', label: null, url }); i += url.length; continue;
        }
      }
      const emphasis = parseEmphasis(s, i, find);
      if (emphasis) { flush(); nodes.push(emphasis.node); i = emphasis.end; continue; }
      buf += c; i += 1;
    }
    flush();
    return nodes;
  }

  // `**strong**`, `__strong__`, `~~del~~`, `*em*`, `_em_`. Returns {node, end} or null.
  function parseEmphasis(s, i, find) {
    const c = s[i];
    if (c !== '*' && c !== '_' && c !== '~') return null;
    const double = s[i + 1] === c;
    if (c === '~' && !double) return null;
    const token = double ? c + c : c;
    const innerStart = i + token.length;
    if (innerStart >= s.length || /\s/.test(s[innerStart])) return null;
    if (c === '_' && isWordChar(s[i - 1])) return null;
    const closes = (at) => !/\s/.test(s[at - 1]) && !(c === '_' && isWordChar(s[at + token.length]));
    const close = find.close(token, innerStart, false, closes);
    if (close <= innerStart) return null;
    const children = parseInline(s.slice(innerStart, close));
    const t = c === '~' ? 'del' : (double ? 'strong' : 'em');
    return { node: { t, c: children }, end: close + token.length };
  }

  // ===== Markdown: blocks ========================================================================================
  const RE_FENCE = /^ {0,3}(`{3,}|~{3,})[ \t]*([^]*)$/;
  const RE_MATH_OPEN = /^ {0,3}(\$\$|\\\[)/;
  const RE_ALERT = /^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\][ \t]*$/i;
  const RE_HEADING = /^ {0,3}(#{1,6})\s+([^]*)$/;
  const RE_HR = /^ {0,3}([-*_])( *\1){2,} *$/;
  const RE_LIST = /^( *)([-*+]|\d{1,9}[.)])\s+([^]*)$/;
  const RE_QUOTE = /^ {0,3}> ?([^]*)$/;
  const RE_RULE_CELL = /^:?-+:?$/;
  const RE_TASK = /^\[( |x|X)\]\s+([^]*)$/;

  function splitRow(line) {
    let body = line.trim();
    if (body.startsWith('|')) body = body.slice(1);
    if (body.endsWith('|') && !body.endsWith('\\|')) body = body.slice(0, -1);
    return body.split(/(?<!\\)\|/).map((cell) => cell.trim().replace(/\\\|/g, '|'));
  }

  // The delimiter row of a table, checked cell by cell (a single pattern over the line backtracks on long space runs).
  const isTableRule = (line) => line.includes('-') && splitRow(line).every((cell) => RE_RULE_CELL.test(cell));

  // A heading's text without its optional closing #'s. O(length).
  function headingText(rest) {
    const text = rest.trimEnd();
    let end = text.length;
    while (end > 0 && text[end - 1] === '#') end -= 1;
    return text.slice(0, end).trimEnd();
  }

  const alignOf = (cell) => {
    const left = cell.startsWith(':');
    const right = cell.endsWith(':');
    if (left && right) return 'center';
    return right ? 'right' : (left ? 'left' : '');
  };

  const isBlockStart = (line) => RE_FENCE.test(line) || RE_HEADING.test(line) || RE_HR.test(line)
    || RE_QUOTE.test(line) || RE_LIST.test(line) || RE_MATH_OPEN.test(line);

  function parseFence(lines, i) {
    const m = RE_FENCE.exec(lines[i]);
    const fence = m[1];
    const body = [];
    let j = i + 1;
    while (j < lines.length && !(lines[j].trim().startsWith(fence[0].repeat(fence.length)) && /^[`~]+\s*$/.test(lines[j].trim()))) {
      body.push(lines[j]); j += 1;
    }
    const info = m[2].trim();
    return { block: { t: 'code', lang: Fam.vendor.formats.langOf(info), info, text: body.join('\n') }, next: j + 1 };
  }

  function parseTable(lines, i) {
    const head = splitRow(lines[i]);
    const rule = splitRow(lines[i + 1]);
    if (head.length !== rule.length) return null;
    const rows = [];
    let j = i + 2;
    while (j < lines.length && lines[j].trim() && lines[j].includes('|')) { rows.push(splitRow(lines[j])); j += 1; }
    return { block: { t: 'table', align: rule.map(alignOf), head, rows }, next: j };
  }

  function parseQuote(lines, i, depth) {
    const inner = [];
    let j = i;
    while (j < lines.length && RE_QUOTE.test(lines[j])) { inner.push(RE_QUOTE.exec(lines[j])[1]); j += 1; }
    // A GitHub alert: the marker alone on the first line, with something after it.
    const marker = RE_ALERT.exec(inner[0]);
    if (marker && inner.slice(1).some((line) => line.trim())) return { block: { t: 'alert', kind: marker[1].toLowerCase(), c: parseBlocks(inner.slice(1), depth + 1) }, next: j };
    return { block: { t: 'quote', c: parseBlocks(inner, depth + 1) }, next: j };
  }

  // A `$$` or `\[` block on its own lines. `memo.until`: no closing line exists before it, so later openers do not scan again (linear).
  function parseMathBlock(lines, i, memo) {
    if (i < memo.until) return null;
    const close = RE_MATH_OPEN.exec(lines[i])[1] === '$$' ? '$$' : '\\]';
    let j = i;
    for (; j < lines.length && lines[j].trim(); j += 1) {
      const line = lines[j].trim();
      if (!line.endsWith(close) || (j === i && line.length < close.length * 2 + 1)) continue;
      const found = Fam.vendor.math.matchBlock(lines.slice(i, j + 1).join('\n'));
      if (found) return { block: { t: 'math', v: found.tex }, next: j + 1 };
      break; // not math up to its first closing line: the openers before that line do not scan to it again
    }
    memo.until = j;
    return null;
  }

  function parseList(lines, i, depth) {
    const first = RE_LIST.exec(lines[i]);
    const baseIndent = first[1].length;
    const ordered = /\d/.test(first[2]);
    const list = { t: 'list', ordered, start: ordered ? parseInt(first[2], 10) : 1, items: [] };
    let j = i;
    while (j < lines.length) {
      const m = RE_LIST.exec(lines[j]);
      if (!m || m[1].length !== baseIndent || /\d/.test(m[2]) !== ordered) break;
      const contentIndent = baseIndent + m[2].length + 1;
      const itemLines = [m[3]];
      j += 1;
      while (j < lines.length) {
        const line = lines[j];
        if (!line.trim()) {
          const nextLine = lines[j + 1];
          if (nextLine !== undefined && nextLine.trim() && /^ +/.exec(nextLine) && /^ */.exec(nextLine)[0].length > baseIndent) { itemLines.push(''); j += 1; continue; }
          break;
        }
        const indent = /^ */.exec(line)[0].length;
        if (indent <= baseIndent) break;
        itemLines.push(line.slice(Math.min(indent, contentIndent))); j += 1;
      }
      const task = RE_TASK.exec(itemLines[0]);
      if (task) itemLines[0] = task[2];
      list.items.push({ checked: task ? task[1] !== ' ' : null, c: parseBlocks(itemLines, depth + 1) });
    }
    return { block: list, next: j };
  }

  function parseParagraph(lines, i) {
    const body = [];
    let j = i;
    while (j < lines.length && lines[j].trim() && (j === i || !isBlockStart(lines[j]))) {
      if (j > i && lines[j + 1] !== undefined && lines[j].includes('|') && isTableRule(lines[j + 1])) break;
      body.push(lines[j]); j += 1;
    }
    return { block: { t: 'p', c: parseInline(body.join('\n')) }, next: j };
  }

  function parseBlocks(lines, depth) {
    const out = [];
    const memo = { until: 0 };
    const level = depth || 0;
    let i = 0;
    while (i < lines.length) {
      const line = lines[i];
      let step;
      if (!line.trim()) { i += 1; continue; }
      if (RE_FENCE.test(line)) step = parseFence(lines, i);
      else if (RE_HEADING.test(line)) { const m = RE_HEADING.exec(line); step = { block: { t: 'h', level: m[1].length, c: parseInline(headingText(m[2])) }, next: i + 1 }; }
      else if (RE_HR.test(line)) step = { block: { t: 'hr' }, next: i + 1 };
      else if (level < MAX_NESTING && RE_QUOTE.test(line)) step = parseQuote(lines, i, level);
      else if (level < MAX_NESTING && RE_LIST.test(line)) step = parseList(lines, i, level);
      else if (RE_MATH_OPEN.test(line)) step = parseMathBlock(lines, i, memo);
      else if (line.includes('|') && lines[i + 1] !== undefined && isTableRule(lines[i + 1])) step = parseTable(lines, i);
      if (!step) step = parseParagraph(lines, i);
      out.push(step.block);
      i = Math.max(step.next, i + 1);
    }
    return out;
  }

  // Pure: Markdown text -> block AST. Single pass over the lines; O(length).
  function parseMarkdown(text) {
    return parseBlocks(splitLines(text));
  }

  // ===== Syntax highlighting (pure) ==============================================================================
  const kw = (words) => new Set(words.split(' '));
  const NONE = new Set();
  // Token classes: kw (declarations, literals), ctl (control flow), str, num, com, fn, type, var, tag, attr.
  const C_CONTROL = kw('break case catch continue default do else export finally for if import return switch throw try while yield await from when');
  const C_LIKE_KW = kw('abstract as async class const data enum extends false final fun func function implements in interface is let match new null object open override package private protected public sealed self static struct super this trait true typealias type val var void with');
  const C_TYPES = kw('string number boolean any unknown never object int long double float char byte short String Int Long Double Float Boolean Unit Any Nothing');
  const PY_TYPES = kw('str int float bool list dict set tuple bytes object');
  const LANGS = {
    js: { kw: C_LIKE_KW, ctl: C_CONTROL, types: C_TYPES, line: ['//'], block: [['/*', '*/']], quotes: ['"', '\'', '`'] },
    c: { kw: C_LIKE_KW, ctl: C_CONTROL, types: C_TYPES, line: ['//'], block: [['/*', '*/']], quotes: ['"', '\''] },
    py: { kw: kw('and as async class def del except False global in is lambda None nonlocal not or self True with'), ctl: kw('assert await break continue elif else except finally for from if import pass raise return try while yield'), types: PY_TYPES, line: ['#'], block: [], quotes: ['"""', '\'\'\'', '"', '\''] },
    sh: { kw: kw('function export local set unset cd echo exit in'), ctl: kw('if then else elif fi for while do done case esac return'), types: NONE, line: ['#'], block: [], quotes: ['"', '\''], vars: true, plainIdents: true },
    sql: { kw: kw('select from where group by order having insert into values update set delete create alter drop table index join left right inner outer on as and or not null primary key foreign references limit offset union distinct'), ctl: kw('begin commit rollback'), types: NONE, line: ['--'], block: [['/*', '*/']], quotes: ['\''], ci: true, plainIdents: true },
    yaml: { kw: kw('true false null yes no'), ctl: NONE, types: NONE, line: ['#'], block: [], quotes: ['"', '\''], plainIdents: true, keys: true },
    json: { kw: kw('true false null'), ctl: NONE, types: NONE, line: [], block: [], quotes: ['"'], plainIdents: true, keys: true },
    html: { kw: NONE, ctl: NONE, types: NONE, line: [], block: [['<!--', '-->']], quotes: ['"', '\''], plainIdents: true, markup: true },
  };
  const LANG_ALIASES = {
    js: 'js', jsx: 'js', mjs: 'js', cjs: 'js', javascript: 'js', ts: 'js', tsx: 'js', typescript: 'js',
    kt: 'c', kts: 'c', kotlin: 'c', java: 'c', c: 'c', h: 'c', cpp: 'c', go: 'c', rs: 'c', rust: 'c', swift: 'c', cs: 'c', gradle: 'c',
    py: 'py', python: 'py',
    sh: 'sh', bash: 'sh', zsh: 'sh', shell: 'sh', console: 'sh',
    sql: 'sql', yml: 'yaml', yaml: 'yaml', toml: 'yaml', json: 'json', jsonc: 'json',
    html: 'html', xml: 'html', svg: 'html', vue: 'html',
  };

  const langOf = (lang) => LANG_ALIASES[str(lang).toLowerCase()] || '';
  const RE_IDENT = /[A-Za-z_$][\w$]*/y;
  const RE_NUMBER = /(0x[0-9a-f_]+|\d[\d_]*(\.\d+)?(e[+-]?\d+)?)/iy;
  const RE_SH_VAR = /\$(\{[^}]*\}|[A-Za-z_]\w*|[0-9@#?$!*-])/y;
  const RE_SH_FLAG = /--?[A-Za-z][\w-]*/y;
  const RE_TAG = /<\/?[A-Za-z][\w:-]*/y;
  const RE_ATTR = /[A-Za-z_:][\w:.-]*(?==)/y;
  const RE_ATTR_PART = /[\w:.-]/;
  const RE_COLON = /\s*:/y;

  function scanString(text, i, quote, multiline) {
    let j = i + quote.length;
    while (j < text.length) {
      if (text[j] === '\\') { j += 2; continue; }
      if (text.startsWith(quote, j)) return j + quote.length;
      if (!multiline && text[j] === '\n') return j;
      j += 1;
    }
    return text.length;
  }

  // One tokenizer step at index i; returns {cls, end} or null for "plain character".
  function nextToken(text, i, spec) {
    const prev = text[i - 1];
    const line = spec.line.find((p) => text.startsWith(p, i));
    if (line) { const nl = text.indexOf('\n', i); return { cls: 'com', end: nl < 0 ? text.length : nl }; }
    const block = spec.block.find((b) => text.startsWith(b[0], i));
    if (block) { const close = text.indexOf(block[1], i + block[0].length); return { cls: 'com', end: close < 0 ? text.length : close + block[1].length }; }
    const quote = spec.quotes.find((q) => text.startsWith(q, i));
    if (quote) {
      const end = scanString(text, i, quote, quote.length === 3 || quote === '`');
      return { cls: spec.keys && matchAt(RE_COLON, text, end) ? 'var' : 'str', end };
    }
    if (spec.markup) {
      const tag = matchAt(RE_TAG, text, i) || null;
      if (tag) return { cls: 'tag', end: i + tag[0].length };
      // Only at the start of a name: tried after every "." of "a.a.a..." it scans to the end each time.
      const attr = RE_ATTR_PART.test(prev || '') ? null : matchAt(RE_ATTR, text, i);
      if (attr) return { cls: 'attr', end: i + attr[0].length };
    }
    if (spec.vars && text[i] === '$') { const m = matchAt(RE_SH_VAR, text, i); if (m) return { cls: 'var', end: i + m[0].length }; }
    if (spec.vars && text[i] === '-' && !isWordChar(prev) && /\s|^$/.test(prev || ' ')) { const m = matchAt(RE_SH_FLAG, text, i); if (m) return { cls: 'var', end: i + m[0].length }; }
    if (/\d/.test(text[i]) && !isWordChar(prev) && prev !== '_') { const m = matchAt(RE_NUMBER, text, i); if (m) return { cls: 'num', end: i + m[0].length }; }
    const ident = matchAt(RE_IDENT, text, i);
    if (ident) {
      const word = ident[0];
      const end = i + word.length;
      const key = spec.ci ? word.toLowerCase() : word;
      if (spec.ctl.has(key)) return { cls: 'ctl', end };
      if (spec.kw.has(key)) return { cls: 'kw', end };
      if (text[end] === '(') return { cls: 'fn', end };
      if (spec.types.has(word) || (!spec.plainIdents && /^[A-Z]/.test(word))) return { cls: 'type', end };
      return { cls: spec.plainIdents ? '' : 'var', end };
    }
    return null;
  }

  /**
   * The tokens of `text` from `state` up to the offset `to`. A token that runs past `to` is cut there and its class and end go into the next
   * state, so a piece costs its own length however long a comment or string around it is. O(to - state.pos).
   */
  function tokenize(text, spec, state, to) {
    const tokens = [];
    const push = (cls, from, end) => {
      const last = tokens[tokens.length - 1];
      if (last && last.cls === cls) last.text += text.slice(from, end); else if (end > from) tokens.push({ cls, text: text.slice(from, end) });
    };
    let { pos, cls, end } = state;
    if (end > pos) { push(cls, pos, Math.min(end, to)); pos = Math.min(end, to); }
    let plainFrom = pos;
    while (pos < to) {
      const tok = spec ? nextToken(text, pos, spec) : { cls: '', end: to };
      if (tok) {
        push('', plainFrom, pos);
        push(tok.cls, pos, Math.min(tok.end, to));
        ({ cls, end } = tok);
        pos = Math.min(tok.end, to);
        plainFrom = pos;
      } else pos += 1;
    }
    push('', plainFrom, pos);
    return { tokens, next: { pos, cls, end: Math.max(end, pos) } };
  }

  function splitTokensIntoLines(tokens) {
    const lines = [[]];
    tokens.forEach((tok) => {
      const parts = tok.text.split('\n');
      parts.forEach((part, k) => {
        if (k > 0) lines.push([]);
        if (part) lines[lines.length - 1].push({ cls: tok.cls, text: part });
      });
    });
    return lines;
  }

  // Pure, no size limit: whoever draws a long text takes it a piece at a time (system-09). Unknown language: plain tokens.
  function highlighter(text, lang) {
    const source = str(text).replace(/\r\n?/g, '\n').replace(/\t/g, TAB_SPACES);
    const spec = LANGS[langOf(lang)];
    return {
      text: source,
      start: { pos: 0, cls: '', end: 0 },
      take(state, to) {
        const { tokens, next } = tokenize(source, spec, state, to);
        return { lines: splitTokensIntoLines(tokens), next };
      },
    };
  }

  // Pure: text, language -> array of lines, each an array of {cls, text}. Single pass, O(length).
  function highlight(text, lang) {
    const reader = highlighter(text, lang);
    return reader.take(reader.start, reader.text.length).lines;
  }

  chat.safeUrl = safeUrl;
  chat.parseMarkdown = parseMarkdown;
  chat.parseInline = parseInline;
  chat.headingText = headingText;
  chat.isTableRule = isTableRule;
  chat.highlight = highlight;
  chat.highlighter = highlighter;
  chat.trimUrlEnd = trimUrlEnd;

  // ===== Diff (pure) =============================================================================================
  const RE_HUNK = /^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@\s*(.*)$/;
  const RE_FILE_HEADER = /^(diff --git |index |--- |\+\+\+ |new file mode|deleted file mode|similarity index|rename (from|to) )/;
  const WORD_TOKEN = /\s+|\w+|[^\w\s]/gu;
  const WORD_CHANGE_MAX_SHARE = 0.8;    // above this share of changed characters the whole line is changed anyway

  function newHunk(header, oldStart, newStart, oldCount, newCount) {
    return { header, oldStart, newStart, oldLeft: oldCount, newLeft: newCount, lines: [] };
  }

  // Pure: unified diff text -> {hunks, added, removed, firstChangeLine}. File headers are ignored. Text without any
  // `@@` header is read as one hunk starting at line 1. A line starting with `---`/`+++` inside a hunk is content
  // while the hunk's line counts are not used up.
  function parseDiff(text) {
    const lines = splitLines(text);
    if (lines.length && lines[lines.length - 1] === '') lines.pop();
    const hunks = [];
    let cur = null;
    let oldNo = 0;
    let newNo = 0;
    const result = { hunks, added: 0, removed: 0, firstChangeLine: 0 };
    const open = (header, o, n, oc, nc) => { cur = newHunk(header, o, n, oc, nc); hunks.push(cur); oldNo = o; newNo = n; };
    const push = (kind, body) => {
      cur.lines.push({ kind, text: body, oldNo: kind === 'add' ? 0 : oldNo, newNo: kind === 'del' ? 0 : newNo });
      if (kind !== 'ctx' && !result.firstChangeLine) result.firstChangeLine = newNo;
      if (kind !== 'add') { oldNo += 1; cur.oldLeft -= 1; }
      if (kind !== 'del') { newNo += 1; cur.newLeft -= 1; }
      if (kind === 'add') result.added += 1;
      if (kind === 'del') result.removed += 1;
    };
    lines.forEach((line) => {
      const hunk = RE_HUNK.exec(line);
      if (hunk) { open(line, +hunk[1], +hunk[3], hunk[2] === undefined ? 1 : +hunk[2], hunk[4] === undefined ? 1 : +hunk[4]); return; }
      const spent = !cur || (cur.oldLeft <= 0 && cur.newLeft <= 0);
      if (spent && RE_FILE_HEADER.test(line)) return;
      if (line.startsWith('\\')) return;
      if (!cur) open('', 1, 1, 0, 0);
      const mark = line[0];
      if (mark === '+') push('add', line.slice(1));
      else if (mark === '-') push('del', line.slice(1));
      else push('ctx', mark === ' ' ? line.slice(1) : line);
    });
    return result;
  }

  // Pure: two strings -> unified diff with the common leading and trailing lines trimmed (no context lines).
  // O(lines). `startLine` is the 1-based line where the old text begins (default 1).
  function makeUnifiedDiff(oldText, newText, startLine) {
    const a = oldText === '' ? [] : splitLines(oldText);
    const b = newText === '' ? [] : splitLines(newText);
    let head = 0;
    while (head < a.length && head < b.length && a[head] === b[head]) head += 1;
    let tail = 0;
    while (tail < a.length - head && tail < b.length - head && a[a.length - 1 - tail] === b[b.length - 1 - tail]) tail += 1;
    const removed = a.slice(head, a.length - tail);
    const added = b.slice(head, b.length - tail);
    const first = (startLine || 1) + head;
    const out = ['@@ -' + first + ',' + removed.length + ' +' + first + ',' + added.length + ' @@'];
    removed.forEach((line) => out.push('-' + line));
    added.forEach((line) => out.push('+' + line));
    return out.join('\n');
  }

  // Pure: groups a hunk's lines into context rows and change blocks (a run of deletions + the run of additions that
  // follows). Used by both unified and side-by-side rendering so they pair lines the same way.
  function pairHunk(lines) {
    const rows = [];
    let i = 0;
    while (i < lines.length) {
      if (lines[i].kind === 'ctx') { rows.push({ type: 'ctx', line: lines[i] }); i += 1; continue; }
      const dels = [];
      const adds = [];
      while (i < lines.length && lines[i].kind === 'del') { dels.push(lines[i]); i += 1; }
      while (i < lines.length && lines[i].kind === 'add') { adds.push(lines[i]); i += 1; }
      rows.push({ type: 'change', dels, adds });
    }
    return rows;
  }

  // Pure: character ranges that differ between two lines, by common token prefix/suffix. O(length).
  // Returns {old:[from,to], neu:[from,to]} or null when nothing is shared or nearly everything changed.
  function wordRanges(oldText, newText) {
    const a = oldText.match(WORD_TOKEN) || [];
    const b = newText.match(WORD_TOKEN) || [];
    let head = 0;
    while (head < a.length && head < b.length && a[head] === b[head]) head += 1;
    let tail = 0;
    while (tail < a.length - head && tail < b.length - head && a[a.length - 1 - tail] === b[b.length - 1 - tail]) tail += 1;
    if (head + tail === 0) return null;
    const len = (tokens, from, to) => tokens.slice(from, to).join('').length;
    const range = (tokens) => [len(tokens, 0, head), len(tokens, 0, tokens.length - tail)];
    const oldRange = range(a);
    const newRange = range(b);
    const changed = (oldRange[1] - oldRange[0]) + (newRange[1] - newRange[0]);
    if (changed === 0 || changed > WORD_CHANGE_MAX_SHARE * (oldText.length + newText.length)) return null;
    return { old: oldRange, neu: newRange };
  }

  // ===== Steps grouping, keys, summaries (pure) ==================================================================
  function entryKey(entry) { return str(entry.id); }

  const isRunning = (entry) => entry.status === 'running';
  const isFailed = (entry) => entry.status === 'failed' || entry.status === 'error';

  const isCall = (entry) => entry.type === 'tool' || entry.type === 'subagent';

  /** A reply or a message with nothing to show draws nothing (transcriptView, conformance/FORMAT.md); one being written shows its caret. */
  const saysNothing = (entry) => !str(entry.text).trim() && !entry.streaming && !entry.error
    && (entry.type === 'assistant' || (entry.type === 'user' && !(entry.attachments || []).length && !(entry.images || []).length));

  const waitsForPerson = (sessionId) => {
    const session = ((Fam.store && Fam.store.get('sessions')) || []).find((s) => s.id === sessionId);
    return Boolean(session) && Fam.model.stateOf(session) === 'waiting';
  };

  /**
   * The calls that wait for the person, by id: those of the last turn without a result while the session waits (familiar-vscode F-128). A call
   * sent to the background goes on by itself, and a sub-agent runs its own calls. O(entries of the last turn).
   */
  function heldCalls(entries) {
    const held = new Set();
    for (let i = entries.length - 1; i >= 0 && entries[i].type !== 'user'; i -= 1) {
      const e = entries[i];
      if (e.type === 'tool' && isRunning(e) && !e.background) held.add(e.id);
    }
    return held;
  }

  // Pure: entries -> display items. Every run of consecutive tool calls and agents becomes one {kind:'steps'} item
  // keyed `grp:<firstId>` (S1/S5); a lone call is a group of one.
  function groupSteps(rawEntries) {
    const shell = Fam.lib.system && Fam.lib.system.shellMode;
    const allow = Fam.lib.system && Fam.lib.system.transcriptAllow;
    const entries = allow ? allow.project(rawEntries) : rawEntries;
    const items = [];
    let run = [];
    const flushRun = () => {
      if (run.length) items.push({ key: 'grp:' + entryKey(run[0]), kind: 'steps', entries: run });
      run = [];
    };
    for (let i = 0; i < entries.length; i += 1) {
      const entry = entries[i];
      if (isCall(entry)) { run.push(entry); continue; }
      flushRun();
      const isInput = shell && entry.type === 'user' && shell.parseInput(entry.text) !== null;
      if (isInput || (shell && entry.type === 'user' && shell.parseOutput(entry.text))) {
        const next = entries[i + 1];
        const pair = isInput && next && next.type === 'user' && shell.parseOutput(next.text) ? [entry, next] : [entry];
        items.push({ key: 'sh:' + entryKey(entry), kind: 'shell', entries: pair });
        i += pair.length - 1;
      } else {
        items.push({ key: entryKey(entry), kind: 'entry', entry });
      }
    }
    flushRun();
    return items;
  }

  // Tool kinds: aliases share the renderer of their kind. The line shows the tool's own name (WebFetch -> "Fetch").
  const TOOL_ALIAS = { WebFetch: 'Web', WebSearch: 'Web', Glob: 'Grep', MultiEdit: 'Edit', NotebookEdit: 'Edit' };
  const TOOL_NAME = { WebFetch: 'Fetch', WebSearch: 'Search', Web: 'Fetch' };
  const TOOL_ICON = { Bash: 'terminal', Read: 'file', Edit: 'edit', Write: 'new-file', Grep: 'search', Web: 'globe' };
  const GENERIC_TOOL_ICON = 'tools';

  const kindOf = (entry) => TOOL_ALIAS[entry.tool] || entry.tool;
  const toolName = (entry) => TOOL_NAME[entry.tool] || str(entry.tool || 'Tool');

  function toolInput(entry) { return entry.input || {}; }

  // Pure: milliseconds -> "2.1s" below 10 s (tool calls), then the core rule ("12s", "1m 12s", "3h 0m").
  const formatDuration = (ms) => Fam.format.duration(ms, { precise: true });

  // Pure: elapsed milliseconds of a tool or agent entry, or null when unknown. Finished: durationMs, else
  // endedAt - ts. Running: `now` - ts (default Fam.clock.now()).
  function durationOf(entry, now) {
    if (isRunning(entry)) return typeof entry.ts === 'number' ? Math.max(0, (now === undefined ? Fam.clock.now() : now) - entry.ts) : null;
    if (typeof entry.durationMs === 'number') return entry.durationMs;
    return typeof entry.endedAt === 'number' && typeof entry.ts === 'number' ? entry.endedAt - entry.ts : null;
  }

  // Phrase table for the group header: verb, the singular object, the plural noun ("ran 9 commands").
  const SUMMARY_KINDS = {
    Read: { verb: 'read', one: 'a file', many: 'files' },
    Edit: { verb: 'edited', one: 'a file', many: 'files' },
    Write: { verb: 'created', one: 'a file', many: 'files' },
    Bash: { verb: 'ran', one: 'a command', many: 'commands' },
    Grep: { verb: 'searched', one: 'once', many: 'times' },
    Web: { verb: 'fetched', one: 'a page', many: 'pages' },
    Agent: { verb: 'ran', one: 'an agent', many: 'agents' },
    Other: { verb: 'used', one: 'a tool', many: 'tools' },
  };
  const summaryKind = (entry) => (entry.type === 'subagent' ? 'Agent' : (SUMMARY_KINDS[kindOf(entry)] ? kindOf(entry) : 'Other'));

  // A call the person refused, or whose decision the phone does not know (`outcome` 'denied' | 'unknown', set by chat-03), is never told as done.
  const ASKED_VERB = { Read: 'read', Edit: 'edit', Write: 'create', Bash: 'run', Grep: 'search', Web: 'fetch', Agent: 'run', Other: 'use' };
  const ANSWER_PHRASE = {
    AskUserQuestion: { denied: 'skipped', unknown: 'asked', one: 'a question', many: 'questions' },
    ExitPlanMode: { denied: 'sent back', unknown: 'proposed', one: 'a plan', many: 'plans' },
  };
  const DENIED_OBJECT = { Grep: { one: 'a search', many: 'searches' } };

  /** The words of a call in a group header: {verb, one, many}. */
  function phraseOf(entry) {
    const kind = summaryKind(entry);
    const done = SUMMARY_KINDS[kind];
    if (!entry.outcome) return done;
    const answer = ANSWER_PHRASE[entry.tool];
    if (answer) return Object.assign({}, answer, { verb: answer[entry.outcome] });
    if (entry.outcome === 'denied') return Object.assign({}, done, DENIED_OBJECT[kind], { verb: 'denied' });
    return Object.assign({}, done, { verb: 'asked to ' + ASKED_VERB[kind] });
  }

  // Pure: past-tense summary "Read a file, ran 9 commands, used a tool" (our own words, in order of first use).
  function groupSummary(entries) {
    const counts = new Map();
    entries.forEach((e) => {
      const phrase = phraseOf(e);
      const key = phrase.verb + ' ' + phrase.many;
      counts.set(key, { phrase, n: (counts.get(key) || { n: 0 }).n + 1 });
    });
    const text = Array.from(counts.values(), ({ phrase, n }) => phrase.verb + ' ' + (n === 1 ? phrase.one : n + ' ' + phrase.many)).join(', ');
    return text.charAt(0).toUpperCase() + text.slice(1);
  }

  // Pure: total lines added and removed by the Edit and Write calls of a group that ran.
  function groupStat(entries) {
    return entries.filter((e) => e.type === 'tool' && !e.outcome && (kindOf(e) === 'Edit' || kindOf(e) === 'Write'))
      .reduce((sum, e) => { const c = editCounts(e); return { added: sum.added + c.added, removed: sum.removed + c.removed }; }, { added: 0, removed: 0 });
  }

  // Present tense, one phrase per kind of running call: "Reading 2 files", "Editing app.ts", "Running a command".
  const PRESENT_KINDS = {
    Read: { verb: 'Reading', one: 'a file', many: 'files', named: true },
    Edit: { verb: 'Editing', one: 'a file', many: 'files', named: true },
    Write: { verb: 'Creating', one: 'a file', many: 'files', named: true },
    Bash: { verb: 'Running', one: 'a command', many: 'commands' },
    Grep: { verb: 'Searching', one: '', many: 'times' },
    Web: { verb: 'Fetching', one: 'a page', many: 'pages' },
    Agent: { verb: 'Running', one: 'an agent', many: 'agents' },
    Other: { verb: 'Using', one: 'a tool', many: 'tools' },
  };

  // Pure: the live phrase for the running calls of a group: "Running a command\u2026". Names the file when only one
  // file call runs. `running` must not be empty; the last running call decides the kind.
  function presentPhrase(running) {
    const current = running[running.length - 1];
    const kind = summaryKind(current);
    const p = PRESENT_KINDS[kind];
    const same = running.filter((e) => summaryKind(e) === kind);
    const path = same.length === 1 ? toolInput(current).path : '';
    let object;
    if (same.length > 1) object = same.length + ' ' + p.many;
    else object = p.named && path ? Fam.path.basename(str(path)) : p.one;
    return (p.verb + ' ' + object).trim() + '\u2026';
  }

  // A group with `waiting` calls that wait for the person: what is done so far and how many wait, else the waiting ones alone.
  function heldHeader(done, waiting) {
    if (!done.length) return { title: 'Waiting to run ' + Fam.format.count(waiting, 'call'), meta: '', stat: { added: 0, removed: 0 } };
    return { title: groupSummary(done), meta: '\u00b7 ' + waiting + ' waiting', stat: groupStat(done) };
  }

  // Pure: the group header parts {title, meta, stat}. While anything runs: the present phrase of the running call(s) +
  // "N tool calls" (+ "\u00b7 1 running" while agents run); when done: past-tense summary + diff stat.
  function groupHeader(entries) {
    const runningTools = entries.filter((e) => e.type === 'tool' && isRunning(e));
    const runningAgents = entries.filter((e) => e.type === 'subagent' && isRunning(e));
    if (runningTools.length || runningAgents.length) {
      const agentNote = runningAgents.length ? ' \u00b7 ' + runningAgents.length + ' running' : '';
      return { title: presentPhrase(runningTools.length ? runningTools : runningAgents), meta: Fam.format.count(entries.length, 'tool call') + agentNote, stat: { added: 0, removed: 0 } };
    }
    return { title: groupSummary(entries), meta: '', stat: groupStat(entries) };
  }

  const PRESENT_VERB = { Read: 'Reading', Edit: 'Editing', Write: 'Creating', Bash: 'Running', Grep: 'Searching', Web: 'Fetching' };
  // Pure: what an agent is doing now: its running call ("Reading migrations/0042.sql"), else its task.
  function agentAction(a) {
    const running = a.children.filter(isRunning);
    const current = running[running.length - 1];
    if (!current || current.type !== 'tool') return a.task;
    const p = toolParts(current);
    return (PRESENT_VERB[kindOf(current)] || 'Using') + ' ' + p.target;
  }

  // The working line's verbs: ours, cat-themed. Picked by a hash of the turn id, rotating every WORKING_ROTATE_MS.
  const WORKING_VERBS = ['Prowling', 'Pawing through', 'Sniffing around', 'Kneading', 'Pouncing', 'Purring', 'Stalking the bug',
    'Batting at it', 'Chasing the cursor', 'Whisker-twitching', 'Tail-flicking', 'Stretching', 'Circling', 'Tiptoeing',
    'Perching', 'Eyeing it', 'Nudging', 'Pacing', 'Untangling yarn', 'Sharpening claws'];
  const WORKING_ROTATE_MS = 8000;
  const FNV_OFFSET = 2166136261;
  const FNV_PRIME = 16777619;

  // Pure: FNV-1a 32-bit hash of a string (stable across runs, so screenshots are stable).
  function hashString(text) {
    let hash = FNV_OFFSET;
    for (let i = 0; i < text.length; i += 1) { hash ^= text.charCodeAt(i); hash = Math.imul(hash, FNV_PRIME) >>> 0; }
    return hash;
  }

  // Pure: "Prowling\u2026" for a turn id and the elapsed time; the verb advances every 8 s while the turn runs.
  function workingVerb(turnId, elapsedMs) {
    const step = Math.floor(Math.max(0, elapsedMs || 0) / WORKING_ROTATE_MS);
    return WORKING_VERBS[(hashString(str(turnId)) + step) % WORKING_VERBS.length] + '\u2026';
  }

  // Pure: 319000 -> "319.0k tokens"; 850 -> "850 tokens" (the number comes from Fam.format.tokens).
  const formatTokens = (n) => Fam.format.tokens(n) + ' tokens';

  const RE_SIZE_TEXT = /^\d+ lines?$/;

  const RE_COUNTS = /^\s*\+(\d+)\s+[-\u2212](\d+)\s*$/;

  // Pure: the +/- counts of an Edit or Write entry. Sources, in order: a unified diff, the old/new texts, a summary
  // output such as "+4 -1"; otherwise 0/0.
  function editCounts(entry) {
    const input = toolInput(entry);
    if (entry.diff) { const d = parseDiff(entry.diff); return { added: d.added, removed: d.removed }; }
    const summary = RE_COUNTS.exec(str(entry.output));
    if (summary && !isString(input.oldText) && !isString(input.newText) && !input.content) return { added: +summary[1], removed: +summary[2] };
    if (kindOf(entry) === 'Write') return { added: input.content ? splitLines(input.content).length : 0, removed: 0 };
    if (isString(input.oldText) || isString(input.newText)) {
      const d = parseDiff(makeUnifiedDiff(str(input.oldText), str(input.newText)));
      return { added: d.added, removed: d.removed };
    }
    return { added: 0, removed: 0 };
  }

  function webTarget(input) {
    if (input.url) { const u = safeUrl(input.url); return u.ok ? u.host : Fam.text.truncate(u.display, COMMAND_PREVIEW_CHARS); }
    return input.query ? '"' + str(input.query) + '"' : '';
  }

  // Pure: {verb, target, detail} for a tool entry: "Read" + "src/app.ts", "Ran" + "npm test", ... Nothing in the target is hidden (verbatim).
  function toolParts(entry) {
    const parts = rawToolParts(entry);
    return Object.assign(parts, { verb: verbatim(parts.verb), target: parts.max ? clip(verbatim(parts.target), parts.max) : verbatim(parts.target) });
  }

  function rawToolParts(entry) {
    const input = toolInput(entry);
    const verb = toolName(entry);
    const kind = kindOf(entry);
    if (kind === 'Bash') return { verb, target: str(input.description || input.command), max: COMMAND_PREVIEW_CHARS, path: '', detail: '' };
    if (kind === 'Read') return { verb, target: str(input.path), path: str(input.path), detail: input.line ? ':' + input.line : '' };
    if (kind === 'Edit' || kind === 'Write') {
      const c = editCounts(entry);
      const counts = kind === 'Edit' ? '+' + c.added + ' \u2212' + c.removed : (c.added ? Fam.format.count(c.added, 'line') : '');
      return { verb, target: str(input.path), path: str(input.path), detail: counts };
    }
    if (kind === 'Grep') {
      const where = input.glob || input.path;
      const found = typeof entry.matches === 'number' ? entry.matches + (entry.matches === 1 ? ' match' : ' matches') : '';
      return { verb, target: '"' + str(input.pattern || input.glob) + '"' + (where && input.pattern ? ' in ' + where : ''), path: '', detail: found };
    }
    if (kind === 'Web') return { verb, target: webTarget(input), path: '', detail: '' };
    return { verb, target: JSON.stringify(input), max: COMMAND_PREVIEW_CHARS, path: '', detail: '' };
  }

  // Pure: the muted right side of a call row: elapsed time while it runs, +/- counts for edits, the output size
  // ("2 lines"), else the duration. '' when nothing is known. A refused or undecided call says so (`note`).
  function resultText(entry) {
    if (entry.note) return entry.note;
    if (isRunning(entry)) { const d = durationOf(entry); return d === null ? '' : formatDuration(d); }
    const kind = kindOf(entry);
    if (kind === 'Edit' || kind === 'Write') { const p = toolParts(entry); if (p.detail) return p.detail; }
    const output = str(entry.output);
    if (output.trim()) {
      if (RE_SIZE_TEXT.test(output.trim())) return output.trim();
      return Fam.format.count(outputLines(Fam.text.trimEndLines(stripAnsi(output))).length, 'line');
    }
    const d = durationOf(entry);
    return d === null ? '' : formatDuration(d);
  }

  const STATUS_WORD = { running: 'running', failed: 'failed', error: 'failed' };

  function shellSummary(entry, max) {
    const shell = Fam.lib.system && Fam.lib.system.shellMode;
    const cmd = shell ? shell.parseInput(entry.text) : null;
    if (cmd !== null) return 'Shell: ' + clip(cmd, max);
    return shell && shell.parseOutput(entry.text) ? 'Shell output' : '';
  }

  // Pure: one-line plain text for a transcript entry (notifications, search hits, live-region announcements).
  function summarize(entry) {
    const max = SUMMARY_MAX_CHARS;
    switch (entry.type) {
      case 'user': return shellSummary(entry, max) || 'You: ' + clip(entry.text, max);
      case 'assistant': return (entry.error ? 'Error: ' : 'Assistant: ') + clip(entry.text, max);
      case 'error': return 'Error: ' + clip(entry.text, max);
      case 'steps': return str(entry.label) || Fam.format.count(entry.count || 0, 'step');
      case 'thinking': return 'Thinking';
      case 'tool': {
        const p = toolParts(entry);
        const status = entry.note ? entry.note.toLowerCase() : STATUS_WORD[entry.status];
        return [p.verb, p.target + p.detail].join(' ').trim() + (status ? ' \u00b7 ' + status : '');
      }
      case 'diff': return 'Diff of ' + str(entry.path);
      case 'image': return 'Image ' + (entry.name || Fam.path.basename(str(entry.path)));
      case 'system': return clip(entry.text, max);
      case 'compaction': return compactionText(entry);
      case 'subagent': { const a = agentParts(entry); return 'Agent \u00b7 ' + a.type + ' \u00b7 ' + a.task; }
      case 'unknown': return 'Unsupported item: ' + Fam.text.truncate(str(entry.recordType || entry.rawType), UNKNOWN_TYPE_MAX_CHARS);
      case 'large': return 'Large item (' + Fam.format.bytes(entry.bytes || 0) + ')';
      case 'card': return 'Card';
      case 'workflow': return 'Workflow ' + str(entry.runId);
      default: return 'Unsupported item: ' + Fam.text.truncate(str(entry.type), UNKNOWN_TYPE_MAX_CHARS);
    }
  }

  // Pure: normalised view of a subagent entry. Accepts `agentType`|`agent`, `title`|`text`, `children`|`tools`,
  // `toolCount`|children|`steps`, and `status` 'running'|'done'|'failed'|'error'.
  function agentParts(entry) {
    const children = Array.isArray(entry.children) ? entry.children : (Array.isArray(entry.tools) ? entry.tools : []);
    const count = typeof entry.toolCount === 'number' ? entry.toolCount : (children.length || entry.steps || 0);
    return {
      id: str(entry.agentId || entry.id),
      type: str(entry.agentType || entry.agent || 'Agent'),
      task: str(entry.title || entry.text || ''),
      status: entry.status || 'done',
      tools: count,
      durationMs: durationOf(entry),
      children,
    };
  }

  // An assistant message or an error item: the transcript's text answers that are announced once.
  const isAnswer = (entry) => entry.type === 'assistant' || entry.type === 'error';

  Object.assign(chat, { parseDiff, makeUnifiedDiff, groupSteps, entryKey, summarize, formatDuration, groupSummary, groupStat, groupHeader, workingVerb, resultText });

  // ===== Environment, defaults, small DOM helpers ===============================================================
  const FILE_ROUTE_QUERY = '?mode=preview';
  const COPIED_ANNOUNCE = 'Copied';
  const SYSTEM_ICON = { moved: 'sync', cd: 'folder', note: 'info', info: 'info', attached: 'device-mobile', stopped: 'circle-slash', rewound: 'history', 'folder-added': 'new-folder' };
  const SEND_STATES = {
    sending: { icon: 'loading~spin', text: 'Sending' },
    queued: { icon: 'watch', text: 'Queued' },
    sent: { icon: 'check', text: 'Sent' },
    failed: { icon: 'error', text: 'Not sent' },
    'queued-offline': { icon: 'cloud-upload', text: 'Will send when connected' },
  };
  const THUMB_ICON_SIZE = 32;
  const CHIP_ICON_SIZE = 14;
  const RE_LOCAL_IMAGE = /^data:image\/(png|jpeg|gif|webp);base64,/i;
  const RE_HAS_SCHEME = /^[a-z][a-z0-9+.-]*:/i;

  const sr = (text) => h('span', { class: 'fam-sr-only' }, text);
  const announce = (text, politeness) => { if (Fam.a11y && Fam.a11y.announce) Fam.a11y.announce(text, politeness || 'polite'); };
  const toast = (text) => { if (Fam.ui && Fam.ui.toast) Fam.ui.toast({ text }); };
  const textButton = (label, onClick) => Fam.ui.button({ label, variant: 'text', onClick });

  const DEFAULT_HANDLERS = {
    openFile(p) {
      if (!Fam.router || !p.sessionId) { toast('Opens ' + p.path); return; }
      const line = p.line ? '&line=' + p.line : '';
      Fam.router.go('#/file/' + p.sessionId + '/' + Fam.b64.encode(p.path) + FILE_ROUTE_QUERY + line);
    },
    openImage() { toast('The image viewer opens here'); },
    openChatImage() { toast('The image viewer opens here'); },
    openLink(url, raw) { Fam.lib.system.replyLinks.showWeb(url, raw); },
    messageMenu() { toast('Rewind, fork, edit and copy open here'); },
    openWorkflow(p) { if (Fam.ui && Fam.ui.open) Fam.ui.open('SC-98', p); },
    openAgent(p) { if (Fam.bus) Fam.bus.emit('chat:agent:open', p); },
    openSession(sessionId) { if (Fam.router) Fam.router.go('#/session/' + sessionId + '/chat'); },
    openLarge(entry, sessionId) { Fam.ui.open('SC-103', { title: 'Large item', bytes: entry.bytes || 0, preview: str(entry.preview), sessionId }); },
    retry() { toast('Retrying'); },
    cancelSend() { toast('Sending cancelled'); },
    renderCard() { return null; },
    compactNow() { toast('Compacts the conversation'); },
    announce,
  };

  function memoryState() {
    const open = new Map();
    return { isOpen: (key) => open.get(key) === true, setOpen: (key, value) => { open.set(key, Boolean(value)); } };
  }

  // Expanded/collapsed flags kept in the store so they survive re-render, fold and reset. Cost: O(flags) per write.
  function storeExpandState(store, path) {
    const read = () => store.get(path) || {};
    return {
      isOpen: (key) => read()[key] === true,
      setOpen: (key, value) => { store.set(path, Object.assign({}, read(), { [key]: Boolean(value) })); },
    };
  }

  // The renderers' shared environment: {sessionId, handlers (defaults filled), state, splitDiff}.
  function makeEnv(opts) {
    const o = opts || {};
    return {
      sessionId: o.sessionId || '',
      handlers: Object.assign({}, DEFAULT_HANDLERS, o.handlers || {}),
      state: o.state || memoryState(),
      splitDiff: Boolean(o.splitDiff),
      focus: false,
      held: new Set(), // the ids of the calls that wait for the person (createTranscript)
    };
  }

  function copyText(text) {
    const fallback = () => {
      const area = h('textarea', { class: 'fam-sr-only', 'aria-hidden': 'true', readonly: true }, text);
      document.body.append(area);
      area.select();
      let ok = false;
      try { ok = document.execCommand('copy'); } catch (e) { ok = false; }
      area.remove();
      return ok;
    };
    if (navigator.clipboard && navigator.clipboard.writeText) {
      return navigator.clipboard.writeText(text).then(() => true, () => fallback());
    }
    return Promise.resolve(fallback());
  }

  // A button that opens a file at an optional line. Shows the path with visible escapes for hidden characters.
  function pathButton(path, env, o) {
    const opts = o || {};
    const line = opts.line || 0;
    const shown = Fam.text.safe(path) + (line ? ':' + line : '');
    return h('button', {
      type: 'button',
      class: 'fam-tx-path',
      aria: { label: 'Open ' + shown },
      on: { click: () => env.handlers.openFile({ path, line, sessionId: env.sessionId, source: opts.source || 'path' }) },
    }, Fam.icons.file(Fam.path.basename(str(path)), { size: CHIP_ICON_SIZE }), h('span', { class: 'fam-tx-path__text' }, shown));
  }

  const labelled = (label, node) => h('div', { class: 'fam-tx-field' }, h('div', { class: 'fam-tx-field-label' }, label), node);

  const rowClass = (cls, bare) => (bare ? [] : ['fam-tx-row']).concat(cls);

  // An expandable row. `parts`: {cls, lead: Node[] (inside the toggle), after: Node[] (siblings of the toggle),
  // label (accessible name), build: (close) => Node|null (called once, on first open; `close` collapses the row),
  // bare (timeline style, no `.fam-tx-row`), toggleCls, forceOpen (open and persisted while true), startOpen (open in this drawing only)}.
  // State lives in env.state under key.
  function collapsible(env, key, parts) {
    const bodyId = Fam.id('fam-tx-body');
    const body = h('div', { class: 'fam-tx-body', id: bodyId, hidden: true });
    const toggle = h('button', {
      type: 'button',
      class: parts.toggleCls || 'fam-tx-toggle',
      title: parts.title === undefined ? undefined : Fam.text.safe(parts.title),
      aria: { expanded: 'false', controls: bodyId, label: Fam.text.safe(parts.label) },
    }, parts.lead, h('span', { class: 'fam-tx-chev' }, Fam.icon('chevron-right')));
    let built = false;
    const setOpen = (open) => {
      toggle.setAttribute('aria-expanded', String(open));
      body.hidden = !open;
      if (open && !built) { built = true; const node = parts.build(close); if (node) body.append(node); }
    };
    function close() { setOpen(false); env.state.setOpen(key, false); toggle.focus(); }
    toggle.addEventListener('click', () => {
      const open = toggle.getAttribute('aria-expanded') !== 'true';
      setOpen(open);
      env.state.setOpen(key, open);
    });
    if (parts.forceOpen && !env.state.isOpen(key)) env.state.setOpen(key, true);
    setOpen(env.state.isOpen(key) || Boolean(parts.startOpen));
    return h('div', { class: rowClass(parts.cls, parts.bare), dataset: parts.dataset }, h('div', { class: 'fam-tx-head' }, toggle, parts.after), body);
  }

  const staticRow = (cls, lead, after, dataset, bare) => h('div', { class: rowClass(cls, bare), dataset }, h('div', { class: 'fam-tx-head' }, h('span', { class: bare ? 'fam-tx-tstatic' : 'fam-tx-toggle fam-tx-toggle-static' }, lead), after));

  // ===== Truncated blocks (output, code, diff) ==================================================================
  // Paints `paint(limit)` into `host` with a "Show all" button when `total` lines exceed `max`. The expanded flag lives in env.state
  // under `${key}:more`. O(rendered lines). A list that can run to very many elements uses `paged` instead.
  function truncated(env, key, total, max, paint) {
    const host = h('div', { class: 'fam-tx-trunc' });
    let shown = env.state.isOpen(key + ':more') ? total : Math.min(total, max);
    const render = () => {
      Fam.clear(host);
      host.append(paint(shown));
      if (shown < total) {
        const more = textButton('Show all', () => { shown = total; env.state.setOpen(key + ':more', true); render(); });
        more.setAttribute('aria-label', 'Show all ' + Fam.format.count(total, 'line'));
        host.append(more);
      }
    };
    render();
    return host;
  }

  // A long list drawn a page at a time into `into`. Each page is appended and never drawn again, so "Show more" costs one page.
  // list = {total, unit, all (the last button's text, "Show all"), end(from) -> where the page from `from` stops, draw(from, to) -> Node[]
  // (empty when it places the nodes itself)}. The expanded flag lives in env.state under `${key}:more`: a redraw brings two pages back.
  function paged(env, key, into, list) {
    const host = h('div', { class: 'fam-tx-trunc' }, into);
    let shown = 0;
    const more = textButton('', () => { env.state.setOpen(key + ':more', true); add(); });
    const add = () => {
      const to = list.end(shown);
      into.append(...list.draw(shown, to));
      shown = to;
      const rest = list.total - shown;
      if (rest <= 0) {
        const focused = document.activeElement === more;
        more.remove();
        if (focused) { if (!into.hasAttribute('tabindex')) into.tabIndex = -1; into.focus({ preventScroll: true }); }
        return;
      }
      const next = list.end(shown) - shown;
      const some = rest > next;
      const text = some ? 'Show ' + next + ' more ' + list.unit + 's' : list.all || 'Show all';
      more.textContent = text;
      more.setAttribute('aria-label', some ? text + ' of ' + Fam.format.count(list.total, list.unit) : 'Show all ' + Fam.format.count(list.total, list.unit));
    };
    host.append(more);
    add();
    if (env.state.isOpen(key + ':more') && shown < list.total) add();
    return host;
  }

  // ===== Code ====================================================================================================
  // A code block. A reply's block is system-09's (header, wrap, links, every line); `bare` is the block inside a tool row or a preview.
  // Hidden/bidi characters are made visible. opts: {lang, bare, maxLines, env, key}. `key` (with env.state) persists "Show all".
  function renderCode(text, opts) {
    const o = opts || {};
    const env = o.env || makeEnv();
    if (!o.bare) return Fam.lib.system.codeBlock.render(str(text), { info: o.info || o.lang, env, key: o.key });
    const lines = splitLines(Fam.text.prose(str(text)));
    const lang = str(o.lang);
    // Only the shown lines are read; the whole of a long text is coloured as it comes into view (system-09).
    const body = truncated(env, o.key || Fam.id('fam-tx-code'), lines.length, o.maxLines || CODE_MAX_LINES,
      (limit) => Fam.lib.system.codeBlock.pre(lines.slice(0, limit).join('\n'), { lang, label: 'Code' + (lang ? ', ' + lang : '') }));
    return h('figure', { class: 'fam-tx-code fam-tx-code-bare' }, body);
  }

  // Tool output: terminal colours are drawn (system-09), a mark stands for any other escape sequence, hidden characters visible, cut at
  // TOOL_OUTPUT_MAX_LINES with "Show all".
  function renderOutput(text, env, key) {
    const { ansi, codeBlock: block } = Fam.lib.system;
    const coloured = ansi.has(str(text));
    const lines = coloured ? ansi.lines(str(text)) : outputLines(ansi.plain(str(text))).map(Fam.text.prose);
    const pre = h('pre', { class: 'fam-tx-pre fam-tx-out', tabindex: '0', role: 'group', aria: { label: 'Output' } });
    return truncated(env, key, lines.length, TOOL_OUTPUT_MAX_LINES, (limit) => {
      const shown = lines.slice(0, limit);
      return block.fillLines(pre, shown, coloured ? block.ansiLine : block.textLine);
    });
  }

  // ===== Diff ====================================================================================================
  const SIGN = { add: '+', del: '\u2212', ctx: ' ' };
  const SIGN_WORD = { add: 'added ', del: 'removed ', ctx: '' };

  function wordContent(text, range) {
    if (!range) return Fam.text.safe(text);
    return [Fam.text.safe(text.slice(0, range[0])), h('mark', { class: 'fam-tx-word' }, Fam.text.safe(text.slice(range[0], range[1]))), Fam.text.safe(text.slice(range[1]))];
  }

  const numCell = (n) => h('span', { class: 'fam-tx-no', 'aria-hidden': 'true' }, n ? String(n) : '');

  function unifiedLine(line, range) {
    return h('div', { class: 'fam-tx-dl', dataset: { kind: line.kind } },
      numCell(line.oldNo), numCell(line.newNo),
      h('span', { class: 'fam-tx-sign', 'aria-hidden': 'true' }, SIGN[line.kind]), sr(SIGN_WORD[line.kind]),
      h('span', { class: 'fam-tx-dtext' }, wordContent(line.text, range)));
  }

  function splitCell(line, range, side) {
    if (!line) return h('div', { class: 'fam-tx-dcell', dataset: { kind: 'empty' }, 'aria-hidden': 'true' });
    return h('div', { class: 'fam-tx-dcell', dataset: { kind: line.kind } },
      numCell(side === 'old' ? line.oldNo : line.newNo),
      h('span', { class: 'fam-tx-sign', 'aria-hidden': 'true' }, SIGN[line.kind]), sr(SIGN_WORD[line.kind]),
      h('span', { class: 'fam-tx-dtext' }, wordContent(line.text, range)));
  }

  // The rows of one hunk as functions that draw them, so that only the shown ones are compared word by word and built.
  function hunkRows(hunk, split) {
    const rows = [];
    pairHunk(hunk.lines).forEach((row) => {
      if (row.type === 'ctx') {
        rows.push(() => (split ? h('div', { class: 'fam-tx-dsplit' }, splitCell(row.line, null, 'old'), splitCell(row.line, null, 'new')) : unifiedLine(row.line, null)));
        return;
      }
      const ranges = (i) => (row.dels[i] && row.adds[i] ? wordRanges(row.dels[i].text, row.adds[i].text) : null);
      if (!split) {
        row.dels.forEach((line, i) => rows.push(() => { const r = ranges(i); return unifiedLine(line, r && r.old); }));
        row.adds.forEach((line, i) => rows.push(() => { const r = ranges(i); return unifiedLine(line, r && r.neu); }));
        return;
      }
      const count = Math.max(row.dels.length, row.adds.length);
      for (let i = 0; i < count; i += 1) {
        rows.push(() => {
          const r = ranges(i);
          return h('div', { class: 'fam-tx-dsplit' }, splitCell(row.dels[i], r && r.old, 'old'), splitCell(row.adds[i], r && r.neu, 'new'));
        });
      }
    });
    return rows;
  }

  // Every row of the parsed hunks; a hunk header comes with the hunk's first row. O(lines), nothing is built yet.
  function diffRows(parsed, split) {
    const rows = [];
    parsed.hunks.forEach((hunk) => {
      const own = hunkRows(hunk, split);
      if (hunk.header) {
        const header = () => h('div', { class: 'fam-tx-dh' }, Fam.text.safe(hunk.header));
        const first = own[0];
        if (first) own[0] = () => [header(), first()]; else own.push(header);
      }
      own.forEach((row) => rows.push(row));
    });
    return rows;
  }

  // The diff body: `first` rows (the tool row's preview), then DIFF_PAGE_LINES at a time.
  function diffBody(env, key, scroll, rows, first) {
    Fam.clear(scroll);
    return paged(env, key, scroll, {
      total: rows.length, unit: 'line',
      end: (from) => Math.min(rows.length, from + (from ? DIFF_PAGE_LINES : first)),
      draw: (from, to) => [].concat(...rows.slice(from, to).map((row) => row())),
    });
  }

  // Unified diff -> block with file-name tap target, +/- counts, wrap toggle and optional side-by-side.
  // opts: {path, split, wrap = true, allowSplit, maxLines, hidePath, env, key}
  function renderDiff(text, opts) {
    const o = opts || {};
    const env = o.env || makeEnv(o.onOpenFile ? { handlers: { openFile: o.onOpenFile } } : null);
    const key = o.key || Fam.id('fam-tx-diff');
    const parsed = parseDiff(text);
    const root = h('figure', { class: 'fam-tx-diff', dataset: { wrap: o.wrap === false ? 'off' : 'on', mode: o.split ? 'split' : 'unified' } });
    const scroll = h('div', { class: 'fam-tx-dbody', tabindex: '0', role: 'group', aria: { label: 'Diff' + (o.path ? ' of ' + Fam.text.safe(o.path) : '') } });
    const paintBody = () => diffBody(env, key, scroll, diffRows(parsed, root.dataset.mode === 'split'), o.maxLines || DIFF_PAGE_LINES);
    let body = paintBody();

    const wrapButton = h('button', { type: 'button', class: 'fam-tx-iconbtn', aria: { label: 'Wrap long lines', pressed: String(o.wrap !== false) } }, Fam.icon('word-wrap'));
    wrapButton.addEventListener('click', () => {
      const on = root.dataset.wrap !== 'on';
      root.dataset.wrap = on ? 'on' : 'off';
      wrapButton.setAttribute('aria-pressed', String(on));
    });
    const splitButton = o.allowSplit ? h('button', { type: 'button', class: 'fam-tx-iconbtn', aria: { label: 'Side by side', pressed: String(Boolean(o.split)) } }, Fam.icon('split-horizontal')) : null;
    if (splitButton) {
      splitButton.addEventListener('click', () => {
        const on = root.dataset.mode !== 'split';
        root.dataset.mode = on ? 'split' : 'unified';
        splitButton.setAttribute('aria-pressed', String(on));
        const next = paintBody();
        body.replaceWith(next);
        body = next;
      });
    }
    const counts = h('span', { class: 'fam-tx-counts' }, h('span', { class: 'fam-tx-plus' }, '+' + parsed.added), ' ', h('span', { class: 'fam-tx-minus' }, '\u2212' + parsed.removed));
    const pathNode = o.path && !o.hidePath ? pathButton(o.path, env, { line: parsed.firstChangeLine, source: 'diff' }) : null;
    const head = h('figcaption', { class: 'fam-tx-diff-head' }, pathNode ? null : Fam.icon('diff'), pathNode, counts, h('span', { class: 'fam-tx-spacer' }), wrapButton, splitButton);
    root.append(head, body);
    return root;
  }

  // ===== Markdown -> DOM =========================================================================================
  const plainText = (nodes) => nodes.map((n) => (n.t === 'text' || n.t === 'code' ? n.v : (n.c ? plainText(n.c) : (n.label ? plainText(n.label) : '')))).join('');

  /** A path the reply named that exists on the computer: the chip opens the viewer, a long press offers more (system-08). */
  function replyPath(hit, env, label) {
    const links = Fam.lib.system.replyLinks;
    const button = links.bind(pathButton(hit.path, env, { line: hit.line || 0 }), links.targetOf({ type: 'path', path: hit.path, line: hit.line || 0 }, env));
    return label ? h('span', { class: 'fam-tx-linkwrap' }, label + ' ', button) : button;
  }

  const existing = (hit, env) => (hit && env.paths && env.paths.find(hit.path) ? hit : null);

  function linkNode(node, env) {
    const label = node.label ? plainText(node.label) : '';
    const url = safeUrl(node.url);
    if (!url.ok) {
      // `[x](docs/a.md)` is a path, not an address: a link when the file is there.
      const local = existing(Fam.vendor.paths.linkPathOf(node.url), env);
      if (local) return replyPath(local, env, label && label !== node.url ? Fam.text.prose(label) : '');
      return h('span', { class: 'fam-tx-unsafe' }, (label ? Fam.text.prose(label) + ' ' : '') + '(' + url.display + ', link blocked)');
    }
    const sameAsTarget = !label || label.trim() === node.url.trim() || label.trim() === url.href;
    const text = sameAsTarget ? url.display : Fam.text.prose(label) + ' (' + url.display + ')';
    const button = h('button', { type: 'button', class: 'fam-tx-link fam-rl', aria: { label: 'Link: ' + text }, on: { click: () => env.handlers.openLink(url.href, node.url) } }, text);
    return h('span', { class: 'fam-tx-linkwrap' },
      Fam.lib.system.replyLinks.bind(button, { type: 'web', url: url.href }),
      url.idn ? h('span', { class: 'fam-tx-idn', title: 'Internationalised domain name, shown in its ASCII form' }, Fam.icon('warning'), sr('Internationalised domain name')) : null);
  }

  /** A run of prose: hidden characters visible, each existing path in it a link. */
  function textNodes(value, env) {
    const text = Fam.text.prose(value);
    const links = Fam.lib.system.replyLinks;
    const found = env.paths ? links.hits(text, env.paths) : [];
    return found.length ? links.weave([{ text, node: (part) => document.createTextNode(part) }], found, env) : text;
  }

  function inlineNodes(nodes, env) {
    return nodes.map((n) => {
      switch (n.t) {
        case 'text': return textNodes(n.v, env);
        case 'br': return h('br');
        case 'strong': return h('strong', null, inlineNodes(n.c, env));
        case 'em': return h('em', null, inlineNodes(n.c, env));
        case 'del': return h('del', null, inlineNodes(n.c, env));
        case 'link': return linkNode(n, env);
        case 'image': return h('span', { class: 'fam-tx-imgtext' }, '[image: ' + Fam.text.prose(n.alt) + '] ' + safeUrl(n.url).display);
        case 'math': return Fam.lib.system.reply.math(n.v, n.display, env.formulaBudget);
        case 'code': {
          const hit = existing(env.paths && Fam.vendor.paths.codePathOf(n.v), env);
          return hit ? replyPath(hit, env) : h('code', { class: 'fam-tx-ic' }, Fam.text.prose(n.v));
        }
        default: return '';
      }
    });
  }

  const HEADING_TAG_OFFSET = 2;         // transcript headings start at h3: h1 is the app bar, h2 the pane
  const HEADING_TAG_MAX = 6;

  // GFM table -> chat-20 (bar with copy, sideways-scrolling table, "Show all N rows" past 50 rows). Once one drawing (header and rows
  // together) has spent renderCost.TABLE_DRAW_WEIGHT on cell markup, its remaining cells show their Markdown source: nothing is left out.
  // Its first drawing is part of the reply's and shares its formula budget; each further one the user asks for has its own.
  function tableNode(b, env, key) {
    const cost = Fam.lib.system.renderCost;
    let spent = 0;
    let drawing = env;
    let began = false;
    const begin = () => {
      spent = 0;
      if (began) drawing = Object.assign({}, env, { formulaBudget: cost.budget() });
      began = true;
    };
    const cell = (text) => {
      if (spent < cost.TABLE_DRAW_WEIGHT) {
        const nodes = parseInline(text);
        spent += cost.inline(nodes);
        if (spent <= cost.TABLE_DRAW_WEIGHT) return inlineNodes(nodes, drawing);
      }
      return Fam.text.prose(text);
    };
    return chat.tables.render(b, env, {
      key, paged, copy: copyText, begin, inline: cell, plain: (text) => plainText(parseInline(text)),
    });
  }

  // The rows of a CSV or TSV block: the same table, its cells never read as Markdown.
  function tableView(block, env, key) {
    return chat.tables.render(block, env || makeEnv(), { key, paged, copy: copyText, inline: (text) => Fam.text.prose(text), plain: (text) => text });
  }

  // A piece of a block that renderCost cut: it joins the piece above (no gap, no second mark or title).
  const contClass = (b) => (b.cont ? 'fam-tx-cont' : null);

  const ALERTS = Object.freeze({ note: ['info', 'Note'], tip: ['lightbulb', 'Tip'], important: ['report', 'Important'], warning: ['warning', 'Warning'], caution: ['error', 'Caution'] });

  function alertNode(b, env) {
    const [icon, title] = ALERTS[b.kind];
    return h('div', { class: ['fam-alert', contClass(b)], role: 'note', dataset: { kind: b.kind } },
      b.cont ? null : h('p', { class: 'fam-alert__title' }, Fam.icon(icon, { size: 16 }), title), blockNodes(b.c, env, false));
  }

  // A fence is a preview box when its format is drawn, else source. `key` keeps the fold, the wrap and the chosen view.
  function fenceNode(b, env, key) {
    const reply = Fam.lib.system.reply;
    const kind = reply.kindOf(b.info, b.text);
    return kind ? reply.box(kind, b.text, { env, key }) : Fam.lib.system.codeBlock.render(b.text, { info: b.info, env, key });
  }

  function listItemNode(item, env) {
    const kids = item.c.length === 1 && item.c[0].t === 'p' ? inlineNodes(item.c[0].c, env) : blockNodes(item.c, env, true);
    const mark = item.checked === null ? null : h('span', { class: 'fam-tx-taskmark' }, Fam.icon(item.checked ? 'check' : 'circle-outline'), sr(item.checked ? 'Done: ' : 'To do: '));
    return h('li', { class: [item.checked === null ? null : 'fam-tx-task', contClass(item)] }, mark, kids);
  }

  // `offset`: the index of the first block when it is not the start of the reply, so that keys stay unique across pages.
  function blockNodes(blocks, env, tight, offset) {
    return blocks.map((b, i) => {
      const key = env.mdKey ? env.mdKey + ':' + (b.t === 'table' ? 't' : 'c') + ((offset || 0) + i) : undefined;
      switch (b.t) {
        case 'h': return h('h' + Math.min(b.level + HEADING_TAG_OFFSET, HEADING_TAG_MAX), { class: 'fam-tx-h fam-tx-h' + b.level }, inlineNodes(b.c, env));
        case 'p': return tight && i === 0 ? inlineNodes(b.c, env) : h('p', { class: ['fam-tx-p', contClass(b)] }, inlineNodes(b.c, env));
        case 'list': return h(b.ordered ? 'ol' : 'ul', { class: ['fam-tx-mdlist', contClass(b)], start: b.ordered && b.start !== 1 ? b.start : null }, b.items.map((item) => listItemNode(item, env)));
        case 'quote': return h('blockquote', { class: ['fam-tx-quote', contClass(b)] }, blockNodes(b.c, env, false));
        case 'hr': return h('hr', { class: 'fam-tx-hr' });
        case 'alert': return alertNode(b, env);
        case 'math': return Fam.lib.system.reply.math(b.v, true, env.formulaBudget);
        case 'code': return fenceNode(b, env, key);
        case 'table': return tableNode(b, env, key);
        default: return '';
      }
    }).flat();
  }

  // Markdown subset -> DocumentFragment. Raw HTML and remote images are shown as text; links show the full target.
  function renderMarkdown(text, handlers, sessionId) {
    return mdFragment(text, makeEnv({ handlers, sessionId }));
  }

  // Each drawing of a reply asks again which paths exist (one stat per path), so a file made or removed since is seen.
  // A long reply is drawn a page at a time (renderCost: at most 200 blocks and about 50 ms of drawing; a large block is cut into pieces).
  // Parsing is O(length), the page holds O(shown) nodes, and no reply is cut off.
  function mdFragment(text, env) {
    const drawing = Object.assign({}, env, { paths: Fam.lib.system.replyLinks.resolver(env.sessionId) });
    const cost = Fam.lib.system.renderCost;
    const units = cost.units(parseMarkdown(text));
    // The formulas of one page share one budget of what they may produce; the first page takes the budget of the drawing it is part of.
    const first = env.formulaBudget || cost.budget();
    const draw = (from, to) => blockNodes(units.slice(from, to).map((u) => u.block), Object.assign({}, drawing, { formulaBudget: from ? cost.budget() : first }), false, from);
    const frag = document.createDocumentFragment();
    if (cost.pageEnd(units, 0) === units.length) frag.append(...draw(0, units.length));
    else {
      frag.append(paged(drawing, (env.mdKey || Fam.id('fam-tx-md')) + ':blocks', h('div'), {
        total: units.length, unit: 'block', end: (from) => cost.pageEnd(units, from),
        // An appended page that is off screen is not laid out again when the next one is added.
        draw: (from, to) => (from ? [h('div', { class: 'fam-tx-page' }, draw(from, to))] : draw(from, to)),
      }));
    }
    return frag;
  }

  // ===== Transcript items ========================================================================================
  const timeOf = (ts) => Fam.format.time(ts);

  function sendState(entry) {
    const s = SEND_STATES[entry.send];
    const progress = entry.send === 'sending' && typeof entry.sendProgress === 'number' ? ' ' + Math.round(entry.sendProgress * 100) + ' %' : '';
    return s ? h('span', { class: 'fam-tx-send', dataset: { send: entry.send } }, Fam.icon(s.icon), s.text + progress) : null;
  }

  function mentionNodes(text, env, budget) {
    const out = [];
    const re = /(^|\s)@(?:"([^"\n]+)"|(\S+))/g; // @"path with spaces" (US-031.2) or @path
    let last = 0;
    let m = re.exec(text);
    while (m && budget.chips > 0) {
      budget.chips -= 1;
      const start = m.index + m[1].length;
      out.push(Fam.text.safe(text.slice(last, start + 1)), pathButton(m[2] !== undefined ? m[2] : m[3], env));
      last = m.index + m[0].length;
      m = re.exec(text);
    }
    out.push(Fam.text.safe(text.slice(last)));
    return out;
  }

  // Lines that start with ">" are quote blocks (nested ones too); Copy keeps the ">". No blank line is added around them.
  // `budget` = {chips, quotes}: what a message may still draw as elements; past it the rest of the text shows as written.
  function userNodes(text, env, depth, budget) {
    const lines = str(text).split('\n');
    const groups = [];
    lines.forEach((line, from) => {
      const quoted = depth < MAX_NESTING && RE_QUOTE.test(line);
      const last = groups[groups.length - 1];
      const value = quoted ? RE_QUOTE.exec(line)[1] : line;
      if (last && last.quoted === quoted) last.lines.push(value); else groups.push({ quoted, from, lines: [value] });
    });
    const out = [];
    for (const g of groups) {
      if (!g.quoted) out.push(...mentionNodes(g.lines.join('\n'), env, budget));
      else if (budget.quotes > 0) {
        budget.quotes -= 1;
        out.push(h('blockquote', { class: 'fam-tx-uquote' }, userNodes(g.lines.join('\n'), env, depth + 1, budget)));
      } else {
        out.push(Fam.text.safe(lines.slice(g.from).join('\n')));
        break;
      }
    }
    return out;
  }

  const attachmentChips = (entry) => (Array.isArray(entry.attachments) && entry.attachments.length
    ? h('div', { class: 'fam-tx-chips' }, entry.attachments.map((a, i) => h('span', { class: 'fam-tx-chip' }, Fam.icons.file(str(a.name || 'image.png'), { size: CHIP_ICON_SIZE }), Fam.text.safe(str(a.label || a.name || 'Image ' + (i + 1))))))
    : null);

  // H-04 (US-190): a sent image is a 56 dp thumbnail and its file name; a tap opens the viewer. A token without a known picture draws nothing.
  function imageTiles(entry, env) {
    const images = Fam.lib.system && Fam.lib.system.images;
    const items = images ? images.tiles(entry) : [];
    if (!items.length) return null;
    return h('div', { class: 'fam-tx-imgtiles' }, items.map((item) => h('button', {
      type: 'button', class: 'fam-tx-imgtile', aria: { label: 'Open image ' + Fam.text.safe(item.name) + ', ' + images.tokenOf(item.n) },
      on: { click: () => env.handlers.openChatImage({ sessionId: env.sessionId, entryId: entry.id, n: item.n }) },
    }, h('img', { class: 'fam-tx-imgtile__thumb', src: images.thumbSrc(item), alt: '', width: 56, height: 56 }),
    h('span', { class: 'fam-tx-imgtile__name' }, Fam.text.safe(item.name)))));
  }

  // Right-aligned bubble (attachment chips inside, above the text), a muted undo button on its left that opens the
  // rewind/fork/edit/copy menu (handlers.messageMenu), and the time, tag and send state below the bubble.
  function renderUser(entry, env) {
    const menu = h('button', {
      type: 'button', class: 'fam-tx-undo', aria: { label: 'Message actions', haspopup: 'menu' },
      on: { click: (ev) => env.handlers.messageMenu(entry, ev.currentTarget) },
    }, Fam.icon('discard'));
    const bubble = h('div', { class: 'fam-tx-bubble' }, sr('You: '), attachmentChips(entry), imageTiles(entry, env), userNodes(Fam.lib.system.images.parse(entry).text, env, 0, { chips: MENTION_CHIPS, quotes: QUOTE_BLOCKS }));
    const meta = h('div', { class: 'fam-tx-meta' },
      entry.rewound ? h('span', { class: 'fam-tx-tag' }, Fam.icon('history'), 'Rewound') : null,
      entry.fromComputer ? h('span', { class: 'fam-tx-tag' }, Fam.icon('remote'), 'from computer') : null,
      sendState(entry),
      entry.send === 'failed' ? textButton('Retry', () => env.handlers.retry(entry)) : null,
      entry.send === 'failed' ? Fam.lib.system.problemReport.entryButton('send.failed') : null,
      entry.send === 'sending' && typeof entry.sendProgress === 'number' ? textButton('Cancel', () => env.handlers.cancelSend(entry)) : null);
    // The time stands above the bubble (familiar-vscode F-114); what happened to the message stays below it.
    const time = entry.ts ? h('time', { class: 'fam-tx-time fam-tx-time--above' }, timeOf(entry.ts)) : null;
    return h('div', { class: 'fam-tx-user' }, time, h('div', { class: 'fam-tx-urow' }, menu, bubble), meta.childNodes.length ? meta : null);
  }

  // The CLI's own words when the conversation no longer fits; the row then offers the compaction that makes room.
  const TOO_LONG = /^prompt is too long\b/i;

  function errorNodes(text, env) {
    const nodes = [Fam.icon('error'), h('span', null, Fam.text.prose(text))];
    if (TOO_LONG.test(text)) nodes.push(textButton('Compact now', () => env.handlers.compactNow()));
    return nodes;
  }

  function renderAssistant(entry, env) {
    const text = str(entry.text);
    const failed = Boolean(entry.error) || entry.type === 'error';
    const root = h('div', { class: ['fam-tx-assistant', failed ? 'fam-tx-error' : null], aria: { busy: entry.streaming ? 'true' : null } }, sr(failed ? 'Error: ' : 'Assistant: '));
    if (failed) root.append(...errorNodes(text, env));
    // While it is written a reply is its lines as they are; the finished one is formatted once (O(length) per step).
    else if (entry.streaming) root.append(h('div', { class: 'fam-tx-streaming' }, Fam.text.prose(text)));
    else {
      // The decision digest (system-17/18): the fence of a main-thread reply becomes rows; the text around it stays Markdown.
      const digest = Fam.lib.system && Fam.lib.system.digestUi ? Fam.lib.system.digestUi.parts(entry, env) : null;
      const formulaBudget = Fam.lib.system.renderCost.budget(); // one for all the segments of this reply
      if (digest) digest.forEach((p, i) => root.append(p.node || mdFragment(p.md, Object.assign({}, env, { formulaBudget, mdKey: entryKey(entry) + ':g' + i }))));
      else root.append(mdFragment(text, Object.assign({}, env, { mdKey: entryKey(entry) })));
    }
    if (entry.streaming) root.append(h('span', { class: 'fam-tx-caret', 'aria-hidden': 'true' }));
    return root;
  }

  // The focus view has its own open state, so it starts with everything closed and leaves the full view as it was.
  const viewKey = (env, key) => (env.focus ? key + ':focus' : key);

  // A diff of its own in the focus view: one line that opens into the diff.
  function renderDiffLine(entry, env) {
    const name = Fam.path.basename(str(entry.path)) || 'a file';
    const stat = { added: entry.added || 0, removed: entry.removed || 0 };
    return collapsible(env, viewKey(env, entryKey(entry) + ':line'), {
      cls: ['fam-tx-thinking-row', 'fam-tx-line'],
      lead: [Fam.icon('edit'), h('span', { class: 'fam-tx-verb' }, 'Edited ' + Fam.text.safe(name)), statNode(stat)],
      label: 'Edited ' + Fam.text.safe(name),
      build: () => renderDiff(str(entry.diff), { path: entry.path, env, key: entryKey(entry) + ':diff', allowSplit: env.splitDiff, split: env.splitDiff }),
    });
  }

  function renderThinking(entry, env) {
    return collapsible(env, viewKey(env, entryKey(entry)), {
      cls: ['fam-tx-thinking-row', 'fam-tx-line'],
      lead: [Fam.icon('lightbulb'), h('span', { class: 'fam-tx-verb' }, 'Thinking')],
      label: 'Thinking',
      build: () => h('p', { class: 'fam-tx-thinking' }, Fam.text.prose(str(entry.text))),
    });
  }

  // ----- tool calls as a timeline (S1, S5) -------------------------------------------------------------------
  const diffTextOf = (entry) => {
    const input = toolInput(entry);
    if (entry.diff) return entry.diff;
    if (kindOf(entry) === 'Write') return input.content ? makeUnifiedDiff('', str(input.content)) : '';
    if (isString(input.oldText) || isString(input.newText)) return makeUnifiedDiff(str(input.oldText), str(input.newText), input.line);
    return '';
  };

  const ANSWER_TOOLS = new Set(['AskUserQuestion', 'ExitPlanMode']);
  const isDiffTool = (entry) => kindOf(entry) === 'Edit' || kindOf(entry) === 'Write';
  const STATUS_LABEL = { running: 'running', failed: 'failed', ok: 'done' };
  const statusLabel = (entry, status) => (entry.outcome ? '' : STATUS_LABEL[status]); // its note says what became of it
  // What a held call waits for: its question or its plan, else a permission.
  const heldText = (entry) => (ANSWER_TOOLS.has(entry.tool) ? 'Waiting for your answer' : 'Waiting for permission');

  // 'running' | 'failed' | 'unknown' (nobody told the phone what was decided) | 'ok' (a missing status counts as ok).
  function statusOf(entry) {
    if (isRunning(entry)) return 'running';
    if (isFailed(entry)) return 'failed';
    return entry.outcome === 'unknown' ? 'unknown' : 'ok';
  }

  // The tool's output: file content (highlighted) when a Read returns several lines, otherwise plain output.
  function outputField(entry, env, key) {
    const output = str(entry.output);
    const content = kindOf(entry) === 'Read' && output.indexOf('\n') >= 0;
    const lang = content ? extOf(toolInput(entry).path) : '';
    const node = lang && langOf(lang) ? renderCode(output, { lang, env, key: key + ':out', maxLines: TOOL_OUTPUT_MAX_LINES, bare: true }) : renderOutput(output, env, key + ':out');
    return labelled('Output', node);
  }

  // H-03 (US-189): a hidden-tag block of a tool result is never deleted; it stays reachable, collapsed, under its row.
  const systemNote = (text, env, key) => collapsible(env, key, {
    cls: 'fam-tx-note', lead: [Fam.icon('info', { size: CHIP_ICON_SIZE }), h('span', null, 'System note')], label: 'System note', toggleCls: 'fam-tx-notebtn',
    build: () => h('pre', { class: 'fam-tx-pre fam-tx-out', tabindex: '0' }, Fam.text.safe(text)),
  });

  // What a call was asked to do, character for character: the escapes of the approval cards (chat-03), joiners too, so a control, bidi, tag or carriage
  // return character is seen and nothing restyles or hides a part of a command.
  const verbatim = (text) => chat.cards.escapeText(str(text));
  const monoText = (text) => h('code', { class: 'fam-tx-ic fam-tx-wrapmono' }, verbatim(text));

  // The verbatim input of a call, as labelled fields (labels are read by screen readers only).
  function inputFields(entry, env, key) {
    const input = toolInput(entry);
    const kind = kindOf(entry);
    const fields = [];
    if (input.path) fields.push(labelled('File', pathButton(str(input.path), env, { line: input.line, source: isDiffTool(entry) ? 'diff' : 'tool' })));
    if (kind === 'Bash' && input.command) fields.push(labelled('Command', renderCode(verbatim(input.command), { lang: 'sh', env, key: key + ':cmd', maxLines: TOOL_OUTPUT_MAX_LINES, bare: true })));
    else if (kind === 'Grep') {
      if (input.pattern) fields.push(labelled('Pattern', monoText(input.pattern)));
      if (input.glob) fields.push(labelled('Glob', monoText(input.glob)));
    } else if (kind === 'Web') {
      if (input.url) fields.push(labelled('Address', linkNode({ label: null, url: input.url }, env)));
      if (input.query) fields.push(labelled('Query', monoText(input.query)));
    } else if (!TOOL_ICON[kind] && Object.keys(input).length) {
      fields.push(labelled('Input', renderCode(verbatim(JSON.stringify(input, null, 2)), { lang: 'json', env, key: key + ':in', maxLines: TOOL_OUTPUT_MAX_LINES, bare: true })));
    }
    return fields;
  }

  // The expanded input block: verbatim input, then output (12 lines, then "Show all"). null when empty.
  function toolBody(entry, env) {
    const key = entryKey(entry);
    const kids = inputFields(entry, env, key);
    const diff = isDiffTool(entry) ? diffTextOf(entry) : '';
    if (diff) kids.push(renderDiff(diff, { path: toolInput(entry).path, hidePath: true, env, key: key + ':diff', allowSplit: env.splitDiff, split: env.splitDiff, maxLines: TOOL_OUTPUT_MAX_LINES }));
    const split = Fam.lib.system.transcriptAllow.splitHidden(entry.output);
    const shown = split.notes.length ? Object.assign({}, entry, { output: split.text }) : entry;
    if (shown.output && !(isDiffTool(entry) && RE_COUNTS.test(shown.output))) kids.push(outputField(shown, env, key));
    split.notes.forEach((note, i) => kids.push(systemNote(note, env, key + ':note' + i)));
    if (typeof entry.exitCode === 'number' && entry.exitCode !== 0) kids.push(h('div', { class: 'fam-tx-exit' }, 'Exit code ' + entry.exitCode));
    return kids.length ? h('div', { class: 'fam-tx-tdetail' }, kids) : null;
  }

  // The 8 px timeline dot: green done, orange ring running, red failed, grey ring when the outcome is not known. A running agent shows a spinner instead.
  function dotNode(status, spinner) {
    if (spinner && status === 'running') return h('span', { class: 'fam-tx-dot fam-tx-dot-spin', dataset: { status }, 'aria-hidden': 'true' }, Fam.icon('loading~spin', { size: 12 }));
    return h('span', { class: 'fam-tx-dot', dataset: { status }, 'aria-hidden': 'true' });
  }

  const textSpan = (cls, text) => h('span', { class: cls }, Fam.text.safe(text));
  const resultSpan = (text) => (text ? h('span', { class: 'fam-tx-tres' }, text) : null);

  // One call: dot, muted tool name, one-line description, result size or duration, chevron. Tap expands the input.
  function renderTool(entry, env) {
    const p = toolParts(entry);
    const held = env.held.has(entry.id);
    const status = held ? 'waiting' : statusOf(entry);
    const result = held ? heldText(entry) : resultText(entry);
    const fileIcon = p.path ? Fam.icons.file(Fam.path.basename(p.path), { size: CHIP_ICON_SIZE }) : null;
    const lead = [dotNode(status, false), textSpan('fam-tx-tname', p.verb), fileIcon, textSpan('fam-tx-tdesc', p.target), resultSpan(result)];
    const cls = ['fam-tx-trow', 'fam-tx-tool', 'fam-tx-tool-' + str(kindOf(entry)).toLowerCase().replace(/[^a-z]/g, '')];
    const dataset = { status };
    const body = toolBody(entry, env);
    if (!body) return staticRow(cls, lead, null, dataset, true);
    const label = [p.verb, p.target, statusLabel(entry, status), result].filter(Boolean).join(', ');
    return collapsible(env, entryKey(entry), { cls, lead, after: null, dataset, label, bare: true, toggleCls: 'fam-tx-tbtn', build: () => body });
  }

  // One subagent: dot (spinner while running), "type: current action" (muted, ellipsis), muted "319.0k tokens . 6 tools . 1m 12s". Tap opens SC-85.
  function renderSubagent(entry, env) {
    const a = agentParts(entry);
    const status = statusOf({ status: a.status });
    const extra = [].concat(typeof entry.tokens === 'number' ? [formatTokens(entry.tokens)] : [], Fam.format.count(a.tools, 'tool'));
    const time = a.durationMs === null ? '' : formatDuration(a.durationMs);
    const label = ['Agent ' + a.type + (a.task ? ': ' + a.task : ''), STATUS_LABEL[status]].concat(extra, time ? [time] : []).join(', ');
    const button = h('button', {
      type: 'button',
      class: 'fam-tx-tbtn fam-tx-agentbtn',
      aria: { label: Fam.text.safe(label) },
      on: { click: () => env.handlers.openAgent({ sessionId: env.sessionId, agentId: a.id }) },
    }, dotNode(status, true), textSpan('fam-tx-tname', a.type + ':'), textSpan('fam-tx-tdesc fam-tx-tmuted', agentAction(a)),
    h('span', { class: 'fam-tx-tres' }, typeof entry.tokens === 'number' ? h('span', { class: 'fam-tx-agent-tokens' }, formatTokens(entry.tokens) + ' \u00b7 ') : null, Fam.format.count(a.tools, 'tool') + (time ? ' \u00b7 ' + time : '')),
    h('span', { class: 'fam-tx-chev' }, Fam.icon('chevron-right')));
    return h('div', { class: 'fam-tx-trow fam-tx-subagent', dataset: { status } }, h('div', { class: 'fam-tx-head' }, button));
  }

  // Green "+42" and red "\u22123" for the lines a group added and removed; null when it changed no file.
  function statNode(stat) {
    if (!stat.added && !stat.removed) return null;
    return h('span', { class: 'fam-tx-gstat' }, h('span', { class: 'fam-tx-plus' }, '+' + stat.added), stat.removed ? h('span', { class: 'fam-tx-minus' }, ' \u2212' + stat.removed) : null);
  }

  // A run of calls and agents as a timeline group: header "Read a file, ran 9 commands +12" (present tense while
  // something runs), a thin rule through the dots, and a "Collapse" row. It stays open while a call runs.
  function renderSteps(entries, env, key) {
    const others = entries.filter((e) => !env.held.has(e.id));
    const waiting = entries.length - others.length;
    const running = others.some(isRunning);
    const failed = entries.some(isFailed);
    const status = running ? 'running' : (waiting ? 'waiting' : (failed ? 'failed' : 'ok'));
    const header = running || !waiting ? groupHeader(others) : heldHeader(others, waiting);
    const label = header.title + (header.meta ? ', ' + header.meta : '');
    return collapsible(env, viewKey(env, key), {
      cls: 'fam-tx-grp', bare: true, toggleCls: 'fam-tx-grphead', forceOpen: running && !env.focus, startOpen: waiting > 0 && !env.focus, title: label,
      dataset: { status },
      lead: [h('span', { class: 'fam-tx-dot fam-tx-dot-ring', dataset: { status: waiting ? 'waiting' : (failed ? 'failed' : 'idle') }, 'aria-hidden': 'true' }),
        h('span', { class: 'fam-tx-gtitle' }, textSpan('fam-tx-gmain', header.title), statNode(header.stat), header.meta ? textSpan('fam-tx-gmeta', header.meta) : null)],
      label: label + (entries.some((e) => isFailed(e) && !e.outcome) ? ', some failed' : ''),
      build: (close) => h('div', { class: 'fam-tx-tl' },
        h('ul', { class: 'fam-tx-tlist' }, entries.map((e) => h('li', { dataset: { key: entryKey(e) } }, e.type === 'subagent' ? renderSubagent(e, env) : renderTool(e, env)))),
        waiting ? null : h('button', { type: 'button', class: 'fam-tx-collapse', on: { click: close } }, 'Collapse', Fam.icon('chevron-up'))),
    });
  }

  // A pre-grouped entry that only carries a count (older seed): a static "N tool calls" header row, nothing to expand.
  function renderStepsSummary(entry) {
    const label = Fam.format.count(entry.count || 0, 'tool call');
    return staticRow('fam-tx-grp', [h('span', { class: 'fam-tx-dot fam-tx-dot-ring', 'aria-hidden': 'true' }), h('span', { class: 'fam-tx-gtitle' }, Fam.text.safe(label))], null, undefined, true);
  }

  // The live line: three 4 px brand dots in turn (static under reduced motion), our own cat-themed verb, then muted
  // "\u00b7 18s \u00b7 thinking \u00b7 893 tokens". The verb is picked by a hash of `turnId` and rotates every 8 s.
  // opts: {turnId, elapsedMs, phase, tokens, agents ("3 agents"), verb (fixed wording for a
  // special turn, e.g. "Compacting conversation"; replaces the cat verb)}. No rule joins it: the
  // timeline ends at the last block.
  const FACT_DOT = '\u00b7 ';
  const tokensPart = (tokens) => FACT_DOT + formatTokens(tokens);

  function workingLine(opts) {
    const o = opts || {};
    // Each fact starts with its own "\u00b7"; the flex gap supplies the single space around it.
    const part = (cls, text) => h('span', { class: cls }, FACT_DOT + text);
    return h('div', { class: 'fam-tx-working' },
      h('span', { class: 'fam-tx-wdots', 'aria-hidden': 'true' }, h('i'), h('i'), h('i')),
      h('span', { class: 'fam-tx-wtext' },
        h('span', { class: 'fam-tx-wverb' }, o.verb ? str(o.verb).replace(/\u2026?$/, '\u2026') : workingVerb(o.turnId, o.elapsedMs)),
        typeof o.elapsedMs === 'number' ? part('fam-tx-wtime', formatDuration(o.elapsedMs)) : null,
        o.phase ? part('fam-tx-wphase', Fam.text.safe(str(o.phase))) : null,
        typeof o.tokens === 'number' ? h('span', { class: 'fam-tx-wtok' }, tokensPart(o.tokens)) : null,
        o.agents ? part('fam-tx-wagents', o.agents) : null));
  }

  // ----- T5: response actions ----------------------------------------------------------------------------------
  const bookmarksApi = () => {
    const api = Fam.lib && Fam.lib.chat && Fam.lib.chat.bookmarks;
    return api && typeof api.toggle === 'function' && typeof api.has === 'function' ? api : null;
  };

  function bookmarkButton(entry, env, api) {
    const button = h('button', { type: 'button', class: 'fam-tx-ract' });
    const paint = () => {
      const saved = Boolean(api.has(env.sessionId, entry.id));
      button.setAttribute('aria-pressed', String(saved));
      button.setAttribute('aria-label', saved ? 'Remove bookmark' : 'Bookmark response');
      button.dataset.saved = String(saved);
      Fam.clear(button).append(Fam.icon(saved && Fam.icons.has('bookmark-filled') ? 'bookmark-filled' : 'bookmark'));
    };
    button.addEventListener('click', () => {
      const saved = api.toggle(env.sessionId, entry.id);
      paint();
      if (saved && Fam.ui && Fam.ui.toast) Fam.ui.toast({ text: 'Saved to Bookmarks', action: { label: 'View', onClick: () => Fam.ui.open('SC-86', { sessionId: env.sessionId }) } });
    });
    paint();
    return button;
  }

  // One 24 px row under the last block of a finished response: copy, bookmark (when the lib exists), time on the right.
  // `getText` returns the response text at click time (the whole turn's assistant text). It was not written by the person who copies it, so its
  // hidden characters are made visible (a joiner that spells a word stays); the copy of a person's own message (chat-11) is left as it is.
  function responseActions(entry, env, getText) {
    const copy = h('button', { type: 'button', class: 'fam-tx-ract', aria: { label: 'Copy response' } }, Fam.icon('copy'));
    copy.addEventListener('click', () => {
      copyText(Fam.text.prose(getText())).then((ok) => { toast(ok ? 'Copied' : 'Could not copy'); if (ok) announce(COPIED_ANNOUNCE); });
    });
    const api = bookmarksApi();
    return h('div', { class: 'fam-tx-resp' }, copy, api ? bookmarkButton(entry, env, api) : null,
      entry.ts ? h('time', { class: 'fam-tx-rtime', title: Fam.format.dateTime(entry.ts) }, Fam.format.time(entry.ts)) : null);
  }

  // ----- workflow runs (Addendum Z) ---------------------------------------------------------------------------
  const workflowsApi = () => {
    const api = Fam.lib && Fam.lib.chat && Fam.lib.chat.workflows;
    return api && typeof api.get === 'function' && typeof api.headline === 'function' ? api : null;
  };

  // {state, title, meta} of a workflow entry from the workflows lib; null when the lib or the run is missing.
  function workflowInfo(entry) {
    const api = workflowsApi();
    const run = api ? api.get(entry.runId) : null;
    return run ? api.headline(run) : null;
  }

  // One timeline row per run: three brand dots while it runs, a ring when it ended; "Running workflow x \u00b7 Verify (2 of 2)
  // \u00b7 4 agents". Stopped and failed runs read muted. The chevron opens the run (SC-98).
  function renderWorkflow(entry, env) {
    const info = workflowInfo(entry);
    if (!info) return staticRow('fam-tx-grp', [h('span', { class: 'fam-tx-dot fam-tx-dot-ring', 'aria-hidden': 'true' }), h('span', { class: 'fam-tx-gtitle fam-tx-gmeta' }, 'Workflow')], null, undefined, true);
    const state = info.state || 'done';
    const marker = state === 'running'
      ? h('span', { class: 'fam-tx-wdots fam-tx-wfdots', 'aria-hidden': 'true' }, h('i'), h('i'), h('i'))
      : h('span', { class: 'fam-tx-dot fam-tx-dot-ring', dataset: { status: state === 'failed' ? 'failed' : 'idle' }, 'aria-hidden': 'true' });
    const label = info.title + (info.meta ? ', ' + info.meta : '');
    const button = h('button', {
      type: 'button', class: 'fam-tx-grphead fam-tx-wfhead', title: Fam.text.safe(label), aria: { label: Fam.text.safe(label) },
      on: { click: () => env.handlers.openWorkflow({ sessionId: env.sessionId, runId: entry.runId }) },
    }, marker, h('span', { class: ['fam-tx-gtitle', state === 'stopped' || state === 'failed' ? 'fam-tx-gmeta' : null] },
      h('span', { class: 'fam-tx-gmain' }, Fam.text.safe(info.title)), info.meta ? h('span', { class: 'fam-tx-gmeta' }, '\u00b7 ' + Fam.text.safe(info.meta)) : null),
    h('span', { class: 'fam-tx-chev' }, Fam.icon('chevron-right')));
    return h('div', { class: 'fam-tx-grp fam-tx-workflow', dataset: { status: state } }, h('div', { class: 'fam-tx-head' }, button));
  }

  // ----- other items ------------------------------------------------------------------------------------------
  function isLocalImageSrc(src) {
    const s = str(src).trim();
    if (!s || s.indexOf('\\') >= 0) return false;
    return RE_LOCAL_IMAGE.test(s) || (!RE_HAS_SCHEME.test(s) && !s.startsWith('//'));
  }

  function imagePlaceholder(name) {
    return h('span', { class: 'fam-tx-thumb-empty' }, Fam.icons.file(name || 'image.png', { size: THUMB_ICON_SIZE }));
  }

  function renderImage(entry, env) {
    const name = Fam.text.safe(entry.name || Fam.path.basename(str(entry.path)));
    const ratio = entry.width > 0 && entry.height > 0 ? 'aspect-ratio: ' + entry.width + ' / ' + entry.height : null;
    const thumb = h('span', { class: 'fam-tx-thumb', style: ratio }, imagePlaceholder(entry.name || Fam.path.basename(str(entry.path))));
    if (isLocalImageSrc(entry.src)) {
      const img = h('img', { src: entry.src, alt: '', loading: 'lazy', decoding: 'async' });
      img.addEventListener('load', () => { Fam.clear(thumb).append(img); });
    }
    const dims = entry.width > 0 && entry.height > 0 ? ' \u00b7 ' + entry.width + ' \u00d7 ' + entry.height : '';
    const size = dims + (typeof entry.bytes === 'number' ? ' \u00b7 ' + Fam.format.bytes(entry.bytes) : '');
    return h('div', { class: 'fam-tx-image' },
      h('button', { type: 'button', class: 'fam-tx-thumbbtn', aria: { label: 'Open image ' + name + (entry.alt ? ', ' + Fam.text.safe(entry.alt) : '') }, on: { click: () => env.handlers.openImage(entry) } }, thumb),
      h('div', { class: 'fam-tx-caption' }, name + size));
  }

  function renderSystem(entry, env) {
    const target = entry.link || (entry.linkSessionId ? { label: 'Open session', sessionId: entry.linkSessionId } : null);
    const link = target && target.sessionId
      ? textButton(Fam.text.safe(target.label || 'Open'), () => env.handlers.openSession(target.sessionId)) : null;
    return h('div', { class: 'fam-tx-system', dataset: { kind: entry.kind || 'info' } },
      Fam.icon(SYSTEM_ICON[entry.kind] || SYSTEM_ICON.info), h('span', null, Fam.text.safe(str(entry.text))), link);
  }

  const K_TOKENS = 1000;
  const compactCount = (n) => (n >= K_TOKENS ? Math.round(n / K_TOKENS) + 'k' : String(n));
  const summaryLines = (summary) => (Array.isArray(summary) ? summary : splitLines(str(summary))).filter(Boolean);

  // T3, familiar-vscode F-085: "Compacted \u00b7 97% of 1M context \u00b7 14:32" ("Auto-compacted" when the CLI did it); a tap shows the tokens
  // and the summary. A record without the numbers keeps the words it has.
  function compactionText(entry) {
    const usage = chat.context;
    const share = typeof entry.before === 'number' && entry.limit > 0 ? entry.before / entry.limit : null;
    return [entry.auto ? 'Auto-compacted' : 'Compacted',
      share === null || !usage ? null : usage.percent(share) + '% of ' + usage.format(entry.limit) + ' context',
      entry.ts ? timeOf(entry.ts) : null].filter(Boolean).join(' \u00b7 ');
  }

  function renderCompaction(entry, env) {
    const numbers = typeof entry.before === 'number' && typeof entry.after === 'number';
    const text = compactionText(entry);
    const summary = summaryLines(entry.summary);
    const lines = numbers ? [compactCount(entry.before) + ' \u2192 ' + compactCount(entry.after) + ' tokens'].concat(summary) : summary;
    const lead = [Fam.icon('fold'), h('span', { class: 'fam-tx-cmptext', title: text }, text)];
    if (!lines.length) return staticRow('fam-tx-cmp', lead, null, undefined, true);
    return collapsible(env, entryKey(entry), {
      cls: 'fam-tx-cmp', bare: true, toggleCls: 'fam-tx-cmpbtn', lead, label: text,
      build: () => paged(env, entryKey(entry) + ':summary', h('div', { class: 'fam-tx-cmpsummary' }), {
        total: lines.length, unit: 'line',
        end: (from) => Math.min(lines.length, from + SUMMARY_PAGE_LINES),
        draw: (from, to) => lines.slice(from, to).map((line) => h('p', null, Fam.text.prose(line))),
      }),
    });
  }

  // H-03 (US-188): a user or assistant record that cannot be read is one "Unsupported item" row (never collapsed with its neighbours).
  const renderUnsupported = () => h('div', { class: 'fam-tx-system fam-tx-unknown', dataset: { kind: 'unsupported' } }, Fam.icon('question'), h('span', null, 'Unsupported item'));

  const renderUnknown = (entry) => h('div', { class: 'fam-tx-system fam-tx-unknown' }, Fam.icon('question'),
    h('span', null, 'Unsupported item: ' + Fam.text.safe(Fam.text.truncate(str(entry.recordType || entry.rawType || entry.type), UNKNOWN_TYPE_MAX_CHARS))));

  const renderLarge = (entry, env) => h('div', { class: 'fam-tx-system fam-tx-large' }, Fam.icon('file-binary'),
    h('span', null, 'Large item (' + Fam.format.bytes(entry.bytes || 0) + ')'), textButton('Open', () => env.handlers.openLarge(entry, env.sessionId)),
    entry.preview ? h('span', { class: 'fam-tx-preview' }, Fam.text.safe(Fam.text.truncate(oneLine(entry.preview), COMMAND_PREVIEW_CHARS))) : null);

  // Owner requirement 2026-12-22 (via familiar-vscode): a shell command the user ran from the composer (system-16). The CLI records it as two user
  // records, `<bash-input>cmd</bash-input>` and `<bash-stdout>..</bash-stdout><bash-stderr>..</bash-stderr>` (no exit status); groupSteps pairs them
  // into one {kind:'shell'} item. Not a tool call: no timeline dot, no tool name. `$ cmd`, stdout and stderr as two parts each folded after
  // SHELL_FOLD_LINES (stderr marked), and the origin only when the app knows it. Text is Fam.text.safe: escapes and bidi controls stay visible.
  const SHELL_FOLD_LINES = 6;
  const SHELL_ORIGIN = { phone: 'from phone', computer: 'from computer' };

  function shellPart(label, text, tone, env, key) {
    const lines = outputLines(Fam.text.trimEndLines(str(text))).map(Fam.text.prose);
    const paint = (limit) => {
      const pre = h('pre', { class: 'fam-tx-pre fam-tx-out', tabindex: '0', role: 'group', aria: { label: label } });
      const block = Fam.lib.system.codeBlock;
      return block.fillLines(pre, lines.slice(0, limit), block.textLine);
    };
    return h('div', { class: 'fam-tx-shell__part', dataset: { tone } }, h('span', { class: 'fam-tx-shell__label' }, label),
      truncated(env, key, lines.length, SHELL_FOLD_LINES, paint));
  }

  function renderShell(entries, env, key) {
    const shell = Fam.lib.system.shellMode;
    const input = shell.parseInput(entries[0].text);
    const output = shell.parseOutput(entries[entries.length - 1].text);
    const origin = SHELL_ORIGIN[entries[0].origin];
    const parts = [];
    if (output && output.stdout) parts.push(shellPart('stdout', output.stdout, 'out', env, key + ':stdout'));
    if (output && output.stderr) parts.push(shellPart('stderr', output.stderr, 'err', env, key + ':stderr'));
    const status = !output ? 'Running' : (parts.length ? null : 'No output');
    return h('div', { class: 'fam-tx-shell', dataset: { state: output ? 'done' : 'running' } },
      sr('Shell command: '),
      input === null ? null : h('div', { class: 'fam-tx-shell__cmd' }, h('span', { class: 'fam-tx-shell__sym', 'aria-hidden': 'true' }, '$'), h('code', { class: 'fam-tx-shell__text' }, Fam.text.safe(input))),
      parts,
      status || origin || entries[0].ts ? h('div', { class: 'fam-tx-shell__foot' },
        status ? h('span', { class: 'fam-tx-shell__status' }, status) : null,
        origin ? h('span', { class: 'fam-tx-tag' }, Fam.icon(entries[0].origin === 'phone' ? 'device-mobile' : 'remote'), origin) : null,
        entries[0].ts ? h('time', { class: 'fam-tx-time' }, timeOf(entries[0].ts)) : null) : null);
  }

  function renderCardSlot(entry, env) {
    const node = env.handlers.renderCard(entry);
    return node || h('div', { class: 'fam-tx-system' }, Fam.icon('question'), h('span', null, 'This card is not available'));
  }

  function buildEntry(entry, env) {
    switch (entry.type) {
      case 'user': return renderUser(entry, env);
      case 'assistant':
      case 'error': return renderAssistant(entry, env);
      case 'steps': return renderStepsSummary(entry);
      case 'thinking': return renderThinking(entry, env);
      case 'tool': return renderTool(entry, env);
      case 'diff': return env.focus ? renderDiffLine(entry, env)
        : renderDiff(str(entry.diff), { path: entry.path, env, key: entryKey(entry) + ':diff', allowSplit: env.splitDiff, split: env.splitDiff });
      case 'image': return renderImage(entry, env);
      case 'system': return renderSystem(entry, env);
      case 'compaction': return renderCompaction(entry, env);
      case 'subagent': return renderSubagent(entry, env);
      case 'large': return renderLarge(entry, env);
      case 'card': return renderCardSlot(entry, env);
      case 'workflow': return renderWorkflow(entry, env);
      case 'unsupported': return renderUnsupported();
      default: return renderUnknown(entry);
    }
  }

  // One display item (an entry or a steps group) -> Node. Used by the transcript view and by subagent bodies.
  function buildItem(item, env) {
    if (item.kind === 'shell') return renderShell(item.entries, env, item.key);
    return item.kind === 'steps' ? renderSteps(item.entries, env, item.key) : buildEntry(item.entry, env);
  }

  Object.assign(chat, {
    renderEntry: (entry, ctx) => buildEntry(entry, makeEnv(ctx)),
    renderMarkdown, renderCode, tableView, renderDiff, storeExpandState, workingLine, tokensPart, workflowInfo,
  });

  // ===== Transcript view =========================================================================================
  const isDiffEntry = (e) => e.type === 'diff' || (e.type === 'tool' && isDiffTool(e));
  const itemHasDiff = (item) => (item.kind === 'steps' ? item.entries.some(isDiffEntry) : item.kind === 'entry' && isDiffEntry(item.entry));
  const isRunningWorkflow = (e) => e.type === 'workflow' && (workflowInfo(e) || {}).state === 'running';
  const isGroupItem = (item) => item.kind === 'steps' || (item.kind === 'entry' && item.entry.type === 'workflow');
  const isRewound = (item) => (item.entries ? item.entries.every((e) => e.rewound) : Boolean(item.entry.rewound));
  const refOf = (item) => (item.entries ? item.entries : item.entry);

  function sameRef(a, b) {
    if (Array.isArray(a) && Array.isArray(b)) return a.length === b.length && a.every((x, i) => x === b[i]);
    return a === b;
  }

  const announceText = (entry) => (entry.error || entry.type === 'error' ? 'Error: ' : 'Assistant: ') + clip(entry.text, ANNOUNCE_PREVIEW_CHARS);

  function scrollBehavior() {
    const layout = Fam.layout && Fam.layout.get ? Fam.layout.get() : null;
    return layout && layout.reducedMotion ? 'auto' : 'smooth';
  }

  // A keyed, windowed list of transcript items. See the header comment for the contract.
  // Space: O(window + changed items) DOM nodes; `entries` and `items` are O(n) arrays of references.
  function createTranscript(opts) {
    const o = opts || {};
    const env = makeEnv(o);
    const windowSize = o.windowSize || WINDOW_SIZE;
    const el = h('ol', { class: 'fam-tx-list', aria: { label: 'Transcript' } });
    const earlierButton = h('button', { type: 'button', class: 'fam-tx-earlier-btn' });
    const earlier = h('li', { class: 'fam-tx-earlier', hidden: true }, earlierButton);
    el.append(earlier);

    let entries = [];
    let drawn = []; // the entries that have something to show
    let waits = waitsForPerson(o.sessionId);
    let items = [];
    let firstKey = null;
    let rendered = new Map();
    const announced = new Set();
    let initialized = false;
    let revealing = false; // older items being shown (Show earlier): they do not fade in
    const offs = [];
    env.focus = Boolean(Fam.store && Fam.store.get('ui.focusView'));

    const startIndex = () => {
      const kept = firstKey === null ? -1 : items.findIndex((it) => it.key === firstKey);
      return kept >= 0 ? kept : Math.max(0, items.length - windowSize);
    };

    function reconcile(visible) {
      const next = new Map();
      let cursor = earlier.nextSibling;
      visible.forEach((item) => {
        const ref = refOf(item);
        let rec = rendered.get(item.key);
        const rec0 = rec;
        if (rec && sameRef(rec.ref, ref)) {
          if (rec.li === cursor) cursor = cursor.nextSibling; else el.insertBefore(rec.li, cursor);
        } else {
          const li = h('li', { class: 'fam-tx-item', dataset: { key: item.key, type: item.entries ? item.kind : item.entry.type, rewound: isRewound(item) ? 'true' : null } }, buildItem(item, env));
          if (rec) { if (rec.li === cursor) cursor = cursor.nextSibling; rec.li.remove(); }
          rec = { li, ref, hasDiff: itemHasDiff(item), digest: li.querySelector('[data-digest-card]') !== null };
          if (initialized && !rec0 && !revealing && !(item.entry && item.entry.fromQueue)) li.classList.add('fam-tx-arrive'); // H-09: a block that arrives live fades in (160 ms, none under reduced motion); a held message that becomes a bubble does not
          el.insertBefore(li, cursor);
        }
        next.set(item.key, rec);
      });
      while (cursor) { const after = cursor.nextSibling; cursor.remove(); cursor = after; }
      rendered = next;
    }

    function updateEarlier(hidden) {
      earlier.hidden = hidden === 0;
      earlierButton.textContent = 'Show ' + Fam.format.count(Math.min(windowSize, hidden), 'earlier item') + ' (' + hidden + ' hidden)';
    }

    function announceNew() {
      const fresh = [];
      drawn.forEach((e) => {
        if (!isAnswer(e) || e.streaming || announced.has(e.id)) return;
        announced.add(e.id);
        fresh.push(e);
      });
      if (!initialized || !fresh.length) return;
      env.handlers.announce(fresh.length > ANNOUNCE_BATCH_MAX ? fresh.length + ' new messages' : fresh.map(announceText).join('. '));
    }

    // Items of a turn that holds a tool group sit on one timeline: groups and assistant text between them.
    // data-tl is first | mid | last (or removed) and the CSS draws the rule through them.
    function markTimeline(visible) {
      let turn = [];
      const flush = () => {
        const on = turn.some(isGroupItem) && turn.length > 1;
        turn.forEach((it, i) => {
          const rec = rendered.get(it.key);
          if (!rec) return;
          if (on) rec.li.dataset.tl = i === 0 ? 'first' : (i === turn.length - 1 ? 'last' : 'mid');
          else delete rec.li.dataset.tl;
        });
        turn = [];
      };
      visible.forEach((it) => {
        if (isGroupItem(it) || (it.kind === 'entry' && it.entry.type === 'assistant' && !it.entry.error)) turn.push(it);
        else { flush(); const rec = rendered.get(it.key); if (rec) delete rec.li.dataset.tl; }
      });
      flush();
    }

    const TURN_BREAKS = new Set(['user', 'system', 'compaction']);

    // T5: Map(key -> response text) for the last finished assistant message of every finished turn. A turn runs from a
    // user message (or divider) to the next one; it is finished when nothing in it runs or streams and it is not the
    // live turn. The text is all of the turn's assistant text. O(entries).
    function responseTargets() {
      const targets = new Map();
      const live = el.dataset.live === 'true';
      let texts = [];
      let last = null;
      let busy = false;
      const close = (isLastTurn) => {
        if (last && !busy && !(live && isLastTurn)) targets.set(last.id, texts.join('\n\n'));
        texts = []; last = null; busy = false;
      };
      drawn.forEach((e) => {
        if (TURN_BREAKS.has(e.type)) { close(false); return; }
        if (e.streaming || isRunning(e)) busy = true;
        if (e.type === 'assistant' && !e.error) { last = e; texts.push(str(e.text)); }
      });
      close(true);
      return targets;
    }

    function syncResponseActions(visible) {
      const targets = responseTargets();
      visible.forEach((it) => {
        const rec = rendered.get(it.key);
        if (!rec) return;
        const text = it.kind === 'entry' ? targets.get(it.entry.id) : undefined;
        if (text === undefined) { if (rec.actions) { rec.actions.remove(); rec.actions = null; } return; }
        rec.responseText = text;
        if (!rec.actions) { rec.actions = responseActions(it.entry, env, () => rec.responseText); rec.li.append(rec.actions); }
      });
    }

    // The digest cards read the whole session: when the transcript changes they are drawn again (one flag per sync, O(cards)).
    function digestStale() { let any = false; rendered.forEach((rec) => { if (rec.digest) { rec.ref = null; any = true; } }); return any; }

    function render() {
      drawn = entries.filter((e) => !saysNothing(e));
      env.held = waits ? heldCalls(drawn) : new Set();
      items = groupSteps(drawn);
      const start = startIndex();
      firstKey = items.length ? items[start].key : null;
      reconcile(items.slice(start));
      markTimeline(items.slice(start));
      syncResponseActions(items.slice(start));
      updateEarlier(start);
      announceNew();
      initialized = true;
    }

    function revealFrom(index) {
      firstKey = items[index].key;
      const scroller = o.scroller;
      const before = scroller ? scroller.scrollHeight : 0;
      revealing = true;
      render();
      revealing = false;
      if (scroller) scroller.scrollTop += scroller.scrollHeight - before;
    }

    const view = {
      el,
      sync(list) { entries = Array.isArray(list) ? list : []; digestStale(); render(); },
      append(list) { entries = entries.concat(list); digestStale(); render(); },
      replace(entry) {
        const at = entries.findIndex((e) => e.id === entry.id);
        entries = at < 0 ? entries.concat([entry]) : entries.slice(0, at).concat([entry], entries.slice(at + 1));
        digestStale();
        render();
      },
      loadEarlier() {
        const start = startIndex();
        if (start > 0) revealFrom(Math.max(0, start - windowSize));
      },
      keys() { return Array.from(rendered.keys()); },
      itemEl(key) { const rec = rendered.get(key); return rec ? rec.li : null; },
      // The key of the item that draws an entry, also one not on the page yet (scrollToKey draws it). O(entries).
      keyOfEntry(entryId) {
        const found = items.find((it) => (it.entries ? it.entries.some((e) => e.id === entryId) : it.entry.id === entryId));
        return found ? found.key : null;
      },
      scrollToKey(key) {
        const at = items.findIndex((it) => it.key === key);
        if (at < 0) return false;
        if (at < startIndex()) revealFrom(at);
        const rec = rendered.get(key);
        if (!rec) return false;
        // Centre a response that fits the visible band; a taller one starts at the top of the band, so its first line is never under a floating header (DEC-151).
        const band = o.scroller && Fam.lib.chat.overlays && Fam.lib.chat.overlays.band ? Fam.lib.chat.overlays.band(o.scroller) : null;
        const taller = band && rec.li.getBoundingClientRect().height > band.bottom - band.top;
        rec.li.scrollIntoView({ block: taller ? 'start' : 'center', behavior: scrollBehavior() });
        return true;
      },
      // Re-renders items that show a running tool so their elapsed time is current. Call once a second (ctx.every).
      refreshRunning() {
        let any = false;
        rendered.forEach((rec) => {
          if ([].concat(rec.ref).some((e) => (isCall(e) && isRunning(e)) || isRunningWorkflow(e))) { rec.ref = null; any = true; }
        });
        if (any) render();
      },
      // True while a turn is live: its response row stays hidden until the turn finishes.
      setLive(live) { el.dataset.live = live ? 'true' : 'false'; render(); },
      // T-focus (familiar-vscode F-112): tool calls, diffs and thoughts collapse to one-line headers; a tap opens one.
      setFocusView(value) {
        if (env.focus === Boolean(value)) return;
        env.focus = Boolean(value);
        rendered.forEach((rec) => { rec.ref = null; });
        render();
      },
      setSplitDiff(value) {
        if (env.splitDiff === Boolean(value)) return;
        env.splitDiff = Boolean(value);
        rendered.forEach((rec) => { if (rec.hasDiff) rec.ref = null; });
        render();
      },
      destroy() {
        offs.forEach((off) => off());
        offs.length = 0;
        entries = []; drawn = []; items = []; rendered = new Map(); announced.clear(); firstKey = null;
        Fam.clear(el);
      },
    };
    earlierButton.addEventListener('click', () => view.loadEarlier());
    if (Fam.store && Fam.store.subscribe) {
      // A question came up or was answered: the calls without a result read "Waiting for permission" or run again.
      offs.push(Fam.store.subscribe('sessions', () => {
        const next = waitsForPerson(o.sessionId);
        if (next === waits) return;
        waits = next;
        rendered.forEach((rec) => { if ([].concat(rec.ref).some((e) => e && e.type === 'tool' && isRunning(e))) rec.ref = null; });
        render();
      }));
      offs.push(Fam.store.subscribe('ui.focusView', (value) => view.setFocusView(Boolean(value))));
      offs.push(Fam.store.subscribe('workflows.' + o.sessionId, () => { rendered.forEach((rec) => { if (rec.ref && rec.ref.type === 'workflow') rec.ref = null; }); render(); }));
      // A reply's digest card shows the state of its items, which later messages change (an answer, a newer reply, Seen): redraw the cards then.
      const redrawDigest = () => { if (digestStale()) render(); };
      offs.push(Fam.store.subscribe('ui.digest.seen.' + o.sessionId, redrawDigest));
      offs.push(Fam.store.subscribe('ui.queue.' + o.sessionId, redrawDigest));
      ['settings.digestAnswerSends', 'sessions', 'computers', 'ui.forceState', 'ui.shell.' + o.sessionId, 'ui.composer.' + o.sessionId].forEach((path) => offs.push(Fam.store.subscribe(path, redrawDigest)));
      offs.push(Fam.store.subscribe('bookmarks', () => { rendered.forEach((rec) => { if (rec.actions) { rec.actions.remove(); rec.actions = null; } }); syncResponseActions(items.slice(startIndex())); }));
    }
    if (Fam.bus && Fam.bus.on) {
      offs.push(Fam.bus.on('chat:scrollto', (p) => { if (p && p.sessionId === o.sessionId) view.scrollToKey(p.entryId); }));
    }
    return view;
  }

  chat.createTranscript = createTranscript;
  chat.copyText = copyText;
  chat.editCounts = editCounts;
}(window.Fam = window.Fam || {}));
