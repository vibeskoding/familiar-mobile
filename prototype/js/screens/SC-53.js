(function (Fam) {
  'use strict';
  const POPOVER = Object.freeze({ compact: 'popover', medium: 'popover', expanded: 'popover', large: 'popover' });
  // The sidebar groups by status, by project or by the user's own groups; b01's sidebar owns the value (store ui.sessions.groupBy).
  const GROUP_BY = Object.freeze([
    Object.freeze({ value: 'status', label: 'Status' }),
    Object.freeze({ value: 'project', label: 'Project' }),
    Object.freeze({ value: 'custom', label: 'Groups' }),
  ]);
  const DEFAULT_GROUP_BY = 'status';
  const MOVE_UP = -1;
  const MOVE_DOWN = 1;

  // An anchored menu: one segmented row (Group: Status | Project | Groups), then the user's groups. A group opens its own actions menu.
  Fam.registerScreen('SC-53', {
    title: 'Group by',
    module: 'sessions',
    kind: 'sheet',
    headless: true,
    menu: true,
    presentation: POPOVER,
    popoverFallback: 'bottom-sheet',
    size: 'sm',
    render(ctx) {
      const L = Fam.lib.sessions;
      const A = L.actions;
      const anchor = ctx.params.anchor;
      const groups = ctx.store.get('groups') || [];
      const countOf = (id) => (ctx.store.get('sessions') || []).filter((s) => s.groupId === id).length;

      function chooseGroupBy(value) {
        L.sidebar.setGroupBy(value);
        ctx.announce('Grouped by ' + GROUP_BY.find((g) => g.value === value).label, 'polite');
      }

      function groupActions(group, index) {
        Fam.ui.menu({
          anchor, title: group.name,
          items: [
            { label: 'Move up', icon: 'arrow-up', disabled: index === 0, onClick: () => A.moveGroup(group.id, MOVE_UP) },
            { label: 'Move down', icon: 'arrow-down', disabled: index === groups.length - 1, onClick: () => A.moveGroup(group.id, MOVE_DOWN) },
            { label: 'Rename…', icon: 'edit', onClick: () => Fam.ui.open('SC-54', { mode: 'group-rename', groupId: group.id }) },
            { label: 'Delete', icon: 'trash', danger: true, onClick: () => L.deleteGroupWithUndo(group.id) },
          ],
        });
      }

      const items = [
        { type: 'segmented', label: 'Group', value: L.sidebar.groupBy() || DEFAULT_GROUP_BY, options: GROUP_BY, onChange: chooseGroupBy },
        { separator: true },
        ...groups.map((group, index) => ({
          label: Fam.text.safe(group.name) + ' · ' + countOf(group.id), icon: 'layers', onClick: () => groupActions(group, index),
        })),
        { label: 'New group…', icon: 'add', onClick: () => Fam.ui.open('SC-54', { mode: 'group-new' }) },
      ];
      const list = Fam.ui.menuList(items, { label: 'Group sessions', onPick: () => ctx.close() });
      ctx.body.append(list.el);
      list.focusFirst();
    },
  });
})(window.Fam = window.Fam || {});
