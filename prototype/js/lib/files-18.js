/*
 * files-18: Mermaid diagrams in fenced ```mermaid blocks of chat messages and of the Markdown viewer (owner item 2026-12-22; SPEC "Mermaid blocks").
 *   Fam.lib.files.mermaid.block(source, {title?}) -> Node       a block with a Preview | Source switch, Copy (source) and the states below
 *   Fam.lib.files.mermaid.attachPanZoom(box, content, size, {onTap?}) -> {zoomBy, reset, scale}   pinch, wheel (Ctrl or Cmd) and drag inside `box` only
 *   Fam.lib.files.mermaid.render(source) -> Promise<{svg, width, height, ms}>
 *   Fam.lib.files.mermaid.analyse(source) -> Promise<{ok, error?, nodes, type}>   parse only, never draws
 *   Fam.lib.files.mermaid.limits  {maxNodes: 200, maxRenderMs: 500}      Fam.lib.files.mermaid.markSlow(source)  a source known to render slowly
 * States of a block: loading (renderer is fetched once, from vendor/, never from the network) -> preview | gated ("Show preview": more than 200 nodes, or this
 * source took more than 500 ms before) | error (the source does not parse: Source is shown with a one-line error). Default is Preview when the source parses.
 * The renderer is Mermaid 13.0.0 (MIT, vendor/mermaid, NOTICE.md 6) with securityLevel "strict" and SVG labels; light or dark follows the app.
 * Complexity: parse and render are Mermaid's; the gate costs O(source length); pan and zoom are O(1) transforms on one element.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.files = Fam.lib.files || {};

  const VENDOR_SRC = 'vendor/mermaid/mermaid.min.js';
  const LIMITS = Object.freeze({ maxNodes: 200, maxRenderMs: 500 });
  const BOX_MIN_H = 120;
  const BOX_MAX_H = 320;
  const ZOOM_MAX = 8;
  const ZOOM_STEP = 1.25;
  const WHEEL_ZOOM = 0.0015;
  const TAP_SLOP_PX = 8;
  const PAN_KEY_PX = 40;
  const VISIBLE_MARGIN = 0.2;
  const ERROR_MAX_CHARS = 140;
  const ICON_PX = 16;

  const slow = new Set();
  const blocks = new Set();
  let loader = null;
  let queue = Promise.resolve();
  let seq = 0;

  // ---- renderer ---------------------------------------------------------------------------------------------------------
  function load() {
    if (window.mermaid) return Promise.resolve(window.mermaid);
    if (!loader) {
      loader = new Promise((resolve, reject) => {
        const script = document.createElement('script');
        script.src = VENDOR_SRC;
        script.onload = () => resolve(window.mermaid);
        script.onerror = () => { loader = null; script.remove(); reject(new Error('The diagram renderer could not be loaded.')); };
        document.head.append(script);
      });
    }
    return loader;
  }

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
      t.split(/\s*(?:-->|---|==>|-\.->|-\.-|~~~|--[ox>]|<-->|\|[^|]*\||;|&)\s*/).forEach((part) => {
        const m = /^([A-Za-z_][\w.-]*)/.exec(part.trim());
        if (m) ids.add(m[1]);
      });
    });
    return ids.size;
  }

  async function nodeCount(mermaid, source) {
    try {
      const api = mermaid.mermaidAPI;
      if (api && api.getDiagramFromText) {
        const diagram = await api.getDiagramFromText(source);
        const vertices = diagram && diagram.db && diagram.db.getVertices ? diagram.db.getVertices() : null;
        if (vertices) return vertices.size !== undefined ? vertices.size : Object.keys(vertices).length;
      }
    } catch (e) { /* fall back to the estimate */ }
    return estimateNodes(source);
  }

  function analyse(source) {
    return serial(async () => {
      const mermaid = await load();
      try {
        const parsed = await mermaid.parse(source);
        return { ok: true, type: parsed && parsed.diagramType, nodes: await nodeCount(mermaid, source) };
      } catch (error) {
        return { ok: false, error: oneLine(error), nodes: 0 };
      }
    });
  }

  function render(source) {
    return serial(async () => {
      const mermaid = await load();
      mermaid.initialize({ startOnLoad: false, securityLevel: 'strict', theme: modeNow() === 'dark' ? 'dark' : 'default', flowchart: { htmlLabels: false }, fontFamily: 'inherit' });
      const started = performance.now();
      const out = await mermaid.render('fam-mmd-' + (seq += 1), source);
      const ms = performance.now() - started;
      if (ms > LIMITS.maxRenderMs) slow.add(source);
      const doc = new DOMParser().parseFromString(out.svg, 'image/svg+xml').documentElement;
      const box = (doc.getAttribute('viewBox') || '').split(/\s+/).map(Number);
      const width = box[2] || parseFloat(doc.getAttribute('width')) || 300;
      const height = box[3] || parseFloat(doc.getAttribute('height')) || 200;
      // Mermaid 13 colours the diagram through CSS variables in the root style attribute: keep it, drop only the width cap.
      doc.setAttribute('style', (doc.getAttribute('style') || '').replace(/max-width:[^;]*;?/, ''));
      doc.setAttribute('width', String(width));
      doc.setAttribute('height', String(height));
      return { svg: document.importNode(doc, true), width, height, ms };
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

  // ---- the block ----------------------------------------------------------------------------------------------------------
  function copyButton(source) {
    const button = h('button', { type: 'button', class: 'fam-tx-iconbtn fam-mmd__copy', aria: { label: 'Copy diagram source' } }, Fam.icon('copy', { size: ICON_PX }));
    const reset = () => { button.setAttribute('aria-label', 'Copy diagram source'); Fam.clear(button).append(Fam.icon('copy', { size: ICON_PX })); };
    button.addEventListener('click', () => {
      const clip = navigator.clipboard;
      (clip && clip.writeText ? clip.writeText(source).then(() => true, () => false) : Promise.resolve(false)).then((ok) => {
        if (!ok) { Fam.ui.toast({ text: 'Could not copy' }); return; }
        button.setAttribute('aria-label', 'Copied');
        Fam.clear(button).append(Fam.icon('check', { size: ICON_PX }));
      });
    });
    button.addEventListener('blur', reset);
    return button;
  }

  function block(source, opts) {
    const o = opts || {};
    const text = String(source).replace(/\n+$/, '');
    const state = { mode: 'preview', phase: 'loading', error: '', nodes: 0, rendered: null };
    const status = h('div', { class: 'fam-mmd__status', role: 'status' });
    const viewHost = h('div', { class: 'fam-mmd__preview' });
    const errorLine = h('p', { class: 'fam-mmd__error', role: 'status', hidden: true });
    const sourceNode = Fam.lib.chat.renderCode(text, { lang: 'mermaid', copy: false, bare: true });
    sourceNode.classList.add('fam-mmd__source');
    const switcher = Fam.ui.segmented({ label: 'Diagram view', items: [{ id: 'preview', label: 'Preview' }, { id: 'source', label: 'Source' }], value: 'preview', onChange: (m) => { state.mode = m; paint(); } });
    switcher.classList.add('fam-mmd__switch');
    // The viewer's own Preview | Source switch is on screen too: the accessible names stay distinct (same visible words).
    switcher.querySelectorAll('.fam-segmented__item').forEach((b) => b.setAttribute('aria-label', 'Diagram ' + b.textContent.toLowerCase()));
    const head = h('div', { class: 'fam-mmd__head' }, switcher, h('span', { class: 'fam-mmd__spacer' }), copyButton(text));
    const el = h('figure', { class: 'fam-mmd' }, head, errorLine, viewHost, sourceNode);

    function paint() {
      el.dataset.state = state.phase;
      el.dataset.mode = state.mode;
      switcher.setValue(state.mode);
      viewHost.hidden = state.mode !== 'preview' || state.phase === 'error';
      sourceNode.hidden = state.mode !== 'source' && state.phase !== 'error';
      errorLine.hidden = state.phase !== 'error';
      errorLine.textContent = state.phase === 'error' ? 'Diagram error: ' + state.error : '';
    }

    function say(node) { Fam.clear(viewHost).append(node); }

    function showGate() {
      const why = state.nodes > LIMITS.maxNodes ? 'Large diagram (' + state.nodes + ' nodes).' : 'This diagram took long to draw before.';
      say(h('div', { class: 'fam-mmd__gate' }, h('span', null, why + ' The preview may be slow.'), Fam.ui.button({ label: 'Show preview', icon: 'eye', variant: 'tonal', onClick: () => draw() })));
    }

    async function draw() {
      state.phase = 'loading';
      say(h('div', { class: 'fam-mmd__status', role: 'status' }, Fam.icon('loading~spin', { size: ICON_PX }), h('span', null, 'Drawing diagram\u2026')));
      paint();
      try {
        const out = await render(text);
        state.rendered = out;
        const content = h('div', { class: 'fam-mmd__content' }, out.svg);
        const box = h('div', { class: 'fam-mmd__box', tabindex: '0', role: 'img', aria: { label: 'Diagram, ' + (state.type || 'mermaid') + '. Press Enter to open it full screen, plus and minus to zoom.' } }, content);
        const height = Math.min(BOX_MAX_H, Math.max(BOX_MIN_H, Math.round(out.height * (Math.max(1, viewHost.clientWidth || 300) / out.width))));
        box.style.height = height + 'px';
        state.phase = 'preview';
        state.drawnMode = modeNow();
        say(box);
        paint();
        attachPanZoom(box, content, out, { onTap: () => Fam.ui.open('SC-100', { source: text, title: o.title }) });
      } catch (error) {
        state.phase = 'error'; state.error = oneLine(error); state.mode = 'source';
        paint();
      }
    }

    async function start() {
      paint();
      let info;
      try { info = await analyse(text); } catch (error) { info = { ok: false, error: oneLine(error), nodes: 0 }; }
      if (!info.ok) { state.phase = 'error'; state.error = info.error; state.mode = 'source'; paint(); return; }
      state.nodes = info.nodes; state.type = info.type;
      if (info.nodes > LIMITS.maxNodes || slow.has(text)) { state.phase = 'gated'; paint(); showGate(); return; }
      draw();
    }

    blocks.add({ el, seen: false, redraw: () => { if (state.phase === 'preview' && state.drawnMode !== modeNow()) draw(); } });
    start();
    return el;
  }

  // The app theme changed: redraw every block that shows a preview drawn in the other mode (drop the ones that left the page).
  Fam.layout.subscribe(() => {
    blocks.forEach((b) => {
      if (b.el.isConnected) { b.seen = true; b.redraw(); } else if (b.seen) blocks.delete(b);
    });
  });

  Fam.lib.files.mermaid = { block, render, analyse, attachPanZoom, limits: LIMITS, markSlow: (source) => slow.add(String(source).replace(/\n+$/, '')), estimateNodes };
}(window.Fam = window.Fam || {}));
