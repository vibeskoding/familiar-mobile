(function (Fam) {
  'use strict';
  // SC-02 Add computer / Edit computer (IS-07 step 2).
  //   Params: {} = add mode (from SC-01 or the SC-37 "+"), {computerId} = edit mode (from SC-38 "Edit").
  //   Add: Save appends the computer, shows "Connecting" for CONNECT_MS, then opens SC-05 (verify). SC-05 resolves
  //   {trusted} and SC-02 then replaces itself with SC-04. Import from ssh_config: SC-79 (open) -> SC-03 -> entries are saved
  //   as computers, the first one continues the flow above, the others stay "not verified".
  //   Edit: Save patches the computer and goes back. Store: ui.SC-02 (form values), ui.onboarding.computerId.
  //   Bus: system:computer:saved {computerId, mode}.
  const h = Fam.h;
  const ob = () => Fam.lib.system.onboarding;
  const CONNECT_MS = 1000;
  const MAX_ADDRESSES = 5;
  const STATE_PATH = 'ui.SC-02';
  const ACCENT_LABEL = Object.freeze({ teal: 'Teal', pink: 'Pink', slate: 'Slate', amber: 'Amber' });
  const T = Object.freeze({
    guide: 'Tell me where your computer lives.',
    name: 'Name (optional)', namePlaceholder: 'Home server',
    address: 'Address', addressPlaceholder: 'studio.home.arpa', addressHelper: 'LAN or Tailscale address',
    port: 'Port', portPlaceholder: '22',
    user: 'User', userPlaceholder: 'dev',
    addAddress: 'Add another address', addressLimit: 'Up to 5 addresses',
    addressDuplicate: 'Address already added',
    accent: 'Accent colour', import: 'Import from ssh_config',
    save: 'Save', saveEdit: 'Save changes',
    connecting: 'Connecting to ',
    removeAddress: 'Remove address',
  });
  const FIELD_KEYS = Object.freeze(['name', 'address', 'port', 'user']);

  const blankValues = (computers) => ({ name: '', address: '', port: '', user: '', accent: ob().identity.nextAccent(computers), extras: [] });

  function valuesOfComputer(c) {
    const [primary, ...rest] = c.addresses;
    return {
      name: c.name, address: primary.host, port: String(primary.port === ob().LIMITS.defaultPort ? '' : primary.port), user: c.user, accent: c.accent,
      extras: rest.map((a) => ({ host: a.host, port: String(a.port === ob().LIMITS.defaultPort ? '' : a.port) })),
    };
  }

  // Pure: every message of the form for the given values. Extras are checked for format and duplicates.
  function checkForm(v, computers, selfId) {
    const o = ob();
    const address = o.validate.address(v.address);
    const seen = new Set([address.ok ? v.address.trim().toLowerCase() + ':' + o.validate.portOf(v.port) : '']);
    const extras = v.extras.map((x) => {
      const a = o.validate.address(x.host);
      const key = x.host.trim().toLowerCase() + ':' + o.validate.portOf(x.port);
      const dup = a.ok && !o.validate.port(x.port) && seen.has(key);
      seen.add(key);
      return { host: dup ? Object.assign({}, a, { ok: false, error: T.addressDuplicate }) : a, port: o.validate.port(x.port) };
    });
    const errors = {
      name: o.validate.name(v.name, v.address, computers, selfId), address: address.error, port: o.validate.port(v.port), user: o.validate.user(v.user),
    };
    const valid = !Object.keys(errors).some((k) => errors[k]) && extras.every((x) => x.host.ok && !x.port);
    return { errors, address, extras, valid };
  }

  function showMessage(field, error, hint) {
    field.setError(error);
    if (!error && hint) field.el.querySelector('.fam-field__msg').textContent = hint;
  }

  function swatchGroup(value, onChange) {
    const buttons = ob().ACCENTS.map((a) => h('button', {
      type: 'button', role: 'radio', class: 'sc02-swatch', dataset: { accent: a }, 'aria-checked': 'false', 'aria-label': ACCENT_LABEL[a], title: ACCENT_LABEL[a],
      on: { click: () => onChange(a) },
    }, h('span', { class: 'sc02-swatch__chip', 'aria-hidden': 'true' })));
    const el = h('div', { class: 'sc02-swatches', role: 'radiogroup', 'aria-label': T.accent }, buttons);
    el.addEventListener('keydown', (e) => {
      const step = { ArrowRight: 1, ArrowDown: 1, ArrowLeft: -1, ArrowUp: -1 }[e.key];
      if (!step) return;
      e.preventDefault();
      const i = buttons.indexOf(document.activeElement);
      const next = buttons[(i + step + buttons.length) % buttons.length];
      next.focus();
      onChange(next.dataset.accent);
    });
    const set = (v) => buttons.forEach((b) => {
      const on = b.dataset.accent === v;
      b.setAttribute('aria-checked', String(on));
      b.tabIndex = on ? 0 : -1;
      b.classList.toggle('is-selected', on);
      b.firstChild.replaceChildren(...(on ? [Fam.icon('check', { size: 12 })] : []));
    });
    set(value);
    return { el, set };
  }

  Fam.registerScreen('SC-02', {
    title: (params) => (params && params.computerId ? 'Edit computer' : 'Add computer'),
    module: 'system',
    slot: 'detail',
    dest: 'setup',
    nav: false,
    chrome: false,
    render(ctx, el) {
      const o = ob();
      o.bindLayout(ctx, el);
      const editing = Boolean(ctx.params.computerId);
      const wizard = Fam.lib.system.wizard.mount(ctx, el, editing
        ? { step: null, title: 'Edit computer', primary: { label: T.saveEdit, disabled: true, onClick: () => save() } }
        : { step: 'computer', guide: T.guide, primary: { label: T.save, disabled: true, onClick: () => save() }, secondary: { label: T.import, onClick: () => importFlow() } });
      const computers = () => Fam.store.get('computers') || [];
      const editTarget = editing ? computers().find((c) => c.id === ctx.params.computerId) : null;
      const formKey = editing ? ctx.params.computerId : 'new';
      let alive = true;
      let pendingConnect = null;
      ctx.onDispose(() => { alive = false; if (pendingConnect) Fam.lib.system.setConnection(pendingConnect, { status: 'disconnected' }); });

      const saved = Fam.store.get(STATE_PATH);
      let values = saved && saved.key === formKey ? saved.values : (editTarget ? valuesOfComputer(editTarget) : blankValues(computers()));
      const touched = new Set(FIELD_KEYS.filter((k) => values[k]));
      let showAll = false;
      const persist = () => Fam.store.set(STATE_PATH, { key: formKey, values });

      const fields = {
        name: Fam.ui.textField({ label: T.name, showLabel: true, placeholder: T.namePlaceholder, value: values.name, onInput: (v) => update({ name: v }) }),
        address: Fam.ui.textField({ label: T.address, showLabel: true, placeholder: T.addressPlaceholder, value: values.address, helper: T.addressHelper, mono: true, onInput: (v) => update({ address: v }) }),
        port: Fam.ui.textField({ label: T.port, showLabel: true, value: values.port, placeholder: T.portPlaceholder, mono: true, onInput: (v) => update({ port: v }) }),
        user: Fam.ui.textField({ label: T.user, showLabel: true, placeholder: T.userPlaceholder, value: values.user, onInput: (v) => update({ user: v }), onSubmit: () => save() }),
      };
      fields.address.input.setAttribute('autocapitalize', 'none');
      fields.address.input.setAttribute('spellcheck', 'false');
      fields.user.input.setAttribute('autocapitalize', 'none');
      fields.port.input.setAttribute('inputmode', 'numeric');
      FIELD_KEYS.forEach((k) => ctx.listen(fields[k].input, 'blur', () => { touched.add(k); paint(); }));

      const extrasHost = h('div', { class: 'sc02-extras' });
      const addExtra = Fam.ui.button({ label: T.addAddress, icon: 'add', variant: 'text', onClick: () => addExtraRow() });
      const addNote = h('p', { class: 'fam-onb-muted', hidden: true }, T.addressLimit);
      const accent = swatchGroup(values.accent, (a) => update({ accent: a }));
      const form = h('form', { class: 'sc02-form', novalidate: true, on: { submit: (e) => e.preventDefault() } },
        h('div', { class: 'sc02-grid' }, fields.name.el, h('div', { class: 'sc02-addr' }, fields.address.el, fields.port.el), fields.user.el),
        extrasHost, h('div', { class: 'sc02-more' }, addExtra, addNote),
        h('div', { class: 'sc02-accent' }, h('span', { class: 'fam-onb-label' }, T.accent), accent.el));
      wizard.task.append(form);

      function update(partial) {
        values = Object.assign({}, values, partial);
        persist();
        paint();
      }

      function paint() {
        const r = checkForm(values, computers(), editTarget && editTarget.id);
        const shown = (k) => showAll || touched.has(k);
        fields.name.setError(shown('name') ? r.errors.name : '');
        showMessage(fields.address, shown('address') ? r.errors.address : '', r.address.ok ? r.address.hint : '');
        fields.port.setError(shown('port') ? r.errors.port : '');
        fields.user.setError(shown('user') ? r.errors.user : '');
        extraFields.forEach((row, i) => {
          const x = r.extras[i];
          showMessage(row.host, row.touched || showAll ? x.host.error : '', x.host.ok ? x.host.hint : '');
          row.port.setError(row.touched || showAll ? x.port : '');
        });
        accent.set(values.accent);
        wizard.setPrimary({ disabled: !r.valid });
        addExtra.disabled = values.extras.length + 1 >= MAX_ADDRESSES;
        addNote.hidden = !addExtra.disabled;
        return r;
      }

      let extraFields = [];
      function renderExtras(focusIndex) {
        extrasHost.replaceChildren();
        extraFields = values.extras.map((x, i) => {
          const row = { touched: Boolean(x.host) };
          const onSubmit = () => save();
          row.host = Fam.ui.textField({ label: T.address + ' ' + (i + 2), showLabel: true, placeholder: T.addressPlaceholder, value: x.host, mono: true, onInput: (v) => updateExtra(i, { host: v }), onSubmit });
          row.port = Fam.ui.textField({ label: T.port + ' ' + (i + 2), showLabel: true, value: x.port, placeholder: T.portPlaceholder, mono: true, onInput: (v) => updateExtra(i, { port: v }), onSubmit });
          row.host.input.setAttribute('autocapitalize', 'none');
          row.host.input.setAttribute('spellcheck', 'false');
          row.port.input.setAttribute('inputmode', 'numeric');
          ctx.listen(row.host.input, 'blur', () => { row.touched = true; paint(); });
          const remove = Fam.ui.iconButton({ icon: 'trash', label: T.removeAddress + ' ' + (i + 2), onClick: () => removeExtra(i) });
          extrasHost.append(h('div', { class: 'sc02-addr sc02-addr--extra', role: 'group', 'aria-label': T.address + ' ' + (i + 2) }, row.host.el, row.port.el, remove));
          return row;
        });
        if (focusIndex !== undefined && extraFields[focusIndex]) extraFields[focusIndex].host.input.focus();
        paint();
      }

      function updateExtra(i, partial) {
        values = Object.assign({}, values, { extras: values.extras.map((x, k) => (k === i ? Object.assign({}, x, partial) : x)) });
        persist();
        paint();
      }

      function addExtraRow() {
        if (values.extras.length + 1 >= MAX_ADDRESSES) { ctx.announce(T.addressLimit, 'assertive'); return; }
        values = Object.assign({}, values, { extras: values.extras.concat([{ host: '', port: '' }]) });
        persist();
        renderExtras(values.extras.length - 1);
      }

      function removeExtra(i) {
        values = Object.assign({}, values, { extras: values.extras.filter((_, k) => k !== i) });
        persist();
        renderExtras();
        addExtra.focus();
      }

      function setBusy(text) {
        form.querySelectorAll('input, button').forEach((c) => { c.disabled = Boolean(text); });
        wizard.setBusy(text);
        if (!text) paint();
      }

      // Continues with SC-05 once the (simulated) connection reached the computer. SC-05 pins the key on trust.
      function connect(computerId) {
        const name = computers().find((c) => c.id === computerId).name;
        pendingConnect = computerId;
        Fam.lib.system.setConnection(computerId, { status: 'connecting' });
        setBusy(T.connecting + Fam.text.safe(name) + '…');
        wizard.complete();
        ctx.after(CONNECT_MS, () => {
          pendingConnect = null;
          Fam.ui.open('SC-05', { computerId }).closed.then((result) => {
            if (!alive) return;
            if (result && result.trusted) Fam.router.replace('SC-04', { computerId });
            else { setBusy(''); Fam.router.switchDest('computers'); }
          });
        });
      }

      function commit(record) {
        Fam.store.append('computers', record);
        Fam.bus.emit('system:computer:saved', { computerId: record.id, mode: 'add' });
      }

      function save() {
        const r = paint();
        if (!r.valid) {
          showAll = true;
          paint();
          const bad = FIELD_KEYS.find((k) => r.errors[k]);
          if (bad) fields[bad].input.focus();
          ctx.announce('Fix the highlighted fields', 'assertive');
          return;
        }
        if (editing) { saveEdit(); return; }
        const record = o.identity.buildComputer(values, computers());
        record.addresses = record.addresses.concat(values.extras.map((x) => ({ host: x.host.trim(), port: o.validate.portOf(x.port), route: o.validate.address(x.host).route })));
        commit(record);
        Fam.store.set('ui.onboarding', { computerId: record.id });
        Fam.store.set(STATE_PATH, null);
        connect(record.id);
      }

      function saveEdit() {
        const name = o.identity.uniqueName(values.name.trim() || values.address.trim(), computers().filter((c) => c.id !== editTarget.id));
        const addresses = [{ host: values.address, port: values.port }].concat(values.extras).map((a) => ({ host: a.host.trim(), port: o.validate.portOf(a.port), route: o.validate.address(a.host).route }));
        Fam.store.patchById('computers', editTarget.id, { name, monogram: o.identity.monogramOf(name), user: values.user.trim(), accent: values.accent, addresses });
        Fam.store.set(STATE_PATH, null);
        Fam.bus.emit('system:computer:saved', { computerId: editTarget.id, mode: 'edit' });
        Fam.ui.toast({ text: 'Saved ' + Fam.text.safe(name) });
        Fam.router.back();
      }

      function importFlow() {
        Fam.ui.open('SC-79', { mode: 'open', title: 'Choose an ssh_config file', files: o.sampleFiles() }).closed
          .then((file) => (file && alive ? Fam.ui.open('SC-03', { file }).closed : null))
          .then((entries) => { if (entries && entries.length && alive) importEntries(entries); });
      }

      function importEntries(entries) {
        const built = entries.reduce((list, e) => {
          list.push(o.identity.buildComputer({ name: e.alias, address: e.host, port: e.port, user: e.user }, computers().concat(list)));
          return list;
        }, []);
        built.forEach((record) => commit(record));
        Fam.store.set('ui.onboarding', { computerId: built[0].id });
        Fam.ui.toast({ text: 'Imported ' + Fam.format.count(built.length, 'computer') + '. Verify each before use.' });
        connect(built[0].id);
      }

      renderExtras();
    },
  });
}(window.Fam = window.Fam || {}));
