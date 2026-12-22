(function (Fam) {
  'use strict';
  // SC-42 Allow notifications: an explainer, then the simulated system dialog. When alerts were denied earlier,
  // Android does not ask again, so the sheet opens the simulated system settings page instead.
  const h = Fam.h;
  const ALLOWED_PATH = 'app.notificationsAllowed';
  const TOAST_MS = 4000;

  Fam.registerScreen('SC-42', {
    title: 'Allow notifications',
    module: 'system',
    kind: 'sheet',
    size: 'sm',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog' },
    render(ctx) {
      const view = h('div', { class: 'sc42' });
      ctx.body.append(view);

      const finish = (granted) => {
        Fam.store.set(ALLOWED_PATH, granted);
        ctx.announce(granted ? 'Notifications allowed' : 'Notifications not allowed', 'polite');
        ctx.close(granted);
      };

      const showExplainer = () => {
        view.replaceChildren(
          h('p', null, 'Familiar can tell you when a session needs you, finishes or stops, even when the app is closed. You can change each type later in Settings.'));
        ctx.dock.replaceChildren(
          Fam.ui.button({ label: 'Not now', icon: 'close', variant: 'text', onClick: () => ctx.close(false) }),
          Fam.ui.button({ label: 'Allow', icon: 'check', variant: 'filled', autofocus: true, onClick: showSystemDialog }));
      };

      const showSystemDialog = () => {
        view.replaceChildren(
          h('section', { class: 'fam-syspage sc42__system', role: 'alertdialog', aria: { label: 'Allow Familiar to send you notifications?' } },
            h('h3', { class: 'fam-syspage__title' }, 'Allow Familiar to send you notifications?')));
        ctx.dock.replaceChildren(
          Fam.ui.button({ label: 'Don\'t allow', icon: 'close', variant: 'text', onClick: () => finish(false) }),
          Fam.ui.button({ label: 'Allow', icon: 'check', variant: 'text', autofocus: true, onClick: () => finish(true) }));
      };

      const showSystemSettings = () => {
        const page = Fam.lib.system.systemPage({
          title: 'Notifications for Familiar',
          label: 'Allow notifications',
          text: 'Needs you, Finished, Failed or stopped, Connection, Background connection and Updates.',
          checked: Fam.store.get(ALLOWED_PATH) === true,
          onChange: (on) => Fam.store.set(ALLOWED_PATH, on),
          onBack: () => {
            const granted = Fam.store.get(ALLOWED_PATH) === true;
            if (granted) Fam.ui.toast({ text: 'Alerts are on.', durationMs: TOAST_MS });
            ctx.close(granted);
          },
        });
        view.replaceChildren(page.el);
        ctx.dock.replaceChildren();
      };

      if (Fam.store.get(ALLOWED_PATH) === false || ctx.params.view === 'system') showSystemSettings(); else showExplainer();
    },
  });
}(window.Fam = window.Fam || {}));
