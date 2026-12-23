(function (Fam) {
  'use strict';
  /*
   * sessions-03: session menu action layer (owner b02-sess-actions). Namespace: Fam.lib.sessions.actions (LIB-CLAIMS.md).
   * Call everything at render or click time, never at load time. Every `id` is the short session id ('s01'); the full
   * uuid is `session.sessionId` (display and Copy only). A mutation returns {ok:true, ...} or {ok:false, reason}; a
   * refusal never throws. Availability rules mirror familiar-vscode package.json `view/item/context` (see RULES).
   *
   * ---- UI entry points (what screens call) --------------------------------------------------------------
   * openSessionMenu(sessionOrId, {anchor?, section?})  Opens the compact anchored menu (Fam.ui.menu; SC-19 content). section: 'inbox' | 'background' | 'archived' |
   *                                                    'search' | 'project' | 'chat' ('chat' omits Open; 'inbox' and 'chat'
   *                                                    show the plain state bullet). Returns the ui.open handle or null.
   * openBatchMenu(ids, {anchor?, onDone?})             Menu for a multi-selection (Stop, Kill, Archive, Unarchive, Remove,
   *                                                    Move to current project, Move to folder, Delete). onDone(result)
   *                                                    runs after the batch (clear the selection there).
   * openFolderMenu({computerId, path, label, sessions, anchor, extraItems?})   Hand-off to SC-59 (folder scope).
   * renameAlias(path, {computerId})                    Hand-off to SC-54, alias mode.
   * copyText(text, {sensitive?, label?})               Clipboard + snackbar "Copied"; sensitive text is cleared after 60 s.
   *                                                    The simulated clipboard is store `ui.clipboard` {text, sensitive, at}.
   *
   * ---- Menu model and engine (SC-19, SC-59, chat overflow) -----------------------------------------------
   * sessionMenuModel(sessionOrId, {section?}) -> {session, header:{title, stateWord, subtitle, folders}, groups:[[item]]}
   *     item = {id, label, icon, enabled, reason, danger, run()}; run() -> Promise<result>. Hidden items are absent; Remove
   *     and Move are present but disabled with `reason`. Offline: everything that needs the computer is disabled.
   * availability(session, env) pure -> {[actionId]: {visible, enabled, reason, code}}
   *     env = {section, computer, offline, folders, archived}; envOf(session, section) builds it from the store.
   * runAction(actionId, id, {section?}) -> Promise<result>  one session; confirms and hand-offs included.
   * runBatch(actionId, ids, {section?}) -> Promise<{ok, done:[id], skipped:[{id, reason, code}], text, cancelled?}>
   *     text is the snackbar copy, e.g. "Archived 3 sessions · skipped 1 that is working".
   * ACTION: stable action ids (open attach logs moveHere moveToFolder addDirectory manageDirectory compact rename moveToGroup ungroup archive
   *     unarchive stop kill restart end remove delete copyTitle copyFolder copyId). Labels are those of familiar-vscode's session menu.
   *     A deleted or removed session loses its held messages.
   *
   * ---- Mutations (store only, no UI) ---------------------------------------------------------------------
   * archive(id) unarchive(id)       store.archived[id] is the truth, session.archivedAt mirrors it; unarchive marks
   *                                 store.unarchivedAt[id] so age-based archiving does not repeat.
   * stop(id) kill(id) restart(id)   background process control. restart sets session.version to the computer's.
   * endSession(id)                  same effect as stop, guarded by the End session rule.
   * validateName(name) -> {ok, name, removed} | {ok:false, reason}   trim, control and bidi removed; empty refused; no length limit, no leading-"-" rule.
   * renameSession(id, name)         -> {ok, name, removed}
   * setGroup(id, groupId|null)      custom grouping (session.groupId).
   * createGroup(name) renameGroup(id, name) deleteGroup(id) -> {ok, name, ungroupedCount, snapshot}
   * restoreGroup(snapshot) moveGroup(id, delta)   delta -1 up, +1 down.
   * moveSession(id, targetPath, {keepPreviousAccess?})  cwd and projectId change (keepPreviousAccess adds the old folder to session.extraFolders), same id; a running session is stopped first (SC-20 calls it).
   * removeFromBackground(id) restoreRemoval(id) restoreAllRemovals() pendingRemovals() -> [id]
   *                                 60 s deferred removal with a persistent snackbar (Restore, countdown).
   * touch(id)                       "the session was used": cancels a pending removal (open, rename, move, restart, delete).
   * quickActions(sessionOrId, {section?}) -> [item]   Stop, Kill, Delete only, in that order (swipe reveal, hover).
   * deleteHold(id) -> ''|'open in Visual Studio Code'|...   deleteStopsFirst(id) -> bool (running job: SC-56 stops it first)
   * deleteRefusal(id) -> string     '' or the SC-56 refusal sentence ("Stop it first. "x" is running in the background.").
   * deletionPlan(id) / planOf(session) -> [{label, path}]  items SC-56 and SC-57 list; trashFolder() -> '~/.claude/trash/familiar-<UTC stamp>/'
   * deletePermanently(id) -> {ok, trashId}   after SC-56 confirmed: session moves to store `trash[]`
   *                                 entry {id, sessionId, title, computerId, folder, deletedAt, items, manifest, trashFolder, session}.
   * restoreFromTrash(trashId) -> {ok, sessionId, items}   SC-57: session back as it was (no process); entry removed.
   *
   * ---- Hand-offs (screens owned by others; params are strings except `anchor`) --------------------------
   * SC-54 {mode:'session'|'group-new'|'group-rename'|'alias', sessionId?, groupId?, path?, computerId?}
   * SC-78 {sessionId}   SC-58 {mode:'kill'|'end'|'kill-all', sessionIds:'a,b'} (closes true on confirm)
   * SC-12 push {mode:'move', computerId, sessionIds:'a,b'}   SC-20 {sessionIds:'a,b', targetPath, computerId}
   * SC-56 {sessionIds:'a,b'}   SC-55 (no params: pending removals list)   router: SC-15 (open), SC-16 (Open in Terminal), SC-60 (recent output)
   * SC-12 push {mode:'add', sessionId, computerId, path}   SC-106 {sessionId}
   */
  const S = (Fam.lib.sessions = Fam.lib.sessions || {});
  const A = {};

  const CLOCK_OWNER = 'sessions-actions';
  const CLIPBOARD_CLEAR_MS = 60000;
  const MS_PER_SECOND = 1000;
  const REMOVAL_TITLE_MAX_CHARS = 18;
  const NBSP = '\u00a0';
  const FAKE_PID_BASE = 40000;
  const FAKE_PID_RANGE = 20000;
  const CLAUDE_HOME = '~/.claude';
  const MAX_ACTIONS_PER_BATCH_PLAN = 1000;
  // eslint-disable-next-line no-control-regex
  const HIDDEN_CHARS = /[\u0000-\u001F\u007F-\u009F\u061C\u200B-\u200F\u202A-\u202E\u2060-\u2064\u2066-\u2069\uFEFF]/g;

  const ACTION = Object.freeze({
    OPEN: 'open', ATTACH: 'attach', LOGS: 'logs', MOVE_HERE: 'moveHere', MOVE_TO_FOLDER: 'moveToFolder',
    RENAME: 'rename', MOVE_TO_GROUP: 'moveToGroup', UNGROUP: 'ungroup', ARCHIVE: 'archive', UNARCHIVE: 'unarchive',
    STOP: 'stop', KILL: 'kill', RESTART: 'restart', END: 'end', REMOVE: 'remove', DELETE: 'delete',
    COPY_TITLE: 'copyTitle', COPY_FOLDER: 'copyFolder', COPY_ID: 'copyId', DETAILS: 'details',
    ADD_DIR: 'addDirectory', MANAGE_DIR: 'manageDirectory', COMPACT: 'compact',
  });
  // Menu order and dividers: the items of familiar-vscode's session menu in its order, then the phone's own, copy, and the
  // destructive items in danger colour last (ui.menu moves them there). One flat list, no submenu.
  const MENU_GROUPS = Object.freeze([
    [ACTION.OPEN, ACTION.ATTACH, ACTION.RENAME, ACTION.MOVE_HERE, ACTION.MOVE_TO_FOLDER, ACTION.ADD_DIR, ACTION.MANAGE_DIR, ACTION.COMPACT, ACTION.RESTART, ACTION.REMOVE],
    [ACTION.LOGS, ACTION.MOVE_TO_GROUP, ACTION.UNGROUP, ACTION.ARCHIVE, ACTION.UNARCHIVE, ACTION.STOP],
    [ACTION.COPY_TITLE, ACTION.COPY_ID, ACTION.COPY_FOLDER, ACTION.DETAILS],
    [ACTION.KILL, ACTION.END, ACTION.DELETE],
  ]);
  const BATCH_MENU = Object.freeze([ACTION.STOP, ACTION.KILL, ACTION.ARCHIVE, ACTION.UNARCHIVE, ACTION.REMOVE, ACTION.MOVE_HERE, ACTION.MOVE_TO_FOLDER, ACTION.DELETE]);
  const BATCHABLE = new Set(BATCH_MENU);
  // Batch only: a working session is skipped (parity: Stop All and Move All skip working sessions).
  const SKIPS_WORKING_IN_BATCH = new Set([ACTION.STOP, ACTION.MOVE_HERE, ACTION.MOVE_TO_FOLDER]);
  const SAME_COMPUTER_ONLY = new Set([ACTION.MOVE_HERE, ACTION.MOVE_TO_FOLDER]);

  const CODE = Object.freeze({ OFFLINE: 'offline', WORKING: 'working', WORKTREE: 'worktree', PANEL: 'panel', ATTACHED: 'attached', OTHER_COMPUTER: 'other-computer', NOT_APPLICABLE: 'not-applicable' });
  const MSG = Object.freeze({
    gone: 'This session is no longer available',
    notApplicable: 'Not available for this session',
    notForSeveral: 'Not available for several sessions',
    unknownAction: 'Unknown action',
    working: 'It is working. Move it when it is idle.',
    removeWorking: 'Stop it first',
    worktree: 'It has its own worktree; remove it from the computer',
    panel: 'Open in Visual Studio Code. Close it there first.',
    attached: 'Attached in a terminal on the computer. Close it there first.',
    otherComputer: 'On another computer',
    nameEmpty: 'Enter a name',
    groupExists: 'A group with this name already exists',
    groupGone: 'This group no longer exists',
    cannotMove: 'It cannot move further',
    removalCancelled: 'Removal cancelled: you used this session',
    manifestUnreadable: 'Manifest unreadable',
    restoreConflict: 'A session with this id exists again. Remove the newer one first.',
  });
  // How a skipped session is described in a batch result: "skipped 1 that is working".
  const SKIP_PHRASE = Object.freeze({
    [CODE.WORKING]: (n) => 'that ' + (n === 1 ? 'is' : 'are') + ' working',
    [CODE.OFFLINE]: () => 'on a computer that is not connected',
    [CODE.OTHER_COMPUTER]: () => 'on another computer',
    other: (n) => 'that ' + (n === 1 ? 'does' : 'do') + ' not apply',
  });

  // ---- Store access (O(n) lookups over the session list: tens of rows) -----------------------------------
  const read = (path) => Fam.store.get(path);
  const now = () => Fam.clock.now();
  const allSessions = () => read('sessions') || [];
  const find = (id) => allSessions().find((s) => s.id === id);
  const resolve = (target) => (target && typeof target === 'object' ? find(target.id) || target : find(target));
  const computerOf = (s) => S.computerOf(s);
  const projectOf = (s) => S.projectOf(s);
  const fail = (reason, code) => ({ ok: false, reason, code });
  const safeTitle = (s) => Fam.text.safe(S.labelOf(s));
  const changed = (id) => Fam.bus.emit('sessions:session:changed', { sessionId: id });
  const without = (map, key) => Object.keys(map || {}).filter((k) => k !== key).reduce((acc, k) => Object.assign(acc, { [k]: map[k] }), {});
  const fakePid = () => FAKE_PID_BASE + (Math.floor(now() / Fam.MS.minute) % FAKE_PID_RANGE);

  function isArchivedNow(s) {
    return S.isArchived(s, read('store'), read('settings.archiveAfterDays'), now());
  }
  S.isArchivedNow = isArchivedNow;

  // ---- Availability: state-dependent rules (package.json menus `when`, ported) --------------------------
  function factsOf(s, env) {
    const archived = Boolean(env.archived);
    const panel = !archived && Boolean(s.inPanel || s.inOtherWindow);
    const bg = !archived && !panel && s.kind === 'background';
    return {
      archived, panel, bg,
      saved: !archived && !panel && !bg,
      running: bg && S.isRunningJob(s),
      live: !panel && s.kind === 'background' && S.isRunningJob(s),
      working: Fam.model.stateOf(s) === 'working',
      process: Fam.model.hasProcess(s),
      attached: Boolean(s.attachedElsewhere),
      worktree: Boolean(s.worktree),
      offline: Boolean(env.offline && env.computer),
      relation: Fam.model.relationOf(s, env.folders || []),
      grouped: Boolean(s.groupId),
      chat: env.section === 'chat',
      batch: Boolean(env.batch),
      job: !panel && s.kind === 'background',
    };
  }

  const moveBlock = (f) => heldElsewhere(f) || (f.working ? { code: CODE.WORKING, reason: MSG.working } : null);

  const canMove = (f) => f.bg || f.saved || f.panel || f.archived;
  const isListed = (f) => f.bg || f.saved || f.panel;
  // Another client holds the conversation: nothing may be written into it from here.
  const heldElsewhere = (f) => (f.panel ? { code: CODE.PANEL, reason: MSG.panel } : (f.attached ? { code: CODE.ATTACHED, reason: MSG.attached } : null));
  function addBlock(f) {
    const held = heldElsewhere(f);
    if (held) return { code: held.code, reason: S.folders.REASON.readonly };
    return f.process ? null : { code: CODE.NOT_APPLICABLE, reason: S.folders.REASON.notLive };
  }
  const inList = (f) => f.bg && !f.archived;

  // show: visible when true. block: null or {code, reason} (disabled). local: works without the computer.
  const RULES = Object.freeze({
    [ACTION.OPEN]: { label: 'Open', icon: 'go-to-file', local: true, show: (f) => !f.chat && !f.archived },
    [ACTION.ATTACH]: { label: 'Open in Terminal', icon: 'terminal', show: (f) => f.bg || f.saved },
    [ACTION.LOGS]: { label: 'Show recent output', icon: 'output', local: true, show: (f) => f.bg },
    [ACTION.MOVE_HERE]: { label: 'Move to current project', icon: 'move', show: (f) => canMove(f) && !f.archived && f.relation !== 'inside', block: moveBlock },
    [ACTION.MOVE_TO_FOLDER]: { label: 'Change directory…', icon: 'move', show: canMove, block: moveBlock },
    [ACTION.ADD_DIR]: { label: 'Add directory…', icon: 'new-folder', show: isListed, block: addBlock },
    [ACTION.MANAGE_DIR]: { label: 'Manage directory…', icon: 'folder-opened', local: true, show: isListed },
    // While a turn runs or a card waits it is held and runs when the turn ends (turns.requestCompact).
    [ACTION.COMPACT]: { label: 'Compact conversation', icon: 'fold', show: isListed, block: heldElsewhere },
    [ACTION.RENAME]: { label: 'Rename session…', icon: 'rename', show: (f) => f.bg || f.saved || f.panel || f.archived },
    [ACTION.MOVE_TO_GROUP]: { label: 'Move to group…', icon: 'list-tree', local: true, show: inList },
    [ACTION.UNGROUP]: { label: 'Remove from group', icon: 'remove', local: true, show: (f) => inList(f) && f.grouped },
    [ACTION.ARCHIVE]: { label: 'Archive', icon: 'archive', local: true, show: inList },
    [ACTION.UNARCHIVE]: { label: 'Unarchive', icon: 'inbox', local: true, show: (f) => f.archived },
    [ACTION.STOP]: { label: 'Stop', icon: 'debug-stop', show: (f) => f.live },
    [ACTION.KILL]: { label: 'Kill…', icon: 'circle-slash', danger: true, show: (f) => f.live },
    [ACTION.RESTART]: { label: 'Restart', icon: 'debug-restart', show: (f) => f.running },
    [ACTION.END]: { label: 'End session…', icon: 'stop-circle', danger: true, show: (f) => f.running },
    [ACTION.REMOVE]: {
      label: 'Dismiss background…', icon: 'close', show: (f) => inList(f) || (f.batch && f.archived && f.job),
      block: (f) => (f.working ? { code: CODE.WORKING, reason: MSG.removeWorking } : f.worktree ? { code: CODE.WORKTREE, reason: MSG.worktree } : null),
    },
    [ACTION.DELETE]: { label: 'Delete session…', icon: 'trash', danger: true, show: (f) => f.bg || f.saved || f.archived },
    [ACTION.COPY_TITLE]: { label: 'Copy title', icon: 'copy', local: true, show: () => true },
    [ACTION.COPY_FOLDER]: { label: 'Copy directory', icon: 'copy', local: true, show: () => true },
    [ACTION.DETAILS]: { label: 'Details', icon: 'info', local: true, show: () => true },
    [ACTION.COPY_ID]: { label: 'Copy session ID', icon: 'copy', local: true, show: (f) => !f.archived },
  });
  const ACTION_IDS = Object.freeze(Object.keys(RULES));
  const HIDDEN = Object.freeze({ visible: false, enabled: false, reason: '', code: '' });

  const offlineBlock = (computer) => ({ code: CODE.OFFLINE, reason: 'Needs a connection to ' + computer.name });

  /** Pure: what each action does for session `s` in `env`. O(actions) = O(1). */
  function availability(s, env) {
    const f = factsOf(s, env);
    return ACTION_IDS.reduce((out, id) => {
      const rule = RULES[id];
      if (!rule.show(f)) return Object.assign(out, { [id]: HIDDEN });
      const block = (!rule.local && f.offline && offlineBlock(env.computer)) || (rule.block && rule.block(f)) || null;
      return Object.assign(out, { [id]: { visible: true, enabled: !block, reason: block ? block.reason : '', code: block ? block.code : '' } });
    }, {});
  }

  // The control panel's Force state offline and reconnecting make every computer unreachable.
  const FORCED_OFFLINE = new Set(['offline', 'reconnecting']);
  const isOffline = (computer) => Boolean(computer) && (computer.status !== 'connected' || FORCED_OFFLINE.has(read('ui.forceState')));

  function envOf(s, section, batch) {
    const computer = computerOf(s);
    return { section: section || '', batch: Boolean(batch), computer, offline: isOffline(computer), folders: Fam.model.workspaceFolders(s.computerId), archived: isArchivedNow(s) };
  }

  const availabilityOf = (s, section, batch) => availability(s, envOf(s, section, batch));

  /** Finds the session and checks the rule; returns {s} or {failure}. */
  function checked(id, actionId, section, batch) {
    const s = find(id);
    if (!s) return { failure: fail(MSG.gone) };
    const rule = availabilityOf(s, section, batch)[actionId];
    if (!rule.visible) return { failure: fail(MSG.notApplicable, CODE.NOT_APPLICABLE) };
    if (!rule.enabled) return { failure: fail(rule.reason, rule.code) };
    return { s };
  }

  // ---- Feedback ---------------------------------------------------------------------------------------
  const snackbar = () => Fam.lib.system.snackbar;
  const say = (text, opts) => snackbar().show(Object.assign({ text }, opts));

  let snack = null;
  function showSnack(spec) {
    const token = {};
    snack = token;
    token.handle = snackbar().show(Object.assign({}, spec, { onDismiss: () => { if (snack === token) snack = null; } }));
  }
  function dismissSnack() {
    if (!snack) return;
    const token = snack;
    snack = null;
    token.handle.dismiss();
  }

  // ---- Names and groups -------------------------------------------------------------------------------
  function validateName(raw) {
    const text = String(raw === undefined || raw === null ? '' : raw);
    const cleaned = text.replace(HIDDEN_CHARS, '');
    const removed = Array.from(text).length - Array.from(cleaned).length;
    const name = cleaned.trim();
    if (!name) return fail(MSG.nameEmpty);
    return { ok: true, name, removed };
  }

  function renameSession(id, raw) {
    const checkedName = validateName(raw);
    if (!checkedName.ok) return checkedName;
    const g = checked(id, ACTION.RENAME);
    if (g.failure) return g.failure;
    touch(id);
    Fam.store.patchById('sessions', id, { name: checkedName.name });
    changed(id);
    return checkedName;
  }

  const groupsNow = () => read('groups') || [];
  const nameTaken = (name, exceptId) => groupsNow().some((g) => g.id !== exceptId && g.name.toLocaleLowerCase() === name.toLocaleLowerCase());

  function createGroup(raw) {
    const v = validateName(raw);
    if (!v.ok) return v;
    if (nameTaken(v.name)) return fail(MSG.groupExists);
    const group = { id: Fam.id('g'), name: v.name };
    Fam.store.append('groups', group);
    return { ok: true, group, name: v.name, removed: v.removed };
  }

  function renameGroup(id, raw) {
    const v = validateName(raw);
    if (!v.ok) return v;
    if (!groupsNow().some((g) => g.id === id)) return fail(MSG.groupGone);
    if (nameTaken(v.name, id)) return fail(MSG.groupExists);
    Fam.store.patchById('groups', id, { name: v.name });
    return v;
  }

  const reassign = (ids, groupId) => Fam.store.update('sessions', (list) => list.map((s) => (ids.has(s.id) ? Object.assign({}, s, { groupId }) : s)));

  function deleteGroup(id) {
    const groups = groupsNow();
    const index = groups.findIndex((g) => g.id === id);
    if (index < 0) return fail(MSG.groupGone);
    const sessionIds = allSessions().filter((s) => s.groupId === id).map((s) => s.id);
    const snapshot = { group: groups[index], index, sessionIds };
    Fam.store.batch(() => {
      Fam.store.set('groups', groups.filter((g) => g.id !== id));
      reassign(new Set(sessionIds), null);
    });
    return { ok: true, name: snapshot.group.name, ungroupedCount: sessionIds.length, snapshot };
  }

  function restoreGroup(snapshot) {
    if (groupsNow().some((g) => g.id === snapshot.group.id)) return fail(MSG.groupExists);
    const next = groupsNow().slice();
    next.splice(Math.min(snapshot.index, next.length), 0, snapshot.group);
    Fam.store.batch(() => {
      Fam.store.set('groups', next);
      reassign(new Set(snapshot.sessionIds), snapshot.group.id);
    });
    return { ok: true };
  }

  function moveGroup(id, delta) {
    const groups = groupsNow();
    const from = groups.findIndex((g) => g.id === id);
    const to = from + delta;
    if (from < 0) return fail(MSG.groupGone);
    if (to < 0 || to >= groups.length) return fail(MSG.cannotMove);
    const next = groups.slice();
    next.splice(to, 0, next.splice(from, 1)[0]);
    Fam.store.set('groups', next);
    return { ok: true };
  }

  function setGroup(id, groupId) {
    if (!find(id)) return fail(MSG.gone);
    if (groupId !== null && !groupsNow().some((g) => g.id === groupId)) return fail(MSG.groupGone);
    Fam.store.patchById('sessions', id, { groupId });
    changed(id);
    return { ok: true };
  }

  // ---- Archive and process control --------------------------------------------------------------------
  function archive(id) {
    const g = checked(id, ACTION.ARCHIVE);
    if (g.failure) return g.failure;
    Fam.store.batch(() => {
      Fam.store.update('store.archived', (m) => Object.assign({}, m, { [id]: now() }));
      Fam.store.patchById('sessions', id, { archivedAt: now() });
    });
    changed(id);
    return { ok: true };
  }

  function unarchive(id) {
    const g = checked(id, ACTION.UNARCHIVE);
    if (g.failure) return g.failure;
    Fam.store.batch(() => {
      Fam.store.update('store.archived', (m) => without(m, id));
      Fam.store.update('store.unarchivedAt', (m) => Object.assign({}, m, { [id]: now() }));
      Fam.store.patchById('sessions', id, { archivedAt: null });
    });
    changed(id);
    return { ok: true };
  }

  function endProcess(id, actionId) {
    const g = checked(id, actionId);
    if (g.failure) return g.failure;
    Fam.store.patchById('sessions', id, {
      pid: null, hasProcess: false, status: null, waitingFor: null, activity: null,
      state: g.s.state === 'done' ? 'done' : 'stopped', lastActivity: now(),
    });
    changed(id);
    return { ok: true };
  }

  const stop = (id) => endProcess(id, ACTION.STOP);
  const kill = (id) => endProcess(id, ACTION.KILL);
  const endSession = (id) => endProcess(id, ACTION.END);

  function restart(id) {
    const g = checked(id, ACTION.RESTART);
    if (g.failure) return g.failure;
    touch(id);
    const version = (computerOf(g.s) || {}).claudeVersion || '';
    Fam.store.patchById('sessions', id, { pid: fakePid(), hasProcess: true, version, lastActivity: now() });
    changed(id);
    return { ok: true, version };
  }

  function moveSession(id, targetPath, opts) {
    const g = checked(id, ACTION.MOVE_TO_FOLDER);
    if (g.failure) return g.failure;
    touch(id);
    const target = (read('projects') || []).find((p) => p.computerId === g.s.computerId && p.path === targetPath);
    const ended = S.isRunningJob(g.s) ? endProcess(id, ACTION.MOVE_TO_FOLDER) : { ok: true };
    if (!ended.ok) return ended;
    const keep = Boolean((opts || {}).keepPreviousAccess);
    Fam.store.patchById('sessions', id, {
      cwd: targetPath, projectId: target ? target.id : null, lastActivity: now(),
      extraFolders: keep ? (g.s.extraFolders || []).concat([g.s.cwd]) : g.s.extraFolders || [],
    });
    changed(id);
    return { ok: true, targetPath };
  }

  // ---- Remove from Background with a 60 s Restore (SC-55 behaviour) -----------------------------------
  const removalTimers = new Map();

  const pendingRemovals = () => allSessions().filter((s) => S.isRemovalPending(s, now())).map((s) => s.id);

  function removalSnackbarSpec(ids) {
    const first = find(ids[0]);
    const deadline = Math.min(...ids.map((id) => find(id).removePendingUntil));
    const remaining = Math.max(deadline - now(), 0);
    // One line: what happened and the countdown. The title is cut so the line never wraps on a phone.
    const text = (seconds) => (ids.length === 1
      ? 'Removed "' + Fam.text.truncate(safeTitle(first), REMOVAL_TITLE_MAX_CHARS) + '" · ' + seconds + NBSP + 's'
      : ids.length + ' removals pending · ' + seconds + NBSP + 's');
    return {
      text: text(Math.ceil(remaining / MS_PER_SECOND)), countdown: text, durationMs: remaining, tone: 'info',
      action: { label: ids.length === 1 ? 'Restore' : 'Restore all', onClick: restoreAllRemovals },
      secondaryAction: ids.length > 1 ? { label: 'Show', onClick: () => Fam.ui.open('SC-55') } : undefined,
    };
  }

  function syncRemovalSnackbar() {
    dismissSnack();
    const ids = pendingRemovals();
    if (ids.length) showSnack(removalSnackbarSpec(ids));
  }

  // Messages held for a session that is gone are never sent: the delete question said so.
  const discardHeld = (id) => { if ((read('ui.queue.' + id) || []).length) Fam.store.set('ui.queue.' + id, []); };

  function finishRemoval(id) {
    removalTimers.delete(id);
    if (!find(id)) return;
    discardHeld(id);
    Fam.store.removeById('sessions', id);
    Fam.bus.emit('sessions:session:removed', { sessionId: id });
    if (removalTimers.size) { syncRemovalSnackbar(); return; }
    dismissSnack();
    say('Removed', { tone: 'success' });
  }

  function cancelRemoval(id) {
    const timer = removalTimers.get(id);
    if (timer) timer.cancel();
    removalTimers.delete(id);
    if (find(id)) Fam.store.patchById('sessions', id, { removePendingUntil: null });
  }

  // `batch` also allows archived sessions: "Remove all from Archived" (SC-59) uses the same deferred removal.
  function removeFromBackground(id, batch) {
    const g = checked(id, ACTION.REMOVE, undefined, batch);
    if (g.failure) return g.failure;
    if (removalTimers.has(id)) return { ok: true, until: g.s.removePendingUntil };
    const until = now() + Fam.config.undoWindowMs;
    Fam.store.patchById('sessions', id, { removePendingUntil: until });
    removalTimers.set(id, Fam.clock.after(Fam.config.undoWindowMs, () => finishRemoval(id), CLOCK_OWNER));
    syncRemovalSnackbar();
    return { ok: true, until };
  }

  function restoreRemoval(id) {
    if (!removalTimers.has(id)) return fail(MSG.notApplicable);
    cancelRemoval(id);
    syncRemovalSnackbar();
    return { ok: true };
  }

  function restoreAllRemovals() {
    const ids = Array.from(removalTimers.keys());
    ids.forEach(cancelRemoval);
    syncRemovalSnackbar();
    return { ok: true, restored: ids };
  }

  function touch(id) {
    if (!removalTimers.has(id)) return false;
    cancelRemoval(id);
    syncRemovalSnackbar();
    say(MSG.removalCancelled);
    return true;
  }

  function resetRemovals() {
    removalTimers.forEach((timer) => timer.cancel());
    removalTimers.clear();
    snack = null;
  }
  Fam.bus.on('app:before-reset', resetRemovals);
  // Using a session anywhere (any route to its chat or tabs) cancels its pending removal (IS-14 path C).
  Fam.bus.on('route:change', (change) => {
    const params = change && change.top && change.top.params;
    if (params && params.sessionId) touch(params.sessionId);
  });

  // ---- Delete permanently (SC-56 plans and confirms; this is its effect) ---------------------------------
  /** Why a session cannot be stopped from here (open in a chat panel or a terminal), or ''. Such a session is never deleted. */
  function deleteHold(id) {
    const s = find(id);
    if (!s) return '';
    if (s.inPanel) return 'open in Visual Studio Code';
    if (s.inOtherWindow) return 'open in another Visual Studio Code window';
    return s.attachedElsewhere ? 'attached in a terminal' : '';
  }

  /** The SC-56 refusal sentence for a held or missing session, else ''. */
  function deleteRefusal(id) {
    const s = find(id);
    if (!s) return MSG.gone;
    const hold = deleteHold(id);
    return hold ? 'Stop it first. "' + safeTitle(s) + '" is ' + hold + '.' : '';
  }

  /** True when deleting `id` first needs its background job stopped (SC-56 "Stop and Delete"). */
  const deleteStopsFirst = (id) => !deleteHold(id) && Boolean(find(id)) && S.isRunningJob(find(id));

  const utcStamp = () => new Date(now()).toISOString().replace(/[-:]/g, '').replace(/\.\d+Z$/, 'Z');
  const transcriptFolder = (cwd) => String(cwd || '').replace(/\//g, '-');

  /** What moves to the trash for session `s`: only items that exist for its kind (SC-56 plan). */
  function planOf(s) {
    const key = s.sessionId || s.id;
    const items = [{ label: 'Conversation transcript', path: CLAUDE_HOME + '/projects/' + transcriptFolder(s.cwd) + '/' + key + '.jsonl' }];
    if (s.kind === 'background') {
      items.push({ label: 'Session folder', path: CLAUDE_HOME + '/sessions/' + key + '/' });
      items.push({ label: 'Background job folder', path: CLAUDE_HOME + '/jobs/' + (s.jobId || key) + '/' });
      items.push({ label: 'Session environment', path: CLAUDE_HOME + '/session-env/' + key + '/' });
    }
    items.push({ label: 'File history', path: CLAUDE_HOME + '/file-history/' + key + '/' });
    items.push({ label: 'Tasks', path: CLAUDE_HOME + '/tasks/' + key + '/' });
    return items;
  }

  const deletionPlan = (id) => (find(id) ? planOf(find(id)) : []);

  const trashFolder = () => CLAUDE_HOME + '/trash/familiar-' + utcStamp() + '/';

  function deletePermanently(id) {
    const refusal = deleteRefusal(id);
    if (refusal) return fail(refusal);
    if (deleteStopsFirst(id)) return fail('Stop it first. "' + safeTitle(find(id)) + '" is running in the background.');
    const g = checked(id, ACTION.DELETE);
    if (g.failure) return g.failure;
    touch(id);
    const entry = {
      id: Fam.id('t'), sessionId: id, title: S.labelOf(g.s), computerId: g.s.computerId, folder: g.s.cwd,
      deletedAt: now(), items: deletionPlan(id).length, manifest: 'ok', trashFolder: trashFolder(), session: g.s,
    };
    Fam.store.batch(() => {
      discardHeld(id);
      Fam.store.removeById('sessions', id);
      Fam.store.append('trash', entry);
    });
    Fam.bus.emit('sessions:session:deleted', { sessionId: id, trashId: entry.id });
    return { ok: true, trashId: entry.id };
  }

  /** Puts a trash entry back as a session (its snapshot, else rebuilt from the entry) and removes the entry (SC-57). */
  function restoreFromTrash(trashId) {
    const entry = (read('trash') || []).find((t) => t.id === trashId);
    if (!entry) return fail(MSG.gone);
    if (entry.manifest !== 'ok') return fail(MSG.manifestUnreadable);
    const computer = (read('computers') || []).find((c) => c.id === entry.computerId);
    if (isOffline(computer)) return fail(offlineBlock(computer).reason, CODE.OFFLINE);
    const key = entry.sessionId || entry.id;
    if (find(key)) return fail(MSG.restoreConflict);
    const project = (read('projects') || []).find((p) => p.computerId === entry.computerId && p.path === entry.folder);
    const base = entry.session || { id: key, sessionId: key, kind: 'saved', state: 'saved', title: entry.title, computerId: entry.computerId, cwd: entry.folder, projectId: project ? project.id : null };
    const restored = Object.assign({}, base, { pid: null, hasProcess: false, groupId: base.groupId || null, removePendingUntil: null, lastActivity: now() });
    Fam.store.batch(() => {
      Fam.store.append('sessions', restored);
      Fam.store.removeById('trash', trashId);
    });
    Fam.bus.emit('sessions:session:restored', { sessionId: restored.id, trashId });
    return { ok: true, sessionId: restored.id, items: entry.items };
  }

  // ---- Clipboard ---------------------------------------------------------------------------------------
  // The store holds the simulated clipboard; the real one is best effort (file:// pages may be refused).
  const ignoreClipboardRefusal = () => {};

  function clearRealClipboardIf(text) {
    if (!navigator.clipboard || !navigator.clipboard.readText) return;
    navigator.clipboard.readText()
      .then((current) => (current === text ? navigator.clipboard.writeText('') : undefined))
      .catch(ignoreClipboardRefusal);
  }

  function copyText(text, opts) {
    const o = opts || {};
    const entry = { text, sensitive: Boolean(o.sensitive), at: now() };
    Fam.store.set('ui.clipboard', entry);
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).catch(ignoreClipboardRefusal);
    Fam.bus.emit('clipboard:copied', { text, sensitive: entry.sensitive, label: o.label || '' });
    if (entry.sensitive) {
      Fam.clock.after(CLIPBOARD_CLEAR_MS, () => {
        const current = read('ui.clipboard');
        if (!current || current.at !== entry.at) return;
        Fam.store.set('ui.clipboard', null);
        clearRealClipboardIf(text);
      }, CLOCK_OWNER);
    }
    say(entry.sensitive ? 'Copied. Cleared in ' + CLIPBOARD_CLEAR_MS / MS_PER_SECOND + ' s' : 'Copied', { tone: 'success' });
    return { ok: true };
  }

  // ---- Hand-offs: each takes the eligible ids and opens the screen that finishes the job -------------------
  const idsParam = (ids) => ids.join(',');
  const goTo = (screen, id) => Fam.router.go(Fam.router.link(screen, { sessionId: id }));
  const openWith = (screen, params) => Fam.ui.open(screen, params);

  const HANDOFFS = Object.freeze({
    [ACTION.OPEN]: (ids) => { touch(ids[0]); Fam.router.show('SC-15', { sessionId: ids[0] }); },
    [ACTION.ATTACH]: (ids) => { touch(ids[0]); goTo('SC-16', ids[0]); },
    [ACTION.LOGS]: (ids) => goTo('SC-60', ids[0]),
    [ACTION.MOVE_HERE]: (ids) => {
      const first = find(ids[0]);
      openWith('SC-20', { sessionIds: idsParam(ids), targetPath: Fam.model.workspaceFolders(first.computerId)[0], computerId: first.computerId });
    },
    [ACTION.MOVE_TO_FOLDER]: (ids) => Fam.router.push('SC-12', { mode: 'move', computerId: find(ids[0]).computerId, sessionIds: idsParam(ids) }),
    [ACTION.RENAME]: (ids) => openWith('SC-54', { mode: 'session', sessionId: ids[0] }),
    [ACTION.ADD_DIR]: (ids) => {
      const s = find(ids[0]);
      Fam.router.push('SC-12', { mode: 'add', sessionId: s.id, computerId: s.computerId, path: s.cwd });
    },
    [ACTION.MANAGE_DIR]: (ids) => openWith('SC-106', { sessionId: ids[0] }),
    [ACTION.COMPACT]: (ids) => {
      const turns = Fam.lib.chat.turns;
      const result = turns.requestCompact(ids[0]);
      if (!result.ok) say(result.reason, { tone: 'warning' });
      else if (result.queued) say(turns.compactLaterText(ids[0]));
    },
    [ACTION.MOVE_TO_GROUP]: (ids) => openWith('SC-78', { sessionId: ids[0] }),
    [ACTION.DELETE]: (ids, plan) => openWith('SC-56', { sessionIds: idsParam(ids.concat(plan.skipped.map((x) => x.id).filter((id) => deleteHold(id)))) }),
    [ACTION.DETAILS]: (ids) => Fam.ui.dialog({ title: safeTitle(find(ids[0])), body: S.detailsList(find(ids[0])), actions: [{ label: 'Close', variant: 'text', autofocus: true }] }),
    [ACTION.COPY_TITLE]: (ids) => copyText(S.labelOf(find(ids[0])), { label: 'Title' }),
    [ACTION.COPY_FOLDER]: (ids) => copyText(find(ids[0]).cwd, { label: 'Folder', sensitive: true }),
    [ACTION.COPY_ID]: (ids) => copyText(find(ids[0]).sessionId || ids[0], { label: 'Session id' }),
  });

  // Effects change the store per session; `past` is the snackbar sentence; `confirm` names the SC-58 mode.
  const EFFECTS = Object.freeze({
    [ACTION.UNGROUP]: { run: (id) => setGroup(id, null), past: 'Removed from group' },
    [ACTION.ARCHIVE]: { run: archive, past: 'Archived' },
    [ACTION.UNARCHIVE]: { run: unarchive, past: 'Unarchived' },
    [ACTION.STOP]: { run: stop, past: 'Stopped' },
    [ACTION.KILL]: { run: kill, past: 'Killed', confirm: 'kill' },
    [ACTION.RESTART]: { run: restart, past: (r) => (r.version ? 'Restarted on version ' + r.version : 'Restarted') },
    [ACTION.END]: { run: endSession, past: 'Session ended', confirm: 'end' },
    [ACTION.REMOVE]: { run: (id) => removeFromBackground(id, true), past: '' },
  });

  // ---- Batch engine (one session is a batch of one) -------------------------------------------------------
  function skipCode(actionId, rule, f) {
    if (SKIPS_WORKING_IN_BATCH.has(actionId) && f.working) return { code: CODE.WORKING, reason: MSG.working };
    return { code: rule.code || CODE.NOT_APPLICABLE, reason: rule.reason || MSG.notApplicable };
  }

  /** Splits ids into eligible and skipped for `actionId`. `applicable` counts the sessions where the action is visible. O(k). */
  function planBatch(actionId, ids, section) {
    const plan = { eligible: [], skipped: [], applicable: 0 };
    let computerId = null;
    ids.slice(0, MAX_ACTIONS_PER_BATCH_PLAN).forEach((id) => {
      const s = find(id);
      if (!s) { plan.skipped.push({ id, reason: MSG.gone, code: CODE.NOT_APPLICABLE }); return; }
      const env = envOf(s, section, true);
      const rule = availability(s, env)[actionId];
      if (!rule.visible) { plan.skipped.push({ id, reason: MSG.notApplicable, code: CODE.NOT_APPLICABLE }); return; }
      plan.applicable += 1;
      const f = factsOf(s, env);
      const batchSkip = ids.length > 1 && SKIPS_WORKING_IN_BATCH.has(actionId) && f.working;
      if (!rule.enabled || batchSkip) { plan.skipped.push(Object.assign({ id }, skipCode(actionId, rule, batchSkip ? f : { working: false }))); return; }
      if (SAME_COMPUTER_ONLY.has(actionId) && computerId !== null && s.computerId !== computerId) { plan.skipped.push({ id, reason: MSG.otherComputer, code: CODE.OTHER_COMPUTER }); return; }
      computerId = s.computerId;
      plan.eligible.push(id);
    });
    return plan;
  }

  function skipSuffix(skipped) {
    const counts = skipped.reduce((acc, item) => {
      const key = SKIP_PHRASE[item.code] ? item.code : 'other';
      return Object.assign(acc, { [key]: (acc[key] || 0) + 1 });
    }, {});
    return Object.keys(counts).map((key) => ' · skipped ' + counts[key] + ' ' + SKIP_PHRASE[key](counts[key])).join('');
  }

  function outcomeText(effect, results, several, skipped) {
    const past = typeof effect.past === 'function' ? effect.past(results[0]) : effect.past;
    if (!past) return '';
    return (several ? past + ' ' + Fam.format.count(results.length, 'session') : past) + skipSuffix(skipped);
  }

  const confirmMode = (effect, count) => (effect.confirm === 'kill' && count > 1 ? 'kill-all' : effect.confirm);

  function confirmRunControl(mode, ids) {
    return openWith('SC-58', { mode, sessionIds: idsParam(ids) }).closed.then((answer) => answer === true);
  }

  async function performEffect(effect, plan, several) {
    if (effect.confirm && !(await confirmRunControl(confirmMode(effect, plan.eligible.length), plan.eligible))) {
      return { ok: false, cancelled: true, done: [], skipped: plan.skipped, text: '' };
    }
    const done = [];
    const results = [];
    const skipped = plan.skipped.slice();
    plan.eligible.forEach((id) => {
      const result = effect.run(id);
      if (result.ok) { done.push(id); results.push(result); } else skipped.push({ id, reason: result.reason, code: result.code || CODE.NOT_APPLICABLE });
    });
    const text = done.length ? outcomeText(effect, results, several, skipped) : '';
    if (text) say(text, { tone: 'success' });
    return { ok: done.length > 0, done, skipped, text };
  }

  /** Runs `actionId` for `ids`; one session is a batch of one. Resolves with the result object documented above. */
  async function runBatch(actionId, ids, opts) {
    const o = opts || {};
    const handoff = HANDOFFS[actionId];
    const effect = EFFECTS[actionId];
    if (!handoff && !effect) return fail(MSG.unknownAction);
    const several = ids.length > 1;
    if (several && !BATCHABLE.has(actionId)) return fail(MSG.notForSeveral);
    const plan = planBatch(actionId, ids, o.section);
    if (!plan.eligible.length) {
      const first = plan.skipped[0] || { reason: MSG.gone };
      say(first.reason, { tone: 'warning' });
      return Object.assign(fail(first.reason, first.code), { done: [], skipped: plan.skipped, text: '' });
    }
    if (handoff) {
      handoff(plan.eligible, plan);
      return { ok: true, done: plan.eligible, skipped: plan.skipped, text: '' };
    }
    return performEffect(effect, plan, several);
  }

  const runAction = (actionId, id, opts) => runBatch(actionId, [id], opts);

  // ---- Menu models and openers ------------------------------------------------------------------------
  function menuItem(id, rule, s, section) {
    const def = RULES[id];
    return { id, label: def.label, icon: def.icon, enabled: rule.enabled, reason: rule.reason, danger: Boolean(def.danger), run: () => runAction(id, s.id, { section }) };
  }

  function headerOf(s, env) {
    const project = projectOf(s);
    const place = project ? project.alias || Fam.path.basename(project.path) : Fam.path.basename(s.cwd || '');
    const computer = env.computer ? env.computer.name : '';
    return {
      title: safeTitle(s), stateWord: S.stateWordOf(s).text,
      subtitle: [Fam.text.safe(place), Fam.text.safe(computer)].filter(Boolean).join(' · '),
      folders: env.folders,
    };
  }

  function sessionMenuModel(target, opts) {
    const s = resolve(target);
    if (!s) return null;
    const section = (opts || {}).section;
    const env = envOf(s, section);
    const rules = availability(s, env);
    const groups = MENU_GROUPS
      .map((ids) => ids.filter((id) => rules[id].visible).map((id) => menuItem(id, rules[id], s, section)))
      .filter((group) => group.length > 0);
    return { session: s, header: headerOf(s, env), groups };
  }

  /** Items for Fam.ui.menu from a menu model: groups become runs separated by a separator; a reason is the `hint`. */
  function uiMenuItems(model) {
    return model.groups.reduce((list, group, i) => list.concat(i ? [{ separator: true }] : [], group.map((item) => ({
      label: item.label, icon: item.icon, danger: item.danger, disabled: !item.enabled, hint: item.reason || undefined, onClick: () => { item.run(); },
    }))), []);
  }

  const QUICK_ACTIONS = Object.freeze([ACTION.STOP, ACTION.KILL, ACTION.DELETE]);

  /** Row buttons for the swipe reveal and hover (P-129): Stop, Kill, Delete when they apply; run() asks like the menu does. */
  function quickActions(target, opts) {
    const model = sessionMenuModel(target, opts);
    return model ? model.groups.reduce((all, g) => all.concat(g), []).filter((item) => QUICK_ACTIONS.includes(item.id)) : [];
  }

  function openSessionMenu(target, opts) {
    const s = resolve(target);
    if (!s) return null;
    const o = opts || {};
    // Without an explicit anchor the focused element (the row or button that was activated) anchors the popover.
    const focused = document.activeElement && document.activeElement !== document.body ? document.activeElement : undefined;
    const model = sessionMenuModel(s, { section: o.section });
    return Fam.ui.menu({ anchor: o.anchor || focused, items: uiMenuItems(model) });
  }

  function openBatchMenu(ids, opts) {
    const o = opts || {};
    const items = BATCH_MENU.reduce((list, actionId) => {
      const plan = planBatch(actionId, ids, o.section);
      if (!plan.applicable) return list;
      const def = RULES[actionId];
      const onClick = () => runBatch(actionId, ids, o).then((result) => { if (o.onDone) o.onDone(result); });
      return list.concat([{ label: def.label, icon: def.icon, danger: Boolean(def.danger), disabled: plan.eligible.length === 0, onClick }]);
    }, []);
    if (!items.length) return null;
    return Fam.ui.menu({ anchor: o.anchor, title: Fam.format.count(ids.length, 'session'), items });
  }

  function openFolderMenu(o) {
    const params = Object.assign({ scope: 'folder' }, o, { sessionIds: idsParam((o.sessions || []).map((s) => (typeof s === 'object' ? s.id : s))) });
    delete params.sessions;
    return Fam.ui.open('SC-59', params);
  }

  const renameAlias = (path, opts) => Fam.ui.open('SC-54', { mode: 'alias', path, computerId: (opts || {}).computerId });

  function publish(api) {
    Object.keys(api).forEach((name) => {
      if (name in A) throw new Error('sessions-03: duplicate export ' + name);
      A[name] = api[name];
    });
  }

  publish({
    ACTION, RULES, availability, envOf, sessionMenuModel, quickActions, uiMenuItems, runAction, runBatch, planBatch, openSessionMenu, openBatchMenu, openFolderMenu, renameAlias, copyText,
    archive, unarchive, stop, kill, restart, endSession, validateName, renameSession, setGroup, createGroup, renameGroup, deleteGroup,
    restoreGroup, moveGroup, moveSession, removeFromBackground, restoreRemoval, restoreAllRemovals, pendingRemovals, touch, deleteHold, deleteStopsFirst, deleteRefusal, deletionPlan, planOf, deletePermanently, restoreFromTrash, trashFolder, isOffline,
  });
  S.actions = Object.freeze(A);
}(window.Fam = window.Fam || {}));
