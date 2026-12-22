/*
 * SC-87 Export session (owner b20-cmdmenu, addendum T1): the session as plain text (chat-15 exportText). Two actions: Copy as text
 * and Save as .md (the system save picker when the browser has one, else a download named after the session). No share-out
 * from the app (decision #71, DEC-14).
 * Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const MARKDOWN_TYPE = 'text/markdown;charset=utf-8';
  const byteLength = (text) => new TextEncoder().encode(text).length;

  function copy(text) {
    const ops = Fam.lib.files && Fam.lib.files.fileOps;
    const done = ops && ops.copyText ? ops.copyText(text) : Promise.resolve(false);
    return done.then((ok) => Fam.ui.toast({ text: ok ? 'Copied' : 'Could not copy here. Try Save as .md.' }));
  }

  function download(name, text) {
    const url = URL.createObjectURL(new Blob([text], { type: MARKDOWN_TYPE }));
    const link = h('a', { href: url, download: name });
    document.body.append(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  }

  async function saveWithPicker(name, text) {
    const handle = await window.showSaveFilePicker({ suggestedName: name, types: [{ description: 'Markdown', accept: { 'text/markdown': ['.md'] } }] });
    const writable = await handle.createWritable();
    await writable.write(text);
    await writable.close();
  }

  /** Save as .md: the system save picker when the browser has one (a cancelled picker saves nothing), else a download. */
  async function save(name, text) {
    try {
      if (typeof window.showSaveFilePicker === 'function') await saveWithPicker(name, text);
      else download(name, text);
    } catch (error) {
      if (error && error.name === 'AbortError') return;
      Fam.ui.toast({ text: 'Could not save the file' });
      return;
    }
    Fam.ui.toast({ text: 'Saved ' + name });
  }

  function render(ctx) {
    const { sessionId } = ctx.params;
    const bookmarks = Fam.lib.chat.bookmarks;
    const text = bookmarks.exportText(sessionId);
    const name = bookmarks.exportName(sessionId);
    const host = Fam.lib.chat.cmdSheet.mount(ctx, { icon: 'export', title: 'Export session' }).list;
    const act = (fn) => () => { fn(); };
    const menu = Fam.ui.menuList([
      { label: 'Copy as text', icon: 'copy', onClick: act(() => copy(text)) },
      { label: 'Save as .md', icon: 'save', onClick: act(() => save(name, text)) },
    ], { label: 'Export', onPick: () => ctx.close() });
    host.append(
      h('p', { class: 'sc87__summary' }, Fam.format.bytes(byteLength(text)) + ' of plain text \u00B7 ' + name),
      menu.el);
  }

  Fam.registerScreen('SC-87', {
    title: 'Export session', module: 'chat', kind: 'sheet', size: 'pmd', headless: true, picker: true,
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    render,
  });
}(window.Fam = window.Fam || {}));
