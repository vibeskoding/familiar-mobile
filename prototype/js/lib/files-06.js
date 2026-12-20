(function (Fam) {
  'use strict';
  // files-06 (owner b14-preview): file operations shared by the preview (SC-31), quick open (SC-30) and the
  // editors of wave 2: resolving a file record, size caps, the edit hook, recent files, copy and mention.
  // Exposes Fam.lib.files.fileOps. Call it at render time, never at load time.
  const KIB = 1024;
  const MIB = KIB * KIB;
  const TEXT_EDIT_CAP_BYTES = 256 * KIB; // DEC-12: read-only above this
  const CSV_EDIT_CAP_BYTES = 5 * MIB; // US-090.3
  const CSV_EDIT_CAP_ROWS = 10000; // SC-33: read-only above this
  const RECENT_LIMIT = 20;
  const MENTION_SESSION_LIMIT = 5;
  const RECENT_PATH = 'ui.files.recent';
  const DRAFTS_PATH = 'ui.drafts';
  const REMOTE_PATH = 'ui.SC-35.remote';
  const MINUTES_PER_HOUR = 60;

  const EDITOR_OF_FAMILY = Object.freeze({
    text: 'SC-32', code: 'SC-32', markdown: 'SC-32', json: 'SC-32', xml: 'SC-32', yaml: 'SC-32', toml: 'SC-32',
    diff: 'SC-32', svg: 'SC-32', csv: 'SC-33', html: 'SC-63',
  });

  const pad2 = (n) => String(n).padStart(2, '0');

  function offsetLabel() {
    const minutes = Fam.config.tzOffsetMin;
    const abs = Math.abs(minutes);
    return (minutes < 0 ? '-' : '+') + pad2(Math.floor(abs / MINUTES_PER_HOUR)) + ':' + pad2(abs % MINUTES_PER_HOUR);
  }

  // "2026-12-21 14:02 +07:00": full local stamp with offset (SPEC 0.4).
  function stampOf(ts) {
    return Fam.format.dateTime(ts) + ' ' + offsetLabel();
  }

  const files = () => Fam.lib.files;
  const listOf = (path) => Fam.store.get(path) || [];
  // A session is addressed by its short id (route params) or its uuid.
  const findSession = (id) => listOf('sessions').find((s) => s.id === id || s.sessionId === id);

  // ---- record lookup ------------------------------------------------------------------------------------------------
  // Absolute path of a route parameter: a relative path is taken relative to the owner's root.
  function absolutePath(owner, path) {
    return path.charAt(0) === '/' ? path : files().resolvePath(owner.rootPath, path);
  }

  function projectOf(owner) {
    const session = findSession(owner.ownerId);
    const projectId = session ? session.projectId : owner.ownerId;
    return listOf('projects').find((p) => p.id === projectId) || null;
  }

  // recordOf: O(n) over the files of one project. -> record | null
  // record = {path (absolute), relPath, name, size, mtime, detect, family, protected, ignored, readable, outside, content,
  //           projectId, computerId, root}. `outside` = the file is not inside the project folder.
  function recordOf(ownerId, rawPath) {
    const owner = files().ownerInfo(ownerId);
    if (!owner) return null;
    const path = absolutePath(owner, rawPath);
    const entry = files().stat(owner.computerId, path);
    if (!entry || entry.kind === 'dir') return null;
    const project = projectOf(owner);
    const root = project ? project.path : owner.rootPath;
    const relPath = files().relativePath(root, path);
    const node = project ? listOf('files.' + project.id).find((n) => n.path === relPath) : null;
    return Object.freeze({
      path, relPath, name: entry.name, size: entry.size, mtime: entry.mtime, detect: entry.detect, family: entry.family,
      protected: entry.protected, ignored: entry.ignored, readable: entry.readable, outside: !Fam.path.isInside(path, [root]),
      content: node ? node.content : '', readOnly: Boolean(node && node.readOnly), rows: node && node.rows, projectId: project ? project.id : null, computerId: owner.computerId, root,
    });
  }

  // ---- caps and the edit hook --------------------------------------------------------------------------------------------
  // capsOf(record, {family, rowCount, readOnly}): whether the file may be edited and, if not, the sentence that says why
  // (shown on screen, not only on hover). -> {target: 'SC-32'|'SC-33'|'SC-63'|null, editable, reason, tooManyRows?}
  function capsOf(record, opts) {
    const target = record.protected ? null : EDITOR_OF_FAMILY[opts.family] || null;
    const base = { target, editable: false, reason: '', tooManyRows: false };
    if (!target) return base;
    const csv = target === 'SC-33';
    const rowCount = record.rows || opts.rowCount || 0; // the seed states the real row count of a sample file
    const capBytes = csv ? CSV_EDIT_CAP_BYTES : TEXT_EDIT_CAP_BYTES;
    if (record.outside) return Object.assign(base, { reason: 'Read-only: this file is outside the project.' });
    if (opts.readOnly) return Object.assign(base, { reason: 'Read-only: opened read-only.' });
    if (record.size > capBytes) {
      return Object.assign(base, { reason: 'Too large to edit here: ' + Fam.format.bytes(record.size) + '; limit ' + Fam.format.bytes(capBytes) + '.' });
    }
    // The CSV table viewer says the row limit in its own status line, so screens may skip a second note (tooManyRows).
    if (csv && rowCount > CSV_EDIT_CAP_ROWS) {
      return Object.assign(base, {
        reason: 'Read-only: this table has ' + rowCount.toLocaleString('en-US') + ' rows. Tables can be edited up to '
          + CSV_EDIT_CAP_ROWS.toLocaleString('en-US') + ' rows.',
        tooManyRows: true,
      });
    }
    return Object.assign(base, { editable: true });
  }

  // The one-line notice text of a read-only file: always starts with "Read-only · ".
  const readOnlyText = (reason) => 'Read-only \u00b7 ' + reason.replace(/^Read-only: /, '');

  const paramsOf = (ownerId, record) => ({ ownerId, pathB64: Fam.b64.encode(record.path) });

  // Opens `screen` in the place of the stack entry `entry` (same slot; Back returns to what was below the preview).
  function openRoute(entry, screen, params) {
    Fam.router.replace(screen, params, { slot: entry.slot });
  }

  function workingSessionsIn(projectId) {
    return listOf('sessions').filter((s) => s.projectId === projectId && s.hasProcess && s.state === 'working');
  }

  // Hook for the editors (SC-32, SC-33, SC-63): opens the editor at once, and says in a toast when a session is working in
  // the project and may change the file. The warning never blocks: it is about the Edit tap, not about opening a route.
  function openEditor(entry, ownerId, record, target) {
    openRoute(entry, target, paramsOf(ownerId, record));
    if (workingSessionsIn(record.projectId).length) Fam.ui.toast({ text: 'A session is working in this project and may change this file.' });
  }

  // ---- one-line states -----------------------------------------------------------------------------------------------------
  // The same compact form as the Explorer: icon, one line of text with ellipsis, optional text buttons (Connect, Retry).
  // The classes belong to files-16 (.fam-ft__state).
  const STATE_ICON_SIZE = 20;
  function stateLine(icon, text, actions, tooltip) {
    return Fam.h('div', { class: 'fam-ft__state', role: 'status', title: tooltip || null }, Fam.icon(icon, { size: STATE_ICON_SIZE }), Fam.h('span', { class: 'fam-ft__statetext' }, text),
      (actions || []).map((a) => Fam.ui.button({ label: a.label, variant: 'text', onClick: a.onClick })));
  }

  // ---- recent files (quick open) -------------------------------------------------------------------------------------------
  function recordRecent(computerId, path) {
    Fam.store.update(RECENT_PATH, (list) => [{ computerId, path }]
      .concat((list || []).filter((r) => r.computerId !== computerId || r.path !== path)).slice(0, RECENT_LIMIT));
  }

  // Absolute paths opened recently on a computer, newest first, inside `rootPath`.
  function recentPaths(computerId, rootPath) {
    return listOf(RECENT_PATH).filter((r) => r.computerId === computerId && Fam.path.isInside(r.path, [rootPath])).map((r) => r.path);
  }

  // ---- chat mention and clipboard -------------------------------------------------------------------------------------------
  // Sessions that can receive "@path": the session itself, or the newest sessions of the project.
  function mentionTargets(ownerId) {
    const sessions = listOf('sessions');
    const own = findSession(ownerId);
    if (own) return [own];
    return sessions.filter((s) => s.projectId === ownerId && !s.archivedAt)
      .sort((a, b) => (b.lastActivity || 0) - (a.lastActivity || 0)).slice(0, MENTION_SESSION_LIMIT);
  }

  // Appends "@path " to the session's draft (ui.drafts.<sessionId>).
  function mention(sessionId, record) {
    const token = '@' + (record.outside ? record.path : record.relPath) + ' ';
    Fam.store.update(DRAFTS_PATH + '.' + sessionId, (draft) => {
      const text = typeof draft === 'string' ? draft : '';
      return text && !/\s$/.test(text) ? text + ' ' + token : text + token;
    });
  }

  function copyText(text) {
    const clipboard = navigator.clipboard;
    if (!clipboard || !clipboard.writeText) return Promise.resolve(false);
    return clipboard.writeText(text).then(() => true, () => false);
  }

  // ---- save conflict support (SC-35) ----------------------------------------------------------------------------------
  // A change made on the computer after the file was opened: {computerId, path, text, mtime, by}. Written by the IS-08
  // script (SC-35), read by the editors when the user saves.
  function remoteChangeOf(computerId, path) {
    return listOf(REMOTE_PATH).find((c) => c.computerId === computerId && c.path === path) || null;
  }

  const byteLength = (text) => new TextEncoder().encode(text).length;
  const compactStamp = (ts) => Fam.format.date(ts).replace(/-/g, '') + '-' + Fam.format.time(ts).replace(':', '');

  // Saves `text` next to the file as "name.mine-YYYYMMDD-HHmm" (neither version is lost). Adds the file to the fake file
  // system and keeps its content in the store. -> {name, path} | null when the computer cannot take the file.
  function saveCopy(record, text) {
    const now = Fam.clock.now();
    const name = record.name + '.mine-' + compactStamp(now);
    const path = Fam.path.join(Fam.path.dirname(record.path), name);
    const size = byteLength(text);
    if (!files().addFile(record.computerId, path, { size, family: record.family, detect: record.detect })) return null;
    Fam.store.append('files.' + record.projectId, {
      name, path: files().relativePath(record.root, path), type: 'file', size, mtime: now, family: record.family, detect: record.detect, content: text,
    });
    return { name, path };
  }

  Fam.lib.files = Fam.lib.files || {};
  Fam.lib.files.fileOps = Object.freeze({
    TEXT_EDIT_CAP_BYTES, CSV_EDIT_CAP_BYTES, CSV_EDIT_CAP_ROWS,
    findSession, readOnlyText, stateLine, recordOf, capsOf, paramsOf, openRoute, openEditor, recordRecent, recentPaths, mentionTargets, mention, copyText, stampOf,
    remoteChangeOf, saveCopy, REMOTE_PATH,
  });
}(window.Fam = window.Fam || {}));
