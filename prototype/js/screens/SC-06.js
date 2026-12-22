(function (Fam) {
  'use strict';
  // SC-06 Computer identity changed (IS-05). Params: {computerId}. Hard block: the only action is Close. The saved key can be
  // replaced only in SC-38 (Identity, second confirmation), which the link opens with {computerId, section:'identity'}.
  const h = Fam.h;
  const T = Object.freeze({
    title: 'This computer\'s identity changed',
    lead: 'Its SSH host key is not the one saved on this phone, so no session or file was opened and nothing was sent.',
    saved: 'Saved fingerprint',
    offered: 'Fingerprint it showed now',
    causesHeading: 'Possible causes',
    causes: Object.freeze([
      'The computer was reinstalled or its SSH keys were renewed.',
      'The address now points to another machine.',
      'Someone on the network is pretending to be your computer.',
    ]),
    guide: 'Stop here. This is not the computer I remembered.',
    close: 'Close',
    howTo: 'How to replace the saved key',
    announce: 'Identity changed. Connection blocked.',
    missing: 'This computer is not on this phone any more.',
  });

  Fam.registerScreen('SC-06', {
    title: 'Identity changed',
    module: 'system',
    slot: 'detail',
    nav: false,
    chrome: false,
    render(ctx, el) {
      const o = Fam.lib.system.onboarding;
      o.bindLayout(ctx, el);
      const computer = (Fam.store.get('computers') || []).find((c) => c.id === ctx.params.computerId);
      if (!computer) { ctx.body.append(Fam.ui.banner({ tone: 'error', title: T.missing })); return; }
      const offered = computer.hostKey.changedFp || o.identity.fakeFingerprint(computer.id + ':changed');
      const fingerprint = (label, fp) => h('div', { class: 'fam-onb-section' }, h('span', { class: 'fam-onb-label' }, label), o.fingerprintBlock(fp, label));
      const causes = h('div', null, h('p', null, T.causesHeading + ':'), h('ul', { class: 'sc06-causes' }, T.causes.map((c) => h('li', null, c))));
      const w = Fam.lib.system.wizard.mount(ctx, el, {
        step: 'hi', tone: 'calm', guide: T.guide, why: causes, whyLast: true,
        primary: { label: T.close, onClick: () => Fam.router.back() },
        secondary: { label: T.howTo, onClick: () => Fam.router.push('SC-38', { computerId: computer.id, section: 'identity' }) },
      });
      w.task.append(h('div', { class: 'sc06-head' }, h('span', { class: 'sc06-icon' }, Fam.icon('shield', { size: 16 })),
        h('h2', { class: 'fam-onb-subheading', tabindex: '-1', dataset: { autofocus: '' } }, T.title)),
        h('p', { class: 'fam-wiz-lead' }, T.lead),
        fingerprint(T.saved, computer.hostKey.fp), fingerprint(T.offered, offered));
      ctx.announce(T.announce, 'assertive');
    },
  });

  // Opening a session of a computer whose identity changed is a connect attempt: it is blocked and SC-06 takes the chat's place
  // (replace, so Close returns to the list instead of reopening the chat).
  function blockedComputerOf(top) {
    if (!top || top.screen !== 'SC-15') return null;
    const session = (Fam.store.get('sessions') || []).find((x) => x.id === top.params.sessionId || x.sessionId === top.params.sessionId);
    const computer = session && (Fam.store.get('computers') || []).find((c) => c.id === session.computerId);
    return computer && computer.status === 'hostKeyChanged' ? computer : null;
  }

  Fam.bus.on('route:change', (e) => {
    const computer = blockedComputerOf(e.top);
    if (computer) Fam.router.replace('SC-06', { computerId: computer.id });
  });

  // IS-05 Host-key change warning (SPEC E). Idempotent: the Build box is first put back to a connected state with its saved key.
  const BUILD_BOX = 'c-build';
  const BUILD_BOX_ROUTE = 'tailscale';

  Fam.scripts.register('IS-05', {
    title: 'Swap Build box identity',
    description: 'The Build box shows a different host key. Open one of its sessions or tap Connect: SC-06 blocks, only Close works.',
    run(api) {
      const sys = Fam.lib.system;
      const computer = (api.store.get('computers') || []).find((c) => c.id === BUILD_BOX);
      if (!computer) { api.say('The Build box is not on this phone. Restore data first.'); return; }
      const changedFp = computer.hostKey.changedFp || sys.onboarding.identity.fakeFingerprint(computer.id + ':changed');
      api.store.patchById('computers', BUILD_BOX, { hostKey: Object.assign({}, computer.hostKey, { pinned: true, changedFp }) });
      sys.setConnection(BUILD_BOX, { status: 'connected', attempt: 0, routeInUse: BUILD_BOX_ROUTE });
      sys.setConnection(BUILD_BOX, { status: 'hostKeyChanged' });
      api.say('Build box now shows a different identity. Open one of its sessions, or tap Connect.');
    },
  });
}(window.Fam = window.Fam || {}));
