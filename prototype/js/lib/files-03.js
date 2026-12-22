(function (Fam) {
  'use strict';
  // files-03 (owner b12-viewers-b): shared viewer helpers (Fam.lib.files.kit) plus the CSV/TSV, HTML and SVG viewers.
  // Viewers register into the files-01 registry at load time; the pure helpers (parse, sniff, sanitise) have no DOM
  // dependency except sanitiseHtml (DOMParser).
  const h = Fam.h;
  const files = (Fam.lib.files = Fam.lib.files || {});
  const kit = (files.kit = files.kit || {});
  const R = files.RESTRICTION;

  const CSV_EDIT_ROW_LIMIT = 10000;
  const CSV_SNIFF_LINES = 64;
  const CSV_MIN_SNIFF_LINES = 3;
  const CSV_READ_LIMIT_BYTES = 8 * 1048576;
  const CSV_AUTO_SNIFF = Object.freeze([',', ';', '\t']);
  const CSV_VIEW_DELIMS = Object.freeze([',', ';', '\t', '|']);
  const DELIM_NAMES = Object.freeze({ ',': 'comma', ';': 'semicolon', '\t': 'tab', '|': 'pipe' });
  const SNIFF_SAMPLE_BYTES = 4096;
  const HTML_RENDER_LIMIT_BYTES = 2097152;
  const SVG_FALLBACK_W = 300;
  const SVG_FALLBACK_H = 150;
  const SVG_ERROR_MAX_CHARS = 160;
  const VT_BUFFER_ROWS = 8;
  const FIT_SAMPLE_ROWS = 200;
  const FIT_MIN_PX = 48;
  const FIT_MAX_PX = 240;
  const FIT_CHAR_PX = 7.5;
  const FIT_HEAD_FACTOR = 1.3; // the header is bold
  const FIT_CELL_PAD_PX = 16;
  const LETTERS = 26;

  // Two view modes at most (owner rule R1): Preview | Source for pages and drawings, Table | Source for CSV.
  const VIEWS_PREVIEW = Object.freeze([{ id: 'rendered', label: 'Preview' }, { id: 'source', label: 'Source' }]);
  const VIEWS_TABLE = Object.freeze([{ id: 'rendered', label: 'Table' }, { id: 'source', label: 'Source' }]);
  const SWITCH_ICON_BELOW_DP = 400;

  // ---- small helpers ------------------------------------------------------------------------------------------------

  kit.num = (n) => Number(n).toLocaleString('en-US');
  kit.count = (n, noun) => kit.num(n) + ' ' + (n === 1 ? noun : noun.replace(/([^aeiou])y$/, '$1ie') + 's');
  kit.duration = function duration(sec) {
    const whole = Math.max(0, Math.floor(sec));
    return Math.floor(whole / 60) + ':' + String(whole % 60).padStart(2, '0');
  };
  kit.size = (file) => (typeof file.size === 'number' ? file.size : files.source(file).size);
  kit.sizeLabel = (file) => Fam.format.bytes(kit.size(file));

  // Collects teardown functions for one mounted viewer (observers, document listeners, simulated timers).
  kit.disposer = function disposer() {
    const fns = [];
    return {
      observe(el, cb) {
        const ro = new ResizeObserver(cb);
        ro.observe(el);
        fns.push(() => ro.disconnect());
      },
      dispose() { fns.splice(0).reverse().forEach((fn) => fn()); },
    };
  };

  kit.notice = (tone, text, title) => Fam.ui.banner({ tone, title, text });

  // Viewer chrome (Addendum W3): ONE 36 dp toolbar row on top, the content in the middle, ONE muted 24 dp status line at the
  // bottom. Stats and read-only notes go in the status line, never in rows above the content. `fill` makes the viewer take the
  // pane height so the status line sits at the bottom edge.
  kit.toolbar = (label, ...controls) => h('div', { class: 'fv-toolbar', role: 'toolbar', aria: { label } }, ...controls);

  // A quiet one-line status; `set(parts)` joins the non-empty parts with " · " and keeps the full text in the tooltip.
  kit.statusLine = function statusLine(parts) {
    const el = h('p', { class: 'fv-status' });
    el.set = (next) => {
      const text = next.filter(Boolean).join(' \u00b7 ');
      el.textContent = text;
      el.title = text;
      el.hidden = text === '';
    };
    el.set(parts || []);
    return el;
  };

  // A toggle chip: aria-pressed, a check mark while on. o: {label, pressed, onChange(bool)}.
  kit.toggleChip = function toggleChip(o) {
    let pressed = Boolean(o.pressed);
    const chip = Fam.ui.chip({
      label: o.label, selected: pressed, icon: pressed ? 'check' : undefined,
      onClick: () => { pressed = !pressed; o.onChange(pressed); repaint(); },
    });
    function repaint() {
      const main = chip.querySelector('.fam-chip__main');
      chip.setSelected(pressed);
      const mark = main.querySelector('.fam-icon');
      if (mark) mark.remove();
      if (pressed) main.prepend(Fam.icon('check', { size: 14 }));
    }
    return chip;
  };

  kit.fill = (root) => root.classList.add('fv-fill');

  // Per-file viewer preferences that survive a re-mount (store path ui.files.<name>.<b64 path>).
  kit.prefs = function prefs(name, file, defaults) {
    const key = 'ui.files.' + name + '.' + Fam.b64.encode(String(file.path || file.name || ''));
    return {
      get: () => Object.assign({}, defaults, Fam.store.get(key)),
      set(patch) { Fam.store.set(key, Object.assign({}, defaults, Fam.store.get(key), patch)); },
    };
  };

  // Registers a viewer, naming this file in the error when the registry (files-01) is missing.
  kit.register = function register(def) {
    if (!files.registry) { console.error('files-03: registry (files-01) is not loaded; viewer ' + def.id + ' skipped'); return; }
    files.registry.register(def);
  };

  // Preview / Source. `draw(ctx, host, file, opts)` renders the rendered view and may return a handle. SC-31 shows
  // the two side by side itself by mounting this viewer twice.
  kit.mountViews = function mountViews(ctx, host, record, opts, draw) {
    const file = kit.complete(record);
    const root = h('div', { class: 'fv-root' });
    host.append(root);
    const handle = opts.view === 'source' ? files.registry.renderSource(ctx, root, file, opts) : draw(ctx, root, file, opts);
    return {
      detected: opts.view === 'source' || !handle ? undefined : handle.detected,
      cleanup() { if (handle && typeof handle.cleanup === 'function') handle.cleanup(); },
    };
  };

  // ---- file lookup and screen actions (used by SC-33, SC-36, SC-63, SC-69, SC-70) ------------------------------------
  // The seed node of a file record carries what the record drops: meta (page count, entries, tables...) and generator.

  const ops = () => files.fileOps;
  const nodeOf = (file) => (Fam.store.get('files.' + file.projectId) || []).find((n) => n.path === (file.relPath || file.path)) || {};

  kit.metaOf = (file) => file.meta || nodeOf(file).meta || {};

  // A file record from the preview (files-06) has no `generator`; the seed node does. Returns the same object when
  // nothing is missing, else one stable copy per record (the content source is memoised per object).
  const completed = new WeakMap();
  kit.complete = function complete(file) {
    if (file.generator !== undefined) return file;
    const generator = nodeOf(file).generator;
    if (generator === undefined) return file;
    if (!completed.has(file)) completed.set(file, Object.assign({}, file, { generator }));
    return completed.get(file);
  };

  // The file record for route params {ownerId, pathB64} joined with its seed content, generator and meta; null if unknown.
  kit.fileOf = function fileOf(params) {
    const path = params.pathB64 ? Fam.b64.decode(params.pathB64) : params.path;
    const record = path ? ops().recordOf(params.ownerId, path) : null;
    if (!record) return null;
    const node = nodeOf(record);
    return Object.assign({ ownerId: params.ownerId }, record, { content: node.content, generator: node.generator, meta: node.meta, readOnly: node.readOnly });
  };

  const saveToPhone = (file, mime) => Fam.ui.open('SC-79', { mode: 'save', fileName: file.name, sizeBytes: kit.size(file), mime }).closed.then((res) => {
    if (res && res.saved) Fam.ui.toast({ text: 'Saved ' + Fam.text.safe(res.fileName) + ' to ' + res.folder });
  });
  const copyPath = (file) => ops().copyText(file.path).then((ok) => Fam.ui.toast({ text: ok ? 'Path copied' : 'Could not copy the path' }));

  function mentionInChat(file) {
    const targets = ops().mentionTargets(file.ownerId);
    if (targets.length === 0) { Fam.ui.toast({ text: 'Start a session in this project to mention a file.' }); return; }
    ops().mention(targets[0].sessionId, file);
    Fam.ui.toast({ text: 'Added @' + Fam.text.safe(file.relPath) + ' to the message' });
  }

  // App bar action shared by the file screens: one ⋮ menu with Save to phone, Copy path, Mention in chat (and Details). No
  // extra icons beside it (Addendum R1). `details()` (optional) returns [[label, value]] rows for the Details item, where
  // compact screens keep what the body no longer shows.
  kit.saveToPhone = saveToPhone;
  kit.screenActions = (file, mime, details) => [{
    icon: 'kebab-vertical', label: 'More actions',
    menu: [
      { icon: 'save-as', label: 'Save to phone', onClick: () => saveToPhone(file, mime || 'application/octet-stream') },
      { icon: 'copy', label: 'Copy path', onClick: () => copyPath(file) },
      { icon: 'mention', label: 'Mention in chat', onClick: () => mentionInChat(file) },
    ].concat(details ? [kit.detailsAction(details)] : []),
  }];

  kit.detailsAction = (rows) => ({
    icon: 'info', label: 'Details',
    onClick: () => Fam.ui.sheet({ title: 'Details', body: h('dl', { class: 'fv-facts' }, rows().map(([k, v]) => h('div', null, h('dt', null, k), h('dd', null, Fam.text.safe(String(v)))))) }),
  });

  // A two-option view switch for the editors: a 28 dp segmented control in the app bar from 400 dp, below that an app
  // bar icon toggle. o: {items:[{id,label,icon}], value, label, onChange(id)}. `actions()` gives the toggle for narrow
  // windows (call it from the screen's action list); `set(id)` changes the value without calling onChange.
  kit.viewSwitch = function viewSwitch(ctx, o) {
    let value = o.value;
    const seg = Fam.ui.segmented({ label: o.label, items: o.items, value, onChange: (id) => { value = id; o.onChange(id); } });
    seg.classList.add('fv-switch', 'fv-appbar-switch');
    const narrow = () => ctx.layout.get().width < SWITCH_ICON_BELOW_DP;
    // The segmented control sits in the 48 dp app bar before the action icons (decision #66: no second bar row).
    const paint = () => {
      if (narrow()) { seg.remove(); return; }
      if (!seg.isConnected) ctx.appbar.insertBefore(seg, ctx.appbar.querySelector('.fam-appbar__actions'));
    };
    paint();
    ctx.onLayout(paint);
    return {
      narrow,
      actions() {
        if (!narrow()) return [];
        const next = o.items.find((i) => i.id !== value);
        return [{ icon: next.icon, label: 'Show ' + next.label.toLowerCase(), onClick: () => { value = next.id; seg.setValue(value); o.onChange(value); } }];
      },
    };
  };

  // ---- edit session (SC-33, SC-63): dirty marker, Save with a simulated 600 ms write, unsaved-changes guard ------------
  const SAVE_DELAY_MS = 600;

  // o: {text() -> current text, changeNote() -> sentence after a save, committed(text), editable? (false: no Save icon), leading?() -> actions shown after
  // Save, details?() -> rows for the Details item}. Returns {setDirty, isDirty, save, refreshActions}.
  kit.editSession = function editSession(ctx, file, o) {
    let dirty = false;
    let saving = false;
    const paint = () => ctx.setTitle((dirty ? '\u2022 ' : '') + Fam.text.safe(file.name));
    const persist = (text) => Fam.store.update('files.' + file.projectId, (nodes) => (nodes || []).map((n) => (
      n.path === file.relPath ? Object.assign({}, n, { content: text, size: new TextEncoder().encode(text).length, mtime: Fam.clock.now() }) : n)));
    function save() {
      if (!dirty) { Fam.ui.toast({ text: 'No changes to save' }); return Promise.resolve(true); }
      if (saving) return Promise.resolve(false);
      saving = true;
      ctx.announce('Saving', 'polite');
      return new Promise((resolve) => {
        ctx.after(SAVE_DELAY_MS, () => {
          const text = o.text();
          persist(text);
          o.committed(text);
          saving = false;
          dirty = false;
          paint();
          Fam.ui.toast({ text: o.changeNote() });
          resolve(true);
        });
      });
    }
    function confirmLeave() {
      if (!dirty) return true;
      return Fam.ui.open('SC-34', { name: file.name }).closed.then((choice) => (choice === 'save' ? save() : choice === 'discard'));
    }
    const saveAction = o.editable === false ? [] : [{ icon: 'save', label: 'Save', onClick: save }];
    const refreshActions = () => ctx.setActions(saveAction.concat(o.leading ? o.leading() : [], kit.screenActions(file, undefined, o.details)));
    refreshActions();
    ctx.guardBack(confirmLeave);
    paint();
    return { isDirty: () => dirty, save, refreshActions, setDirty(value) { if (dirty !== value) { dirty = value; paint(); } } };
  };

  // Standard states (SPEC 0.3) for the file screens, driven by the panel's Force state. Returns true when it drew a state
  // into `host` instead of the content; the offline banner is added and the content still shows (files are cached).
  kit.gate = function gate(host, file, retry) {
    const force = Fam.store.get('ui.forceState') || 'auto';
    const empty = force === 'empty' || kit.size(file) === 0;
    if (force === 'loading') host.append(Fam.ui.skeleton({ rows: 6 }));
    else if (force === 'error') {
      host.append(Fam.ui.emptyState({ icon: 'error', title: 'Could not read this file', text: 'The computer did not answer. Check the connection, then try again.', actions: [{ label: 'Retry', variant: 'filled', onClick: retry }] }));
    } else if (empty) host.append(Fam.ui.emptyState({ icon: 'file', title: 'This file is empty', text: 'It has no bytes to show.' }));
    else if (force === 'offline' || force === 'reconnecting') host.append(kit.notice('info', 'Files need a connection. This is the copy opened earlier.', 'Offline'));
    return force === 'loading' || force === 'error' || empty;
  };

  // Shown by the file screens when the file cannot be found.
  kit.missing = () => Fam.ui.emptyState({ icon: 'file', title: 'File not found', text: 'It may have been moved or deleted on the computer.' });

  // ---- virtualised read-only table -----------------------------------------------------------------------------------
  // o: {label, columns:[string], rowCount, cell(row, col) -> string, numbered?, template?, width?, disposer}. Only the
  // rows in view (plus a buffer) exist in the DOM: O(visible rows x columns) per scroll, O(1) memory in the row count.
  // `template` is a CSS grid-template-columns value and `width` the matching row width (both optional).
  // `lead` is a node placed above the header inside the scroller. `rowClass(i)` adds a class to a row; `cellNode(i, c)` builds a whole cell element (editors); `role` may be 'grid'.
  // The returned element has scrollToRow(index), ensureRowVisible(index), pageRows() and repaint().

  kit.virtualTable = function virtualTable(o) {
    const numbered = o.numbered !== false;
    let n = o.rowCount;
    const endClass = (c) => (o.alignEnd && o.alignEnd[c] ? ' fv-vt-end' : '');
    const cellRole = o.role === 'grid' ? 'gridcell' : 'cell';
    const cell = (i, c) => (o.cellNode ? o.cellNode(i, c) : h('div', { class: 'fv-vt-cell' + endClass(c), role: cellRole }, Fam.text.safe(o.cell(i, c))));
    const head = h('div', { class: 'fv-vt-row fv-vt-head', role: 'row', aria: { rowindex: 1 } },
      numbered ? h('div', { class: 'fv-vt-cell fv-vt-num', role: 'columnheader', aria: { label: 'Row' } }, '#') : null,
      o.columns.map((c, ci) => h('div', { class: 'fv-vt-cell' + endClass(ci), role: 'columnheader' }, Fam.text.safe(c))));
    const body = h('div', { class: 'fv-vt-body', role: 'rowgroup' });
    const probe = h('div', { class: 'fv-vt-probe', aria: { hidden: 'true' } });
    let rowH = 0;
    let first = -1;
    let last = -1;

    const rowEl = (i) => h('div', { class: ['fv-vt-row', i % 2 ? 'fv-vt-odd' : '', o.rowClass ? o.rowClass(i) : ''], role: 'row', aria: { rowindex: i + 2 }, style: 'top:' + i * rowH + 'px' },
      numbered ? h('div', { class: 'fv-vt-cell fv-vt-num', role: 'rowheader' }, String(i + 1)) : null,
      o.columns.map((_, c) => cell(i, c)));

    const paint = () => {
      if (!rowH) return;
      const a = Math.max(0, Math.floor(table.scrollTop / rowH) - VT_BUFFER_ROWS);
      const b = Math.min(n - 1, Math.ceil((table.scrollTop + table.clientHeight) / rowH) + VT_BUFFER_ROWS);
      if (a === first && b === last) return;
      first = a;
      last = b;
      const frag = document.createDocumentFragment();
      for (let i = a; i <= b; i += 1) frag.append(rowEl(i));
      body.replaceChildren(frag);
    };
    const measure = () => {
      const px = probe.getBoundingClientRect().height;
      if (px && px !== rowH) { rowH = px; body.style.height = n * rowH + 'px'; first = -1; last = -1; }
      paint();
    };

    const table = h('div', {
      class: ['fv-vt', numbered ? '' : 'fv-vt-plain'], role: o.role || 'table', tabindex: '0',
      aria: { label: o.label, rowcount: n + 1, colcount: o.columns.length + (numbered ? 1 : 0) },
      style: '--fv-cols:' + o.columns.length + (o.template ? ';--fv-template:' + o.template + ';--fv-row-w:' + o.width : ''),
      on: { scroll: paint },
    }, o.lead || null, head, body, probe);
    table.scrollToRow = (index) => { table.scrollTop = Math.max(0, index) * rowH; };
    table.repaint = () => { first = -1; last = -1; paint(); };
    // Changes the number of rows (a tree that expands or collapses) and redraws. O(visible rows).
    table.setRowCount = (count) => {
      n = count;
      body.style.height = n * rowH + 'px';
      table.setAttribute('aria-rowcount', String(n + 1));
      table.repaint();
    };
    // Scrolls just enough to show row `index` below the sticky header.
    table.ensureRowVisible = (index) => {
      const top = (index + 1) * rowH;
      if (top < table.scrollTop + rowH) table.scrollTop = index * rowH;
      else if (top + rowH > table.scrollTop + table.clientHeight) table.scrollTop = top + rowH - table.clientHeight;
      table.repaint();
    };
    table.pageRows = () => Math.max(1, Math.floor(table.clientHeight / rowH) - 1);
    o.disposer.observe(table, measure);
    return table;
  };

  // Column widths that fit the content (Addendum vx-files 17): the longest label or cell of the first FIT_SAMPLE_ROWS rows,
  // clamped to FIT_MIN_PX..FIT_MAX_PX. Returns the {template, width} options of virtualTable (the row-number column keeps
  // --fv-num-w). O(sample rows x columns).
  kit.fitColumns = function fitColumns(labels, rows) {
    const widths = labels.map((label, c) => {
      const longest = rows.slice(0, FIT_SAMPLE_ROWS).reduce((max, r) => Math.max(max, Array.from(r[c] || '').length), 0);
      const chars = Math.max(Array.from(label).length * FIT_HEAD_FACTOR, longest);
      return Math.min(FIT_MAX_PX, Math.max(FIT_MIN_PX, Math.ceil(chars * FIT_CHAR_PX + FIT_CELL_PAD_PX)));
    });
    return { template: 'var(--fv-num-w) ' + widths.map((w) => w + 'px').join(' '), width: 'calc(var(--fv-num-w) + ' + widths.reduce((a, b) => a + b, 0) + 'px)' };
  };

  // ---- CSV / TSV ---------------------------------------------------------------------------------------------------

  const stripBom = (text) => (text.charCodeAt(0) === 0xfeff ? text.slice(1) : text);

  function countOutsideQuotes(line, delimiter) {
    let inQuotes = false;
    let count = 0;
    for (let i = 0; i < line.length; i += 1) {
      const c = line[i];
      if (c === '"') inQuotes = !inQuotes;
      else if (c === delimiter && !inQuotes) count += 1;
    }
    return count;
  }

  // Delimiter sniffing over the first lines. A delimiter qualifies when every line holds the same non-zero count
  // outside quotes. Candidates are tried in order, so a tie picks the first (comma). O(lines x line length).
  kit.sniffDelimiter = function sniffDelimiter(text, candidates, maxLines, minLines) {
    const lines = stripBom(text).split(/\r\n|\n|\r/).filter((l) => l !== '').slice(0, maxLines);
    if (lines.length < minLines) return null;
    const fits = candidates.map((delimiter) => ({ delimiter, count: countOutsideQuotes(lines[0], delimiter) }))
      .filter((c) => c.count > 0 && lines.every((l) => countOutsideQuotes(l, c.delimiter) === c.count));
    if (fits.length === 0) return null;
    return { delimiter: fits[0].delimiter, columns: fits[0].count + 1, tie: fits.length > 1 };
  };

  // RFC 4180 style parser: quotes only open at a field start, "" is a quote, CR/LF/CRLF end rows, blank lines are
  // skipped, ragged rows are kept. Cells are never evaluated. `spans[r][c]` is the [start, end) range of the raw field in
  // the BOM-stripped text, so an editor can change one field and keep every other byte. O(n) in the text length.
  kit.parseDelimited = function parseDelimited(text, delimiter) {
    const rows = [];
    const spans = [];
    let row = [];
    let rowSpans = [];
    let field = '';
    let fieldStart = 0;
    let inQuotes = false;
    let fieldQuoted = false;
    let quoted = false;
    let eol = null;
    const endField = (at) => { row.push(field); rowSpans.push([fieldStart, at]); field = ''; fieldQuoted = false; };
    const endRow = (at) => {
      if (row.length > 0 || field !== '' || fieldQuoted) { endField(at); rows.push(row); spans.push(rowSpans); }
      row = [];
      rowSpans = [];
      field = '';
      fieldQuoted = false;
    };
    const src = stripBom(text);
    for (let i = 0; i < src.length; i += 1) {
      const c = src[i];
      if (inQuotes) {
        if (c !== '"') field += c;
        else if (src[i + 1] === '"') { field += '"'; i += 1; } else inQuotes = false;
      } else if (c === '"' && field === '' && !fieldQuoted) { inQuotes = true; fieldQuoted = true; quoted = true; }
      else if (c === delimiter) { endField(i); fieldStart = i + 1; }
      else if (c === '\n' || c === '\r') {
        const crlf = c === '\r' && src[i + 1] === '\n';
        if (eol === null) eol = crlf ? 'CRLF' : (c === '\r' ? 'CR' : 'LF');
        endRow(i);
        if (crlf) i += 1;
        fieldStart = i + 1;
      } else field += c;
    }
    endRow(src.length);
    return { rows, spans, quoted, eol: eol || 'LF', unterminated: inQuotes };
  };

  const NEEDS_QUOTES = /["\r\n]|^\s|\s$/;
  // The raw text of an edited field: quoted when the value needs it (delimiter, quote, line break, edge spaces) or the
  // field was quoted before; quotes inside are doubled. A leading "=" stays as typed (cells are display-only).
  kit.encodeCell = function encodeCell(value, delimiter, wasQuoted) {
    const needs = wasQuoted || value.indexOf(delimiter) >= 0 || NEEDS_QUOTES.test(value);
    return needs ? '"' + value.replace(/"/g, '""') + '"' : value;
  };

  // New text with only the edited fields replaced. edits: [{span:[start,end], raw}] (any order). O(n + e log e).
  kit.applyEdits = function applyEdits(text, edits) {
    const sorted = edits.slice().sort((a, b) => b.span[0] - a.span[0]);
    return sorted.reduce((out, e) => out.slice(0, e.span[0]) + e.raw + out.slice(e.span[1]), text);
  };

  // Spreadsheet-style column letters: 0 -> A, 25 -> Z, 26 -> AA.
  kit.columnLetters = function columnLetters(index) {
    let n = index;
    let out = '';
    do { out = String.fromCharCode(65 + (n % LETTERS)) + out; n = Math.floor(n / LETTERS) - 1; } while (n >= 0);
    return out;
  };

  function csvModel(text, delimiterPref, hasHeader) {
    const sniffed = kit.sniffDelimiter(text, CSV_VIEW_DELIMS, CSV_SNIFF_LINES, 1);
    const auto = sniffed ? sniffed.delimiter : ',';
    const delimiter = delimiterPref === 'auto' ? auto : delimiterPref;
    const parsed = kit.parseDelimited(text, delimiter);
    const columns = parsed.rows.reduce((max, r) => Math.max(max, r.length), 0);
    const labels = Array.from({ length: columns }, (_, c) => (hasHeader && parsed.rows[0] && parsed.rows[0][c]) || (hasHeader ? 'Column ' + (c + 1) : kit.columnLetters(c)));
    const dataStart = hasHeader ? 1 : 0;
    return {
      delimiter, auto, tie: Boolean(sniffed && sniffed.tie && delimiterPref === 'auto'), parsed, columns, labels, dataStart,
      rowCount: Math.max(0, parsed.rows.length - dataStart),
    };
  }

  kit.csvModel = csvModel;
  kit.csvFormatLabel = (m) => [DELIM_NAMES[m.delimiter][0].toUpperCase() + DELIM_NAMES[m.delimiter].slice(1), m.parsed.quoted ? 'quoted' : 'unquoted', m.parsed.eol].join(' \u00b7 ');

  const csvSummary = (m) => [
    kit.count(m.columns, 'column'), kit.count(m.rowCount, 'row'), DELIM_NAMES[m.delimiter], m.parsed.quoted ? 'quoted' : 'unquoted', m.parsed.eol,
  ];

  // Quiet notes join the status line; only a real problem (an unclosed quote) stays a banner.
  function csvStatus(m, truncated) {
    return csvSummary(m).concat(
      m.tie ? 'comma and semicolon both fit' : null,
      truncated ? 'first ' + Fam.format.bytes(CSV_READ_LIMIT_BYTES) + ' only' : null,
      m.rowCount > CSV_EDIT_ROW_LIMIT ? 'Read-only' : null,
      m.rowCount > CSV_EDIT_ROW_LIMIT ? 'files above ' + kit.num(CSV_EDIT_ROW_LIMIT) + ' rows cannot be edited' : null,
    );
  }

  kit.csvStatus = csvStatus;
  const csvWarnings = (m) => (m.parsed.unterminated ? [kit.notice('warning', 'A quoted value is not closed. Showing what could be read.')] : []);

  function drawCsv(ctx, host, file, opts) {
    const src = files.source(file);
    if (!src.isText) {
      host.append(kit.notice('error', 'This file is not text, so it cannot be read as a table.'));
      return null;
    }
    const read = src.text(CSV_READ_LIMIT_BYTES);
    const prefs = kit.prefs('csv', file, { delimiter: 'auto', header: true });
    const disposer = kit.disposer();
    const out = h('div', { class: 'fv-csv-out' });
    const status = kit.statusLine();
    const draw = () => {
      const p = prefs.get();
      const m = csvModel(read.text, p.delimiter, p.header);
      Fam.clear(out);
      if (m.parsed.rows.length === 0) {
        status.set([]);
        out.append(Fam.ui.emptyState({ icon: 'table', title: 'Empty file', text: 'There are no rows to show.' }));
        return;
      }
      status.set(csvStatus(m, read.truncated));
      out.append(...csvWarnings(m), kit.virtualTable({
        label: 'Contents of ' + file.name, columns: m.labels, rowCount: m.rowCount, disposer,
        ...kit.fitColumns(m.labels, m.parsed.rows.slice(m.dataStart, m.dataStart + FIT_SAMPLE_ROWS)),
        cell: (i, c) => m.parsed.rows[i + m.dataStart][c] || '',
      }));
    };
    const initial = prefs.get();
    const delimiterSelect = Fam.ui.select({
      label: 'Delimiter', value: initial.delimiter, icon: 'table',
      options: [{ value: 'auto', label: 'Auto', icon: 'search' }].concat(CSV_VIEW_DELIMS.map((d) => ({ value: d, label: DELIM_NAMES[d][0].toUpperCase() + DELIM_NAMES[d].slice(1) }))),
      onChange: (value) => { prefs.set({ delimiter: value }); draw(); },
    });
    const headerToggle = kit.toggleChip({ label: 'Header row', pressed: initial.header, onChange: (value) => { prefs.set({ header: value }); draw(); } });
    kit.fill(host);
    host.append(kit.toolbar('Table options', delimiterSelect.el, headerToggle), out, status);
    draw();
    const m0 = csvModel(read.text, initial.delimiter, initial.header);
    return {
      cleanup: disposer.dispose,
      detected: 'CSV, ' + kit.count(m0.columns, 'column') + ', ' + DELIM_NAMES[m0.delimiter] + ', ' + m0.parsed.eol,
    };
  }

  // A delimited sample qualifies when 3+ lines have the same count of comma, semicolon or tab outside quotes.
  // The last line of a cut sample is dropped. Pipes are left to Markdown tables (View as CSV still offers them).
  function sniffCsv(sample) {
    if (!sample.isText || !sample.text) return null;
    const trimmed = sample.text.trimStart();
    if (/^[{[<#]/.test(trimmed)) return null;
    const cut = sample.size > SNIFF_SAMPLE_BYTES ? sample.text.replace(/[^\r\n]*$/, '') : sample.text;
    const found = kit.sniffDelimiter(cut, CSV_AUTO_SNIFF, CSV_SNIFF_LINES, CSV_MIN_SNIFF_LINES);
    if (!found) return null;
    return { family: 'csv', label: 'CSV, ' + kit.count(found.columns, 'column'), score: found.columns > 2 ? 0.85 : 0.6 };
  }

  kit.register({
    id: 'csv', title: 'CSV table', restriction: R.RENDER, views: VIEWS_TABLE, sniff: sniffCsv,
    render: (ctx, host, file, opts) => kit.mountViews(ctx, host, file, opts, drawCsv),
  });

  // ---- HTML: static preview ----------------------------------------------------------------------------------------
  // Defence in depth: (1) the markup is parsed in an inert document and stripped of anything that runs, loads or
  // navigates; (2) a CSP meta forbids every fetch; (3) the iframe sandbox has no allow-* tokens (no scripts, no
  // same-origin, no forms, no popups, no top navigation). JavaScript is never offered (DEC-13).

  const HTML_CSP = "default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src data:; form-action 'none'; base-uri 'none'";
  const BLOCKED_TAGS = new Set(['script', 'iframe', 'frame', 'frameset', 'object', 'embed', 'applet', 'base', 'link', 'foreignobject', 'use', 'animate', 'set']);
  const RESOURCE_ATTRS = new Set(['src', 'srcset', 'poster', 'background', 'data']);
  const URL_ATTRS = new Set(['href', 'xlink:href', 'action', 'formaction', 'ping', 'cite', 'target'].concat(Array.from(RESOURCE_ATTRS)));
  const SAFE_DATA_IMAGE = /^data:image\/(?:png|jpeg|gif|webp);/i;
  const CSS_IMPORT = /@import[^;]*;?/gi;
  const CSS_URL = /url\(\s*(['"]?)(?!data:image\/(?:png|jpeg|gif|webp);)[^)]*\)/gi;

  function cleanCss(css, onBlock) {
    return css.replace(CSS_IMPORT, () => { onBlock(); return ''; }).replace(CSS_URL, () => { onBlock(); return 'none'; });
  }

  function cleanAttributes(el, onBlock) {
    Array.from(el.attributes).forEach((attr) => {
      const name = attr.name.toLowerCase();
      if (name.indexOf('on') === 0) { el.removeAttribute(attr.name); return; }
      if (name === 'style') { el.setAttribute('style', cleanCss(attr.value, onBlock)); return; }
      if (!URL_ATTRS.has(name)) return;
      const keep = el.localName === 'img' && name === 'src' && SAFE_DATA_IMAGE.test(attr.value.trim());
      if (keep) return;
      if (RESOURCE_ATTRS.has(name)) onBlock();
      el.removeAttribute(attr.name);
    });
  }

  // Returns {html, blocked}: a self-contained document that cannot run, load or navigate. O(nodes + attributes).
  kit.sanitiseHtml = function sanitiseHtml(source) {
    const doc = new DOMParser().parseFromString(source, 'text/html');
    let blocked = 0;
    const onBlock = () => { blocked += 1; };
    doc.querySelectorAll('meta[http-equiv]').forEach((el) => el.remove());
    doc.querySelectorAll('*').forEach((el) => {
      if (BLOCKED_TAGS.has(el.localName.toLowerCase())) { if (el.localName !== 'base') onBlock(); el.remove(); return; }
      if (el.localName === 'style') el.textContent = cleanCss(el.textContent, onBlock);
      cleanAttributes(el, onBlock);
    });
    const csp = doc.createElement('meta');
    csp.setAttribute('http-equiv', 'Content-Security-Policy');
    csp.setAttribute('content', HTML_CSP);
    const base = doc.createElement('style');
    base.textContent = 'html{background:Canvas;color:CanvasText}a{pointer-events:none}';
    doc.head.prepend(base);
    doc.head.prepend(csp);
    return { html: '<!doctype html>' + doc.documentElement.outerHTML, blocked };
  };

  // A sandboxed preview of HTML source. update(source) re-renders and returns the number of blocked items.
  kit.previewFrame = function previewFrame(title) {
    const frame = h('iframe', { class: 'fv-html-frame', sandbox: '', referrerpolicy: 'no-referrer', title });
    return {
      el: h('div', { class: 'fv-paper fv-html' }, frame),
      update(source) {
        const { html, blocked } = kit.sanitiseHtml(source);
        frame.srcdoc = html;
        return blocked;
      },
    };
  };
  kit.previewStatus = (blocked) => ['Scripts off', 'Network off'].concat(blocked > 0 ? [kit.count(blocked, 'item') + ' blocked'] : []).join(' \u00b7 ');

  function drawHtml(ctx, host, file) {
    const src = files.source(file);
    if (!src.isText) {
      host.append(kit.notice('error', 'This file is not text, so it cannot be shown as a page.'));
      return null;
    }
    const preview = kit.previewFrame('Preview of ' + Fam.text.safe(file.name));
    const blocked = preview.update(src.text(HTML_RENDER_LIMIT_BYTES).text);
    kit.fill(host);
    host.append(preview.el, kit.statusLine([kit.previewStatus(blocked)]));
    return { detected: 'HTML, scripts off' };
  }

  function renderHtml(ctx, host, file, opts) {
    if (opts.view !== 'source' && kit.size(file) > HTML_RENDER_LIMIT_BYTES) {
      const note = kit.notice('info', 'This page is over ' + Fam.format.bytes(HTML_RENDER_LIMIT_BYTES) + ', so only the source is shown.');
      host.append(note);
      return files.registry.renderSource(ctx, host, file, Object.assign({}, opts, { view: 'source' }));
    }
    return kit.mountViews(ctx, host, file, opts, drawHtml);
  }

  const HTML_HEAD = /^<!doctype\s+html|^<html[\s>]|<(?:head|body)[\s>]/i;
  const SVG_START = /^(?:<\?xml[^>]*\?>\s*)?(?:<!--[\s\S]*?-->\s*)*(?:<!doctype\s+svg[^>]*>\s*)?<svg[\s>]/i;
  const SNIFF_HEAD_CHARS = 1024;

  kit.register({
    id: 'html', title: 'HTML page', restriction: R.RENDER, views: VIEWS_PREVIEW,
    sniff(sample) {
      if (!sample.isText || !sample.text) return null;
      const head = sample.text.slice(0, SNIFF_HEAD_CHARS).trimStart();
      return !SVG_START.test(head) && HTML_HEAD.test(head) ? { family: 'html', label: 'HTML', score: 0.9 } : null;
    },
    render: renderHtml,
  });

  // ---- SVG: a safe static image -------------------------------------------------------------------------------------
  // The text is drawn through <img src="data:image/svg+xml">: the browser never runs scripts or loads external files
  // for an SVG used as an image.

  function parseSvg(text) {
    const doc = new DOMParser().parseFromString(text, 'image/svg+xml');
    const err = doc.querySelector('parsererror');
    if (err || doc.documentElement.localName !== 'svg') {
      return { error: Fam.text.truncate((err ? err.textContent : 'The root element is not <svg>.').trim().split('\n')[0], SVG_ERROR_MAX_CHARS) };
    }
    const root = doc.documentElement;
    const box = (root.getAttribute('viewBox') || '').trim().split(/[\s,]+/).map(Number);
    const hasBox = box.length === 4 && box.every(Number.isFinite) && box[2] > 0 && box[3] > 0;
    const title = doc.querySelector('title');
    return {
      width: hasBox ? box[2] : parseFloat(root.getAttribute('width')) || SVG_FALLBACK_W,
      height: hasBox ? box[3] : parseFloat(root.getAttribute('height')) || SVG_FALLBACK_H,
      title: title ? title.textContent.trim() : '',
    };
  }

  function drawSvg(ctx, host, file) {
    const src = files.source(file);
    const text = src.isText ? src.text().text : '';
    const info = parseSvg(text);
    if (info.error) {
      host.append(kit.notice('error', info.error, 'This SVG cannot be drawn'), Fam.ui.emptyState({ icon: 'file-media', title: 'No picture', text: 'Switch to Source to read the file.' }));
      return null;
    }
    const img = h('img', {
      class: 'fv-svg-img', alt: info.title || 'Drawing from ' + Fam.text.safe(file.name),
      src: 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(text), style: 'aspect-ratio:' + info.width + ' / ' + info.height,
    });
    const dims = Math.round(info.width) + ' \u00d7 ' + Math.round(info.height);
    kit.fill(host);
    host.append(
      h('div', { class: 'fv-paper fv-svg' }, img),
      kit.statusLine(['SVG', dims, kit.sizeLabel(file), 'Scripts and linked files are never run or loaded']),
    );
    return { detected: 'SVG, ' + dims };
  }

  kit.register({
    id: 'svg', title: 'SVG image', restriction: R.RENDER, views: VIEWS_PREVIEW,
    sniff(sample) {
      if (!sample.isText || !sample.text) return null;
      return SVG_START.test(sample.text.slice(0, SNIFF_HEAD_CHARS).trimStart()) ? { family: 'svg', label: 'SVG image', score: 0.95 } : null;
    },
    render: (ctx, host, file, opts) => kit.mountViews(ctx, host, file, opts, drawSvg),
  });

}(window.Fam = window.Fam || {}));
