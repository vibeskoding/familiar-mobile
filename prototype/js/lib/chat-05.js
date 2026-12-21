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
 *       More menu, in order: [Files on compact widths,] Changes, Recent output, Approval history, Details, Session actions...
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
  const DRIFT_TITLE = 'Newer claude version';
  const DRIFT_ICON_PX = 16;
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

  function subtitleOf(session) {
    const project = byId('projects', session.projectId);
    const computer = byId('computers', session.computerId);
    const place = project ? (project.alias || Fam.path.basename(project.path)) : Fam.path.basename(session.cwd || '');
    return Fam.text.safe(place) + ' \u00b7 ' + Fam.text.safe(computer ? computer.name : 'Unknown computer') + stampOf(session);
  }

  function drawSessionTitle(ctx, titleEl, sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return;
    ctx.setTitle(Fam.text.safe(session.name || session.title));
    const bullet = Fam.ui.stateBullet(session, { folders: Fam.model.workspaceFolders(session.computerId), size: BULLET_PX });
    bullet.classList.add('chat05-bullet');
    titleEl.prepend(bullet, ' ');
    ctx.setSubtitle(subtitleOf(session));
  }

  // Version drift (addendum O3): a 16 px warning icon right after the title; a tap opens a small popover. No banner.
  function drawDrift(ctx, titleEl, sessionId) {
    const textEl = titleEl.parentElement;
    const old = textEl.querySelector('.chat05-drift');
    if (old) old.remove();
    const session = sessionOf(sessionId);
    const computer = session && byId('computers', session.computerId);
    const system = Fam.lib.system;
    if (!computer || !system || !system.versionDrift || !system.versionDrift(computer.claudeVersion)) return;
    const button = h('button', { type: 'button', class: 'chat05-drift', title: DRIFT_TITLE, aria: { label: DRIFT_TITLE } }, Fam.icon('warning', { size: DRIFT_ICON_PX }));
    button.addEventListener('click', (e) => {
      e.stopPropagation();
      Fam.ui.sheet({
        kind: 'popover', anchor: button, title: DRIFT_TITLE,
        body: h('p', { class: 'chat05-drift__text' }, 'claude ' + Fam.text.safe(computer.claudeVersion) + ' is newer than tested (\u2264 ' + TESTED_RANGE + '). Chat may miss details; Terminal always works.'),
        actions: [{ label: 'Open Terminal', variant: 'tonal', onClick: () => openTab(sessionId, 'terminal') }],
      });
    });
    titleEl.after(button);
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
    return [
      ['Project', project ? (project.alias || Fam.path.basename(project.path)) : '\u2014'],
      ['Computer', computer ? computer.name : '\u2014'],
      ['Folder', session.cwd || '\u2014'],
      ['State', state.label],
      ['Session id', session.sessionId || session.id],
    ];
  }

  function openDetails(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return;
    const list = h('dl', { class: 'chat05-details' }, detailRows(session).map(([term, value]) => [
      h('dt', null, term), h('dd', null, Fam.text.safe(String(value))),
    ]));
    Fam.ui.dialog({ title: DETAILS_LABEL, body: list, actions: [{ label: 'Close', variant: 'filled', autofocus: true }] });
  }

  // Exactly: [Files when the bar is narrow,] Changes, Recent output, Approval history, Details, Session actions...
  // `own` are the open screen's own items (SC-16: Paste, Page up, Page down, text size); they come first, then a rule.
  function openMoreMenu(sessionId, anchor, narrow, own) {
    const sessions = Fam.lib.sessions && Fam.lib.sessions.actions;
    const items = own && own.length ? own.concat([{ separator: true }]) : [];
    if (narrow) items.push({ label: VIEWS.files.label, icon: VIEWS.files.icon, shortcut: VIEWS.files.shortcut, onClick: () => toggleView(sessionId, 'files') });
    MORE_SCREENS.forEach((m) => items.push({ label: m.label, icon: m.icon, onClick: () => Fam.router.setSupport(m.screen, { sessionId }) }));
    items.push({ label: DETAILS_LABEL, icon: 'info', onClick: () => openDetails(sessionId) });
    if (sessions) items.push({ label: SESSION_ACTIONS_LABEL, icon: 'kebab-vertical', onClick: () => sessions.openSessionMenu(sessionId, { anchor, section: 'chat' }) });
    Fam.ui.menu({ anchor, title: MORE_LABEL, items });
  }

  function moreButton(sessionId, narrow, menuItems) {
    const more = Fam.ui.iconButton({ icon: 'kebab-vertical', label: MORE_LABEL, size: BAR_ICON_PX, onClick: () => openMoreMenu(sessionId, more, narrow, menuItems && menuItems()) });
    more.classList.add('chat05-toggle');
    more.dataset.view = 'more';
    return more;
  }

  // Pane header (the chat is beside it and has its own more menu): one overflow that holds only the pane screen's own items.
  function paneMoreButton(menuItems, label) {
    const more = Fam.ui.iconButton({ icon: 'kebab-vertical', label, size: BAR_ICON_PX, onClick: () => Fam.ui.menu({ anchor: more, title: label, items: menuItems() }) });
    more.classList.add('chat05-toggle');
    more.dataset.view = 'more';
    return more;
  }

  function drawActions(host, sessionId, menuItems) {
    const focused = host.contains(document.activeElement) ? document.activeElement.dataset.view || 'more' : null;
    const view = viewOf();
    const layout = Fam.layout.get();
    const narrow = layout.sizeClass === 'compact';
    const more = moreButton(sessionId, narrow, menuItems);
    Fam.clear(host);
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
      if (pane) { drawPaneTitle(ctx, titleEl, opts); Fam.clear(actionsEl); if (opts.menuItems) actionsEl.append(paneMoreButton(opts.menuItems, opts.menuLabel || MORE_LABEL)); const stale = titleEl.parentElement.querySelector('.chat05-drift'); if (stale) stale.remove(); return; }
      drawSessionTitle(ctx, titleEl, sessionId);
      drawDrift(ctx, titleEl, sessionId);
      drawActions(actionsEl, sessionId, opts.menuItems);
    }

    ctx.onLayout(draw);
    ctx.on('route:change', draw);
    ctx.subscribe('sessions', draw);
    ctx.subscribe('computers', draw);
    bindShortcuts(ctx, sessionId, primary);
  }

  Fam.lib.chat.viewOf = viewOf;
  Fam.lib.chat.openTab = openTab;
  Fam.lib.chat.toggleView = toggleView;
  Fam.lib.chat.sessionHeader = sessionHeader;
}(window.Fam = window.Fam || {}));
