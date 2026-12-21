(function (Fam) {
  'use strict';
  // SC-31 File preview: routes a file to the viewer of the files-01 registry and owns everything around it: header,
  // app bar icons (view toggle, Edit) and ⋮ (Find, Save a copy, Details...), find bar, size caps and the loading, error, offline and missing states.
  // Params: ownerId, pathB64, line? (1-based), readonly? ('1').
  const h = Fam.h;
  const files = () => Fam.lib.files;
  const ops = () => Fam.lib.files.fileOps;

  const PREFS_PATH = 'ui.SC-31.prefs'; // {[ownerId:path]: {view, wrap, original, zoom}}
  const CACHE_PATH = 'ui.SC-31.cache'; // {[ownerId:path]: {record, at}}: previews that stay readable offline (RD-08)
  const CODE_COLOURED = Object.freeze(['code', 'diff', 'log', 'markdown', 'json', 'yaml', 'toml', 'xml', 'html', 'svg', 'notebook']); // families drawn with the code palette: the menu offers the code theme
  const WRAPPABLE = Object.freeze(['text', 'code', 'log', 'diff']); // US-061: files shown as lines of text
  const STRUCTURED = Object.freeze(['json', 'yaml', 'toml', 'xml']); // files whose Source view is pretty-printed
  const ZOOM = Object.freeze({ min: 0.75, max: 2, step: 0.125, initial: 1 });
  const SKELETON_ROWS = 6;
  const STALE_DEMO_MS = 3 * Fam.MS.minute;
  const SWITCH_ICON_BELOW = 400; // dp of window width under which the two-view switch is an icon toggle
  const ROOT_FOLDER_LABEL = 'Project folder';
  const SCRIPTS_OFF_NOTE = 'Scripts are off (static preview)'; // DEC-13: HTML never runs scripts or touches the network
  const HEIF_FAMILY = 'heif';
  const IMAGE_SCREEN = 'SC-69';

  const keyOf = (ownerId, path) => ownerId + ':' + path;
  const store = () => Fam.store;

  function readPrefs(key) { return Object.assign({}, (store().get(PREFS_PATH) || {})[key]); }
  function writePrefs(key, patch) {
    store().update(PREFS_PATH, (all) => Object.assign({}, all, { [key]: Object.assign({}, (all || {})[key], patch) }));
  }

  function pathOfParams(params) {
    try { return Fam.b64.decode(params.pathB64 || ''); } catch (e) { return ''; }
  }

  // Decides what the screen shows. -> {phase: 'content'|'stale'|'cached'|'empty'|'loading'|'error'|'offline'|'missing', record?, at?, owner?}
  function resolve(params, path) {
    const owner = files().ownerInfo(params.ownerId);
    if (!owner) return { phase: 'missing' };
    const force = store().get('ui.forceState') || 'auto';
    const cached = (store().get(CACHE_PATH) || {})[keyOf(params.ownerId, path)];
    if (force === 'offline' || force === 'reconnecting' || files().isOffline(owner.computerId)) {
      return cached ? { phase: 'cached', owner, record: cached.record, at: cached.at } : { phase: 'offline', owner };
    }
    if (force === 'loading' || force === 'error') return { phase: force, owner };
    const record = ops().recordOf(params.ownerId, path);
    if (!record) return { phase: 'missing', owner };
    if (force === 'empty' || record.size === 0) return { phase: 'empty', owner, record };
    return { phase: force === 'stale' ? 'stale' : 'content', owner, record };
  }

  const computerName = (owner) => {
    const c = (store().get('computers') || []).find((x) => x.id === owner.computerId);
    return c ? c.name : 'The computer';
  };

  Fam.registerScreen('SC-31', {
    title: (params) => Fam.text.safe(Fam.path.basename(pathOfParams(params)) || 'File preview'),
    module: 'files',
    render(ctx, el) {
      const params = ctx.params;
      const path = pathOfParams(params);
      const key = keyOf(params.ownerId, path);
      const reg = files().registry;
      const notices = h('div', { class: 'sc31-notices' });
      const stage = h('div', { class: 'sc31-stage' });
      const findStatus = h('span', { class: 'sc31-find__status', role: 'status' });
      const findInput = h('input', {
        class: 'fam-input sc31-find__input', type: 'search', placeholder: 'Find in file', autocomplete: 'off', spellcheck: 'false',
        aria: { label: 'Find in file' },
        on: { input: () => runFind(0) },
      });
      const findBar = h('div', { class: 'sc31-find', role: 'search', hidden: true },
        findInput,
        Fam.ui.iconButton({ icon: 'arrow-up', label: 'Previous match', onClick: () => runFind(-1) }),
        Fam.ui.iconButton({ icon: 'arrow-down', label: 'Next match', onClick: () => runFind(1) }),
        findStatus,
        Fam.ui.iconButton({ icon: 'close', label: 'Close find', onClick: () => closeFind() }));
      ctx.body.append(h('div', { class: 'sc31' }, notices, findBar, stage));
      ctx.dock.hidden = true; // the only bottom chrome is one quiet status line, when the file is read-only

      let current = { phase: 'loading' };
      let handles = [];
      let routed = false;

      const primary = () => handles[0] || null;
      const prefs = () => readPrefs(key);
      const record = () => current.record;
      const phaseHasContent = () => ['content', 'stale', 'cached'].indexOf(current.phase) >= 0;

      // ---- viewers -----------------------------------------------------------------------------------------------
      function routeTo(screen) { ops().openRoute(ctx.entry, screen, ops().paramsOf(params.ownerId, record())); }

      function disposeViewers() {
        handles.forEach((handle) => handle.cleanup());
        handles = [];
      }

      function mountOne(view) {
        const p = prefs();
        const host = h('div', { class: 'sc31-view' });
        stage.append(host);
        return reg.mount(ctx, host, record(), {
          chrome: false, layout: ctx.layout.get(), view, wrap: p.wrap, original: Boolean(p.original),
          line: params.line ? Number(params.line) : undefined, onRoute: routeTo, onOpenHex: () => routeTo('SC-36'),
        });
      }

      function mountViewers() {
        disposeViewers();
        Fam.clear(stage);
        handles = [mountOne(prefs().view)];
        stage.style.setProperty('--sc31-zoom', String(prefs().zoom || ZOOM.initial));
        routeToOwnViewer();
      }

      // Images, archives and unknown binaries have their own screens (SC-69, SC-70, SC-36). The router runs after this
      // render has finished, so the stack is not changed while the screen is still mounting.
      // files-01 sniffs HEIF as plain binary; the type the computer reported sends it to SC-69, which shows it or says
      // the phone cannot.
      const isHeif = (r) => r.family === HEIF_FAMILY;
      function ownScreenOf(r) { return isHeif(r) ? { screen: IMAGE_SCREEN, family: HEIF_FAMILY } : files().routeOf(r); }

      function routeToOwnViewer() {
        const route = ownScreenOf(record());
        if (!route.screen || routed) return;
        routed = true;
        Promise.resolve().then(() => { if (!ctx.entry.scope.disposed) routeTo(route.screen); });
      }

      // Rows of ⋮ › Details: where the file is, what it was detected as, and the static-preview note for HTML.
      function detailLines() {
        const r = record();
        // A file with no seeded content cannot be sniffed: fall back to the type the computer reported.
        const label = r.content === undefined || isHeif(r) ? r.detect : primary() ? primary().detection.label : reg.detect(r).label;
        const lines = [Fam.text.safe(r.relPath.includes('/') ? r.relPath : ROOT_FOLDER_LABEL + ': ' + r.relPath), 'Detected: ' + label, Fam.format.bytes(r.size), 'Modified ' + ops().stampOf(r.mtime)];
        if (params.line) lines.push('Line ' + params.line);
        if (primary() && primary().detection.family === 'html') lines.push(SCRIPTS_OFF_NOTE);
        return lines;
      }

      function showDetails() {
        Fam.ui.dialog({ title: 'Details', body: h('div', null, detailLines().map((line) => h('p', { class: 'fam-dialog__text' }, line))), actions: [{ label: 'Close', variant: 'text', autofocus: true }] });
      }

      // ---- states --------------------------------------------------------------------------------------------------
      // The one-line state of the Explorer: icon, text, text buttons.
      function showLine(icon, text, actions, tooltip) {
        disposeViewers();
        Fam.clear(stage);
        stage.append(ops().stateLine(icon, text, actions, tooltip));
      }

      function showSkeleton() {
        disposeViewers();
        Fam.clear(stage);
        stage.append(Fam.ui.skeleton({ rows: SKELETON_ROWS }));
      }

      function showState() {
        const name = computerName(current.owner || {});
        switch (current.phase) {
          case 'loading': showSkeleton(); break;
          case 'error': showLine('warning', 'No answer', [{ label: 'Retry', onClick: () => { paint(); ctx.announce('Trying again', 'polite'); } }], name + ' did not answer.'); break;
          case 'offline': showLine('debug-disconnect', 'Not connected', [{ label: 'Connect', onClick: () => paint() }], name); break;
          case 'empty': showLine('file', 'This file is empty.'); break;
          case 'missing': showLine('question', 'This file is not available.', [{ label: 'Back', onClick: () => Fam.router.back() }]); break;
          default: mountViewers();
        }
      }

      function renderNotices() {
        Fam.clear(notices);
        Fam.clear(ctx.dock); // the bottom status line: read-only reason
        const r = record();
        if (current.phase === 'cached') {
          notices.append(Fam.ui.banner({ tone: 'warning', title: 'Saved copy from ' + Fam.format.time(current.at), text: computerName(current.owner) + ' is not reachable. Editing needs a connection.', actions: [{ label: 'Retry', onClick: () => paint() }] }));
        }
        if (current.phase === 'stale') {
          notices.append(Fam.ui.banner({ tone: 'warning', title: 'Updated ' + Fam.format.age(Fam.clock.now() - STALE_DEMO_MS), text: 'The view may be out of date.', actions: [{ label: 'Refresh', onClick: () => paint() }] }));
        }
        const caps = r && phaseHasContent() && primary() ? capsNow() : null;
        // The CSV table viewer states the row limit in its own status line; a second line above the table would stack.
        const statusLineCovers = caps && caps.tooManyRows && primary().detection.family === 'csv' && prefs().view !== 'source';
        if (caps && caps.target && !caps.editable && !statusLineCovers) {
          ctx.dock.append(h('p', { class: 'sc31-ro' }, Fam.icon('lock', { size: 16, label: 'Read-only' }), ops().readOnlyText(caps.reason)));
        }
        ctx.dock.hidden = !ctx.dock.firstChild;
      }

      // ---- capabilities and views -----------------------------------------------------------------------------------
      function capsNow() {
        const r = record();
        const family = primary() ? primary().detection.family : reg.detect(r).family;
        const rowCount = family === 'csv' ? files().source(r).lineCount - 1 : 0;
        const caps = ops().capsOf(r, { family, rowCount, readOnly: params.readonly === '1' });
        if (caps.editable && current.phase === 'cached') return Object.assign({}, caps, { editable: false, reason: 'Needs a connection to edit.' });
        return caps;
      }

      // The registry offers at most two views (owner rule R1: Tree | Source, Preview | Source, Table | Source); none for
      // plain text and code, so no switch.
      const twoViews = () => (primary().views.length === 2 ? primary().views : null);

      const currentView = (two) => (two.some((v) => v.id === prefs().view) ? prefs().view : two[0].id);

      // The switch lives in the app bar, before the action icons: a compact segmented control, or an icon toggle on a
      // narrow window.
      let switchEl = null;
      function renderSwitch() {
        if (switchEl) switchEl.remove();
        switchEl = null;
        const two = phaseHasContent() && primary() ? twoViews() : null;
        if (!two) return;
        const at = two.findIndex((v) => v.id === currentView(two));
        const other = two[1 - at];
        switchEl = ctx.layout.get().width < SWITCH_ICON_BELOW
          ? Fam.ui.iconButton({ icon: other.icon, label: 'Show ' + other.label, onClick: () => setView(other.id) })
          : Fam.ui.segmented({ label: 'View', items: two, value: two[at].id, onChange: (id) => setView(id) });
        switchEl.classList.add('sc31-switch');
        ctx.appbar.insertBefore(switchEl, ctx.appbar.querySelector('.fam-appbar__actions'));
      }

      // ---- actions -------------------------------------------------------------------------------------------------
      function setView(id) {
        writePrefs(key, { view: id });
        primary().setView(id);
        renderSwitch();
      }

      function saveCopy() {
        const r = record();
        const mime = primary().detection.binary ? 'application/octet-stream' : 'text/plain';
        Fam.ui.open('SC-79', { mode: 'save', fileName: r.name, sizeBytes: r.size, mime }).closed.then((res) => {
          if (res && res.saved) Fam.ui.toast({ text: 'Saved ' + Fam.text.safe(res.fileName) + ' to ' + res.folder });
        });
      }

      function copyPath() {
        ops().copyText(record().path).then((ok) => Fam.ui.toast({ text: ok ? 'Path copied' : 'Could not copy the path' }));
      }

      function mentionIn(session) {
        ops().mention(session.id, record());
        Fam.ui.toast({
          text: 'Added @' + Fam.text.safe(record().relPath) + ' to the message',
          action: { label: 'Open chat', onClick: () => Fam.router.go(Fam.router.link('SC-15', { sessionId: session.id })) },
        });
      }

      function mention() {
        const targets = ops().mentionTargets(params.ownerId);
        if (!targets.length) { Fam.ui.toast({ text: 'Start a session in this project to mention a file.' }); return; }
        if (targets.length === 1) { mentionIn(targets[0]); return; }
        Fam.ui.menu({
          anchor: ctx.appbar, title: 'Mention in which session?',
          items: targets.map((s) => ({ label: Fam.text.safe(s.name || s.title), onClick: () => mentionIn(s) })),
        });
      }

      function toggleWrap() {
        const wrap = !prefs().wrap;
        writePrefs(key, { wrap });
        handles.forEach((handle) => handle.setWrap(wrap));
        renderActions();
      }

      // Source shows the raw bytes instead of the pretty-printed text.
      function toggleOriginal() {
        const original = !prefs().original;
        writePrefs(key, { original });
        handles.forEach((handle) => handle.setOriginal(original));
        renderActions();
      }

      // App bar: the Edit icon and ⋮ (the view switch sits before them). The menu holds Save a copy, Copy path, Mention in
      // chat, Show original (structured files), Find and Details.
      function renderActions() {
        renderSwitch();
        if (!record() || !phaseHasContent() || !primary()) { ctx.setActions([]); return; }
        const r = record();
        const caps = capsNow();
        const menu = [];
        if (!r.protected) menu.push({ label: 'Save a copy', icon: 'save-as', onClick: () => saveCopy() });
        if (!r.protected && WRAPPABLE.indexOf(primary().detection.family) >= 0) menu.push({ label: 'Wrap lines', icon: 'word-wrap', checked: Boolean(prefs().wrap), onClick: toggleWrap });
        menu.push({ label: 'Copy path', icon: 'copy', onClick: copyPath }, { label: 'Mention in chat', icon: 'mention', onClick: mention });
        if (!r.protected && STRUCTURED.indexOf(primary().detection.family) >= 0) menu.push({ label: prefs().original ? 'Show formatted' : 'Show original', icon: 'file-code', onClick: () => toggleOriginal() });
        menu.push({ label: 'Find in file', icon: 'search', onClick: () => openFind() });
        if (!r.protected && CODE_COLOURED.indexOf(primary().detection.family) >= 0) menu.push({ label: 'Code theme', icon: 'code', value: Fam.lib.system.codeTheme.label(), onClick: () => Fam.ui.open('SC-101') });
        menu.push({ label: 'Details', icon: 'info', onClick: showDetails });
        const list = [];
        if (caps.editable) list.push({ icon: 'edit', label: 'Edit', onClick: () => ops().openEditor(ctx.entry, params.ownerId, r, caps.target) });
        list.push({ icon: 'kebab-vertical', label: 'More actions', menu });
        ctx.setActions(list);
      }

      // ---- find ----------------------------------------------------------------------------------------------------
      function runFind(dir) {
        const handle = handles[handles.length - 1];
        const result = handle ? handle.find(findInput.value, dir) : { count: 0, index: -1 };
        findStatus.textContent = findInput.value === '' ? '' : result.count === 0 ? 'No matches' : (result.index + 1) + ' of ' + result.count;
      }
      function openFind() {
        if (!phaseHasContent()) return;
        findBar.hidden = false;
        findInput.focus();
        findInput.select();
      }
      function closeFind() {
        findBar.hidden = true;
        findInput.value = '';
        findStatus.textContent = '';
        runFind(0);
      }

      // ---- paint ---------------------------------------------------------------------------------------------------
      function setHeader() {
        const r = record();
        ctx.setTitle(Fam.text.safe(r ? r.name : Fam.path.basename(path) || 'File preview'));
      }

      // Re-resolves the state and redraws the stage and the actions. The screen root is kept.
      function paint() {
        current = resolve(params, path);
        setHeader();
        showState();
        if (phaseHasContent()) {
          store().update(CACHE_PATH, (all) => Object.assign({}, all, { [key]: { record: record(), at: current.phase === 'cached' ? current.at : Fam.clock.now() } }));
          if (current.phase !== 'cached') ops().recordRecent(current.owner.computerId, record().path);
        }
        renderNotices();
        renderActions();
        findBar.hidden = findBar.hidden || !phaseHasContent();
      }

      function phaseKey() { return resolve(params, path).phase; }

      // ---- wiring --------------------------------------------------------------------------------------------------
      ctx.onLayout(() => { if (handles.length) renderSwitch(); });
      ctx.subscribe('ui.forceState', () => paint());
      ctx.subscribe('computers', () => { if (phaseKey() !== current.phase) paint(); });
      ctx.listen(el, 'keydown', (e) => {
        if (e.key === 'Escape' && !findBar.hidden && findBar.contains(document.activeElement)) { e.stopPropagation(); closeFind(); }
      });
      ctx.listen(document, 'keydown', (e) => {
        const key = (e.ctrlKey || e.metaKey) ? e.key.toLowerCase() : '';
        if (!key || !ctx.isVisible() || Fam.ui.topOverlay()) return;
        if (key === 'f') { e.preventDefault(); openFind(); }
        if (key === 'p' && current.owner) { e.preventDefault(); Fam.ui.open('SC-30', { ownerId: params.ownerId }); }
      });
      ctx.listen(stage, 'wheel', (e) => {
        if (!e.ctrlKey || !phaseHasContent()) return;
        e.preventDefault();
        const next = (prefs().zoom || ZOOM.initial) + (e.deltaY < 0 ? ZOOM.step : -ZOOM.step);
        const zoom = Math.min(ZOOM.max, Math.max(ZOOM.min, next));
        writePrefs(key, { zoom });
        stage.style.setProperty('--sc31-zoom', String(zoom));
      }, { passive: false });
      ctx.onDispose(disposeViewers);
      paint();
    },
  });
}(window.Fam = window.Fam || {}));
