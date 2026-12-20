/*
 * chat-15: saved responses and session export (owner b20-cmdmenu). Exposes Fam.lib.chat.bookmarks. Store only, no UI.
 *
 *   bookmarks.toggle(sessionId, entryId) -> boolean   saves or removes a response; true when it is now saved.
 *   bookmarks.has(sessionId, entryId)    -> boolean
 *   bookmarks.remove(sessionId, entryId)
 *   bookmarks.list(sessionId?)           -> [{sessionId, entryId, savedAt}] newest first; one session when an id is given.
 *   bookmarks.resolve(bookmark)          -> {bookmark, session, entry} | null   (null when the transcript no longer has it)
 *   bookmarks.firstLine(text)            -> first non-empty line, trimmed and shortened.
 *   bookmarks.exportText(sessionId)      -> plain-text transcript of the session.
 *   bookmarks.exportName(sessionId)      -> file name "<title>-YYYYMMDD.md".
 *   cmdSheet.mount(ctx, {icon, title})   -> {list}  picker-style body for SC-86 / SC-87 (title row with a back button when ctx.params.from is SC-22).
 *
 * Store path: `bookmarks` (array). Subscribe to it to refresh a bookmark icon.
 * Complexity: toggle, has, remove O(b) in the number of bookmarks; list O(b log b); exportText O(transcript).
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const PATH = 'bookmarks';
  const FIRST_LINE_CHARS = 120;
  const MAX_BOOKMARKS = 500;
  const NAME_CHARS = 40;
  const TOOL_DETAIL_CHARS = 100;
  const ROLE_LABEL = { user: 'You', assistant: 'Agent' };

  const all = () => Fam.store.get(PATH) || [];
  const same = (b, sessionId, entryId) => b.sessionId === sessionId && b.entryId === entryId;
  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id) || null;
  const transcriptOf = (id) => Fam.store.get('transcripts.' + id) || [];
  const titleOf = (session) => Fam.text.safe((session && (session.name || session.title)) || 'Session');

  function has(sessionId, entryId) {
    return all().some((b) => same(b, sessionId, entryId));
  }

  function remove(sessionId, entryId) {
    Fam.store.set(PATH, all().filter((b) => !same(b, sessionId, entryId)));
  }

  function toggle(sessionId, entryId) {
    if (has(sessionId, entryId)) { remove(sessionId, entryId); return false; }
    const next = [{ sessionId, entryId, savedAt: Fam.clock.now() }].concat(all()).slice(0, MAX_BOOKMARKS);
    Fam.store.set(PATH, next);
    return true;
  }

  function list(sessionId) {
    const items = all().filter((b) => !sessionId || b.sessionId === sessionId);
    return items.slice().sort((a, b) => b.savedAt - a.savedAt);
  }

  function resolve(bookmark) {
    const entry = transcriptOf(bookmark.sessionId).find((e) => e.id === bookmark.entryId);
    return entry ? { bookmark, session: sessionOf(bookmark.sessionId), entry } : null;
  }

  function firstLine(text) {
    const line = String(text || '').split(/\r?\n/).map((l) => l.trim()).find((l) => l.length > 0) || '';
    return Fam.text.truncate(Fam.text.safe(line.replace(/^[#>*\-\s]+/, '')), FIRST_LINE_CHARS);
  }

  function toolLine(entry) {
    const input = entry.input || {};
    const detail = input.command || input.path || input.pattern || '';
    return '[' + (entry.tool || 'Tool') + (detail ? ': ' + Fam.text.truncate(Fam.text.safe(detail), TOOL_DETAIL_CHARS) : '') + ']';
  }

  /** One transcript entry as plain text; null for entries that carry no readable text. */
  function lineOf(entry) {
    const stamp = entry.ts ? '[' + Fam.format.time(entry.ts) + '] ' : '';
    if (ROLE_LABEL[entry.type]) return stamp + ROLE_LABEL[entry.type] + ': ' + Fam.text.safe(entry.text || '') + (entry.rewound ? ' (rewound)' : '');
    if (entry.type === 'tool' || entry.type === 'subagent') return stamp + (entry.type === 'tool' ? toolLine(entry) : '[Subagent: ' + Fam.text.safe(entry.title || entry.agent || '') + ']');
    if (entry.type === 'system' && entry.text) return stamp + '-- ' + Fam.text.safe(entry.text) + ' --';
    return null;
  }

  function exportText(sessionId) {
    const session = sessionOf(sessionId);
    const lines = transcriptOf(sessionId).map(lineOf).filter((l) => l !== null);
    const head = [titleOf(session), 'Exported from Familiar ' + Fam.format.dateTime(Fam.clock.now()), ''];
    return head.concat(lines.join('\n\n')).join('\n') + '\n';
  }

  function exportName(sessionId) {
    const slug = titleOf(sessionOf(sessionId)).toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, NAME_CHARS) || 'session';
    return slug + '-' + Fam.format.date(Fam.clock.now()).replace(/-/g, '') + '.md';
  }

  /**
   * The body of a picker-style sheet (SC-86, SC-87): a title row (back button when opened from the Command menu, icon, title) over
   * the list host, which is the only scroller. Returns {list}; the sheet is registered with picker: true and a dialog presentation.
   */
  function mountSheet(ctx, spec) {
    const h = Fam.h;
    const back = ctx.params.from === 'SC-22'
      ? Fam.ui.iconButton({ icon: 'chevron-left', label: 'Back to commands', size: 16, onClick: () => ctx.close({ back: true }) })
      : null;
    const list = h('div', { class: 'fam-picker__list chat15-host' });
    ctx.body.append(h('div', { class: 'fam-picker' },
      h('div', { class: 'fam-picker__title chat15-title' }, back, Fam.icon(spec.icon, { size: 16 }), h('span', null, spec.title)), list));
    ctx.setTitle(spec.title);
    return { list };
  }

  Fam.lib.chat.bookmarks = { toggle, has, remove, list, resolve, firstLine, exportText, exportName };
  Fam.lib.chat.cmdSheet = { mount: mountSheet };
}(window.Fam = window.Fam || {}));
