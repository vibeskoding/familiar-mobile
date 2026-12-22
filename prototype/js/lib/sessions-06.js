(function (Fam) {
  'use strict';
  /*
   * sessions-06: helpers shared by the session screens of b05-background (SC-49..SC-54, SC-59, SC-78). Call at render time.
   *   redirectTo(ctx, hash)        a screen that only forwards (SC-49, SC-50, SC-51 since R1) shows a spinner, then goes to
   *                                `hash` once it is mounted; nothing happens when the screen closed first.
   *   batchItems(params) -> [menu item]  the actions of SC-59 for a section, folder or group, in Fam.ui.menu item shape
   *                                (empty when none applies: hide the menu button then). params as SC-59:
   *                                {scope:'section'|'project'|'folder'|'group', section ('group' with groupId for a custom group), label, computerId, path, unknown,
   *                                 groupId, sessionIds:'s01,s02' (absent = every session; '' = none)}.
   *   deleteGroupWithUndo(groupId) deletes a custom group without a confirmation; the snackbar offers Undo. Returns the
   *                                result of actions.deleteGroup, or null when it was refused.
   */
  const L = Fam.lib.sessions = Fam.lib.sessions || {};

  function redirectTo(ctx, hash) {
    let closed = false;
    ctx.onDispose(() => { closed = true; });
    ctx.body.append(Fam.ui.spinner('Opening Sessions'));
    Promise.resolve().then(() => { if (!closed) Fam.router.go(hash); });
  }

  function ungroupedText(count) {
    if (count === 0) return 'Group deleted.';
    return 'Group deleted. ' + (count === 1 ? 'Its 1 session is' : 'Its ' + count + ' sessions are') + ' now ungrouped.';
  }

  function deleteGroupWithUndo(groupId) {
    const actions = L.actions;
    const result = actions.deleteGroup(groupId);
    if (!result || !result.ok) return null;
    const text = ungroupedText(result.ungroupedCount);
    Fam.ui.toast({ text, action: { label: 'Undo', onClick: () => actions.restoreGroup(result.snapshot) } });
    Fam.a11y.announce(text, 'polite');
    return result;
  }

  const STATUS_CONNECTED = 'connected';
  const DEFAULT_ARCHIVE_DAYS = 14;
  const SENSITIVE_COPY = Object.freeze({ sensitive: true, label: 'Folder' });
  const NEEDS_CONNECTION = 'Needs a connection to ';

  const inPanel = (s) => Boolean(s.inPanel || s.inOtherWindow);

  function sessionsOf(params) {
    const all = Fam.store.get('sessions') || [];
    // Without a target list the menu stands for every session.
    if (params.sessionIds === undefined) return all.slice();
    return String(params.sessionIds).split(',').filter(Boolean)
      .map((id) => all.find((s) => s.id === id)).filter(Boolean);
  }

  // The reason every action is disabled when all the sessions live on one computer that is not connected.
  function offlineReason(sessions) {
    const offline = (Fam.store.get('computers') || []).find((c) => c.status !== STATUS_CONNECTED
      && sessions.length > 0 && sessions.every((s) => s.computerId === c.id));
    return offline ? NEEDS_CONNECTION + offline.name : '';
  }

  function folderItems(p, aliased) {
    const actions = L.actions;
    if (!(p.scope === 'folder' || p.scope === 'project') || p.unknown || !p.path) return [];
    return [
      { label: 'Rename alias…', icon: 'rename', onClick: () => Fam.ui.open('SC-54', { mode: 'alias', path: p.path, computerId: p.computerId }) },
      aliased ? { label: 'Reset alias', icon: 'discard', onClick: () => Fam.store.update('store.alias', (map) => Object.assign({}, map, { [p.path]: '' })) } : null,
      { label: 'Copy folder', icon: 'copy', onClick: () => actions.copyText(p.path, SENSITIVE_COPY) },
    ].filter(Boolean);
  }

  function groupItems(p) {
    if (!(p.scope === 'group' || p.section === 'group') || !p.groupId) return [];
    return [
      { label: 'Rename group…', icon: 'rename', onClick: () => Fam.ui.open('SC-54', { mode: 'group-rename', groupId: p.groupId }) },
      { label: 'Delete group', icon: 'trash', danger: true, onClick: () => deleteGroupWithUndo(p.groupId) },
    ];
  }

  // SC-16 in agent-view mode: the computer's agent list (familiar.openAgentView); the computer is optional.
  const agentViewParams = (p) => (p.computerId ? { mode: 'agent-view', computerId: p.computerId } : { mode: 'agent-view' });

  // Which batch actions apply to the sessions below (familiar-vscode parity); destructive ones last.
  function batchItems(p) {
    const sessions = sessionsOf(p);
    const store = Fam.store.get('store') || {};
    const days = Fam.store.get('settings.archiveAfterDays') || DEFAULT_ARCHIVE_DAYS;
    const archived = sessions.filter((s) => L.isArchived(s, store, days));
    const active = sessions.filter((s) => s.kind === 'background' && !archived.includes(s));
    const running = sessions.filter((s) => L.isRunningJob(s) && !inPanel(s));
    const elsewhere = sessions.filter((s) => Fam.model.relationOf(s, Fam.model.workspaceFolders(s.computerId)) !== 'inside');
    const deletable = sessions.filter((s) => !inPanel(s));
    const reason = offlineReason(sessions);
    const ids = sessions.map((s) => s.id);
    const batch = (action) => () => L.actions.runBatch(action, ids, { section: p.section });
    const removal = p.section === 'archived'
      ? archived.length && { label: 'Remove all from Archived', icon: 'remove', onClick: batch('remove') }
      : active.length && { label: 'Remove all from Background', icon: 'remove', onClick: batch('remove') };
    const connected = [
      p.section === 'working' && { label: 'Open agent view in Terminal', icon: 'terminal', onClick: () => Fam.router.push('SC-16', agentViewParams(p)) },
      running.length && { label: 'Stop all sessions', icon: 'debug-stop', onClick: batch('stop') },
      active.length && { label: 'Archive all sessions', icon: 'archive', onClick: batch('archive') },
      archived.length && { label: 'Unarchive all sessions', icon: 'inbox', onClick: batch('unarchive') },
      elsewhere.length && { label: 'Move all to current project', icon: 'move', onClick: batch('moveHere') },
      (active.length || archived.length) && { label: 'Move all to folder…', icon: 'folder', onClick: batch('moveToFolder') },
      removal,
      running.length && { label: 'Kill all sessions…', icon: 'circle-slash', danger: true, onClick: batch('kill') },
      deletable.length && { label: 'Delete all sessions…', icon: 'trash', danger: true, onClick: batch('delete') },
    ].filter(Boolean).map((item) => Object.assign(item, reason ? { disabled: true, hint: reason } : {}));
    const aliased = Boolean(p.path) && Boolean(L.currentAliases()[p.path]);
    return connected.concat(groupItems(p), folderItems(p, aliased));
  }

  Object.assign(L, { redirectTo, deleteGroupWithUndo, batchItems });
}(window.Fam = window.Fam || {}));
