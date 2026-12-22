(function (Fam) {
  'use strict';
  // SC-21 Mention a file (@): a compact popup modal (Addendum V): filter field on top, one-line rows (file icon, name, muted folder path),
  // fuzzy search over the session's project, recent first. Resolves {path} to the composer.
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const SYMLINK_ICON = 'file-symlink-file';

  function itemOf(node) {
    const dir = node.path.includes('/') ? Fam.path.dirname(node.path) : '';
    return { id: node.path, path: node.path, icon: node.type === 'symlink' ? SYMLINK_ICON : null, fileName: Fam.path.basename(node.path), title: Fam.text.safe(Fam.path.basename(node.path)), subtitle: Fam.text.safe(dir) };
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
        search: (query) => fuzzyRank(items, query, (item) => item.path),
        onPick: (item) => ctx.close({ path: item.path }),
      });
    },
  });
}(window.Fam = window.Fam || {}));
