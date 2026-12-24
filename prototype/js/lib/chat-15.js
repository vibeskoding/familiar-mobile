/*
 * chat-15: saved responses and session export (owner b20-cmdmenu). Exposes Fam.lib.chat.bookmarks. Store only, no UI.
 *
 *   bookmarks.toggle(sessionId, entryId) -> boolean   saves or removes a response; true when it is now saved.
 *   bookmarks.has(sessionId, entryId)    -> boolean
 *   bookmarks.remove(sessionId, entryId)
 *   bookmarks.list(sessionId?)           -> [{sessionId, entryId, savedAt}] newest first; one session when an id is given.
 *   bookmarks.resolve(bookmark)          -> {bookmark, session, entry} | null   (null when the transcript no longer has it)
 *   bookmarks.rows(sessionId?)           -> [{bookmark, session|null, entry|null, line, available}] newest first, one session when an id is
 *                                           given. Nothing but {sessionId, entryId, savedAt} is stored (DEC-109): `line` is resolved from the
 *                                           transcript, "" when the response is gone (available false), session null when the session is gone.
 *   bookmarks.restore(bookmark)          re-inserts a removed bookmark with its original savedAt (the Undo of SC-86).
 *   bookmarks.stampOf(ts)                "hh:mm" today, "yyyy-mm-dd hh:mm" on another day.
 *   bookmarks.open(sessionId, entryId)   opens the session and scrolls to the response (store flag `ui.chatJump`, read by SC-15).
 *   bookmarks.firstLine(text)            -> first non-empty line, trimmed and shortened.
 *   bookmarks.exportText(sessionId)      -> plain-text transcript of the session.
 *   bookmarks.exportName(sessionId)      -> file name "<title>-YYYYMMDD.md".
 *   cmdSheet.mount(ctx, {icon, title, trailing?}) -> {list}  picker-style body for SC-86 / SC-87 (title row with a back button when ctx.params.from is SC-22).
 *
 * No count limit and nothing is dropped silently (DEC-150). Store path: `bookmarks` (array). Subscribe to it to refresh a bookmark icon.
 * Complexity: toggle, has, remove O(b) in the number of bookmarks; list O(b log b); exportText O(transcript).
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const PATH = 'bookmarks';
  const FIRST_LINE_CHARS = 120;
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
    const next = [{ sessionId, entryId, savedAt: Fam.clock.now() }].concat(all());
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

  /** Re-inserts a removed bookmark; a bookmark that is already saved stays as it is. O(b log b). */
  function restore(bookmark) {
    if (has(bookmark.sessionId, bookmark.entryId)) return;
    Fam.store.set(PATH, all().concat([{ sessionId: bookmark.sessionId, entryId: bookmark.entryId, savedAt: bookmark.savedAt }]).sort((a, b) => b.savedAt - a.savedAt));
  }

  const sameDay = (a, b) => Fam.format.date(a) === Fam.format.date(b);
  const stampOf = (ts) => (sameDay(ts, Fam.clock.now()) ? Fam.format.time(ts) : Fam.format.dateTime(ts));

  function firstLine(text) {
    const line = String(text || '').split(/\r?\n/).map((l) => l.trim()).find((l) => l.length > 0) || '';
    return Fam.text.truncate(Fam.text.prose(line.replace(/^[#>*\-\s]+/, '')), FIRST_LINE_CHARS);
  }

  /** The rows of the bookmark list. O(b * transcript) with one pass per bookmarked session. */
  function rows(sessionId) {
    const entriesOf = new Map();
    const entryFor = (b) => {
      if (!entriesOf.has(b.sessionId)) entriesOf.set(b.sessionId, new Map(transcriptOf(b.sessionId).map((e) => [e.id, e])));
      return entriesOf.get(b.sessionId).get(b.entryId) || null;
    };
    return list(sessionId).map((bookmark) => {
      const entry = entryFor(bookmark);
      return { bookmark, session: sessionOf(bookmark.sessionId), entry, line: entry ? firstLine(entry.text) : '', available: Boolean(entry) };
    });
  }

  function open(sessionId, entryId) {
    Fam.store.set('ui.chatJump', { sessionId, entryId });
    Fam.router.go('#/session/' + sessionId + '/chat');
  }

  function toolLine(entry) {
    const input = entry.input || {};
    const detail = input.command || input.path || input.pattern || '';
    return '[' + Fam.lib.chat.cards.escapeText(entry.tool || 'Tool') + (detail ? ': ' + Fam.text.truncate(Fam.lib.chat.cards.escapeText(detail), TOOL_DETAIL_CHARS) : '') + ']';
  }

  /** One transcript entry as plain text; null for entries that carry no readable text. */
  function lineOf(entry) {
    const stamp = entry.ts ? '[' + Fam.format.time(entry.ts) + '] ' : '';
    if (ROLE_LABEL[entry.type]) return stamp + ROLE_LABEL[entry.type] + ': ' + Fam.text.prose(entry.text || '') + (entry.rewound ? ' (rewound)' : '');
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
      h('div', { class: 'fam-picker__title chat15-title' }, back, Fam.icon(spec.icon, { size: 16 }), h('span', null, spec.title), spec.trailing ? h('span', { class: 'chat15-title__end' }, spec.trailing) : null), list));
    ctx.setTitle(spec.title);
    return { list };
  }

  // Seed: four saved responses across sessions (newest first in the list) and one whose response is gone, so SC-86 shows every row kind.
  const SEED_MINUTE_MS = 60000;
  const SEED_HOUR_MS = 60 * SEED_MINUTE_MS;
  const SEED_DAY_MS = 24 * SEED_HOUR_MS;
  Fam.data.extend('bookmarks', [
    { sessionId: 's13', entryId: 'e-tbl-a1', savedAt: Fam.data.base - 25 * SEED_MINUTE_MS },
    { sessionId: 's12', entryId: 'e53', savedAt: Fam.data.base - 3 * SEED_HOUR_MS },
    { sessionId: 's08', entryId: 'e48', savedAt: Fam.data.base - 2 * SEED_DAY_MS },
    { sessionId: 's09', entryId: 'e-gone-1', savedAt: Fam.data.base - 4 * SEED_DAY_MS },
  ]);

  // The glyph of the sidebar entry (Material Symbols "bookmarks", Outlined 400, Apache-2.0, same source as core/icons-data.js). Added here at load
  // because that file is generated and shared; a regeneration that lists the name makes this block redundant. Callers use Fam.icon('bookmarks').
  const BOOKMARKS_GLYPH = '<path d="M160-80v-581q0-24.75 17.63-42.38Q195.25-721 220-721h360q24.75 0 42.38 17.62Q640-685.75 640-661v581L400-199 160-80Zm60-97 180-89 180 89v-484H220v484Zm520-62v-582H284v-60h456q24.75 0 42.38 17.62Q800-845.75 800-821v582h-60ZM220-661h360-360Z"/>';
  const GLYPH_BOX = '0 -960 960 960';
  if (Fam.iconData && !Fam.iconData.bookmarks) {
    Fam.iconData = Object.freeze(Object.assign({}, Fam.iconData, { bookmarks: BOOKMARKS_GLYPH }));
    Fam.iconBox = Object.freeze(Object.assign({}, Fam.iconBox, { bookmarks: GLYPH_BOX }));
  }

  Fam.lib.chat.bookmarks = { toggle, has, remove, restore, list, rows, resolve, stampOf, open, firstLine, exportText, exportName };
  Fam.lib.chat.cmdSheet = { mount: mountSheet };
}(window.Fam = window.Fam || {}));
