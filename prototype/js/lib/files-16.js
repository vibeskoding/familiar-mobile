(function (Fam) {
  'use strict';
  // files-16 (owner b13-browser): the Explorer tree (redesign §18) used by SC-29 and SC-17. One inline tree with
  // chevrons, everything shown (dotfiles included, ignored entries dimmed), git colours and letter badges.
  // Styles: css/lib/files-16.css (.fam-ft). Listing data: files-12. Call at render time only.
  const files = Fam.lib.files = Fam.lib.files || {};
  const h = Fam.h;

  const ICON_SIZE = 16;
  const STATE_ICON_SIZE = 20;
  const MAX_STICKY_LEVELS = 3;
  const FORCE_PATH = 'ui.forceState';
  const STALE_TEXT = 'Updated 3 min ago';
  const SKELETON_ROWS = 6;
  const GIT_WORD = { U: 'untracked', A: 'added', M: 'modified', D: 'deleted', R: 'renamed', C: 'in conflict' };
  const GIT_CLASS = { U: 'untracked', A: 'added', M: 'modified', D: 'deleted', R: 'renamed', C: 'conflict' };
  const MESSAGES = { denied: 'No permission to read this folder', missing: 'Folder no longer exists', offline: 'Not connected', empty: 'Empty folder' };
  const PROTECTED_TEXT = 'Protected file. Familiar does not open secrets or sign-in files.';
  const byName = (a, b) => a.name.localeCompare(b.name, undefined, { sensitivity: 'base', numeric: true });
  const isFolder = (entry) => files.isFolderLike(entry);

  // Folders first, then natural name order (VS Code default). O(n log n) per folder.
  const sortEntries = (entries) => entries.slice().sort((a, b) => (isFolder(b) - isFolder(a)) || byName(a, b));

  function labelOf(entry, open) {
    const kind = isFolder(entry) ? 'folder' : entry.protected ? 'protected file' : 'file';
    const git = entry.git ? GIT_WORD[entry.git] : entry.gitDot ? 'contains changes' : null;
    return [Fam.text.safe(entry.name), kind, git, entry.ignored ? 'ignored by git' : null, isFolder(entry) ? (open ? 'expanded' : 'collapsed') : null].filter(Boolean).join(', ');
  }

  const computerName = (computerId) => {
    const c = (Fam.store.get('computers') || []).find((x) => x.id === computerId);
    return c ? c.name : 'This computer';
  };

  // createTree(ctx, opts) -> {el, refresh, setRoot, reveal, focusFirst, expanded, state}
  // opts: computerId, rootPath, expanded:[paths], selectedPath, onToggle(paths), onActivate(entry),
  //   onDeleted(entry), menuItems(entry), dragPath(entry) -> relative path or null, errorActions(error)
  files.createTree = function createTree(ctx, options) {
    const o = Object.assign({ expanded: [] }, options);
    o.rootPath = files.resolvePath('/', o.rootPath);
    const open = new Set(o.expanded);
    let rows = [];
    let rootListing = { ok: true, entries: [] };
    let activePath = null;
    let selectedPath = o.selectedPath || null;
    let disposed = false;
    ctx.onDispose(() => { disposed = true; });

    const body = h('div', { class: 'fam-ft__body' });
    const el = h('div', { class: 'fam-ft', dataset: { computer: o.computerId } }, body);

    // -- data ----------------------------------------------------------------------------------------------------
    function collect(path, level, out) {
      const res = files.listDir(o.computerId, path);
      if (!res.ok || !res.entries.length) {
        out.push({ message: MESSAGES[res.ok ? 'empty' : res.error] || MESSAGES.missing, level });
        return;
      }
      sortEntries(res.entries).forEach((entry) => {
        out.push({ entry, level });
        if (isFolder(entry) && open.has(entry.path)) collect(entry.path, level + 1, out);
      });
    }

    function load() {
      rootListing = files.listDir(o.computerId, o.rootPath);
      rows = [];
      if (rootListing.ok) sortEntries(rootListing.entries).forEach((entry) => {
        rows.push({ entry, level: 0 });
        if (isFolder(entry) && open.has(entry.path)) collect(entry.path, 1, rows);
      });
    }

    function effective() {
      const force = Fam.store.get(FORCE_PATH) || 'auto';
      if (force === 'loading') return { kind: 'loading' };
      if (force === 'error') return { kind: 'error', error: 'timeout' };
      if (force === 'offline' || force === 'reconnecting') return { kind: force };
      if (!rootListing.ok) return { kind: rootListing.error === 'offline' ? 'offline' : 'error', error: rootListing.error };
      if (force === 'empty' || !rootListing.entries.length) return { kind: 'empty' };
      return { kind: 'content', stale: force === 'stale' };
    }

    // -- rows ----------------------------------------------------------------------------------------------------
    function badgeFor(entry) {
      if (entry.git) return h('span', { class: 'fam-ft__badge', 'aria-hidden': 'true' }, entry.git);
      if (entry.gitDot && !entry.ignored) return h('span', { class: 'fam-ft__dot', 'aria-hidden': 'true' });
      return null;
    }

    function rowFor(item) {
      const { entry, level } = item;
      const folder = isFolder(entry);
      const isOpen = folder && open.has(entry.path);
      const status = entry.git || entry.gitDot;
      const row = h('div', {
        class: ['fam-ft__row', level < MAX_STICKY_LEVELS ? 'is-pinnable' : '', entry.ignored ? 'is-ignored' : '', status && !entry.ignored ? 'is-git-' + GIT_CLASS[status] : '', entry.git === 'D' ? 'is-deleted' : '', entry.path === selectedPath ? 'is-selected' : ''],
        role: 'treeitem', tabindex: '-1', 'aria-level': String(level + 1), 'aria-expanded': folder ? String(isOpen) : null,
        'aria-selected': entry.path === selectedPath ? 'true' : null, 'aria-label': labelOf(entry, isOpen),
        dataset: { path: entry.path, kind: entry.kind, level: String(level) }, style: '--fam-ft-level:' + level,
        on: { click: () => { select(row); activate(entry); }, focus: () => { activePath = entry.path; } },
      },
      h('span', { class: 'fam-ft__chev' }, folder ? Fam.icon(isOpen ? 'chevron-down' : 'chevron-right', { size: ICON_SIZE }) : null),
      h('span', { class: 'fam-ft__icon', dataset: { family: folder ? 'folder' : entry.family } }, files.iconNode(entry, ICON_SIZE, isOpen)),
      h('span', { class: 'fam-ft__name' }, Fam.text.safe(entry.name)),
      badgeFor(entry));
      if (o.menuItems && Fam.ui.contextMenu) Fam.ui.contextMenu(row, () => o.menuItems(entry));
      makeDraggable(row, entry);
      return row;
    }

    // Files can be dragged onto the message field: the payload is the path relative to the explorer root.
    function makeDraggable(row, entry) {
      const mime = Fam.lib.chat && Fam.lib.chat.composer && Fam.lib.chat.composer.DRAG_MIME;
      const path = o.dragPath && !isFolder(entry) && !entry.protected && entry.git !== 'D' ? o.dragPath(entry) : null;
      if (!mime || !path) return;
      row.draggable = true;
      row.addEventListener('dragstart', (event) => {
        event.dataTransfer.setData(mime, path);
        event.dataTransfer.effectAllowed = 'copy';
      });
    }

    function messageRow(item) {
      return h('div', { class: 'fam-ft__message', role: 'none', style: '--fam-ft-level:' + item.level }, item.message);
    }

    function select(row) {
      body.querySelectorAll('.fam-ft__row[tabindex="0"]').forEach((r) => { r.tabIndex = -1; });
      row.tabIndex = 0;
    }

    // -- panels --------------------------------------------------------------------------------------------------
    // The same connection action as the chat banner (system-03 status table): "Retry now" or "Connect"; plain
    // "Retry" when the table has none (connected, or an identity or sign-in problem) and for folder errors.
    function connectionAction() {
      const sys = Fam.lib.system;
      const action = sys && sys.connectionAction ? sys.connectionAction(sys.connectionInfo(o.computerId).status) : null;
      if (!action) return { label: 'Retry', onClick: refresh };
      return { label: action.label, onClick: () => { sys.runConnectionAction(action.kind, o.computerId); refresh(); } };
    }

    function actionsFor(error) {
      return [error === 'offline' ? connectionAction() : { label: 'Retry', onClick: refresh }].concat(o.errorActions ? o.errorActions(error) || [] : []);
    }

    // One sentence and a 20 px icon (plus Retry where it helps); no title, no second line.
    function panel(st) {
      const name = computerName(o.computerId);
      const messages = {
        empty: { icon: 'folder', text: 'This folder is empty.' },
        error: { icon: 'warning', text: 'Did not answer.', tip: name + ' did not answer.', actions: actionsFor('timeout') },
        offline: { icon: 'debug-disconnect', text: 'Not connected.', tip: name + ' is not connected.', actions: actionsFor('offline') },
        reconnecting: { icon: 'sync', text: 'Reconnecting…', tip: 'Reconnecting to ' + name },
      };
      if (st.error === 'missing') messages.error = { icon: 'warning', text: MESSAGES.missing + '.', actions: actionsFor('missing') };
      if (st.error === 'denied') messages.error = { icon: 'lock', text: MESSAGES.denied + '.', actions: actionsFor('denied') };
      const m = messages[st.kind];
      return h('div', { class: 'fam-ft__state', role: 'status' }, Fam.icon(m.icon, { size: STATE_ICON_SIZE }), h('span', { class: 'fam-ft__statetext', title: m.tip || null }, m.text),
        (m.actions || []).map((a) => Fam.ui.button({ label: a.label, variant: 'text', onClick: a.onClick })));
    }

    // Every open folder gets a group (folder row + its children) so that the folder row can stay pinned (position:
    // sticky) exactly while its children are in view, like VS Code sticky scroll. The groups are presentational.
    function appendRows(tree) {
      const stack = [{ level: -1, el: tree }];
      rows.forEach((item) => {
        while (stack[stack.length - 1].level >= item.level) stack.pop();
        const parent = stack[stack.length - 1].el;
        if (!item.entry) { parent.append(messageRow(item)); return; }
        const row = rowFor(item);
        if (isFolder(item.entry) && open.has(item.entry.path)) {
          const group = h('div', { class: 'fam-ft__group', role: 'none' }, row);
          parent.append(group);
          stack.push({ level: item.level, el: group });
        } else parent.append(row);
      });
    }

    // -- render --------------------------------------------------------------------------------------------------
    function render() {
      const hadFocus = el.contains(document.activeElement);
      const focusPath = hadFocus ? activePath : null;
      const st = effective();
      el.dataset.state = st.kind;
      Fam.clear(body);
      if (st.kind === 'loading') { body.append(Fam.ui.skeleton({ rows: SKELETON_ROWS })); return; }
      if (st.kind !== 'content') { body.append(panel(st)); return; }
      if (st.stale) body.append(Fam.ui.banner({ tone: 'warning', text: STALE_TEXT, actions: [{ label: 'Refresh', onClick: refresh }] }));
      const tree = h('div', { class: 'fam-ft__tree', role: 'tree', 'aria-label': 'Files', on: { keydown: onKey } });
      appendRows(tree);
      body.append(tree);
      const wanted = activePath && tree.querySelector('[data-path="' + CSS.escape(activePath) + '"]');
      const target = wanted || tree.querySelector('.fam-ft__row');
      if (target) { target.tabIndex = 0; if (focusPath) target.focus({ preventScroll: true }); }
    }

    function refresh() { load(); render(); }

    // -- interaction ---------------------------------------------------------------------------------------------
    function visibleRows() { return Array.from(body.querySelectorAll('.fam-ft__row')); }

    function setOpen(path, on) {
      if (on === open.has(path)) return;
      if (on) open.add(path); else open.delete(path);
      activePath = path;
      if (o.onToggle) o.onToggle(Array.from(open));
      refresh();
    }

    function toggleFolder(entry) {
      const wantOpen = !open.has(entry.path);
      if (wantOpen && entry.kind === 'symlink' && entry.outside) {
        Fam.ui.open('SC-71', { computerId: o.computerId, path: entry.path }).closed.then((result) => { if (!disposed && result === 'open') setOpen(entry.path, true); });
        return;
      }
      setOpen(entry.path, wantOpen);
    }

    function activate(entry) {
      if (entry.git === 'D') { if (o.onDeleted) o.onDeleted(entry); return; }
      if (isFolder(entry)) { toggleFolder(entry); return; }
      if (entry.protected) { Fam.ui.toast({ text: PROTECTED_TEXT }); return; }
      selectedPath = entry.path;
      body.querySelectorAll('.fam-ft__row.is-selected').forEach((r) => { r.classList.remove('is-selected'); r.removeAttribute('aria-selected'); });
      const row = body.querySelector('[data-path="' + CSS.escape(entry.path) + '"]');
      if (row) { row.classList.add('is-selected'); row.setAttribute('aria-selected', 'true'); }
      if (o.onActivate) o.onActivate(entry);
    }

    function entryOfRow(row) { return rows.find((item) => item.entry && item.entry.path === row.dataset.path).entry; }

    function parentRow(list, i) {
      const level = Number(list[i].dataset.level);
      for (let j = i - 1; j >= 0; j -= 1) if (Number(list[j].dataset.level) < level) return list[j];
      return null;
    }

    function onKey(event) {
      const list = visibleRows();
      const i = list.indexOf(document.activeElement);
      if (i < 0) return;
      const row = list[i];
      const entry = entryOfRow(row);
      const folder = isFolder(entry);
      const isOpen = open.has(entry.path);
      const moves = { ArrowDown: list[i + 1], ArrowUp: list[i - 1], Home: list[0], End: list[list.length - 1] };
      if (event.key in moves) { event.preventDefault(); if (moves[event.key]) moves[event.key].focus(); return; }
      if (event.key === 'ArrowRight' && folder) { event.preventDefault(); if (!isOpen) toggleFolder(entry); else if (list[i + 1]) list[i + 1].focus(); return; }
      if (event.key === 'ArrowLeft') {
        event.preventDefault();
        if (folder && isOpen) setOpen(entry.path, false);
        else { const parent = parentRow(list, i); if (parent) parent.focus(); }
        return;
      }
      if (event.key === 'Enter' || event.key === ' ') { event.preventDefault(); select(row); activate(entry); }
    }

    // reveal(path, {expandSelf}) expands the folders above `path` (and `path` itself) and scrolls to it.
    function reveal(path, opts) {
      const target = files.resolvePath(o.rootPath, path);
      if (!Fam.path.isInside(target, [o.rootPath]) || target === o.rootPath) return;
      const wanted = (opts && opts.expandSelf) ? target : Fam.path.dirname(target);
      for (let p = wanted; p !== o.rootPath && p !== '/'; p = Fam.path.dirname(p)) open.add(p);
      activePath = target;
      if (o.onToggle) o.onToggle(Array.from(open));
      refresh();
      const row = body.querySelector('[data-path="' + CSS.escape(target) + '"]');
      if (row) row.scrollIntoView({ block: 'nearest' });
    }

    const api = {
      el,
      refresh,
      reveal,
      setRoot(rootPath) { o.rootPath = files.resolvePath('/', rootPath); open.clear(); activePath = null; if (o.onToggle) o.onToggle([]); refresh(); },
      focusFirst() { const t = body.querySelector('.fam-ft__row[tabindex="0"]') || body.querySelector('button'); if (t) t.focus(); },
      expanded: () => Array.from(open),
      state() { const st = effective(); return { kind: st.kind, error: st.error || null, rows: rows.filter((r) => r.entry).length }; },
    };

    ctx.subscribe(FORCE_PATH, render);
    ctx.select((s) => ((s.computers || []).find((c) => c.id === o.computerId) || {}).status, () => refresh());
    load();
    render();
    return api;
  };
}(window.Fam = window.Fam || {}));
