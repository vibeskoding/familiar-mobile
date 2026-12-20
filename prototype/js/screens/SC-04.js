(function (Fam) {
  'use strict';
  // SC-04 Key (wizard step 4 of 7: this phone's key), IS-07 steps 3-4. Step order is hello, computer, hi (SC-05), key, ...
  //
  // HAND-OFF (SC-02 -> SC-05 -> SC-04 -> SC-05 | SC-07). Everything below is implemented by b19; b20 reads it for SC-07/08.
  //  In : Fam.router.replace('SC-04', {computerId}) from SC-02 after SC-05 resolved {trusted:true}; or
  //       Fam.router.push('SC-04', {computerId}) from SC-07 ("Set up access" row) or SC-38 ("This phone's key").
  //       Without a param: store 'ui.onboarding.computerId' (set by SC-02), else the last computer in store 'computers'.
  //  Computer fields read: hostKey.pinned (false/absent-true), passwordAuth (false = no password option), addresses[0].route.
  //  SC-04 -> SC-05: while computers[].hostKey.pinned === false the password option is NOT offered and "I ran it,
  //       connect" is disabled; a banner button opens Fam.ui.open('SC-05', {computerId}). SC-05 resolves
  //       {trusted}; on trust it sets hostKey.pinned = true (SC-04 repaints from the store, nothing else to do).
  //  Out (key installed by password, or "I ran it, connect"): patches computers[id] {keyAccepted:true, connectedSince},
  //       Fam.lib.system.setConnection(id, {status:'connected', routeInUse:'lan'|'tailscale'}), emits bus
  //       'system:key:installed' {computerId, method:'password'|'command'}, announces it, then
  //       Fam.router.replace('SC-07', {computerId}) (SC-07 runs its check rows; claudeVersion stays '' for a new computer).
  //  This phone's key: store 'app.phoneKey' {type, blob, device, created}; created once (600 ms simulated), shared by all
  //       computers. Key line: Fam.lib.system.onboarding.phoneKey.line(key) = 'restrict,pty <type> <blob> familiar@<device> <date>'.
  //  Limit to my networks (US-003.3, off by default): the shown, copied and shared line gains from="100.64.0.0/10,<LAN CIDR>",
  //       (LAN = /24 of the computer's private IPv4, else 192.168.1.0/24). US-003.4: only the public line is ever copied or shared.
  //  Fake server rules: password 'wrong' is refused ("Password not accepted", attempt n of 3; after the 3rd the command path is
  //       selected); any other non-empty password is accepted. The password is never stored: the input is emptied after use.
  const h = Fam.h;
  const ob = () => Fam.lib.system.onboarding;
  const KEY_CREATE_MS = 600;
  const INSTALL_MS = 1200;
  const CONNECT_MS = 800;
  const CELEBRATE_MS = 500;
  const CLIPBOARD_CLEAR_MS = 60000;
  const LIMIT_ICON_PX = 16;
  const MAX_PASSWORD_ATTEMPTS = 3;
  const WRONG_PASSWORD = 'wrong';
  const STATE_PATH = 'ui.SC-04';
  const SHARE_TARGETS = Object.freeze(['Messages', 'Notes', 'Email']);
  const T = Object.freeze({
    guide: 'Let\'s give this phone its own key.',
    lead: 'It is made on this phone and its private half never leaves it.',
    why: 'The line below lets this phone sign in and limits the key to an interactive terminal. Type your password once and I add it for you, or run the command yourself.',
    keyLabel: 'This phone\'s key line',
    creating: 'Creating this phone\'s key…',
    copyKey: 'Copy key line',
    verifyTitle: 'Verify this computer first',
    verifyText: 'Compare its fingerprint before any password or key is used.',
    verify: 'Verify computer',
    methodLabel: 'How do you want to add it?',
    password: 'Install with password once',
    passwordShort: 'Password',
    commandShort: 'Command',
    passwordHelp: 'Used once to add this phone\'s key, then forgotten',
    passwordLabel: 'Password',
    passwordOff: 'Password sign-in is turned off on this computer. Use the command instead.',
    install: 'Install key',
    installing: 'Installing this phone\'s key…',
    rejected: 'Password not accepted',
    empty: 'Enter the password',
    command: 'Copy the command',
    commandLabel: 'Command to run on the computer',
    copy: 'Copy',
    share: 'Share',
    connect: 'I ran it, connect',
    connectDisabled: 'Verify this computer to connect.',
    connecting: 'Connecting…',
    clipboard: 'Copied. The clipboard is cleared after 60 s.',
    clipboardCleared: 'Clipboard cleared.',
    limit: 'Limit to my networks',
    limitText: 'Tailscale and home network only',
    limitWarning: 'Connecting from other networks will fail.',
    switched: 'Too many wrong passwords. Use the command instead.',
    done: 'Key added. Nicely done!',
    none: 'No computer to set up',
    noneText: 'Add a computer first.',
    addComputer: 'Add a computer',
  });

  const routeInUse = (c) => (c.addresses[0].route === 'tailscale' ? 'tailscale' : 'lan');

  function openShare() {
    const list = h('ul', { class: 'fam-onb-share', role: 'list' }, SHARE_TARGETS.map((name) => h('li', null,
      Fam.ui.button({ label: name, variant: 'tonal', onClick: () => { Fam.ui.close(); Fam.ui.toast({ text: 'Shared with ' + name + ' (simulated)' }); } }))));
    Fam.ui.sheet({ title: 'Share the command', body: list });
  }

  Fam.registerScreen('SC-04', {
    title: 'Set up access',
    module: 'system',
    slot: 'detail',
    dest: 'setup',
    nav: false,
    chrome: false,
    render(ctx, el) {
      const o = ob();
      o.bindLayout(ctx, el);
      const computers = () => Fam.store.get('computers') || [];
      const idParam = ctx.params.computerId || (Fam.store.get('ui.onboarding') || {}).computerId || (computers()[computers().length - 1] || {}).id;
      const computer = () => computers().find((c) => c.id === idParam);
      if (!computer()) {
        ctx.body.append(Fam.ui.emptyState({ icon: 'server', title: T.none, text: T.noneText, actions: [{ label: T.addComputer, variant: 'filled', onClick: () => Fam.router.replace('SC-02') }] }));
        return;
      }
      const saved = Fam.store.get(STATE_PATH);
      let st = saved && saved.computerId === idParam ? saved : { computerId: idParam, method: 'password', attempts: 0, limit: false };
      const setState = (partial) => { st = Object.assign({}, st, partial); Fam.store.set(STATE_PATH, st); paint(); };
      let key = Fam.store.get('app.phoneKey');
      let busy = false;
      let clipboardTimer = null;
      let passwordField = null;

      const w = Fam.lib.system.wizard.mount(ctx, el, { step: 'key', guide: T.guide, lead: T.lead, why: T.why, primary: { label: T.install, disabled: true, onClick: () => primaryAction() } });
      const copyKeyBtn = Fam.ui.button({ label: T.copyKey, icon: 'copy', variant: 'text', disabled: true, onClick: () => copy(lineText()) });
      const keyBlock = h('pre', { class: 'fam-onb-mono fam-onb-block', tabindex: '0', role: 'group', 'aria-label': T.keyLabel, dataset: { autofocus: '' } });
      const limitWarning = h('p', { class: 'fam-onb-muted', role: 'status', hidden: true }, T.limitWarning);
      const limitRow = Fam.ui.switchRow({ label: T.limit, text: T.limitText, checked: Boolean(st.limit), onChange: (on) => setState({ limit: on }) });
      limitRow.el.prepend(Fam.icon('lock', { size: LIMIT_ICON_PX }));
      const clipNote = h('p', { class: 'fam-onb-muted', role: 'status' });
      const verifyHost = h('div', { class: 'sc04-verify' });
      const methodHost = h('div', { class: 'sc04-method' });
      const panel = h('div', { class: 'sc04-panel' });
      w.task.append(keyBlock,
        h('div', { class: 'sc04-keyrow' }, copyKeyBtn),
        limitRow.el, limitWarning, clipNote, verifyHost, methodHost, panel);

      const lineOptions = () => (st.limit ? { from: o.phoneKey.allowedFrom(computer()) } : undefined);
      const lineText = () => o.phoneKey.line(key, lineOptions());
      ctx.listen(keyBlock, 'keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'c' && String(window.getSelection()) === '') { e.preventDefault(); copy(lineText()); }
      });
      // Repaint only when something that changes the options changes; other store writes must not wipe a typed password.
      ctx.select((s) => { const c = (s.computers || []).find((x) => x.id === idParam) || { hostKey: {} }; return { pinned: c.hostKey.pinned, passwordAuth: c.passwordAuth }; }, () => paint());

      function copy(text) {
        if (!key) return;
        o.copyText(text).then((ok) => {
          clipNote.textContent = ok ? T.clipboard : 'Could not copy. Select the text and copy it by hand.';
          if (clipboardTimer) clipboardTimer.cancel();
          if (ok) clipboardTimer = ctx.after(CLIPBOARD_CLEAR_MS, () => { clipNote.textContent = T.clipboardCleared; });
        });
      }

      function setBusy(text) {
        busy = Boolean(text);
        w.setBusy(text);
        if (!text) syncPrimary();
      }

      function finish(method) {
        const c = computer();
        Fam.store.patchById('computers', c.id, { keyAccepted: true, connectedSince: Fam.clock.now() });
        Fam.lib.system.setConnection(c.id, { status: 'connected', routeInUse: routeInUse(c) });
        Fam.store.set(STATE_PATH, null);
        Fam.bus.emit('system:key:installed', { computerId: c.id, method });
        w.setGuide(T.done, 'friendly');
        w.complete();
        ctx.announce('This phone\'s key is installed on ' + Fam.text.safe(c.name), 'polite');
        ctx.after(CELEBRATE_MS, () => Fam.router.replace('SC-07', { computerId: c.id }));
      }

      function installWithPassword() {
        const password = passwordField.value();
        if (!password) { passwordField.setError(T.empty); passwordField.input.focus(); return; }
        passwordField.set('');
        setBusy(T.installing);
        ctx.after(INSTALL_MS, () => {
          if (password !== WRONG_PASSWORD) { w.setBusy(''); finish('password'); return; }
          setBusy('');
          const attempts = st.attempts + 1;
          const out = attempts >= MAX_PASSWORD_ATTEMPTS;
          setState({ attempts, method: out ? 'command' : 'password' });
          const next = panel.querySelector('input[type="password"]');
          if (next) next.focus();
          ctx.announce(out ? T.switched : T.rejected + '. Attempt ' + attempts + ' of ' + MAX_PASSWORD_ATTEMPTS, 'assertive');
        });
      }

      function connectAfterCommand() {
        setBusy(T.connecting);
        ctx.after(CONNECT_MS, () => { w.setBusy(''); finish('command'); });
      }

      const effectiveMethod = () => {
        const c = computer();
        return c.hostKey.pinned !== false && c.passwordAuth !== false ? st.method : 'command';
      };
      const primaryAction = () => (effectiveMethod() === 'password' ? installWithPassword() : connectAfterCommand());

      function syncPrimary() {
        const pinned = computer().hostKey.pinned !== false;
        const password = effectiveMethod() === 'password';
        w.setPrimary({ label: password ? T.install : T.connect, disabled: busy || !key || (!password && !pinned) });
      }

      function passwordPanel() {
        passwordField = Fam.ui.textField({ label: T.passwordLabel, type: 'password', helper: T.passwordHelp, onSubmit: () => installWithPassword() });
        passwordField.input.setAttribute('autocomplete', 'new-password');
        passwordField.input.setAttribute('autocapitalize', 'none');
        passwordField.input.setAttribute('spellcheck', 'false');
        if (st.attempts) passwordField.setError(T.rejected + '. Attempt ' + st.attempts + ' of ' + MAX_PASSWORD_ATTEMPTS);
        return passwordField.el;
      }

      function commandPanel(pinned) {
        const command = o.phoneKey.command(key, lineOptions());
        return h('div', { class: 'fam-onb-section' },
          o.monoBlock(command, T.commandLabel),
          h('div', { class: 'fam-onb-actions' },
            Fam.ui.button({ label: T.copy, icon: 'copy', variant: 'text', onClick: () => copy(command) }),
            Fam.ui.button({ label: T.share, icon: 'export', variant: 'text', onClick: openShare })),
          pinned ? null : h('p', { class: 'fam-onb-muted' }, T.connectDisabled));
      }

      function paint() {
        const c = computer();
        const pinned = c.hostKey.pinned !== false;
        keyBlock.setAttribute('aria-busy', String(!key));
        copyKeyBtn.disabled = !key;
        keyBlock.textContent = key ? lineText() : T.creating;
        limitWarning.hidden = !st.limit;
        verifyHost.replaceChildren(...(pinned ? [] : [Fam.ui.banner({ tone: 'warning', title: T.verifyTitle, text: T.verifyText, actions: [{ label: T.verify, onClick: () => Fam.ui.open('SC-05', { computerId: c.id }) }] })]));
        methodHost.replaceChildren();
        panel.replaceChildren();
        if (key) {
          const method = effectiveMethod();
          const passwordOffered = pinned && c.passwordAuth !== false;
          if (pinned && c.passwordAuth === false) methodHost.append(h('p', { class: 'fam-onb-muted' }, T.passwordOff));
          if (passwordOffered) {
            const segmented = Fam.ui.segmented({
              label: T.methodLabel, value: method, onChange: (m) => setState({ method: m }),
              items: [{ id: 'password', label: T.passwordShort }, { id: 'command', label: T.commandShort }],
            });
            // The short visible label is contained in the full accessible name (WCAG 2.5.3).
            segmented.querySelector('[data-id="password"]').setAttribute('aria-label', T.password);
            segmented.querySelector('[data-id="command"]').setAttribute('aria-label', T.command);
            methodHost.append(segmented);
            methodHost.append(h('p', { class: 'fam-onb-muted sc04-method-note' }, method === 'password' ? T.password : T.command));
          }
          panel.append(method === 'password' ? passwordPanel() : commandPanel(pinned));
        }
        syncPrimary();
      }

      paint();
      if (!key) ctx.after(KEY_CREATE_MS, () => { key = o.phoneKey.ensure(); paint(); });
    },
  });
}(window.Fam = window.Fam || {}));
