(function (Fam) {
  'use strict';
  // One codicon per sort so every option row has an icon.
  const SORT_ICONS = Object.freeze({
    nameAsc: 'arrow-down', nameDesc: 'arrow-up', timeDesc: 'clockface', timeAsc: 'history', statusAsc: 'list-ordered', statusDesc: 'sort-precedence',
  });
  const POPOVER = Object.freeze({ compact: 'popover', medium: 'popover', expanded: 'popover', large: 'popover' });

  // An anchored option menu: no title and no close button, a check on the current sort.
  Fam.registerScreen('SC-52', {
    title: 'Sort sessions',
    module: 'sessions',
    kind: 'sheet',
    headless: true,
    menu: true,
    presentation: POPOVER,
    popoverFallback: 'bottom-sheet',
    size: 'sm',
    render(ctx) {
      const L = Fam.lib.sessions;
      const current = L.sortKey(ctx.store.get('settings.sortBy'));
      const choose = (key) => {
        ctx.store.patch('settings', { sortBy: key });
        ctx.announce('Sorted: ' + L.SORTS[key].label, 'polite');
      };
      const list = Fam.ui.menuList(
        L.SORT_KEYS.map((key) => ({ label: L.SORTS[key].label, icon: SORT_ICONS[key], checked: key === current, onClick: () => choose(key) })),
        { label: 'Sort sessions', onPick: () => ctx.close() });
      ctx.body.append(list.el);
      list.focusFirst();
    },
  });
})(window.Fam = window.Fam || {});
