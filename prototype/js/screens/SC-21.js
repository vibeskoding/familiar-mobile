(function (Fam) {
  'use strict';
  // SC-21 Mention a file (@): a compact popup modal (Addendum V): filter field on top, one-line rows (file icon, name, muted folder path),
  // fuzzy search over the session's folder and the folders added to it, files opened on this phone first. Resolves {path} to the composer.
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const SYMLINK_ICON = 'file-symlink-file';

  function itemOf(entry) {
    const name = Fam.path.basename(entry.shown);
    const folder = entry.shown.includes('/') ? Fam.path.dirname(entry.shown) : '';
    return { id: entry.path, path: entry.path, shown: entry.shown, icon: entry.type === 'symlink' ? SYMLINK_ICON : null, fileName: name, folder: entry.dir, title: Fam.text.safe(name), subtitle: Fam.text.safe(folder) };
  }

  Fam.registerScreen('SC-21', {
    title: 'Mention a file',
    module: 'chat',
    kind: 'sheet',
    headless: true,
    picker: true,
    presentation: DIALOG,
    size: 'sm',
    render(ctx, el) {
      el.removeAttribute('aria-labelledby');
      el.setAttribute('aria-label', 'Mention a file');
      const { fuzzyRank } = Fam.lib.chat.composer.util;
      const items = Fam.lib.chat.composer.filesOf(ctx.params.sessionId).map(itemOf);
      Fam.lib.chat.picker.mount(ctx, ctx.body, {
        label: 'Files',
        placeholder: 'Mention a file…',
        loadingText: 'Listing files…',
        errorText: 'Could not list files. Check the connection and try again.',
        emptyText: 'No file matches',
        search: (query) => fuzzyRank(items, query, (item) => item.shown),
        onPick: (item) => ctx.close({ path: item.path }),
      });
    },
  });
}(window.Fam = window.Fam || {}));
