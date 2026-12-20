(function (Fam) {
  'use strict';
  // SC-36 Binary info and hex. Also holds the viewer fixtures (meta and magic bytes) for the files of p-atlas-web that
  // the b12 viewers (PDF, media, SQLite, font, image, archive, binary) show, patched onto the seed nodes at load time.
  const h = Fam.h;
  const kit = () => Fam.lib.files.kit;

  const KIB = 1024;
  const MIB = KIB * KIB;
  const BLOB_SAMPLE_BYTES = 512;
  const BLOB_HEADER = [0x7f, 0x45, 0x4c, 0x46, 0x02, 0x01, 0x01, 0x00, 0, 0, 0, 0, 0, 0, 0, 0, 0x03, 0x00, 0x3e, 0x00, 0x01, 0x00, 0x00, 0x00];
  const FIND_CAP = 10000;
  const PHOTO_PATH = 'assets/photo.jpg';
  const ascii = (text) => Array.from(text, (c) => c.charCodeAt(0));

  const entry = (path, size, packed, extra) => Object.assign({ path, size, packed }, extra);
  const RELEASE_ENTRIES = [
    entry('release/', 0, 0), entry('release/bin/', 0, 0), entry('release/bin/atlas', 1480000, 610000), entry('release/lib/', 0, 0),
    entry('release/lib/core.js', 420000, 98000), entry('release/lib/vendor.js', 910000, 240000), entry('release/lib/vendor.js.map', 1800000, 380000),
    entry('release/assets/', 0, 0), entry('release/assets/logo.png', 24576, 24100), entry('release/assets/icons.svg', 18200, 5200),
    entry('release/config/', 0, 0), entry('release/config/defaults.json', 2200, 800), entry('release/LICENSE', 1070, 640), entry('release/README.md', 3174, 1300),
  ];
  const BUNDLE_ENTRIES = [
    entry('bundle/index.html', 2252, 900), entry('bundle/app.js', 180000, 52000), entry('bundle/style.css', 14400, 3900),
    entry('bundle/secrets.cfg', 640, 652, { encrypted: true }), entry('../outside.txt', 120, 100), entry('bundle/data/', 0, 0),
  ];
  const DB_TABLES = [
    { name: 'users', rows: 1284, columns: [{ name: 'id', type: 'INTEGER', pk: true }, { name: 'email', type: 'TEXT' }, { name: 'display_name', type: 'TEXT' }, { name: 'created_at', type: 'TEXT' }] },
    { name: 'sessions', rows: 5120, columns: [{ name: 'id', type: 'INTEGER', pk: true }, { name: 'user_id', type: 'INTEGER' }, { name: 'device', type: 'TEXT' }, { name: 'started_at', type: 'TEXT' }, { name: 'ended_at', type: 'TEXT' }] },
    { name: 'events', rows: 48210, columns: [{ name: 'id', type: 'INTEGER', pk: true }, { name: 'session_id', type: 'INTEGER' }, { name: 'kind', type: 'TEXT' }, { name: 'duration_ms', type: 'REAL' }, { name: 'payload', type: 'BLOB' }, { name: 'created_at', type: 'TEXT' }] },
  ];
  const JPEG_START = [0xff, 0xd8, 0xff, 0xe0];
  const MP4_START = [0, 0, 0, 0x18, 0x66, 0x74, 0x79, 0x70, 0x69, 0x73, 0x6f, 0x6d];
  const OGG_START = [0x4f, 0x67, 0x67, 0x53, 0, 2, 0, 0];
  const OOXML_START = [0x50, 0x4b, 0x03, 0x04].concat(ascii('\u0014\u0000\u0006\u0000[Content_Types].xml\u0000xl/workbook.xml\u0000xl/worksheets/sheet1.xml'));
  const HEIC_START = [0, 0, 0, 0x18, 0x66, 0x74, 0x79, 0x70, 0x68, 0x65, 0x69, 0x63];

  // Deterministic filler after the ELF header so the hex view has rows to scroll.
  const blobBytes = () => BLOB_HEADER.concat(Array.from({ length: BLOB_SAMPLE_BYTES - BLOB_HEADER.length }, (_, i) => Math.floor(kit().unit(i + 1) * 256)));

  const PATCHES = {
    'assets/logo.png': () => ({ meta: { width: 512, height: 512, exifOrientation: 1 } }),
    'docs/spec.pdf': () => ({ content: ascii('%PDF-1.7\n'), meta: { pages: 3 } }),
    'media/demo.mp4': () => ({ content: MP4_START, meta: { durationSec: 42, kind: 'video' } }),
    'assets/photo.heic': () => ({ content: HEIC_START, meta: { width: 4032, height: 3024, exifOrientation: 1, format: 'heif' } }),
    'docs/budget.xlsx': () => ({ content: OOXML_START, meta: { sheets: ['Budget 2026', 'Actuals', 'Notes'] } }),
    'media/chime.ogg': () => ({ content: OGG_START, meta: { durationSec: 3, kind: 'audio' } }),
    'dist/release.tar.gz': () => ({ meta: { entries: RELEASE_ENTRIES } }),
    'dist/bundle.zip': () => ({ meta: { entries: BUNDLE_ENTRIES } }),
    'data/app.sqlite': () => ({ meta: { tables: DB_TABLES } }),
    'fonts/Display.woff2': () => ({ meta: { family: 'Display', style: 'Regular', glyphs: 412 } }),
    'bin/blob.bin': () => ({ content: blobBytes(), meta: { mode: '-rwxr-xr-x' } }),
  };

  Fam.data.extend('files.p-atlas-web', (nodes) => {
    const patched = nodes.map((n) => (PATCHES[n.path] ? Object.assign({}, n, PATCHES[n.path]()) : n));
    const logo = patched.find((n) => n.path === 'assets/logo.png');
    const photo = Object.assign({}, logo, {
      name: 'photo.jpg', path: PHOTO_PATH, size: 2.1 * MIB, detect: 'Raster image (JPEG)', content: JPEG_START,
      meta: { width: 4032, height: 3024, exifOrientation: 6 },
    });
    return patched.concat([photo]);
  });

  // The extra photo must also exist in the fake file system (files-12) to be listed, found and opened.
  Fam.lib.files.addFile('c-studio', '/home/dev/work/atlas-web/' + PHOTO_PATH, { size: 2.1 * MIB, family: 'image', detect: 'Raster image (JPEG)' });

  // ---- screen -------------------------------------------------------------------------------------------------------

  function infoRows(file, detection, ops, shown) {
    const confident = detection.family !== 'binary';
    const rows = [
      ['Size', Fam.format.bytes(file.size) + ' (' + kit().num(Math.round(file.size)) + ' bytes)'],
      ['Modified', ops.stampOf(file.mtime)],
      ['Mode', kit().metaOf(file).mode || '-rw-r--r--'],
      ['Detected type', detection.label + ' (confidence ' + (confident ? 'high' : 'low') + ')'],
      ['Starts with', detection.magic ? detection.magic + (confident ? ' = ' + detection.label : '') : 'Nothing to read'],
    ];
    return file.size > shown ? rows.concat([['Hex view', 'Shows the first ' + kit().num(shown) + ' bytes']]) : rows;
  }

  Fam.registerScreen('SC-36', {
    title: 'Binary file',
    module: 'files',
    wide: true,
    render(ctx) {
      const lib = Fam.lib.files;
      const k = kit();
      const file = k.fileOf(ctx.params);
      if (!file) { ctx.body.append(k.missing()); return; }
      const detection = lib.registry.detect(file);
      ctx.setTitle(Fam.text.safe(file.name));
      ctx.setActions(k.screenActions(file));
      const content = h('div', { class: 'fv-root' });
      ctx.body.append(content);
      const build = () => {
        Fam.clear(content);
        Fam.clear(ctx.subbar);
        ctx.setScroller(null);
        if (!k.gate(content, file, build)) mountHex(ctx, content, file, detection, k);
      };
      build();
    },
  });

  function mountHex(ctx, host, file, detection, k) {
    const bytes = Fam.lib.files.source(file).bytes(0, MIB);
    let disposer = null;
    let view = null;
    let perRow = 0;
    let hits = [];
    let hitRows = new Set();
    let hitIndex = -1;
    const status = h('span', { class: 'fv-find-status', role: 'status' });
    const holder = h('div', { class: 'fv-hex-holder' });
    const hitRow = (i) => hitRows.has(i);

    function remount() {
      const next = k.bytesPerRow(ctx.body.clientWidth || ctx.layout.get().width);
      if (view && next === perRow) return;
      if (disposer) disposer.dispose();
      disposer = k.disposer();
      perRow = next;
      hitRows = new Set(hits.map((at) => Math.floor(at / perRow)));
      view = k.hexView({ file, perRow, disposer, hitRow });
      Fam.clear(holder).append(view.el);
      ctx.setScroller(view.el);
    }
    function showHit() {
      const at = hits[hitIndex];
      view.scrollToOffset(at);
      view.el.repaint();
      status.textContent = 'Match ' + (hitIndex + 1) + ' of ' + (hits.length >= FIND_CAP ? FIND_CAP + '+' : hits.length) + ' at offset 0x' + at.toString(16).toUpperCase();
    }
    function clearHits() {
      hits = [];
      hitRows = new Set();
      status.textContent = '';
      if (view) view.el.repaint();
    }
    function find(dir) {
      const needle = k.parseNeedle(findInput.value);
      if (!needle) { clearHits(); return; }
      if (hits.length === 0) {
        hits = k.findAll(bytes, needle, FIND_CAP);
        hitRows = new Set(hits.map((at) => Math.floor(at / perRow)));
        hitIndex = dir < 0 ? hits.length : -1;
      }
      if (hits.length === 0) { status.textContent = 'No match'; view.el.repaint(); return; }
      hitIndex = (hitIndex + (dir || 1) + hits.length) % hits.length;
      showHit();
    }
    function jumpTo(text) {
      const offset = k.parseOffset(text);
      if (offset === null || offset >= bytes.length) { Fam.ui.toast({ text: 'Enter a hex offset below 0x' + bytes.length.toString(16).toUpperCase() + '.', tone: 'error' }); return; }
      view.scrollToOffset(offset);
    }
    function askOffset() {
      const field = Fam.ui.textField({ label: 'Offset (hex)', mono: true, placeholder: '1F0', onSubmit: (value) => { Fam.ui.close(); jumpTo(value); } });
      Fam.ui.dialog({ title: 'Go to offset', body: field.el, actions: [{ label: 'Cancel', variant: 'text' }, { label: 'Go', variant: 'filled', onClick: () => jumpTo(field.value()) }] });
    }

    // Find bar: one fixed 36 dp row in the sub-bar, shown only while finding (Ctrl+F or the Find action).
    const findInput = h('input', {
      type: 'search', class: 'fv-find', placeholder: 'Find bytes (7F 45) or text', autocomplete: 'off', spellcheck: 'false', aria: { label: 'Find bytes or text' },
      on: {
        input: clearHits,
        keydown: (e) => {
          if (e.key === 'Enter') { e.preventDefault(); find(e.shiftKey ? -1 : 1); } else if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); closeFind(); }
        },
      },
    });
    const findBar = h('div', { class: 'fv-subbar fv-findbar', role: 'search' }, findInput,
      Fam.ui.iconButton({ icon: 'arrow-up', label: 'Previous match', onClick: () => find(-1) }),
      Fam.ui.iconButton({ icon: 'arrow-down', label: 'Next match', onClick: () => find(1) }), status,
      Fam.ui.iconButton({ icon: 'close', label: 'Close find', onClick: () => closeFind() }));
    function openFind() { Fam.clear(ctx.subbar).append(findBar); findInput.focus(); }
    function closeFind() { clearHits(); findInput.value = ''; Fam.clear(ctx.subbar); }
    host.append(holder);
    ctx.setActions([
      { icon: 'search', label: 'Find bytes or text', onClick: openFind },
      { icon: 'arrow-right', label: 'Go to offset', onClick: askOffset },
    ].concat(k.screenActions(file, 'application/octet-stream', () => infoRows(file, detection, Fam.lib.files.fileOps, bytes.length))));
    remount();
    ctx.onLayout(remount);
    ctx.onDispose(() => { if (disposer) disposer.dispose(); });
    host.addEventListener('keydown', (e) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'f') { e.preventDefault(); openFind(); }
    });
  }
}(window.Fam = window.Fam || {}));
