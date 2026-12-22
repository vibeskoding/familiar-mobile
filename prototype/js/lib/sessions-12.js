/*
 * sessions-12: folders of a live session, "Add folder" (owner feedback 2026-12-22 #4; claimed in LIB-CLAIMS). Exposes Fam.lib.sessions.folders.
 * Mirrors familiar-vscode 2.0's decided `familiar.addFolder` (planned): the app sends the CLI's `/add-dir <absolute path>` to the live PTY. A folder
 * outside the session's working folder makes the CLI ask "Add directory to workspace"; the app answers "Yes, for this session" and NEVER the
 * remember option, and never writes any settings: the folder lives only as long as the session.
 *
 *   folders.of(sessionId)            -> {cwd, extra, added, all, count}  `extra` = session.extraFolders (kept by a move), `added` = the transcript's
 *                                       system records {kind: 'folder-added', path}; `all` = cwd first, deduplicated; `count` = added + extra (the "+N").
 *   folders.availability(sessionId)  -> {ok, reason}  not ok when the session is gone, read-only here (open in VS Code or attached elsewhere), not
 *                                       running on this phone's connection (no live process) or its computer is offline.
 *   folders.check(sessionId, path)   -> '' | reason   already part of the session, or the whole disk.
 *   folders.state(sessionId)         -> {status: 'idle' | 'adding', path, prompt}   store `ui.addFolder.<sessionId>`
 *   folders.add(sessionId, path)     -> Promise<{ok: true, path, name} | {ok: false, reason}>  resolves after the (simulated) CLI round trip.
 *   folders.nameOf(path)             -> last path segment.
 * Complexity: O(transcript) per `of`; add is O(1) plus one transcript append.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.sessions = Fam.lib.sessions || {};

  const STATE_PATH = 'ui.addFolder.';
  const ADD_DELAY_MS = 1200;
  const ROOT_PATH = '/';
  const RECORD_KIND = 'folder-added';
  const REASON = Object.freeze({
    gone: 'This session no longer exists.',
    readonly: 'Read-only here: this session is open elsewhere. Continue it here first.',
    notLive: 'Continue the session first: adding a folder needs the running session.',
    offline: 'Not connected to the computer.',
    already: 'Already part of this session',
    root: 'Choose a folder below the root',
    refused: 'The session did not accept this folder. Try again.',
    lost: 'The connection was lost before the session answered.',
  });

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id) || null;
  const transcriptOf = (id) => Fam.store.get('transcripts.' + id) || [];
  const nameOf = (path) => String(path || '').replace(/\/+$/, '').split('/').pop() || ROOT_PATH;
  const insideOrSame = (path, base) => path === base || path.startsWith(base.replace(/\/+$/, '') + '/');

  function of(sessionId) {
    const s = sessionOf(sessionId);
    const cwd = s ? s.cwd || '' : '';
    const extra = s && Array.isArray(s.extraFolders) ? s.extraFolders.slice() : [];
    const added = transcriptOf(sessionId).filter((e) => e.type === 'system' && e.kind === RECORD_KIND && e.path).map((e) => e.path);
    const all = [cwd].concat(extra, added).filter((p, i, list) => p && list.indexOf(p) === i);
    return { cwd, extra, added, all, count: Math.max(0, all.length - 1) };
  }

  function availability(sessionId) {
    const s = sessionOf(sessionId);
    if (!s) return { ok: false, reason: REASON.gone };
    if (s.inPanel || s.inOtherWindow || s.attachedElsewhere) return { ok: false, reason: REASON.readonly };
    const info = Fam.lib.system && Fam.lib.system.connectionInfo ? Fam.lib.system.connectionInfo(s.computerId) : { writable: true, name: '' };
    if (Fam.store.get('ui.forceState') === 'offline' || !info.writable) return { ok: false, reason: info.reason ? info.reason + '.' : REASON.offline };
    if (!Fam.model.hasProcess(s)) return { ok: false, reason: REASON.notLive };
    return { ok: true, reason: '' };
  }

  function check(sessionId, path) {
    if (path === ROOT_PATH) return REASON.root;
    return of(sessionId).all.includes(path) ? REASON.already : '';
  }

  const stateOf = (sessionId) => Fam.store.get(STATE_PATH + sessionId) || { status: 'idle', path: '', prompt: false };

  function finish(sessionId, path, resolve) {
    const gate = availability(sessionId);
    Fam.store.set(STATE_PATH + sessionId, { status: 'idle', path: '', prompt: false });
    if (Fam.store.get('ui.forceState') === 'error') { resolve({ ok: false, reason: REASON.refused }); return; }
    if (!gate.ok) { resolve({ ok: false, reason: REASON.lost }); return; }
    Fam.store.append('transcripts.' + sessionId, {
      id: Fam.id('e-dir'), type: 'system', kind: RECORD_KIND, path, ts: Fam.clock.now(), text: 'Added ' + path + ' for this session',
    });
    resolve({ ok: true, path, name: nameOf(path) });
  }

  function add(sessionId, path) {
    const gate = availability(sessionId);
    if (!gate.ok) return Promise.resolve({ ok: false, reason: gate.reason });
    const why = check(sessionId, path);
    if (why) return Promise.resolve({ ok: false, reason: why });
    const s = sessionOf(sessionId);
    const prompt = !insideOrSame(path, s.cwd || ROOT_PATH);
    Fam.store.set(STATE_PATH + sessionId, { status: 'adding', path, prompt });
    return new Promise((resolve) => { Fam.clock.after(ADD_DELAY_MS, () => finish(sessionId, path, resolve)); });
  }

  Fam.lib.sessions.folders = { REASON, RECORD_KIND, of, availability, check, state: stateOf, add, nameOf };
}(window.Fam = window.Fam || {}));
