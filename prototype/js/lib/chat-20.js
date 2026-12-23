/*
 * chat-20: tables in the chat: Markdown tables (owner feedback 2026-12-22, feature 4) and CSV or TSV blocks (B3). Exposes Fam.lib.chat.tables. chat-01 parses a
 * GFM table into a block {t:'table', align, head, rows} (cells are Markdown source) and calls tables.render(block, env, kit) at render time.
 *
 *   tables.MAX_ROWS                        50: a table with more body rows shows the first 50 and a "Show all N rows" button; more than
 *                                          PAGE_ROWS further rows come PAGE_ROWS at a time ("Show 500 more rows").
 *   tables.alignment(block, i, plain)      column i: 'right' when every filled body cell is a number or an amount, else the Markdown's own.
 *   tables.PAGE_COLS                       50: a wider table shows 50 columns and "Show 50 more columns". Rows are not padded to a wide
 *                                          header: a row holds its own cells (plus empty ones when at most PAD_CELLS are missing), so a
 *                                          wide header over short rows costs the cells that exist, not rows x columns.
 *   tables.render(block, env, kit) -> Node a bar (size, copy menu), the table and, when cut, the button. Cells wrap; the table scrolls
 *                                          sideways only when its columns' minimum width (6 characters) does not fit.
 *                                          kit = {inline(text) -> Node[], plain(text) -> string, copy(text) -> Promise<bool>, paged, key,
 *                                          begin() (optional: a drawing starts)}.
 *   tables.toMarkdown(block) -> string     the table as GFM source (alignment row kept, "|" escaped).
 *   tables.toTsv(block, plain) -> string   tab-separated, one line per row; tabs and line breaks inside a cell become one space.
 *   tables.summary(block) -> string        "3 columns, 12 rows" (accessible name and bar text).
 *
 * Complexity: each drawing is O(new cells + rows x new columns for alignment); toMarkdown and toTsv O(cells in the source).
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};
  const h = Fam.h;

  const MAX_ROWS = 50;
  const PAGE_ROWS = 500;
  const PAGE_COLS = 50;
  const PAD_CELLS = 3; // a row missing at most this many cells is padded; a shorter row is left as it is
  const MAX_POSITIONS = 1000000; // shown rows x shown columns the table's layout can take (about 0.15 s); past it the table shows its source
  // A number, an amount or a quantity: sign, a currency mark or code, grouped or plain digits, decimals, a unit. Not a date, not "1.2.3".
  const RE_NUMERIC = /^\(?[+\-\u2212]?\s?(?:(?:[$\u20ac\u00a3\u00a5\u20b9]|Rp\.?|[A-Z]{3})\s?)?[+\-\u2212]?(?:\d{1,3}(?:[.,\u00a0 ]\d{3})+|\d+)(?:[.,]\d+)?\s?(?:%|[$\u20ac\u00a3\u00a5\u20b9]|[A-Z]{3}|[kKMGT]i?B|B|ms|s|x|k|M)?\)?$/;
  const BLANK_CELLS = new Set(['', '-', '\u2013', '\u2014', 'n/a', 'N/A']);
  const RULE = { left: ':---', center: ':---:', right: '---:' };
  const RULE_PLAIN = '---';
  const COPY_FORMATS = Object.freeze([
    { id: 'markdown', label: 'Copy as Markdown', icon: 'markdown', done: 'Table copied as Markdown' },
    { id: 'tsv', label: 'Copy as TSV', icon: 'table', done: 'Table copied as TSV' },
  ]);

  const cellText = (text) => String(text === undefined || text === null ? '' : text);
  const plural = (n, word) => n + ' ' + word + (n === 1 ? '' : 's');
  const escapePipe = (text) => cellText(text).replace(/\|/g, '\\|').replace(/\r?\n/g, ' ');

  function summary(block) {
    return plural(block.head.length, 'column') + ', ' + plural(block.rows.length, 'row');
  }

  // The cells a copy writes for one row. A short row stays short (GFM reads the missing cells as empty), so a wide header over short rows
  // does not become rows x columns of text.
  const rowCells = (block, cells) => cells.slice(0, block.head.length);

  function toMarkdown(block) {
    const line = (cells) => '| ' + rowCells(block, cells).map(escapePipe).join(' | ') + ' |';
    const rule = '| ' + block.head.map((_, i) => RULE[block.align[i]] || RULE_PLAIN).join(' | ') + ' |';
    return [line(block.head), rule].concat(block.rows.map(line)).join('\n') + '\n';
  }

  function toTsv(block, plain) {
    const clean = (text) => (plain ? plain(cellText(text)) : cellText(text)).replace(/[\t\r\n]+/g, ' ').trim();
    const line = (cells) => rowCells(block, cells).map(clean).join('\t');
    return [line(block.head)].concat(block.rows.map(line)).join('\n') + '\n';
  }

  // Over every row, so the alignment does not change when more rows are shown. O(rows) for one column.
  function alignment(block, i, plain) {
    let numbers = 0;
    const numeric = block.rows.every((row) => {
      const source = cellText(row[i]);
      const text = (plain && source ? plain(source) : source).trim();
      if (BLANK_CELLS.has(text)) return true;
      numbers += 1;
      return RE_NUMERIC.test(text);
    });
    return numeric && numbers > 0 ? { align: 'right', numeric: true } : { align: block.align[i] || null, numeric: false };
  }

  function cellNode(tag, text, column, kit) {
    // The inner block carries the column's minimum width: a table cell ignores min-width of its own.
    return h(tag, { dataset: { align: column.align, numeric: column.numeric ? '' : null }, scope: tag === 'th' ? 'col' : null }, h('div', { class: 'fam-tx-cell' }, kit.inline(text)));
  }

  function copyMenu(anchor, block, env, kit) {
    const toast = (text) => { if (Fam.ui && Fam.ui.toast) Fam.ui.toast({ text }); };
    Fam.ui.menu({
      anchor, title: 'Copy table',
      items: COPY_FORMATS.map((f) => ({
        label: f.label, icon: f.icon,
        onClick: () => {
          const text = f.id === 'markdown' ? toMarkdown(block) : toTsv(block, kit.plain);
          kit.copy(text).then((ok) => toast(ok ? f.done : 'Could not copy'));
        },
      })),
    });
  }

  /**
   * The table's body as it grows: rows and columns are appended, never drawn again, so each "Show more" costs what it adds. Rows are not
   * padded to a wide header: a row holds its own cells and, when at most PAD_CELLS are missing, empty ones. (A cell spanning the gap would
   * make the table's layout cost rows x columns.)
   */
  function grid(block, kit) {
    const columns = [];
    const rows = [];
    const head = h('tr');
    const body = h('tbody');
    const table = h('table', { class: 'fam-tx-table' }, h('thead', null, head), body);
    // Brings one row up to the shown columns. O(cells added).
    const fill = (tr, row) => {
      const last = columns.length - row.length > PAD_CELLS ? Math.min(columns.length, row.length) : columns.length;
      for (let i = tr.childElementCount; i < last; i += 1) tr.append(cellNode('td', cellText(row[i]), columns[i], kit));
    };
    return {
      table,
      get columns() { return columns.length; },
      widen(count) {
        for (let i = columns.length; i < Math.min(block.head.length, count); i += 1) {
          columns.push(alignment(block, i, kit.plain));
          head.append(cellNode('th', cellText(block.head[i]), columns[i], kit));
        }
        rows.forEach((tr, r) => fill(tr, block.rows[r]));
      },
      addRows(to) {
        for (let r = rows.length; r < to; r += 1) {
          const tr = h('tr');
          fill(tr, block.rows[r]);
          rows.push(tr);
          body.append(tr);
        }
      },
    };
  }

  /**
   * One table: bar (size left, copy right), the table, "Show all N rows" past MAX_ROWS and "Show more columns" past PAGE_COLS. Past
   * MAX_POSITIONS the next page shows the table's source instead.
   */
  function render(block, env, kit) {
    const total = block.rows.length;
    const copy = h('button', { type: 'button', class: 'fam-tx-ract', aria: { label: 'Copy table', haspopup: 'menu' } }, Fam.icon('copy'));
    copy.addEventListener('click', () => copyMenu(copy, block, env, kit));
    const bar = h('div', { class: 'fam-tx-tbl__bar' }, h('span', { class: 'fam-tx-tbl__meta' }, summary(block)), copy);
    const key = kit.key || Fam.id('fam-tx-table');
    const width = block.head.length;
    const colsKey = key + ':cols';
    const view = grid(block, kit);
    let shownRows = 0;
    let body = null;
    // One budget of cell markup per drawing: the first one (header and rows together), each further page and each further set of columns.
    const begin = () => { if (kit.begin) kit.begin(); };
    begin();
    view.widen(env.state.isOpen(colsKey) ? PAGE_COLS * 2 : PAGE_COLS);
    const wrap = h('div', { class: 'fam-tx-table-wrap', tabindex: '0', role: 'group', aria: { label: 'Table, ' + summary(block) } }, view.table);
    const more = h('button', { type: 'button', class: 'fam-btn fam-btn--text fam-tx-tbl__cols' });
    const label = () => {
      const rest = width - view.columns;
      more.hidden = rest <= 0;
      more.textContent = 'Show ' + Math.min(rest, PAGE_COLS) + ' more columns';
      more.setAttribute('aria-label', more.textContent + ' of ' + plural(width, 'column'));
    };
    // Too large to lay out as a table: every row and column is in the source.
    const showSource = () => {
      const source = h('pre', { class: 'fam-tx-pre fam-tx-out', tabindex: '0', role: 'group', aria: { label: 'Table source, ' + summary(block) } }, Fam.text.safe(toMarkdown(block)));
      const note = h('p', { class: 'fam-tx-tbl__meta', role: 'status' }, 'Too large to show as a table. This is its source.');
      body.replaceWith(note, source);
      more.hidden = true;
    };
    body = kit.paged(env, key, wrap, {
      total, unit: 'row', all: 'Show all ' + plural(total, 'row'),
      end: (from) => Math.min(total, from + (from ? PAGE_ROWS : MAX_ROWS)),
      draw: (from, to) => {
        // Only a click gets here: the pages drawn at once are far below the limit.
        if (to * view.columns > MAX_POSITIONS) { showSource(); return []; }
        shownRows = to;
        if (from) begin();
        view.addRows(to);
        return [];
      },
    });
    more.addEventListener('click', () => {
      env.state.setOpen(colsKey, true);
      if (shownRows * Math.min(width, view.columns + PAGE_COLS) > MAX_POSITIONS) { showSource(); return; }
      begin();
      view.widen(view.columns + PAGE_COLS);
      label();
    });
    label();
    return h('div', { class: 'fam-tx-tbl', dataset: { rows: String(total), cols: String(width) } }, bar, body, more);
  }

  Fam.lib.chat.tables = { MAX_ROWS, PAGE_ROWS, PAGE_COLS, MAX_POSITIONS, render, alignment, toMarkdown, toTsv, summary };

  // ---- Demo transcript (seed) -----------------------------------------------------------------------------------------
  // "Try new router (fork)" (s13) continues with four turns that exercise tables: a small comparison with alignment, inline code and a
  // link; a wide benchmark that scrolls sideways; a 120-row table that is cut at MAX_ROWS; then a long answer to scroll through.
  // Entry ids are fixed (e-tbl-*) so the seed bookmarks (chat-15) can point at them.
  const MINUTE_MS = 60000;
  const DEMO_SESSION = 's13';
  const DEMO_START_MS = Fam.data.base - 47 * 60 * MINUTE_MS;
  const GENERATED_ROUTES = 120;
  const AREAS = ['orders', 'invoices', 'customers', 'reports', 'settings', 'billing'];
  const LAYOUTS = ['_layout.tsx', 'shell', 'admin', 'plain'];

  const COMPARISON = [
    'Here is how the three options compare on what matters for the fork:',
    '',
    '| Option | Bundle | Nested routes | Data loading | Notes |',
    '|:--|--:|:-:|:-:|:--|',
    '| `tiny-router` | 2.1 kB | no | manual | Fits the shell, but we would write nested layouts and `<Outlet>` ourselves. |',
    '| `@atlas/route-kit` | 7.8 kB | yes | `loader()` | Our own kit, see [the design note](https://docs.example.test/route-kit). Needs a codegen step for typed params. |',
    '| File routes (`src/routes/**`) | 11.4 kB | yes | `load()` per file | Every file becomes a route, including `[id].tsx` and `_layout.tsx`, so a rename changes a URL. |',
    '| Hash router (`#/a \\| b`) |  | partly | none | Works without server rules; shown for completeness. |',
    '',
    'The kit wins on size and typing; file routes win on discoverability.',
  ].join('\n');

  const benchRows = [
    ['/', 41, 12, 9, 22, 38, 6.1, '97 %'], ['/orders', 88, 31, 24, 61, 104, 14.9, '91 %'], ['/orders/:id', 112, 40, 33, 78, 131, 18.2, '88 %'],
    ['/orders/:id/items', 131, 52, 44, 96, 162, 21.7, '84 %'], ['/invoices', 94, 33, 27, 66, 109, 15.3, '90 %'], ['/customers/:id', 120, 47, 39, 85, 140, 19.4, '86 %'],
    ['/reports/monthly', 205, 96, 82, 171, 290, 34.8, '72 %'], ['/settings/billing', 76, 25, 19, 52, 90, 12.6, '93 %'],
  ];
  const BENCHMARK = [
    'I measured each route on the Studio desktop, 200 runs each. Times are in milliseconds, bundle size is gzip.',
    '',
    '| Route | Cold | Warm | p50 | p95 | p99 | Bundle kB | Cache hit |',
    '|:--|--:|--:|--:|--:|--:|--:|--:|',
  ].concat(benchRows.map((r) => '| `' + r[0] + '` | ' + r.slice(1).join(' | ') + ' |')).join('\n');

  const generatedRows = () => {
    const rows = [];
    for (let i = 1; i <= GENERATED_ROUTES; i += 1) {
      const area = AREAS[i % AREAS.length];
      rows.push('| ' + i + ' | `/' + area + '/:id' + (i % 3 === 0 ? '/edit' : '') + '` | ' + LAYOUTS[i % LAYOUTS.length] + ' | ' + (i % 5 === 0 ? 'public' : 'signed in') + ' |');
    }
    return rows.join('\n');
  };

  const GENERATED = [
    'The kit generated this route table from `src/routes`. Every row is a real route:',
    '',
    '| # | Path | Layout | Access |',
    '|--:|:--|:--|:-:|',
    generatedRows(),
    '',
    'Rows 5, 10, 15 and so on are public; the rest need a session.',
  ].join('\n');

  const RECOMMENDATION = [
    '## Recommendation',
    '',
    'Ship `@atlas/route-kit`. It is the smallest option that has nested routes, and it keeps URLs independent of file names.',
    '',
    '### What changes',
    '',
    '- Every `<Link to="...">` gets a typed `route()` helper, so a typo fails the build instead of the page.',
    '- `loader()` replaces the `useEffect` fetches in the orders and invoices screens.',
    '- The shell keeps one `<Outlet>`; nested layouts move into `_layout.tsx` files.',
    '- Deep links from notifications keep working because the path table stays the same.',
    '',
    '### Migration steps',
    '',
    '1. Add the kit and run the codegen once to produce `routes.gen.ts`.',
    '2. Move the orders area first; it has the most nesting and the best tests.',
    '3. Replace the `useEffect` fetches with loaders, one screen per commit.',
    '4. Delete the old router when `grep -rn "react-router" src` finds nothing.',
    '',
    '```ts',
    'export const route = defineRoutes({',
    "  orders: '/orders/:id',",
    "  items: '/orders/:id/items',",
    '});',
    '```',
    '',
    '### Risks',
    '',
    'The codegen step must run before the type check in CI, or the typed helpers are stale. Hash URLs from old bookmarks need a one-time redirect, which the kit supports in about ten lines.',
  ].join('\n');

  const demoEntries = () => {
    const at = (n) => DEMO_START_MS + n * MINUTE_MS;
    return [
      { id: 'e-tbl-u1', type: 'user', ts: at(1), text: 'Compare the router options in a table.' },
      { id: 'e-tbl-a1', type: 'assistant', ts: at(2), text: COMPARISON },
      { id: 'e-tbl-u2', type: 'user', ts: at(4), text: 'Show the benchmark per route and the full list of generated routes.' },
      { id: 'e-tbl-a2', type: 'assistant', ts: at(6), text: BENCHMARK + '\n\n' + GENERATED },
      { id: 'e-tbl-u3', type: 'user', ts: at(9), text: 'So which one do we ship, and what breaks when we switch? Keep it short enough to paste into the pull request description, and mention the deep links.' },
      { id: 'e-tbl-a3', type: 'assistant', ts: at(11), text: RECOMMENDATION },
    ];
  };

  Fam.data.extend('transcripts.' + DEMO_SESSION, (list) => (list || []).concat(demoEntries()));
}(window.Fam = window.Fam || {}));
