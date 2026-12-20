(function (Fam) {
  'use strict';
  const UNGROUPED_VALUE = '';
  const UNGROUPED_LABEL = 'Ungrouped';
  const UNGROUPED_ICON = 'list-flat';
  const GROUP_ICON = 'layers';
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const FILTER_MIN_CHOICES = 8; // the filter field only pays off on a long list

  // A compact picker modal (Addendum V): one-line rows, a check on the current group, "New group…" last.
  Fam.registerScreen('SC-78', {
    title: 'Move to group',
    module: 'sessions',
    kind: 'sheet',
    headless: true,
    picker: true,
    presentation: DIALOG,
    size: 'sm',
    render(ctx) {
      const L = Fam.lib.sessions;
      const A = L.actions;
      const sessionId = ctx.params.sessionId;
      const session = (ctx.store.get('sessions') || []).find((s) => s.id === sessionId);
      const groups = ctx.store.get('groups') || [];
      const label = session ? L.labelOf(session) : '';
      const currentId = (session && session.groupId) || UNGROUPED_VALUE;

      function moveTo(groupId, name) {
        const result = A.setGroup(sessionId, groupId === UNGROUPED_VALUE ? null : groupId);
        if (result && result.ok === false) return;
        Fam.ui.toast({ text: 'Moved "' + label + '" to ' + name });
        ctx.announce('Moved to ' + name, 'polite');
      }

      // The group that SC-54 creates is the last one; the session goes there.
      function newGroup() {
        const before = (Fam.store.get('groups') || []).length;
        Fam.ui.open('SC-54', { mode: 'group-new' }).closed.then((created) => {
          const after = Fam.store.get('groups') || [];
          if (!created || after.length <= before) return;
          const added = after[after.length - 1];
          moveTo(added.id, Fam.text.safe(added.name));
        });
      }

      const choices = [{ value: UNGROUPED_VALUE, name: UNGROUPED_LABEL, icon: UNGROUPED_ICON }]
        .concat(groups.map((g) => ({ value: g.id, name: Fam.text.safe(g.name), icon: GROUP_ICON })))
        .map((c) => ({ label: c.name, icon: c.icon, checked: c.value === currentId, onClick: () => moveTo(c.value, c.name) }));
      const items = choices.concat([{ separator: true }, { label: 'New group…', icon: 'add', onClick: newGroup }]);
      const filter = items.length > FILTER_MIN_CHOICES;
      const body = Fam.ui.pickerBody({ title: 'Move to group', icon: GROUP_ICON, items, filter, placeholder: 'Find a group', onPick: () => ctx.close() });
      ctx.body.append(body.el);
      if (!filter) body.focusFirst();
    },
  });
})(window.Fam = window.Fam || {});
