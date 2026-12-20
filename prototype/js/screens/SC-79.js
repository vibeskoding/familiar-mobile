(function (Fam) {
  'use strict';
  // SC-79 Save to phone / open file: a simulated Android system file picker (kind overlay, no app bar actions).
  // Save mode:  Fam.ui.open('SC-79', {mode:'save', fileName, sizeBytes, mime, folder?}).closed
  //             -> {saved:true, fileName, folder} (the name may differ: a taken name gets " (1)"), or a falsy value on cancel.
  // Open mode:  Fam.ui.open('SC-79', {mode:'open', title?, files:[{id, name, size, modified, ...}]}).closed
  //             -> the chosen object from `files`, or null on cancel. The picker never reads file content.
  const h = Fam.h;
  const phone = () => Fam.lib.files.phone;
  const DEFAULT_FOLDER = 'Downloads';
  const NO_FILES_TEXT = 'No files in this folder.';

  const fileIcon = (name) => (/\.(png|jpe?g|gif|webp|heic)$/i.test(name) ? 'file-media' : /\.pdf$/i.test(name) ? 'file-pdf' : 'file');
  const metaOf = (sizeBytes, ts) => Fam.format.bytes(sizeBytes) + ' · ' + Fam.format.date(ts);

  const header = (title) => h('header', { class: 'sc79-bar' }, h('h2', { class: 'sc79-title' }, title));

  function row(file, onClick) {
    return Fam.ui.listRow({
      leading: Fam.icon(fileIcon(file.name), { size: 20 }), title: Fam.text.safe(file.name),
      subtitle: metaOf(file.sizeBytes, file.modifiedTs), onClick,
    });
  }

  function renderList(listHost, items, emptyText) {
    Fam.clear(listHost);
    listHost.append(items.length
      ? Fam.ui.list({ items, ariaLabel: 'Files' })
      : h('p', { class: 'sc79-empty' }, emptyText));
  }

  // ---- open mode: the caller supplies the files --------------------------------------------------------------------
  function renderOpen(ctx) {
    const files = ctx.params.files || [];
    const listHost = h('div', { class: 'sc79-list' });
    const items = files.map((f) => Fam.ui.listRow({
      leading: Fam.icon(fileIcon(f.name), { size: 20 }), title: Fam.text.safe(f.name), subtitle: metaOf(f.size, f.modified),
      onClick: () => ctx.close(f),
    }));
    renderList(listHost, items, NO_FILES_TEXT);
    ctx.body.append(header(ctx.params.title || 'Open file'), listHost);
    ctx.dock.append(Fam.ui.button({ label: 'Cancel', variant: 'text', onClick: () => ctx.close(null) }));
  }

  // ---- save mode ----------------------------------------------------------------------------------------------------
  function renderSave(ctx) {
    const p = ctx.params;
    const state = { folder: phone().FOLDERS.indexOf(p.folder) >= 0 ? p.folder : DEFAULT_FOLDER };
    const listHost = h('div', { class: 'sc79-list' });
    const note = h('p', { class: 'sc79-note', role: 'status' });
    let touched = false; // the name error shows after the first edit or a Save attempt, not on open
    const nameField = Fam.ui.textField({ label: 'File name', value: p.fileName || '', onInput: () => { touched = true; refresh(); }, onSubmit: () => save() });
    const saveButton = Fam.ui.button({ label: 'Save', variant: 'filled', onClick: () => save() });

    function refresh() {
      const name = nameField.value();
      const error = phone().validateName(name);
      if (touched) nameField.setError(error);
      saveButton.disabled = Boolean(error);
      const unique = error ? name : phone().uniqueName(state.folder, name);
      note.textContent = !error && unique !== name ? name + ' already exists in ' + state.folder + '. It will be saved as ' + unique + '.' : '';
      renderList(listHost, phone().list(state.folder).map((f) => row(f)), NO_FILES_TEXT);
    }

    function save() {
      touched = true;
      if (phone().validateName(nameField.value())) { refresh(); return; }
      const fileName = phone().uniqueName(state.folder, nameField.value());
      phone().save(state.folder, { name: fileName, sizeBytes: p.sizeBytes || 0, mime: p.mime });
      ctx.close({ saved: true, fileName, folder: state.folder });
    }

    const tabs = Fam.ui.tabs({
      label: 'Storage location', value: state.folder, items: phone().FOLDERS.map((f) => ({ id: f, label: f })),
      onChange: (folder) => { state.folder = folder; refresh(); },
    });
    ctx.body.append(header('Save to phone'), tabs, listHost);
    ctx.dock.append(nameField.el, note, h('div', { class: 'sc79-actions' },
      Fam.ui.button({ label: 'Cancel', variant: 'text', onClick: () => ctx.close(null) }), saveButton));
    nameField.input.dataset.autofocus = '';
    const stemLength = phone().splitExtension(nameField.value())[0].length;
    nameField.input.setSelectionRange(0, stemLength);
    refresh();
  }

  Fam.registerScreen('SC-79', {
    title: (params) => (params && params.mode === 'open' ? 'Open file' : 'Save to phone'),
    module: 'files',
    kind: 'overlay',
    render(ctx) {
      if (ctx.params.mode === 'open') renderOpen(ctx); else renderSave(ctx);
    },
  });
}(window.Fam = window.Fam || {}));
