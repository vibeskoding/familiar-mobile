(function (Fam) {
  'use strict';
  // files-01: viewer registry (Strategy + registry, CLAUDE.md section 2).
  // Detects a file family from content (magic bytes + text/binary heuristic over the fake bytes, never the extension),
  // picks the most restrictive matching viewer and mounts it. Viewers register themselves at load time
  // (files-03..07); screens call mount/detect at render time.
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  const files = (Fam.lib.files = Fam.lib.files || {});

  const RESTRICTION = Object.freeze({ TEXT: 0, RENDER: 1, INFO: 2, PROTECTED: 3 });
  const SAMPLE_BYTES = 4096;
  const CONFIDENT_SCORE = 0.5;
  const SIGNATURE_SCORE = 0.9;
  const TEXT_FALLBACK_SCORE = 0.1;
  const HINT_SCORE = 0.55;
  const MATCH_MARGIN = 0.1;
  const BINARY_FALLBACK_SCORE = 0.1;
  const TEXT_BAD_RATIO = 0.05;
  const LINE_SAMPLE = 200;
  const SYNTH_LINE_BYTES = 64;
  const MAGIC_BYTES_SHOWN = 4;
  const HEX_RADIX = 16;
  const DEFAULT_LIMIT_BYTES = 1048576;
  const PROTECTED_TEXT = 'Protected file. Familiar does not open secrets or sign-in files.';
  const STORE_PATH = 'ui.files.viewer';
  const ALLOWED_TEXT_CONTROLS = new Set([0x08, 0x09, 0x0a, 0x0c, 0x0d, 0x1b]);
  const UTF8_BOM = [0xef, 0xbb, 0xbf];
  const UTF16_BOMS = [[0xff, 0xfe], [0xfe, 0xff]];
  const NEWLINE = /\r\n|\r|\n/;
  const VISIBLE_ESCAPE = /[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F-\u009F\u200B-\u200F\u202A-\u202E\u2060-\u2069\uFEFF]/g;

  const ascii = (str) => Array.from(str, (c) => c.charCodeAt(0));

  // ---- text helpers ------------------------------------------------------------------------------------------------

  files.escapeVisible = function escapeVisible(str) {
    return String(str).replace(VISIBLE_ESCAPE, (c) => '<U+' + c.charCodeAt(0).toString(HEX_RADIX).toUpperCase().padStart(4, '0') + '>');
  };

  function utf8Length(str) {
    let n = 0;
    for (let i = 0; i < str.length; i += 1) {
      const c = str.charCodeAt(i);
      if (c < 0x80) n += 1;
      else if (c < 0x800) n += 2;
      else if (c >= 0xd800 && c <= 0xdbff) { n += 4; i += 1; } else n += 3;
    }
    return n;
  }

  const stripBom = (text) => (text.charCodeAt(0) === 0xfeff ? text.slice(1) : text);
  const splitLines = (text) => {
    const lines = text.split(NEWLINE);
    if (lines.length > 1 && lines[lines.length - 1] === '') lines.pop();
    return lines;
  };

  function hasPrefix(bytes, prefix) {
    return bytes.length >= prefix.length && prefix.every((b, i) => bytes[i] === b);
  }

  // Text/binary heuristic over a sample: NUL, UTF-16 BOM, or too many invalid/control characters mean binary. O(n).
  function looksLikeText(bytes) {
    if (bytes.length === 0 || hasPrefix(bytes, UTF8_BOM)) return true;
    if (UTF16_BOMS.some((bom) => hasPrefix(bytes, bom))) return false;
    if (bytes.includes(0)) return false;
    const decoded = new TextDecoder('utf-8').decode(bytes, { stream: true });
    let bad = 0;
    for (let i = 0; i < decoded.length; i += 1) {
      const c = decoded.charCodeAt(i);
      if (c === 0xfffd || (c < 0x20 && !ALLOWED_TEXT_CONTROLS.has(c)) || c === 0x7f) bad += 1;
    }
    return bad / Math.max(decoded.length, 1) <= TEXT_BAD_RATIO;
  }

  // ---- content source: one normaliser for string | byte array | Uint8Array | {lineCount, line(i)} ------------------

  const generators = new Map();
  files.registerGenerator = function registerGenerator(name, gen) {
    if (generators.has(name)) throw new Error('files: generator already registered: ' + name);
    generators.set(name, gen);
  };

  function rawContentOf(file) {
    if (file.generator && generators.has(file.generator)) return generators.get(file.generator);
    return file.content;
  }

  // {lineCount, line(i)} for content given as a line provider, or for a file flagged `truncated` whose seed content is only
  // its first lines: the remaining lines are generated so a 48 MiB file pages like the real thing. null for plain content.
  function generatedLines(file, raw) {
    if (raw && typeof raw === 'object' && typeof raw.line === 'function') return raw;
    const flagged = file.truncated === true || (file.family === 'text' && file.size > DEFAULT_LIMIT_BYTES);
    if (!flagged || typeof raw !== 'string' || typeof file.size !== 'number') return null;
    const head = splitLines(stripBom(raw));
    return {
      lineCount: Math.max(head.length, Math.floor(file.size / SYNTH_LINE_BYTES)),
      line: (i) => (i < head.length ? head[i] : 'line ' + (i + 1)),
    };
  }

  function createSource(file) {
    const raw = rawContentOf(file);
    const lineSource = generatedLines(file, raw);
    const isLines = lineSource !== null;
    let textCache = null;
    let linesCache = null;
    let bytesCache = null;

    const textOf = () => {
      if (textCache === null) {
        if (typeof raw === 'string') textCache = stripBom(raw);
        else textCache = stripBom(new TextDecoder('utf-8').decode(bytesOf()));
      }
      return textCache;
    };
    const bytesOf = () => {
      if (bytesCache === null) {
        if (typeof raw === 'string') bytesCache = new TextEncoder().encode(raw);
        else if (Array.isArray(raw) || raw instanceof Uint8Array) bytesCache = Uint8Array.from(raw);
        else bytesCache = new Uint8Array(0);
      }
      return bytesCache;
    };
    const linesOf = () => {
      if (linesCache === null) linesCache = splitLines(textOf());
      return linesCache;
    };

    const lineCount = isLines ? lineSource.lineCount : null;
    const api = {
      get lineCount() { return isLines ? lineCount : linesOf().length; },
      get size() {
        if (typeof file.size === 'number') return file.size;
        return isLines ? 0 : bytesOf().length;
      },
      line(i) { return isLines ? lineSource.line(i) : linesOf()[i]; },
      lines(from, to) {
        const end = Math.min(to, api.lineCount);
        const out = [];
        for (let i = from; i < end; i += 1) out.push(api.line(i));
        return out;
      },
      bytes(start, len) {
        if (!isLines) return bytesOf().subarray(start, start + len);
        const head = new TextEncoder().encode(api.lines(0, LINE_SAMPLE).join('\n'));
        return head.subarray(start, start + len);
      },
      text(limitBytes) {
        const limit = limitBytes === undefined ? DEFAULT_LIMIT_BYTES : limitBytes;
        if (isLines) {
          const count = api.readableLines(limit);
          return { text: api.lines(0, count).join('\n'), truncated: count < lineCount, totalBytes: api.size };
        }
        const full = textOf();
        const total = api.size || utf8Length(full);
        if (total <= limit) return { text: full, truncated: false, totalBytes: total };
        return { text: full.slice(0, limit), truncated: true, totalBytes: total };
      },
      // Number of leading lines that fit in limitBytes. O(lines read).
      readableLines(limitBytes) {
        const total = api.lineCount;
        if (isLines) {
          const probe = Math.min(total, LINE_SAMPLE);
          let sample = 0;
          for (let i = 0; i < probe; i += 1) sample += utf8Length(api.line(i)) + 1;
          const average = probe === 0 ? 1 : sample / probe;
          if (api.size > 0 && api.size <= limitBytes) return total;
          return Math.min(total, Math.max(1, Math.floor(limitBytes / average)));
        }
        let used = 0;
        for (let i = 0; i < total; i += 1) {
          used += utf8Length(api.line(i)) + 1;
          if (used > limitBytes) return Math.max(i, 1);
        }
        return total;
      },
      sampleBytes() { return api.bytes(0, SAMPLE_BYTES); },
      // Byte-exact editing support: a leading UTF-8 BOM (text() strips it) and whether the bytes are valid UTF-8.
      get hasBom() { return typeof raw === 'string' ? raw.charCodeAt(0) === 0xfeff : !isLines && hasPrefix(bytesOf(), UTF8_BOM); },
      get isValidUtf8() {
        if (typeof raw === 'string' || isLines) return true;
        try { new TextDecoder('utf-8', { fatal: true }).decode(bytesOf()); return true; } catch (err) { return false; }
      },
    };
    let textLike = null;
    Object.defineProperty(api, 'isText', {
      get() {
        if (textLike === null) textLike = isLines ? true : looksLikeText(api.sampleBytes());
        return textLike;
      },
    });
    return api;
  }

  const sources = new WeakMap();
  files.source = function source(file) {
    if (!file || typeof file !== 'object') throw new TypeError('files.source: file object required');
    let src = sources.get(file);
    if (!src) { src = createSource(file); sources.set(file, src); }
    return src;
  };
  // A source over a synthetic string (pretty-printed JSON, a rendered diff): not memoised.
  files.textSource = (text) => createSource({ content: text });

  // ---- signatures and detection --------------------------------------------------------------------------------------

  function matchesSignature(bytes, sig) {
    const parts = sig.parts || [sig];
    return parts.every((part) => {
      const pattern = typeof part.bytes === 'string' ? ascii(part.bytes) : part.bytes;
      const offset = part.offset || 0;
      return bytes.length >= offset + pattern.length && pattern.every((b, i) => bytes[offset + i] === b);
    });
  }

  // Families routed to their own screens (no in-place viewer unless another builder registers one).
  const BUILTIN_SIGNATURES = Object.freeze([
    { family: 'image', label: 'PNG image', bytes: [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a] },
    { family: 'image', label: 'JPEG image', bytes: [0xff, 0xd8, 0xff] },
    { family: 'image', label: 'GIF image', bytes: 'GIF8' },
    { family: 'image', label: 'WebP image', parts: [{ offset: 0, bytes: 'RIFF' }, { offset: 8, bytes: 'WEBP' }] },
    { family: 'archive', label: 'ZIP archive', bytes: [0x50, 0x4b, 0x03, 0x04] },
    { family: 'archive', label: 'gzip archive', bytes: [0x1f, 0x8b] },
    { family: 'archive', label: 'tar archive', offset: 257, bytes: 'ustar' },
    { family: 'archive', label: '7-Zip archive', bytes: [0x37, 0x7a, 0xbc, 0xaf, 0x27, 0x1c] },
    { family: 'archive', label: 'bzip2 archive', bytes: 'BZh' },
    { family: 'archive', label: 'xz archive', bytes: [0xfd, 0x37, 0x7a, 0x58, 0x5a, 0x00] },
    { family: 'executable', label: 'ELF executable', bytes: [0x7f, 0x45, 0x4c, 0x46] },
    { family: 'executable', label: 'Mach-O executable', bytes: [0xcf, 0xfa, 0xed, 0xfe] },
  ]);
  const ROUTES = Object.freeze({ image: 'SC-69', archive: 'SC-70', executable: 'SC-36', binary: 'SC-36' });
  const ROUTE_LABELS = Object.freeze({ 'SC-69': 'Open image viewer', 'SC-70': 'Show archive contents', 'SC-36': 'Open hex view' });
  const FAMILY_RESTRICTION = Object.freeze({ image: RESTRICTION.INFO, archive: RESTRICTION.INFO, executable: RESTRICTION.INFO });

  const PROTECTED_NAMES = Object.freeze([
    /^\.env(\.(?!example$|sample$|template$|dist$).+)?$/i,
    /^id_(rsa|dsa|ecdsa|ed25519)$/,
    /^\.credentials\.json$/,
    /^\.netrc$/,
    /^credentials\.json$/,
  ]);
  const PRIVATE_KEY_MARK = /-----BEGIN [A-Z0-9 ]*PRIVATE KEY-----/;

  // Protection only ever makes a file more restrictive, so a name match is allowed in addition to content.
  function isProtected(file, sample) {
    if (file.protected === true || file.protectedFile === true) return true;
    const base = Fam.path.basename(String(file.path || file.name || ''));
    if (PROTECTED_NAMES.some((re) => re.test(base))) return true;
    return Boolean(sample.text && PRIVATE_KEY_MARK.test(sample.text));
  }

  function buildSample(src) {
    const bytes = src.sampleBytes();
    const isText = src.isText;
    const text = isText ? stripBom(new TextDecoder('utf-8').decode(bytes, { stream: true })) : null;
    return { bytes, text, isText, size: src.size };
  }

  const hexOf = (bytes) => Array.from(bytes, (b) => b.toString(HEX_RADIX).toUpperCase().padStart(2, '0')).join(' ');

  // ---- registry -------------------------------------------------------------------------------------------------------

  const viewers = new Map();
  let version = 0;
  const detections = new WeakMap();

  function validateViewer(def) {
    if (!def || typeof def.id !== 'string' || def.id === '') throw new TypeError('files.registry: viewer id required');
    if (viewers.has(def.id)) throw new Error('files.registry: viewer already registered: ' + def.id);
    if (typeof def.render !== 'function') throw new TypeError('files.registry: render() required for ' + def.id);
    if (![RESTRICTION.TEXT, RESTRICTION.RENDER, RESTRICTION.INFO].includes(def.restriction)) {
      throw new RangeError('files.registry: restriction must be TEXT, RENDER or INFO for ' + def.id);
    }
  }

  function register(def) {
    validateViewer(def);
    const viewer = Object.freeze(Object.assign({ title: def.id, priority: 0, views: [], signatures: [], family: def.id }, def));
    viewers.set(viewer.id, viewer);
    version += 1;
    return viewer;
  }

  // At most two view modes (Addendum R1): the rendered one named for its family, and Source. Each carries an icon for the
  // icon toggle used on narrow screens. Any other mode a viewer declares ("pretty", "split") is dropped.
  const MODE_LABEL = Object.freeze({ json: 'Tree', yaml: 'Tree', toml: 'Tree', xml: 'Tree', csv: 'Table', markdown: 'Preview', html: 'Preview', svg: 'Preview' });
  const MODE_ICON = Object.freeze({ Tree: 'list-tree', Table: 'table', Preview: 'eye', Source: 'code' });
  const MAX_VIEW_MODES = 2;

  function viewsOf(viewer, detection) {
    const declared = typeof viewer.views === 'function' ? viewer.views(detection) : viewer.views;
    return declared.filter((v) => v.id !== 'pretty' && v.id !== 'split').slice(0, MAX_VIEW_MODES).map((v) => {
      const label = v.id === 'source' ? 'Source' : MODE_LABEL[detection.family] || v.label;
      return { id: v.id, label, icon: MODE_ICON[label] };
    });
  }

  // The seed's family/detect fields stand in for the host's own report. They only ever pick among text viewers
  // (restriction TEXT), so a hint can never make a file more capable than its bytes allow.
  function hintCandidate(file, sample) {
    if (!sample.isText || typeof file.family !== 'string') return null;
    const viewer = Array.from(viewers.values()).find((v) => v.restriction === RESTRICTION.TEXT && (v.families || [v.family]).includes(file.family));
    if (!viewer) return null;
    return { viewerId: viewer.id, family: file.family, label: file.detect || viewer.title, score: HINT_SCORE, restriction: viewer.restriction };
  }

  function candidatesFor(file, sample) {
    const out = [];
    viewers.forEach((viewer) => {
      const sig = viewer.signatures.find((s) => matchesSignature(sample.bytes, s));
      if (sig) out.push({ viewerId: viewer.id, family: sig.family || viewer.family, label: sig.label || viewer.title, score: SIGNATURE_SCORE, restriction: viewer.restriction });
      if (typeof viewer.sniff === 'function') {
        const hit = viewer.sniff(sample);
        if (hit) out.push({ viewerId: viewer.id, family: hit.family || viewer.family, label: hit.label || viewer.title, score: hit.score, restriction: viewer.restriction });
      }
    });
    BUILTIN_SIGNATURES.filter((s) => matchesSignature(sample.bytes, s)).forEach((s) => {
      const own = viewers.has(s.family) ? s.family : null;
      out.push({ viewerId: own, family: s.family, label: s.label, score: SIGNATURE_SCORE, restriction: FAMILY_RESTRICTION[s.family] });
    });
    const hint = hintCandidate(file, sample);
    if (hint) out.push(hint);
    const fallbackId = sample.isText ? 'text' : 'binary';
    out.push({
      viewerId: fallbackId,
      family: fallbackId,
      label: sample.isText ? 'Plain text' : 'Binary data',
      score: sample.isText ? TEXT_FALLBACK_SCORE : BINARY_FALLBACK_SCORE,
      restriction: sample.isText ? RESTRICTION.TEXT : RESTRICTION.INFO,
    });
    return out;
  }

  // Matches within MATCH_MARGIN of the best score compete on restriction (highest wins), then score, then viewer priority.
  // A weak heuristic therefore cannot outrank a clearly stronger match just by being more restrictive. With no confident
  // match the best score wins.
  function chooseCandidate(candidates) {
    const priorityOf = (c) => (viewers.has(c.viewerId) ? viewers.get(c.viewerId).priority : 0);
    const confident = candidates.filter((c) => c.score >= CONFIDENT_SCORE);
    const pool = confident.length > 0 ? confident : candidates;
    const top = Math.max.apply(null, pool.map((c) => c.score));
    const near = pool.filter((c) => c.score >= top - MATCH_MARGIN);
    const restrictionOf = (c) => (confident.length > 0 ? c.restriction : 0);
    return near.slice().sort((a, b) => restrictionOf(b) - restrictionOf(a) || b.score - a.score || priorityOf(b) - priorityOf(a))[0];
  }

  function detect(file) {
    const cached = detections.get(file);
    if (cached && cached.version === version) return cached.result;
    const src = files.source(file);
    const sample = buildSample(src);
    let result;
    if (isProtected(file, sample)) {
      result = { family: 'protected', label: 'Protected file', viewerId: null, restriction: RESTRICTION.PROTECTED, binary: !sample.isText, protected: true, magic: '' };
    } else {
      const all = candidatesFor(file, sample);
      const best = chooseCandidate(all);
      result = {
        family: best.family,
        label: best.label,
        viewerId: best.viewerId,
        restriction: best.restriction,
        binary: !sample.isText,
        protected: false,
        magic: hexOf(sample.bytes.subarray(0, MAGIC_BYTES_SHOWN)),
        candidates: all.filter((c) => c.viewerId).map((c) => c.viewerId),
      };
    }
    detections.set(file, { version, result: Object.freeze(result) });
    return result;
  }

  function resolve(file, opts) {
    const detection = detect(file);
    if (detection.protected) return null;
    const forced = opts && opts.forceViewer;
    if (forced && viewers.has(forced)) return viewers.get(forced);
    return detection.viewerId ? viewers.get(detection.viewerId) || null : null;
  }

  function applicable(file) {
    const detection = detect(file);
    if (detection.protected) return [];
    const ids = [detection.viewerId].concat(detection.candidates || []);
    if (files.source(file).isText) ids.push('text', 'code');
    ids.push('binary');
    return Array.from(new Set(ids.filter((id) => viewers.has(id)))).map((id) => {
      const viewer = viewers.get(id);
      return { id, title: viewer.title, restriction: viewer.restriction };
    });
  }

  function routeOf(file) {
    const detection = detect(file);
    if (detection.protected || (detection.viewerId && detection.viewerId !== 'binary')) return { screen: null, family: detection.family };
    return { screen: ROUTES[detection.family] || null, family: detection.family };
  }

  // ---- notices (protected, route, empty) ------------------------------------------------------------------------------

  function renderNotice(host, spec) {
    host.append(Fam.ui.emptyState({ icon: spec.icon, title: spec.title, text: spec.text, actions: spec.actions || [] }));
  }

  function renderRouteNotice(host, file, detection, opts) {
    const screen = ROUTES[detection.family];
    const text = [Fam.format.bytes(files.source(file).size), detection.magic ? 'Starts with ' + detection.magic : '']
      .filter(Boolean).join(' \u00b7 ');
    const actions = screen && typeof opts.onRoute === 'function'
      ? [{ label: ROUTE_LABELS[screen], variant: 'tonal', onClick: () => opts.onRoute(screen) }]
      : [];
    renderNotice(host, { icon: 'file-binary', title: detection.label + '. Not shown as text.', text, actions });
  }

  register({
    id: 'binary',
    title: 'Binary info',
    restriction: RESTRICTION.INFO,
    render(ctx, host, file, opts) { renderRouteNotice(host, file, opts.detection, opts); },
  });

  // ---- shared preferences (survive re-render) -------------------------------------------------------------------------

  function readPrefs() {
    return Fam.store.get(STORE_PATH) || { wrap: false, views: {} };
  }
  const viewKey = (file) => Fam.b64.encode(String(file.path || file.name || ''));

  // ---- toolbar: Source toggle, Wrap, Find -----------------------------------------------------------------------------

  function buildToolbar(session) {
    const status = h('span', { class: 'files-viewer__count', role: 'status' });
    const input = h('input', {
      class: 'files-viewer__find', type: 'search', placeholder: 'Find in file', aria: { label: 'Find in file' }, autocomplete: 'off', spellcheck: 'false',
      on: {
        input: () => session.runFind(0),
        keydown: (e) => {
          if (e.key === 'Enter') { e.preventDefault(); session.runFind(e.shiftKey ? -1 : 1); }
        },
      },
    });
    const prev = Fam.ui.iconButton({ icon: 'arrow-up', label: 'Previous match', onClick: () => session.runFind(-1) });
    const next = Fam.ui.iconButton({ icon: 'arrow-down', label: 'Next match', onClick: () => session.runFind(1) });
    const wrap = Fam.ui.iconButton({ icon: 'word-wrap', label: 'Wrap lines', toggled: session.wrap, onClick: () => session.toggleWrap() });
    const goto = h('input', {
      class: 'files-viewer__goto', type: 'number', min: '1', inputmode: 'numeric', placeholder: 'Line', aria: { label: 'Go to line' },
      on: { keydown: (e) => { if (e.key === 'Enter') { e.preventDefault(); session.goToLine(Number(e.target.value)); } } },
    });
    const gotoGroup = h('div', { class: 'files-viewer__group files-viewer__group--goto' }, goto);
    const findGroup = h('div', { class: 'files-viewer__group', role: 'search' }, input, prev, next, status);
    const viewHost = h('div', { class: 'files-viewer__views' });
    const bar = h('div', { class: 'files-viewer__bar', role: 'toolbar', aria: { label: 'File view options' } }, viewHost, wrap, findGroup, gotoGroup);
    return { bar, input, status, wrap, findGroup, gotoGroup, goto, viewHost };
  }

  function announceCount(toolbar, result) {
    let text = '';
    if (toolbar.input.value !== '') text = result.count === 0 ? 'No matches' : (result.index + 1) + ' of ' + result.count;
    toolbar.status.textContent = text;
  }

  // ---- mount ----------------------------------------------------------------------------------------------------------

  const NO_FIND = Object.freeze({ count: 0, index: -1 });

  function mount(ctx, host, file, options) {
    const opts = Object.assign({ chrome: true, wrap: undefined, view: undefined }, options);
    Fam.clear(host);
    const detection = detect(file);
    const handle = { detection, views: [], cleanup() {}, setView() {}, setWrap() {}, goToLine() { return false; }, setOriginal() {}, find() { return NO_FIND; } };
    if (detection.protected) {
      renderNotice(host, { icon: 'lock', title: PROTECTED_TEXT });
      return handle;
    }
    const viewer = resolve(file, opts);
    if (!viewer) {
      renderRouteNotice(host, file, detection, opts);
      return handle;
    }
    return mountViewer(ctx, host, file, viewer, opts, handle);
  }

  function mountViewer(ctx, host, file, viewer, opts, handle) {
    const detection = handle.detection;
    const prefs = readPrefs();
    const views = viewsOf(viewer, detection);
    const stored = prefs.views[viewKey(file)];
    const session = {
      wrap: opts.wrap !== undefined ? opts.wrap : prefs.wrap,
      original: Boolean(opts.original),
      view: [opts.view, stored].find((v) => views.some((x) => x.id === v)) || (views[0] && views[0].id),
      current: null,
      toolbar: null,
      runFind(dir) { return runFind(session, dir); },
      toggleWrap() { handle.setWrap(!session.wrap); },
      goToLine(n) { return handle.goToLine(n); },
    };
    const body = h('div', { class: 'files-viewer__body' });
    const root = h('div', { class: 'files-viewer', dataset: { viewer: viewer.id } }, body);
    if (opts.chrome) {
      session.toolbar = buildToolbar(session);
      root.prepend(session.toolbar.bar);
      root.addEventListener('keydown', (e) => {
        const key = e.key.toLowerCase();
        if ((e.ctrlKey || e.metaKey) && key === 'f' && !session.toolbar.findGroup.hidden) { e.preventDefault(); session.toolbar.input.focus(); }
        if ((e.ctrlKey || e.metaKey) && key === 'g' && !session.toolbar.gotoGroup.hidden) { e.preventDefault(); session.toolbar.goto.focus(); }
      });
    }
    host.append(root);

    const render = () => {
      disposeCurrent(session);
      Fam.clear(body);
      const viewOpts = { view: session.view, wrap: session.wrap, layout: opts.layout || Fam.layout.get(), detection, onRoute: opts.onRoute, runScripts: opts.runScripts, limitBytes: opts.limitBytes, banners: opts.banners, line: opts.line, original: session.original };
      session.current = viewer.render(ctx, body, file, viewOpts) || {};
      applyRenderResult(session, handle, file);
    };
    handle.views = views;
    handle.setView = (id) => {
      if (!views.some((v) => v.id === id) || id === session.view) return;
      session.view = id;
      if (opts.chrome && opts.view === undefined) persistPrefs(file, { view: id });
      render();
      if (session.toolbar && session.toolbar.segmented) session.toolbar.segmented.setValue(id);
    };
    handle.setWrap = (on) => {
      session.wrap = Boolean(on);
      if (opts.chrome && opts.wrap === undefined) persistPrefs(file, { wrap: session.wrap });
      if (session.current.setWrap) session.current.setWrap(session.wrap); else render();
      if (session.toolbar) setToggled(session.toolbar.wrap, session.wrap);
    };
    // "Show original": Source shows the raw bytes instead of the pretty-printed text of a minified file.
    handle.setOriginal = (on) => { session.original = Boolean(on); render(); };
    handle.goToLine = (n) => Boolean(session.current && session.current.goToLine && session.current.goToLine(n));
    handle.find = (query, dir) => (session.current && session.current.find ? session.current.find(query, dir) : NO_FIND);
    handle.cleanup = () => disposeCurrent(session);
    if (ctx && typeof ctx.onDispose === 'function') ctx.onDispose(handle.cleanup);
    render();
    buildViewSwitch(session, views, handle);
    return handle;
  }

  function disposeCurrent(session) {
    if (session.current && typeof session.current.cleanup === 'function') session.current.cleanup();
    session.current = null;
  }

  function persistPrefs(file, patch) {
    const prefs = readPrefs();
    const next = { wrap: prefs.wrap, views: Object.assign({}, prefs.views) };
    if ('wrap' in patch) next.wrap = patch.wrap;
    if ('view' in patch) next.views[viewKey(file)] = patch.view;
    Fam.store.set(STORE_PATH, next);
  }

  function applyRenderResult(session, handle, file) {
    const result = session.current;
    if (result.detected) {
      handle.detection = Object.freeze(Object.assign({}, handle.detection, { label: result.detected }));
      Fam.bus.emit('files:viewer:detected', { path: file.path, label: result.detected });
    }
    if (session.toolbar) {
      session.toolbar.wrap.hidden = !(result.setWrap || result.supportsWrap);
      session.toolbar.findGroup.hidden = !result.find;
      session.toolbar.gotoGroup.hidden = !result.goToLine;
    }
  }

  function setToggled(button, on) {
    button.setAttribute('aria-pressed', String(on));
    button.classList.toggle('is-toggled', on);
  }

  function buildViewSwitch(session, views, handle) {
    if (!session.toolbar) return;
    const { viewHost } = session.toolbar;
    viewHost.hidden = views.length < 2;
    if (views.length < 2) return;
    session.toolbar.segmented = Fam.ui.segmented({
      label: 'View as',
      items: views.map((v) => ({ id: v.id, label: v.label })),
      value: session.view,
      onChange: (id) => handle.setView(id),
    });
    viewHost.append(session.toolbar.segmented);
  }

  function runFind(session, dir) {
    const { toolbar } = session;
    const result = session.current && session.current.find ? session.current.find(toolbar.input.value, dir) : NO_FIND;
    announceCount(toolbar, result);
    return result;
  }

  // Source view for any viewer: delegates to the tokenizer registered for the detected family.
  function renderSource(ctx, host, file, opts) {
    const viewer = viewers.get('code') || viewers.get('text');
    if (!viewer) throw new Error('files.registry: no text viewer registered');
    return viewer.render(ctx, host, file, Object.assign({}, opts, { view: 'source' }));
  }

  files.RESTRICTION = RESTRICTION;
  files.PROTECTED_TEXT = PROTECTED_TEXT;
  files.DEFAULT_LIMIT_BYTES = DEFAULT_LIMIT_BYTES;
  files.routeOf = routeOf;
  files.registry = Object.freeze({
    register,
    get: (id) => viewers.get(id) || null,
    list: () => Array.from(viewers.values()),
    detect,
    resolve,
    applicable,
    mount,
    renderSource,
  });
})(window.Fam = window.Fam || {});
