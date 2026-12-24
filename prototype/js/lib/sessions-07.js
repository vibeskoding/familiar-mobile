(function (Fam) {
  'use strict';
  /*
   * sessions-07: project helpers (owner b04-projects), shared by SC-10, SC-11, SC-12, SC-76 and open to SC-14 and SC-19.
   * Exposes flat names on Fam.lib.sessions. Call at render or click time, never at load time. Needs sessions-02
   * (folderLabel, recency, stateCounts, stateSummary, ageShort), and sessions-03 (actions.openFolderMenu) at call time.
   *
   * Data: projects[] {id, computerId, path, alias, pinned, recentAt, git}; computers[].currentProjectId is the truth for
   * "current project"; store.alias {path: alias} (read through currentAliases(), sessions-01) is the truth for aliases; ui.forceState is the panel's Force state.
   *
   * READ
   *   projectById(id), computerById(id) -> record | null
   *   projectsOf(computerId) -> [project]
   *   projectLabel(project) -> alias or folder name, hidden characters made visible
   *   currentFolderIcon() -> 'root-folder', the codicon of the current project's folder (familiar-vscode views.js:191)
   *   shortPath(path, computerId) -> '~/work/atlas-web' (home of the computer shortened to ~)
   *   projectSessions(project) -> sessions whose cwd is inside project.path (same computer), any state
   *   projectEntry(project) -> {project, sessions, lastActive}
   *   groupProjects(computerId) -> {pinned, recent, withSessions}: arrays of entries. Recent = newest opened, not pinned,
   *       at most RECENT_MAX; withSessions = the other folders that hold sessions, newest activity first. O(P * S).
   *   projectScore(project, query) -> number, -1 when the query does not match (fuzzy, case and diacritics blind)
   *   searchProjects(query) -> entries of every computer, best match first
   *   currentProjectOf(computerId) -> project | null;  primaryContext() -> {computer, project} | null
   *   projectGroups(sessions, {computerId?, includeEmpty?}) -> [group] for the sidebar's "Group by Project": one group per
   *       project folder, each session in the deepest project that contains its cwd (else one group per folder).
   *       group = {key, project|null, computerId, label, path, shown, icon, current, pinned, reachable, count, sessions}
   *       sessions sorted by state, then newest first; groups: current project, pinned, then newest activity.
   *       includeEmpty keeps current and pinned projects that have no session in `sessions`. O(S * P + S log S).
   *   projectGroupMenuItems(group) -> ui.menu items: New session here, New session in folder…, Open folder…, Pin, Set as current
   *   middlePath(path, maxChars) -> '~/work/…/atlas-web': whole segments, ellipsis in the middle
   * WRITE
   *   setCurrentProject(projectId) -> boolean   writes computers[].currentProjectId, touches recent, toast, bus event
   *   togglePinned(projectId)                   toast "Pinned ..." / "Unpinned ..."
   *   touchRecent(projectId)                    recentAt = now
   *   ensureProject(computerId, path) -> project   the project of that folder; creates one when none exists
   *   folderTrusted(computerId, path) -> boolean      known to be trusted; unknown is false (US-151.9)
   *   folderNeedsTrust(computerId, path) -> boolean;  trustFolder(computerId, path)   store trust.folders {'<computer>:<path>': true}
   * UI
   *   projectRow(entry, {selected, showComputer, onOpen(project)}) -> <li> (ui.listRow) with kebab and context menu
   *   projectMenuItems(project, getAnchor) -> ui.menu items (Pin, Set as current project, Folder actions...)
   *   screenState(ctx) -> {get(key, fallback), set(key, value)}   store-backed state under ui.<screen id>
   *   forcedState() -> 'auto' | 'empty' | 'loading' | 'error' | 'offline' | 'reconnecting' | 'stale' | 'partial'
   *   isReachable(computer) -> boolean          connected, and not forced offline
   *   updatedStamp(computer) -> 'Updated 13:58'
   * Bus: 'sessions:project:current' {projectId, computerId}.
   */
  const L = Fam.lib.sessions = Fam.lib.sessions || {};
  const h = Fam.h;

  const RECENT_MAX = 3;
  const FUZZY_BASE = 100;
  const FUZZY_RUN_BONUS = 5;
  const FUZZY_PREFIX_BONUS = 30;
  const NO_MATCH = -1;
  const PATH_MAX_CHARS = 30;
  const PATH_ELLIPSIS = '…';
  const FORCE_PATH = 'ui.forceState';
  const OFFLINE_FORCED = new Set(['offline', 'reconnecting']);
  const MAC_HOME_ROOT = '/Users/';
  const LINUX_HOME_ROOT = '/home/';
  const TAG_CURRENT = 'Current';
  const CURRENT_FOLDER_ICON = 'root-folder';
  const ROW_ICON_SIZE = 16; // Addendum AB: icons in rows and menus are 16 px
  const TRUST_REQUIRED = Object.freeze(['/home/dev/labs/kite-cli']);

  const store = () => Fam.store;
  const computers = () => store().get('computers') || [];
  const projects = () => store().get('projects') || [];
  const aliases = () => L.currentAliases();

  const computerById = (id) => computers().find((c) => c.id === id) || null;
  const projectById = (id) => projects().find((p) => p.id === id) || null;
  const projectsOf = (computerId) => projects().filter((p) => p.computerId === computerId);

  const forcedState = () => store().get(FORCE_PATH) || 'auto';
  const isReachable = (computer) => Boolean(computer) && computer.status === 'connected' && !OFFLINE_FORCED.has(forcedState());

  function updatedStamp(computer) {
    const at = computer && typeof computer.lastUpdated === 'number' ? computer.lastUpdated : Fam.clock.now();
    return 'Updated ' + Fam.format.time(at);
  }

  function homeOf(computer) {
    if (!computer) return '';
    if (computer.home) return computer.home;
    return (/^macOS/.test(computer.os) ? MAC_HOME_ROOT : LINUX_HOME_ROOT) + computer.user;
  }

  function shortPath(path, computerId) {
    const home = homeOf(computerById(computerId));
    return home && Fam.path.isInside(path, [home]) ? '~' + path.slice(home.length) : path;
  }

  const projectLabel = (project) => Fam.text.safe(L.folderLabel(project.path, aliases()));

  function projectSessions(project) {
    return (store().get('sessions') || []).filter((s) => s.computerId === project.computerId && s.cwd && Fam.path.isInside(s.cwd, [project.path]));
  }

  function projectEntry(project) {
    const sessions = projectSessions(project);
    return { project, sessions, lastActive: sessions.reduce((latest, s) => Math.max(latest, L.recency(s)), 0) };
  }

  const byOpened = (a, b) => (b.project.recentAt || 0) - (a.project.recentAt || 0);
  const byActivity = (a, b) => b.lastActive - a.lastActive;
  const byLabel = (a, b) => projectLabel(a.project).localeCompare(projectLabel(b.project), undefined, { numeric: true, sensitivity: 'base' });

  // O(P * S) to build the entries, O(P log P) to sort.
  function groupProjects(computerId) {
    const entries = projectsOf(computerId).map(projectEntry);
    const pinned = entries.filter((e) => e.project.pinned).sort(byOpened);
    const rest = entries.filter((e) => !e.project.pinned);
    const recent = rest.filter((e) => e.project.recentAt).sort(byOpened).slice(0, RECENT_MAX);
    const shown = new Set(recent.map((e) => e.project.id));
    const withSessions = rest.filter((e) => !shown.has(e.project.id) && e.sessions.length).sort(byActivity);
    return { pinned, recent, withSessions };
  }

  // ---- Paths and project groups (sidebar "Group by Project") -------------------------------------------------------
  // Whole segments only: first two, ellipsis, last; then first, ellipsis, last; then ellipsis and last. O(segments).
  function middlePath(path, maxChars) {
    const parts = String(path).split('/');
    const last = parts[parts.length - 1];
    const candidates = [path, parts.slice(0, 2).concat(PATH_ELLIPSIS, last).join('/'), parts.slice(0, 1).concat(PATH_ELLIPSIS, last).join('/'), PATH_ELLIPSIS + '/' + last];
    const fits = candidates.find((c, i) => c.length <= maxChars && (i === 0 || parts.length > 3));
    return fits === undefined ? candidates[candidates.length - 1] : fits;
  }

  const stateRank = (s) => L.STATUS_ORDER.indexOf(Fam.model.shownStateOf(s));
  const byStateThenAge = (a, b) => stateRank(a) - stateRank(b) || L.recency(b) - L.recency(a);

  // The deepest project of the session's computer that contains its folder (atlas-web beats work), or null. O(P).
  function owningProject(session, candidates) {
    const inside = candidates.filter((p) => p.computerId === session.computerId && session.cwd && Fam.path.isInside(session.cwd, [p.path]));
    return inside.reduce((best, p) => (!best || p.path.length > best.path.length ? p : best), null);
  }

  function groupOf(project, cwdKey, computerId, sessions) {
    const computer = computerById(computerId);
    const reachable = isReachable(computer);
    const path = project ? project.path : cwdKey;
    const current = Boolean(project) && Boolean(computer) && computer.currentProjectId === project.id;
    return {
      key: project ? 'project:' + project.id : 'folder:' + computerId + ':' + cwdKey,
      project, computerId, path, reachable, current, pinned: Boolean(project && project.pinned),
      label: project ? projectLabel(project) : Fam.text.safe(L.folderLabel(path, aliases())),
      shown: Fam.text.safe(shortPath(path, computerId)),
      icon: current ? CURRENT_FOLDER_ICON : 'folder',
      count: sessions.length, sessions: sessions.slice().sort(byStateThenAge),
    };
  }

  function projectGroups(sessions, opts) {
    const options = opts || {};
    const wanted = (p) => !options.computerId || p.computerId === options.computerId;
    const candidates = projects().filter(wanted);
    const buckets = new Map();
    sessions.filter((s) => !options.computerId || s.computerId === options.computerId).forEach((s) => {
      const project = owningProject(s, candidates);
      const key = project ? project.id : 'cwd:' + s.computerId + ':' + (s.cwd || '');
      if (!buckets.has(key)) buckets.set(key, { project, computerId: s.computerId, cwd: s.cwd || '', sessions: [] });
      buckets.get(key).sessions.push(s);
    });
    if (options.includeEmpty) {
      candidates.filter((p) => !buckets.has(p.id) && (p.pinned || (computerById(p.computerId) || {}).currentProjectId === p.id))
        .forEach((p) => buckets.set(p.id, { project: p, computerId: p.computerId, cwd: p.path, sessions: [] }));
    }
    const groups = Array.from(buckets.values()).map((b) => groupOf(b.project, b.cwd, b.computerId, b.sessions));
    const newest = (g) => g.sessions.reduce((latest, s) => Math.max(latest, L.recency(s)), 0);
    const rank = (g) => (g.current ? 0 : g.pinned ? 1 : 2);
    return groups.sort((a, b) => rank(a) - rank(b) || newest(b) - newest(a) || a.label.localeCompare(b.label));
  }

  // ---- Fuzzy match (US-047) ----------------------------------------------------------------------------------------
  const fold = (text) => String(text).normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

  // Query characters must appear in order; tight, early and prefix matches score higher. O(|text|) per call.
  function fuzzyScore(query, text) {
    const wanted = Array.from(fold(query)).filter((ch) => ch.trim() !== '');
    const haystack = fold(text);
    let from = 0;
    let run = 0;
    let score = 0;
    for (let i = 0; i < wanted.length; i += 1) {
      const at = haystack.indexOf(wanted[i], from);
      if (at < 0) return NO_MATCH;
      run = i > 0 && at === from ? run + 1 : 0;
      score += FUZZY_BASE - (at - from) + run * FUZZY_RUN_BONUS + (at === 0 ? FUZZY_PREFIX_BONUS : 0);
      from = at + wanted[i].length;
    }
    return score;
  }

  function projectScore(project, query) {
    if (!String(query).trim()) return 0;
    const fields = [L.folderLabel(project.path, aliases()), Fam.path.basename(project.path), shortPath(project.path, project.computerId)];
    return Math.max.apply(null, fields.map((f) => fuzzyScore(query, f)));
  }

  function searchProjects(query) {
    return projects()
      .map((project) => ({ entry: projectEntry(project), score: projectScore(project, query) }))
      .filter((r) => r.score !== NO_MATCH)
      .sort((a, b) => b.score - a.score || byLabel(a.entry, b.entry))
      .map((r) => r.entry);
  }

  // ---- Current project, pins, recents ------------------------------------------------------------------------------
  const currentProjectOf = (computerId) => {
    const computer = computerById(computerId);
    return computer ? projectById(computer.currentProjectId) : null;
  };

  // The computer whose current project was opened last (the one the app bar subtitle names).
  function primaryContext() {
    const contexts = computers()
      .map((computer) => ({ computer, project: projectById(computer.currentProjectId) }))
      .filter((c) => c.project);
    if (!contexts.length) return null;
    const rank = (c) => (isReachable(c.computer) ? 1 : 0);
    return contexts.sort((a, b) => rank(b) - rank(a) || (b.project.recentAt || 0) - (a.project.recentAt || 0))[0];
  }

  function touchRecent(projectId) {
    store().patchById('projects', projectId, { recentAt: Fam.clock.now() });
  }

  function setCurrentProject(projectId) {
    const project = projectById(projectId);
    if (!project) return false;
    store().batch(() => {
      store().patchById('computers', project.computerId, { currentProjectId: projectId });
      touchRecent(projectId);
    });
    Fam.bus.emit('sessions:project:current', { projectId, computerId: project.computerId });
    Fam.ui.toast({ text: 'Current project: ' + projectLabel(project) });
    return true;
  }

  function togglePinned(projectId) {
    const project = projectById(projectId);
    if (!project) return;
    store().patchById('projects', projectId, { pinned: !project.pinned });
    Fam.ui.toast({ text: (project.pinned ? 'Unpinned ' : 'Pinned ') + projectLabel(project) });
  }

  /** A path with single slashes and none at its end. O(length). */
  const normalPath = (path) => { const single = path.replace(/\/+/g, '/'); return single.length > 1 && single.endsWith('/') ? single.slice(0, -1) : single; };

  function ensureProject(computerId, rawPath) {
    const path = normalPath(rawPath);
    const known = projectsOf(computerId).find((p) => p.path === path);
    if (known) return known;
    const project = { id: Fam.id('p-new'), computerId, path, alias: '', pinned: false, recentAt: Fam.clock.now(), git: false };
    store().append('projects', project);
    return project;
  }

  // ---- Folder trust (IS-13): a few fake folders ask for trust once, in the terminal -----------------------------------
  const trustKey = (computerId, path) => computerId + ':' + normalPath(path);
  const folderNeedsTrust = (computerId, path) => TRUST_REQUIRED.includes(normalPath(path))
    && !(store().get('trust.folders') || {})[trustKey(computerId, path)];
  /**
   * Whether this very folder is known to be trusted on that computer: it was accepted there, or it is a project the CLI opened without its
   * question. Anything else is not: an empty or relative path, one with `.` or `..`, a folder above or below a trusted one. O(projects).
   */
  function folderTrusted(computerId, rawPath) {
    const path = normalPath(String(rawPath || ''));
    if (!path.startsWith('/')) return false;
    if ((store().get('trust.folders') || {})[trustKey(computerId, path)]) return true;
    return !TRUST_REQUIRED.includes(path) && projectsOf(computerId).some((p) => p.path === path);
  }
  const trustFolder = (computerId, path) => store().patch('trust.folders', { [trustKey(computerId, path)]: true });

  // ---- UI ----------------------------------------------------------------------------------------------------------
  function screenState(ctx) {
    const base = 'ui.' + ctx.id + '.';
    return {
      get(key, fallback) {
        const value = store().get(base + key);
        return value === undefined ? fallback : value;
      },
      set(key, value) { store().set(base + key, value); },
    };
  }

  function projectMenuItems(project, getAnchor) {
    const isCurrent = (computerById(project.computerId) || {}).currentProjectId === project.id;
    return [
      { label: project.pinned ? 'Unpin' : 'Pin', icon: project.pinned ? 'pinned' : 'pin', onClick: () => togglePinned(project.id) },
      { label: 'Set as current project', icon: CURRENT_FOLDER_ICON, disabled: isCurrent, onClick: () => setCurrentProject(project.id) },
      { separator: true },
      {
        label: 'Folder actions…',
        icon: 'kebab-vertical',
        onClick: () => L.actions.openFolderMenu({
          computerId: project.computerId, path: project.path, label: projectLabel(project), sessions: projectSessions(project), anchor: getAnchor(),
        }),
      },
    ];
  }

  // The group's ⋯ menu in the sidebar (the sidebar appends "More actions…", the folder menu SC-59, itself).
  function projectGroupMenuItems(group) {
    const project = group.project;
    if (!project) return [];
    return [
      { label: 'New session here', icon: 'add', disabled: !group.reachable, onClick: () => Fam.router.push('SC-14', { projectId: project.id }) },
      { label: 'New session in folder…', icon: 'new-folder', disabled: !group.reachable, onClick: () => Fam.router.push('SC-12', { mode: 'pick', computerId: group.computerId }) },
      { label: 'Open folder…', icon: 'folder', onClick: () => Fam.router.show('SC-11', { projectId: project.id }) },
      { separator: true },
      { label: project.pinned ? 'Unpin' : 'Pin', icon: project.pinned ? 'pinned' : 'pin', onClick: () => togglePinned(project.id) },
      { label: 'Set as current project', icon: CURRENT_FOLDER_ICON, disabled: group.current, onClick: () => setCurrentProject(project.id) },
    ];
  }

  // The folder of a session below the group's root ('src/api'), or '' when it sits in the root itself.
  const subpathOf = (root, cwd) => (cwd && cwd.length > root.length && cwd.indexOf(root + '/') === 0 ? cwd.slice(root.length + 1) : '');

  function sectionOf(group) {
    return {
      id: 'project:' + group.computerId + '|' + group.path, kind: 'project',
      subpaths: Object.fromEntries(group.sessions.map((s) => [L.keyOf(s), subpathOf(group.path, s.cwd)])),
      title: group.label, icon: group.icon, current: group.current, path: group.path,
      subtitle: middlePath(group.shown, PATH_MAX_CHARS), computerId: group.computerId, sessions: group.sessions,
      menuItems: () => projectGroupMenuItems(group),
    };
  }

  // The sidebar's "Group by Project" provider (b01's registry). Registered at boot, after sessions-10 loaded, so it replaces the default one.
  Fam.onBoot(() => L.sidebar.registerGroupProvider('project', { label: 'Project', sections: (sessions) => projectGroups(sessions).map(sectionOf) }));

  // One line, never wrapped: the start is cut with an ellipsis (CSS), the text stays left-to-right.
  function pathLine(project, computer, showComputer) {
    const path = Fam.text.safe(middlePath(shortPath(project.path, project.computerId), PATH_MAX_CHARS)) + (showComputer && computer ? ' · ' + computer.name : '');
    return h('span', { class: 'fam-proj__path', title: project.path }, h('bdi', null, path));
  }

  function rowAriaLabel({ label, project, sessions, computer, isCurrent, reachable }) {
    const parts = [label, 'project', Fam.text.safe(shortPath(project.path, project.computerId)), computer ? computer.name : ''];
    if (isCurrent) parts.push('current project');
    if (project.pinned) parts.push('pinned');
    if (!reachable) parts.push('not connected');
    parts.push(Fam.format.count(sessions.length, 'session'));
    return parts.filter(Boolean).join(', ');
  }

  // One project row: folder icon (open folder when current), label, short path, state counts, age, kebab + long-press menu.
  function projectRow(entry, opts) {
    const { project, sessions } = entry;
    const options = opts || {};
    const computer = computerById(project.computerId);
    const isCurrent = Boolean(computer) && computer.currentProjectId === project.id;
    const reachable = isReachable(computer);
    const label = projectLabel(project);
    const seen = Math.max(entry.lastActive, project.recentAt || 0);
    let li = null;
    li = Fam.ui.listRow({
      leading: h('span', { class: 'fam-proj__icon' }, Fam.icon(isCurrent ? CURRENT_FOLDER_ICON : 'folder', { size: ROW_ICON_SIZE })),
      title: h('span', { class: 'fam-proj__title' },
        h('span', { class: 'fam-proj__label' }, label),
        project.pinned ? Fam.icon('pinned', { size: ROW_ICON_SIZE, label: 'Pinned' }) : null,
        isCurrent ? h('span', { class: 'fam-proj__tag' }, TAG_CURRENT) : null),
      subtitle: pathLine(project, computer, options.showComputer),
      meta: seen ? L.ageShort(seen) : null,
      selected: Boolean(options.selected),
      ariaLabel: rowAriaLabel({ label, project, sessions, computer, isCurrent, reachable }),
      menu: projectMenuItems(project, () => li),
      onClick: () => { if (options.onOpen) options.onOpen(project); },
    });
    const counts = L.stateSummary(L.stateCounts(sessions));
    if (counts) li.querySelector('.fam-row__press').append(h('span', { class: 'fam-proj__counts' }, counts));
    li.classList.add('fam-proj');
    li.dataset.projectId = project.id;
    li.dataset.reachable = String(reachable);
    return li;
  }

  Object.assign(L, {
    projectById, computerById, projectsOf, projectLabel, shortPath, projectSessions, projectEntry, groupProjects,
    projectScore, searchProjects, currentProjectOf, primaryContext, setCurrentProject, togglePinned, touchRecent,
    ensureProject, projectGroups, projectGroupMenuItems, middlePath, currentFolderIcon: () => CURRENT_FOLDER_ICON, folderNeedsTrust, folderTrusted, trustFolder, projectRow, projectMenuItems, screenState, forcedState, isReachable, updatedStamp, homeOf,
  });
}(window.Fam = window.Fam || {}));
