(function (Fam) {
  'use strict';
  // files-08: Markdown viewer (safe subset): headings, paragraphs, emphasis, code, lists, task lists, quotes, tables,
  // rules, links (real target shown, never navigable), images (never fetched). Raw HTML is shown as text.
  // Everything is built with createElement/textContent; no innerHTML. O(n) in the loaded text (<= 1 MiB): a closer is looked for once per run of
  // text, no pattern can backtrack over a run of spaces or marks, and the file-type score reads the sample line by line.
  const h = Fam.h;
  const files = (Fam.lib.files = Fam.lib.files || {});
  const { RESTRICTION, TOKEN } = files;

  const MAX_INLINE_DEPTH = 4;
  const MAX_QUOTE_DEPTH = 4;
  const MAX_LIST_DEPTH = 6;
  const HEADING_SHIFT = 1;
  const MAX_HEADING = 6;
  const MIN_MARKDOWN_SCORE = 0.5;
  const MAX_MARKDOWN_SCORE = 0.85;
  const LANG_ALIAS = Object.freeze({
    js: 'code:javascript', javascript: 'code:javascript', jsx: 'code:javascript', ts: 'code:typescript', typescript: 'code:typescript', tsx: 'code:typescript',
    py: 'code:python', python: 'code:python', sh: 'code:shell', bash: 'code:shell', shell: 'code:shell', zsh: 'code:shell',
    rust: 'code:rust', rs: 'code:rust', go: 'code:go', kotlin: 'code:kotlin', kt: 'code:kotlin', c: 'code:clike', cpp: 'code:clike', java: 'code:clike',
    css: 'css', json: 'json', yaml: 'yaml', yml: 'yaml', toml: 'toml', xml: 'xml', html: 'xml', svg: 'xml', diff: 'diff',
  });
  const ESCAPABLE = '\\`*_{}[]()#+-.!|~<>';

  const RULE_RE = /^ {0,3}([-*_])( *\1){2,} *$/;
  const HEADING_RE = /^ {0,3}(#{1,6})\s([^]*)$/; // the closing #'s are cut by chat.headingText
  const FENCE_RE = /^ {0,3}(`{3,}|~{3,})\s*([\w+-]*)/;
  const QUOTE_RE = /^ {0,3}>\s?/;
  const LIST_RE = /^( *)([-*+]|\d{1,9}[.)])\s+([^]*)$/; // any character, so that the match cannot fail after a run of spaces
  const TASK_RE = /^\[([ xX])\]\s+/;
  const AUTOLINK_RE = /<(https?:\/\/[^\s<>]+)>/y; // no "<" inside: every "<" would otherwise read to the end
  const PAD_CELLS = 3; // a table row missing at most this many cells is padded; a shorter row is left as it is

  // ---- inline ---------------------------------------------------------------------------------------------------------

  // Real target of a link; hostnames are shown in their ASCII (punycode) form so look-alike hosts are visible.
  function displayTarget(target) {
    try {
      const url = new URL(target);
      return url.protocol + '//' + url.hostname + (url.port ? ':' + url.port : '') + url.pathname + url.search + url.hash;
    } catch (err) {
      return target;
    }
  }

  function linkNode(label, target, depth) {
    const shown = displayTarget(target);
    const labelNodes = inline(label, depth + 1);
    const node = h('span', { class: 'files-md__link', title: shown }, labelNodes);
    const same = label === target || label === shown;
    return same ? node : h('span', null, node, h('span', { class: 'files-md__target' }, ' (' + shown + ')'));
  }

  /**
   * The next `token` at or after `from` that `valid` accepts, else -1. The answer is remembered: `from` only grows for one token within one
   * run of text and `valid` depends on the position alone, so each token is searched once over the run. O(length) over all calls.
   */
  function seeker(text) {
    const found = new Map();
    return (token, from, valid) => {
      let at = found.get(token);
      if (at === undefined || (at >= 0 && at < from)) {
        at = text.indexOf(token, from);
        while (at >= 0 && valid && !valid(at)) at = text.indexOf(token, at + 1);
        found.set(token, at);
      }
      return at;
    };
  }

  /**
   * The code span opened at `i` (the rest of a run of backticks): {from, to, ticks} closed by the first later run at least as long, else null.
   * `i` only grows within one run of text. O(length) over all calls.
   */
  function codeSpans(text) {
    let runs = null;
    let at = 0;
    const index = () => {
      runs = Array.from(text.matchAll(/`+/g), (m) => ({ start: m.index, end: m.index + m[0].length, longestAfter: 0 }));
      for (let r = runs.length - 2; r >= 0; r -= 1) runs[r].longestAfter = Math.max(runs[r + 1].longestAfter, runs[r + 1].end - runs[r + 1].start);
    };
    return (i) => {
      if (!runs) index();
      while (runs[at].end <= i) at += 1;
      const ticks = runs[at].end - i;
      if (runs[at].longestAfter < ticks) return null;
      let next = at + 1;
      while (runs[next].end - runs[next].start < ticks) next += 1;
      return { from: runs[at].end, to: runs[next].start, ticks };
    };
  }

  function parseCode(run, i) {
    const span = run.code(i);
    if (!span) return null;
    return { node: h('code', { class: 'files-md__code-inline' }, files.escapeVisible(run.text.slice(span.from, span.to).trim())), next: span.to + span.ticks };
  }

  function parseEmphasis(run, i, depth) {
    const { text } = run;
    const c = text[i];
    const double = text[i + 1] === c;
    const token = double ? c + c : c;
    const start = i + token.length;
    if (/\s/.test(text[start] || ' ')) return null;
    if (c === '_' && /\w/.test(text[i - 1] || '')) return null;
    const end = run.seek(token, start, (at) => !/\s/.test(text[at - 1]) && (double || text[at + 1] !== c));
    if (end < 0 || end === start) return null;
    const tag = double ? 'strong' : 'em';
    return { node: h(tag, null, inline(text.slice(start, end), depth + 1)), next: end + token.length };
  }

  function parseLink(run, i, depth, image) {
    const { text } = run;
    const open = image ? i + 1 : i;
    const close = run.seek(']', open);
    if (close < 0 || text[close + 1] !== '(') return null;
    const end = run.seek(')', close + 2);
    if (end < 0) return null;
    const label = text.slice(open + 1, close);
    const target = text.slice(close + 2, end).trim().split(/\s+/)[0] || '';
    if (image) {
      return { node: h('span', { class: 'files-md__image' }, '[image: ' + (label || 'no description') + '] ', h('span', { class: 'files-md__target' }, target)), next: end + 1 };
    }
    return { node: linkNode(label, target, depth), next: end + 1 };
  }

  function parseSpecial(run, i, depth) {
    const { text } = run;
    const c = text[i];
    if (c === '`') return parseCode(run, i);
    if (c === '*' || c === '_') return parseEmphasis(run, i, depth);
    if (c === '~' && text[i + 1] === '~') {
      const end = run.seek('~~', i + 2);
      return end > i + 2 ? { node: h('del', null, inline(text.slice(i + 2, end), depth + 1)), next: end + 2 } : null;
    }
    if (c === '!' && text[i + 1] === '[') return parseLink(run, i, depth, true);
    if (c === '[') return parseLink(run, i, depth, false);
    if (c === '<') {
      AUTOLINK_RE.lastIndex = i;
      const m = AUTOLINK_RE.exec(text);
      return m ? { node: linkNode(m[1], m[1], depth), next: i + m[0].length } : null;
    }
    return null;
  }

  function inline(text, depth) {
    const out = [];
    let plain = '';
    const flush = () => { if (plain !== '') { out.push(files.escapeVisible(plain)); plain = ''; } };
    const run = { text, seek: seeker(text), code: codeSpans(text) };
    let i = 0;
    while (i < text.length) {
      const c = text[i];
      if (c === '\\' && i + 1 < text.length && ESCAPABLE.includes(text[i + 1])) {
        plain += text[i + 1];
        i += 2;
      } else {
        const hit = depth < MAX_INLINE_DEPTH ? parseSpecial(run, i, depth) : null;
        if (hit) { flush(); out.push(hit.node); i = hit.next; } else { plain += c; i += 1; }
      }
    }
    flush();
    return out;
  }

  // ---- blocks ---------------------------------------------------------------------------------------------------------

  const blank = (line) => line.trim() === '';

  function splitRow(line) {
    return line.trim().replace(/^\|/, '').replace(/\|$/, '').split('|').map((c) => c.trim());
  }

  function alignOf(cell) {
    const left = cell.startsWith(':');
    const right = cell.endsWith(':');
    if (left && right) return 'center';
    return right ? 'right' : 'left';
  }

  function isTableStart(lines, i) {
    return i + 1 < lines.length && lines[i].includes('|') && Fam.lib.chat.isTableRule(lines[i + 1]);
  }

  function parseTable(lines, i, depth) {
    const head = splitRow(lines[i]);
    const aligns = splitRow(lines[i + 1]).map(alignOf);
    let j = i + 2;
    const rows = [];
    while (j < lines.length && !blank(lines[j]) && lines[j].includes('|')) { rows.push(splitRow(lines[j])); j += 1; }
    // Too many positions for a table's layout (a wide header over very many rows): the source holds every cell.
    if (head.length * (rows.length + 1) > Fam.lib.chat.tables.MAX_POSITIONS) {
      return { node: h('pre', { class: 'files-md__pre', tabindex: '0', role: 'group', aria: { label: 'Table source' } }, files.escapeVisible(lines.slice(i, j).join('\n'))), next: j };
    }
    const cell = (tag, text, c) => h(tag, { scope: tag === 'th' ? 'col' : null, dataset: { align: aligns[c] || 'left' } }, inline(text, depth));
    // A row is cut to the header's width and padded only when a few cells are missing, so the table costs the cells that exist.
    const shown = (r) => (head.length - r.length > PAD_CELLS ? r.length : head.length);
    const table = h('table', { class: 'files-md__table' },
      h('thead', null, h('tr', null, head.map((t, c) => cell('th', t, c)))),
      h('tbody', null, rows.map((r) => h('tr', null, head.slice(0, shown(r)).map((_, c) => cell('td', r[c] || '', c))))));
    const scroller = h('div', { class: 'files-md__scroll', tabindex: '0', role: 'region', aria: { label: 'Table' } }, table);
    return { node: scroller, next: j };
  }

  // Fence body as highlighted nodes (the tokenizer of the info string; none known: plain text), lines joined by "\n".
  function highlighted(body, lang) {
    const tokenizer = files.tokenizers.get(LANG_ALIAS[lang.toLowerCase()] || '');
    let state = tokenizer.init();
    const out = [];
    body.forEach((text, n) => {
      const line = tokenizer.line(text, state);
      state = line.state;
      if (n > 0) out.push('\n');
      line.nodes.forEach((node) => out.push(node));
    });
    return out;
  }

  function parseFence(lines, i) {
    const m = FENCE_RE.exec(lines[i]);
    const marker = m[1][0].repeat(m[1].length);
    const lang = m[2];
    const body = [];
    let j = i + 1;
    while (j < lines.length && !lines[j].trim().startsWith(marker)) { body.push(lines[j]); j += 1; }
    if (lang === 'mermaid' && Fam.lib.files.mermaid) return { node: Fam.lib.files.mermaid.block(body.join('\n')), next: j + 1 };
    const code = h('pre', { class: 'files-md__pre', tabindex: '0' }, h('code', { dataset: { lang } }, highlighted(body, lang)));
    return { node: code, next: j + 1 };
  }

  function parseQuote(lines, i, depth) {
    const body = [];
    let j = i;
    while (j < lines.length && QUOTE_RE.test(lines[j])) { body.push(lines[j].replace(QUOTE_RE, '')); j += 1; }
    const node = h('blockquote', { class: 'files-md__quote' }, depth < MAX_QUOTE_DEPTH ? blocks(body, depth + 1) : body.join(' '));
    return { node, next: j };
  }

  function collectItem(lines, i, indent) {
    const body = [LIST_RE.exec(lines[i])[3]];
    let j = i + 1;
    while (j < lines.length) {
      const line = lines[j];
      if (blank(line)) {
        if (j + 1 < lines.length && /^\s+\S/.test(lines[j + 1]) && lines[j + 1].search(/\S/) > indent) { body.push(''); j += 1; continue; }
        break;
      }
      const isItem = LIST_RE.exec(line);
      if (isItem && isItem[1].length <= indent) break;
      if (line.search(/\S/) <= indent && !isItem) break;
      body.push(line.slice(Math.min(line.search(/\S/), indent + 2)));
      j += 1;
    }
    return { body, next: j };
  }

  function parseList(lines, i, depth) {
    const first = LIST_RE.exec(lines[i]);
    const ordered = /\d/.test(first[2]);
    const indent = first[1].length;
    const list = h(ordered ? 'ol' : 'ul', { class: 'files-md__list', start: ordered ? String(parseInt(first[2], 10)) : null });
    let j = i;
    while (j < lines.length) {
      const m = LIST_RE.exec(lines[j]);
      if (!m || m[1].length !== indent || /\d/.test(m[2]) !== ordered) break;
      const item = collectItem(lines, j, indent);
      const task = TASK_RE.exec(item.body[0]);
      if (task) item.body[0] = item.body[0].replace(TASK_RE, '');
      const li = h('li', { class: task ? 'files-md__task' : null },
        task ? h('span', { class: 'files-md__checkbox', role: 'img', aria: { label: task[1] === ' ' ? 'Not done' : 'Done' } }, Fam.icon(task[1] === ' ' ? 'circle-large' : 'check', { size: 16 })) : null,
        depth < MAX_LIST_DEPTH ? blocks(item.body, depth + 1, true) : item.body.join(' '));
      list.append(li);
      j = item.next;
    }
    return { node: list, next: j };
  }

  function startsBlock(lines, i) {
    const line = lines[i];
    return HEADING_RE.test(line) || FENCE_RE.test(line) || QUOTE_RE.test(line) || RULE_RE.test(line) || LIST_RE.test(line) || isTableStart(lines, i);
  }

  function parseParagraph(lines, i, depth, tight) {
    const text = [];
    let j = i;
    while (j < lines.length && !blank(lines[j]) && (j === i || !startsBlock(lines, j))) { text.push(lines[j].trim()); j += 1; }
    const nodes = inline(text.join('\n'), 0);
    return { node: tight ? h('span', { class: 'files-md__tight' }, nodes) : h('p', null, nodes), next: j };
  }

  function parseBlock(lines, i, depth, tight) {
    const line = lines[i];
    const heading = HEADING_RE.exec(line);
    if (heading) {
      const level = Math.min(MAX_HEADING, heading[1].length + HEADING_SHIFT);
      return { node: h('h' + level, { class: 'files-md__h' }, inline(Fam.lib.chat.headingText(heading[2].trimStart()), 0)), next: i + 1 };
    }
    if (FENCE_RE.test(line)) return parseFence(lines, i);
    if (RULE_RE.test(line)) return { node: h('hr', { class: 'files-md__rule' }), next: i + 1 };
    if (QUOTE_RE.test(line)) return parseQuote(lines, i, depth);
    if (LIST_RE.test(line)) return parseList(lines, i, depth);
    if (isTableStart(lines, i)) return parseTable(lines, i, depth);
    return parseParagraph(lines, i, depth, tight);
  }

  function blocks(lines, depth, tight) {
    const out = [];
    let i = 0;
    while (i < lines.length) {
      if (blank(lines[i])) { i += 1; continue; }
      const hit = parseBlock(lines, i, depth, tight && out.length === 0);
      out.push(hit.node);
      i = hit.next;
    }
    return out;
  }

  files.markdown = Object.freeze({ render: (text) => blocks(text.split(/\r\n|\r|\n/), 0, false) });

  // ---- source tokenizer (line based; state = open fence) ----------------------------------------------------------

  const INLINE_CODE_RE = /`[^`]*`/g;
  const markdownSource = Object.freeze({
    init: () => ({ fence: null }),
    line(text, state) {
      const b = files.tokenBuilder();
      const fence = FENCE_RE.exec(text);
      const open = (state && state.fence) || null;
      let next = open;
      if (open) {
        b.emit(TOKEN.string, text);
        if (fence && text.trim().startsWith(open)) next = null;
      } else if (fence) {
        b.emit(TOKEN.meta, text);
        next = fence[1][0].repeat(fence[1].length);
      } else if (HEADING_RE.test(text)) {
        b.emit(TOKEN.heading, text);
      } else if (QUOTE_RE.test(text)) {
        b.emit(TOKEN.comment, text);
      } else {
        emitInlineCode(b, text);
      }
      return { nodes: b.done(), state: { fence: next } };
    },
  });

  function emitInlineCode(b, text) {
    let last = 0;
    text.replace(INLINE_CODE_RE, (match, at) => {
      b.plain(text.slice(last, at));
      b.emit(TOKEN.string, match);
      last = at + match.length;
      return match;
    });
    b.plain(text.slice(last));
  }
  files.tokenizers.register('markdown', markdownSource);

  // ---- viewer ---------------------------------------------------------------------------------------------------------

  const SIGNALS = Object.freeze({ heading: 0.4, fence: 0.3, link: 0.25, table: 0.3, list: 0.2, mark: 0.1 });
  const LINE_SIGNALS = Object.freeze({
    heading: /^ {0,3}#{1,6}\s+\S/,
    fence: /^ {0,3}(```|~~~)/,
    mark: /\*\*[^*]+\*\*|`[^`]+`/,
  });
  const LIST_LINE = /^\s*(?:[-*+]|\d+\.)\s+\S/;
  const RULE_CELL_START = /^:?-{3,}:?\s*\|/;

  /** `[label](target)` with a non-empty label and target on one line. One pass: O(length). */
  function hasLink(line) {
    const seek = seeker(line);
    let open = -1;
    for (let i = 0; i < line.length; i += 1) {
      if (line[i] === '[') { if (open < 0) open = i; } else if (line[i] === ']') {
        if (open >= 0 && i - open > 1 && line[i + 1] === '(' && seek(')', i + 2) > i + 2) return true;
        open = -1;
      }
    }
    return false;
  }

  /** A delimiter row's first cell: "---|" after an optional pipe. */
  function isTableLine(line) {
    const text = line.trimStart();
    return RULE_CELL_START.test(text.startsWith('|') ? text.slice(1).trimStart() : text);
  }

  // Each signal counts once. The sample is read line by line: a pattern over the whole of it backtracks on long runs of spaces or brackets.
  function markdownScore(text) {
    if (text.startsWith('#!')) return 0;
    const seen = new Set();
    let listed = false;
    text.split('\n').forEach((line) => {
      Object.entries(LINE_SIGNALS).forEach(([name, re]) => { if (!seen.has(name) && re.test(line)) seen.add(name); });
      if (!seen.has('link') && hasLink(line)) seen.add('link');
      if (!seen.has('table') && isTableLine(line)) seen.add('table');
      if (!line.trim()) return; // blank lines do not part two list items
      const item = LIST_LINE.test(line);
      if (item && listed) seen.add('list');
      listed = item;
    });
    const total = Array.from(seen).reduce((sum, name) => sum + SIGNALS[name], 0);
    return Math.min(MAX_MARKDOWN_SCORE, total);
  }

  function renderRendered(host, file, opts) {
    const { text } = files.source(file).text(opts.limitBytes);
    const article = h('article', { class: 'files-md', tabindex: '0', aria: { label: 'Rendered Markdown' } }, blocks(text.split(/\r\n|\r|\n/), 0, false));
    host.append(article);
    const finder = files.domFinder(article);
    return { find: finder.find, cleanup: finder.clear };
  }

  files.registry.register({
    id: 'markdown',
    title: 'Markdown',
    families: ['markdown'],
    restriction: RESTRICTION.TEXT,
    views: [{ id: 'rendered', label: 'Rendered' }, { id: 'source', label: 'Source' }],
    sniff(sample) {
      if (!sample.isText || !sample.text) return null;
      const score = markdownScore(sample.text);
      return score >= MIN_MARKDOWN_SCORE ? { family: 'markdown', score, label: 'Markdown' } : null;
    },
    render(ctx, host, file, opts) {
      if (opts.view === 'source') return files.registry.renderSource(ctx, host, file, opts);
      return renderRendered(host, file, opts);
    },
  });
})(window.Fam = window.Fam || {});
