(function (Fam) {
  'use strict';
  const POPOVER = Object.freeze({ compact: 'popover', medium: 'popover', expanded: 'popover', large: 'popover' });

  // The batch menu of a section, folder or group: an anchored menu (Fam.lib.sessions.batchItems decides the items).
  // A caller hides its menu button when batchItems is empty; if it opens this anyway, the menu closes at once.
  Fam.registerScreen('SC-59', {
    title: (params) => params.label || 'Group actions',
    module: 'sessions',
    kind: 'sheet',
    headless: true,
    menu: true,
    presentation: POPOVER,
    popoverFallback: 'bottom-sheet',
    size: 'sm',
    render(ctx) {
      const items = Fam.lib.sessions.batchItems(ctx.params);
      if (!items.length) {
        Promise.resolve().then(() => ctx.close());
        return;
      }
      const list = Fam.ui.menuList(items, { label: 'Actions for ' + (ctx.params.label || 'this group'), onPick: () => ctx.close() });
      ctx.body.append(list.el);
      list.focusFirst();
    },
  });
})(window.Fam = window.Fam || {});
