/*
 * system-09: code blocks of a reply (owner batch B3 "Reading replies", DEC-169). Exposes Fam.lib.system.codeBlock and .ansi.
 *
 *   codeBlock.render(text, {info, env, key, bare}) -> figure
 *     info   the fence's info string: "ts", "ts src/app.ts", "ts title=x.ts", "ts:src/app.ts" or a file name alone
 *     env    the renderer's environment {sessionId, handlers, state, paths}; paths and web addresses in the code become links
 *     bare   no header: the source view of a preview box
 *     A header (file name or language, Copy, Wrap, Open) stays in view while the block scrolls by. More than FOLD_LINES lines fold behind
 *     "Show more"; an opened block grows a page at a time (PAGE_LINES lines or PAGE_TOKENS tokens). A line with very many tokens or links is
 *     plain text. Nothing is executed or written to disk. O(length); DOM: O(shown lines).
 *   codeBlock.parseInfo(info) -> {lang, file}
 *   ansi.has(text) -> bool; ansi.lines(text) -> [[{text, style}]]; ansi.node(run) -> Node   SGR colours only; other sequences are dropped
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const FOLD_LINES = 20;
  const PAGE_LINES = 2000;
  const PAGE_TOKENS = 6000;        // a page of an opened block also ends here: each token is an element (about 60 ms)
  const LINE_MAX_LINKS = 100;      // a line naming more paths and addresses is drawn without links
  const VIEWER_SCREEN = 'SC-103';
  const COPIED = 'Code copied';
  // Every escape sequence that is not a colour: cursor moves, line clears, window titles.
  const NON_SGR = /\u001b\[[0-9;:?]*[ -/]*[@-ln-~]|\u001b\][^\u0007\u001b]*(?:\u0007|\u001b\\)/g;
  const INFO_ATTR = /(?:^|\s)(?:title|file|filename)=(?:"([^"]*)"|'([^']*)'|(\S+))/i;
  const INFO_PAIR = /^([A-Za-z0-9_+#.-]{1,24}):(.+)$/;

  const chat = () => Fam.lib.chat;
  const vendor = () => Fam.vendor;
  const toast = (text) => Fam.ui.toast({ text });

  // ---- ANSI ----------------------------------------------------------------------------------------------------------

  const hasSgr = (text) => text.indexOf('\u001b[') >= 0 && vendor().sgr.hasSgr(text);

  /** Styled runs split at line ends. O(length). */
  function ansiLines(text) {
    const lines = [[]];
    vendor().sgr.runs(String(text).replace(NON_SGR, '')).forEach((run) => {
      run.text.replace(/\r\n?/g, '\n').split('\n').forEach((part, i) => {
        if (i > 0) lines.push([]);
        if (part) lines[lines.length - 1].push({ text: part, style: run.style });
      });
    });
    return lines;
  }

  // Code is never bold: "bold" shows as the bright variant of a named colour, the classic terminal reading.
  const colourName = (colour, bold) => (bold && colour.indexOf('bright-') !== 0 ? 'bright-' + colour : colour);

  /** A run as a span with classes (a 256 or true colour goes through a custom property) or as plain text. */
  function ansiNode(run) {
    const style = run.style || {};
    const classes = ['dim', 'italic', 'underline', 'inverse', 'strike'].filter((flag) => style[flag]).map((flag) => 'fam-ansi-' + flag);
    const custom = [];
    ['fg', 'bg'].forEach((layer) => {
      const colour = style[layer];
      if (colour === undefined) return;
      if (typeof colour === 'string') classes.push('fam-ansi-' + layer + '-' + colourName(colour, layer === 'fg' && style.bold));
      else { classes.push('fam-ansi-' + layer + '-rgb'); custom.push(['--fam-ansi-' + layer, 'rgb(' + colour.join(' ') + ')']); }
    });
    const text = Fam.text.safe(run.text);
    if (!classes.length) return document.createTextNode(text);
    const el = h('span', { class: classes }, text);
    custom.forEach(([name, value]) => el.style.setProperty(name, value));
    return el;
  }

  // ---- the info string ------------------------------------------------------------------------------------------------

  const extOf = (file) => { const m = /\.([A-Za-z0-9]+)$/.exec(file); return m ? m[1].toLowerCase() : ''; };
  const fileWord = (word) => Boolean(word) && (word.indexOf('/') >= 0 || Boolean(vendor().paths.pathOf(word)));

  function parseInfo(info) {
    const text = String(info || '').trim();
    const words = text.split(/\s+/).filter(Boolean);
    const first = words[0] || '';
    const pair = INFO_PAIR.exec(first);
    if (pair && fileWord(pair[2])) return { lang: pair[1].toLowerCase(), file: pair[2] };
    if (fileWord(first)) return { lang: extOf(first), file: first };
    const lang = vendor().formats.langOf(first);
    const attr = INFO_ATTR.exec(text);
    const named = attr ? attr[1] || attr[2] || attr[3] : (fileWord(words[1]) ? words[1] : '');
    return { lang, file: named || '' };
  }

  // ---- lines ---------------------------------------------------------------------------------------------------------

  const tokenNode = (cls) => (part) => (cls ? h('span', { class: 'fam-tx-tok-' + cls }, part) : document.createTextNode(part));

  /** Every line as pieces {text, node(part)}, the shape replyLinks.weave takes. */
  function piecesOf(text, lang) {
    if (lang === 'ansi' || hasSgr(text)) {
      return ansiLines(text).map((runs) => runs.map((run) => ({ text: Fam.text.safe(run.text), node: (part) => ansiNode({ text: part, style: run.style }) })));
    }
    return chat().highlight(Fam.text.safe(text), lang).map((tokens) => tokens.map((tok) => ({ text: tok.text, node: tokenNode(tok.cls) })));
  }

  const maxTokens = () => Fam.lib.system.renderCost.LINE_MAX_TOKENS;

  function lineNode(pieces, env) {
    const links = Fam.lib.system.replyLinks;
    const plain = pieces.length > maxTokens();
    const text = plain || env ? pieces.map((p) => p.text).join('') : '';
    const found = env ? links.hits(text, env.paths) : [];
    const shown = plain ? [{ text, node: (part) => document.createTextNode(part) }] : pieces;
    const nodes = found.length && found.length <= LINE_MAX_LINKS ? links.weave(shown, found, env) : shown.map((p) => p.node(p.text));
    return h('span', { class: 'fam-tx-line' }, nodes);
  }

  /** Where the page that starts at line `from` ends: PAGE_LINES lines or PAGE_TOKENS tokens, at least one line. O(page). */
  function pageEnd(lines, from) {
    let tokens = 0;
    let end = from;
    while (end < lines.length && end - from < PAGE_LINES && tokens < PAGE_TOKENS) {
      tokens += Math.min(lines[end].length, maxTokens());
      end += 1;
    }
    return end;
  }

  // ---- the block -----------------------------------------------------------------------------------------------------

  /** The `pre` with its fold: the first FOLD_LINES lines, then "Show more" (PAGE_LINES at a time) and "Show less". */
  function body(lines, o, label) {
    const code = h('code', { class: o.lang ? 'language-' + o.lang.replace(/[^\w+#.-]/g, '') : null });
    const pre = h('pre', { class: 'fam-tx-pre', tabindex: '0', role: 'group', aria: { label } }, code);
    const more = h('button', { type: 'button', class: 'fam-cb__more' });
    const state = o.env && o.env.state;
    const key = o.key + ':more';
    let drawn = 0;
    let tail = code; // where the last drawn line sits: the code element, then one block per further page
    const folded = Math.min(lines.length, FOLD_LINES);
    const opened = () => Math.max(folded, pageEnd(lines, 0));
    let shown = state && state.isOpen(key) ? opened() : folded;

    // A further page is a block of its own: the lines above, off screen, are not laid out again when it is added.
    function append(to) {
      const page = drawn ? h('span', { class: 'fam-cb__page' }) : code;
      if (drawn && to > drawn) { tail.append('\n'); code.append(page); tail = page; }
      for (let i = 0; drawn < to; drawn += 1, i += 1) {
        if (i) tail.append('\n');
        tail.append(lineNode(lines[drawn], o.env));
      }
    }

    function paint() {
      if (shown < drawn) { Fam.clear(code); drawn = 0; tail = code; }
      if (!drawn) { append(folded); }
      if (shown > drawn) append(shown);
      const rest = lines.length - shown;
      more.hidden = lines.length <= FOLD_LINES;
      more.textContent = rest > 0 ? 'Show more' : 'Show less';
      more.setAttribute('aria-expanded', String(shown > FOLD_LINES));
      more.setAttribute('aria-label', rest > 0 ? 'Show more: ' + Fam.format.count(rest, 'more line') : 'Show less');
    }

    more.addEventListener('click', () => {
      shown = shown >= lines.length ? folded : pageEnd(lines, shown);
      if (state) state.setOpen(key, shown > FOLD_LINES);
      paint();
      if (shown === FOLD_LINES) more.scrollIntoView({ block: 'nearest' });
    });
    paint();
    return [pre, more];
  }

  function copyButton(text) {
    const button = h('button', { type: 'button', class: 'fam-cb__btn', title: 'Copy code', aria: { label: 'Copy code' } }, Fam.icon('copy', { size: 16 }));
    const reset = () => { button.setAttribute('aria-label', 'Copy code'); Fam.clear(button).append(Fam.icon('copy', { size: 16 })); };
    button.addEventListener('click', () => {
      Fam.lib.files.fileOps.copyText(text).then((ok) => {
        if (!ok) { toast('Could not copy'); return; }
        button.setAttribute('aria-label', COPIED);
        Fam.clear(button).append(Fam.icon('check', { size: 16 }));
        Fam.a11y.announce(COPIED, 'polite');
      });
    });
    button.addEventListener('blur', reset);
    return button;
  }

  function wrapButton(figure, o) {
    const state = o.env && o.env.state;
    const key = o.key + ':nowrap';
    const button = h('button', { type: 'button', class: 'fam-cb__btn', title: 'Wrap long lines', aria: { label: 'Wrap long lines' } }, Fam.icon('word-wrap', { size: 16 }));
    const set = (wrap) => { figure.dataset.wrap = wrap ? 'on' : 'off'; button.setAttribute('aria-pressed', String(wrap)); };
    button.addEventListener('click', () => {
      const wrap = figure.dataset.wrap !== 'on';
      set(wrap);
      if (state) state.setOpen(key, !wrap);
    });
    set(!(state && state.isOpen(key)));
    return button;
  }

  /** The header's name: the file (a link when it exists on the computer), else the language. */
  function nameNode(info, env) {
    const hit = info.file && env && env.paths ? vendor().paths.codePathOf(info.file) : null;
    if (hit && env.paths.find(hit.path)) {
      const links = Fam.lib.system.replyLinks;
      return links.anchor(links.targetOf({ type: 'path', path: hit.path, line: hit.line || 0 }, env), Fam.text.safe(info.file));
    }
    return Fam.text.safe(info.file || info.lang || 'text');
  }

  // The viewer names the chat it shows, so it closes with it.
  function openViewer(text, info, env) {
    Fam.ui.open(VIEWER_SCREEN, { title: info.file ? Fam.path.basename(info.file) : info.lang || 'Code', text, sessionId: env && env.sessionId });
  }

  /** What Copy and Open hand on: hidden characters made visible, terminal colour codes left out. */
  const plainOf = (text) => Fam.text.safe(hasSgr(text) ? ansiLines(text).map((runs) => runs.map((r) => r.text).join('')).join('\n') : text);

  function render(text, opts) {
    const source = String(text === undefined || text === null ? '' : text);
    const o = Object.assign({ key: Fam.id('fam-cb') }, opts);
    if (!o.key) o.key = Fam.id('fam-cb');
    const info = parseInfo(o.info);
    const label = 'Code' + (info.lang ? ', ' + info.lang : '');
    const parts = body(piecesOf(source, info.lang), Object.assign({}, o, { lang: info.lang }), label);
    if (o.bare) return h('figure', { class: 'fam-tx-code fam-tx-code-bare fam-cb', dataset: { wrap: 'on' } }, parts);
    const figure = h('figure', { class: 'fam-tx-code fam-cb' });
    const plain = plainOf(source);
    const head = h('figcaption', { class: 'fam-cb__head' },
      h('span', { class: 'fam-cb__name' }, nameNode(info, o.env)),
      copyButton(plain), wrapButton(figure, o),
      h('button', { type: 'button', class: 'fam-cb__btn', title: 'Open in code viewer', aria: { label: 'Open in code viewer' }, on: { click: () => openViewer(plain, info, o.env) } }, Fam.icon('go-to-file', { size: 16 })));
    figure.append(head, ...parts);
    return figure;
  }

  Fam.lib.system.ansi = { has: hasSgr, lines: ansiLines, node: ansiNode };
  Fam.lib.system.codeBlock = { FOLD_LINES, PAGE_LINES, render, parseInfo };
}(window.Fam = window.Fam || {}));
