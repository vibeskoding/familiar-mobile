(function (Fam) {
  'use strict';
  // SC-41 Allow installing updates (US-074): explains the one-time "Install unknown apps" permission, opens the
  // simulated system page, re-checks on return. Declined keeps the app in check-only mode.
  const h = Fam.h;
  const GRANTED_PATH = 'app.installPermission';
  const CHECK_ONLY_PATH = 'app.installCheckOnly';
  const TOAST_MS = 4000;

  Fam.registerScreen('SC-41', {
    title: 'Allow installing updates',
    module: 'system',
    kind: 'sheet',
    size: 'sm',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog' },
    render(ctx) {
      const view = h('div', { class: 'sc41' });
      ctx.body.append(view);

      const settle = (granted) => {
        Fam.store.set(CHECK_ONLY_PATH, !granted);
        Fam.ui.toast({
          text: granted ? 'Updates can now be installed.' : 'Check-only: you will be told about updates.',
          durationMs: TOAST_MS,
        });
        ctx.announce(granted ? 'Installing updates is allowed' : 'Check-only mode', 'polite');
        ctx.close(granted ? 'granted' : 'declined');
        if (granted) Promise.resolve().then(openUpdateSheet);
      };

      // Android returns to the app once the permission is granted; the update sheet carries on from there.
      const openUpdateSheet = () => {
        const top = Fam.ui.topOverlay();
        if (!top || top.screen !== 'SC-40') Fam.ui.open('SC-40');
      };

      const showSystemSettings = () => {
        const page = Fam.lib.system.systemPage({
          title: 'Install unknown apps',
          label: 'Allow from this source: Familiar',
          text: 'Familiar installs only updates signed with its own key.',
          checked: Fam.store.get(GRANTED_PATH) === true,
          onChange: (on) => { Fam.store.set(GRANTED_PATH, on); if (on) settle(true); },
          onBack: () => settle(Fam.store.get(GRANTED_PATH) === true),
        });
        view.replaceChildren(page.el);
        ctx.dock.replaceChildren();
      };

      const showExplainer = () => {
        view.replaceChildren(
          h('p', null, 'Android asks once to allow \u201cInstall unknown apps\u201d for Familiar. Each update is checked against Familiar\u2019s signature, and Not now keeps you informed only.'));
        ctx.dock.replaceChildren(
          Fam.ui.button({ label: 'Not now', icon: 'close', variant: 'text', onClick: () => settle(false) }),
          Fam.ui.button({ label: 'Open settings', icon: 'link-external', variant: 'filled', autofocus: true, onClick: showSystemSettings }));
      };
      showExplainer();
    },
  });
}(window.Fam = window.Fam || {}));
