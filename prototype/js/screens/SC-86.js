/*
 * SC-86 Bookmarks (owner b20-cmdmenu, addendum T5): the responses saved with the bookmark button, newest first. A row shows the
 * first line, the session and the time of the response; tapping it opens that session and scrolls to the response (bus
 * `chat:scrollto`); the end button removes the bookmark (snackbar with Undo). Params: sessionId? (the session the menu was opened from).
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;

  function jump(ctx, resolved) {
    const { sessionId, entryId } = resolved.bookmark;
    ctx.close();
    if (sessionId !== ctx.params.sessionId) Fam.router.go('#/session/' + sessionId + '/chat');
    Fam.bus.emit('chat:scrollto', { sessionId, entryId });
  }

  function rowOf(ctx, resolved) {
    const bookmarks = Fam.lib.chat.bookmarks;
    const { bookmark, session, entry } = resolved;
    const line = bookmarks.firstLine(entry.text) || 'Response';
    const title = Fam.text.safe((session && (session.name || session.title)) || 'Session');
    const remove = Fam.ui.iconButton({
      icon: 'close', label: 'Remove bookmark: ' + line,
      onClick: () => {
        bookmarks.remove(bookmark.sessionId, bookmark.entryId);
        ctx.announce('Bookmark removed', 'polite');
        Fam.ui.toast({ text: 'Bookmark removed', action: { label: 'Undo', onClick: () => bookmarks.toggle(bookmark.sessionId, bookmark.entryId) } });
      },
    });
    return Fam.ui.listRow({
      icon: 'bookmark', title: line, subtitle: title + ' \u00B7 ' + Fam.format.time(entry.ts), ariaLabel: line + ', ' + title,
      onClick: () => jump(ctx, resolved), trailing: remove,
    });
  }

  function render(ctx) {
    const bookmarks = Fam.lib.chat.bookmarks;
    const host = Fam.lib.chat.cmdSheet.mount(ctx, { icon: 'bookmark', title: 'Bookmarks' }).list;

    function draw() {
      const rows = bookmarks.list().map(bookmarks.resolve).filter(Boolean);
      Fam.clear(host);
      if (!rows.length) {
        host.append(Fam.ui.emptyState({ icon: 'bookmark', title: 'No saved responses', text: 'Tap the bookmark under a response to keep it here.' }));
        return;
      }
      host.append(h('ul', { class: 'sc86__list', role: 'list', 'aria-label': 'Saved responses' }, rows.map((r) => rowOf(ctx, r))));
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
