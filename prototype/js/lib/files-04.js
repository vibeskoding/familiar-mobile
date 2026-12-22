(function (Fam) {
  'use strict';
  // files-04 (owner b12-viewers-b): PDF (simulated pages), audio/video (fake timeline), SQLite (read-only table
  // browser) and font sample viewers. All content is fake: pages, playback and rows are generated, nothing is decoded.
  const h = Fam.h;
  const files = (Fam.lib.files = Fam.lib.files || {});
  const kit = files.kit;
  const R = files.RESTRICTION;

  // ---- deterministic pseudo-random numbers (fake rows, page bars, waveform) ---------------------------------------

  const UINT32 = 4294967296;
  const MIX_ADD = 0x6d2b79f5;
  // Pure function of an integer seed (one mulberry32 step): the same input always gives the same value in [0, 1),
  // and neighbouring seeds are uncorrelated.
  function unit(seed) {
    let t = (seed + MIX_ADD) | 0;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / UINT32;
  }
  const hashText = (text) => Array.from(text).reduce((acc, ch) => (Math.imul(acc, 31) + ch.charCodeAt(0)) >>> 0, 7);
  kit.unit = unit;
  kit.hashText = hashText;

  const metaOf = kit.metaOf;

  function stateNotice(host, icon, title, text) {
    host.append(Fam.ui.emptyState({ icon, title, text }));
  }

  // ---- PDF ---------------------------------------------------------------------------------------------------------

  const PDF_DEFAULT_PAGES = 3;
  const PDF_BARS_PER_PAGE = 14;
  const PDF_BAR_MIN_PCT = 35;
  const PDF_BAR_SPAN_PCT = 60;
  const PDF_HEADING_PCT = 45;

  kit.pageBars = (page) => Array.from({ length: PDF_BARS_PER_PAGE }, (_, i) => (i === 0 ? PDF_HEADING_PCT : Math.round(PDF_BAR_MIN_PCT + unit(page * 97 + i) * PDF_BAR_SPAN_PCT)));
  kit.clampPage = (page, pages) => Math.min(Math.max(1, page), pages);

  function pdfProblem(meta) {
    if (meta.encrypted) return 'This PDF is password protected.';
    if (meta.truncated) return 'This PDF ends too early to be read.';
    if (meta.malformed) return 'This PDF is damaged.';
    return null;
  }

  function drawPdf(ctx, host, file) {
    const meta = metaOf(file);
    const problem = pdfProblem(meta);
    if (problem) { stateNotice(host, 'file-pdf', 'Cannot open this PDF', problem + ' Use View as to see the info and hex.'); return null; }
    const pages = meta.pages || PDF_DEFAULT_PAGES;
    const prefs = kit.prefs('pdf', file, { page: 1 });
    let page = kit.clampPage(prefs.get().page, pages);
    const status = h('span', { class: 'fv-pdf-status', role: 'status' });
    const sheet = h('div', { class: 'fv-paper fv-pdf-page', role: 'img' });
    const prev = Fam.ui.iconButton({ icon: 'chevron-left', label: 'Previous page', onClick: () => go(page - 1) });
    const next = Fam.ui.iconButton({ icon: 'chevron-right', label: 'Next page', onClick: () => go(page + 1) });
    const stage = h('div', {
      class: 'fv-pdf-stage', tabindex: '0', role: 'group', aria: { label: 'Pages of ' + Fam.text.safe(file.name) },
      on: { keydown: (e) => pageKey(e) },
    }, sheet);

    function pageKey(e) {
      const delta = { PageDown: 1, ArrowRight: 1, PageUp: -1, ArrowLeft: -1 }[e.key];
      if (delta) { e.preventDefault(); go(page + delta); }
    }
    function go(target) {
      page = kit.clampPage(target, pages);
      prefs.set({ page });
      draw();
    }
    function draw() {
      Fam.clear(sheet);
      sheet.setAttribute('aria-label', 'Page ' + page + ' of ' + pages + ', simulated');
      sheet.append(h('p', { class: 'fv-pdf-title' }, Fam.text.safe(file.name) + ' \u00b7 page ' + page),
        ...kit.pageBars(page).map((pct) => h('span', { class: 'fv-pdf-line', style: 'width:' + pct + '%' })));
      status.textContent = 'Page ' + page + ' of ' + pages;
      prev.disabled = page === 1;
      next.disabled = page === pages;
    }
    kit.fill(host);
    host.append(kit.toolbar('Pages', prev, status, next), stage, kit.statusLine(['Pages are simulated in this prototype']));
    draw();
    return { detected: 'PDF, ' + kit.count(pages, 'page') };
  }

  kit.register({
    id: 'pdf', title: 'PDF pages', restriction: R.RENDER, views: [],
    signatures: [{ family: 'pdf', label: 'PDF document', bytes: '%PDF-' }],
    render: (ctx, host, file, opts) => kit.mountViews(ctx, host, file, opts, drawPdf),
  });

  // ---- audio and video (fake timeline) -----------------------------------------------------------------------------
  // Playback is a position that advances on the simulated clock; nothing is decoded or played.

  const MEDIA_TICK_MS = 250;
  const MEDIA_SKIP_MS = 10000;
  const MEDIA_SEEK_STEP_MS = 100;
  const MEDIA_DEFAULT_SEC = { video: 42, audio: 3 };
  const MEDIA_WAVE_BARS = 48;
  const MEDIA_WAVE_MIN_PCT = 15;
  const MEDIA_WAVE_SPAN_PCT = 85;
  const VIDEO_FPS = 24;
  const MS_PER_SEC = 1000;

  kit.advance = (pos, deltaMs, durationMs) => Math.min(durationMs, Math.max(0, pos + deltaMs));
  const mediaKind = (file, opts) => metaOf(file).kind || (/video|MP4|Matroska/i.test(opts.detection.label) ? 'video' : 'audio');

  function waveform(file) {
    const seed = hashText(file.path || file.name);
    return h('div', { class: 'fv-wave', aria: { hidden: 'true' } },
      Array.from({ length: MEDIA_WAVE_BARS }, (_, i) => h('span', { class: 'fv-wave-bar', style: 'height:' + Math.round(MEDIA_WAVE_MIN_PCT + unit(seed + i) * MEDIA_WAVE_SPAN_PCT) + '%' })));
  }

  function drawMedia(ctx, host, file, opts) {
    const meta = metaOf(file);
    if (meta.unsupported) { stateNotice(host, 'file-media', 'Not supported on this device', 'This phone has no decoder for the codec in this file.'); return null; }
    const kind = mediaKind(file, opts);
    const durationMs = (meta.durationSec || MEDIA_DEFAULT_SEC[kind]) * MS_PER_SEC;
    const prefs = kit.prefs('media', file, { posMs: 0 });
    let pos = Math.min(prefs.get().posMs, durationMs);
    let timer = null;
    const art = kind === 'video'
      ? h('div', { class: 'fv-video', role: 'img', aria: { label: 'Video picture, simulated' } }, Fam.icon('file-media', { size: 48 }), h('span', { class: 'fv-video-frame' }))
      : waveform(file);
    const time = h('span', { class: 'fv-media-time' });
    const seek = h('input', {
      type: 'range', class: 'fv-seek', min: 0, max: durationMs, step: MEDIA_SEEK_STEP_MS, value: pos, aria: { label: 'Seek' },
      on: { input: () => { pos = Number(seek.value); show(); } },
    });
    const play = Fam.ui.iconButton({ icon: 'play', label: 'Play', onClick: () => toggle() });
    const skip = (label, delta) => Fam.ui.button({ label, variant: 'text', onClick: () => { pos = kit.advance(pos, delta, durationMs); show(); } });

    function show() {
      seek.value = pos;
      const now = kit.duration(pos / MS_PER_SEC);
      const total = kit.duration(durationMs / MS_PER_SEC);
      time.textContent = now + ' / ' + total;
      seek.setAttribute('aria-valuetext', now + ' of ' + total);
      if (kind === 'video') art.querySelector('.fv-video-frame').textContent = 'Frame ' + Math.floor(pos / MS_PER_SEC * VIDEO_FPS);
      else art.querySelectorAll('.fv-wave-bar').forEach((bar, i) => bar.classList.toggle('is-played', (i + 1) / MEDIA_WAVE_BARS <= pos / durationMs));
    }
    function stop() {
      if (timer) { timer.cancel(); timer = null; }
      prefs.set({ posMs: pos });
    }
    function setPlaying(on) {
      play.setAttribute('aria-label', on ? 'Pause' : 'Play');
      play.title = on ? 'Pause' : 'Play';
      Fam.clear(play).append(Fam.icon(on ? 'debug-pause' : 'play', { size: 20 }));
    }
    function toggle() {
      if (timer) { stop(); setPlaying(false); return; }
      if (pos >= durationMs) { pos = 0; show(); }
      setPlaying(true);
      timer = ctx.every(MEDIA_TICK_MS, () => {
        pos = kit.advance(pos, MEDIA_TICK_MS, durationMs);
        show();
        if (pos >= durationMs) { stop(); setPlaying(false); ctx.announce('Finished ' + file.name, 'polite'); }
      });
    }
    kit.fill(host);
    host.append(kit.toolbar('Playback', play, skip('\u221210 s', -MEDIA_SKIP_MS), skip('+10 s', MEDIA_SKIP_MS), seek, time),
      h('div', { class: 'fv-media' }, art), kit.statusLine(['Playback is simulated: no sound or picture is played']));
    show();
    return { cleanup: stop, detected: (kind === 'video' ? 'Video' : 'Audio') + ', ' + kit.duration(durationMs / MS_PER_SEC) };
  }

  kit.register({
    id: 'media', title: 'Audio and video', restriction: R.RENDER, views: [],
    signatures: [
      { family: 'media', label: 'MP4 video', offset: 4, bytes: 'ftypisom' },
      { family: 'media', label: 'MP4 video', offset: 4, bytes: 'ftypmp42' },
      { family: 'media', label: 'Matroska video', bytes: [0x1a, 0x45, 0xdf, 0xa3] },
      { family: 'media', label: 'Ogg audio', bytes: 'OggS' },
      { family: 'media', label: 'MP3 audio', bytes: 'ID3' },
      { family: 'media', label: 'FLAC audio', bytes: 'fLaC' },
    ],
    render: (ctx, host, file, opts) => kit.mountViews(ctx, host, file, opts, (c, hostEl, f) => drawMedia(c, hostEl, f, opts)),
  });

  // ---- SQLite: read-only table browser -----------------------------------------------------------------------------
  // meta.tables = [{name, rows, columns:[{name, type, pk?}]}]; row values are generated on demand from (table, row,
  // column), so a 1,000,000-row table costs nothing until it is scrolled.

  const NULL_EVERY = 11;
  const INT_RANGE = 1000;
  const REAL_SCALE = 100;
  const MS_PER_HOUR = 3600000;

  // The value shown for one cell. Pure and deterministic. O(1).
  kit.sqliteCell = function sqliteCell(table, row, col) {
    const column = table.columns[col];
    const seed = hashText(table.name + '.' + column.name) + row;
    if (column.pk) return String(row + 1);
    if (Math.floor(unit(seed) * NULL_EVERY) === 0) return 'NULL';
    if (/_at$/.test(column.name)) return Fam.format.dateTime(Fam.clock.now() - row * MS_PER_HOUR);
    const type = column.type.toUpperCase();
    if (type === 'INTEGER') return String(Math.floor(unit(seed) * INT_RANGE));
    if (type === 'REAL') return (unit(seed) * REAL_SCALE).toFixed(2);
    if (type === 'BLOB') return '(blob, ' + Math.floor(unit(seed) * INT_RANGE) + ' bytes)';
    return column.name + '_' + (row + 1);
  };

  const keyLabel = (column) => (column.pk ? 'Primary key' : '');

  function schemaView(table) {
    return h('table', { class: 'fv-schema' }, h('caption', null, 'Columns of ' + Fam.text.safe(table.name)),
      h('thead', null, h('tr', null, ['Column', 'Type', 'Key'].map((t) => h('th', { scope: 'col' }, t)))),
      h('tbody', null, table.columns.map((c) => h('tr', null, h('th', { scope: 'row' }, Fam.text.safe(c.name)), h('td', null, c.type), h('td', null, keyLabel(c))))));
  }

  function drawSqlite(ctx, host, file) {
    const tables = metaOf(file).tables || [];
    if (tables.length === 0) { stateNotice(host, 'database', 'No tables', 'This database has no tables to show.'); return null; }
    const prefs = kit.prefs('sqlite', file, { table: tables[0].name, view: 'rows' });
    const disposer = kit.disposer();
    const out = h('div', { class: 'fv-sql-out' });
    const status = kit.statusLine();
    const draw = () => {
      const p = prefs.get();
      const table = tables.find((t) => t.name === p.table) || tables[0];
      Fam.clear(out);
      status.set(['Read-only', kit.count(table.rows, 'row'), kit.count(table.columns.length, 'column')]);
      out.append(p.view === 'schema' ? h('div', { class: 'fv-schema-scroll' }, schemaView(table)) : kit.virtualTable({
        label: 'Rows of ' + table.name, columns: table.columns.map((c) => c.name), rowCount: table.rows, disposer, cell: (i, c) => kit.sqliteCell(table, i, c),
      }));
    };
    const pick = Fam.ui.select({
      label: 'Table', value: prefs.get().table, icon: 'table', options: tables.map((t) => ({ value: t.name, label: t.name })),
      onChange: (value) => { prefs.set({ table: value }); draw(); },
    });
    const views = Fam.ui.segmented({
      label: 'Show', value: prefs.get().view, items: [{ id: 'rows', label: 'Rows' }, { id: 'schema', label: 'Schema' }],
      onChange: (value) => { prefs.set({ view: value }); draw(); },
    });
    views.classList.add('fv-switch');
    kit.fill(host);
    host.append(kit.toolbar('Database options', pick.el, views), out, status);
    draw();
    return { cleanup: disposer.dispose, detected: 'SQLite, ' + kit.count(tables.length, 'table') };
  }

  kit.register({
    id: 'sqlite', title: 'SQLite tables', restriction: R.RENDER, views: [],
    signatures: [{ family: 'sqlite', label: 'SQLite database', bytes: 'SQLite format 3\u0000' }],
    render: (ctx, host, file, opts) => kit.mountViews(ctx, host, file, opts, drawSqlite),
  });

  // ---- font sample -------------------------------------------------------------------------------------------------
  // The font file is not loaded (no real decoding in the prototype): the sample uses the app face and says so.

  const FONT_SIZE_MIN = 12;
  const FONT_SIZE_MAX = 96;
  const FONT_SIZE_DEFAULT = 32;
  const FONT_PX_PER_REM = 16;
  const FONT_PANGRAM = 'Sphinx of black quartz, judge my vow.';
  const FONT_SPECIMENS = Object.freeze(['ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz', '0123456789 !?&@#%()[]{}']);

  kit.remSize = (px) => px / FONT_PX_PER_REM;

  function drawFont(ctx, host, file, opts) {
    const meta = metaOf(file);
    const prefs = kit.prefs('font', file, { size: FONT_SIZE_DEFAULT, text: FONT_PANGRAM });
    const start = prefs.get();
    const sample = h('p', { class: 'fv-font-sample', aria: { live: 'off' } }, start.text);
    const specimens = h('div', { class: 'fv-font-specimens' }, FONT_SPECIMENS.map((t) => h('p', null, t)));
    const root = h('div', { class: 'fv-root fv-font' });
    const apply = (px) => { root.style.setProperty('--fv-sample', kit.remSize(px) + 'rem'); };
    const text = Fam.ui.textField({ label: 'Sample text', value: start.text, onInput: (value) => { prefs.set({ text: value }); sample.textContent = value; } });
    const sizeId = Fam.id('fv-size');
    const size = h('input', {
      type: 'range', class: 'fv-seek', id: sizeId, min: FONT_SIZE_MIN, max: FONT_SIZE_MAX, step: 1, value: start.size,
      on: { input: () => { prefs.set({ size: Number(size.value) }); apply(Number(size.value)); sizeText.textContent = size.value + ' sp'; } },
    });
    const sizeText = h('output', { for: sizeId }, start.size + ' sp');
    const facts = [['Family', meta.family || Fam.path.basename(file.path)], ['Style', meta.style || 'Regular'], ['Glyphs', meta.glyphs ? kit.num(meta.glyphs) : 'Unknown'], ['Format', opts.detection.label], ['Size', kit.sizeLabel(file)]];
    kit.fill(host);
    kit.fill(root);
    root.append(
      kit.toolbar('Sample options', text.el, h('label', { class: 'fam-sr-only', for: sizeId }, 'Size'), size, sizeText),
      h('div', { class: 'fv-font-body' }, sample, specimens),
      kit.statusLine(facts.map(([, v]) => Fam.text.safe(String(v))).concat('Stand-in face: the font file is not loaded')));
    host.append(root);
    apply(start.size);
    return { detected: 'Font, ' + (meta.family || 'unnamed') };
  }

  kit.register({
    id: 'font', title: 'Font sample', restriction: R.RENDER, views: [],
    signatures: [
      { family: 'font', label: 'WOFF2 font', bytes: 'wOF2' },
      { family: 'font', label: 'WOFF font', bytes: 'wOFF' },
      { family: 'font', label: 'OpenType font', bytes: 'OTTO' },
      { family: 'font', label: 'TrueType font', bytes: [0x00, 0x01, 0x00, 0x00] },
    ],
    render: drawFont,
  });

  // ---- Office (OOXML): metadata only ---------------------------------------------------------------------------------
  // A zip holding [Content_Types].xml plus xl/, word/ or ppt/. Nothing is parsed or rendered; the title and the sheet
  // names, page or slide count come from meta (sheets, pages, slides). It outranks the plain zip rule by score.

  const ZIP_MAGIC = [0x50, 0x4b, 0x03, 0x04];
  const OFFICE_SCORE = 0.95;
  const OFFICE_PARTS = Object.freeze([['xl/', 'spreadsheet'], ['word/', 'document'], ['ppt/', 'presentation']]);
  const OFFICE_NOUN = Object.freeze({ spreadsheet: ['Spreadsheet', 'sheet'], document: ['Document', 'page'], presentation: ['Presentation', 'slide'] });
  const OFFICE_COUNT_KEY = Object.freeze({ spreadsheet: 'sheets', document: 'pages', presentation: 'slides' });

  // 'spreadsheet' | 'document' | 'presentation' | null from the leading bytes of a file. O(sample).
  kit.officeKind = function officeKind(bytes) {
    if (bytes.length < ZIP_MAGIC.length || !ZIP_MAGIC.every((b, i) => bytes[i] === b)) return null;
    const text = Array.from(bytes, (b) => String.fromCharCode(b)).join('');
    if (text.indexOf('[Content_Types].xml') < 0) return null;
    const part = OFFICE_PARTS.find(([name]) => text.indexOf(name) >= 0);
    return part ? part[1] : null;
  };

  // "Spreadsheet (OOXML), 3 sheets" from the kind and the seed metadata.
  kit.officeTitle = function officeTitle(kind, meta) {
    const [name, unitName] = OFFICE_NOUN[kind];
    const count = kind === 'spreadsheet' ? (meta.sheets || []).length : meta[OFFICE_COUNT_KEY[kind]];
    return name + ' (OOXML)' + (typeof count === 'number' ? ', ' + kit.count(count, unitName) : '');
  };

  function drawOffice(ctx, host, file, opts) {
    const kind = kit.officeKind(files.source(file).sampleBytes());
    const meta = metaOf(file);
    const title = kit.officeTitle(kind || 'document', meta);
    const sheets = kind === 'spreadsheet' ? meta.sheets || [] : [];
    const actions = [Fam.ui.button({ label: 'Save to phone', icon: 'save', variant: 'filled', onClick: () => kit.saveToPhone(file, 'application/octet-stream') })];
    if (typeof opts.onRoute === 'function') actions.push(Fam.ui.button({ label: 'Show archive contents', variant: 'text', onClick: () => opts.onRoute('SC-70') }));
    kit.fill(host);
    host.append(
      kit.toolbar('File actions', ...actions),
      h('div', { class: 'fv-info' }, sheets.length ? h('ol', { class: 'fv-rows', aria: { label: 'Sheets' } }, sheets.map((name, i) => h('li', null, h('span', { class: 'fv-rows-no' }, String(i + 1)), Fam.text.safe(name)))) : null),
      kit.statusLine([title, kit.sizeLabel(file), 'Only the file properties are shown']));
    return { detected: title };
  }

  kit.register({
    id: 'office', title: 'Office file', restriction: R.INFO, views: [],
    sniff(sample) {
      const kind = sample.isText ? null : kit.officeKind(sample.bytes);
      return kind ? { family: 'office', label: OFFICE_NOUN[kind][0] + ' (OOXML)', score: OFFICE_SCORE } : null;
    },
    render: (ctx, host, file, opts) => kit.mountViews(ctx, host, file, opts, (c, hostEl, f) => drawOffice(c, hostEl, f, opts)),
  });
}(window.Fam = window.Fam || {}));
