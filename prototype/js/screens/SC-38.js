(function (Fam) {
  'use strict';
  // SC-38 Computer detail: status, addresses, identity (host key), this phone's key, cards and alerts (hook),
  // claude command check, appearance, remove. Params: {computerId, section?: 'identity'}.
  const h = Fam.h;
  const ui = Fam.ui;
  const sys = () => Fam.lib.system;

  const HOOK_LATEST_VERSION = 3;
  const REPLACE_RECONNECT_MS = 1500;
  const RETRY_LOADING_MS = 1000;
  const RETRYING_PATH = 'ui.SC-38.retrying';
  const FINGERPRINT_GROUP = 4;
  const MINUTES_PER_HOUR = 60;
  const LOG_VISIBLE_ENTRIES = 8;
  const STATUS_ICON_PX = 16;
  const WHY_ICON_PX = 12;
  const HEADING_ICON_PX = 16;
  const DEFAULT_POLICY = 'whileRunning';
  const CHANGE_KEYS_STATUSES = Object.freeze(['connected', 'hostKeyChanged']);
  const ACCENTS = Object.freeze([
    { value: 'teal', label: 'Teal', icon: 'circle-filled' }, { value: 'pink', label: 'Pink', icon: 'circle-filled' },
    { value: 'slate', label: 'Slate', icon: 'circle-filled' },
  ]);
  const PHONE_KEY_LINE = 'ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIFAKEFAKEFAKE familiar@Pixel-Fold 2026-12-21';

  const BACKGROUND_POLICIES = Object.freeze({
    whileRunning: {
      label: 'While sessions run, plus 10 min',
      effect: 'Stays connected while a session works or waits, and for 10 min after the last one finishes. Then the connection closes to save battery.',
    },
    always: { label: 'Always', effect: 'Stays connected in the background. Alerts arrive at once; this uses more battery.' },
    appOpen: {
      label: 'Only while the app is open',
      effect: 'Disconnects when you leave the app. Sessions keep running on the computer, and you see what happened when you return.',
    },
  });

  const SECTION_ICONS = Object.freeze({
    'Connection health': 'pulse', Addresses: 'globe', Identity: 'shield', 'This phone\'s key': 'key',
    'Cards and alerts': 'bell', 'The claude command': 'terminal', Appearance: 'color-mode',
  });

  const HOOK_STATES = Object.freeze({
    installed: (c) => ({ text: 'Installed (v' + c.hookVersion + ')', action: { label: 'Remove cards and alerts', mode: 'uninstall', variant: 'text' } }),
    outdated: (c) => ({ text: 'Update available (v' + c.hookVersion + ' to v' + HOOK_LATEST_VERSION + ')', action: { label: 'Update', mode: 'install', variant: 'filled' } }),
    missing: () => ({ text: 'Not installed', action: { label: 'Set up', mode: 'install', variant: 'filled' } }),
    declined: () => ({ text: 'Declined: cards appear in the Terminal only', action: { label: 'Set up', mode: 'install', variant: 'filled' } }),
  });

  const computerById = (id) => (Fam.store.get('computers') || []).find((c) => c.id === id) || null;

  // ---- Small formatters ------------------------------------------------------------------------------------------------
  function offsetLabel() {
    const total = Fam.config.tzOffsetMin;
    const abs = Math.abs(total);
    const pad = (n) => String(n).padStart(2, '0');
    return (total < 0 ? '-' : '+') + pad(Math.floor(abs / MINUTES_PER_HOUR)) + ':' + pad(abs % MINUTES_PER_HOUR);
  }

  const localStamp = (ts) => Fam.format.dateTime(ts) + ' ' + offsetLabel();

  // "SHA256:" stays whole; the rest is split into groups so it wraps cleanly and is never truncated.
  function fingerprintText(fp) {
    const i = fp.indexOf(':') + 1;
    const groups = fp.slice(i).match(new RegExp('.{1,' + FINGERPRINT_GROUP + '}', 'g')) || [];
    return fp.slice(0, i) + ' ' + groups.join(' ');
  }

  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).catch(() => {});
    ui.toast({ text: 'Copied' });
  }

  // ---- Building blocks -----------------------------------------------------------------------------------------------------
  // `quiet` sections keep an accessible heading but show none: their content already says what they are.
  function section(title, ...children) {
    return buildSection(title, false, children);
  }

  function quietSection(title, ...children) {
    return buildSection(title, true, children);
  }

  function buildSection(title, quiet, children) {
    const icon = SECTION_ICONS[title];
    const heading = h('h2', { class: 'sc38-heading', id: Fam.id('sc38-h'), tabindex: '-1' }, icon ? Fam.icon(icon, { size: HEADING_ICON_PX }) : null, title);
    const el = h('section', { class: ['sc38-section', quiet ? 'sc38-section--quiet' : ''], 'aria-labelledby': heading.id }, heading, ...children);
    return { el, heading };
  }

  function keyed(button, key) {
    button.dataset.focusKey = key;
    return button;
  }

  function actionButton(key, opts) {
    return keyed(ui.button(opts), key);
  }

  function note(text) {
    return h('p', { class: 'sc38-note', text });
  }

  function fact(label, value) {
    return h('div', { class: 'sc38-fact' }, h('dt', { text: label }), h('dd', null, value));
  }

  const mono = (text, breakAnywhere) => h('code', { class: ['sc38-mono', breakAnywhere ? 'sc38-mono--any' : ''], text });

  // ---- Sections ----------------------------------------------------------------------------------------------------------------
  // One row: icon, the state word with its age, and the connect action (the connection banner is not mounted here).
  function statusSection(computer, info) {
    const busy = info.status === 'connecting';
    const stamp = info.status === 'connected' ? '' : (info.updatedAt === undefined ? '' : 'saved ' + Fam.format.time(info.updatedAt));
    const button = info.status === 'connected'
      ? actionButton('disconnect', { label: 'Disconnect', variant: 'text', onClick: () => sys().disconnect(computer.id) })
      : actionButton('connect', { label: busy ? 'Connecting…' : 'Connect', variant: 'filled', disabled: busy, onClick: () => sys().connect(computer.id) });
    return quietSection('Status',
      h('div', { class: 'sc38-statusrow', dataset: { tone: info.tone } },
        Fam.icon(info.icon, { size: STATUS_ICON_PX }),
        h('span', { class: 'sc38-statusrow__text', text: [info.label, stamp].filter(Boolean).join(' · ') }),
        button));
  }

  function lastDropText(computer) {
    if (!computer.lastDropReason) return 'None recorded';
    return computer.lastDropReason + (computer.lostAt === undefined ? '' : ' · ' + localStamp(computer.lostAt));
  }

  function logEntries(computerId) {
    const entries = (Fam.store.get('connectionLog.' + computerId) || []).slice(-LOG_VISIBLE_ENTRIES).reverse();
    if (!entries.length) return note('No connection events yet.');
    return h('ul', { class: 'sc38-log', 'aria-label': 'Connection log, newest first' },
      entries.map((e) => h('li', { class: 'sc38-log__entry' }, h('span', { class: 'sc38-muted', text: Fam.format.time(e.at) }), h('span', { text: e.text }))));
  }

  // US-078.1, US-057.5: connected since, reconnects, last drop, and what the background policy does.
  function healthSection(computer, info) {
    const policy = BACKGROUND_POLICIES[Fam.store.get('app.backgroundPolicy')] || BACKGROUND_POLICIES[DEFAULT_POLICY];
    const facts = [
      info.status === 'connected' && computer.connectedSince !== undefined ? fact('Connected since', localStamp(computer.connectedSince)) : null,
      fact('Reconnects', String(computer.reconnectCount || 0)),
      fact('Last drop', lastDropText(computer)),
      fact('Background connection', policy.label),
    ];
    return section('Connection health',
      h('dl', { class: 'sc38-facts' }, facts),
      h('details', { class: 'sc38-why' }, h('summary', null, 'Why?', Fam.icon('chevron-down', { size: WHY_ICON_PX })), note(policy.effect)),
      logEntries(computer.id));
  }

  function moveAddress(computer, from, to) {
    const list = computer.addresses.slice();
    list.splice(to, 0, list.splice(from, 1)[0]);
    Fam.store.patchById('computers', computer.id, { addresses: list });
  }

  function addressRow(computer, info, address, index) {
    const last = computer.addresses.length - 1;
    const inUse = info.status === 'connected' && address.route === computer.routeInUse;
    const label = sys().routeLabel(address.route) + ' · ' + Fam.text.safe(address.host) + ':' + address.port;
    return h('li', { class: 'sc38-address' },
      h('span', { class: 'sc38-address__text' }, label, inUse ? h('span', { class: 'sc38-tag', text: 'In use' }) : null),
      keyed(ui.iconButton({ icon: 'arrow-up', label: 'Move ' + label + ' up', disabled: index === 0, onClick: () => moveAddress(computer, index, index - 1) }), 'up' + index),
      keyed(ui.iconButton({ icon: 'arrow-down', label: 'Move ' + label + ' down', disabled: index === last, onClick: () => moveAddress(computer, index, index + 1) }), 'down' + index));
  }

  function addressesSection(computer, info) {
    const addresses = computer.addresses || [];
    return section('Addresses',
      h('ul', { class: 'sc38-addresses', 'aria-label': 'Addresses, tried in this order' }, addresses.map((a, i) => addressRow(computer, info, a, i))),
      note(addresses.length + ' ' + (addresses.length === 1 ? 'address' : 'addresses') + ', tried in this order'));
  }

  function identityCompare(computer) {
    const fresh = computer.hostKey.changedFp || computer.hostKey.fp;
    return h('div', { class: 'sc38-compare', dataset: { screen: 'SC-38' } },
      h('p', { text: 'Only replace it if you know why ' + Fam.text.safe(computer.name) + ' changed. Compare the fresh fingerprint with the one on the computer.' }),
      h('dl', { class: 'sc38-facts' },
        fact('Saved fingerprint', mono(fingerprintText(computer.hostKey.fp))),
        fact('Fresh fingerprint', mono(fingerprintText(fresh)))));
  }

  function replaceHostKey(computer) {
    const fresh = computer.hostKey.changedFp || computer.hostKey.fp;
    Fam.store.patchById('computers', computer.id, { hostKey: Object.assign({}, computer.hostKey, { fp: fresh, changedFp: undefined }) });
    sys().setConnection(computer.id, { status: 'connecting' });
    Fam.clock.after(REPLACE_RECONNECT_MS, () => {
      const current = computerById(computer.id);
      if (current && current.status === 'connecting') sys().setConnection(computer.id, { status: 'connected', routeInUse: current.addresses[0].route });
    });
  }

  // One confirmation that shows the saved and the fresh fingerprint side by side; Cancel is the initial focus.
  function replaceKeyFlow(computer) {
    ui.dialog({
      title: 'Replace the saved key?', body: identityCompare(computer), dismissible: true,
      actions: [
        { label: 'Cancel', variant: 'text', autofocus: true },
        { label: 'Replace', variant: 'danger', onClick: () => replaceHostKey(computer) },
      ],
    });
  }

  function identitySection(computer, info) {
    const canChange = CHANGE_KEYS_STATUSES.indexOf(info.status) >= 0;
    const s = section('Identity',
      h('dl', { class: 'sc38-facts' }, fact('Saved fingerprint', mono(fingerprintText(computer.hostKey.fp)))),
      actionButton('replace', { label: 'Replace saved key…', variant: 'tonal', disabled: !canChange, onClick: () => replaceKeyFlow(computer) }),
      canChange ? null : note('Connect to change this.'));
    s.el.dataset.section = 'identity';
    return s;
  }

  function removePhoneKey(computer) {
    ui.confirm({
      title: 'Remove this phone\'s key from ' + Fam.text.safe(computer.name) + '?', tone: 'danger', confirmLabel: 'Remove key',
      text: 'This phone can no longer sign in until you set up access again.',
    }).then((ok) => {
      if (!ok) return;
      Fam.store.patchById('computers', computer.id, { keyAccepted: false });
      sys().setConnection(computer.id, { status: 'authFailed' });
      ui.toast({ text: 'This phone\'s key was removed from ' + Fam.text.safe(computer.name) + '.' });
    });
  }

  function phoneKeySection(computer, info) {
    const line = Fam.store.get('app.phoneKey') || PHONE_KEY_LINE;
    const canChange = info.status === 'connected';
    return section('This phone\'s key',
      h('dl', { class: 'sc38-facts' }, fact('Public key', mono(line, true))),
      h('div', { class: 'sc38-actions' },
        actionButton('copykey', { label: 'Copy', icon: 'copy', variant: 'tonal', onClick: () => copyText(line) }),
        actionButton('removekey', { label: 'Remove this phone\'s key from the computer', variant: 'text', disabled: !canChange, onClick: () => removePhoneKey(computer) })),
      canChange ? null : note('Connect to change this.'));
  }

  function hookSection(computer, info) {
    const state = HOOK_STATES[computer.hook] || HOOK_STATES.missing;
    const view = state(computer);
    const canChange = info.status === 'connected';
    return section('Cards and alerts',
      h('dl', { class: 'sc38-facts' }, fact('Status', view.text)),
      actionButton('hook', {
        label: view.action.label, variant: view.action.variant, disabled: !canChange,
        onClick: () => ui.open('SC-08', { computerId: computer.id, mode: view.action.mode }),
      }),
      canChange ? null : note('Connect to change this.'));
  }

  function claudeSection(computer, info) {
    const drift = sys().versionDrift(computer.claudeVersion);
    return section('The claude command',
      h('dl', { class: 'sc38-facts' },
        fact('On the PATH', computer.claudePath ? 'Found at ' + computer.claudePath : 'Not found. Run the check for a fix.'),
        fact('Version', (computer.claudeVersion || 'Unknown') + (drift ? ' (newer than this app was tested with)' : ''))),
      actionButton('check', { label: 'Run check', icon: 'checklist', variant: 'tonal', disabled: info.status !== 'connected', onClick: () => Fam.router.push('SC-07', { computerId: computer.id }) }),
      info.status === 'connected' ? null : note('Connect to run the check.'));
  }

  // Appearance is built once per screen: its fields keep focus and text while the rest re-renders.
  function appearanceSection(computerId) {
    const computer = computerById(computerId);
    const nameField = ui.textField({ label: 'Name', value: computer.name });
    const commitName = () => {
      const value = nameField.value().trim();
      const current = computerById(computerId);
      if (!current) return;
      const taken = (Fam.store.get('computers') || []).some((c) => c.id !== computerId && c.name.toLowerCase() === value.toLowerCase());
      if (!value) { nameField.setError('Enter a name'); return; }
      if (taken) { nameField.setError('Name already used'); return; }
      nameField.setError('');
      Fam.store.patchById('computers', computerId, { name: value, monogram: Array.from(value)[0].toUpperCase() });
    };
    nameField.input.addEventListener('blur', commitName);
    nameField.input.addEventListener('keydown', (e) => { if (e.key === 'Enter') commitName(); });
    const accent = ui.radioGroup({
      label: 'Accent', options: ACCENTS, value: computer.accent,
      onChange: (value) => Fam.store.patchById('computers', computerId, { accent: value }),
    });
    return section('Appearance', nameField.el, accent.el).el;
  }

  function removeSection(computer) {
    return quietSection('Remove computer',
      note('Removes ' + Fam.text.safe(computer.name) + ' and its sessions from this phone. Nothing is deleted on the computer.'),
      actionButton('remove', {
        label: 'Remove computer', variant: 'danger',
        onClick: () => ui.open('SC-74', { computerId: computer.id }).closed.then((r) => { if (r && r.removed) Fam.router.switchDest('computers'); }),
      }));
  }

  // ---- Screen ---------------------------------------------------------------------------------------------------------------------
  function focusKept(container, build) {
    const key = document.activeElement && container.contains(document.activeElement) ? document.activeElement.dataset.focusKey : null;
    build();
    const target = key && container.querySelector('[data-focus-key="' + key + '"]:not([disabled])');
    if (target) target.focus({ preventScroll: true });
  }

  function forcedView(ctx) {
    const force = Fam.store.get('ui.forceState') || 'auto';
    if (Fam.store.get(RETRYING_PATH) || force === 'loading') return ui.skeleton({ rows: 4 });
    if (force !== 'error') return null;
    const retry = () => {
      Fam.store.set(RETRYING_PATH, true);
      ctx.after(RETRY_LOADING_MS, () => Fam.store.set(RETRYING_PATH, false));
    };
    return ui.emptyState({
      icon: 'error', title: 'Could not load this computer', text: 'It did not answer. Is it awake and is your VPN on?',
      actions: [{ label: 'Retry', variant: 'filled', onClick: retry }],
    });
  }

  Fam.registerScreen('SC-38', {
    title: (params) => {
      const c = computerById(params.computerId);
      return c ? c.name : 'Computer';
    },
    module: 'system',
    slot: 'detail',
    dest: 'computers',
    parent: 'SC-37',
    render(ctx) {
      const computerId = ctx.params.computerId;
      const dynamic = h('div', { class: 'sc38-dynamic' });
      const appearance = computerById(computerId) ? appearanceSection(computerId) : null;
      ctx.body.append(
        sys().driftBanner(ctx, { computerId }),
        h('div', { class: 'sc38-content' }, dynamic, appearance));
      ctx.setActions([{ icon: 'edit', label: 'Edit computer', onClick: () => Fam.router.push('SC-02', { computerId }) }]);
      let identity = null;

      function renderMissing() {
        dynamic.replaceChildren(ui.emptyState({
          icon: 'server', title: 'This computer was removed', text: 'It is no longer on this phone.',
          actions: [{ label: 'Back to computers', variant: 'filled', onClick: () => Fam.router.switchDest('computers') }],
        }));
        if (appearance) appearance.hidden = true;
      }

      function renderDetail(computer) {
        const info = sys().connectionInfo(computer);
        ctx.setTitle(info.name);
        ctx.setSubtitle(computer.user + ' · ' + Fam.text.safe(computer.os || ''));
        identity = identitySection(computer, info);
        const sections = [statusSection(computer, info), healthSection(computer, info), addressesSection(computer, info), identity,
          phoneKeySection(computer, info), hookSection(computer, info), claudeSection(computer, info), removeSection(computer)];
        dynamic.replaceChildren(...sections.map((s) => s.el));
      }

      function render() {
        const computer = computerById(computerId);
        focusKept(dynamic, () => {
          const forced = computer && forcedView(ctx);
          if (!computer) renderMissing();
          else if (forced) dynamic.replaceChildren(forced);
          else renderDetail(computer);
          if (appearance) appearance.hidden = !computer || Boolean(forced);
        });
      }

      render();
      if (ctx.params.section === 'identity' && identity) {
        // After the shell's own initial focus (it runs right after render returns).
        const target = identity;
        Promise.resolve().then(() => {
          target.el.scrollIntoView({ block: 'start' });
          target.heading.focus({ preventScroll: true });
        });
      }
      ctx.select((state) => ({
        computers: state.computers, force: (state.ui || {}).forceState, retrying: ((state.ui || {})['SC-38'] || {}).retrying,
        log: (state.connectionLog || {})[computerId], policy: (state.app || {}).backgroundPolicy,
      }), render);
      ctx.on('clock:minute', render);
    },
  });
}(window.Fam = window.Fam || {}));
