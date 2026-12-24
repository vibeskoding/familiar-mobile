/*
 * files-18: Mermaid diagrams in fenced ```mermaid blocks of chat messages and of the Markdown viewer (owner item 2026-12-22; SPEC "Mermaid blocks").
 *   Fam.lib.files.mermaid.block(source, {title?}) -> Node       the shared Preview | Source box (system-10) for this format
 *   Fam.lib.files.mermaid.check(source) -> Promise<{error} | {gate, type?} | {type}>   parse error, or a tap first: large, of unknown size, or slow before
 *   Fam.lib.files.mermaid.attachPanZoom(box, content, size, {onTap?}) -> {zoomBy, reset, scale}   pinch, wheel (Ctrl or Cmd) and drag inside `box` only
 *   Fam.lib.files.mermaid.render(source) -> Promise<{svg, width, height, ms}>    the SVG is cleaned (system-10) before it is handed out
 *   Fam.lib.files.mermaid.analyse(source) -> Promise<{ok: false, error} | {ok, reason, type?} | {ok, nodes, edges, type}>   never draws; `reason` says why
 *                                              the source asks for a tap, and then it was not parsed, or only up to the limit
 *   Fam.lib.files.mermaid.limits  the numbers below      Fam.lib.files.mermaid.markSlow(source)  a source known to render slowly
 * No diagram is refused for its size (DEC-191): Mermaid's own limits of 50,000 characters and 500 edges are lifted when it is drawn. The tap first is
 * a technical safeguard: parsing and drawing cannot be interrupted, and both grow faster than the diagram, so a reply does not start a long one by
 * itself. The size is weighed in three steps, each bounded by the one before: the text (characters, the longest line); the marks that start a part,
 * for the kind Mermaid itself detects (a kind that is not in PARTS always asks); then a parse that stops at the 501st link and counts what the text
 * does not show, such as many statements on one line. Measured 2026-12-24 on the reference desktop (parse and draw):
 *   flow chart: 200 nodes 0.8 to 1.1 s, 400 nodes 1.9 to 4.4 s; 500 links 1.3 s, 3,000 links 88 s; one line of 200 & 200 nodes (40,000 links) over 12 s
 *   100 and 300 lines: class 1.3 and 3.8 s, state 1.0 and 6.7 s, entity relationship 0.7 and 3.9 s, mind map 0.7 and 2.7 s; 1,500 attributes 6.7 s
 *   300 lines: sequence, gantt, git graph, timeline, journey, pie, quadrant 0.1 to 0.6 s; a packet diagram of one line and 1,000,000 bits 1.4 s
 *   one label of 2,000 and 20,000 characters without a space: flow chart and state 0.2 and 6 s; a timeline entry of 2,000 characters 1.0 s, 6,000 over 12 s
 * One label of some 30,000 characters is past what Mermaid itself can lay out (its own error shows).
 * The renderer is Mermaid 12.4.1 (MIT, vendor/mermaid, NOTICE.md 6), loaded once from the app folder, with securityLevel "strict" and SVG labels.
 * Complexity: parse and render are Mermaid's; weighing the text costs O(source length); pan and zoom are O(1) transforms on one element.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.files = Fam.lib.files || {};

  const VENDOR_SRC = 'vendor/mermaid/mermaid.min.js';
  const LIMITS = Object.freeze({ maxNodes: 200, maxEdges: 500, maxRenderMs: 500, maxChars: 20000, maxLineChars: 1000 });
  // Detected kind -> how many parts draw without a tap, and the mark that starts a part. The fast kinds take under about 0.6 s at their limit, the
  // dense ones about 1 s. A flow chart has a wide limit here (its links may each take two lines' marks): the parse then counts it exactly.
  const LINE = /[\n;]/g;
  const FAST = 300;
  const DENSE = 100;
  const FLOW_MARKS = 1500;
  const ENTRY_MAX_CHARS = 200;     // Mermaid wraps a timeline entry in quadratic time
  const NODES_PER_LINE = 3;        // the most a line of a dense kind makes: a note, its group and the state it is for
  // State and entity relationship charts take many statements on one line, so their words are counted too, before they are parsed.
  const WORD = /\s+|-->/g;
  const WORDS_PER_LINE = 10;
  const kinds = (names, spec) => names.map((name) => [name, spec]);
  const PARTS = new Map([
    ...kinds(['flowchart', 'flowchart-v2', 'flowchart-elk'], { limit: FLOW_MARKS, mark: /[\n;&]/g }),
    ...kinds(['sequence', 'gantt', 'gitGraph', 'pie', 'quadrantChart', 'sankey'], { limit: FAST, mark: LINE }),
    ...kinds(['timeline'], { limit: FAST, mark: /[\n:]/g, maxChars: ENTRY_MAX_CHARS }),
    ...kinds(['journey', 'xychart'], { limit: FAST, mark: /[\n,]/g }),
    ...kinds(['class', 'classDiagram', 'mindmap'], { limit: DENSE, mark: LINE }),
    ...kinds(['state', 'stateDiagram', 'er'], { limit: DENSE, mark: LINE, maxWords: DENSE * WORDS_PER_LINE }),
  ]);
  const UNKNOWN_SIZE = 'This kind of diagram does not say how large it is.';
  const LINK_LIMIT_ERROR = /^Edge limit exceeded/;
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

  // Set before a diagram is parsed too: Mermaid checks its limits there, and stops at the link after `maxEdges`.
  const configure = (mermaid, maxEdges) => mermaid.initialize({
    startOnLoad: false, securityLevel: 'strict', secure: SECURE_KEYS, theme: modeNow() === 'dark' ? 'dark' : 'default', htmlLabels: false, flowchart: { htmlLabels: false },
    fontFamily: 'inherit', maxTextSize: NO_LIMIT, maxEdges,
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
  const longest = (text, mark) => text.split(mark).reduce((most, part) => Math.max(most, part.length), 0);
  const sizeOf = (list) => (list.size !== undefined ? list.size : Object.keys(list).length);
  const large = (what) => 'Large diagram (' + what + ').';
  const largeParts = (count) => large(Fam.format.count(count, 'part'));

  /** Why a text asks for a tap whatever its kind, or ''. O(length). */
  function textReason(source) {
    if (source.length > LIMITS.maxChars) return large(Fam.format.count(source.length, 'character'));
    const line = longest(source, '\n');
    return line > LIMITS.maxLineChars ? large('a line of ' + Fam.format.count(line, 'character')) : '';
  }

  /** Why a source of this kind asks for a tap before it is parsed, or ''. O(length). */
  function marksReason(source, kind) {
    const spec = PARTS.get(kind);
    if (!spec) return UNKNOWN_SIZE;
    const count = countOf(source, spec.mark);
    if (count > spec.limit) return largeParts(count);
    if (spec.maxWords && countOf(source, WORD) > spec.maxWords) return large(Fam.format.count(countOf(source, WORD), 'word'));
    const entry = spec.maxChars ? longest(source, spec.mark) : 0;
    return entry > spec.maxChars ? large('an entry of ' + Fam.format.count(entry, 'character')) : '';
  }

  /** What a parsed diagram holds: {nodes, edges} of a flow chart, {parts} of a dense kind (the lines it would take at least). O(parts). */
  function countParts(db) {
    if (db.getVertices) return { nodes: Math.max(sizeOf(db.getVertices()), sizeOf(db.getSubGraphs())), edges: sizeOf(db.getEdges()) };
    if (!db.getData) return {};
    const { nodes, edges } = db.getData();
    const attributes = nodes.reduce((sum, node) => sum + (node.attributes || []).length, 0);
    return { parts: Math.max(Math.ceil(nodes.length / NODES_PER_LINE), edges.length + attributes) };
  }

  function sizeReason({ nodes, edges, parts }) {
    if (parts > DENSE) return largeParts(parts);
    if (!(nodes > LIMITS.maxNodes || edges > LIMITS.maxEdges)) return '';
    return large(Fam.format.count(nodes, 'node') + (edges > LIMITS.maxEdges ? ', ' + Fam.format.count(edges, 'link') : ''));
  }

  async function parseWithin(mermaid, source, kind) {
    try {
      await mermaid.parse(source);
      const size = countParts((await mermaid.mermaidAPI.getDiagramFromText(source)).db);
      return { ok: true, type: kind, reason: sizeReason(size), nodes: size.nodes, edges: size.edges };
    } catch (error) {
      if (LINK_LIMIT_ERROR.test(String(error && error.message))) return { ok: true, type: kind, reason: large('more than ' + Fam.format.count(LIMITS.maxEdges, 'link')) };
      throw error;
    }
  }

  function analyse(text) {
    const source = String(text).replace(/\r\n?/g, '\n');
    const reason = textReason(source);
    if (reason) return Promise.resolve({ ok: true, reason });
    return serial(async () => {
      const mermaid = await load();
      configure(mermaid, LIMITS.maxEdges);
      try {
        const kind = mermaid.detectType(source);
        const tap = marksReason(source, kind);
        return tap ? { ok: true, type: kind, reason: tap } : await parseWithin(mermaid, source, kind);
      } catch (error) {
        return { ok: false, error: oneLine(error) };
      }
    });
  }

  function render(source) {
    return serial(async () => {
      const mermaid = await load();
      configure(mermaid, NO_LIMIT);
      const started = performance.now();
      const out = await mermaid.render('fam-mmd-' + (seq += 1), source);
      const ms = performance.now() - started;
      if (ms > LIMITS.maxRenderMs) slow.add(source);
      const doc = new DOMParser().parseFromString(out.svg, 'image/svg+xml').documentElement;
      const box = (doc.getAttribute('viewBox') || '').split(/\s+/).map(Number);
      const width = box[2] || parseFloat(doc.getAttribute('width')) || 300;
      const height = box[3] || parseFloat(doc.getAttribute('height')) || 200;
      // The root style attribute may carry the diagram's colours: keep it, drop only the width cap.
      doc.setAttribute('style', (doc.getAttribute('style') || '').replace(/max-width:[^;]*;?/, ''));
      doc.setAttribute('width', String(width));
      doc.setAttribute('height', String(height));
      return { svg: Fam.lib.system.reply.clean(document.importNode(doc, true)), width, height, ms };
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
  // The shared Preview | Source box (system-10) with Mermaid's own check: a parse error shows the source; a large or slow
  // diagram asks before it draws.
  async function check(source) {
    const info = await analyse(source);
    if (!info.ok) return { error: info.error };
    if (info.reason) return { gate: info.reason, type: info.type };
    if (slow.has(source)) return { gate: 'This diagram took long to draw before.', type: info.type };
    return { type: info.type };
  }

  const block = (source, opts) => Fam.lib.system.reply.box('mermaid', source, opts);

  Fam.lib.files.mermaid = { block, check, render, analyse, attachPanZoom, limits: LIMITS, markSlow: (source) => slow.add(String(source).replace(/\n+$/, '')) };
}(window.Fam = window.Fam || {}));
