(function (Fam) {
  'use strict';
  // SC-12 Folder picker: breadcrumb browser of a computer's folders (files-02) with pinned, recent and known projects.
  // Modes: pick (-> SC-14), move (-> SC-20), current (-> sets the current project), add (owner feedback 2026-12-22 #4: add a folder to a live
  // session with the CLI's /add-dir, for this session only; params sessionId, path = the session's folder; lib sessions-12).
  const h = Fam.h;
  const lib = () => Fam.lib.sessions;
  const files = () => Fam.lib.files;
  const folders = () => Fam.lib.sessions.folders;

  const MODES = {
    pick: { title: 'Choose a folder', button: 'Use this folder' },
    move: { title: 'Change directory', button: 'Move here' },
    current: { title: 'Choose current project', button: 'Use as current project' },
    add: { title: 'Add a directory to this session', button: 'Add directory' },
  };
  const ADD_NOTE = 'For this session only. Nothing is saved to settings.';
  const ADDING_TEXT = 'Adding\u2026';
  const ADDING_PROMPT_TEXT = 'Adding\u2026 answering the folder prompt with \u201CYes, for this session\u201D';
  const WIDE_CLASSES = ['expanded', 'large'];
  const COMPLETION_MAX = 20;
  const KNOWN_MAX = 5;
  const PLACE_SECTIONS = [
    { key: 'pinned', title: 'Pinned', icon: 'pinned' },
    { key: 'recent', title: 'Recent', icon: 'history' },
    { key: 'withSessions', title: 'With sessions', icon: 'folder' },
  ];
  const BLOCKING_FORCED = ['loading', 'error', 'offline', 'reconnecting'];

  const modeOf = (params) => (MODES[params.mode] ? params.mode : 'pick');
  const idsOf = (params) => String(params.sessionIds || '').split(',').filter(Boolean);

  function startContext(params) {
    const project = params.projectId ? lib().projectById(params.projectId) : null;
    const primary = lib().primaryContext();
    const computerId = params.computerId || (project && project.computerId) || (primary && primary.computer.id) || ((Fam.store.get('computers') || [])[0] || {}).id;
    const computer = lib().computerById(computerId);
    return { computerId, computer, path: project ? project.path : params.path || lib().homeOf(computer) || '/' };
  }

  Fam.registerScreen('SC-12', {
    title: (params) => MODES[modeOf(params)].title,
    module: 'sessions',
    slot: 'detail',
    dest: 'projects',
    parent: 'SC-11',
    render(ctx) {
      const mode = modeOf(ctx.params);
      const sessionIds = idsOf(ctx.params);
      const sessionId = ctx.params.sessionId;
      let addError = '';
      const start = startContext(ctx.params);
      const { computerId, computer } = start;
      const view = { path: start.path, filter: '', atStart: true };
      let browser = null;
      let alive = true;
      ctx.onDispose(() => { alive = false; });

      const root = h('div', { class: 'sc12', dataset: { columns: '1' } });
      const places = h('aside', { class: 'sc12-places', 'aria-label': 'Pinned and recent folders' });
      const main = h('div', { class: 'sc12-main' });
      ctx.body.append(root);
      root.append(places, main);

      // ---- navigation ------------------------------------------------------------------------------------------
      const normalise = (path) => files().resolvePath('/', path.trim() || '/');
      const listingOk = (path) => files().listDir(computerId, path).ok;

      function go(path) {
        view.atStart = false;
        browser.navigate(normalise(path));
        syncPlaces();
      }

      // ---- fields ----------------------------------------------------------------------------------------------
      // The path is the breadcrumb; its edit button swaps the breadcrumb for this input in place.
      const completions = h('datalist', { id: Fam.id('sc12-paths') });
      const pathInput = h('input', {
        class: 'fam-input is-mono sc12-pathinput', type: 'text', 'aria-label': 'Path', list: completions.id, spellcheck: 'false', autocomplete: 'off', hidden: true,
        on: {
          input: () => fillCompletions(pathInput.value),
          keydown: (e) => {
            if (e.key === 'Enter') { go(pathInput.value); endPathEdit(); }
            if (e.key === 'Escape') { e.stopPropagation(); endPathEdit(); }
          },
          blur: () => endPathEdit(),
        },
      });
      const crumbs = () => browser.el.querySelector('.fam-fb__crumbs');
      function startPathEdit() {
        crumbs().hidden = true;
        editButton.hidden = true;
        pathInput.hidden = false;
        pathInput.value = view.path;
        pathInput.select();
        pathInput.focus();
      }
      function endPathEdit() {
        if (pathInput.hidden) return;
        pathInput.hidden = true;
        crumbs().hidden = false;
        editButton.hidden = false;
      }
      const editButton = Fam.ui.iconButton({ icon: 'edit', label: 'Edit path', onClick: startPathEdit });

      const filterField = Fam.ui.textField({
        label: 'Filter this folder', type: 'search', value: '',
        onInput: (value) => { view.filter = value; browser.setFilter(value); paintKnown(); },
      });
      filterField.input.dataset.autofocus = '';
      filterField.input.addEventListener('keydown', (e) => { if (e.key === 'Backspace' && !filterField.value()) { e.preventDefault(); browser.up(); } });

      // Child folders of the typed path's parent whose name starts with the typed tail. O(entries).
      function fillCompletions(typed) {
        const base = typed.endsWith('/') ? typed : Fam.path.dirname(typed);
        const tail = typed.endsWith('/') ? '' : Fam.path.basename(typed).toLowerCase();
        const listing = files().listDir(computerId, normalise(base));
        const options = listing.ok
          ? listing.entries.filter((e) => files().isFolderLike(e) && e.readable && e.name.toLowerCase().startsWith(tail)).slice(0, COMPLETION_MAX)
          : [];
        completions.replaceChildren(...options.map((e) => h('option', { value: e.path })));
      }

      // ---- known projects when the filter has text (US-047) ---------------------------------------------------------
      const known = h('section', { class: 'sc12-known', hidden: true });
      function paintKnown() {
        const text = view.filter.trim();
        const found = text ? lib().searchProjects(text).filter((e) => e.project.computerId === computerId).slice(0, KNOWN_MAX) : [];
        known.hidden = !found.length;
        known.replaceChildren(...(found.length ? [
          h('h2', { class: 'sc12-heading' }, Fam.icon('project', { size: 16 }), h('span', null, 'Known projects')),
          Fam.ui.list({ ariaLabel: 'Known projects', items: found.map((e) => lib().projectRow(e, { onOpen: (p) => go(p.path) })) }),
        ] : []));
      }

      // ---- pinned, recent and with-sessions shortcuts --------------------------------------------------------------
      function paintPlaces() {
        const groups = lib().groupProjects(computerId);
        const sections = PLACE_SECTIONS.filter((s) => groups[s.key].length).map((s) => h('section', { class: 'sc12-place' },
          h('h2', { class: 'sc12-heading' }, Fam.icon(s.icon, { size: 16 }), h('span', null, s.title)),
          Fam.ui.list({ ariaLabel: s.title, items: groups[s.key].map((e) => lib().projectRow(e, { onOpen: (p) => go(p.path) })) })));
        places.replaceChildren(...sections);
      }

      const wide = () => WIDE_CLASSES.includes(ctx.layout.get().sizeClass);
      function syncPlaces() {
        const hasPlaces = places.childElementCount > 0;
        places.hidden = !hasPlaces || !(wide() || view.atStart);
        shortcutsButton.hidden = wide() || !hasPlaces || view.atStart;
      }

      const shortcutsButton = Fam.ui.button({
        label: 'Pinned and recent', icon: 'history', variant: 'text',
        onClick: () => { view.atStart = true; syncPlaces(); places.querySelector('.fam-row__press').focus(); },
      });

      // ---- computer switch: a chip in the app bar (another computer = another picker, so nothing leaks) -----------------
      const computers = Fam.store.get('computers') || [];
      function mountComputerChip() {
        if (computers.length < 2 || mode === 'move' || mode === 'add') return;
        const chip = h('button', { type: 'button', class: 'sc12-computer', 'aria-haspopup': 'menu', 'aria-label': 'Computer: ' + computer.name + '. Change' },
          h('span', { class: 'sc12-computer__dot', dataset: { reachable: String(lib().isReachable(computer)) }, 'aria-hidden': 'true' }),
          h('span', { class: 'sc12-computer__name' }, computer.name), Fam.icon('chevron-down', { size: 14 }));
        chip.addEventListener('click', () => Fam.ui.menu({
          anchor: chip, title: 'Computer',
          items: computers.map((c) => ({
            label: c.name, checked: c.id === computerId,
            onClick: () => Fam.router.replace('SC-12', Object.assign({}, ctx.params, { computerId: c.id, projectId: undefined })),
          })),
        }));
        ctx.appbar.querySelector('.fam-appbar__actions').prepend(chip);
      }

      // ---- dock: one row, status on the left and the primary action on the right ---------------------------------------
      const useButtonHost = h('div', { class: 'sc12-dock__action' });
      const status = h('p', { class: 'sc12-dock__status', id: Fam.id('sc12-status') });
      ctx.dock.append(h('div', { class: 'sc12-dock' }, status, useButtonHost));

      function blockedReason() {
        if (BLOCKING_FORCED.includes(lib().forcedState())) return 'The folder list is not available right now';
        if (!listingOk(view.path)) return 'This folder cannot be read';
        if (mode === 'add') return folders().availability(sessionId).reason || folders().check(sessionId, view.path);
        if (mode === 'move' && sessionIds.length && sessionIds.every((id) => ((Fam.store.get('sessions') || []).find((s) => lib().keyOf(s) === id) || {}).cwd === view.path)) {
          return 'Already in this folder';
        }
        return '';
      }

      // Offline is already explained by the browser's own state, so the bar shows no text for it.
      const offline = () => !lib().isReachable(computer);

      const adding = () => mode === 'add' && folders().state(sessionId).status === 'adding';
      // Add folder: the status line names the state (adding, a refusal, the session-only note); the button spins while the session answers.
      function addStatus(why) {
        if (adding()) return folders().state(sessionId).prompt ? ADDING_PROMPT_TEXT : ADDING_TEXT;
        return addError || why || ADD_NOTE;
      }

      function paintDock() {
        const why = offline() ? '' : blockedReason();
        const busy = adding();
        status.textContent = mode === 'add' ? addStatus(why) : (why || (mode === 'move' ? 'Moving ' + Fam.format.count(sessionIds.length, 'session') : ''));
        const label = mode === 'move' && sessionIds.length > 1 ? 'Move ' + sessionIds.length + ' here' : MODES[mode].button;
        const icon = busy ? 'loading~spin' : (mode === 'move' ? 'move' : (mode === 'add' ? 'new-folder' : 'check'));
        const button = Fam.ui.button({ label: busy ? ADDING_TEXT : label, icon, variant: 'filled', disabled: offline() || Boolean(why) || busy, onClick: commit });
        if (why) button.setAttribute('aria-describedby', status.id);
        useButtonHost.replaceChildren(button);
      }

      async function commitAdd() {
        addError = '';
        const result = await folders().add(sessionId, view.path);
        if (!alive) return;
        if (result.ok) {
          Fam.ui.toast({ text: 'Added ' + result.name + ' for this session' });
          Fam.router.back();
          return;
        }
        addError = result.reason;
        ctx.announce(result.reason, 'assertive');
        paintDock();
      }

      function commit() {
        if (offline() || blockedReason()) return;
        if (mode === 'add') { commitAdd(); return; }
        if (mode === 'move') {
          const handle = Fam.ui.open('SC-20', { sessionIds: sessionIds.join(','), targetPath: view.path, computerId });
          handle.closed.then((result) => { if (alive && result && result.moved) Fam.router.back(); });
          return;
        }
        const project = lib().ensureProject(computerId, view.path);
        lib().touchRecent(project.id);
        if (mode === 'current') { lib().setCurrentProject(project.id); Fam.router.back(); return; }
        Fam.router.replace('SC-14', { projectId: project.id });
      }

      // ---- browser errors: unknown project folder -------------------------------------------------------------------
      function errorActions(error) {
        const project = lib().projectsOf(computerId).find((p) => p.path === view.path);
        if (error !== 'missing' || !project) return [];
        return [
          { label: 'Remove from list', onClick: () => { Fam.store.removeById('projects', project.id); browser.up(); Fam.ui.toast({ text: 'Removed ' + lib().projectLabel(project) + ' from the list' }); } },
          { label: 'Move its sessions…', onClick: () => Fam.router.push('SC-12', { mode: 'move', computerId, sessionIds: lib().projectSessions(project).map(lib().keyOf).join(',') }) },
        ];
      }

      browser = files().createBrowser(ctx, {
        computerId, rootPath: '/', path: view.path, foldersOnly: true, showHidden: true, filter: '',
        offlineTitle: 'Connect to browse', errorActions,
        onNavigate: (path) => {
          if (path !== view.path) view.atStart = false;
          view.path = path; syncPlaces(); paintDock();
        },
      });

      main.append(h('div', { class: 'sc12-filterrow' }, filterField.el, editButton), shortcutsButton, known, pathInput, completions, browser.el);
      mountComputerChip();

      // ---- wiring -------------------------------------------------------------------------------------------------------
      ctx.onLayout((layout) => { root.dataset.columns = WIDE_CLASSES.includes(layout.sizeClass) ? '2' : '1'; syncPlaces(); });
      ctx.select((s) => ({ projects: s.projects, sessions: s.sessions, computers: s.computers, alias: s.store && s.store.alias, force: s.ui && s.ui.forceState }), () => {
        paintPlaces(); paintKnown(); syncPlaces(); paintDock();
      });
      if (mode === 'add') ctx.subscribe('ui.addFolder.' + sessionId, paintDock);
      ctx.listen(document, 'keydown', (e) => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey) && ctx.isVisible()) { e.preventDefault(); commit(); } });
      paintPlaces();
      syncPlaces();
      paintDock();
    },
  });
}(window.Fam = window.Fam || {}));
