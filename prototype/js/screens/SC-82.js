(function (Fam) {
  'use strict';
  // SC-82 Allow local network access (Android 17 explainer). Opened with Fam.ui.open('SC-82', {computerId});
  // closes with {allowed: boolean}. The system decision is kept in app.localNetwork ('granted' | 'denied').
  const h = Fam.h;
  const ui = Fam.ui;
  const SHEET = { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' };
  const DECISION_PATH = 'app.localNetwork';

  const TEXT = Object.freeze({
    why: 'Android asks before Familiar reaches computers on your home network, such as studio.home.arpa.',
    fallback: 'Not now keeps Tailscale addresses working. Computers with only a LAN address stay unreachable until you allow it.',
    systemTitle: 'Allow Familiar to find and connect to devices on your local network?',
    systemText: 'Familiar will be able to connect to computers on your home network.',
    denied: 'Local network access is off. Tailscale addresses still work.',
  });

  // The simulated system permission dialog (a system surface in the style of SC-73, not part of the app).
  function askSystem() {
    return ui.dialog({
      title: TEXT.systemTitle,
      body: h('p', { text: TEXT.systemText }),
      actions: [
        { label: 'Don\'t allow', variant: 'text', result: false },
        { label: 'Allow', variant: 'filled', result: true, autofocus: true },
      ],
    }).closed;
  }

  Fam.registerScreen('SC-82', {
    title: 'Allow local network access',
    module: 'system',
    kind: 'sheet',
    presentation: SHEET,
    size: 'md',
    render(ctx) {
      function decide(allowed) {
        Fam.store.set(DECISION_PATH, allowed ? 'granted' : 'denied');
        if (!allowed) ui.toast({ text: TEXT.denied });
        ctx.close({ allowed });
      }
      ctx.body.append(h('div', { class: 'sc82-body' },
        h('p', { class: 'sc82-text', text: TEXT.why }),
        h('details', { class: 'sc82-why' }, h('summary', null, 'Why?', Fam.icon('chevron-down', { size: 12 })), h('p', { class: 'sc82-muted', text: TEXT.fallback }))));
      ctx.dock.append(h('div', { class: 'sc82-actions' },
        ui.button({ label: 'Not now', variant: 'text', onClick: () => ctx.close({ allowed: false }) }),
        ui.button({
          label: 'Continue', variant: 'filled', autofocus: true,
          onClick: () => askSystem().then((result) => { if (result !== undefined) decide(result === true); }),
        })));
    },
  });
}(window.Fam = window.Fam || {}));
