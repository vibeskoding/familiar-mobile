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
 * for the kind Mermaid itself detects (a kind that is not in PARTS always asks); then a parse that stops at the 501st link and weighs what the text
 * does not show: statements on one line, participants, the days `excludes` tests, links side by side, labels in a narrow width. YAML aliases are
 * taken out before both the parse and the drawing (`prepared`), since no tap can stop them. Measured 2026-12-24 on the reference desktop:
 *   flow chart: 200 nodes 0.8 to 1.1 s, 400 nodes 1.9 to 4.4 s; 500 links 1.3 s, 3,000 links 88 s; one line of 200 & 200 nodes (40,000 links) over 12 s;
 *     a chain of 200 nodes and 10, 50, 100 links across it 1.0, 4.2 to 7.2, 9.2 s; 500 links between two nodes 5.6 s; 19 labels of 980 characters in width 1 7.5 s
 *   sequence, 300 lines: 2, 100, 150, 300 participants 0.4, 1.2, 1.9, 4.8 s; gantt under `excludes`: 200 tasks of 50 and 3,000 days 0.3 and 8.3 s
 *   100 and 300 lines: class 1.3 and 3.8 s, state 1.0 and 6.7 s, entity relationship 0.7 and 3.9 s, mind map 0.7 and 2.7 s; 1,500 attributes 6.7 s
 *   300 lines: gantt, git graph, journey, pie, quadrant, sankey 0.1 to 0.7 s; a packet diagram of one line and 1,000,000 bits 1.4 s
 *   one label of 2,000 and 20,000 characters without a space: flow chart and state 0.2 and 6 s; a timeline entry of 2,000 characters 1.0 s, 6,000 over 12 s
 *   the slowest sources found that need no tap: 2.2 to 2.4 s (a star of 199 links; 484 links between labels of two lines)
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
  // Detected kind -> how many parts draw without a tap, and the mark that starts a part. The dense kinds take about 1 s at their limit. A flow chart has a wide limit here (its links may each take two lines' marks): the parse then counts it exactly.
  const LINE = /[\n;]/g;
  const FAST = 300;                // sequence and gantt, which have a weight of their own once parsed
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
    ...kinds(['sequence', 'gantt'], { limit: FAST, mark: LINE }),
    ...kinds(['gitGraph', 'pie', 'quadrantChart', 'sankey'], { limit: LIMITS.maxNodes, mark: LINE }),
    ...kinds(['timeline'], { limit: LIMITS.maxNodes, mark: /[\n:]/g, maxChars: ENTRY_MAX_CHARS }),
    ...kinds(['journey', 'xychart'], { limit: LIMITS.maxNodes, mark: /[\n,]/g }),
    ...kinds(['class', 'classDiagram', 'mindmap'], { limit: DENSE, mark: LINE }),
    ...kinds(['state', 'stateDiagram', 'er'], { limit: DENSE, mark: LINE, maxWords: DENSE * WORDS_PER_LINE }),
  ]);
  // What the lines of a diagram do not show, weighed on the parsed model.
  const MAX_ACTORS = 100;          // a sequence is drawn in time quadratic in its participants
  const MAX_LINK_PAIRS = 75000;    // links that run side by side in the rows of a layered chart (sideBySide)
  const MAX_WORK_DAYS = 10000;     // `excludes` tests every day of every task
  const MAX_WRAPPED_LINES = 1400;  // a narrow wrapping width makes a line of every few characters; the default widths stay below this
  const LETTER_PX = 8;
  const DAYS_PER = Object.freeze({ ms: 1 / 86400000, s: 1 / 86400, m: 1 / 1440, h: 1 / 24, d: 1, w: 7, M: 31, y: 366 });
  const GANTT_SETTING = /^[^\S\n]*(?:(?:title|dateFormat|axisFormat|tickInterval|section|excludes|includes|todayMarker|click)\s|acc(?:Title|Descr)\s*:|%%(?!\{))[^#;\n]*/gim;
  const DIRECTIVE = /%%\{[\s\S]*?\}%%/g;
  const SETTINGS = /^([^\S\n]*)---[\s\S]*\n\1---[^\S\n]*(?=\n|$)/;
  const DAY_ONLY = /^\d{4}-\d{2}-\d{2}$/;
  const DURATION = /^(\d+(?:\.\d+)?)(ms|[Mdhmswy])$/;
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

  /** The links as a graph without cycles (this Mermaid lays every link out one row long, whatever its dashes): {order: node numbers, each before the ones it links to, out: node numbers per node}. O(nodes + links). */
  function acyclic(links) {
    const ids = new Map();
    const next = [];
    const numberOf = (id) => { if (!ids.has(id)) { ids.set(id, next.length); next.push([]); } return ids.get(id); };
    links.forEach((link) => { const from = numberOf(link.start); const to = numberOf(link.end); if (from !== to) next[from].push(to); });
    const out = next.map(() => []);
    const state = new Uint8Array(next.length); // 0 new, 1 on the path, 2 done
    const finished = [];
    next.forEach((_, root) => {
      if (state[root]) return;
      const path = [[root, 0]];
      state[root] = 1;
      while (path.length) {
        const top = path[path.length - 1];
        const [node, at] = top;
        if (at === next[node].length) { state[node] = 2; finished.push(node); path.pop(); continue; }
        top[1] += 1;
        const to = next[node][at];
        if (state[to] === 1) { out[to].push(node); continue; } // it closes a cycle: the layout turns it around
        out[node].push(to);
        if (!state[to]) { state[to] = 1; path.push([to, 0]); }
      }
    });
    return { order: finished.reverse(), out };
  }

  /**
   * What the layout of a layered chart takes time for: the hidden nodes it puts on the links (one between two rows, one on each row passed over),
   * times the links in an average row, up to twice that when they carry labels. Each node stands below everything that links to it, and moves down
   * to the first node it links to when it has more links out than in, as the layout itself shortens links. O(nodes + links).
   */
  function sideBySide(links) {
    const { order, out } = acyclic(links);
    const row = new Float64Array(order.length);
    const incoming = new Uint32Array(order.length);
    order.forEach((node) => out[node].forEach((to) => { row[to] = Math.max(row[to], row[node] + 1); incoming[to] += 1; }));
    let crossed = 0;
    order.reverse().forEach((node) => {
      if (out[node].length > incoming[node]) row[node] = out[node].reduce((least, to) => Math.min(least, row[to] - 1), Infinity);
      out[node].forEach((to) => { crossed += row[to] - row[node]; });
    });
    const depth = row.reduce((most, r) => Math.max(most, r), 1);
    const hidden = 2 * crossed - links.length;
    const labelled = links.filter((link) => link.text).length;
    return links.length ? Math.round(hidden * (crossed / depth) * (1 + labelled / links.length)) : 0;
  }

  /**
   * The days `excludes` makes Mermaid test one by one: the length of every task, or Infinity when one ends at something else than a length or
   * a YYYY-MM-DD date (that kind of end is not tested). Read from the text: asking the parsed model for its tasks does the slow work. O(length).
   */
  function workDays(source) {
    let days = 0;
    const tasks = source.slice(settingsEnd(source)).replace(DIRECTIVE, '').replace(GANTT_SETTING, '').match(/:[^#\n;]+/g) || [];
    tasks.forEach((task) => {
      const end = task.slice(Math.max(1, task.lastIndexOf(',') + 1)).trim();
      const length = DURATION.exec(end);
      if (length) days += Number(length[1]) * DAYS_PER[length[2]];
      else if (!DAY_ONLY.test(end)) days = Infinity;
    });
    return Math.ceil(days);
  }

  /** What a parsed diagram holds. {nodes, edges, pairs} of a flow chart; {parts, pairs} of a dense kind, parts being the lines it would take at least. */
  function countParts(db, source) {
    if (db.getVertices) {
      const edges = db.getEdges();
      return { nodes: Math.max(sizeOf(db.getVertices()), sizeOf(db.getSubGraphs())), edges: sizeOf(edges), pairs: sideBySide(edges) };
    }
    if (db.getActorKeys) return { actors: db.getActorKeys().length };
    if (db.getExcludes) return { days: db.getExcludes().length ? workDays(source) : 0 };
    if (!db.getData) return {};
    const { nodes, edges } = db.getData();
    const attributes = nodes.reduce((sum, node) => sum + (node.attributes || []).length, 0);
    return { parts: Math.max(Math.ceil(nodes.length / NODES_PER_LINE), edges.length + attributes), pairs: sideBySide(edges) };
  }

  /** The most lines the labels can wrap to: Mermaid measures each one. The narrowest width of the diagram's own settings counts. O(settings). */
  function wrappedLines(source, config) {
    const widths = Object.values(config).flatMap((section) => (section ? [section.wrappingWidth, section.maxNodeWidth] : [])).concat(config.sequence && config.sequence.width);
    const narrowest = Math.min(...widths.filter((width) => width !== undefined).map((width) => Number(width) || 0));
    return Math.ceil(source.length * LETTER_PX / Math.max(LETTER_PX, narrowest));
  }

  const over = (count, limit, noun) => (count > limit ? [Number.isFinite(count) ? Fam.format.count(count, noun) : 'tasks of unknown length'] : []);

  function sizeReason({ nodes, edges, parts, pairs, actors, days, lines }) {
    const crossed = pairs > MAX_LINK_PAIRS ? ['many links side by side'] : [];
    const flow = nodes > LIMITS.maxNodes || edges > LIMITS.maxEdges ? [Fam.format.count(nodes, 'node')].concat(over(edges, LIMITS.maxEdges, 'link')) : [];
    const what = flow.concat(over(parts, DENSE, 'part'), crossed, over(actors, MAX_ACTORS, 'participant'), over(days, MAX_WORK_DAYS, 'day'), over(lines, MAX_WRAPPED_LINES, 'line'));
    return what.length ? large(what.join(', ')) : '';
  }

  async function parseWithin(mermaid, source, kind) {
    try {
      await mermaid.parse(source);
      const { db } = await mermaid.mermaidAPI.getDiagramFromText(source);
      const size = Object.assign(countParts(db, source), { lines: wrappedLines(source, mermaid.mermaidAPI.getConfig()) });
      return { ok: true, type: kind, reason: sizeReason(size), nodes: size.nodes, edges: size.edges, pairs: size.pairs };
    } catch (error) {
      if (LINK_LIMIT_ERROR.test(String(error && error.message))) return { ok: true, type: kind, reason: large('more than ' + Fam.format.count(LIMITS.maxEdges, 'link')) };
      throw error;
    }
  }

  /** Where the settings block at the start may end: Mermaid closes it at a `---` line with the same indent; the last one is taken, so none is missed. */
  const settingsEnd = (source) => { const block = SETTINGS.exec(source); return block ? block[0].length : 0; };

  // Without its `*` an alias is a plain word. Every `*` before a word goes, so that none is missed; only a text that names an anchor loses any.
  const plainAliases = (yaml) => (/&\S/.test(yaml) ? yaml.replace(/\*(?=[^\s,[\]{}])/g, '') : yaml);

  /**
   * The source as Mermaid gets it, to parse and to draw: line feeds only, and no YAML alias in the settings block or in `@{...}` data. Some 25
   * aliases of aliases stand for 2^25 values, and Mermaid copies, merges and prints them all, which no tap can stop. The data of `@{` is taken
   * to run to the end of the text, since a comment may hide its closing brace. O(length).
   */
  function prepared(text) {
    const source = String(text).replace(/\r\n?/g, '\n');
    const front = settingsEnd(source);
    const data = source.indexOf('@{', front);
    const body = data < 0 ? source.slice(front) : source.slice(front, data) + plainAliases(source.slice(data));
    return plainAliases(source.slice(0, front)) + body;
  }

  function analyse(text) {
    const source = prepared(text);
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
      const out = await mermaid.render('fam-mmd-' + (seq += 1), prepared(source));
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

  Fam.lib.files.mermaid = { block, check, render, analyse, attachPanZoom, limits: LIMITS, markSlow: (source) => slow.add(Fam.text.trimEndLines(source)) };
}(window.Fam = window.Fam || {}));
