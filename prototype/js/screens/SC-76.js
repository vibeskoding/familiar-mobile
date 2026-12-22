(function (Fam) {
  'use strict';
  // SC-76 Switch current project: a compact picker modal: Current, Pinned and Recent project rows (check on the current one), Browse… last.
  const lib = () => Fam.lib.sessions;

  const FILTER_MIN_ROWS = 8; // the filter field only pays off on a long list
  const SECTION = Object.freeze({ current: { label: 'Current', icon: 'folder-opened' }, pinned: { label: 'Pinned', icon: 'pinned' }, recent: { label: 'Recent', icon: 'history' } });
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const PROJECT_ICON = 'folder';
  const BROWSE_ICON = 'folder-opened';
  const OFFLINE_LABEL = 'Not connected';

  // The current project, then pinned and recent, each project once. O(P).
  function groupsOf(computer) {
    const groups = lib().groupProjects(computer.id);
    const current = lib().projectById(computer.currentProjectId);
    const seen = new Set(current ? [current.id] : []);
    const fresh = (entries) => entries.filter((e) => !seen.has(e.project.id) && seen.add(e.project.id));
    return { current: current ? [lib().projectEntry(current)] : [], pinned: fresh(groups.pinned), recent: fresh(groups.recent) };
  }

  Fam.registerScreen('SC-76', {
    title: 'Switch current project',
    module: 'sessions',
    kind: 'sheet',
    headless: true,
    picker: true,
    presentation: DIALOG,
    size: 'sm',
    render(ctx) {
      const choose = (project, computer) => {
        if (computer.currentProjectId !== project.id) lib().setCurrentProject(project.id);
        ctx.close(project.id);
      };
      const browse = (computer) => {
        ctx.close(null);
        Fam.router.push('SC-12', { mode: 'current', computerId: computer.id });
      };

      // One section per kind across all computers; with several computers each row names its computer (or "Not connected").
      // Only the current project of the computer in focus is checked: the Sessions list's computer filter, else the one last used.
      const focusComputerId = () => {
        const chosen = Fam.store.get('ui.sessions.computer');
        return chosen && chosen !== 'all' ? chosen : ((lib().primaryContext() || {}).computer || {}).id;
      };

      function rowsOf(entries, computer, multiple) {
        const reachable = lib().isReachable(computer);
        const where = reachable ? computer.name : OFFLINE_LABEL;
        return entries.map((entry) => ({
          label: lib().projectLabel(entry.project), icon: PROJECT_ICON, hint: Fam.text.safe(lib().shortPath(entry.project.path, computer.id)),
          value: multiple || !reachable ? where : undefined, checked: computer.id === focusComputerId() && computer.currentProjectId === entry.project.id, disabled: !reachable,
          onClick: () => choose(entry.project, computer),
        }));
      }

      function itemsAll() {
        const machines = Fam.store.get('computers') || [];
        const multiple = machines.length > 1;
        const grouped = machines.map((c) => ({ computer: c, groups: groupsOf(c) }));
        const rows = [];
        Object.keys(SECTION).forEach((kind) => {
          const kindRows = grouped.reduce((all, g) => all.concat(rowsOf(g.groups[kind], g.computer, multiple)), []);
          if (kindRows.length) rows.push({ section: SECTION[kind].label, icon: SECTION[kind].icon }, ...kindRows);
        });
        machines.forEach((c) => rows.push({ label: 'Browse…', icon: BROWSE_ICON, value: multiple ? c.name : undefined, disabled: !lib().isReachable(c), onClick: () => browse(c) }));
        return rows;
      }

      const items = itemsAll();
      const filter = items.length > FILTER_MIN_ROWS;
      const body = Fam.ui.pickerBody({ title: 'Switch project', icon: 'folder-opened', items, filter, placeholder: 'Find a project', onPick: () => {} });
      ctx.body.append(body.el);

      function paint() {
        const force = lib().forcedState();
        if (force === 'loading') body.setStatus({ kind: 'loading', text: 'Listing projects…' });
        else if (force === 'error') body.setStatus({ kind: 'error', text: 'Could not list projects. The computer did not answer; try again in a moment.' });
        else { body.setStatus(null); body.setItems(itemsAll()); }
      }

      ctx.select((s) => ({ projects: s.projects, computers: s.computers, force: s.ui && s.ui.forceState, alias: s.store && s.store.alias }), paint);
      paint();
      if (!filter) {
        const current = body.el.querySelector('[aria-checked="true"]');
        if (current) current.focus(); else body.focusFirst();
      }
    },
  });
}(window.Fam = window.Fam || {}));
