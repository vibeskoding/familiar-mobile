/*
 * chat-05: the session app bar shared by SC-15, SC-16 and SC-17 (owner b09-chat-screen). Call at RENDER time.
 * Redesign R1 addendum B: no tab or pill row. The view switch is two icon toggles in the app bar.
 *
 *   chat.sessionHeader(ctx, {sessionId, active?, paneTitle?, paneIcon?, menuItems?, menuLabel?})
 *       Draws the whole app bar and keeps it current: title + subtitle, [terminal] [files] [more].
 *       active: omit in SC-15 (the toggles follow the router); SC-16 passes 'terminal', SC-17 'files'.
 *       Session mode (SC-15 always; SC-16/17 below 840 dp, when they fill the main view):
 *         bullet + session title, "<project> . <computer>", and the three buttons. Terminal and Files are 32 dp
 *         toggles with aria-pressed and an accent tint while their view shows; pressing again returns to Chat.
 *         On compact widths (below 600 dp) Files moves into the more menu. At font scale >= 1.5 the title may take two lines and the
 *         subtitle is hidden (it lives in the more menu under Details).
 *       More menu, in order: [Newer claude version (warning tone, only on version drift),] [Files on compact widths,] Changes, Recent output,
 *         Approval history, Bookmarks, Details, Add folder..., [Move to current project,] Move to folder..., Session actions.... A small
 *         warning dot sits on the more button while the drift item is there, and while approvals are not watched (H-01: Details > Approvals
 *         says why; no icon in the bar). Add folder is disabled with its reason when
 *         the session is not live here; the two Move items are the session menu's own (same names, same rules).
 *       menuItems: optional function returning the screen's own more-menu items (SC-16 keeps Paste, Page up, Page down and the text
 *         size there, not in the key row). They come first, then a rule.
 *       Pane mode (SC-16/17 from 840 dp, in the support pane): a 40 dp header with `paneIcon` + `paneTitle`
 *         (the router already draws the close button) and, only when `menuItems` is given, one overflow button named `menuLabel` that opens only those
 *         items (the chat beside it has the session's more menu). The screen must not touch title, subtitle or actions.
 *       Answers the shell's bus events 'session:toggle-terminal' (Ctrl+`) and 'session:toggle-files' (Ctrl+Shift+E):
 *       from 840 dp the chat screen does, below 840 dp whichever screen is visible. The shell draws the drawer button.
 *   chat.toggleView(sessionId, view)  'terminal' | 'files': open it, or return to Chat when it already shows.
 *   chat.openTab(sessionId, view)     'chat' | 'terminal' | 'files': show exactly that view.
 *   chat.viewOf()                     'chat' | 'terminal' | 'files' from the router (support entry decides).
 * Complexity: O(1) DOM work per store, route or layout change.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const VIEWS = {
    terminal: { screen: 'SC-16', icon: 'terminal', label: 'Terminal', shortcut: 'Ctrl+`' },
    files: { screen: 'SC-17', icon: 'files', label: 'Files', shortcut: 'Ctrl+Shift+E' },
  };
  const SHORTCUT_VIEWS = ['terminal', 'files'];
  const VIEW_OF_SCREEN = { 'SC-16': 'terminal', 'SC-17': 'files' };
  const MORE_SCREENS = [
    { label: 'Changes', icon: 'git-compare', screen: 'SC-62' },
    { label: 'Recent output', icon: 'output', screen: 'SC-60' },
    { label: 'Approval history', icon: 'history', screen: 'SC-61' },
  ];
  const BULLET_PX = 8;
  const BAR_ICON_PX = 20;
  const LARGE_FONT_SCALE = 1.5;
  const MORE_LABEL = 'More';
  const DETAILS_LABEL = 'Details';
  const BOOKMARKS_LABEL = 'Bookmarks';
  const BOOKMARKS_SCREEN = 'SC-86';
  const DRIFT_TITLE = 'Newer claude version';
  const ADD_FOLDER_LABEL = 'Add folder\u2026';
  const ADD_FOLDER_SCREEN = 'SC-12';
  const MOVE_ACTIONS = ['moveHere', 'moveToFolder'];
  const TESTED_RANGE = '2.5.x'; // keep in step with TESTED_CLAUDE in system-03
  const TAP_TOP_HINT = 'Tap to go to the previous turn';
  const SESSION_ACTIONS_LABEL = 'Session actions\u2026';

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const byId = (list, id) => (Fam.store.get(list) || []).find((x) => x.id === id);
  const isWide = () => Fam.layout.get().width >= Fam.config.breakpoints.expanded;

  function viewOf() {
    const screen = Fam.router.activeSupport();
    return VIEW_OF_SCREEN[screen] || 'chat';
  }

  function openTab(sessionId, view) {
    if (view === 'chat') Fam.router.closeSupport();
    else if (VIEWS[view]) Fam.router.setSupport(VIEWS[view].screen, { sessionId });
  }

  function toggleView(sessionId, view) {
    Fam.router.toggleSupport(VIEWS[view].screen, { sessionId });
  }

  // ---- Title block -----------------------------------------------------------------------------------------------

  // Offline or stale data: the subtitle carries "Updated <age>" (SPEC 0.3).
  function stampOf(session) {
    const info = Fam.lib.system && Fam.lib.system.connectionInfo ? Fam.lib.system.connectionInfo(session.computerId) : null;
    return info && (info.stale || !info.writable) && info.updatedAt ? ' \u00b7 Updated ' + Fam.format.age(info.updatedAt) : '';
  }

  // H-14 (US-193): the git branch of the session's folder, only where the project is a repository and the branch is known.
  const branchOf = (session) => {
    const project = byId('projects', session.projectId);
    return project && project.git && project.branch ? project.branch : '';
  };
  const SUBTITLE_BRANCH_FROM_DP = 600;

  function subtitleOf(session, width) {
    const project = byId('projects', session.projectId);
    const computer = byId('computers', session.computerId);
    const place = project ? (project.alias || Fam.path.basename(project.path)) : Fam.path.basename(session.cwd || '');
    const extra = Fam.lib.sessions && Fam.lib.sessions.folders ? Fam.lib.sessions.folders.of(session.id).count : 0;
    return Fam.text.safe(place) + ' \u00b7 ' + Fam.text.safe(computer ? computer.name : 'Unknown computer') + stampOf(session) + (extra ? ' \u00b7 +' + Fam.format.count(extra, 'folder') : '')
      + (branchOf(session) && width >= SUBTITLE_BRANCH_FROM_DP ? ' \u00b7 ' + Fam.text.safe(branchOf(session)) : '');
  }

  function drawSessionTitle(ctx, titleEl, sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return;
    ctx.setTitle(Fam.text.safe(session.name || session.title));
    const bullet = Fam.ui.stateBullet(session, { folders: Fam.model.workspaceFolders(session.computerId), size: BULLET_PX });
    bullet.classList.add('chat05-bullet');
    titleEl.prepend(bullet, ' ');
    ctx.setSubtitle(subtitleOf(session, ctx.layout.get().width));
  }

  // Version drift (addendum O3, moved by owner feedback 2026-12-22): no icon in the bar. The first row of the more menu, "Newer claude version"
  // (warning tone), opens the same notice with Open Terminal; the more button carries a small dot while it applies.
  function driftOf(sessionId) {
    const session = sessionOf(sessionId);
    const computer = session && byId('computers', session.computerId);
    const system = Fam.lib.system;
    return computer && system && system.versionDrift && system.versionDrift(computer.claudeVersion) ? computer : null;
  }

  function openDriftNotice(sessionId, anchor) {
    const computer = driftOf(sessionId);
    if (!computer) return;
    Fam.ui.sheet({
      kind: 'popover', anchor, title: DRIFT_TITLE,
      body: h('p', { class: 'chat05-drift__text' }, 'claude ' + Fam.text.safe(computer.claudeVersion) + ' is newer than tested (\u2264 ' + TESTED_RANGE + '). Chat may miss details; Terminal always works.'),
      actions: [{ label: 'Open Terminal', variant: 'tonal', onClick: () => openTab(sessionId, 'terminal') }],
    });
  }

  function drawPaneTitle(ctx, titleEl, opts) {
    ctx.setTitle(opts.paneTitle || VIEWS[opts.active].label);
    titleEl.prepend(Fam.icon(opts.paneIcon || VIEWS[opts.active].icon, { size: 16 }), ' ');
    ctx.setSubtitle('');
  }

  // ---- Buttons ---------------------------------------------------------------------------------------------------

  function toggleButton(sessionId, view, open) {
    const spec = VIEWS[view];
    const button = Fam.ui.iconButton({
      icon: spec.icon, label: spec.label + ' (' + spec.shortcut + ')', toggled: open, size: BAR_ICON_PX,
      onClick: () => toggleView(sessionId, view),
    });
    button.classList.add('chat05-toggle');
    button.dataset.view = view;
    return button;
  }

  function detailRows(session) {
    const project = byId('projects', session.projectId);
    const computer = byId('computers', session.computerId);
    const state = Fam.model.iconOf(session, Fam.model.workspaceFolders(session.computerId));
    const folders = Fam.lib.sessions && Fam.lib.sessions.folders ? Fam.lib.sessions.folders.of(session.id) : null;
    const claude = computer && computer.claudeVersion ? 'claude ' + computer.claudeVersion + (driftOf(session.id) ? ' \u00b7 newer than tested (\u2264 ' + TESTED_RANGE + ')' : '') : null;
    return [
      ['Project', project ? (project.alias || Fam.path.basename(project.path)) : '\u2014'],
      ['Computer', computer ? computer.name : '\u2014'],
      folders && folders.count ? ['Folders', foldersNode(folders)] : ['Folder', session.cwd || '\u2014'],
      branchOf(session) ? ['Branch', branchOf(session)] : null,
      ['State', state.label],
      claude ? ['Version', claude] : null,
      ['Session id', session.sessionId || session.id],
    ].filter(Boolean);
  }

  // The working folder first, then each added folder marked "added" (read-only: they come from the transcript, SPEC SC-15 more menu).
  function foldersNode(folders) {
    return h('ul', { class: 'chat05-folders' }, folders.all.map((path, i) => h('li', null, Fam.text.safe(path), i === 0 ? null : h('span', { class: 'chat05-folders__tag' }, ' added'))));
  }

  // H-01: the "Approvals" row (watching, not watching with "Set up approvals", or not checked yet) sits after State.
  function approvalsRow(sessionId, onSetUp) {
    const approvals = Fam.lib.sessions && Fam.lib.sessions.approvals;
    return approvals ? approvals.detailRow(sessionId, { onSetUp }) : null;
  }

  function openDetails(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return;
    let handle = null;
    const rows = detailRows(session);
    const row = approvalsRow(sessionId, () => handle && handle.close());
    if (row) rows.splice(rows.findIndex(([term]) => term === 'State') + 1, 0, row);
    const list = h('dl', { class: 'chat05-details' }, rows.map(([term, value]) => [
      h('dt', null, term), h('dd', null, typeof value === 'string' ? Fam.text.safe(value) : value),
    ]));
    handle = Fam.ui.dialog({ title: DETAILS_LABEL, body: list, actions: [{ label: 'Close', variant: 'filled', autofocus: true }] });
  }

  // The session menu's own Move items (same labels, rules and reasons as the list's long-press menu; they hide when they do not apply).
  function moveItems(sessionId) {
    const actions = Fam.lib.sessions && Fam.lib.sessions.actions;
    const model = actions && actions.sessionMenuModel ? actions.sessionMenuModel(sessionId, { section: 'chat' }) : null;
    if (!model) return [];
    return model.groups.reduce((all, g) => all.concat(g), []).filter((item) => MOVE_ACTIONS.includes(item.id))
      .map((item) => ({ label: item.label, icon: item.icon, disabled: !item.enabled, hint: item.reason || undefined, onClick: () => { item.run(); } }));
  }

  // Add folder... (the CLI's /add-dir, for this session only): opens the folder picker in add mode at the session's folder.
  function addFolderItem(sessionId) {
    const folders = Fam.lib.sessions && Fam.lib.sessions.folders;
    const session = sessionOf(sessionId);
    if (!folders || !session) return [];
    const gate = folders.availability(sessionId);
    return [{
      label: ADD_FOLDER_LABEL, icon: 'new-folder', disabled: !gate.ok, hint: gate.reason || undefined,
      onClick: () => Fam.router.push(ADD_FOLDER_SCREEN, { mode: 'add', sessionId, computerId: session.computerId, path: session.cwd }),
    }];
  }

  function moreButton(sessionId, narrow, menuItems, noPill) {
    const more = Fam.ui.iconButton({ icon: 'kebab-vertical', label: MORE_LABEL, size: BAR_ICON_PX, onClick: () => openMoreMenu(sessionId, more, narrow, menuItems && menuItems(), noPill) });
    more.classList.add('chat05-toggle');
    more.dataset.view = 'more';
    const approvals = Fam.lib.sessions && Fam.lib.sessions.approvals;
    const unwatched = Boolean(approvals && approvals.warns(sessionId));
    if (driftOf(sessionId) || unwatched) more.dataset.attention = 'true';
    if (unwatched) more.setAttribute('aria-description', 'Approvals are not being watched on this computer. Open Details.');
    return more;
  }
  // Pane header (the chat is beside it and has its own more menu): one overflow that holds only the pane screen's own items.
  function paneMoreButton(menuItems, label) {
    const more = Fam.ui.iconButton({ icon: 'kebab-vertical', label, size: BAR_ICON_PX, onClick: () => Fam.ui.menu({ anchor: more, title: label, items: menuItems() }) });
    more.classList.add('chat05-toggle');
    more.dataset.view = 'more';
    return more;
  }

  // Exactly: [the open screen's own items, rule,] [Newer claude version,] [Files when the bar is narrow,] Changes, Recent output,
  // Approval history, Bookmarks, Details, Add folder..., [Move to current project,] Move to folder..., Session actions...
  // `own` are the open screen's own items (SC-16: Paste, Page up, Page down, text size); they come first, then a rule.
  function openMoreMenu(sessionId, anchor, narrow, own, noPill) {
    const sessions = Fam.lib.sessions && Fam.lib.sessions.actions;
    const items = own && own.length ? own.concat([{ separator: true }]) : [];
    if (driftOf(sessionId)) items.push({ label: DRIFT_TITLE, icon: 'warning', tone: 'warning', onClick: () => openDriftNotice(sessionId, anchor) }, { separator: true });
    if (narrow) items.push({ label: VIEWS.files.label, icon: VIEWS.files.icon, shortcut: VIEWS.files.shortcut, onClick: () => toggleView(sessionId, 'files') });
    const pill = noPill ? editPill(sessionId) : null;
    MORE_SCREENS.forEach((m) => items.push({ label: m.screen === 'SC-62' && pill ? m.label + ' ' + pill.text : m.label, icon: m.icon, onClick: () => Fam.router.setSupport(m.screen, { sessionId }) }));
    items.push({ label: BOOKMARKS_LABEL, icon: 'bookmark', onClick: () => Fam.ui.open(BOOKMARKS_SCREEN, { sessionId }) });
    items.push({ label: DETAILS_LABEL, icon: 'info', onClick: () => openDetails(sessionId) });
    items.push(...addFolderItem(sessionId), ...moveItems(sessionId));
    if (sessions) items.push({ label: SESSION_ACTIONS_LABEL, icon: 'kebab-vertical', onClick: () => sessions.openSessionMenu(sessionId, { anchor, section: 'chat' }) });
    Fam.ui.menu({ anchor, title: MORE_LABEL, items });
  }

  // Q-1 (DEC-155, US-155): from 600 dp a text pill "+357 −77" of the session's OWN edit lines (transcript, not git) opens Changes; below 600 dp the
  // Changes row of the more menu carries the counts. No edits, no pill.
  function editPill(sessionId) {
    const edits = Fam.lib.sessions && Fam.lib.sessions.sessionEdits;
    const counts = edits ? edits.of(sessionId) : null;
    if (!counts || !counts.files.length) return null;
    const text = edits.pill(counts);
    const button = h('button', { type: 'button', class: 'chat05-pill', title: Fam.format.count(counts.files.length, 'file') + ' edited: ' + counts.added + ' added, ' + counts.removed + ' removed', aria: { label: text.label }, on: { click: () => Fam.router.setSupport('SC-62', { sessionId }) } }, text.text);
    return { button, text: text.text };
  }

  function drawActions(host, sessionId, menuItems, inTerminal) {
    const focused = host.contains(document.activeElement) ? document.activeElement.dataset.view || 'more' : null;
    const view = viewOf();
    const layout = Fam.layout.get();
    const narrow = layout.sizeClass === 'compact';
    // The terminal's own bar keeps to three icons (C-041-T1): there the edit counts sit on the Changes row of the menu, as on a phone.
    const noPill = narrow || inTerminal;
    const more = moreButton(sessionId, narrow, menuItems, noPill);
    Fam.clear(host);
    const pill = noPill ? null : editPill(sessionId);
    if (pill) host.append(pill.button);
    host.append(toggleButton(sessionId, 'terminal', view === 'terminal'));
    if (!narrow) host.append(toggleButton(sessionId, 'files', view === 'files'));
    host.append(more);
    const again = focused && host.querySelector('[data-view="' + focused + '"]');
    if (again) again.focus();
  }

  // ---- Shortcuts -------------------------------------------------------------------------------------------------

  // The shell turns Ctrl+` and Ctrl+Shift+E into bus events while a session is open. From 840 dp the chat screen
  // answers them; below, the visible screen does, so one press never toggles twice.
  function bindShortcuts(ctx, sessionId, primary) {
    SHORTCUT_VIEWS.forEach((view) => {
      ctx.on('session:toggle-' + view, () => {
        if (!ctx.isVisible() || (isWide() && !primary)) return;
        toggleView(sessionId, view);
      });
    });
  }

  // ---- Header ----------------------------------------------------------------------------------------------------

  function sessionHeader(ctx, opts) {
    const sessionId = opts.sessionId;
    const primary = !opts.active;
    const titleEl = ctx.appbar.querySelector('.fam-appbar__title');
    ctx.appbar.classList.add('chat05-bar');
    if (primary) titleEl.title = TAP_TOP_HINT;
    const actionsEl = ctx.appbar.querySelector('.fam-appbar__actions');

    function draw() {
      const layout = Fam.layout.get();
      const pane = !primary && isWide();
      ctx.appbar.classList.toggle('chat05-bar--pane', pane);
      ctx.appbar.classList.toggle('chat05-bar--large-font', layout.fontScale >= LARGE_FONT_SCALE);
      if (pane) { drawPaneTitle(ctx, titleEl, opts); Fam.clear(actionsEl); if (opts.menuItems) actionsEl.append(paneMoreButton(opts.menuItems, opts.menuLabel || MORE_LABEL)); return; }
      drawSessionTitle(ctx, titleEl, sessionId);
      drawActions(actionsEl, sessionId, opts.menuItems, opts.active === 'terminal');
    }

    ctx.onLayout(draw);
    ctx.on('route:change', draw);
    ctx.subscribe('sessions', draw);
    ctx.subscribe('transcripts.' + sessionId, draw);
    ctx.subscribe('computers', draw);
    bindShortcuts(ctx, sessionId, primary);
  }

  Fam.lib.chat.viewOf = viewOf;
  Fam.lib.chat.openTab = openTab;
  Fam.lib.chat.toggleView = toggleView;
  Fam.lib.chat.sessionHeader = sessionHeader;
}(window.Fam = window.Fam || {}));
