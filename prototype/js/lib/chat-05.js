/*
 * chat-05: the session app bar shared by SC-15, SC-16 and SC-17 (owner b09-chat-screen). Call at RENDER time.
 * Redesign R1 addendum B: no tab or pill row. The view switch is two icon toggles in the app bar.
 *
 *   chat.sessionHeader(ctx, {sessionId, active?, paneTitle?, paneIcon?, menuItems?, menuLabel?})
 *       Draws the whole app bar and keeps it current: title + subtitle, the folder and git line, [terminal] [files] [more].
 *       Folder and git line (DEC-166, familiar-vscode header left group), under the title at every width: folder, "wtree", branch, the
 *       session's "+357 −77" (a button that opens Changes; plain text in the terminal view, US-041's icon budget) and the pull request
 *       with a glyph and a colour per status. It drops the pull request first, then "wtree", then the branch keeps its glyph only; the
 *       folder is cut and the diff always stays. At font scale >= 1.5 it is hidden like the subtitle: Details lists the facts and the
 *       Changes row carries the counts. There is no context figure in the bar: the composer's pie is the one place.
 *       active: omit in SC-15 (the toggles follow the router); SC-16 passes 'terminal', SC-17 'files'.
 *       Session mode (SC-15 always; SC-16/17 below 840 dp, when they fill the main view):
 *         status icon + session title, "<computer>", and the three buttons. Terminal and Files are 32 dp
 *         toggles with aria-pressed and an accent tint while their view shows; pressing again returns to Chat.
 *         On compact widths (below 600 dp) Files moves into the more menu. At font scale >= 1.5 the title may take two lines and the
 *         subtitle is hidden (it lives in the more menu under Details).
 *       More menu, in order: [Newer claude version (warning tone, only on version drift),] [Files on compact widths,] Changes, Recent output,
 *         Decisions, Bookmarks, Approval history, New session here, Details, Add folder..., [Move to current project,] Move to folder...,
 *         Session actions.... It stands for the header's right group of familiar-vscode (its task list and chat history are not built
 *         on the phone yet). A small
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
  const BAR_ICON_PX = 20;
  const TAG_ICON_PX = 12;
  // A glyph of its own for every pull request status, so colour is never the only sign.
  const PR_ICONS = Object.freeze({ open: 'git-pull-request', draft: 'go-to-editing-session', review: 'eye', approved: 'pass', changes: 'diff-modified', merged: 'check-all', closed: 'circle-slash' });
  const BRANCH_SHARE = 0.4; // the branch's cap (css): a name cut at its cap is not a squeeze
  const OVERFLOW_TOLERANCE_PX = 0.5; // subpixel rounding of the boxes
  const NARROW_STEPS = ['nopr', 'nowt', 'glyph'];
  const HEAD_LABEL = 'Folder and git';
  const NEW_SESSION_LABEL = 'New session here';
  const NEW_SESSION_SCREEN = 'SC-14';
  const DECISIONS_LABEL = 'Decisions';
  const DECISIONS_SCREEN = 'SC-102';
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

  const headerGit = (session) => Fam.model.headerGitOf(session, byId('projects', session.projectId));

  function subtitleOf(session) {
    const computer = byId('computers', session.computerId);
    const extra = Fam.lib.sessions && Fam.lib.sessions.folders ? Fam.lib.sessions.folders.of(session.id).count : 0;
    return Fam.text.safe(computer ? computer.name : 'Unknown computer') + stampOf(session) + (extra ? ' \u00b7 +' + Fam.format.count(extra, 'folder') : '');
  }

  function drawSessionTitle(ctx, titleEl, sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return;
    ctx.setTitle(Fam.text.safe(session.name || session.title));
    const bullet = Fam.ui.stateBullet(session);
    bullet.classList.add('chat05-bullet');
    titleEl.prepend(bullet, ' ');
    ctx.setSubtitle(subtitleOf(session));
  }

  // ---- Folder and git line ---------------------------------------------------------------------------------------

  // The session's own edit lines (transcript, not git): {counts, text, label}, or null without edits.
  function editCounts(sessionId) {
    const edits = Fam.lib.sessions && Fam.lib.sessions.sessionEdits;
    const counts = edits ? edits.of(sessionId) : null;
    return counts && counts.files.length ? Object.assign({ counts }, edits.pill(counts)) : null;
  }

  // One tag: a coloured glyph and a short text; `name` is what a screen reader hears and a pointer sees as the tooltip.
  function tag(kind, icon, text, name, dataset) {
    return h('li', { class: 'chat05-tag chat05-tag--' + kind, title: name, dataset }, Fam.icon(icon, { size: TAG_ICON_PX }),
      h('span', { class: 'chat05-tag__text', 'aria-hidden': 'true' }, text), h('span', { class: 'fam-sr-only' }, name));
  }

  // The diff of the line. Where it opens Changes it is a button (48 dp hit by extension); else text with the same words.
  function diffTag(sessionId, opens) {
    const diff = editCounts(sessionId);
    if (!diff) return null;
    const title = Fam.format.count(diff.counts.files.length, 'file') + ' edited: ' + diff.counts.added + ' added, ' + diff.counts.removed + ' removed';
    const body = opens
      ? h('button', { type: 'button', class: 'chat05-pill', dataset: { view: 'diff' }, aria: { label: diff.label }, on: { click: () => Fam.router.setSupport('SC-62', { sessionId }) } }, diff.text)
      : [h('span', { class: 'chat05-pill', 'aria-hidden': 'true' }, diff.text), h('span', { class: 'fam-sr-only' }, title)];
    return h('li', { class: 'chat05-tag chat05-tag--diff', title }, body);
  }

  function headTags(session, opens) {
    const git = headerGit(session);
    const safe = Fam.text.safe;
    return [
      git.folder ? tag('dir', 'folder', safe(git.folder), 'Folder ' + safe(git.folderPath)) : null,
      git.tree ? tag('tree', 'list-tree', 'wtree', 'Git worktree ' + safe(git.tree)) : null,
      git.branch ? tag('branch', 'git-branch', safe(git.branch), 'Branch ' + safe(git.branch)) : null,
      diffTag(session.id, opens),
      git.pr ? tag('pr', PR_ICONS[git.pr.status], '#' + git.pr.number, 'Pull request #' + git.pr.number + ', ' + git.pr.word, { state: git.pr.status }) : null,
    ].filter(Boolean);
  }

  // The narrow line, by what fits and not by a fixed width: while the folder or the branch would be cut, the pull request goes first,
  // then the worktree; if the row still runs over, the branch keeps its glyph. O(1) layout reads.
  function layoutHead(line) {
    NARROW_STEPS.forEach((step) => delete line.dataset[step]);
    if (!line.clientWidth) return; // not shown yet: the resize observer calls again
    const cut = (node) => Boolean(node) && node.scrollWidth > node.clientWidth;
    const dir = line.querySelector('.chat05-tag--dir .chat05-tag__text');
    const branch = line.querySelector('.chat05-tag--branch');
    // The last tag's own box, not scrollWidth: the diff button's hit area reaches past its tag and is not overflow.
    const over = () => {
      const last = Array.from(line.children).reverse().find((item) => item.offsetWidth > 0);
      return Boolean(last) && last.getBoundingClientRect().right > line.getBoundingClientRect().right + OVERFLOW_TOLERANCE_PX;
    };
    const squeezedBranch = () => Boolean(branch) && cut(branch.querySelector('.chat05-tag__text')) && branch.offsetWidth < line.clientWidth * BRANCH_SHARE - 1;
    const squeezed = () => cut(dir) || squeezedBranch() || over();
    [['nopr', squeezed], ['nowt', squeezed], ['glyph', over]].forEach(([step, needed]) => { if (needed()) line.dataset[step] = ''; });
  }

  function drawHead(line, sessionId, opens) {
    const session = sessionOf(sessionId);
    const focused = line.contains(document.activeElement);
    Fam.clear(line);
    if (!session) return;
    line.append(...headTags(session, opens));
    layoutHead(line);
    const again = focused && line.querySelector('button');
    if (again) again.focus();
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
    const git = headerGit(session);
    const project = byId('projects', session.projectId);
    const computer = byId('computers', session.computerId);
    const state = Fam.model.STATES[Fam.model.stateOf(session)];
    const folders = Fam.lib.sessions && Fam.lib.sessions.folders ? Fam.lib.sessions.folders.of(session.id) : null;
    const claude = computer && computer.claudeVersion ? 'claude ' + computer.claudeVersion + (driftOf(session.id) ? ' \u00b7 newer than tested (\u2264 ' + TESTED_RANGE + ')' : '') : null;
    return [
      ['Project', project ? (project.alias || Fam.path.basename(project.path)) : '\u2014'],
      ['Computer', computer ? computer.name : '\u2014'],
      folders && folders.count ? ['Folders', foldersNode(folders)] : ['Folder', session.cwd || '\u2014'],
      git.tree ? ['Worktree', git.tree] : null,
      git.branch ? ['Branch', git.branch] : null,
      git.pr ? ['Pull request', '#' + git.pr.number + ' \u00b7 ' + git.pr.word] : null,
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

  function moreButton(sessionId, narrow, menuItems, noLine) {
    const more = Fam.ui.iconButton({ icon: 'kebab-vertical', label: MORE_LABEL, size: BAR_ICON_PX, onClick: () => openMoreMenu(sessionId, more, narrow, menuItems && menuItems(), noLine) });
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

  // New session in the folder of this one (the familiar-vscode "new chat" button).
  function newSessionItem(sessionId) {
    const session = sessionOf(sessionId);
    if (!session || !byId('projects', session.projectId)) return [];
    return [{ label: NEW_SESSION_LABEL, icon: 'add', onClick: () => Fam.router.go(Fam.router.link(NEW_SESSION_SCREEN, { projectId: session.projectId })) }];
  }

  // Exactly: [the open screen's own items, rule,] [Newer claude version,] [Files when the bar is narrow,] Changes, Recent output,
  // Decisions, Bookmarks, Approval history, New session here, Details, Add folder..., [Move to current project,] Move to folder...,
  // Session actions... `own` are the open screen's own items (SC-16: Paste, Page up, Page down, text size); they come first, then a rule.
  // `noLine` (large font, the folder and git line is hidden): the Changes row carries the edit counts.
  function openMoreMenu(sessionId, anchor, narrow, own, noLine) {
    const sessions = Fam.lib.sessions && Fam.lib.sessions.actions;
    const items = own && own.length ? own.concat([{ separator: true }]) : [];
    if (driftOf(sessionId)) items.push({ label: DRIFT_TITLE, icon: 'warning', tone: 'warning', onClick: () => openDriftNotice(sessionId, anchor) }, { separator: true });
    if (narrow) items.push({ label: VIEWS.files.label, icon: VIEWS.files.icon, shortcut: VIEWS.files.shortcut, onClick: () => toggleView(sessionId, 'files') });
    const diff = noLine ? editCounts(sessionId) : null;
    const support = (screen) => () => Fam.router.setSupport(screen, { sessionId });
    items.push(
      { label: diff ? 'Changes ' + diff.text : 'Changes', icon: 'git-compare', onClick: support('SC-62') },
      { label: 'Recent output', icon: 'output', onClick: support('SC-60') },
      { label: DECISIONS_LABEL, icon: 'checklist', onClick: () => Fam.ui.open(DECISIONS_SCREEN, { sessionId, anchor }) },
      { label: BOOKMARKS_LABEL, icon: 'bookmark', onClick: () => Fam.ui.open(BOOKMARKS_SCREEN, { sessionId }) },
      { label: 'Approval history', icon: 'history', onClick: support('SC-61') },
      ...newSessionItem(sessionId),
      { label: DETAILS_LABEL, icon: 'info', onClick: () => openDetails(sessionId) },
      ...addFolderItem(sessionId), ...moveItems(sessionId),
    );
    if (sessions) items.push({ label: SESSION_ACTIONS_LABEL, icon: 'kebab-vertical', onClick: () => sessions.openSessionMenu(sessionId, { anchor, section: 'chat' }) });
    Fam.ui.menu({ anchor, title: MORE_LABEL, items });
  }

  function drawActions(host, sessionId, menuItems) {
    const focused = host.contains(document.activeElement) ? document.activeElement.dataset.view || 'more' : null;
    const view = viewOf();
    const layout = Fam.layout.get();
    const narrow = layout.sizeClass === 'compact';
    const more = moreButton(sessionId, narrow, menuItems, layout.fontScale >= LARGE_FONT_SCALE);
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
    const line = h('ul', { class: 'chat05-head', aria: { label: HEAD_LABEL } });
    titleEl.parentElement.append(line);
    const resize = new ResizeObserver(() => layoutHead(line));
    resize.observe(line);
    ctx.onDispose(() => resize.disconnect());

    function draw() {
      const layout = Fam.layout.get();
      const pane = !primary && isWide();
      ctx.appbar.classList.toggle('chat05-bar--pane', pane);
      ctx.appbar.classList.toggle('chat05-bar--large-font', layout.fontScale >= LARGE_FONT_SCALE);
      line.hidden = pane;
      if (pane) { drawPaneTitle(ctx, titleEl, opts); Fam.clear(actionsEl); if (opts.menuItems) actionsEl.append(paneMoreButton(opts.menuItems, opts.menuLabel || MORE_LABEL)); return; }
      drawSessionTitle(ctx, titleEl, sessionId);
      drawHead(line, sessionId, opts.active !== 'terminal');
      drawActions(actionsEl, sessionId, opts.menuItems);
    }

    ctx.onLayout(draw);
    ctx.on('route:change', draw);
    ctx.subscribe('sessions', draw);
    ctx.subscribe('transcripts.' + sessionId, draw);
    ctx.subscribe('computers', draw);
    ctx.subscribe('projects', draw);
    bindShortcuts(ctx, sessionId, primary);
  }

  Fam.lib.chat.viewOf = viewOf;
  Fam.lib.chat.layoutHead = layoutHead;
  Fam.lib.chat.openTab = openTab;
  Fam.lib.chat.toggleView = toggleView;
  Fam.lib.chat.sessionHeader = sessionHeader;
}(window.Fam = window.Fam || {}));
