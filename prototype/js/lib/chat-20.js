/*
 * chat-20: Markdown tables in the chat (owner "owner feedback 2026-12-22", feature 4). Exposes Fam.lib.chat.tables. chat-01 parses a
 * GFM table into a block {t:'table', align, head, rows} (cells are Markdown source) and calls tables.render(block, env, kit) at render time.
 *
 *   tables.MAX_ROWS                        50: a table with more body rows shows the first 50 and a "Show all N rows" button.
 *   tables.render(block, env, kit) -> Node a bar (size, copy menu), the table (the only element that scrolls sideways) and, when cut, the button.
 *                                          kit = {inline(text) -> Node[], plain(text) -> string, copy(text) -> Promise<bool>, truncated, key}.
 *   tables.toMarkdown(block) -> string     the table as GFM source (alignment row kept, "|" escaped).
 *   tables.toTsv(block, plain) -> string   tab-separated, one line per row; tabs and line breaks inside a cell become one space.
 *   tables.summary(block) -> string        "3 columns, 12 rows" (accessible name and bar text).
 *
 * Complexity: render, toMarkdown and toTsv are O(cells); with more than MAX_ROWS rows only MAX_ROWS rows are in the DOM until "Show all".
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};
  const h = Fam.h;

  const MAX_ROWS = 50;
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

  function toMarkdown(block) {
    const line = (cells) => '| ' + block.head.map((_, i) => escapePipe(cells[i])).join(' | ') + ' |';
    const rule = '| ' + block.head.map((_, i) => RULE[block.align[i]] || RULE_PLAIN).join(' | ') + ' |';
    return [line(block.head), rule].concat(block.rows.map(line)).join('\n') + '\n';
  }

  function toTsv(block, plain) {
    const clean = (text) => (plain ? plain(cellText(text)) : cellText(text)).replace(/[\t\r\n]+/g, ' ').trim();
    const line = (cells) => block.head.map((_, i) => clean(cells[i])).join('\t');
    return [line(block.head)].concat(block.rows.map(line)).join('\n') + '\n';
  }

  function cellNode(tag, text, i, block, kit) {
    return h(tag, { dataset: { align: block.align[i] || null }, scope: tag === 'th' ? 'col' : null }, kit.inline(text));
  }

  function tableOf(block, limit, kit) {
    const rows = block.rows.slice(0, limit);
    return h('table', { class: 'fam-tx-table' },
      h('thead', null, h('tr', null, block.head.map((t, i) => cellNode('th', t, i, block, kit)))),
      h('tbody', null, rows.map((row) => h('tr', null, block.head.map((_, i) => cellNode('td', row[i], i, block, kit))))));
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

  /** One table: bar (size left, copy right), the scrolling table, then "Show all N rows" when it was cut at MAX_ROWS. */
  function render(block, env, kit) {
    const total = block.rows.length;
    const copy = h('button', { type: 'button', class: 'fam-tx-ract', aria: { label: 'Copy table', haspopup: 'menu' } }, Fam.icon('copy'));
    copy.addEventListener('click', () => copyMenu(copy, block, env, kit));
    const bar = h('div', { class: 'fam-tx-tbl__bar' }, h('span', { class: 'fam-tx-tbl__meta' }, summary(block)), copy);
    const key = kit.key || Fam.id('fam-tx-table');
    const body = kit.truncated(env, key, total, MAX_ROWS, (limit) => {
      const wrap = h('div', { class: 'fam-tx-table-wrap', tabindex: '0', role: 'group', aria: { label: 'Table, ' + summary(block) } }, tableOf(block, limit, kit));
      return wrap;
    }, { unit: 'row', label: 'Show all ' + plural(total, 'row') });
    return h('div', { class: 'fam-tx-tbl', dataset: { rows: String(total), cols: String(block.head.length) } }, bar, body);
  }

  Fam.lib.chat.tables = { MAX_ROWS, render, toMarkdown, toTsv, summary };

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
