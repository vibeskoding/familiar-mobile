(function (Fam) {
  'use strict';
  // SC-03 Import from ssh_config (sheet). Params: {file} = the file object chosen in SC-79 {name, size, content}.
  // Resolves (ctx.close) with the array of selected entries {alias, host, port, user, ignored}, or undefined on cancel.
  const h = Fam.h;
  const ROW_ICON_PX = 16;
  const T = Object.freeze({
    title: 'Import from ssh_config',
    importLabel: 'Import',
    cancel: 'Cancel',
    emptyTitle: 'No entries found',
    emptyText: 'This file has no Host entries Familiar can read.',
    tooLargeTitle: 'File too large',
    truncated: 'Only the first 200 entries are listed.',
    selectAll: 'Select all',
  });
  const tooLargeText = (max) => 'File too large (over ' + Fam.format.bytes(max) + ')';
  const existingAddress = (entry) => (Fam.store.get('computers') || []).find((c) => c.addresses.some((a) => a.host === entry.host && String(a.port) === String(entry.port)));

  function rowText(entry, duplicate) {
    const notes = [];
    if (entry.problem) notes.push(entry.problem);
    if (duplicate) notes.push('Already on this phone as ' + Fam.text.safe(duplicate.name));
    if (entry.ignored.length) notes.push('Ignored: ' + entry.ignored.join(', '));
    return notes.join(' · ');
  }

  function buildList(entries, onChange) {
    const rows = entries.map((entry) => {
      const duplicate = existingAddress(entry);
      const label = [entry.alias, entry.host, entry.user || '-', entry.port].map((p) => Fam.text.safe(p)).join(' · ');
      const row = Fam.ui.checkboxRow({ label, text: rowText(entry, duplicate), checked: !entry.problem && !duplicate, onChange });
      row.input.disabled = Boolean(entry.problem);
      row.el.prepend(Fam.icon('server', { size: ROW_ICON_PX }));
      return { entry, row };
    });
    const el = h('div', { class: 'sc03-list', role: 'group', 'aria-label': 'Entries to import' }, rows.map((r) => r.row.el));
    return { el, rows };
  }

  Fam.registerScreen('SC-03', {
    title: T.title,
    module: 'system',
    kind: 'sheet',
    size: 'md',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'side-sheet', large: 'side-sheet' },
    render(ctx, el) {
      const o = Fam.lib.system.onboarding;
      o.bindLayout(ctx, el);
      const file = ctx.params.file || o.sampleFiles()[0];
      ctx.setSubtitle(Fam.text.safe(file.name));
      const cancel = Fam.ui.button({ label: T.cancel, variant: 'text', onClick: () => ctx.close(undefined) });
      const importBtn = Fam.ui.button({ label: T.importLabel, variant: 'filled', disabled: true, onClick: () => ctx.close(selected()) });
      ctx.dock.append(h('div', { class: 'fam-onb-actions fam-onb-actions--end' }, cancel, importBtn));
      let list = null;
      const selected = () => list.rows.filter((r) => r.row.value()).map((r) => r.entry);
      const refresh = () => {
        const n = selected().length;
        importBtn.querySelector('.fam-btn__label').textContent = T.importLabel + ' (' + n + ')';
        importBtn.disabled = n === 0;
      };

      if (file.size > o.sshConfig.MAX_BYTES) {
        ctx.body.append(Fam.ui.banner({ tone: 'error', title: T.tooLargeTitle, text: tooLargeText(o.sshConfig.MAX_BYTES) }));
        return;
      }
      const parsed = o.sshConfig.isBinary(file.content) ? { entries: [], truncated: false } : o.sshConfig.parse(file.content);
      if (!parsed.entries.length) {
        ctx.body.append(Fam.ui.emptyState({ icon: 'file-text', title: T.emptyTitle, text: T.emptyText }));
        return;
      }
      list = buildList(parsed.entries, refresh);
      ctx.body.append(h('div', { class: 'sc03-body' },
        parsed.truncated ? Fam.ui.banner({ tone: 'info', title: T.truncated }) : null,
        Fam.ui.button({ label: T.selectAll, variant: 'text', onClick: selectAll }), list.el));
      ctx.listen(el, 'keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'a' && !e.target.closest('input[type="text"], textarea')) { e.preventDefault(); selectAll(); }
      });
      function selectAll() {
        list.rows.forEach((r) => { if (!r.entry.problem) r.row.set(true); });
        refresh();
      }
      refresh();
    },
  });
}(window.Fam = window.Fam || {}));
