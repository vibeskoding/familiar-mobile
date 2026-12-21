(function (Fam) {
  'use strict';
  // files-02 (owner b13-browser): the breadcrumb folder browser shared by SC-12, SC-17 and SC-29, plus the entry
  // presentation helpers (iconFor, familyOf, metaText). Data comes from files-12 (Fam.lib.files.listDir/stat).
  // Styles: css/lib/files-02.css (prefix .fam-fb). Call everything at render time, never at load time.
  const files = (Fam.lib.files = Fam.lib.files || {});
  const h = Fam.h;

  const SKELETON_ROWS = 5;
  const COMPACT_TAIL_SEGMENTS = 2;
  const ICON_SIZE = 20;
  const CRUMB_ICON_PX = 14;
  const FORCE_PATH = 'ui.forceState';
  const STALE_TEXT = 'Updated 3 min ago';
  const SORTERS = {
    name: (a, b) => a.name.localeCompare(b.name, undefined, { sensitivity: 'base', numeric: true }),
    modified: (a, b) => b.mtime - a.mtime || SORTERS.name(a, b),
    size: (a, b) => (b.size || 0) - (a.size || 0) || SORTERS.name(a, b),
  };
  const FAMILY_ICON = {
    folder: 'folder', symlink: 'file-symlink-file', protected: 'lock', markdown: 'markdown', code: 'file-code',
    html: 'browser', csv: 'table', json: 'json', xml: 'file-code', yaml: 'file-code', toml: 'file-code',
    image: 'file-media', heif: 'file-media', svg: 'file-media', ico: 'file-media', tiff: 'file-media',
    pdf: 'file-pdf', office: 'file', video: 'file-media', audio: 'file-media', archive: 'file-zip',
    notebook: 'book', diff: 'diff', log: 'output', text: 'file-text', sqlite: 'database', font: 'text-size',
    binary: 'file-binary',
  };

  // ---- entry presentation (shared with SC-30, SC-29 menus, SC-12) ---------------------------------------------------
  const isFolderLike = (entry) => entry.kind === 'dir' || (entry.kind === 'symlink' && entry.targetKind === 'dir');

  files.isFolderLike = isFolderLike;
  files.familyOf = (entry) => entry.family;
  files.iconFor = function iconFor(entry) {
    if (!entry.readable) return 'lock';
    return FAMILY_ICON[entry.kind === 'symlink' ? 'symlink' : entry.family] || 'file';
  };
  // Material Icon Theme icon (Fam.icons.file) for plain files and folders; codicons for the special states
  // (unreadable, protected, symlink), which keep their own glyphs. `open` selects the open-folder variant.
  files.iconNode = function iconNode(entry, size, open) {
    const special = !entry.readable || entry.protected || entry.kind === 'symlink';
    if (Fam.icons.file && !special) return Fam.icons.file(entry.name, { folder: isFolderLike(entry), open: Boolean(open), size });
    return Fam.icon(open && entry.kind === 'dir' ? 'folder-opened' : files.iconFor(entry), { size });
  };
  files.metaText = function metaText(entry) {
    const age = Fam.format.age(entry.mtime);
    return entry.kind === 'file' ? Fam.format.bytes(entry.size) + ' · ' + age : age;
  };

  // ---- pure helpers -----------------------------------------------------------------------------------------------
  function sortEntries(entries, key) {
    const cmp = SORTERS[key] || SORTERS.name;
    return entries.slice().sort((a, b) => (isFolderLike(b) - isFolderLike(a)) || cmp(a, b));
  }

  // Segments from the root to `path`; root label is the folder name (or "/" for the computer root).
  function crumbSegments(rootPath, path, rootLabel) {
    const rel = files.relativePath(rootPath, path);
    const segments = [{ label: rootLabel, path: rootPath }];
    rel.split('/').filter(Boolean).forEach((name) => segments.push({ label: name, path: files.joinPath(segments[segments.length - 1].path, name) }));
    return segments;
  }

  function rowLabel(entry, subtitle, reason) {
    const kind = entry.kind === 'symlink' ? 'symbolic link' : entry.kind === 'dir' ? 'folder' : entry.protected ? 'protected file' : 'file';
    return [Fam.text.safe(entry.name), kind, subtitle, entry.ignored ? 'ignored by .gitignore' : null, reason].filter(Boolean).join(', ');
  }

  function subtitleOf(entry) {
    if (!entry.readable) return 'No permission to read';
    if (entry.protected) return 'Protected';
    if (entry.kind === 'symlink') return '→ ' + Fam.text.safe(entry.target) + (entry.outside ? ' · outside project' : '');
    return files.metaText(entry);
  }

  const computerName = (computerId) => {
    const c = (Fam.store.get('computers') || []).find((x) => x.id === computerId);
    return c ? c.name : 'This computer';
  };

  // ---- browser ----------------------------------------------------------------------------------------------------
  // createBrowser(ctx, opts) -> {el, navigate, up, refresh, path, setFilter, setShowHidden, setShowIgnored, setSort,
  //   setRoot, focusFirst, state}. Listing is synchronous; 'loading' appears only when the panel forces it.
  files.createBrowser = function createBrowser(ctx, options) {
    const o = Object.assign({ rootPath: '/', foldersOnly: false, showHidden: false, showIgnored: true, filter: '', sort: 'name', followSymlinks: 'confirm' }, options);
    o.rootPath = files.resolvePath('/', o.rootPath);
    const start = files.resolvePath('/', o.path || o.rootPath);
    const view = { path: Fam.path.isInside(start, [o.rootPath]) ? start : o.rootPath, filter: o.filter, showHidden: o.showHidden, showIgnored: o.showIgnored, sort: o.sort };
    let listing = { ok: true, entries: [] };
    let disposed = false;
    ctx.onDispose(() => { disposed = true; });

    const crumbs = h('nav', { class: 'fam-fb__crumbs', 'aria-label': 'Folder path' });
    const body = h('div', { class: 'fam-fb__body' });
    const el = h('div', { class: 'fam-fb', dataset: { computer: o.computerId } }, crumbs, body);

    const forced = () => Fam.store.get(FORCE_PATH) || 'auto';
    const isCompact = () => {
      if (o.compact !== undefined) return o.compact;
      const l = Fam.layout.get();
      return l.sizeClass === 'compact' || l.heightClass === 'compact';
    };

    // -- state ---------------------------------------------------------------------------------------------------
    function effective() {
      const force = forced();
      if (force === 'loading') return { kind: 'loading' };
      if (force === 'error') return { kind: 'error', error: 'timeout' };
      if (force === 'offline' || force === 'reconnecting') return { kind: force };
      if (!listing.ok) return { kind: listing.error === 'offline' ? 'offline' : 'error', error: listing.error };
      if (force === 'empty' || !listing.entries.length) return { kind: 'empty' };
      const shown = visibleEntries();
      return { kind: shown.length ? 'content' : 'filtered', stale: force === 'stale' };
    }

    function visibleEntries() {
      const needle = view.filter.trim().toLowerCase();
      const kept = listing.entries.filter((e) => (view.showHidden || !e.hidden) && (view.showIgnored || !e.ignored)
        && (!needle || e.name.toLowerCase().indexOf(needle) >= 0));
      return sortEntries(kept, view.sort);
    }

    function load() { listing = files.listDir(o.computerId, view.path); }

    // -- rows ----------------------------------------------------------------------------------------------------
    const isDisabled = (entry) => o.foldersOnly && (!isFolderLike(entry) || !entry.readable);

    function rowFor(entry) {
      const disabled = isDisabled(entry);
      const subtitle = subtitleOf(entry);
      const reason = disabled && entry.readable ? 'not selectable' : null;
      const trailing = o.renderTrailing ? o.renderTrailing(entry) : null;
      const row = h('button', {
        type: 'button', tabindex: '-1', class: ['fam-fb__row', entry.ignored ? 'is-ignored' : '', disabled ? 'is-disabled' : '', entry.kind === 'symlink' ? 'is-link' : ''],
        'aria-disabled': disabled ? 'true' : null, dataset: { path: entry.path, kind: entry.kind },
        'aria-label': rowLabel(entry, subtitle, reason),
        on: { click: () => activate(entry), focus: () => { markActive(row); if (o.onSelect) o.onSelect(entry); } },
      },
      h('span', { class: ['fam-fb__icon', isFolderLike(entry) ? 'is-folder' : ''] }, files.iconNode(entry, ICON_SIZE)),
      h('span', { class: 'fam-fb__text' }, h('span', { class: 'fam-fb__name' }, Fam.text.safe(entry.name)), h('span', { class: 'fam-fb__meta' }, subtitle)),
      trailing ? h('span', { class: 'fam-fb__trail' }, trailing) : null,
      isFolderLike(entry) && !disabled ? h('span', { class: 'fam-fb__chev' }, Fam.icon('chevron-right', { size: 16 })) : null);
      if (o.menuItems && Fam.ui.contextMenu) Fam.ui.contextMenu(row, () => o.menuItems(entry));
      return h('li', { class: 'fam-fb__item' }, row);
    }

    function markActive(row) {
      body.querySelectorAll('.fam-fb__row[tabindex="0"]').forEach((r) => { r.tabIndex = -1; });
      row.tabIndex = 0;
    }

    function onListKey(event) {
      const rows = Array.from(body.querySelectorAll('.fam-fb__row'));
      const at = rows.indexOf(document.activeElement);
      const jump = { ArrowDown: at + 1, ArrowUp: at - 1, Home: 0, End: rows.length - 1 }[event.key];
      if (jump === undefined || at < 0) return;
      event.preventDefault();
      rows[Math.max(0, Math.min(rows.length - 1, jump))].focus();
    }

    // -- panels --------------------------------------------------------------------------------------------------
    function actionsFor(error) {
      const retry = { label: 'Retry', onClick: refresh };
      const upAction = view.path !== o.rootPath ? [{ label: 'Go up', onClick: () => api.up(), variant: 'text' }] : [];
      const extra = o.errorActions ? o.errorActions(error) || [] : [];
      return [retry].concat(upAction, extra);
    }

    function panel(st) {
      const name = computerName(o.computerId);
      const panels = {
        empty: { icon: 'folder', title: o.emptyText || 'This folder is empty', text: 'Nothing here yet.' },
        error: { icon: 'warning', title: 'Could not read this folder', text: name + ' did not answer. Is it awake and is your VPN on?', actions: actionsFor('timeout') },
        offline: { icon: 'debug-disconnect', title: o.offlineTitle || 'Files need a connection', text: name + ' is not connected. Browsing resumes when it is back.', actions: actionsFor('offline') },
        reconnecting: { icon: 'sync', title: 'Reconnecting to ' + name, text: 'Files need a connection. Browsing resumes when it is back.' },
        filtered: { icon: 'search', title: view.filter.trim() ? 'No match for “' + view.filter.trim() + '”' : 'Nothing to show', text: view.filter.trim() ? 'Try a different name.' : 'Hidden or ignored items are not shown.', actions: view.filter.trim() && o.onFilterClear ? [{ label: 'Clear', onClick: () => { api.setFilter(''); o.onFilterClear(); } }] : [] },
      };
      if (st.kind === 'error' && st.error === 'missing') Object.assign(panels.error, { title: 'Folder no longer exists', text: 'It may have been moved or deleted on ' + name + '.', actions: actionsFor('missing') });
      if (st.kind === 'error' && st.error === 'denied') Object.assign(panels.error, { title: 'No permission to read this folder', text: 'Check its permissions on ' + name + '.', actions: actionsFor('denied') });
      return Fam.ui.emptyState(panels[st.kind]);
    }

    // -- render --------------------------------------------------------------------------------------------------
    function renderCrumbs() {
      const rootLabel = o.rootLabel || (o.rootPath === '/' ? '/' : Fam.path.basename(o.rootPath));
      const all = crumbSegments(o.rootPath, view.path, rootLabel);
      const compact = isCompact() && all.length > COMPACT_TAIL_SEGMENTS;
      const shown = compact ? all.slice(-COMPACT_TAIL_SEGMENTS) : all;
      const hidden = compact ? all.slice(0, -COMPACT_TAIL_SEGMENTS) : [];
      const items = [];
      if (hidden.length) {
        items.push(h('li', { class: 'fam-fb__crumb' }, h('button', {
          type: 'button', class: 'fam-fb__crumbbtn', 'aria-label': 'Show parent folders', 'aria-haspopup': 'menu',
          on: { click: (e) => Fam.ui.menu({ anchor: e.currentTarget, title: 'Go to', items: hidden.map((s) => ({ label: s.label === '/' ? 'Root folder' : s.label, fileName: s.label, folder: true, onClick: () => api.navigate(s.path) })) }) },
        }, '…')));
      }
      shown.forEach((seg, i) => {
        const last = i === shown.length - 1;
        items.push(h('li', { class: 'fam-fb__crumb' }, last
          ? h('span', { class: 'fam-fb__crumbhere', 'aria-current': 'page' }, Fam.icons.file(seg.label, { folder: true, open: true, size: CRUMB_ICON_PX }), Fam.text.safe(seg.label))
          : h('button', { type: 'button', class: 'fam-fb__crumbbtn', 'aria-label': seg.label === '/' ? 'Root folder' : null, on: { click: () => api.navigate(seg.path) } }, Fam.icons.file(seg.label, { folder: true, size: CRUMB_ICON_PX }), Fam.text.safe(seg.label))));
      });
      Fam.clear(crumbs).append(h('ol', { class: 'fam-fb__trail-list' }, items));
    }

    function renderBody(focusName) {
      const hadFocus = el.contains(document.activeElement);
      const st = effective();
      el.dataset.state = st.kind;
      Fam.clear(body);
      if (st.kind === 'loading') body.append(Fam.ui.skeleton({ rows: SKELETON_ROWS }));
      else if (st.kind !== 'content') body.append(panel(st));
      else {
        if (st.stale) body.append(Fam.ui.banner({ tone: 'warning', text: STALE_TEXT, actions: [{ label: 'Refresh', onClick: refresh }] }));
        const list = h('ul', { class: 'fam-fb__list', 'aria-label': 'Contents of ' + Fam.text.safe(Fam.path.basename(view.path)), on: { keydown: onListKey } }, visibleEntries().map(rowFor));
        body.append(list);
        const target = (focusName && list.querySelector('[data-path="' + CSS.escape(files.joinPath(view.path, focusName)) + '"]')) || list.querySelector('.fam-fb__row');
        if (target) { target.tabIndex = 0; if (hadFocus) target.focus(); }
      }
      if (hadFocus && st.kind !== 'content') api.focusFirst();
    }

    function renderAll(focusName) { renderCrumbs(); renderBody(focusName); }

    function announceFolder() {
      const st = effective();
      const count = st.kind === 'content' ? visibleEntries().length : 0;
      ctx.announce(Fam.path.basename(view.path) + ', ' + Fam.format.count(count, 'item'), 'polite');
    }

    // -- navigation ----------------------------------------------------------------------------------------------
    function go(path, focusName) {
      const next = files.resolvePath('/', path);
      view.path = Fam.path.isInside(next, [o.rootPath]) ? next : o.rootPath;
      load();
      renderAll(focusName);
      announceFolder();
      if (o.onNavigate) o.onNavigate(view.path);
    }

    function refresh() { load(); renderAll(); }

    function open(entry) {
      if (isFolderLike(entry)) go(entry.path);
      if (o.onActivate) o.onActivate(entry);
    }

    function activate(entry) {
      if (isDisabled(entry)) return;
      if (entry.kind === 'symlink' && entry.outside && o.followSymlinks !== 'silent') {
        Fam.ui.open('SC-71', { computerId: o.computerId, path: entry.path }).closed.then((result) => { if (!disposed && result === 'open') open(entry); });
        return;
      }
      open(entry);
    }

    const api = {
      el,
      navigate: (path) => go(path),
      up() {
        if (view.path === o.rootPath) return false;
        go(Fam.path.dirname(view.path), Fam.path.basename(view.path));
        return true;
      },
      refresh,
      path: () => view.path,
      setRoot(rootPath) { o.rootPath = files.resolvePath('/', rootPath); go(o.rootPath); },
      setFilter(text) { view.filter = String(text); renderBody(); },
      setShowHidden(on) { view.showHidden = Boolean(on); renderBody(); },
      setShowIgnored(on) { view.showIgnored = Boolean(on); renderBody(); },
      setSort(key) { view.sort = key; renderBody(); },
      focusFirst() {
        const target = body.querySelector('.fam-fb__row[tabindex="0"]') || body.querySelector('button') || crumbs.querySelector('button');
        if (target) target.focus();
      },
      state() {
        const st = effective();
        return { kind: st.kind, error: st.error || null, path: view.path, count: st.kind === 'content' ? visibleEntries().length : 0, total: listing.ok ? listing.entries.length : 0 };
      },
    };

    // Backspace (outside text fields) and Alt+ArrowLeft go up one level; Escape is left to the shell.
    ctx.listen(el, 'keydown', (e) => {
      const typing = /^(INPUT|TEXTAREA|SELECT)$/.test(e.target.tagName);
      if ((e.key === 'Backspace' && !typing) || (e.key === 'ArrowLeft' && e.altKey)) { e.preventDefault(); api.up(); }
    });
    ctx.subscribe(FORCE_PATH, () => renderAll());
    ctx.select((s) => ((s.computers || []).find((c) => c.id === o.computerId) || {}).status, () => refresh());
    ctx.onLayout(renderCrumbs);

    load();
    renderBody();
    return api;
  };
}(window.Fam = window.Fam || {}));
