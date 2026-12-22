(function (Fam) {
  'use strict';
  /*
   * sessions-17: the open session follows `/clear` and `/cd` (parity batch B, H-05, US-191, DEC-161). Exposes Fam.lib.sessions.follow.
   * Either command can be run at the computer or from the phone. The screen and the sidebar row are keyed by the job (the app's session `id`), so
   * the open screen stays where it is while the CLI session underneath changes; nothing is closed, no draft or queued message is lost.
   *
   *   follow.clear(sessionId) -> 'applied' | 'deferred'
   *       The CLI gave the job a new session id (`sessionId`; the old one is kept as `previousSessionId`). The transcript of the new session starts
   *       with one muted row "Moved to the new session" (kind `moved`); the earlier conversation stays on the computer, untouched, and is not
   *       shown here. The sidebar row keeps its place and is marked active now. The context ring starts again.
   *   follow.cd(sessionId, folder) -> 'applied' | 'deferred'
   *       The job lists under a new folder with the same session: `cwd` and `projectId` follow (a folder no project has is added as a project), the
   *       sidebar row moves to that project's group, and the transcript gets one muted row "Now in {folder}" (kind `cd`, last path segment).
   *   While the session's computer cannot be reached (offline, reconnecting) nothing is known: the change is kept and applied at the next
   *   `system:connection:restored` of that computer, or when the forced state in the panel returns to automatic ('deferred'); a second change of the same kind replaces the first.
   *   movedText() / nowInText(folder)   the two row texts (pure).
   * Scripts: IS-19 (the computer ran /clear), IS-20 (the computer ran /cd) act on the session on screen, or Fix flaky login test.
   * Complexity: O(sessions + projects) per change; one transcript append.
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.sessions = Fam.lib.sessions || {};

  const MOVED_TEXT = 'Moved to the new session';
  const DEFAULT_SESSION = 's01';
  const deferred = new Map();

  const movedText = () => MOVED_TEXT;
  const nowInText = (folder) => 'Now in ' + Fam.path.basename(String(folder).replace(/\/+$/, '') || '/');
  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id) || null;
  const reachable = (session) => {
    const info = Fam.lib.system && Fam.lib.system.connectionInfo;
    return info ? info(session.computerId).writable : true;
  };

  function newUuid(session) {
    const tail = String(Fam.clock.now()).slice(-6);
    return session.sessionId.slice(0, 24) + tail.padStart(12, '0');
  }

  function say(sessionId, kind, text) {
    Fam.lib.chat.turns.append(sessionId, { type: 'system', kind, text });
    Fam.a11y.announce(text, 'polite');
  }

  function applyClear(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return;
    Fam.store.patchById('sessions', sessionId, { sessionId: newUuid(session), previousSessionId: session.sessionId, lastActivity: Fam.clock.now() });
    Fam.store.set('transcripts.' + sessionId, []);
    if (Fam.lib.chat.context) Fam.lib.chat.context.set(sessionId, 0);
    say(sessionId, 'moved', MOVED_TEXT);
  }

  function projectFor(session, folder) {
    const projects = Fam.store.get('projects') || [];
    const found = projects.find((p) => p.computerId === session.computerId && p.path === folder);
    if (found) return found.id;
    const id = Fam.id('p-cd');
    Fam.store.append('projects', { id, computerId: session.computerId, path: folder, alias: null, pinned: false, recentAt: Fam.clock.now(), git: false, branch: null });
    return id;
  }

  function applyCd(sessionId, folder) {
    const session = sessionOf(sessionId);
    if (!session) return;
    Fam.store.patchById('sessions', sessionId, { cwd: folder, projectId: projectFor(session, folder), lastActivity: Fam.clock.now() });
    say(sessionId, 'cd', nowInText(folder));
  }

  function run(sessionId, key, apply) {
    const session = sessionOf(sessionId);
    if (!session) return 'applied';
    if (reachable(session)) { apply(); return 'applied'; }
    deferred.set(session.computerId + '|' + sessionId + '|' + key, { sessionId, apply });
    return 'deferred';
  }

  // The connection came back (a real reconnect, or the panel's forced state going back to automatic): apply what waited, once, oldest first.
  function flush() {
    Array.from(deferred.entries()).forEach(([k, d]) => {
      const session = sessionOf(d.sessionId);
      if (session && !reachable(session)) return;
      deferred.delete(k);
      if (session) d.apply();
    });
  }
  Fam.bus.on('system:connection:restored', flush);
  Fam.store.subscribe('ui.forceState', flush);
  Fam.bus.on('app:reset', () => deferred.clear());

  Fam.lib.sessions.follow = {
    clear: (sessionId) => run(sessionId, 'clear', () => applyClear(sessionId)),
    cd: (sessionId, folder) => run(sessionId, 'cd', () => applyCd(sessionId, folder)),
    movedText, nowInText, pendingCount: () => deferred.size,
  };

  const target = () => Fam.router.selection().sessionId || DEFAULT_SESSION;
  function otherFolder(sessionId) {
    const session = sessionOf(sessionId);
    const project = (Fam.store.get('projects') || []).find((p) => session && p.computerId === session.computerId && p.path !== session.cwd);
    return project ? project.path : '/home/dev/work';
  }
  Fam.scripts.register('IS-19', {
    title: 'The computer ran /clear', description: 'The session on screen gets a new CLI session id: one muted row "Moved to the new session"; the draft and the sidebar row stay.',
    run() { Fam.lib.sessions.follow.clear(target()); },
  });
  Fam.scripts.register('IS-20', {
    title: 'The computer ran /cd', description: 'The session on screen moves to another folder of its computer: one muted row "Now in {folder}" and the sidebar row changes group.',
    run() { const id = target(); Fam.lib.sessions.follow.cd(id, otherFolder(id)); },
  });
}(window.Fam = window.Fam || {}));
