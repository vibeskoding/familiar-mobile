(function (Fam) {
  'use strict';
  // files-11 (owner b13-browser): the Explorer shared by SC-29 (File browser) and SC-17 (Session: Files): git line,
  // the tree (files-16), the file menu (Copy path, Mention in chat, Save to phone, Details) and "open a file".
  // Exposes Fam.lib.files.openFile, toggleSessionFiles, isSessionFilesOpen and mountExplorer. Styles: css/lib/files-11.css.
  const files = (Fam.lib.files = Fam.lib.files || {});
  const h = Fam.h;

  const QUICK_OPEN_KEY = 'p';
  const SAVE_MIME = 'application/octet-stream';
  const GIT_WORD = { U: 'Untracked', A: 'Added', M: 'Modified', D: 'Deleted', R: 'Renamed', C: 'In conflict' };
  const POPOVER = { compact: 'bottom-sheet', medium: 'popover', expanded: 'popover', large: 'popover' };
  const DIALOG = { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' };

  // ---- opening a file -----------------------------------------------------------------------------------------------
  // A symlink opens its target. From a support-slot opener (SC-17) the preview is pushed on top of the list so Back
  // returns to it; otherwise the single support pane is replaced.
  files.openFile = function openFile(ownerId, entry, extra, from) {
    const path = entry.kind === 'symlink' ? entry.targetPath : entry.path;
    const computerId = (files.ownerInfo(ownerId) || {}).computerId;
    const readOnly = files.isViaOutsideLink(computerId, entry.path) ? { readonly: '1' } : {};
    const params = Object.assign({ ownerId, pathB64: Fam.b64.encode(path) }, readOnly, extra);
    if (from && from.entry.slot === 'support') Fam.router.push('SC-31', params, { slot: 'support' });
    else Fam.router.setSupport('SC-31', params);
  };

  // ---- session Files view (SC-17) toggle -----------------------------------------------------------------------------
  // From the expanded breakpoint Files is the right support pane (it replaces a Terminal there); below it Files is
  // pushed full screen and Back returns to the chat.
  const isFilesEntry = (entry) => entry.screen === 'SC-17';
  const wideEnough = () => Fam.layout.isAtLeast('expanded');

  files.isSessionFilesOpen = () => Fam.router.current().stack.some(isFilesEntry);

  files.toggleSessionFiles = function toggleSessionFiles(sessionId) {
    if (!files.isSessionFilesOpen()) {
      if (wideEnough()) Fam.router.setSupport('SC-17', { sessionId });
      else Fam.router.push('SC-17', { sessionId });
      return true;
    }
    if (wideEnough()) Fam.router.closeSupport();
    else if (isFilesEntry(Fam.router.current().top)) Fam.router.back();
    return false;
  };

  // ---- git: changes (SC-62), branch popover ---------------------------------------------------------------------------
  function openChanges(info) {
    const params = info.kind === 'session' ? { sessionId: info.ownerId, projectId: info.projectId } : { projectId: info.projectId };
    Fam.router.push('SC-62', params);
  }

  const factsList = (rows) => h('dl', { class: 'fam-fx__facts' }, rows.filter((r) => r[1]).map((r) => [h('dt', null, r[0]), h('dd', null, r[1])]));

  function showBranch(info, git, anchor) {
    Fam.ui.sheet({
      title: 'Branch ' + Fam.text.safe(git.branch), anchor, size: 'sm', presentation: POPOVER,
      body: factsList([['Folder', Fam.text.safe(files.displayPath(info.computerId, info.rootPath))], ['Branch', Fam.text.safe(git.branch)], ['Upstream', Fam.text.safe(git.upstream)], ['Ahead, behind', git.ahead + ', ' + git.behind],
        ['Last commit', Fam.text.safe(git.last.subject)], ['When', Fam.format.age(git.last.ts)]]),
    });
  }

  // One 32 dp line: ⎇ branch*  ↑ahead ↓behind · N changes ›. Nothing when the folder is not in a repository.
  function gitLine(info) {
    const git = files.gitInfo(info.computerId, info.rootPath);
    if (!git) return null;
    const count = git.changes.length;
    const branch = h('button', {
      type: 'button', class: 'fam-fx__gitbtn', 'aria-haspopup': 'dialog', 'aria-label': 'Branch ' + git.branch + (git.dirty ? ', uncommitted changes' : '') + '. Show details',
      on: { click: (e) => showBranch(info, git, e.currentTarget) },
    }, Fam.icon('git-branch', { size: 16 }), h('span', { class: 'fam-fx__gitname' }, Fam.text.safe(git.branch) + (git.dirty ? '*' : '')));
    const sync = h('span', { class: 'fam-fx__gitsync', 'aria-label': Fam.format.count(git.ahead, 'commit') + ' ahead, ' + git.behind + ' behind' }, '↑' + git.ahead + ' ↓' + git.behind);
    const changes = count
      ? h('button', { type: 'button', class: 'fam-fx__gitbtn', on: { click: () => openChanges(info) } }, Fam.format.count(count, 'change'), Fam.icon('chevron-right', { size: 16 }))
      : h('span', null, 'No changes');
    return h('div', { class: 'fam-fx__git fam-sticky' }, branch, sync, h('span', { 'aria-hidden': 'true' }, '·'), changes);
  }

  // ---- file menu ------------------------------------------------------------------------------------------------------
  function copyPath(info, entry) {
    const text = entry.kind === 'symlink' ? entry.targetPath : entry.path;
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).catch(() => {});
    Fam.ui.toast({ text: 'Copied ' + Fam.text.safe(files.displayPath(info.computerId, text)) });
  }

  // Appends "@relative/path " to the session's composer draft (store ui.drafts.<sessionId>).
  function mentionInChat(info, entry) {
    const key = 'ui.drafts.' + info.ownerId;
    const draft = Fam.store.get(key) || '';
    const rel = files.relativePath(info.rootPath, entry.path) + (files.isFolderLike(entry) ? '/' : '');
    Fam.store.set(key, draft + (draft && !/\s$/.test(draft) ? ' ' : '') + '@' + rel + ' ');
    Fam.ui.toast({ text: 'Added @' + Fam.text.safe(rel) + ' to the message' });
  }

  function saveToPhone(entry) {
    Fam.ui.open('SC-79', { mode: 'save', fileName: entry.name, sizeBytes: entry.size, mime: SAVE_MIME }).closed.then((result) => {
      if (result && result.saved) Fam.ui.toast({ text: 'Saved ' + Fam.text.safe(result.fileName) + ' to ' + Fam.text.safe(result.folder) });
    });
  }

  // Size, time and type are not on the row (redesign §18); they live here.
  function showDetails(info, entry) {
    const folder = files.isFolderLike(entry);
    Fam.ui.sheet({
      title: Fam.text.safe(entry.name), size: 'sm', presentation: DIALOG,
      body: factsList([
        ['Path', Fam.text.safe(files.displayPath(info.computerId, entry.path))],
        ['Type', entry.detect],
        ['Size', folder ? null : Fam.format.bytes(entry.size || 0)],
        ['Modified', Fam.format.dateTime(entry.mtime) + ' (' + Fam.format.age(entry.mtime) + ')'],
        ['Git', entry.git ? GIT_WORD[entry.git] : entry.ignored ? 'Ignored' : null],
        ['Link', entry.target ? '→ ' + Fam.text.safe(entry.target) + (entry.outside ? ' (outside project)' : '') : null],
      ]),
    });
  }

  function menuItemsFor(info, entry) {
    const folder = files.isFolderLike(entry);
    return [
      { label: 'Copy path', icon: 'copy', onClick: () => copyPath(info, entry) },
      { label: 'Mention in chat', icon: 'mention', disabled: info.kind !== 'session', onClick: () => mentionInChat(info, entry) },
      { label: 'Save to phone', icon: 'download', disabled: folder || !entry.readable || entry.protected || entry.git === 'D', onClick: () => saveToPhone(entry) },
      { label: 'Details', icon: 'info', onClick: () => showDetails(info, entry) },
    ];
  }

  function cwdNote(info) {
    if (!info || info.kind !== 'session' || !info.currentProjectPath || info.cwd === info.currentProjectPath) return null;
    const text = 'Working in ' + Fam.text.safe(files.displayPath(info.computerId, info.cwd));
    return h('div', { class: 'fam-fx__cwd', role: 'status', title: text + ', not the current project' }, Fam.icon('warning', { size: 16 }), h('span', { class: 'fam-fx__cwdtext' }, text));
  }

  // ---- explorer ------------------------------------------------------------------------------------------------------
  // mountExplorer(ctx, host, {ownerId, stateKey, initialPath?, followCwd?, showCwdNote?, ownChrome?}) -> {tree} | null
  // ownChrome false: the caller owns the app bar title, subtitle and actions (SC-17 with the shared session header).
  // The set of expanded folders lives in the store at ui.<stateKey> so it survives resizes and folds.
  files.mountExplorer = function mountExplorer(ctx, host, opts) {
    const first = files.ownerInfo(opts.ownerId);
    if (!first) {
      host.append(Fam.ui.emptyState({ icon: 'warning', title: 'This folder is not available', text: 'The session or project no longer exists.' }));
      return null;
    }
    const live = { info: first };
    const info = first;
    const ownChrome = opts.ownChrome !== false;
    const key = 'ui.' + opts.stateKey;
    const saved = Object.assign({ expanded: [] }, Fam.store.get(key));
    const remember = (partial) => Fam.store.set(key, Object.assign({}, Fam.store.get(key), partial));
    const noteSlot = h('div', { class: 'fam-fx__slot fam-fx__note' }, opts.showCwdNote ? cwdNote(info) : null);
    const gitSlot = h('div', { class: 'fam-fx__slot' }, gitLine(info));

    const tree = files.createTree(ctx, {
      computerId: info.computerId, rootPath: info.rootPath, expanded: saved.expanded,
      menuItems: (entry) => menuItemsFor(live.info, entry),
      onToggle: (expanded) => remember({ expanded }),
      dragPath: (entry) => files.relativePath(live.info.rootPath, entry.path),
      onActivate: (entry) => files.openFile(info.ownerId, entry, undefined, ctx),
      onDeleted: () => openChanges(live.info),
    });
    host.append(gitSlot, noteSlot, tree.el);
    tree.el.classList.toggle('has-git', Boolean(gitSlot.firstChild));
    if (opts.initialPath) {
      const target = files.stat(info.computerId, files.resolvePath(info.rootPath, opts.initialPath));
      tree.reveal(opts.initialPath, { expandSelf: Boolean(target && files.isFolderLike(target)) });
    }
    if (ownChrome) {
      ctx.setTitle(Fam.path.basename(info.rootPath));
      wireActions(ctx, info, tree);
      pullToRefresh(ctx, tree);
    }
    wireQuickOpen(ctx, info);
    if (info.kind === 'session' && opts.followCwd) followCwd(ctx, live, tree, { noteSlot, gitSlot }, opts);
    return { tree };
  };

  const openQuickOpen = (info) => Fam.ui.open('SC-30', { ownerId: info.ownerId });

  function wireActions(ctx, info, tree) {
    ctx.setActions([
      { icon: 'search', label: 'Quick open', onClick: () => openQuickOpen(info) },
      { icon: 'refresh', label: 'Refresh', onClick: () => tree.refresh() },
    ]);
  }

  // Pull down at the top of the list to re-read the folders (the indicator is drawn by css/lib/files-11.css).
  function pullToRefresh(ctx, tree) {
    const lib = Fam.lib.sessions && Fam.lib.sessions.pullToRefresh;
    if (!lib) return;
    const ptr = lib(ctx, ctx.body, { indicatorClass: 'fam-fx__ptr', isEnabled: () => ctx.isVisible(), onRefresh: () => { tree.refresh(); ptr.setRefreshing(false); } });
    ctx.body.prepend(ptr.indicator);
  }

  function wireQuickOpen(ctx, info) {
    ctx.listen(document, 'keydown', (e) => {
      if ((e.ctrlKey || e.metaKey) && !e.shiftKey && e.key.toLowerCase() === QUICK_OPEN_KEY && ctx.isVisible() && !Fam.ui.topOverlay()) {
        e.preventDefault();
        openQuickOpen(info);
      }
    });
  }

  const fill = (slot, node) => { Fam.clear(slot); if (node) slot.append(node); };

  // The Files view always follows the session's working folder: when it changes (a /cd or a move) the tree is re-rooted.
  function followCwd(ctx, live, tree, slots, opts) {
    ctx.select((s) => (files.findSession(s.sessions, live.info.ownerId) || {}).cwd, (cwd) => {
      if (!cwd) return;
      live.info = files.ownerInfo(live.info.ownerId);
      tree.setRoot(cwd);
      fill(slots.gitSlot, gitLine(live.info));
      tree.el.classList.toggle('has-git', Boolean(slots.gitSlot.firstChild));
      fill(slots.noteSlot, opts.showCwdNote ? cwdNote(live.info) : null);
      if (opts.ownChrome !== false) ctx.setTitle(Fam.path.basename(live.info.rootPath));
    });
  }
}(window.Fam = window.Fam || {}));
