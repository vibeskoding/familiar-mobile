(function (Fam) {
  'use strict';
  /*
   * sessions-10: Fam.lib.sessions.sidebar (owner b01-sess-lib), redesign R1. One blended session list: sections Needs you,
   * Working, Recent and Archived (or one group per project), search, a View menu, header and footer. Call at render time.
   *
   *   const sb = Fam.lib.sessions.sidebar.mount(ctx, host, opts) -> {el, scroller, noticeHost, scrollToTop(), focusSearch(q?), refresh(), destroy()}
   *       ctx    any ctx with onDispose (screen or overlay); the component keeps its own scope and ends with ctx
   *       host   element to fill. The chrome stays put; `sb.scroller` (.fam-sb__list) is the only vertical scroller.
   *              `sb.noticeHost` is its first child (banners and strips of the screen; list rebuilds never touch it).
   *       opts   {variant?: 'sidebar'|'drawer'|'home' (fallback when no data-sidebar-mode ancestor),
   *               selectedId?(): id (default Fam.router.selection().sessionId),
   *               onOpen(s) (default Fam.router.show('SC-15')), onReview(s) (default onOpen), onMenu(s, rowEl),
   *               onNewSession(), onComputers(), onSettings(), onBookmarks() (the global list, SC-86), onClose() (drawer),
   *               onRefresh(): the View menu's Refresh entry; menuItems(): [{label, icon, onClick}] appended after it,
   *               onOpenHit(s, hit) (default: store ui.chatJump {sessionId, entryId, at}, then onOpen),
   *               rowOptions?(s, section) -> extra row opts (e.g. {ask}), states?: {view} (read at render time, by reference)}
   *   The shell sets data-sidebar-mode on an ancestor: 'permanent' | 'rail' | 'drawer' | 'home'; the component follows it.
   *   Store `ui.sessions` (written by the shell routes and by the helpers below; undefined = default):
   *       filter 'all'|'needs-you'|'working'|'background', computer 'all'|id, groupBy 'status'|'project'|'custom', query,
   *       scope 'titles'|'messages' (search in titles or in transcripts, US-104), collapsed {sectionId: bool},
   *       archivedExpanded, scrollTo, focusSearch (counter).
   *   Static helpers (store writes; work with nothing mounted):
   *       setGroupBy(v), groupBy(), setFilter({view?, computerId?}), setQuery(q), expandSection(id, {scroll}),
   *       focusSearch(q?), needsYouCount(), homeSummary() -> {needsYou: [s] oldest wait first, working: [s]} (the sections' rule).
   *   Registries (replace-by-id, safe to call at load time):
   *       registerGroupProvider(id, {label, sections(sessions, env) -> [section]})   'status', 'project' and 'custom' (user groups) ship here
   *           section = {id, kind, title, subtitle? (muted line under the title), icon?, current?, path?, computerId?, subpaths?: {sessionId: sub}, sessions,
   *                      defaultCollapsed?, menuItems?(api) -> items}
   *           env = {compare, online(s), aliases, folders, knownRoots, computers, now}
   *       registerSectionMenu(fn(section) -> items|null)   extra items of a section's ... menu; the menu always ends with
   *           "More actions..." that opens SC-59 (batch actions of b05).
   *   buildModel(data, ui) -> {sections, parts, matched, hits?, truncated?}   pure; `hits` (message scope) replaces the sections.
   * Complexity: rebuild O(n log n) for n sessions per store change; all rows are built (no virtualisation, n is small).
   */
  const L = Fam.lib.sessions = Fam.lib.sessions || {};
  const h = Fam.h;

  const UI_PATH = 'ui.sessions';
  const DEFAULT_UI = Object.freeze({
    filter: 'all', computer: 'all', groupBy: 'status', query: '', scope: 'titles', archivedExpanded: false, focusSearch: 0, scrollTo: null,
  });
  const GROUPS = Object.freeze([{ id: 'status', label: 'Status' }, { id: 'project', label: 'Project' }, { id: 'custom', label: 'Groups' }]);
  const MODE_BY_VARIANT = Object.freeze({ sidebar: 'permanent', drawer: 'drawer', home: 'home' });
  const STATUS_SORTS = new Set(['statusAsc', 'statusDesc']);
  const ICON_SIZE = 16;
  const ARCHIVED_ID = 'archived';
  const BATCH_SCREEN = 'SC-59';
  const BOOKMARKS_SCREEN = 'SC-86';
  const BOOKMARKS_PATH = 'bookmarks';
  const SECTION_LABEL = Object.freeze({ 'needs-you': 'Needs you', working: 'Working', recent: 'Recent' });
  const CONNECTED = 'connected';
  const MS_PER_SECOND = 1000;
  const SCOPES = Object.freeze([{ id: 'titles', label: 'Titles' }, { id: 'messages', label: 'Messages' }]);
  // US-104.1: a query of fewer characters does not search transcripts.
  const MIN_MESSAGE_QUERY_CHARS = 2;
  const MAX_HITS = 100;
  const ROLE_LABEL = Object.freeze({ you: 'You', claude: 'Assistant' });
  const CHAT_JUMP_PATH = 'ui.chatJump';
  // Sections whose header already names the state of every row.
  const STATE_SECTIONS = new Set(['needs-you', 'working']);

  /* ---------- store access ---------- */

  const readUi = () => Object.assign({}, DEFAULT_UI, { collapsed: {} }, Fam.store.get(UI_PATH));
  const setUi = (partial) => Fam.store.update(UI_PATH, (cur) => Object.assign({}, cur, partial));

  function readData() {
    const get = (p) => Fam.store.get(p);
    const settings = get('settings') || {};
    return {
      sessions: get('sessions') || [], groups: get('groups') || [], transcripts: get('transcripts') || {}, computers: get('computers') || [], projects: get('projects') || [], store: get('store') || {},
      archiveAfterDays: settings.archiveAfterDays, sortBy: settings.sortBy, now: Fam.clock.now(),
    };
  }

  /* ---------- model (pure) ---------- */

  const providers = new Map();
  const menuProviders = [];

  function online(computers) {
    const away = new Set((computers || []).filter((c) => c.status !== CONNECTED).map((c) => c.id));
    return (s) => !away.has(s.computerId);
  }

  function passesView(s, view) {
    const state = Fam.model.stateOf(s);
    if (view === 'needs-you') return state === 'waiting';
    if (view === 'working') return state === 'working';
    if (view === 'background') return s.kind === 'background';
    return true;
  }

  // Sections already say "status", so the two status sorts mean "newest first" inside them.
  function sectionCompare(sortBy) { return !sortBy || STATUS_SORTS.has(sortBy) ? L.byRecency : L.comparator(sortBy); }

  function byStateThenAge(a, b) {
    return (L.STATUS_ORDER.indexOf(Fam.model.stateOf(a)) - L.STATUS_ORDER.indexOf(Fam.model.stateOf(b))) || L.byRecency(a, b);
  }

  function projectCompare(sortBy) { return !sortBy || STATUS_SORTS.has(sortBy) ? byStateThenAge : L.comparator(sortBy); }

  function searchMatches(pool, query) {
    if (!L.tokenize(query).length) return { sessions: pool, parts: new Map() };
    const entries = pool.map((s) => ({ key: L.keyOf(s), title: L.labelOf(s), messages: [] }));
    const hits = L.searchSessions(entries, query, { scope: 'titles' });
    const parts = new Map(hits.map((hit) => [hit.key, hit.titleParts]));
    return { sessions: pool.filter((s) => parts.has(L.keyOf(s))), parts };
  }

  const queryLength = (query) => L.clampQuery(query).trim().length;
  const searchesMessages = (ui) => ui.scope === 'messages' && queryLength(ui.query) >= MIN_MESSAGE_QUERY_CHARS;

  // The parsed messages of one transcript are kept while the transcript array is the same object.
  const parsedMessages = new WeakMap();

  function messagesOf(transcript) {
    if (!transcript) return [];
    if (!parsedMessages.has(transcript)) parsedMessages.set(transcript, L.transcriptMessages(transcript));
    return parsedMessages.get(transcript);
  }

  // Hits of the message search, newest first. O(sum of message lengths x words) over the pool; at most MAX_HITS kept.
  function messageHits(pool, query, transcripts) {
    const bySession = new Map(pool.map((s) => [L.keyOf(s), s]));
    const entries = pool.map((s) => ({ key: L.keyOf(s), title: L.labelOf(s), messages: messagesOf(transcripts[L.keyOf(s)]) }));
    const hits = [];
    L.searchSessions(entries, query, { scope: 'messages' })
      .forEach((r) => r.hits.forEach((hit) => hits.push({ session: bySession.get(r.key), hit })));
    hits.sort((a, b) => (b.hit.ts || 0) - (a.hit.ts || 0));
    return { hits: hits.slice(0, MAX_HITS), truncated: hits.length > MAX_HITS };
  }

  function section(id, kind, title, sessions, extra) {
    return Object.assign({ id, kind, title, sessions }, extra);
  }

  function statusSections(sessions, env) {
    const state = (s) => Fam.model.stateOf(s);
    // A session of a computer that is not connected keeps its state section (dimmed), so counts match what the rows say.
    const needs = sessions.filter((s) => state(s) === 'waiting').sort(L.byWaitingSince);
    const working = sessions.filter((s) => state(s) === 'working').sort(env.compare);
    const rest = sessions.filter((s) => !needs.includes(s) && !working.includes(s)).sort(env.compare);
    return [
      section('needs-you', 'needs-you', SECTION_LABEL['needs-you'], needs, { icon: 'bell' }),
      section('working', 'working', SECTION_LABEL.working, working, { icon: 'sync' }),
      section('recent', 'recent', SECTION_LABEL.recent, rest, { icon: 'history' }),
    ];
  }

  function projectSections(sessions, env) {
    return L.folderGroups(sessions, { folders: env.folders, knownRoots: env.knownRoots, compare: env.projectCompare, aliases: env.aliases })
      .map((g) => section('project:' + g.key, 'project', g.label, g.items.map((i) => i.session), {
        icon: g.workspace ? 'root-folder' : 'folder', current: g.workspace, path: g.root, computerId: g.computerId,
        subpaths: Object.fromEntries(g.items.map((i) => [L.keyOf(i.session), i.subpath])),
      }));
  }

  // The user's own groups (P-66): stored order, empty groups kept, "Ungrouped" last.
  function customSections(sessions, env) {
    return L.groupBackground(sessions, env.groups, env.compare).map((g) => section(
      g.id === null ? 'group:ungrouped' : 'group:' + g.id, 'group', g.name, g.sessions,
      { icon: 'layers', groupId: g.id || '', keepEmpty: g.id !== null }));
  }

  providers.set('status', { label: 'Status', sections: statusSections });
  providers.set('custom', { label: 'Groups', sections: customSections });
  providers.set('project', { label: 'Project', sections: projectSections });

  function envOf(data) {
    const folders = data.computers.flatMap((c) => Fam.model.workspaceFolders(c.id));
    return {
      compare: sectionCompare(data.sortBy), projectCompare: projectCompare(data.sortBy), online: online(data.computers),
      aliases: L.currentAliases(), groups: data.groups, folders, knownRoots: data.projects.map((p) => p.path), computers: data.computers, now: data.now,
    };
  }

  function buildModel(data, ui) {
    const env = envOf(data);
    // A session waiting to be removed leaves the list, but stays findable while a search is active (decision #72).
    const searching = L.tokenize(ui.query).length > 0;
    const pool = data.sessions
      .filter((s) => (searching || !L.isRemovalPending(s, data.now)) && !L.isEmptyPanel(s, data.transcripts) && (ui.computer === 'all' || s.computerId === ui.computer))
      .filter((s) => passesView(s, ui.filter));
    if (searchesMessages(ui)) {
      const found = messageHits(pool, ui.query, data.transcripts);
      return { sections: [], hits: found.hits, truncated: found.truncated, parts: new Map(), matched: found.hits.length, env };
    }
    const found = searchMatches(pool, ui.query);
    const archivedNow = (s) => Fam.model.stateOf(s) !== 'waiting' && L.isArchived(s, data.store, data.archiveAfterDays, data.now);
    const live = found.sessions.filter((s) => !archivedNow(s));
    const archived = found.sessions.filter(archivedNow).sort(env.compare);
    const provider = providers.get(ui.groupBy) || providers.get('status');
    const sections = provider.sections(live, env).filter((sec) => sec.sessions.length || sec.keepEmpty);
    if (archived.length) sections.push(section(ARCHIVED_ID, 'archived', 'Archived', archived, { icon: 'archive', defaultCollapsed: true }));
    return { sections, parts: found.parts, matched: found.sessions.length, env };
  }

  /* ---------- static helpers ---------- */

  // The Needs you and Working sections as the list shows them, ignoring filters and the query: the hero, the badge and the
  // summary line read these, so every number agrees with the sections.
  function homeSummary() {
    const sections = buildModel(readData(), Object.assign(readUi(), { filter: 'all', computer: 'all', query: '', groupBy: 'status' })).sections;
    const items = (id) => (sections.find((sec) => sec.id === id) || { sessions: [] }).sessions;
    return { needsYou: items('needs-you'), working: items('working') };
  }

  const needsYouCount = () => homeSummary().needsYou.length;

  function collapsedOf(sec, ui) {
    if (sec.id === ARCHIVED_ID) return !ui.archivedExpanded;
    return ui.collapsed[sec.id] === undefined ? Boolean(sec.defaultCollapsed) : Boolean(ui.collapsed[sec.id]);
  }

  function expandSection(id, opts) {
    const scroll = opts && opts.scroll ? { scrollTo: id } : {};
    if (id === ARCHIVED_ID) setUi(Object.assign({ archivedExpanded: true }, scroll));
    else setUi(Object.assign({ collapsed: Object.assign({}, readUi().collapsed, { [id]: false }) }, scroll));
  }

  function toggleSection(sec) {
    const ui = readUi();
    if (sec.id === ARCHIVED_ID) { setUi({ archivedExpanded: !ui.archivedExpanded }); return; }
    setUi({ collapsed: Object.assign({}, ui.collapsed, { [sec.id]: !collapsedOf(sec, ui) }) });
  }

  function setFilter(f) {
    const next = {};
    if (f.view !== undefined) next.filter = f.view;
    if (f.computerId !== undefined) next.computer = f.computerId || 'all';
    setUi(next);
  }

  function focusSearch(q) {
    const next = { focusSearch: readUi().focusSearch + 1 };
    if (q !== undefined) next.query = L.clampQuery(q);
    setUi(next);
  }

  /* ---------- pieces ---------- */

  function computerChipInfo(data, ui) {
    const c = ui.computer === 'all' ? null : data.computers.find((x) => x.id === ui.computer);
    if (c) return { name: c.name, monogram: c.monogram, status: c.status };
    const up = data.computers.filter((x) => x.status === CONNECTED).length;
    return { name: 'All computers', monogram: 'All', status: up === data.computers.length ? CONNECTED : up ? 'partial' : 'offline' };
  }

  function dot(status) { return h('span', { class: 'fam-sb__dot', dataset: { status }, 'aria-hidden': 'true' }); }

  function titleNode(parts) {
    return h('span', null, parts.map((p) => (p.match ? h('mark', { class: 'fam-sb__mark' }, p.text) : p.text)));
  }

  function iconBtn(icon, label, onClick, extraClass) {
    const b = Fam.ui.iconButton({ icon, label, onClick });
    if (extraClass) b.classList.add(extraClass);
    return b;
  }

  // The Bookmarks control (owner feedback 2026-12-22 #3): an icon button with a muted count, in the header (compact and drawer), in the
  // search row (sidebar) and in the rail. It opens the global list (SC-86). The accessible name carries the count.
  function bookmarksButton(onClick, extraClass) {
    const count = h('span', { class: 'fam-sb__bmcount', 'aria-hidden': 'true' });
    const button = iconBtn('bookmarks', 'Bookmarks', onClick, extraClass);
    button.classList.add('fam-sb__bm');
    button.append(count);
    const paint = (list) => {
      const n = Array.isArray(list) ? list.length : 0;
      count.textContent = n ? String(n) : '';
      count.hidden = n === 0;
      button.setAttribute('aria-label', n ? 'Bookmarks, ' + n + ' saved' : 'Bookmarks');
    };
    paint(Fam.store.get(BOOKMARKS_PATH));
    return { button, paint };
  }

  function batchParams(sec, anchor) {
    return {
      scope: 'section', section: sec.kind, label: sec.title, sessionIds: sec.sessions.map(L.keyOf).join(','),
      computerId: sec.computerId, path: sec.path, groupId: sec.groupId || '', anchor,
    };
  }

  function openSectionMenu(sec, anchor) {
    const own = typeof sec.menuItems === 'function' ? sec.menuItems({ section: sec }) : [];
    const extra = menuProviders.flatMap((fn) => fn(sec) || []);
    const custom = own.concat(extra);
    const batch = { label: 'More actions…', icon: 'kebab-vertical', onClick: () => Fam.ui.open(BATCH_SCREEN, batchParams(sec, anchor)) };
    if (!custom.length) { Fam.ui.open(BATCH_SCREEN, batchParams(sec, anchor)); return; }
    Fam.ui.menu({ anchor, title: sec.title, items: custom.concat([{ separator: true }, batch]) });
  }

  // One line (28 dp compact, 32 dp from 840 dp): chevron, icon, name, computer (project groups on 2+ computers), count.
  // The folder path is the tooltip, and the current project's icon carries its name.
  function sectionHead(sec, collapsed, bodyId, count, computerName) {
    const icon = sec.icon ? h('span', Object.assign({ class: 'fam-sb__secicon' }, sec.current ? { role: 'img', 'aria-label': 'Current project', title: 'Current project' } : { 'aria-hidden': 'true' }),
      Fam.icon(sec.icon, { size: ICON_SIZE })) : null;
    const toggle = h('button', {
      type: 'button', class: 'fam-row__press fam-sb__toggle', tabindex: '0', 'aria-expanded': String(!collapsed), 'aria-controls': bodyId,
      title: sec.subtitle || sec.path || null, on: { click: () => toggleSection(sec) },
    },
    h('span', { class: 'fam-sb__chev', 'aria-hidden': 'true' }, Fam.icon(collapsed ? 'chevron-right' : 'chevron-down', { size: ICON_SIZE })),
    icon,
    h('span', { class: 'fam-sb__label' }, sec.title),
    computerName ? h('span', { class: 'fam-sb__sub' }, computerName) : null,
    h('span', { class: 'fam-sb__count' }, String(count)));
    const more = Fam.ui.iconButton({ icon: 'kebab-vertical', label: sec.title + ' actions', onClick: (e) => openSectionMenu(sec, e.currentTarget) });
    more.classList.add('fam-sb__more');
    return h('div', { class: 'fam-sb__sechead' }, toggle, more);
  }

  /* ---------- mount ---------- */

  function hooksOf(o) {
    const open = o.onOpen || ((s) => Fam.router.show('SC-15', { sessionId: L.keyOf(s) }));
    return {
      open,
      review: o.onReview || open,
      menu: o.onMenu,
      newSession: o.onNewSession || (() => Fam.router.push('SC-14')),
      computers: o.onComputers || (() => Fam.router.show('SC-37')),
      settings: o.onSettings || (() => Fam.router.show('SC-39')),
      close: o.onClose || (() => Fam.shell.sidebar.closeDrawer()),
      bookmarks: o.onBookmarks || (() => Fam.ui.open(BOOKMARKS_SCREEN, {})),
      refresh: o.onRefresh,
      menuItems: o.menuItems,
      selectedId: o.selectedId || (() => (Fam.router.selection() || {}).sessionId || ''),
      openHit: o.onOpenHit || ((s, hit) => {
        if (hit.id) Fam.store.set(CHAT_JUMP_PATH, { sessionId: L.keyOf(s), entryId: hit.id, at: Fam.clock.now() });
        open(s);
      }),
      rowOptions: o.rowOptions,
      states: o.states || {},
    };
  }

  function buildSearch(onInput, onEscape) {
    const input = h('input', {
      type: 'search', class: 'fam-sb__input', placeholder: 'Search sessions', 'aria-label': 'Search sessions',
      maxlength: String(L.MAX_QUERY_CHARS), autocomplete: 'off', spellcheck: 'false',
      on: {
        input: () => onInput(input.value),
        keydown: (e) => { if (e.key === 'Escape' && input.value) { e.stopPropagation(); onEscape(); } },
      },
    });
    const clear = iconBtn('clear-all', 'Clear search', (e) => { e.preventDefault(); onEscape(); input.focus(); }, 'fam-sb__clear');
    clear.hidden = true;
    const pill = h('label', { class: 'fam-sb__search' }, Fam.icon('search', { size: ICON_SIZE }), input, clear, h('kbd', { class: 'fam-sb__kbd', 'aria-hidden': 'true' }, 'Ctrl K'));
    return { pill, input, clear };
  }

  // The View menu: grouping and the background filter on top, then the list actions, then navigation.
  // Computers are chosen with the header chip and the state sections already show Needs you and Working.
  function viewMenuItems(ui, hooks) {
    const refresh = hooks.refresh ? [{ label: 'Refresh', icon: 'refresh', onClick: hooks.refresh }] : [];
    return [
      { type: 'segmented', label: 'Group', icon: 'list-tree', items: GROUPS, value: ui.groupBy, onChange: (v) => setUi({ groupBy: v }) },
      { type: 'switch', label: 'Background only', checked: ui.filter === 'background', onChange: (on) => setFilter({ view: on ? 'background' : 'all' }) },
      { separator: true },
      { label: 'Sort…', icon: 'list-ordered', onClick: () => Fam.ui.open('SC-52', {}) },
      { label: 'Groups…', icon: 'group-by-ref-type', onClick: () => Fam.ui.open('SC-53', {}) },
      { label: 'Restore deleted session…', icon: 'discard', onClick: () => Fam.router.push('SC-57') },
      { label: 'Bookmarks', icon: 'bookmarks', onClick: () => Fam.ui.open(BOOKMARKS_SCREEN, {}) },
    ].concat(refresh, hooks.menuItems ? hooks.menuItems() : [], [
      { separator: true },
      { label: 'Computers', icon: 'vm', onClick: () => hooks.computers() },
      { label: 'Settings', icon: 'gear', onClick: () => hooks.settings() },
    ]);
  }

  // P-129: row actions, in the order Stop, Kill, Delete (Unarchive first on archived rows). A running background job has all
  // three, any other session has Delete only, a chat-panel row has none. They reveal by swipe or hover; nothing runs on reveal.
  function actionsFor(s, sec, m) {
    if (s.inPanel || s.inOtherWindow || !m.env.online(s)) return [];
    const title = L.labelOf(s);
    const run = (action) => () => L.actions.runAction(action, L.keyOf(s));
    const act = (action, icon, label, danger) => ({ icon, label: label + ' ' + title, danger, onClick: run(action) });
    const running = s.kind === 'background' && L.isRunningJob(s);
    return [].concat(
      sec.kind === 'archived' ? [act('unarchive', 'inbox', 'Unarchive')] : [],
      running ? [act('stop', 'debug-stop', 'Stop'), act('kill', 'circle-slash', 'Kill')] : [],
      [act('delete', 'trash', 'Delete', true)],
    );
  }

  function mount(ctx, host, opts) {
    const hooks = hooksOf(opts || {});
    const fallbackMode = MODE_BY_VARIANT[(opts && opts.variant) || 'home'];
    const root = h('div', { class: 'fam-sb' });
    let ui = readUi();
    let data = readData();
    let signature = '';
    let tick = ui.focusSearch;

    const modeRoot = () => host.closest('[data-sidebar-mode]');
    const mode = () => (modeRoot() ? modeRoot().dataset.sidebarMode : fallbackMode);

    const search = buildSearch((q) => setUi({ query: L.clampQuery(q) }), () => setUi({ query: '' }));
    const chip = h('button', { type: 'button', class: 'fam-sb__chip', 'aria-haspopup': 'menu', on: { click: () => openComputerMenu() } });
    const scopeSeg = Fam.ui.segmented({ items: SCOPES, value: ui.scope, label: 'Search in', onChange: (v) => setUi({ scope: v }) });
    const scopeRow = h('div', { class: 'fam-sb__scope', hidden: true }, scopeSeg);
    const noticeHost = h('div', { class: 'fam-sb__notices' });
    // The only cue that Background only is on besides the toggled icon: one muted line with its own Clear.
    const filterNote = h('button', { type: 'button', class: 'fam-sb__filternote', hidden: true, on: { click: () => setFilter({ view: 'all' }) } },
      Fam.icon('layers', { size: ICON_SIZE }), h('span', null, 'Background only'), h('span', { class: 'fam-sb__filterclear' }, 'Clear'));
    const status = h('div', { class: 'fam-sb__live', role: 'status' });
    const listHost = h('ul', { class: 'fam-sb__sections', role: 'list', 'aria-label': 'Sessions' });
    const scroller = h('div', { class: 'fam-sb__list' }, noticeHost, scopeRow, filterNote, listHost, status);
    const footStatus = h('span', { class: 'fam-sb__foot-status' });
    const railBadge = h('span', { class: 'fam-sb__badge', 'aria-hidden': 'true' });
    let searching = false;

    function openComputerMenu() {
      const items = [{ label: 'All computers', icon: 'vm', checked: ui.computer === 'all', onClick: () => setFilter({ computerId: null }) }]
        .concat(data.computers.map((c) => ({ label: c.name, icon: 'vm', checked: ui.computer === c.id, onClick: () => setFilter({ computerId: c.id }) })));
      Fam.ui.menu({ anchor: chip, title: 'Computer', items });
    }

    const openViewMenu = (anchor) => Fam.ui.menu({ anchor, title: 'View', items: viewMenuItems(ui, hooks) });
    const openSearch = () => { searching = true; syncChrome(); search.input.focus(); };
    const closeSearch = () => { searching = false; setUi({ query: '' }); syncChrome(); };
    // The View button sits at the end of the field, so the search row keeps its height.
    search.pill.append(iconBtn('filter', 'View: group and filter', (e) => { e.preventDefault(); openViewMenu(e.currentTarget); }, 'fam-sb__view'));

    const openBookmarks = () => { hooks.bookmarks(); if (root.dataset.mode === 'drawer') hooks.close(); };
    const bm = { header: bookmarksButton(openBookmarks, 'fam-sb__act-bookmarks'), tool: bookmarksButton(openBookmarks, 'fam-sb__tool-bookmarks'), rail: bookmarksButton(() => { Fam.ui.open(BOOKMARKS_SCREEN, {}); }, 'fam-sb__rail-bookmarks') };

    // Compact: one 48 dp row (mark, computer, search icon, menu); searching swaps it for [back] [field] [view].
    // Sidebar: a 44 dp row (mark, name, computer, new, collapse) and a 36 dp row (field, view).
    const header = h('header', { class: 'fam-sb__header' },
      h('div', { class: 'fam-sb__brand' }, Fam.appMark(20), h('span', { class: 'fam-sb__word' }, 'Familiar')),
      chip,
      h('div', { class: 'fam-sb__acts' },
        bm.header.button,
        iconBtn('add', 'New session', () => hooks.newSession(), 'fam-sb__act-new'),
        iconBtn('search', 'Search sessions', openSearch, 'fam-sb__act-search'),
        iconBtn('kebab-vertical', 'More', (e) => openViewMenu(e.currentTarget), 'fam-sb__act-menu'),
        iconBtn('layout-sidebar-left', 'Collapse sidebar', () => Fam.shell.sidebar.setCollapsed(true), 'fam-sb__act-collapse')));
    // G6: a tap on the empty part of the header scrolls the list to the top (the shell wires only app bars).
    header.addEventListener('click', (e) => { if (!e.target.closest('button')) ctx.tapTop(); });
    const toolbar = h('div', { class: 'fam-sb__toolbar' },
      iconBtn('arrow-left', 'Close search', closeSearch, 'fam-sb__back'),
      search.pill, bm.tool.button);
    const footer = h('button', { type: 'button', class: 'fam-sb__footer', on: { click: () => hooks.computers() } }, footStatus);
    const rail = h('nav', { class: 'fam-sb__rail', 'aria-label': 'Sidebar rail' },
      iconBtn('menu', 'Expand sidebar', () => Fam.shell.sidebar.setCollapsed(false)),
      iconBtn('search', 'Search sessions', () => { Fam.shell.sidebar.setCollapsed(false); focusSearch(); }),
      bm.rail.button,
      iconBtn('add', 'New session', () => hooks.newSession()),
      h('span', { class: 'fam-sb__railwrap' },
        iconBtn('bell', 'Needs you', () => { Fam.shell.sidebar.setCollapsed(false); expandSection('needs-you', { scroll: true }); }), railBadge),
      iconBtn('vm', 'Computers', () => hooks.computers()), iconBtn('gear', 'Settings', () => hooks.settings()));
    const full = h('div', { class: 'fam-sb__full' }, header, toolbar, scroller, footer);
    root.append(full, rail);
    host.append(root);
    root.classList.add('fam-sb--ready');

    function syncChrome() {
      root.dataset.mode = mode();
      root.dataset.searching = String(searching || ui.query !== '');
      const info = computerChipInfo(data, ui);
      Fam.clear(chip).append(dot(info.status), h('span', { class: 'fam-sb__chipname' }, info.name),
        h('span', { class: 'fam-sb__chipmono', 'aria-hidden': 'true' }, info.monogram), Fam.icon('chevron-down', { size: ICON_SIZE }));
      chip.setAttribute('aria-label', 'Computer: ' + info.name + ', ' + info.status);
      chip.title = info.name;
      if (search.input.value !== ui.query) search.input.value = ui.query;
      search.clear.hidden = ui.query === '';
      scopeRow.hidden = queryLength(ui.query) < MIN_MESSAGE_QUERY_CHARS;
      scopeSeg.setValue(ui.scope);
      filterNote.hidden = ui.filter !== 'background';
      // Section headers pin below the scope switch when it is shown.
      scroller.style.setProperty('--fam-sb-sticky-top', scopeRow.hidden ? '0px' : scopeRow.offsetHeight + 'px');
      const filtered = ui.filter !== 'all' || ui.computer !== 'all';
      root.querySelectorAll('.fam-sb__view, .fam-sb__act-menu').forEach((b) => b.classList.toggle('is-toggled', filtered));
      const down = data.computers.filter((c) => c.status !== CONNECTED);
      footer.hidden = down.length === 0;
      Fam.clear(footStatus).append(dot('offline'), down.length === 1 ? down[0].name + ' is not connected' : down.length + ' computers are not connected');
      const n = needsYouCount();
      railBadge.textContent = n ? String(n) : '';
      railBadge.hidden = !n;
    }

    function rowOptionsFor(s, sec, m) {
      const projectMode = ui.groupBy === 'project';
      const waiting = Fam.model.stateOf(s) === 'waiting';
      const base = {
        variant: 'inbox', onOpen: waiting ? hooks.review : hooks.open, onMenu: hooks.menu, dimmed: !m.env.online(s),
        selected: L.keyOf(s) === hooks.selectedId(), hideState: !projectMode && STATE_SECTIONS.has(sec.id),
        subpath: sec.subpaths ? sec.subpaths[L.keyOf(s)] : '', showProject: !projectMode, showComputer: projectMode ? false : undefined,
        titleNode: m.parts.has(L.keyOf(s)) ? titleNode(m.parts.get(L.keyOf(s))) : undefined,
      };
      base.actions = actionsFor(s, sec, m);
      if (L.isRemovalPending(s, m.env.now)) base.subline = 'Removing in ' + Math.ceil((s.removePendingUntil - m.env.now) / MS_PER_SECOND) + ' s';
      return Object.assign(base, hooks.rowOptions ? hooks.rowOptions(s, sec) : {});
    }

    function hitRow(s, hit) {
      const who = ROLE_LABEL[hit.role] || hit.role;
      const plain = hit.parts.map((p) => p.text).join('');
      const label = L.labelOf(s) + ', ' + who.toLowerCase() + ': ' + plain + (hit.ts ? ', ' + L.agoWords(hit.ts) + ' ago' : '');
      return h('li', { class: 'fam-sb__hititem' }, h('button', {
        type: 'button', class: 'fam-row__press fam-sb__hit', tabindex: '0', 'aria-label': label, on: { click: () => hooks.openHit(s, hit) },
      },
      h('span', { class: 'fam-sb__hittop' }, h('span', { class: 'fam-sb__hittitle' }, L.labelOf(s)), h('span', { class: 'fam-sb__hitage' }, L.ageShort(hit.ts))),
      h('span', { class: 'fam-sb__snippet' }, h('span', { class: 'fam-sb__who' }, who), titleNode(hit.parts))));
    }

    function buildHits(m) {
      const items = [h('li', { class: 'fam-sb__hitshead' }, h('span', { class: 'fam-sb__label' }, 'Messages'), h('span', { class: 'fam-sb__count' }, String(m.hits.length)))];
      m.hits.forEach(({ session, hit }) => items.push(hitRow(session, hit)));
      if (m.truncated) items.push(h('li', { class: 'fam-sb__more-note' }, 'More results not shown'));
      return items;
    }

    function computerNameOf(sec) {
      const c = data.computers.find((x) => x.id === sec.computerId);
      return c ? c.name : '';
    }

    function buildSection(sec, m) {
      const collapsed = collapsedOf(sec, ui);
      const bodyId = Fam.id('fam-sb-body');
      const list = h('ul', { class: 'fam-sb__rows', role: 'list' }, sec.sessions.map((s) => L.row(s, rowOptionsFor(s, sec, m))));
      const body = h('div', { class: 'fam-sb__body', id: bodyId, inert: collapsed }, h('div', { class: 'fam-sb__bodyinner' }, list));
      return h('li', { class: ['fam-sb__section', collapsed ? 'is-collapsed' : ''], dataset: { section: sec.id, kind: sec.kind, defaultCollapsed: String(Boolean(sec.defaultCollapsed)) } },
        sectionHead(sec, collapsed, bodyId, sec.sessions.length, sec.kind === 'project' && data.computers.length > 1 ? computerNameOf(sec) : ''), body);
    }

    function emptyBlock(m) {
      if (!data.sessions.length) {
        return Fam.ui.emptyState({ icon: 'list-unordered', title: 'No sessions yet', text: 'Start a session on one of your computers and it shows up here.',
          actions: [{ label: 'New session', variant: 'filled', onClick: () => hooks.newSession() }] });
      }
      return Fam.ui.emptyState({ icon: 'search', title: 'No session matches', text: 'Nothing fits this search or filter.',
        actions: [{ label: 'Clear filters', onClick: () => setUi({ filter: 'all', computer: 'all', query: '' }) }] });
    }

    function focusKeyOf(el) {
      const row = el && el.closest ? el.closest('[data-session-id]') : null;
      const head = el && el.closest ? el.closest('[data-section]') : null;
      return { id: row ? row.dataset.sessionId : null, section: head ? head.dataset.section : null, toggle: Boolean(el && el.classList && el.classList.contains('fam-sb__toggle')) };
    }

    function restoreFocus(key) {
      const target = key.id ? listHost.querySelector('[data-session-id="' + key.id + '"] .fam-srow__main')
        : key.section ? listHost.querySelector('[data-section="' + key.section + '"] .fam-sb__toggle') : null;
      if (target) target.focus();
    }

    function renderList() {
      const m = buildModel(data, ui);
      const active = document.activeElement && listHost.contains(document.activeElement) ? focusKeyOf(document.activeElement) : null;
      const top = scroller.scrollTop;
      Fam.clear(listHost);
      if (m.hits && m.hits.length) listHost.append(...buildHits(m));
      else if (m.sections.length) m.sections.forEach((sec) => listHost.append(buildSection(sec, m)));
      else listHost.append(h('li', { class: 'fam-sb__empty' }, emptyBlock(m)));
      scroller.scrollTop = top;
      if (active) restoreFocus(active);
      status.textContent = ui.query || ui.filter !== 'all' ? Fam.format.count(m.matched, m.hits ? 'message' : 'session') + ' shown' : '';
    }

    function applyCollapsed() {
      listHost.querySelectorAll('.fam-sb__section').forEach((li) => {
        const collapsed = collapsedOf({ id: li.dataset.section, defaultCollapsed: li.dataset.defaultCollapsed === 'true' }, ui);
        li.classList.toggle('is-collapsed', collapsed);
        li.querySelector('.fam-sb__body').inert = collapsed;
        li.querySelector('.fam-sb__toggle').setAttribute('aria-expanded', String(!collapsed));
        li.querySelector('.fam-sb__chev').replaceChildren(Fam.icon(collapsed ? 'chevron-right' : 'chevron-down', { size: ICON_SIZE }));
      });
    }

    function consumeRequests() {
      if (ui.scrollTo) {
        // The section element has no box (display: contents): bring its body into view.
        const body = listHost.querySelector('[data-section="' + ui.scrollTo + '"] .fam-sb__body');
        if (body) {
          void scroller.offsetHeight;
          const pinned = parseFloat(scroller.style.getPropertyValue('--fam-sb-sticky-top')) || 0;
          scroller.scrollTop = body.offsetTop - body.previousElementSibling.offsetHeight - pinned;
        }
        root.classList.remove('is-instant');
        setUi({ scrollTo: null });
      }
      if (ui.focusSearch !== tick) {
        tick = ui.focusSearch;
        if (mode() === 'rail') Fam.shell.sidebar.setCollapsed(false);
        searching = true;
        syncChrome();
        search.input.focus();
      }
    }

    const signatureOf = () => JSON.stringify([ui.filter, ui.computer, ui.groupBy, ui.query, ui.scope]);

    function refreshAll() {
      ui = readUi();
      data = readData();
      signature = signatureOf();
      syncChrome();
      renderList();
    }

    function onUi() {
      ui = readUi();
      syncChrome();
      if (signatureOf() !== signature) { signature = signatureOf(); renderList(); } else {
        // A programmatic expand-and-scroll must not animate: the scroll target is the final layout.
        if (ui.scrollTo) root.classList.add('is-instant');
        applyCollapsed();
      }
      consumeRequests();
    }

    function onData() { data = readData(); syncChrome(); renderList(); }

    // A scope of its own, so destroy() can release everything at once; it also ends with the screen that owns `ctx`.
    const scope = Fam.createScope();
    ctx.onDispose(() => scope.dispose());
    ['sessions', 'groups', 'computers', 'projects', 'store', 'settings', 'workspace'].forEach((path) => scope.subscribe(path, onData));
    scope.subscribe(UI_PATH, onUi);
    scope.subscribe(BOOKMARKS_PATH, (list) => Object.values(bm).forEach((x) => x.paint(list)));
    scope.on('route:change', onData);
    scope.every(Fam.MS.minute, onData);
    // The "Removing in N s" tag counts down while such a row is on screen.
    scope.every(MS_PER_SECOND, () => { if (ui.query && data.sessions.some((s) => L.isRemovalPending(s, Fam.clock.now()))) onData(); });
    // The shell writes data-sidebar-mode on the screen root, often after this mount; watch that element (not an ancestor that
    // may not carry the attribute yet), and the shell's own change event, so rail and full sidebar never get out of step.
    const modeHost = host.closest('[data-screen]') || host;
    const observer = new MutationObserver(syncChrome);
    observer.observe(modeHost, { attributes: true, attributeFilter: ['data-sidebar-mode'] });
    scope.onDispose(() => observer.disconnect());
    scope.on('sidebar:change', syncChrome);
    refreshAll();

    return {
      el: root, scroller, noticeHost, refresh: refreshAll,
      scrollToTop() { Fam.ui.scrollToTop(scroller); },
      focusSearch(q) { focusSearch(q); },
      destroy() { scope.dispose(); root.remove(); },
    };
  }

  L.sidebar = {
    mount, buildModel, needsYouCount, homeSummary, expandSection, setFilter, focusSearch,
    setGroupBy(v) { setUi({ groupBy: v }); },
    groupBy() { return readUi().groupBy; },
    setQuery(q) { setUi({ query: q }); },
    registerGroupProvider(id, provider) { providers.set(id, provider); },
    registerSectionMenu(fn) { menuProviders.push(fn); },
  };
}(window.Fam = window.Fam || {}));
