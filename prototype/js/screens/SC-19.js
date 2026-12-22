(function (Fam) {
  'use strict';
  const h = Fam.h;
  const LABEL = 'Session actions';
  // Availability depends on these store paths: redraw the menu when one changes.
  const WATCHED = ['sessions', 'computers', 'store', 'ui.forceState'];

  const actions = () => Fam.lib.sessions.actions;

  // The session menu is the compact menu list (Fam.ui.menuList) filled from the action layer's model.
  Fam.registerScreen('SC-19', {
    title: LABEL,
    module: 'sessions',
    kind: 'sheet',
    headless: true,
    menu: true,
    presentation: { compact: 'popover', medium: 'popover', expanded: 'popover', large: 'popover' },
    size: 'sm',
    render(ctx) {
      const section = ctx.params.section || undefined;
      const id = ctx.params.sessionId;
      const host = h('div', { class: 'sc19' });
      ctx.body.append(host);

      function draw(firstDraw) {
        const model = actions().sessionMenuModel(id, { section });
        if (!model) {
          host.replaceChildren(Fam.ui.emptyState({ icon: 'info', title: 'This session is no longer available' }));
          return;
        }
        const view = Fam.ui.menuList(actions().uiMenuItems(model), { label: LABEL, onPick: () => ctx.close() });
        const focused = document.activeElement && host.contains(document.activeElement) ? document.activeElement.textContent : null;
        host.replaceChildren(view.el);
        if (firstDraw) view.focusFirst();
        else {
          const again = Array.from(host.querySelectorAll('[role^="menuitem"]')).find((b) => b.textContent === focused);
          if (again) again.focus();
        }
      }

      draw(true);
      WATCHED.forEach((path) => ctx.subscribe(path, () => draw(false)));
    },
  });
}(window.Fam = window.Fam || {}));
