(function (Fam) {
  'use strict';
  // files-05 (owner b12-viewers-b): building blocks of the three file screens that are not registry viewers:
  // the zoomable image stage (SC-69), the archive entry listing (SC-70) and the hex view (SC-36).
  // Pure helpers are exported on Fam.lib.files.kit so they can be checked without a DOM.
  const h = Fam.h;
  const files = (Fam.lib.files = Fam.lib.files || {});
  const kit = files.kit;

  // ---- image: geometry --------------------------------------------------------------------------------------------

  const ZOOM_MIN = 1;
  const ZOOM_MAX = 8;
  const ZOOM_STEP = 1.5;
  const DOUBLE_TAP_ZOOM = 3;
  const PAN_KEY_FRACTION = 0.1;
  const WHEEL_ZOOM_BASE = 1.0015;
  const MAX_MEGAPIXELS = 50;
  const PIXELS_PER_MEGAPIXEL = 1000000;
  const ART_GRID_LINES = 8;
  const ART_TEXT_UNIT = 0.06;

  // EXIF orientation 1..8 as a CSS transform (applied to the stored pixels) and whether width and height swap.
  const ORIENTATIONS = Object.freeze({
    1: { css: '', swap: false, text: 'Normal' },
    2: { css: 'scaleX(-1)', swap: false, text: 'Mirrored horizontally' },
    3: { css: 'rotate(180deg)', swap: false, text: 'Rotated 180\u00b0' },
    4: { css: 'scaleY(-1)', swap: false, text: 'Mirrored vertically' },
    5: { css: 'scaleX(-1) rotate(90deg)', swap: true, text: 'Mirrored and rotated 90\u00b0 clockwise' },
    6: { css: 'rotate(90deg)', swap: true, text: 'Rotated 90\u00b0 clockwise' },
    7: { css: 'scaleX(-1) rotate(270deg)', swap: true, text: 'Mirrored and rotated 90\u00b0 counter-clockwise' },
    8: { css: 'rotate(270deg)', swap: true, text: 'Rotated 90\u00b0 counter-clockwise' },
  });
  kit.ORIENTATIONS = ORIENTATIONS;

  const orientationOf = (value) => ORIENTATIONS[value] || ORIENTATIONS[1];
  kit.displaySize = (width, height, orientation) => (orientationOf(orientation).swap ? { w: height, h: width } : { w: width, h: height });
  kit.megapixels = (width, height) => (width * height) / PIXELS_PER_MEGAPIXEL;
  kit.tooLarge = (width, height) => kit.megapixels(width, height) > MAX_MEGAPIXELS;
  kit.fitScale = (stage, size) => Math.min(stage.w / size.w, stage.h / size.h);
  kit.clampZoom = (zoom) => Math.min(ZOOM_MAX, Math.max(ZOOM_MIN, zoom));

  // Keeps the picture covering the stage: |pan| <= half of the overflow on each axis (0 when it fits).
  kit.clampPan = function clampPan(pan, scale, stage, size) {
    const limit = (content, box) => Math.max(0, (content * scale - box) / 2);
    const lx = limit(size.w, stage.w);
    const ly = limit(size.h, stage.h);
    return { x: Math.min(lx, Math.max(-lx, pan.x)), y: Math.min(ly, Math.max(-ly, pan.y)) };
  };

  // New view {zoom, x, y} after zooming by `factor` about `focal` (relative to the stage centre), keeping that point still.
  kit.zoomAbout = function zoomAbout(view, factor, focal, stage, size) {
    const zoom = kit.clampZoom(view.zoom * factor);
    const k = zoom / view.zoom;
    const pan = kit.clampPan({ x: focal.x - (focal.x - view.x) * k, y: focal.y - (focal.y - view.y) * k }, kit.fitScale(stage, size) * zoom, stage, size);
    return { zoom, x: pan.x, y: pan.y };
  };

  // ---- image: placeholder picture (inline SVG so it stays sharp at 8x and follows the theme tokens) ---------------

  const fillStyle = (token, opacity) => 'fill:var(' + token + ')' + (opacity ? ';opacity:' + opacity : '');

  function artGrid(width, height) {
    const step = Math.min(width, height) / ART_GRID_LINES;
    const lines = [];
    for (let x = step; x < width; x += step) lines.push('M' + x + ' 0V' + height);
    for (let y = step; y < height; y += step) lines.push('M0 ' + y + 'H' + width);
    return h('svg:path', { d: lines.join(''), style: 'stroke:var(--fam-border);stroke-width:' + step / 40 + ';fill:none' });
  }

  function imageArt(width, height, label) {
    const u = Math.min(width, height);
    const text = (x, y, size, content, anchor) => h('svg:text', { x, y, 'font-size': size, 'text-anchor': anchor || 'start', style: fillStyle('--fam-fg') }, content);
    return h('svg:svg', { viewBox: '0 0 ' + width + ' ' + height, width, height, role: 'img', 'aria-label': label },
      h('svg:rect', { width, height, style: fillStyle('--fam-surface-2') }),
      artGrid(width, height),
      h('svg:polygon', { points: [[0, height], [width * 0.3, height * 0.45], [width * 0.5, height * 0.7], [width * 0.7, height * 0.35], [width, height]].map((p) => p.join(',')).join(' '), style: fillStyle('--fam-accent', 0.4) }),
      h('svg:circle', { cx: width * 0.75, cy: height * 0.2, r: u * 0.07, style: fillStyle('--fam-warning') }),
      text(u * 0.04, u * (0.04 + ART_TEXT_UNIT), u * ART_TEXT_UNIT, 'TOP'),
      text(u * 0.04, u * 0.4, u * 0.3, 'F'),
      text(width / 2, height - u * 0.05, u * ART_TEXT_UNIT, width + ' \u00d7 ' + height, 'middle'));
  }

  // ---- image: the zoomable stage ------------------------------------------------------------------------------------
  // o: {file, width, height, orientation (1..8), label, disposer}. Returns {stage, controls}. Pinch, Ctrl+wheel, +/-,
  // double tap, drag and arrow keys; zoom is a multiple of the fit size (1x = fit, up to 8x). The view survives
  // re-mounts through kit.prefs('image', file).

  kit.imageViewer = function imageViewer(o) {
    const prefs = kit.prefs('image', o.file, { zoom: ZOOM_MIN, x: 0, y: 0, exif: true });
    const view = { zoom: prefs.get().zoom, x: prefs.get().x, y: prefs.get().y };
    const orientation = orientationOf(o.orientation);
    let applyExif = prefs.get().exif && o.orientation !== 1;
    const pointers = new Map();
    const zoomText = h('span', { class: 'fv-zoom-text', role: 'status' });
    const buttons = {
      out: Fam.ui.iconButton({ icon: 'zoom-out', label: 'Zoom out', onClick: () => zoomBy(1 / ZOOM_STEP) }),
      in: Fam.ui.iconButton({ icon: 'zoom-in', label: 'Zoom in', onClick: () => zoomBy(ZOOM_STEP) }),
      fit: Fam.ui.button({ label: 'Fit', variant: 'tonal', onClick: () => setView({ zoom: ZOOM_MIN, x: 0, y: 0 }) }),
      actual: Fam.ui.button({ label: 'Actual size', variant: 'tonal', onClick: () => actualSize() }),
    };
    const art = h('div', { class: 'fv-img-art' }, imageArt(o.width, o.height, o.label));
    const frame = h('div', { class: 'fv-img-frame' }, art);
    const stage = h('div', {
      class: 'fv-img-stage', tabindex: '0', role: 'group', aria: { label: o.label + '. Pinch or press plus and minus to zoom, drag or use arrow keys to move.' },
      on: { keydown: (e) => keyDown(e), pointerdown: (e) => pointerDown(e), pointermove: (e) => pointerMove(e), pointerup: (e) => pointerEnd(e), pointercancel: (e) => pointerEnd(e), dblclick: (e) => doubleTap(e) },
    }, frame);
    stage.addEventListener('wheel', (e) => wheel(e), { passive: false });

    const size = () => kit.displaySize(o.width, o.height, applyExif ? o.orientation : 1);
    const box = () => ({ w: stage.clientWidth, h: stage.clientHeight });
    const focalOf = (e) => { const r = stage.getBoundingClientRect(); return { x: e.clientX - r.left - r.width / 2, y: e.clientY - r.top - r.height / 2 }; };

    function apply() {
      const b = box();
      const s = size();
      Object.assign(art.style, { width: o.width + 'px', height: o.height + 'px', transform: 'translate(-50%,-50%)' + (applyExif && orientation.css ? ' ' + orientation.css : '') });
      Object.assign(frame.style, { width: s.w + 'px', height: s.h + 'px' });
      if (!b.w || !b.h) return;
      const scale = kit.fitScale(b, s) * view.zoom;
      const pan = kit.clampPan(view, scale, b, s);
      view.x = pan.x;
      view.y = pan.y;
      frame.style.transform = 'translate(-50%,-50%) translate(' + view.x + 'px,' + view.y + 'px) scale(' + scale + ')';
      zoomText.textContent = view.zoom === ZOOM_MIN ? 'Fit' : Math.round(view.zoom * 10) / 10 + '\u00d7';
      buttons.out.disabled = view.zoom <= ZOOM_MIN;
      buttons.in.disabled = view.zoom >= ZOOM_MAX;
      stage.classList.toggle('is-zoomed', view.zoom > ZOOM_MIN);
    }
    function setView(next) {
      Object.assign(view, next);
      apply();
      prefs.set(view);
    }
    function zoomBy(factor, focal) { setView(kit.zoomAbout(view, factor, focal || { x: 0, y: 0 }, box(), size())); }
    function actualSize() {
      const fit = kit.fitScale(box(), size());
      setView(kit.zoomAbout(view, kit.clampZoom(1 / fit) / view.zoom, { x: 0, y: 0 }, box(), size()));
    }
    function doubleTap(e) {
      if (view.zoom > ZOOM_MIN) setView({ zoom: ZOOM_MIN, x: 0, y: 0 });
      else zoomBy(DOUBLE_TAP_ZOOM, focalOf(e));
    }
    function wheel(e) {
      if (!e.ctrlKey) return;
      e.preventDefault();
      zoomBy(Math.pow(WHEEL_ZOOM_BASE, -e.deltaY), focalOf(e));
    }
    function keyDown(e) {
      const zoomKeys = { '+': ZOOM_STEP, '=': ZOOM_STEP, '-': 1 / ZOOM_STEP, _: 1 / ZOOM_STEP };
      const pan = { ArrowLeft: [1, 0], ArrowRight: [-1, 0], ArrowUp: [0, 1], ArrowDown: [0, -1] }[e.key];
      if (zoomKeys[e.key]) { e.preventDefault(); zoomBy(zoomKeys[e.key]); } else if (e.key === '0') { e.preventDefault(); buttons.fit.click(); } else if (e.key === '1') { e.preventDefault(); actualSize(); } else if (pan && view.zoom > ZOOM_MIN) {
        e.preventDefault();
        const b = box();
        setView({ x: view.x + pan[0] * b.w * PAN_KEY_FRACTION, y: view.y + pan[1] * b.h * PAN_KEY_FRACTION });
      }
    }
    function pointerDown(e) {
      stage.setPointerCapture(e.pointerId);
      pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
    }
    function pointerMove(e) {
      const prev = pointers.get(e.pointerId);
      if (!prev) return;
      const cur = { x: e.clientX, y: e.clientY };
      pointers.set(e.pointerId, cur);
      if (pointers.size === 1 && view.zoom > ZOOM_MIN) {
        view.x += cur.x - prev.x;
        view.y += cur.y - prev.y;
        apply();
      } else if (pointers.size === 2) {
        const other = Array.from(pointers.entries()).find(([id]) => id !== e.pointerId)[1];
        const before = Math.hypot(prev.x - other.x, prev.y - other.y);
        const after = Math.hypot(cur.x - other.x, cur.y - other.y);
        if (before > 0) zoomBy(after / before, focalOf({ clientX: (cur.x + other.x) / 2, clientY: (cur.y + other.y) / 2 }));
      }
    }
    function pointerEnd(e) {
      if (!pointers.delete(e.pointerId)) return;
      prefs.set(view);
    }

    const controls = h('div', { class: 'fv-bar fv-img-controls', role: 'toolbar', aria: { label: 'Zoom' } }, buttons.out, zoomText, buttons.in, buttons.fit, buttons.actual);
    if (o.orientation !== 1) {
      const exifLabel = () => (applyExif ? 'Show as stored' : 'Apply orientation');
      const exifButton = Fam.ui.button({
        label: exifLabel(), variant: 'text',
        onClick: () => { applyExif = !applyExif; prefs.set({ exif: applyExif }); exifButton.querySelector('.fam-btn__label').textContent = exifLabel(); apply(); },
      });
      controls.append(exifButton);
    }
    o.disposer.observe(stage, apply);
    const commands = { zoomIn: () => zoomBy(ZOOM_STEP), zoomOut: () => zoomBy(1 / ZOOM_STEP), fit: () => setView({ zoom: ZOOM_MIN, x: 0, y: 0 }), actual: actualSize };
    return { stage, controls, commands };
  };

  // ---- archive listing ------------------------------------------------------------------------------------------------

  // An entry name that could escape the extraction folder or hide its place: shown as data, never followed.
  kit.isUnsafeEntry = (path) => /^(?:[\\/]|[A-Za-z]:)/.test(path) || /(?:^|[\\/])\.\.(?:[\\/]|$)/.test(path) || path.indexOf('\\') >= 0;

  const entrySize = (entry, key) => (entry.dir || typeof entry[key] !== 'number' ? '\u2014' : Fam.format.bytes(entry[key]));
  const entryNotes = (entry) => [entry.encrypted ? 'Encrypted entry' : '', kit.isUnsafeEntry(entry.path) ? 'Unsafe path' : ''].filter(Boolean).join(', ');

  kit.archiveSummary = function archiveSummary(entries) {
    const sum = (key) => entries.reduce((total, e) => total + (e.dir ? 0 : e[key] || 0), 0);
    return { count: entries.length, size: sum('size'), packed: sum('packed'), encrypted: entries.filter((e) => e.encrypted).length };
  };

  // Archive tree: folders first, then names; an entry that could escape the extraction folder stays one flat row. O(entries log entries).
  const ARCHIVE_INDENT_PX = 16;
  const ARCHIVE_BASE_PAD_PX = 8;
  const ARCHIVE_ICON_PX = 16;
  const ARCHIVE_NOTE_ICON_PX = 14;

  function archiveTree(entries) {
    const root = { children: new Map() };
    entries.forEach((e, index) => {
      if (kit.isUnsafeEntry(e.path)) { root.children.set('\u0000' + index, { name: e.path, key: '\u0000' + index, dir: false, entry: e, children: new Map() }); return; }
      let node = root;
      let key = '';
      e.path.split('/').filter(Boolean).forEach((part, i, parts) => {
        key += part + '/';
        const last = i === parts.length - 1;
        if (!node.children.has(part)) node.children.set(part, { name: part, key, dir: !last || e.dir, entry: null, children: new Map() });
        const child = node.children.get(part);
        if (last) { child.entry = e; child.dir = child.dir || e.dir; }
        node = child;
      });
    });
    return root;
  }

  function archiveRows(node, expanded, depth, out) {
    const kids = Array.from(node.children.values()).sort((a, b) => (b.dir - a.dir) || a.name.localeCompare(b.name));
    kids.forEach((kid) => {
      out.push({ node: kid, depth });
      if (kid.dir && expanded.has(kid.key)) archiveRows(kid, expanded, depth + 1, out);
    });
    return out;
  }

  // Archive listing for a file (nothing is extracted), shown as a tree with chevrons and file icons like the Explorer. Returns
  // {table, empty, details, summary}: `table` is the scrolling table (null when there are no entries, then `empty` is a state
  // node), `summary` is the one-line text for the viewer's status line, and `details()` gives the rows for a Details sheet.
  kit.archiveView = function archiveView(file, disposer, o) {
    const compact = Boolean(o && o.compact);
    const meta = kit.metaOf(file);
    const entries = (meta.entries || []).map((e) => Object.assign({ dir: /\/$/.test(e.path) }, e));
    if (entries.length === 0) {
      return { table: null, empty: Fam.ui.emptyState({ icon: 'file-zip', title: 'No entries found', text: 'Nothing could be listed from this archive.' }), details: () => [] };
    }
    const sum = kit.archiveSummary(entries);
    const summary = [kit.count(sum.count, 'entry'), Fam.format.bytes(sum.size) + ' unpacked', Fam.format.bytes(sum.packed) + ' packed']
      .concat(sum.encrypted ? [sum.encrypted + ' encrypted'] : [], meta.truncated ? ['incomplete'] : []).join(' \u00b7 ');
    const tree = archiveTree(entries);
    const expanded = new Set();
    const collect = (node) => node.children.forEach((kid) => { if (kid.dir) { expanded.add(kid.key); collect(kid); } });
    collect(tree);
    let rows = archiveRows(tree, expanded, 0, []);
    const nameCell = (row) => {
      const { node, depth } = row;
      const isOpen = expanded.has(node.key);
      const pad = 'padding-inline-start:' + (ARCHIVE_BASE_PAD_PX + depth * ARCHIVE_INDENT_PX) + 'px';
      const icon = node.dir ? Fam.icons.file(node.name, { folder: true, open: isOpen, size: ARCHIVE_ICON_PX }) : Fam.icons.file(node.name, { size: ARCHIVE_ICON_PX });
      const label = h('span', { class: 'fv-tree-name' }, Fam.text.safe(node.name));
      const note = compact && node.entry ? entryNotes(node.entry) : '';
      const mark = note ? Fam.icon(node.entry.encrypted ? 'lock' : 'warning', { size: ARCHIVE_NOTE_ICON_PX, label: note }) : null;
      const title = note ? { title: note } : {};
      if (!node.dir) return h('div', Object.assign({ class: 'fv-vt-cell fv-tree-cell', role: 'cell', style: pad }, title), h('span', { class: 'fv-tree-gap', 'aria-hidden': 'true' }), icon, mark, label);
      return h('div', { class: 'fv-vt-cell fv-tree-cell', role: 'cell', style: pad },
        h('button', { type: 'button', class: 'fv-tree-toggle', dataset: { key: node.key }, 'aria-expanded': String(isOpen), 'aria-label': (isOpen ? 'Collapse ' : 'Expand ') + node.name, on: { click: () => toggle(node.key) } },
          Fam.icon(isOpen ? 'chevron-down' : 'chevron-right', { size: ARCHIVE_ICON_PX })), icon, label);
    };
    const detail = (row, key, c) => {
      const entry = row.node.entry;
      if (!entry) return c === 3 ? '' : '\u2014';
      return c === 3 ? entryNotes(entry) : entrySize(entry, key);
    };
    // Compact (under 600 dp): Name and Size only; encrypted and unsafe entries get a status icon before the name instead of a Notes column.
    const columns = compact ? ['Name', 'Size'] : ['Name', 'Size', 'Packed', 'Notes'];
    const layout = compact
      ? { template: 'minmax(8.5rem, 1fr) 4.5rem', width: 'max(100%, 13rem)', alignEnd: [false, true] }
      : { template: 'minmax(8.5rem, 1fr) 4.5rem 4.5rem 9rem', width: 'max(100%, 27rem)', alignEnd: [false, true, true, false] };
    const table = kit.virtualTable(Object.assign({
      label: 'Entries in ' + file.name, columns, numbered: false, rowCount: rows.length, disposer,
      cellNode: (i, c) => (c === 0 ? nameCell(rows[i]) : h('div', { class: 'fv-vt-cell' + (c < 3 ? ' fv-vt-end' : ''), role: 'cell' }, Fam.text.safe(detail(rows[i], c === 1 ? 'size' : 'packed', c)))),
    }, layout));
    function toggle(key) {
      if (expanded.has(key)) expanded.delete(key); else expanded.add(key);
      rows = archiveRows(tree, expanded, 0, []);
      table.setRowCount(rows.length);
      const again = table.querySelector('.fv-tree-toggle[data-key="' + CSS.escape(key) + '"]');
      if (again) again.focus();
    }
    const details = () => [['Type', Fam.lib.files.registry.detect(file).label], ['Entries', summary], ['Listing', 'Listing only. Nothing is extracted.']]
      .concat(meta.truncated ? [['Archive is incomplete', 'Showing the entries found so far.']] : []);
    return { table, empty: null, details, summary };
  };

  // ---- hex view -------------------------------------------------------------------------------------------------------

  // Bytes per row, widest first: the first that fits the pane (8 on a 360 dp phone, 16 when wide, never more).
  const HEX_ROW_CHOICES = Object.freeze([16, 8, 4]);
  const HEX_CH_PX = 7.5; // one mono glyph at the table font size (12.5 px)
  const HEX_COLUMNS = 3;
  const HEX_COLUMN_PAD_PX = 16;
  const HEX_OFFSET_CHARS = 8;
  const HEX_READ_LIMIT = 1048576;
  const HEX_OFFSET_DIGITS = 8;
  const HEX_RADIX = 16;
  const PRINTABLE_FIRST = 0x20;
  const PRINTABLE_LAST = 0x7e;

  // Chars of one row: offset, hex ("7F 45", n x 3 - 1) and text (n).
  const hexRowPx = (perRow) => (HEX_OFFSET_CHARS + perRow * HEX_COLUMNS - 1 + perRow) * HEX_CH_PX + HEX_COLUMNS * HEX_COLUMN_PAD_PX;
  kit.bytesPerRow = (widthPx) => HEX_ROW_CHOICES.find((n) => hexRowPx(n) <= widthPx) || HEX_ROW_CHOICES[HEX_ROW_CHOICES.length - 1];
  const hex2 = (b) => b.toString(HEX_RADIX).toUpperCase().padStart(2, '0');
  kit.hexRow = function hexRow(bytes, row, perRow) {
    const slice = bytes.subarray(row * perRow, (row + 1) * perRow);
    return {
      offset: (row * perRow).toString(HEX_RADIX).toUpperCase().padStart(HEX_OFFSET_DIGITS, '0'),
      hex: Array.from(slice, hex2).join(' '),
      text: Array.from(slice, (b) => (b >= PRINTABLE_FIRST && b <= PRINTABLE_LAST ? String.fromCharCode(b) : '.')).join(''),
    };
  };

  // "7F 45" or "7f45" -> bytes; anything else -> the UTF-8 bytes of the text. Empty -> null.
  kit.parseNeedle = function parseNeedle(query) {
    if (query === '') return null;
    const compact = query.replace(/\s+/g, '');
    if (/^(?:[0-9a-f]{2})+$/i.test(compact) && /^[0-9a-f\s]+$/i.test(query)) {
      return Uint8Array.from(compact.match(/../g), (pair) => parseInt(pair, HEX_RADIX));
    }
    return new TextEncoder().encode(query);
  };

  // First index >= from where `needle` occurs in `bytes`, or -1. O(n x m) worst case, O(n) typical.
  kit.findBytes = function findBytes(bytes, needle, from) {
    for (let i = from; i + needle.length <= bytes.length; i += 1) {
      let k = 0;
      while (k < needle.length && bytes[i + k] === needle[k]) k += 1;
      if (k === needle.length) return i;
    }
    return -1;
  };

  // All start indexes of `needle` in `bytes`, at most `cap`. O(n x m) worst case.
  kit.findAll = function findAll(bytes, needle, cap) {
    const hits = [];
    let at = kit.findBytes(bytes, needle, 0);
    while (at >= 0 && hits.length < cap) { hits.push(at); at = kit.findBytes(bytes, needle, at + 1); }
    return hits;
  };

  // "1F0" or "0x1F0" (hex) -> number, else null.
  kit.parseOffset = (text) => {
    const m = /^(?:0x)?([0-9a-f]{1,8})$/i.exec(text.trim());
    return m ? parseInt(m[1], HEX_RADIX) : null;
  };

  // Offset | Hex | Text table over the first megabyte of the file; `o.hitRow(i)` marks rows holding a find match.
  // Returns {el, bytes, scrollToOffset(offset)}.
  kit.hexView = function hexView(o) {
    const bytes = files.source(o.file).bytes(0, HEX_READ_LIMIT);
    const perRow = o.perRow;
    const rowCount = Math.ceil(bytes.length / perRow);
    const hexCh = perRow * HEX_COLUMNS - 1;
    const textCh = perRow;
    const el = kit.virtualTable({
      label: 'Hex dump of ' + o.file.name, columns: ['Offset', 'Hex', 'Text'], numbered: false, rowCount, disposer: o.disposer,
      rowClass: (i) => (o.hitRow && o.hitRow(i) ? 'is-hit' : ''), template: 'calc(' + HEX_OFFSET_CHARS + 'ch + 1rem) calc(' + hexCh + 'ch + 1rem) calc(' + textCh + 'ch + 1rem)', width: 'calc(' + (HEX_OFFSET_CHARS + hexCh + textCh) + 'ch + 3rem)',
      cell: (i, c) => { const r = kit.hexRow(bytes, i, perRow); return [r.offset, r.hex, r.text][c]; },
    });
    el.classList.add('fv-hex');
    return { el, bytes, scrollToOffset: (offset) => el.scrollToRow(Math.floor(offset / perRow)) };
  };
}(window.Fam = window.Fam || {}));
