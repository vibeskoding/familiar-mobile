(function (Fam) {
  'use strict';
  const h = Fam.h;
  const RESTORE_MS = 1200;
  const SKELETON_ROWS = 3;
  const FORCE_PATH = 'ui.forceState';
  const UNREADABLE = 'Manifest unreadable';
  const CONFLICT = 'A session with this id exists again. Remove the newer one first.';

  const A = () => Fam.lib.sessions.actions;
  const S = () => Fam.lib.sessions;
  const read = (path) => Fam.store.get(path);
  const computerOf = (entry) => (read('computers') || []).find((c) => c.id === entry.computerId);
  const titleOf = (entry) => Fam.text.safe(entry.title || 'Untitled session');

  /** Why an entry cannot be restored now, or ''. Unreadable manifest first, then connection, then an id conflict. */
  function blockedReason(entry) {
    if (entry.manifest !== 'ok') return UNREADABLE;
    const computer = computerOf(entry);
    if (A().isOffline(computer)) return 'Needs a connection to ' + computer.name;
    return (read('sessions') || []).some((s) => s.id === (entry.sessionId || entry.id)) ? CONFLICT : '';
  }

  /** Items the confirm sheet lists: the entry's own count, named like a deletion plan. */
  function itemsOf(entry) {
    const base = entry.session || { kind: 'background', cwd: entry.folder, sessionId: entry.sessionId || entry.id };
    return A().planOf(base).slice(0, entry.items);
  }

  const isOfflineEntry = (entry) => A().isOffline(computerOf(entry));

  function entryRow(entry, onPick) {
    const reason = blockedReason(entry);
    const stamp = S().localStamp(entry.deletedAt);
    const place = Fam.text.safe(S().shortPath(entry.folder || '', entry.computerId));
    const details = h('span', { title: 'Deleted ' + stamp }, place + ' · ' + Fam.format.age(entry.deletedAt) + ' · ' + entry.items + ' items');
    const offline = isOfflineEntry(entry);
    const row = Fam.ui.listRow({
      leading: Fam.icon(offline ? 'debug-disconnect' : reason ? 'warning' : 'trash', { size: 16 }),
      title: titleOf(entry),
      subtitle: reason ? h('span', { class: offline ? 'sc57-muted' : 'sc57-reason' }, reason) : details,
      onClick: reason ? null : () => onPick(entry),
      trailing: reason ? null : Fam.ui.iconButton({ icon: 'discard', label: 'Restore "' + titleOf(entry) + '"', onClick: () => onPick(entry) }),
    });
    if (reason) row.setAttribute('aria-disabled', 'true');
    return row;
  }

  function confirmBody(entry) {
    return h('div', { class: 'sc57-confirm' },
      h('p', { class: 'sc57-lead' }, 'Puts these ' + Fam.format.count(entry.items, 'item') + ' back on ' + ((computerOf(entry) || {}).name || 'the computer') + ':'),
      h('ul', { class: 'sc57-items' }, itemsOf(entry).map((item) => h('li', null, h('span', null, item.label), h('code', { class: 'sc57-path' }, Fam.text.safe(item.path))))));
  }

  Fam.registerScreen('SC-57', {
    title: 'Restore deleted session',
    module: 'sessions',
    slot: 'list',
    dest: 'inbox',
    render(ctx) {
      const host = h('div', { class: 'sc57' });
      ctx.body.append(host);

      function retry() { Fam.store.set(FORCE_PATH, 'auto'); }

      function restore(entry) {
        const key = entry.sessionId || entry.id;
        ctx.announce('Restoring ' + titleOf(entry), 'polite');
        // Not ctx.after: the restore completes even when the user leaves this screen meanwhile.
        Fam.clock.after(RESTORE_MS, () => {
          const result = A().restoreFromTrash(entry.id);
          const snackbar = Fam.lib.system.snackbar;
          if (!result.ok) { snackbar.show({ text: 'Not restored: ' + result.reason, tone: 'error' }); return; }
          Fam.store.set('ui.restoredSession', { id: key, at: Fam.clock.now() });
          snackbar.show({ text: 'Restored "' + titleOf(entry) + '"', tone: 'success', action: { label: 'Show', onClick: () => Fam.router.show('SC-15', { sessionId: key }) } });
        });
      }

      function pick(entry) {
        Fam.ui.sheet({
          title: 'Restore "' + titleOf(entry) + '"?', body: h('div', { dataset: { screen: 'SC-57' } }, confirmBody(entry)), size: 'md',
          actions: [{ label: 'Cancel', variant: 'text', autofocus: true }, { label: 'Restore', variant: 'filled', onClick: () => restore(entry) }],
        });
      }

      function groups(entries) {
        const computers = read('computers') || [];
        const several = computers.length > 1;
        return computers.map((c) => ({ c, rows: entries.filter((e) => e.computerId === c.id) })).filter((g) => g.rows.length).map((g) => h('section', { class: 'sc57-group' },
          several ? h('h2', { class: 'sc57-heading' }, Fam.icon('vm', { size: 16 }), Fam.text.safe(g.c.name)) : null,
          Fam.ui.list({ ariaLabel: 'Deleted sessions' + (several ? ' on ' + Fam.text.safe(g.c.name) : ''), items: g.rows.map((e) => entryRow(e, pick)) })));
      }

      function paint() {
        const force = read(FORCE_PATH) || 'auto';
        const entries = read('trash') || [];
        if (force === 'loading') { host.replaceChildren(Fam.ui.skeleton({ rows: SKELETON_ROWS })); return; }
        if (force === 'error') {
          host.replaceChildren(Fam.ui.emptyState({ icon: 'error', title: 'Could not read the trash', text: 'The trash folder did not answer. Try again.', actions: [{ label: 'Retry', variant: 'filled', onClick: retry }] }));
          return;
        }
        if (force === 'empty' || !entries.length) {
          host.replaceChildren(Fam.ui.emptyState({ icon: 'trash', title: 'Trash is empty', text: 'Deleted sessions show up here.' }));
          return;
        }
        host.replaceChildren(...groups(entries));
      }

      ctx.subscribe('trash', paint);
      ctx.subscribe('sessions', paint);
      ctx.subscribe('computers', paint);
      ctx.subscribe(FORCE_PATH, paint);
      paint();
    },
  });
}(window.Fam = window.Fam || {}));
