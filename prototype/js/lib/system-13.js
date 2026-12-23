/*
 * system-13: what a reply costs to draw, so that no reply can freeze the screen. Exposes Fam.lib.system.renderCost. Pure: no DOM.
 * Nothing is cut: a costly reply comes a page at a time, and a costly formula shows its source.
 *
 *   renderCost.formula(tex) -> {reason, weight, maxExpand?}
 *       reason: why Temml must not typeset it ('' = typeset). A formula is measured before Temml sees it: its length, the cells of its
 *       padded tables (Temml pads every row to the widest one: rows x columns), the commands that typeset their argument twice and, with its
 *       own macros, whether their output is bounded.
 *   renderCost.inline(nodes) -> the weight of inline Markdown nodes (a table cell)
 *   renderCost.units(blocks) -> [{block, weight}]
 *       the Markdown AST with every paragraph, heading and list that costs more than UNIT_WEIGHT, and every quote, alert and list item that
 *       does not fit one page, cut into pieces of the same kind, marked `cont` (a continuation: no list mark, no alert title, no gap above).
 *       A table, a code block and a formula stay whole.
 *   renderCost.pageEnd(units, from) -> the index after the last unit of the page that starts at `from` (at least one unit).
 *   renderCost.LINE_MAX_TOKENS: a code line with more highlighted tokens is plain text.
 *
 * A weight is about one drawn element, some 10 microseconds. Time and space: formula O(length); units O(nodes x nesting <= 32);
 * pageEnd O(units on the page).
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  // ----- formulas ----------------------------------------------------------------------------------------------------

  const TEX_MAX_CHARS = 8000;           // Temml needs about 12 microseconds per character: 8,000 take 0.1 s
  const TEX_MAX_CELLS = 2000;           // rows x columns after padding, summed over every table
  const TEX_MACRO_MAX_CHARS = 200;      // a formula with its own macros: the source can grow TEX_MACRO_MAX_EXPAND times
  const TEX_MACRO_MAX_EXPAND = 60;      // Temml's own default is 1,000
  const MACRO_DEFINITION = /\\(?:[gex]?def|(?:re)?newcommand|providecommand|(?:re)?newenvironment|let|futurelet|global|long|DeclareMathOperator|csname)(?![A-Za-z])/;
  const DEFINITION = /\\(?:[gex]?def|(?:re)?newcommand\*?|providecommand\*?|DeclareMathOperator\*?|let|futurelet)(?![A-Za-z])\s*\{?\s*(\\[A-Za-z]+|[^\s{}])/g;
  const CONTROL_WORD = /\\[A-Za-z]+/g;
  // A macro whose uses cannot be bounded by its length: parameters copy their argument, a built name can call anything, an environment is two.
  const UNBOUNDED = /(?:^|[^\\])(?:\\\\)*#|\\(?:csname|(?:re)?newenvironment)(?![A-Za-z])/;
  // A table made inside a macro body is not seen by the cell count.
  const TABLE_PART = /&|\\\\|\\(?:cr|newline|begin|end)(?![A-Za-z])/;
  // Built-ins that typeset their argument twice (found by nesting every command Temml 0.14 knows): n of them can grow 2^n times.
  const COPIES = /\\(?:llap|mathllap|cancelto|equilibriumRight|equilibriumLeft)(?![A-Za-z])/g;
  // What the cell count reads. In order: an environment; a \left or \right with its delimiter; other groups; row breaks; \verb text; any
  // other escape; an optional argument (it can hold its own line break); comments; braces, a bracket that may close an argument, the column mark.
  const TEX_TOKEN = /(\\begin\s*\{[^{}]*\}|\\left\s*(?:\\[A-Za-z]+|\\[\s\S]|[^\\])|\\(?:begingroup|bgroup)(?![A-Za-z]))|(\\end\s*\{[^{}]*\}|\\right\s*(?:\\[A-Za-z]+|\\[\s\S]|[^\\])|\\(?:endgroup|egroup)(?![A-Za-z]))|(\\\\|\\(?:cr|newline)(?![A-Za-z]))|\\verb\*?([^A-Za-z\s*])[\s\S]*?\4|(\\[A-Za-z]+\s*\[)|\\[\s\S]|%[^\n]*|([{}\]&])/g;
  const WEIGHT_FORMULA = 14;
  const WEIGHT_MACRO_FORMULA = 2000;    // the worst case a macro formula may grow to fills much of a page
  const WEIGHT_PER_CELL = 3;
  const TEX_CHARS_PER_WEIGHT = 2;

  /**
   * Cells of every table after padding: one counter per open environment or group, rows x widest row added when it closes, so that a line
   * break inside a group does not start a row of the table around it. O(length).
   */
  function cellsOf(tex) {
    const frame = (bracket) => ({ rows: 1, cols: 1, widest: 1, bracket });
    const open = [frame(false)];
    let total = 0;
    const close = () => { const f = open.pop(); if (f.rows > 1 || f.widest > 1) total += f.rows * f.widest; };
    TEX_TOKEN.lastIndex = 0;
    for (let found = TEX_TOKEN.exec(tex); found; found = TEX_TOKEN.exec(tex)) {
      const [, opens, closes, row, , argument, mark] = found;
      const top = open[open.length - 1];
      if (opens || argument || mark === '{') open.push(frame(Boolean(argument)));
      else if (closes || mark === '}') { if (open.length > 1) close(); } else if (mark === ']') { if (top.bracket) close(); } else if (row) { top.rows += 1; top.cols = 1; } else if (mark === '&') { top.cols += 1; top.widest = Math.max(top.widest, top.cols); }
    }
    while (open.length) close();
    return total;
  }

  /** The text of the brace group that starts at or after `from`, or '' when there is none. O(length). */
  function groupAfter(tex, from) {
    const start = tex.indexOf('{', from);
    let depth = 0;
    for (let i = start; start >= 0 && i < tex.length; i += 1) {
      if (tex[i] === '\\') i += 1;
      else if (tex[i] === '{') depth += 1;
      else if (tex[i] === '}') { depth -= 1; if (!depth) return tex.slice(start + 1, i); }
    }
    return '';
  }

  /**
   * True when the formula's own macros cannot grow it past TEX_MACRO_MAX_EXPAND copies of one body: plain names, no parameter, no body that
   * calls another of its macros or builds part of a table. Only called for a formula of at most TEX_MACRO_MAX_CHARS characters.
   */
  function boundedMacros(tex) {
    if (UNBOUNDED.test(tex)) return false;
    const definitions = Array.from(tex.matchAll(DEFINITION));
    const names = new Set(definitions.map((d) => d[1]));
    if (!definitions.length || definitions.some((d) => !/^\\[A-Za-z]+$/.test(d[1]))) return false;
    return definitions.every((d) => {
      if (/^\\(?:future)?let(?![A-Za-z])/.test(d[0])) return true; // an alias has no body; a body that calls it is caught by its name
      const body = groupAfter(tex, d.index + d[0].length);
      return !TABLE_PART.test(body) && !(body.match(CONTROL_WORD) || []).some((word) => names.has(word));
    });
  }

  const source = (reason) => ({ reason, weight: 1 });

  function formula(input) {
    const tex = String(input);
    if (tex.length > TEX_MAX_CHARS) return source('it is too long to draw');
    const cells = cellsOf(tex);
    if (cells > TEX_MAX_CELLS) return source('its table is too large to draw');
    const copying = (tex.match(COPIES) || []).length;
    if (copying && tex.length * Math.pow(2, copying) > TEX_MAX_CHARS) return source('its repeated parts could make it too large to draw');
    const weight = WEIGHT_FORMULA + Math.ceil(tex.length / TEX_CHARS_PER_WEIGHT) + cells * WEIGHT_PER_CELL;
    if (!MACRO_DEFINITION.test(tex)) return { reason: '', weight };
    if (copying || tex.length > TEX_MACRO_MAX_CHARS || !boundedMacros(tex)) return source('its macros could make it too large to draw');
    return { reason: '', weight: WEIGHT_MACRO_FORMULA, maxExpand: TEX_MACRO_MAX_EXPAND };
  }

  // ----- what a block costs ------------------------------------------------------------------------------------------

  const PAGE_WEIGHT = 5000;             // about 50 ms of drawing
  const LINE_MAX_TOKENS = 500;          // a code line with more tokens is drawn as plain text: each token is an element
  const TABLE_DRAW_WEIGHT = 6000;       // cell markup of one drawing of a table; the cells after that show their source
  const PAGE_BLOCKS = 200;              // DEC-168: a page never holds more blocks than this
  const UNIT_WEIGHT = 1000;             // a heavier block is cut, so that pages fill evenly
  const TEXT_CHARS_PER_WEIGHT = 16;     // a long text holds paths and addresses, each a button
  const WEIGHT = Object.freeze({ br: 1, mark: 1, code: 4, link: 8, image: 2, block: 1, item: 2, fence: 60, preview: 600, table: 60, cell: 2 });
  const FENCE_CHARS_PER_WEIGHT = 8;
  const FENCE_DRAWN_CHARS = 4000;       // a folded block draws its first lines only
  const TEXT_PIECE_CHARS = UNIT_WEIGHT * TEXT_CHARS_PER_WEIGHT;

  const sum = (list, weightOf) => list.reduce((n, item) => n + weightOf(item), 0);

  function inlineWeight(node) {
    switch (node.t) {
      case 'text': return 1 + Math.floor(node.v.length / TEXT_CHARS_PER_WEIGHT);
      case 'br': return WEIGHT.br;
      case 'code': return WEIGHT.code + Math.floor(node.v.length / TEXT_CHARS_PER_WEIGHT);
      case 'link': return WEIGHT.link + (node.label ? sum(node.label, inlineWeight) : 0);
      case 'image': return WEIGHT.image;
      case 'math': return formula(node.v).weight;
      default: return WEIGHT.mark + sum(node.c, inlineWeight);
    }
  }

  function fenceWeight(b) {
    const reply = Fam.lib.system.reply;
    if (reply && reply.kindOf(b.info, b.text)) return WEIGHT.preview;
    return WEIGHT.fence + Math.floor(Math.min(b.text.length, FENCE_DRAWN_CHARS) / FENCE_CHARS_PER_WEIGHT);
  }

  /**
   * The first page of a table (at most 50 rows of 50 columns): each cell weighed by what it would draw, formulas included, up to
   * TABLE_DRAW_WEIGHT, past which the cells show their source. A cell is not read once the budget is spent. O(characters read).
   */
  function tableWeight(b) {
    const tables = Fam.lib.chat.tables;
    const cols = Math.min(b.head.length, tables.PAGE_COLS);
    let cells = 0;
    let markup = 0;
    [b.head].concat(b.rows.slice(0, tables.MAX_ROWS)).forEach((row) => {
      for (let i = 0; i < cols; i += 1) {
        cells += 1;
        if (i < row.length && markup < TABLE_DRAW_WEIGHT) markup += sum(Fam.lib.chat.parseInline(String(row[i])), inlineWeight);
      }
    });
    return WEIGHT.table + cells * WEIGHT.cell + Math.min(markup, TABLE_DRAW_WEIGHT);
  }

  // ----- cutting blocks into units -----------------------------------------------------------------------------------

  /** A text longer than one piece is cut after a space, so that no path or address is broken. O(length). */
  function textPieces(node) {
    const out = [];
    let from = 0;
    while (node.v.length - from > TEXT_PIECE_CHARS) {
      const space = node.v.lastIndexOf(' ', from + TEXT_PIECE_CHARS);
      const end = space > from ? space + 1 : node.v.indexOf(' ', from + TEXT_PIECE_CHARS) + 1;
      if (end <= from) break;
      out.push({ t: 'text', v: node.v.slice(from, end) });
      from = end;
    }
    out.push(from ? { t: 'text', v: node.v.slice(from) } : node);
    return out;
  }

  /** `items` ([{value, weight}]) in runs of at most UNIT_WEIGHT; a single heavier item is a run of its own. O(items). */
  function runs(items) {
    const out = [];
    let run = null;
    items.forEach((item) => {
      if (!run || run.weight + item.weight > UNIT_WEIGHT) { run = { values: [], weight: 0 }; out.push(run); }
      run.values.push(item.value);
      run.weight += item.weight;
    });
    return out;
  }

  const piece = (block, over, i) => Object.assign({}, block, over, i ? { cont: true } : {});
  const weighed = (nodes) => nodes.map((node) => ({ value: node, weight: inlineWeight(node) }));

  function proseUnits(b) {
    const parts = weighed([].concat(...b.c.map((node) => (node.t === 'text' ? textPieces(node) : [node]))));
    const cut = runs(parts);
    if (cut.length < 2) return [{ block: b, weight: WEIGHT.block + sum(parts, (p) => p.weight) }];
    // A heading keeps its first piece; the rest reads as its paragraph, so that no second heading appears.
    return cut.map((run, i) => ({ block: i && b.t === 'h' ? { t: 'p', c: run.values, cont: true } : piece(b, { c: run.values }, i), weight: WEIGHT.block + run.weight }));
  }

  /**
   * A quote, an alert or a list item is cut only when it does not fit one page: a cut shows as two of them, so one that fits stays whole.
   * `whole` = [value, weight of its content] or the pieces of at most UNIT_WEIGHT, each with its share of the content.
   */
  function fit(blocks) {
    const inner = units(blocks);
    const weight = sum(inner, (u) => u.weight);
    return weight <= PAGE_WEIGHT ? [{ values: blocks, weight }] : runs(inner.map((u) => ({ value: u.block, weight: u.weight })));
  }

  function containerUnits(b) {
    const cut = fit(b.c);
    return cut.map((run, i) => ({ block: cut.length === 1 ? b : piece(b, { c: run.values }, i), weight: WEIGHT.item + run.weight }));
  }

  function itemParts(item) {
    const cut = fit(item.c);
    if (cut.length === 1) return [{ value: item, weight: WEIGHT.item + cut[0].weight }];
    return cut.map((run, i) => ({ value: piece(item, i ? { c: run.values, checked: null } : { c: run.values }, i), weight: WEIGHT.item + run.weight }));
  }

  function listUnits(b) {
    let start = b.start;
    return runs([].concat(...b.items.map(itemParts))).map((run, i) => {
      const block = piece(b, { items: run.values, start }, i);
      start += run.values.filter((item) => !item.cont).length;
      return { block, weight: WEIGHT.block + run.weight };
    });
  }

  function unitsOf(b) {
    switch (b.t) {
      case 'p':
      case 'h': return proseUnits(b);
      case 'list': return listUnits(b);
      case 'quote':
      case 'alert': return containerUnits(b);
      case 'code': return [{ block: b, weight: fenceWeight(b) }];
      case 'table': return [{ block: b, weight: tableWeight(b) }];
      case 'math': return [{ block: b, weight: formula(b.v).weight }];
      default: return [{ block: b, weight: WEIGHT.block }];
    }
  }

  function units(blocks) {
    const out = [];
    blocks.forEach((b) => unitsOf(b).forEach((u) => out.push(u)));
    return out;
  }

  function pageEnd(list, from) {
    let weight = 0;
    let end = from;
    while (end < list.length && end - from < PAGE_BLOCKS && (end === from || weight + list[end].weight <= PAGE_WEIGHT)) { weight += list[end].weight; end += 1; }
    return end;
  }

  const inline = (nodes) => sum(nodes, inlineWeight);

  Fam.lib.system.renderCost = { PAGE_BLOCKS, PAGE_WEIGHT, LINE_MAX_TOKENS, TABLE_DRAW_WEIGHT, formula, inline, units, pageEnd };
}(window.Fam = window.Fam || {}));
