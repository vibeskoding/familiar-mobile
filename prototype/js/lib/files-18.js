/*
 * files-18: Mermaid diagrams in fenced ```mermaid blocks of chat messages and of the Markdown viewer (owner item 2026-12-22; SPEC "Mermaid blocks").
 *   Fam.lib.files.mermaid.block(source, {title?}) -> Node       the shared Preview | Source box (system-10) for this format
 *   Fam.lib.files.mermaid.check(source) -> Promise<{error} | {gate, type?} | {type}>   never draws: an error, why it waits for a tap, or free to draw
 *   Fam.lib.files.mermaid.attachPanZoom(box, content, size, {onTap?}) -> {zoomBy, reset, scale}   pinch, wheel (Ctrl or Cmd) and drag inside `box` only
 *   Fam.lib.files.mermaid.render(source) -> Promise<{svg, width, height, ms, type}>    the SVG is cleaned (system-10) before it is handed out
 *   Fam.lib.files.mermaid.markSlow(source)  a source known to render slowly
 * No diagram is refused for its size (DEC-191): Mermaid's own limits of 50,000 characters and 500 edges are lifted, and a tap draws anything.
 * The tap first is a technical safeguard: Mermaid parses and lays out in one task that cannot be interrupted, and no reading of the text predicts
 * how long it takes. So the rule names what is drawn, not what is not: a small, plain diagram of a kind measured here. It is the rule of
 * familiar-vscode, plus ours for sizes and dashes in styles, and unknown kinds.
 * Measured 2026-12-24 on the reference desktop, check and render:
 *   ask    20 nodes and 30 links under `layout: swimlane` 6.0 s; a mind map of 8 long labels at a font size of 300 px 14.7 s; 20 gantt tasks that end in
 *          9999-31-12 (YYYY-DD-MM) over 25 s; 19 labels of 195 `<br>` 4.3 s; 930 states on 10 lines 3.1 s
 *   draw   at the limits: entity relationship 1.9 s, state 1.7 s, flow chart and sequence 0.8 s, mind map 0.7 s, class 0.6 s, every other kind under 0.5 s
 * YAML aliases (front matter and `@{...}` data), which no tap could stop, are refused by the vendored loader itself (tools/mermaid-no-alias.js).
 * The renderer is Mermaid 12.4.1 (MIT, vendor/mermaid, NOTICE.md 6), loaded once from the app folder, with securityLevel "strict" and SVG labels.
 * Complexity: parse and render are Mermaid's; the rule costs O(source length), O(1) past MAX_CHARS; pan and zoom are O(1) transforms on one element.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.files = Fam.lib.files || {};

  const VENDOR_SRC = 'vendor/mermaid/mermaid.min.js';
  const MAX_RENDER_MS = 500;       // a source that took longer asks the next time
  // What a small diagram holds at most.
  const MAX_CHARS = 3000;
  const MAX_LINE_CHARS = 300;
  const MAX_STATEMENTS = 50;       // lines, and `;` statements on one line
  const MAX_LINKS = 80;
  const MAX_AMPERSANDS = 8;        // `a & b --> c & d` makes a link for every pair
  const MAX_LABEL_BREAKS = 10;     // each line of a label is measured on its own; a few make a two-line label
  const MAX_WORDS = 400;           // every kind: hundreds of names on a few lines take seconds to lay out
  const LINK = /--+>?|==+>?|-\.+->?|->+|\.\.+|~~~/g;
  const LABEL_BREAK = /<\s*br|<\/?[a-z]|\\n/gi; // any tag, not an arrow, or a literal \n
  const STATEMENT_ON_LINE = /;(?=[^\r\n]*\S)/g;
  // What a plain diagram does not hold: directives; front matter; `@{...}` data (any `@`, since Mermaid rewrites lines and can join it to its `{`);
  // control and line separator characters; a formula; dashes of a style that are not whole numbers.
  const NOT_PLAIN = [
    /%%\{/, /^\s*---/, /@/,
    /(?:\$[^$]*){4}/, // a formula needs four "$", also when a removed tag joins them; its macros expand without a bound (22 s)
    /stroke-dasharray\s*:(?!\s*[1-9]\d*(?:px)?(?:(?:\s+|\s*\\,\s*)[1-9]\d*(?:px)?)*\s*(?:[,;\r\n]|$))/i, // whole dashes of 1 or more only (0.0005: no frame for 7 s)
    /[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f-\u009f\u2028\u2029]/,
  ];
  // The properties of a style that change no size. Any other one (font-size, letter-spacing, a name not known here) makes the source not plain.
  const STYLE = /\b(?:style|classDef|linkStyle)\s+(.*)/gi;
  const STYLE_PROPERTY = /[^\s,;:]+(?=\s*:)/g;
  // A character written as a reference (`&dollar;`, `&#36;`, with or without its semicolon, and Mermaid's own `#36;`) can spell any of the above, so
  // each one asks. A colour that ends a style statement (`fill:#fff;`) reads like one and is none.
  const REFERENCE = /&[#a-z]|#\w+;/i;
  const STYLE_COLOUR = /^(\s*(?:style|classDef|linkStyle)\s.*?:\s*)#[0-9a-f]{3,8};\s*$/gim;
  const PLAIN_PROPERTIES = new Set(['fill', 'fill-opacity', 'stroke', 'stroke-width', 'stroke-dasharray', 'stroke-opacity', 'opacity', 'color', 'font-weight', 'font-style']);
  // The kinds Mermaid detects that were measured at the limits above. A gantt, a packet and a block diagram are not among them: a date or a number of
  // a few characters sets their work. A flow chart laid out by another engine (flowchart-elk) is not either.
  const MEASURED_KINDS = new Set(['flowchart', 'flowchart-v2', 'sequence', 'class', 'classDiagram', 'state', 'stateDiagram', 'er', 'mindmap', 'timeline', 'journey', 'gitGraph', 'pie', 'quadrantChart', 'xychart', 'sankey']);
  const NOT_PLAIN_REASON = 'This diagram has settings, data or text sizes of its own.';
  const REFERENCE_REASON = 'This diagram has characters written as references.';
  const UNKNOWN_SIZE = 'This kind of diagram does not say how large it is.';
  const SLOW_BEFORE = 'This diagram took long to draw before.';
  // Settings a diagram's own `%%{init}%%` line cannot change: Mermaid's defaults, plus the ones that would draw HTML or load CSS.
  const SECURE_KEYS = ['secure', 'securityLevel', 'startOnLoad', 'maxTextSize', 'suppressErrorRendering', 'maxEdges', 'htmlLabels', 'themeCSS', 'fontFamily', 'altFontFamily'];
  const NO_LIMIT = Number.MAX_SAFE_INTEGER;
  const ZOOM_MAX = 8;
  const ZOOM_STEP = 1.25;
  const WHEEL_ZOOM = 0.0015;
  const TAP_SLOP_PX = 8;
  const PAN_KEY_PX = 40;
  const VISIBLE_MARGIN = 0.2;
  const ERROR_MAX_CHARS = 140;

  const slow = new Set();
  let queue = Promise.resolve();
  let seq = 0;

  // ---- renderer ---------------------------------------------------------------------------------------------------------
  const load = () => Fam.lib.system.reply.loadScript(VENDOR_SRC).then(() => window.mermaid);

  const configure = (mermaid) => mermaid.initialize({
    startOnLoad: false, securityLevel: 'strict', secure: SECURE_KEYS, theme: modeNow() === 'dark' ? 'dark' : 'default', htmlLabels: false, flowchart: { htmlLabels: false },
    fontFamily: 'inherit', maxTextSize: NO_LIMIT, maxEdges: NO_LIMIT,
  });

  const modeNow = () => (Fam.layout.get().theme === 'dark' ? 'dark' : 'light');
  const oneLine = (error) => Fam.text.truncate(String((error && error.message) || error || 'The diagram has an error.').split('\n').map((l) => l.trim()).find(Boolean) || 'The diagram has an error.', ERROR_MAX_CHARS);

  // Runs `task` after the previous one: Mermaid keeps global state while it draws.
  function serial(task) {
    const run = queue.then(task, task);
    queue = run.catch(() => {});
    return run;
  }

  const countOf = (text, mark) => (text.match(mark) || []).length;
  const over = (count, limit, noun) => (count > limit ? 'Large diagram (' + Fam.format.count(count, noun) + ').' : '');
  const tooManyBreaks = (count) => (count > MAX_LABEL_BREAKS ? 'Large diagram (' + count + ' line breaks and tags in labels).' : '');

  /** Words as Mermaid separates them (spaces) or as punctuation does, whichever is more: `a,b,c` is three names. O(length). */
  const wordCount = (source) => Math.max(countOf(source, /\S+/g), countOf(source, /[\p{L}\p{N}_]+/gu));

  /** True when every style of the diagram only paints. O(length). */
  const paintsOnly = (source) => Array.from(source.matchAll(STYLE)).every(([, rest]) => (rest.match(STYLE_PROPERTY) || []).every((name) => PLAIN_PROPERTIES.has(name)));

  /** Why a source waits for a tap whatever its kind, or '' when it is small and plain. O(length), O(1) past MAX_CHARS. */
  function tapReason(source) {
    if (source.length > MAX_CHARS) return over(source.length, MAX_CHARS, 'character');
    if (NOT_PLAIN.some((pattern) => pattern.test(source)) || !paintsOnly(source)) return NOT_PLAIN_REASON;
    if (REFERENCE.test(source.replace(STYLE_COLOUR, '$1'))) return REFERENCE_REASON;
    const lines = source.split(/\r\n?|\n/);
    const longest = Math.max(...lines.map((line) => line.length));
    return over(lines.length + countOf(source, STATEMENT_ON_LINE), MAX_STATEMENTS, 'line')
      || (longest > MAX_LINE_CHARS ? 'Large diagram (a line of ' + Fam.format.count(longest, 'character') + ').' : '')
      || over(countOf(source, LINK), MAX_LINKS, 'link') || over(countOf(source, /&/g), MAX_AMPERSANDS, '"&" sign') || tooManyBreaks(countOf(source, LABEL_BREAK))
      || over(wordCount(source), MAX_WORDS, 'word');
  }

  function check(text) {
    const source = String(text);
    const reason = tapReason(source) || (slow.has(source) ? SLOW_BEFORE : '');
    if (reason) return Promise.resolve({ gate: reason });
    return serial(async () => {
      const mermaid = await load();
      configure(mermaid);
      try {
        const type = mermaid.detectType(source);
        if (!MEASURED_KINDS.has(type)) return { gate: UNKNOWN_SIZE, type };
        await mermaid.parse(source);
        return { type };
      } catch (error) {
        return { error: oneLine(error) };
      }
    });
  }

  function render(source) {
    return serial(async () => {
      const mermaid = await load();
      configure(mermaid);
      const started = performance.now();
      const out = await mermaid.render('fam-mmd-' + (seq += 1), source);
      const ms = performance.now() - started;
      if (ms > MAX_RENDER_MS) slow.add(source);
      const doc = new DOMParser().parseFromString(out.svg, 'image/svg+xml').documentElement;
      const box = (doc.getAttribute('viewBox') || '').split(/\s+/).map(Number);
      const width = box[2] || parseFloat(doc.getAttribute('width')) || 300;
      const height = box[3] || parseFloat(doc.getAttribute('height')) || 200;
      // The root style attribute may carry the diagram's colours: keep it, drop only the width cap.
      doc.setAttribute('style', (doc.getAttribute('style') || '').replace(/max-width:[^;]*;?/, ''));
      doc.setAttribute('width', String(width));
      doc.setAttribute('height', String(height));
      return { svg: Fam.lib.system.reply.clean(document.importNode(doc, true)), width, height, ms, type: out.diagramType };
    });
  }

  // ---- pan and zoom inside one box ----------------------------------------------------------------------------------------
  // Plain wheel and one-finger swipes at fit size stay with the page; the box only takes Ctrl/Cmd+wheel, a pinch, and a drag once zoomed.
  function attachPanZoom(box, content, size, opts) {
    const o = opts || {};
    const st = { zoom: 1, x: 0, y: 0, fit: 1 };
    const pointers = new Map();
    let gesture = null;
    content.style.transformOrigin = '0 0';

    const bounds = () => ({ w: box.clientWidth, h: box.clientHeight });
    const scale = () => st.fit * st.zoom;
    function clampPan() {
      const b = bounds();
      const cw = size.width * scale();
      const ch = size.height * scale();
      st.x = Math.min(b.w * (1 - VISIBLE_MARGIN), Math.max(b.w * VISIBLE_MARGIN - cw, st.x));
      st.y = Math.min(b.h * (1 - VISIBLE_MARGIN), Math.max(b.h * VISIBLE_MARGIN - ch, st.y));
    }
    function apply() {
      clampPan();
      content.style.transform = 'translate(' + st.x + 'px,' + st.y + 'px) scale(' + scale() + ')';
      box.style.touchAction = st.zoom > 1 ? 'none' : 'pan-y';
      box.dataset.zoom = st.zoom.toFixed(2);
    }
    function fitToBox() {
      const b = bounds();
      if (!b.w || !b.h) return;
      st.fit = Math.min(b.w / size.width, b.h / size.height);
      st.zoom = 1;
      st.x = (b.w - size.width * st.fit) / 2;
      st.y = (b.h - size.height * st.fit) / 2;
      apply();
    }
    // Zoom by factor around a point of the box (default: its centre) so the point under it stays put.
    function zoomBy(factor, cx, cy) {
      const b = bounds();
      const px = cx === undefined ? b.w / 2 : cx;
      const py = cy === undefined ? b.h / 2 : cy;
      const next = Math.min(ZOOM_MAX, Math.max(1, st.zoom * factor));
      const k = next / st.zoom;
      st.x = px - (px - st.x) * k;
      st.y = py - (py - st.y) * k;
      st.zoom = next;
      apply();
    }

    const local = (e) => { const r = box.getBoundingClientRect(); return { x: e.clientX - r.left, y: e.clientY - r.top }; };
    box.addEventListener('wheel', (e) => {
      if (!e.ctrlKey && !e.metaKey) return;
      e.preventDefault();
      const p = local(e);
      zoomBy(Math.exp(-e.deltaY * WHEEL_ZOOM * (e.deltaMode === 1 ? 16 : 1)), p.x, p.y);
    }, { passive: false });
    box.addEventListener('pointerdown', (e) => {
      pointers.set(e.pointerId, local(e));
      gesture = { moved: false, start: local(e), startZoom: st.zoom, dist: 0, pan: { x: st.x, y: st.y } };
      if (pointers.size === 2) { const [a, b] = Array.from(pointers.values()); gesture.dist = Math.hypot(a.x - b.x, a.y - b.y); gesture.moved = true; }
      if (st.zoom > 1 || pointers.size === 2) box.setPointerCapture(e.pointerId);
    });
    box.addEventListener('pointermove', (e) => {
      if (!pointers.has(e.pointerId) || !gesture) return;
      const now = local(e);
      const prev = pointers.get(e.pointerId);
      pointers.set(e.pointerId, now);
      if (pointers.size === 2) {
        const [a, b] = Array.from(pointers.values());
        const dist = Math.hypot(a.x - b.x, a.y - b.y);
        if (gesture.dist) zoomBy(dist / gesture.dist, (a.x + b.x) / 2, (a.y + b.y) / 2);
        gesture.dist = dist;
        gesture.moved = true;
        return;
      }
      if (Math.hypot(now.x - gesture.start.x, now.y - gesture.start.y) > TAP_SLOP_PX) gesture.moved = true;
      if (st.zoom > 1) { st.x += now.x - prev.x; st.y += now.y - prev.y; apply(); }
    });
    const end = (e) => {
      const tapped = gesture && !gesture.moved && pointers.size === 1 && e.type === 'pointerup';
      pointers.delete(e.pointerId);
      if (!pointers.size) gesture = null;
      if (tapped && o.onTap) o.onTap();
    };
    box.addEventListener('pointerup', end);
    box.addEventListener('pointercancel', end);
    box.addEventListener('keydown', (e) => {
      const pan = { ArrowLeft: [PAN_KEY_PX, 0], ArrowRight: [-PAN_KEY_PX, 0], ArrowUp: [0, PAN_KEY_PX], ArrowDown: [0, -PAN_KEY_PX] }[e.key];
      if (e.key === '+' || e.key === '=') zoomBy(ZOOM_STEP);
      else if (e.key === '-') zoomBy(1 / ZOOM_STEP);
      else if (e.key === '0') fitToBox();
      else if (e.key === 'Enter' && o.onTap) o.onTap();
      else if (pan && st.zoom > 1) { st.x += pan[0]; st.y += pan[1]; apply(); }
      else return;
      e.preventDefault();
    });
    if (typeof ResizeObserver !== 'undefined') new ResizeObserver(() => { if (st.zoom === 1) fitToBox(); }).observe(box);
    fitToBox();
    return { zoomBy: (f) => zoomBy(f), reset: fitToBox, scale: () => st.zoom, ZOOM_STEP };
  }

  // ---- the chat and Markdown viewer block ------------------------------------------------------------------------------
  // The shared Preview | Source box (system-10) with Mermaid's own check: an error shows the source; what is not small and plain asks before it draws.
  const block = (source, opts) => Fam.lib.system.reply.box('mermaid', source, opts);

  Fam.lib.files.mermaid = { block, check, render, attachPanZoom, markSlow: (source) => slow.add(Fam.text.trimEndLines(source)) };
}(window.Fam = window.Fam || {}));
