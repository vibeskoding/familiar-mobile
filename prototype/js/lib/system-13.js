/*
 * system-13: what a reply costs to draw, so that no reply can freeze the screen. Exposes Fam.lib.system.renderCost. Pure: no DOM.
 * Nothing is cut: a costly reply comes a page at a time, and a costly formula shows its source.
 *
 *   renderCost.formula(tex) -> {reason, weight}
 *       reason: why the source shows without asking Temml ('' = typeset; only a very long source). weight: an estimate for paging.
 *       What a formula may produce is not guessed from its source: Temml counts it while it works (renderCost.budget).
 *   renderCost.budget() -> {cells, elements, tokens}, a fresh FORMULA_BUDGET; the formulas of one drawing share one object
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

  // What all formulas of one drawing (a reply's page, a table step, a preview) may produce together; Temml counts it (vendor patch,
  // tools/temml-budget.js). About 0.2 s of typesetting and layout.
  const FORMULA_BUDGET = Object.freeze({ cells: 2000, elements: 30000, tokens: 20000 });
  const TEX_MAX_CHARS = 8000;           // a cheap early exit: reading a longer source takes Temml more than 0.1 s before anything is produced
  const WEIGHT_FORMULA = 14;
  const WEIGHT_PER_BREAK = 4;           // a column mark or a line break is likely a table cell
  const WEIGHT_MACROS = 1000;           // a formula with its own macros may grow: few of them on a page
  const TEX_CHARS_PER_WEIGHT = 2;
  const MACRO_DEFINITION = /\\(?:[gex]?def|(?:re)?newcommand|providecommand|let)(?![A-Za-z])/;
  const CELL_HINT = /&|\\\\/g;

  const budget = () => Object.assign({}, FORMULA_BUDGET);

  /** `reason`: why the source is shown without asking Temml. `weight`: an estimate for paging only, never a guard. O(length). */
  function formula(input) {
    const tex = String(input);
    if (tex.length > TEX_MAX_CHARS) return { reason: 'it is too long to draw', weight: 1 };
    const cells = (tex.match(CELL_HINT) || []).length;
    const macros = MACRO_DEFINITION.test(tex) ? WEIGHT_MACROS : 0;
    return { reason: '', weight: WEIGHT_FORMULA + Math.ceil(tex.length / TEX_CHARS_PER_WEIGHT) + cells * WEIGHT_PER_BREAK + macros };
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
  const FENCE_DRAWN_CHARS = 4000;       // one piece of a block (system-09): the others are plain text until they come near the view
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

  Fam.lib.system.renderCost = { PAGE_BLOCKS, PAGE_WEIGHT, LINE_MAX_TOKENS, TABLE_DRAW_WEIGHT, FORMULA_BUDGET, budget, formula, inline, units, pageEnd };
}(window.Fam = window.Fam || {}));
