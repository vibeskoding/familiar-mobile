/*
 * SC-86 Bookmarks (owner b20-cmdmenu, addendum T5; list rebuilt for "owner feedback 2026-12-22", feature 1): the responses saved with the
 * bookmark button, newest first. A row shows the first line of the response, the session and the time of the response. Tapping a row opens
 * that session and scrolls to the response (chat-15 `bookmarks.open`); the end button removes the bookmark with a snackbar Undo that
 * restores it in place. Phone-local data only (DEC-109): the text is resolved from the transcript, and a response that is gone reads
 * "Response no longer available" (the row can still be removed).
 *
 * Params: sessionId? (the session the screen was opened from: the list starts on "This session" with a switch to "All sessions"; without
 * it the list is global), from? ('SC-22' adds a back button). Entry points: session app bar ⋮ > Bookmarks, Command menu > Session >
 * Bookmarks, Sessions header ⋮ > Bookmarks (global). States: content, empty (no bookmarks / none in this session), response gone.
 * One scroller (the list host). Complexity: O(b) rows per redraw, one transcript pass per bookmarked session.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;

  const SCOPE = Object.freeze({ SESSION: 'session', ALL: 'all' });
  const SCOPE_OPTIONS = Object.freeze([
    { value: SCOPE.SESSION, label: 'This session', icon: 'comment' },
    { value: SCOPE.ALL, label: 'All sessions', icon: 'list-tree' },
  ]);
  const COPY = Object.freeze({
    gone: 'Response no longer available',
    goneSession: 'Session no longer available',
    removed: 'Bookmark removed',
    emptyTitle: 'No saved responses',
    emptyText: 'Tap the bookmark under a response to keep it here.',
    emptySessionTitle: 'No saved responses in this session',
    showAll: 'Show all sessions',
  });

  const sessionTitle = (session) => (session ? Fam.text.safe(session.name || session.title) : COPY.goneSession);

  function removeBookmark(ctx, row) {
    const bookmarks = Fam.lib.chat.bookmarks;
    bookmarks.remove(row.bookmark.sessionId, row.bookmark.entryId);
    ctx.announce(COPY.removed, 'polite');
    Fam.ui.toast({ text: COPY.removed, action: { label: 'Undo', onClick: () => bookmarks.restore(row.bookmark) } });
  }

  function rowOf(ctx, row, onRemove) {
    const bookmarks = Fam.lib.chat.bookmarks;
    const line = row.available ? (row.line || 'Response') : COPY.gone;
    const where = sessionTitle(row.session);
    const stamp = bookmarks.stampOf(row.available ? row.entry.ts : row.bookmark.savedAt);
    const remove = Fam.ui.iconButton({ icon: 'close', label: 'Remove bookmark: ' + line, onClick: () => onRemove(row) });
    const open = row.session ? () => { ctx.close(); bookmarks.open(row.bookmark.sessionId, row.bookmark.entryId); } : null;
    const item = Fam.ui.listRow({
      icon: row.available ? 'bookmark' : 'info', title: line,
      subtitle: h('span', { class: 'sc86__sub' }, h('span', { class: 'sc86__where' }, where), h('span', { class: 'sc86__stamp' }, ' \u00B7 ' + stamp)),
      ariaLabel: line + ', ' + where + ', ' + stamp, onClick: open, trailing: remove,
    });
    item.classList.toggle('sc86__gone', !row.available);
    return item;
  }

  function emptyOf(scoped, hasOthers, showAll) {
    return Fam.ui.emptyState({
      icon: 'bookmark', title: scoped ? COPY.emptySessionTitle : COPY.emptyTitle, text: COPY.emptyText,
      actions: scoped && hasOthers ? [{ label: COPY.showAll, onClick: showAll }] : [],
    });
  }

  function render(ctx) {
    const bookmarks = Fam.lib.chat.bookmarks;
    const sessionId = ctx.params.sessionId || null;
    let scope = sessionId ? SCOPE.SESSION : SCOPE.ALL;
    const select = sessionId ? Fam.ui.select({
      label: 'Show', options: SCOPE_OPTIONS, value: scope, onChange: (value) => { scope = value; draw(); },
    }) : null;
    const host = Fam.lib.chat.cmdSheet.mount(ctx, { icon: 'bookmark', title: 'Bookmarks', trailing: select && select.el }).list;

    // After a removal the focus moves to the row that took its place (or the one before it), so a keyboard user can keep removing.
    let focusAfter;
    const onRemove = (row) => {
      focusAfter = rows().findIndex((r) => r.bookmark.sessionId === row.bookmark.sessionId && r.bookmark.entryId === row.bookmark.entryId);
      removeBookmark(ctx, row);
    };
    const rows = () => bookmarks.rows(scope === SCOPE.SESSION ? sessionId : null);

    function draw() {
      const list = rows();
      const index = focusAfter;
      focusAfter = undefined;
      Fam.clear(host);
      if (!list.length) {
        host.append(emptyOf(scope === SCOPE.SESSION, bookmarks.list().length > 0, () => { scope = SCOPE.ALL; select.set(SCOPE.ALL); draw(); }));
        return;
      }
      host.append(h('ul', { class: 'sc86__list', role: 'list', 'aria-label': 'Saved responses' }, list.map((r) => rowOf(ctx, r, onRemove))));
      if (index !== undefined) {
        const buttons = host.querySelectorAll('.fam-row__trail button');
        const next = buttons[Math.min(index, buttons.length - 1)];
        if (next) next.focus({ preventScroll: true });
      }
    }

    ctx.subscribe('bookmarks', draw);
    draw();
  }

  Fam.registerScreen('SC-86', {
    title: 'Bookmarks', module: 'chat', kind: 'sheet', size: 'pmd', headless: true, picker: true,
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    render,
  });
}(window.Fam = window.Fam || {}));
