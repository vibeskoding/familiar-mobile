(function (Fam) {
  'use strict';
  /*
   * sessions-15: the session's own edits (Q-1, DEC-155, US-155). Exposes Fam.lib.sessions.sessionEdits.
   *
   *   sessionEdits.of(sessionId) -> {files: [{path, added, removed, calls}], added, removed, calls}
   *       The Edit, MultiEdit and Write calls of the session's own transcript, per file, counted per call (an edit that is undone later still
   *       counts); a call that ended in an error is left out; calls of subagents (`sidechain: true`) are not counted, like the cache clock's sidechain rule. Not git: it works in a folder that is no repository.
   *   sessionEdits.patchOf(sessionId, path) -> string   the unified diff of every counted call on that file, in order.
   *   sessionEdits.pill(counts) -> {text, label}   "+357 −77" (DEC-105 numbers: 925, 5.5k) and "357 lines added, 77 lines removed. Open changes".
   * Complexity: O(transcript) per call, O(1) extra space per file.
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.sessions = Fam.lib.sessions || {};

  const EDIT_TOOLS = Object.freeze(['Edit', 'MultiEdit', 'Write']);
  const MINUS = '−';

  const pathOf = (e) => { const i = e.input || {}; return i.path || i.file_path || e.path || null; };
  const failed = (e) => Boolean(e.error) || e.status === 'failed' || e.status === 'error';
  const counted = (e) => e.type === 'tool' && !e.sidechain && EDIT_TOOLS.includes(e.tool) && !failed(e) && Boolean(pathOf(e));

  function of(sessionId) {
    const chat = Fam.lib.chat;
    const byPath = new Map();
    (Fam.store.get('transcripts.' + sessionId) || []).filter(counted).forEach((e) => {
      const c = chat.editCounts(e);
      const file = byPath.get(pathOf(e)) || { path: pathOf(e), added: 0, removed: 0, calls: 0 };
      file.added += c.added;
      file.removed += c.removed;
      file.calls += 1;
      byPath.set(file.path, file);
    });
    const files = Array.from(byPath.values());
    return {
      files, added: files.reduce((n, f) => n + f.added, 0), removed: files.reduce((n, f) => n + f.removed, 0), calls: files.reduce((n, f) => n + f.calls, 0),
    };
  }

  function patchOf(sessionId, path) {
    const chat = Fam.lib.chat;
    return (Fam.store.get('transcripts.' + sessionId) || []).filter((e) => counted(e) && pathOf(e) === path).map((e) => {
      if (e.diff) return e.diff;
      const input = e.input || {};
      if (e.tool === 'Write') return chat.makeUnifiedDiff('', String(input.content || ''), { a: path, b: path });
      return chat.makeUnifiedDiff(String(input.oldText || ''), String(input.newText || ''), { a: path, b: path });
    }).join('\n');
  }

  function pill(counts) {
    const n = (v) => Fam.format.tokens(v);
    return {
      text: '+' + n(counts.added) + ' ' + MINUS + n(counts.removed),
      label: Fam.format.count(counts.added, 'line') + ' added, ' + Fam.format.count(counts.removed, 'line') + ' removed. Open changes',
    };
  }

  Fam.lib.sessions.sessionEdits = { of, patchOf, pill };
}(window.Fam = window.Fam || {}));
