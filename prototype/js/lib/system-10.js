/*
 * system-10: what a reply can be drawn as (owner batch B3 "Reading replies", DEC-170..DEC-172). Exposes Fam.lib.system.reply.
 * One box (Preview | Source, Copy, full screen) and one registry of formats (Strategy): Mermaid, draw.io, Excalidraw, SVG, CSV, TSV, math.
 * Everything is drawn on the phone from the reply's own text. Nothing is fetched, no script of the content runs; a picture is an <img> of a
 * data: URL (no script, no loads), Mermaid's SVG is cleaned before it enters the page, and the page's policy blocks remote requests.
 *
 *   reply.kindOf(info, text) -> a format id or ''     the shared detection of familiar-vscode (renderDetect fixtures): prose is never guessed
 *   reply.box(kind, source, {env, key, title}) -> figure
 *   reply.draw(kind, source, {dark}) -> Promise<{node, width?, height?}>     what the box and the full screen viewer show
 *   reply.math(tex, display) -> node                  inline or display math; the source shows until Temml has loaded, and on an error
 *   reply.loadScript(src) -> Promise                  one <script> per file, from the app folder only
 *   reply.clean(svg) -> svg                           removes scripts, event handlers, outside references and links from a drawn SVG
 *
 * Complexity: detection O(512 characters of head); a table O(cells); cleaning O(elements + attributes); drawing per format (see each).
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const BOX_MIN_H = 120;
  const BOX_MAX_H = 320;
  const FALLBACK_W = 300;
  const ERROR_MAX_CHARS = 140;
  const ICON_PX = 16;
  const HEAD_CHARS = 512;
  const TEMML_SRC = 'vendor/temml/temml.min.js';
  const TEMML_CSS = 'vendor/temml/temml.css';
  const FULL_SCREEN = 'SC-100';

  const vendor = () => Fam.vendor;
  const isDark = () => Fam.layout.get().theme === 'dark';
  const oneLine = (error) => Fam.text.truncate(String((error && error.message) || error || 'it could not be read').split('\n').map((l) => l.trim()).find(Boolean) || 'it could not be read', ERROR_MAX_CHARS);

  // ---- scripts -------------------------------------------------------------------------------------------------------

  const scripts = new Map();
  function loadScript(src) {
    if (!scripts.has(src)) {
      scripts.set(src, new Promise((resolve, reject) => {
        const script = document.createElement('script');
        script.src = src;
        script.onload = () => resolve();
        script.onerror = () => { scripts.delete(src); script.remove(); reject(new Error('The renderer could not be loaded.')); };
        document.head.append(script);
      }));
    }
    return scripts.get(src);
  }

  // ---- cleaning a drawn SVG ------------------------------------------------------------------------------------------

  const BANNED = new Set(['script', 'iframe', 'frame', 'object', 'embed', 'audio', 'video', 'link', 'meta', 'base', 'form', 'input', 'button', 'textarea', 'animate', 'set', 'handler']);
  const URL_ATTRS = new Set(['href', 'xlink:href', 'src', 'srcset', 'action', 'formaction', 'poster', 'data', 'background']);
  const LOCAL_REF = /^(#|data:image\/(?:png|jpe?g|gif|webp);)/i;
  // Every url( that does not point inside the drawing loses its name, so the declaration is invalid. No pattern spans to the ")".
  const OUTSIDE_URL = /url\((?!\s*["']?#)/gi;
  const IMPORT = /@import[^;}]*;?/gi;
  const cleanCss = (css) => css.replace(IMPORT, '').replace(OUTSIDE_URL, 'blocked(');

  function cleanElement(el) {
    Array.from(el.attributes).forEach((attr) => {
      const name = attr.name.toLowerCase();
      if (name.indexOf('on') === 0 || name === 'srcdoc' || (URL_ATTRS.has(name) && !LOCAL_REF.test(attr.value.trim()))) el.removeAttribute(attr.name);
      else if (/url\(|@import/i.test(attr.value)) el.setAttribute(attr.name, cleanCss(attr.value));
    });
    if (el.localName === 'style') el.textContent = cleanCss(el.textContent);
  }

  function clean(svg) {
    Array.from(svg.querySelectorAll('*')).forEach((el) => {
      if (BANNED.has(el.localName.toLowerCase())) el.remove(); else cleanElement(el);
    });
    cleanElement(svg);
    return svg;
  }

  // ---- pictures ------------------------------------------------------------------------------------------------------

  const svgUrl = (svg) => 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);

  /** An <img> of `url`, decoded so a broken picture is an error, not an empty box. */
  async function picture(url, alt, size) {
    const img = h('img', { alt, draggable: 'false', src: url });
    try { await img.decode(); } catch (e) { throw new Error('the picture could not be decoded'); }
    const width = (size && size.width) || img.naturalWidth || FALLBACK_W;
    const height = (size && size.height) || img.naturalHeight || FALLBACK_W;
    img.width = Math.round(width);
    img.height = Math.round(height);
    return { node: img, width, height };
  }

  // ---- the formats ---------------------------------------------------------------------------------------------------

  const TOO_LARGE = 'it is too large to draw';

  async function drawioPage(pages, i, dark) {
    const drawn = vendor().drawio.drawPage(await pages[i].load(), { dark });
    return picture(svgUrl(drawn.svg), 'draw.io diagram' + (pages.length > 1 ? ', ' + pageName(pages, i) : ''), drawn);
  }

  const pageName = (pages, i) => Fam.text.safe(pages[i].name || 'Page ' + (i + 1));

  async function drawDrawio(source, o) {
    let pages;
    try {
      pages = await vendor().drawioSource.pagesOf(source);
      if (!pages) throw new Error('it is not a draw.io file');
      const page = Math.min(o.page || 0, pages.length - 1);
      return Object.assign(await drawioPage(pages, page, o.dark), { pages: pages.map((_, i) => pageName(pages, i)), page });
    } catch (error) {
      throw error.code === 'TOO_LARGE' ? new Error(TOO_LARGE) : error;
    }
  }

  async function drawExcalidraw(source, o) {
    let drawn;
    try {
      // No bundled hand-drawn fonts (their licence, OFL, is outside the shipped list): the phone's fonts draw the text.
      drawn = vendor().excalidraw.drawScene(source, { dark: o.dark, fonts: [] });
    } catch (error) {
      if (error.code === 'TOO_LARGE') throw new Error(TOO_LARGE);
      if (error instanceof SyntaxError || error instanceof TypeError) throw new Error('it is not an Excalidraw scene');
      throw error;
    }
    return picture(svgUrl(drawn.svg), 'Excalidraw drawing', drawn);
  }

  const drawSvg = (source) => picture(vendor().svgImage.svgUrl(source), 'SVG picture');

  async function drawMermaid(source, o) {
    const out = await Fam.lib.files.mermaid.render(source, o);
    return { node: out.svg, width: out.width, height: out.height, type: out.type };
  }

  const SEPARATOR = Object.freeze({ csv: [',', true], tsv: ['\t', false] });

  /**
   * RFC 4180 rows as the chat's table (rows and columns a page at a time); cells are plain text, never Markdown. Only the header is widened
   * to the longest row; rows stay as parsed. O(length of the source).
   */
  async function drawTable(source, o) {
    const [header, ...rows] = vendor().delimited.parseDelimited(source, ...SEPARATOR[o.kind]);
    if (!header) throw new Error('there is no row');
    const width = rows.reduce((n, row) => Math.max(n, row.length), header.length);
    const head = header.concat(new Array(width - header.length).fill(''));
    return { node: Fam.lib.chat.tableView({ t: 'table', align: [], head, rows }, o.env, o.key) };
  }

  async function drawFormula(source, o) {
    await loadMath();
    return { node: h('div', { class: 'fam-math fam-math--block' }, toMath(vendor().math.bodyOf(source).tex, true, o.budget || Fam.lib.system.renderCost.budget())) };
  }

  /** noun: the accessible names; zoom: a picture in a pan and zoom box; themed: drawn again when the app turns dark or light. */
  const FORMATS = Object.freeze({
    mermaid: { noun: 'diagram', error: 'Diagram error', zoom: true, themed: true, draw: drawMermaid, check: (source) => Fam.lib.files.mermaid.check(source) },
    drawio: { noun: 'diagram', error: 'Diagram error', zoom: true, themed: true, draw: drawDrawio },
    excalidraw: { noun: 'diagram', error: 'Diagram error', zoom: true, themed: true, draw: drawExcalidraw },
    svg: { noun: 'picture', error: 'Picture error', zoom: true, draw: drawSvg },
    csv: { noun: 'table', error: 'Table error', draw: drawTable },
    tsv: { noun: 'table', error: 'Table error', draw: drawTable },
    math: { noun: 'formula', error: 'Formula error', draw: drawFormula },
  });

  function kindOf(info, text) {
    const found = vendor().formats.detect({ lang: info, head: String(text).slice(0, HEAD_CHARS) }).kind;
    return Object.prototype.hasOwnProperty.call(FORMATS, found) ? found : '';
  }

  const draw = (kind, source, options) => FORMATS[kind].draw(source, Object.assign({ kind, dark: isDark() }, options));

  // ---- the box -------------------------------------------------------------------------------------------------------

  const live = new Set();

  function copyButton(source, noun) {
    const label = 'Copy ' + noun + ' source';
    const button = h('button', { type: 'button', class: 'fam-tx-iconbtn fam-pv__copy', title: label, aria: { label } }, Fam.icon('copy', { size: ICON_PX }));
    const reset = () => { button.setAttribute('aria-label', label); Fam.clear(button).append(Fam.icon('copy', { size: ICON_PX })); };
    button.addEventListener('click', () => {
      Fam.lib.files.fileOps.copyText(Fam.text.prose(source)).then((ok) => {
        if (!ok) { Fam.ui.toast({ text: 'Could not copy' }); return; }
        button.setAttribute('aria-label', 'Copied');
        Fam.clear(button).append(Fam.icon('check', { size: ICON_PX }));
      });
    });
    button.addEventListener('blur', reset);
    return button;
  }

  function pageSelect(out, onChange) {
    const select = h('select', { class: 'fam-input fam-pv__pages', aria: { label: 'Diagram page' }, on: { change: () => onChange(Number(select.value)) } },
      out.pages.map((name, i) => h('option', { value: String(i) }, name)));
    select.value = String(out.page);
    return select;
  }

  /** The drawn picture in a box that pans and zooms inside itself; a tap or Enter opens it full screen. */
  function zoomBox(out, label, width, onTap) {
    const content = h('div', { class: 'fam-pv__content' }, out.node);
    const box = h('div', { class: 'fam-pv__box', tabindex: '0', role: 'img', aria: { label } }, content);
    box.style.height = Math.min(BOX_MAX_H, Math.max(BOX_MIN_H, Math.round(out.height * (Math.max(1, width || FALLBACK_W) / out.width)))) + 'px';
    return { box, attach: () => Fam.lib.files.mermaid.attachPanZoom(box, content, out, { onTap }) };
  }

  /**
   * `spec` (optional per box): check(source) -> {error} | {gate: sentence, type} | {type} before the first drawing.
   * The chosen view (preview or source) is kept in env.state.
   */
  function box(kind, source, options) {
    const format = FORMATS[kind];
    const o = options || {};
    const env = o.env || null;
    const budget = env ? env.formulaBudget : undefined; // the budget of the drawing this box is part of
    const key = o.key || Fam.id('fam-pv');
    const text = Fam.text.trimEndLines(source);
    const state = { mode: env && env.state.isOpen(key + ':source') ? 'source' : 'preview', phase: 'loading', error: '', drawnMode: '', type: '' };
    const viewHost = h('div', { class: 'fam-pv__preview' });
    const errorLine = h('p', { class: 'fam-pv__error', role: 'status', hidden: true });
    const sourceNode = Fam.lib.system.codeBlock.render(text, { bare: true, env, key: key + ':src', info: kind === 'drawio' ? 'xml' : kind === 'excalidraw' ? 'json' : kind });
    sourceNode.classList.add('fam-pv__source');
    const switcher = Fam.ui.segmented({
      label: format.noun.charAt(0).toUpperCase() + format.noun.slice(1) + ' view', items: [{ id: 'preview', label: 'Preview' }, { id: 'source', label: 'Source' }], value: state.mode,
      onChange: (m) => { state.mode = m; if (env) env.state.setOpen(key + ':source', m === 'source'); paint(); },
    });
    switcher.classList.add('fam-pv__switch');
    // The file viewer's own Preview | Source switch can be on screen too: the accessible names stay distinct (same visible words).
    switcher.querySelectorAll('.fam-segmented__item').forEach((b) => b.setAttribute('aria-label', format.noun.charAt(0).toUpperCase() + format.noun.slice(1) + ' ' + b.textContent.toLowerCase()));
    const full = h('button', { type: 'button', class: 'fam-tx-iconbtn fam-pv__full', title: 'Open ' + format.noun + ' full screen', aria: { label: 'Open ' + format.noun + ' full screen' }, on: { click: () => openFull() } }, Fam.icon('screen-full', { size: ICON_PX }));
    const head = h('div', { class: 'fam-pv__head' }, switcher, h('span', { class: 'fam-pv__spacer' }), copyButton(text, format.noun), full);
    const el = h('figure', { class: ['fam-pv', 'fam-pv--' + kind], dataset: { format: kind } }, head, errorLine, viewHost, sourceNode);

    const openFull = () => Fam.ui.open(FULL_SCREEN, { source: text, title: o.title, format: kind, sessionId: env && env.sessionId });

    function paint() {
      el.dataset.state = state.phase;
      el.dataset.mode = state.mode;
      switcher.setValue(state.mode);
      viewHost.hidden = state.mode !== 'preview' || state.phase === 'error';
      sourceNode.hidden = state.mode !== 'source' && state.phase !== 'error';
      errorLine.hidden = state.phase !== 'error';
      errorLine.textContent = state.phase === 'error' ? format.error + ': ' + state.error : '';
      full.hidden = state.phase !== 'preview';
    }

    const say = (node) => Fam.clear(viewHost).append(node);

    function fail(error) {
      state.phase = 'error'; state.error = oneLine(error); state.mode = 'source';
      paint();
    }

    function showGate(reason) {
      state.phase = 'gated';
      paint();
      say(h('div', { class: 'fam-pv__gate' }, h('span', null, reason + ' The preview may be slow.'), Fam.ui.button({ label: 'Show preview', icon: 'eye', variant: 'tonal', onClick: () => show() })));
    }

    function place(out) {
      if (!format.zoom) { say(out.node); return; }
      const label = format.noun.charAt(0).toUpperCase() + format.noun.slice(1) + ', ' + (state.type || out.type || kind) + '. Press Enter to open it full screen, plus and minus to zoom.';
      const view = zoomBox(out, label, viewHost.clientWidth, openFull);
      say(view.box);
      if (out.pages && out.pages.length > 1) viewHost.prepend(pageSelect(out, (page) => show(page)));
      paint();
      view.attach();
    }

    async function show(page) {
      state.phase = 'loading';
      say(h('div', { class: 'fam-pv__status', role: 'status' }, Fam.icon('loading~spin', { size: ICON_PX }), h('span', null, 'Drawing ' + format.noun + '…')));
      paint();
      try {
        const out = await draw(kind, text, { page, env, key: key + ':table', budget });
        state.phase = 'preview';
        state.drawnMode = isDark();
        paint();
        place(out);
      } catch (error) {
        fail(error);
      }
    }

    async function start() {
      paint();
      let info = {};
      try { if (format.check) info = await format.check(text); } catch (error) { info = { error }; }
      if (info.error) { fail(info.error); return; }
      state.type = info.type || '';
      if (info.gate) { showGate(info.gate); return; }
      show();
    }

    if (format.themed) live.add({ el, seen: false, redraw: () => { if (state.phase === 'preview' && state.drawnMode !== isDark()) show(); } });
    start();
    return el;
  }

  // The app theme changed: draw again every box that shows the other look (and forget the ones that left the page).
  Fam.layout.subscribe(() => {
    live.forEach((b) => {
      if (b.el.isConnected) { b.seen = true; b.redraw(); } else if (b.seen) live.delete(b);
    });
  });

  // ---- math ----------------------------------------------------------------------------------------------------------
  const MAX_SIZE = [100, 1000]; // em and pt: the largest a formula may ask for, so it cannot cover the conversation

  /**
   * The MathML of `tex`, cleaned by familiar-vscode's allow-list. Temml's own DOM builder is quadratic in the formula's length (1.8 s for
   * 32,000 characters), its string output is not, so the string is parsed. `budget` (renderCost.budget) is what the formulas of this drawing
   * may still produce: Temml uses it up and throws when it runs out, so the source shows. O(length + what is produced).
   */
  function toMath(tex, display, budget) {
    const cost = Fam.lib.system.renderCost.formula(tex);
    if (cost.reason) throw new Error(cost.reason);
    const markup = window.temml.renderToString(tex, { displayMode: display, throwOnError: true, trust: false, maxSize: MAX_SIZE, budget });
    const out = h('span', { class: 'math-out' });
    out.append(...new DOMParser().parseFromString(markup, 'text/html').body.childNodes);
    return vendor().typeset.clean(out);
  }

  let mathReady = null;
  function loadMath() {
    if (!mathReady) {
      mathReady = loadScript(TEMML_SRC).catch((error) => { mathReady = null; throw error; });
      document.head.append(h('link', { rel: 'stylesheet', href: TEMML_CSS }));
    }
    return mathReady;
  }

  /** `budget`: what the drawing this formula is part of may still produce; a formula on its own gets a fresh one. */
  function math(tex, display, budget) {
    const shared = budget || Fam.lib.system.renderCost.budget();
    const el = h(display ? 'div' : 'span', { class: ['fam-math', display ? 'fam-math--block' : null], tabindex: display ? '0' : null }, h('code', { class: 'fam-math__tex' }, Fam.text.safe(tex)));
    loadMath().then(() => {
      const out = toMath(tex, display, shared);
      Fam.clear(el).append(out);
    }).catch((error) => {
      el.classList.add('fam-math--error');
      el.title = 'Formula error: ' + oneLine(error);
      el.append(h('span', { class: 'fam-sr-only' }, ' (formula not drawn)'));
    });
    return el;
  }

  Fam.lib.system.reply = { FORMATS, kindOf, box, draw, math, loadScript, clean };
}(window.Fam = window.Fam || {}));
