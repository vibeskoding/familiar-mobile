(function (Fam) {
  'use strict';
  // SC-05 Verify computer (first-use fingerprint), sheet. Params: {computerId}.
  // Hand-off: Fam.ui.open('SC-05', {computerId}).closed resolves {trusted:true} or {trusted:false} (undefined when the
  // sheet is dismissed, which counts as Cancel). On trust it pins the host key (computers[].hostKey.pinned = true) and
  // sets the connection status 'authFailed' (the key of this phone is not on the computer yet); on Cancel nothing is
  // pinned and no sign-in is tried: the status goes to 'disconnected' ("Not verified"). A computer whose key is already
  // trusted has nothing to verify: cancelling leaves its connection as it is. Callers: SC-02, SC-04.
  const h = Fam.h;
  const T = Object.freeze({
    title: 'Verify this computer',
    heading: 'Check that this is your computer',
    lead: 'Compare this fingerprint with the one on the computer. If they differ, cancel: someone may be pretending to be it.',
    fingerprint: 'Fingerprint',
    keyType: 'Key type: ED25519',
    runLabel: 'On the computer, run:',
    command: 'ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub',
    copy: 'Copy command',
    guide: 'One careful look: does this match your computer?',
    cancel: 'Cancel',
    trust: 'Trust and connect',
    missing: 'This computer is not on this phone any more.',
  });

  Fam.registerScreen('SC-05', {
    title: T.title,
    module: 'system',
    kind: 'sheet',
    size: 'md',
    presentation: { compact: 'fullscreen', medium: 'fullscreen', expanded: 'fullscreen', large: 'fullscreen' },
    render(ctx, el) {
      const o = Fam.lib.system.onboarding;
      o.bindLayout(ctx, el);
      const computer = (Fam.store.get('computers') || []).find((c) => c.id === ctx.params.computerId);
      if (!computer) { ctx.body.append(Fam.ui.banner({ tone: 'error', title: T.missing })); return; }
      let decided = false;
      const leaveUnverified = () => {
        if (computer.hostKey.pinned === false) Fam.lib.system.setConnection(computer.id, { status: 'disconnected' });
      };
      const decide = (trusted) => {
        decided = true;
        if (trusted) {
          Fam.store.patchById('computers', computer.id, { hostKey: Object.assign({}, computer.hostKey, { pinned: true, pinnedAt: Fam.clock.now() }) });
          Fam.lib.system.setConnection(computer.id, { status: 'authFailed' });
        } else {
          leaveUnverified();
        }
        ctx.close({ trusted });
      };
      ctx.onDispose(() => { if (!decided) leaveUnverified(); });

      const w = Fam.lib.system.wizard.mount(ctx, el, {
        step: 'hi', tone: 'calm', guide: T.guide, lead: T.lead,
        primary: { label: T.trust, onClick: () => decide(true) },
        secondary: { label: T.cancel, autofocus: true, onClick: () => decide(false) },
      });
      w.task.append(h('h3', { class: 'fam-onb-subheading' }, T.heading),
        h('div', { class: 'fam-onb-section' },
          h('span', { class: 'fam-onb-label' }, Fam.text.safe(computer.name) + ' · ' + T.fingerprint),
          o.fingerprintBlock(computer.hostKey.fp, T.fingerprint),
          h('span', { class: 'fam-onb-muted' }, T.keyType)),
        h('div', { class: 'fam-onb-section' },
          h('span', { class: 'fam-onb-label' }, T.runLabel),
          o.monoBlock(T.command, 'Command to run on the computer'),
          Fam.ui.button({ label: T.copy, icon: 'copy', variant: 'text', onClick: () => o.copyWithToast(T.command, 'Command') })));
    },
  });
}(window.Fam = window.Fam || {}));
