(function (Fam) {
  'use strict';
  // SC-11 Project detail: familiar-vscode's Projects view for one folder (buildProjectTree: folders first, then sessions).
  const h = Fam.h;
  const lib = () => Fam.lib.sessions;

  const SKELETON_ROWS = 5;
  const RETRY_MS = 1500;
  const PANEL_PREFIX = '@panel:';
  const ROOT_PREFIX = '@root:';
  const FORCED_OFFLINE = ['offline', 'reconnecting'];
  const PATH_MAX_CHARS = 36;
  const ICON_SIZE = 16;
  const OFFLINE_REASON = (name) => 'Needs a connection to ' + name;

  const titleOf = (params) => {
    const project = lib().projectById(params.projectId);
    return project ? lib().projectLabel(project) : 'Project';
  };

  // All sessions of a tree node and the folders below it. O(N) in the nodes and sessions of the subtree.
  function sessionsOfNode(node) {
    return node.sessions.concat(...node.folders.map(sessionsOfNode));
  }

  const allFolderKeys = (node) => node.folders.reduce((keys, f) => keys.concat(f.path, allFolderKeys(f)), []);

  Fam.registerScreen('SC-11', {
    title: titleOf,
    module: 'sessions',
    slot: 'detail',
    dest: 'projects',
    render(ctx) {
      const state = lib().screenState(ctx);
      const projectId = ctx.params.projectId;
      const panelKey = PANEL_PREFIX + projectId;
      const rootKey = ROOT_PREFIX + projectId;
      const head = h('div', { class: 'sc11-head' });
      const notice = h('div', { class: 'sc11-notice' });
      const treeHost = h('div', { class: 'sc11-tree' });
      ctx.body.append(head, notice, treeHost);

      const project = () => lib().projectById(projectId);
      const computer = () => lib().computerById((project() || {}).computerId);
      const collapsed = () => state.get('collapsed', {});
      const isOpen = (key) => !collapsed()[key];
      const setOpen = (key, open) => state.set('collapsed', Object.assign({}, collapsed(), { [key]: !open }));
      const retry = () => { ctx.announce('Retrying', 'polite'); ctx.after(RETRY_MS, paint); };
      const refresh = () => { ctx.announce('Refreshing', 'polite'); ctx.after(RETRY_MS, () => { paint(); Fam.ui.toast({ text: 'Sessions are up to date' }); }); };

      const newSession = () => Fam.router.push('SC-14', { projectId });
      const newInFolder = () => Fam.router.push('SC-12', { mode: 'pick', computerId: (project() || {}).computerId });
      const openSearch = () => Fam.router.push('SC-51', { q: '' });
      const toggleAll = (open) => {
        state.set('collapsed', open ? {} : Object.fromEntries(treeKeys().map((k) => [k, true])));
        treeHost.querySelectorAll('[data-node-key]').forEach((li) => lib().setFolderExpanded(li, open));
      };

      // Panel sessions are listed once, in the "In Visual Studio Code" group, so they are left out of the folder tree.
      const treeFor = (p) => lib().buildProjectTree(p.path, lib().projectSessions(p).filter((s) => Fam.model.stateOf(s) !== 'panel'), lib().comparator(Fam.store.get('settings.sortBy')));
      const treeKeys = () => {
        const p = project();
        return p ? [panelKey, rootKey].concat(allFolderKeys(treeFor(p))) : [];
      };

      // Needs the computer: offline, the tap explains why instead of acting.
      const online = (action) => () => {
        const c = computer();
        if (lib().isReachable(c)) action(); else Fam.ui.toast({ text: OFFLINE_REASON(c ? c.name : 'the computer') });
      };

      // Order = familiar-vscode's Projects view title. The shell shows the first two; the rest is the overflow list.
      function setBarActions(p) {
        const isCurrent = (computer() || {}).currentProjectId === p.id;
        ctx.setActions([
          { icon: 'add', label: 'New session here', onClick: online(newSession) },
          { icon: 'files', label: 'Files', onClick: online(() => Fam.router.push('SC-29', { ownerId: projectId })) },
          { icon: 'git-compare', label: 'Changes', onClick: online(() => Fam.router.push('SC-62', { projectId })) },
          { icon: 'search', label: 'Search sessions', onClick: openSearch },
          { icon: 'new-folder', label: 'New session in folder…', onClick: online(newInFolder) },
          { icon: 'list-ordered', label: 'Sort sessions', onClick: () => Fam.ui.open('SC-52', { anchor: ctx.appbar }) },
          { icon: 'expand-all', label: 'Expand all', onClick: () => toggleAll(true) },
          { icon: 'collapse-all', label: 'Collapse all', onClick: () => toggleAll(false) },
          { icon: 'refresh', label: 'Refresh', onClick: refresh },
          { icon: 'gear', label: 'Settings', onClick: () => Fam.router.go(Fam.router.link('SC-39', {})) },
          { icon: 'rename', label: 'Rename alias…', onClick: () => lib().actions.renameAlias(p.path, { computerId: p.computerId }) },
          { icon: p.pinned ? 'pinned' : 'pin', label: p.pinned ? 'Unpin' : 'Pin', onClick: () => lib().togglePinned(p.id) },
          isCurrent ? null : { icon: lib().currentFolderIcon(), label: 'Set as current project', onClick: () => lib().setCurrentProject(p.id) },
          { icon: 'copy', label: 'Copy folder', onClick: () => lib().actions.copyText(p.path, { sensitive: true, label: 'folder' }) },
          {
            icon: 'kebab-vertical', label: 'Folder actions…',
            onClick: () => lib().actions.openFolderMenu({ computerId: p.computerId, path: p.path, label: lib().projectLabel(p), sessions: lib().projectSessions(p) }),
          },
        ].filter(Boolean));
      }

      // One line: current and pinned icons, session count first (it must survive the ellipsis), short path, computer; the full path is the tooltip.
      function headLine(p, c, sessions) {
        const isCurrent = Boolean(c) && c.currentProjectId === p.id;
        const text = [Fam.format.count(sessions.length, 'session'), lib().middlePath(lib().shortPath(p.path, p.computerId), PATH_MAX_CHARS), c ? c.name : ''].filter(Boolean).join(' · ');
        return h('p', { class: 'sc11-meta', title: p.path, 'aria-label': Fam.text.safe(p.path) + ', ' + (c ? c.name + ', ' : '') + Fam.format.count(sessions.length, 'session') },
          isCurrent ? h('span', { title: 'Current project' }, Fam.icon(lib().currentFolderIcon(), { size: ICON_SIZE, label: 'Current project' })) : null,
          p.pinned ? h('span', { title: 'Pinned' }, Fam.icon('pinned', { size: ICON_SIZE, label: 'Pinned' })) : null,
          h('span', { class: 'sc11-meta__text' }, Fam.text.safe(text)));
      }

      function sessionRow(s, p) {
        return lib().row(s, {
          variant: 'relation', role: 'treeitem', folders: [(lib().currentProjectOf(p.computerId) || p).path], showProject: false, showComputer: false, dimmed: !lib().isReachable(lib().computerById(p.computerId)),
          onOpen: (session) => Fam.router.show('SC-15', { sessionId: lib().keyOf(session) }),
          onMenu: (session, anchor) => lib().actions.openSessionMenu(session, { anchor, section: 'project' }),
        });
      }

      function nodeRow({ key, icon, label, count, path, depth }, node, childRows) {
        const li = lib().folderRow({
          icon, label, count, depth, expanded: isOpen(key),
          onToggle: (open) => setOpen(key, open),
          onMenu: path ? (anchor) => lib().actions.openFolderMenu({
            computerId: (project() || {}).computerId, path, label, sessions: sessionsOfNode(node), anchor,
          }) : null,
        });
        li.dataset.nodeKey = key;
        if (path) li.title = path;
        li.group.append(...childRows);
        return li;
      }

      function folderNode(node, p, depth) {
        const rows = node.folders.map((f) => folderNode(f, p, depth + 1)).concat(node.sessions.map((s) => sessionRow(s, p)));
        return nodeRow({ key: node.path, icon: 'folder', label: Fam.text.safe(node.name), count: lib().countSessions(node), path: node.path, depth }, node, rows);
      }

      function panelNode(p, panelSessions) {
        return nodeRow({ key: panelKey, icon: 'comment-discussion', label: 'In Visual Studio Code', count: panelSessions.length, path: null, depth: 0 },
          { sessions: panelSessions, folders: [] }, panelSessions.map((s) => sessionRow(s, p)));
      }

      const emptyTree = () => Fam.ui.emptyState({
        icon: 'folder', title: 'No session in this folder yet.', text: 'Start one here or in another folder.',
        actions: [{ label: 'Start a session', variant: 'filled', onClick: newSession }, { label: 'New session in folder…', variant: 'tonal', onClick: newInFolder }],
      });

      function treeView(p) {
        const sessions = lib().projectSessions(p);
        if (!sessions.length) return emptyTree();
        const tree = treeFor(p);
        const panel = sessions.filter((s) => Fam.model.stateOf(s) === 'panel');
        // Sessions in the root folder get their own header when sub-folder groups exist, so they do not read as children of the last one.
        const rootRows = tree.sessions.map((s) => sessionRow(s, p));
        const rootItems = tree.folders.length && rootRows.length
          ? [nodeRow({ key: rootKey, icon: lib().currentFolderIcon(), label: Fam.text.safe(lib().projectLabel(p)), count: tree.sessions.length, path: p.path, depth: 0 }, { sessions: tree.sessions, folders: [] }, rootRows)]
          : rootRows;
        const items = [panel.length ? panelNode(p, panel) : null].concat(tree.folders.map((f) => folderNode(f, p, 0)), rootItems);
        return h('ul', { role: 'tree', class: 'sc11-treelist', 'aria-label': 'Sessions in ' + titleOf(ctx.params) }, items);
      }

      // One 36 dp line: what is wrong, when the data is from, and the way out.
      function banners(force, c) {
        Fam.clear(notice);
        if (FORCED_OFFLINE.includes(force) || (c && c.status !== 'connected')) {
          notice.append(Fam.ui.banner({ tone: 'warning', title: 'Not connected · ' + lib().updatedStamp(c).replace('Updated', 'saved'), actions: [{ label: 'Retry', onClick: retry }] }));
        } else if (force === 'stale') {
          notice.append(Fam.ui.banner({ tone: 'warning', title: 'Updated 3 min ago', actions: [{ label: 'Refresh', onClick: retry }] }));
        }
      }

      function paint() {
        const p = project();
        const force = lib().forcedState();
        if (!p) {
          ctx.setActions([]);
          Fam.clear(head); Fam.clear(notice);
          treeHost.replaceChildren(Fam.ui.emptyState({ icon: 'error', title: 'This project no longer exists', text: 'It was removed from the list.', actions: [{ label: 'Back to Projects', variant: 'filled', onClick: () => Fam.router.back() }] }));
          return;
        }
        const c = computer();
        ctx.setTitle(lib().projectLabel(p));
        setBarActions(p);
        head.replaceChildren(headLine(p, c, lib().projectSessions(p)));
        banners(force, c);
        if (force === 'loading') treeHost.replaceChildren(Fam.ui.skeleton({ rows: SKELETON_ROWS, avatar: true }));
        else if (force === 'error') {
          treeHost.replaceChildren(Fam.ui.emptyState({
            icon: 'error', title: 'Could not list sessions', text: (c ? c.name : 'The computer') + ' did not answer. Is it awake and is your VPN on?',
            actions: [{ label: 'Retry', variant: 'filled', onClick: retry }],
          }));
        } else if (force === 'empty') {
          treeHost.replaceChildren(emptyTree());
        } else treeHost.replaceChildren(treeView(p));
      }

      ctx.select((s) => ({
        projects: s.projects, sessions: s.sessions, computers: s.computers, alias: s.store && s.store.alias, sortBy: s.settings && s.settings.sortBy,
        force: s.ui && s.ui.forceState,
      }), paint);
      ctx.listen(document, 'keydown', (e) => {
        if (e.key === 'n' && (e.ctrlKey || e.metaKey) && ctx.isVisible() && lib().isReachable(computer())) { e.preventDefault(); newSession(); }
      });
      paint();
    },
  });
}(window.Fam = window.Fam || {}));
