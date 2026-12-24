/*
 * files-18: Mermaid diagrams in fenced ```mermaid blocks of chat messages and of the Markdown viewer (owner item 2026-12-22; SPEC "Mermaid blocks").
 *   Fam.lib.files.mermaid.block(source, {title?}) -> Node       the shared Preview | Source box (system-10) for this format
 *   Fam.lib.files.mermaid.check(source) -> Promise<{error} | {gate, type} | {type}>   parse error, or a tap first: more than 200 nodes or 500 links, or slow before
 *   Fam.lib.files.mermaid.attachPanZoom(box, content, size, {onTap?}) -> {zoomBy, reset, scale}   pinch, wheel (Ctrl or Cmd) and drag inside `box` only
 *   Fam.lib.files.mermaid.render(source) -> Promise<{svg, width, height, ms}>    the SVG is cleaned (system-10) before it is handed out
 *   Fam.lib.files.mermaid.analyse(source) -> Promise<{ok, error?, nodes, edges, type}>   parse only, never draws
 *   Fam.lib.files.mermaid.limits  {maxNodes: 200, maxEdges: 500, maxRenderMs: 500}      Fam.lib.files.mermaid.markSlow(source)  a source known to render slowly
 * No diagram is refused for its size (DEC-191): Mermaid's own limits of 50,000 characters and 500 edges are lifted. The tap first is a technical
 * safeguard: drawing cannot be interrupted and grows faster than the diagram (measured 2026-12-24 on the reference desktop: 200 nodes 0.8 to 1.1 s,
 * 400 nodes 1.9 to 4.4 s, 500 links 1.3 s, 3,000 links 88 s; with the CPU slowed 4 times 200 nodes 2.5 to 4.8 s, 400 nodes 9.1 to 11.2 s), so a
 * reply does not start such a drawing by itself. One label of some 30,000 characters is past what Mermaid itself can lay out (its own error shows).
 * The renderer is Mermaid 12.4.1 (MIT, vendor/mermaid, NOTICE.md 6), loaded once from the app folder, with securityLevel "strict" and SVG labels.
 * Complexity: parse and render are Mermaid's; the gate costs O(source length); pan and zoom are O(1) transforms on one element.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.files = Fam.lib.files || {};

  const VENDOR_SRC = 'vendor/mermaid/mermaid.min.js';
  const LIMITS = Object.freeze({ maxNodes: 200, maxEdges: 500, maxRenderMs: 500 });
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

  // Set before a diagram is parsed too: the limits Mermaid starts with are checked there.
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

  // Distinct node ids on definition and edge lines, a cheap upper-bound-ish estimate used when the parsed model is not reachable.
  function estimateNodes(source) {
    const ids = new Set();
    String(source).split('\n').forEach((line) => {
      const t = line.trim();
      if (!t || /^(%%|graph|flowchart|sequenceDiagram|classDiagram|stateDiagram|erDiagram|gantt|pie|journey|gitGraph|mindmap|timeline|subgraph|end\b|direction|style|classDef|class\b|linkStyle|click)/i.test(t)) return;
      // No \s* around the separators: it backtracks quadratically on long space runs; each part is trimmed instead.
      t.split(/-->|---|==>|-\.->|-\.-|~~~|--[ox>]|<-->|\|[^|]*\||;|&/).forEach((part) => {
        const m = /^([A-Za-z_][\w.-]*)/.exec(part.trim());
        if (m) ids.add(m[1]);
      });
    });
    return ids.size;
  }

  const sizeOf = (list) => (list.size !== undefined ? list.size : Object.keys(list).length);

  /** {nodes, edges} of a parsed flow chart; for the other kinds an estimate of the nodes, and no edges. */
  async function countParts(mermaid, source) {
    try {
      const api = mermaid.mermaidAPI;
      if (api && api.getDiagramFromText) {
        const { db } = (await api.getDiagramFromText(source)) || {};
        if (db && db.getVertices) return { nodes: sizeOf(db.getVertices()), edges: db.getEdges ? sizeOf(db.getEdges()) : 0 };
      }
    } catch (e) { /* fall back to the estimate */ }
    return { nodes: estimateNodes(source), edges: 0 };
  }

  function analyse(source) {
    return serial(async () => {
      const mermaid = await load();
      configure(mermaid);
      try {
        const parsed = await mermaid.parse(source);
        return Object.assign({ ok: true, type: parsed && parsed.diagramType }, await countParts(mermaid, source));
      } catch (error) {
        return { ok: false, error: oneLine(error), nodes: 0, edges: 0 };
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
    if (info.nodes > LIMITS.maxNodes || info.edges > LIMITS.maxEdges) {
      return { gate: 'Large diagram (' + Fam.format.count(info.nodes, 'node') + (info.edges > LIMITS.maxEdges ? ', ' + Fam.format.count(info.edges, 'link') : '') + ').', type: info.type };
    }
    if (slow.has(source)) return { gate: 'This diagram took long to draw before.', type: info.type };
    return { type: info.type };
  }

  const block = (source, opts) => Fam.lib.system.reply.box('mermaid', source, opts);

  Fam.lib.files.mermaid = { block, check, render, analyse, attachPanZoom, limits: LIMITS, markSlow: (source) => slow.add(String(source).replace(/\n+$/, '')), estimateNodes };
}(window.Fam = window.Fam || {}));
