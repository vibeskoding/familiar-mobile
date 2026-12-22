(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ui = {};
  Fam.ui = ui;

  // ---- Accessibility helpers -------------------------------------------------------------------------------------
  const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';
  let live = null;
  Fam.a11y = {
    mountLive(host) {
      live = { polite: h('div', { class: 'fam-sr-only', 'aria-live': 'polite', role: 'status' }), assertive: h('div', { class: 'fam-sr-only', 'aria-live': 'assertive', role: 'alert' }) };
      host.append(live.polite, live.assertive);
    },
    announce(text, politeness) {
      if (!live) return;
      const region = live[politeness === 'assertive' ? 'assertive' : 'polite'];
      region.textContent = '';
      Promise.resolve().then(() => { region.textContent = text; });
    },
    focusables(root) { return Array.from(root.querySelectorAll(FOCUSABLE)).filter((e) => !e.hidden && e.offsetParent !== null); },
    focusFirst(root) {
      const target = root.querySelector('[data-autofocus]') || Fam.a11y.focusables(root)[0];
      if (target) target.focus({ preventScroll: true });
    },
    trap(root) {
      const onKey = (e) => {
        if (e.key !== 'Tab') return;
        const items = Fam.a11y.focusables(root);
        if (!items.length) { e.preventDefault(); return; }
        const first = items[0];
        const last = items[items.length - 1];
        if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); } else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
      };
      root.addEventListener('keydown', onKey);
      return () => root.removeEventListener('keydown', onKey);
    },
  };

  // ---- Buttons and chips -----------------------------------------------------------------------------------------
  ui.button = function button(o) {
    const el = h('button', {
      type: o.type || 'button', class: ['fam-btn', 'fam-btn--' + (o.variant || 'tonal')], disabled: Boolean(o.disabled),
      on: { click: (e) => { if (o.onClick) o.onClick(e); } },
    }, o.icon ? Fam.icon(o.icon) : null, h('span', { class: 'fam-btn__label' }, o.label));
    if (o.autofocus) el.dataset.autofocus = '';
    return el;
  };

  const KEBAB_NAME = 'More actions';
  const KEBAB_GENERIC = /^(more|actions|more actions)$/i;
  // Context from `o.context`, else from the caller's label: "Actions for X", "X actions", "More actions: X" all become "More actions for X".
  function kebabName(o) {
    const label = String(o.label).replace(/[\u2026.]+$/, '').trim();
    let context = o.context || null;
    if (!context && !KEBAB_GENERIC.test(label)) {
      const m = /^more actions(?: for|:)\s*(.+)$/i.exec(label) || /^actions for\s+(.+)$/i.exec(label) || /^(.+?)\s+actions$/i.exec(label);
      context = m ? m[1] : label;
    }
    return context ? KEBAB_NAME + ' for ' + context : KEBAB_NAME;
  }

  ui.iconButton = function iconButton(o) {
    if (!o.label) throw new Error('iconButton needs a label');
    // Decision #68: the accessible name of a vertical-ellipsis button starts with "More actions"; a context (row title, section) follows
    // as "More actions for <context>" so rows stay distinguishable (WCAG 2.4.6). The tooltip is "More actions".
    const kebab = o.icon === 'kebab-vertical';
    const name = kebab ? kebabName(o) : o.label;
    const el = h('button', {
      type: 'button', class: ['fam-iconbtn', o.toggled ? 'is-toggled' : '', o.size ? '' : 'is-auto'], title: kebab ? KEBAB_NAME : o.label, 'aria-label': name,
      'aria-pressed': o.toggled === undefined ? null : String(Boolean(o.toggled)), disabled: Boolean(o.disabled),
      on: { click: (e) => { if (o.onClick) o.onClick(e); } },
    }, Fam.icon(o.icon, { size: o.size || 20 }));
    return el;
  };

  ui.chip = function chip(o) {
    const el = h('span', { class: ['fam-chip', o.selected ? 'is-selected' : ''] });
    const main = h('button', {
      type: 'button', class: 'fam-chip__main', 'aria-pressed': o.onClick ? String(Boolean(o.selected)) : null,
      on: { click: (e) => { if (o.onClick) o.onClick(e); } },
    }, o.fileName ? Fam.icons.file(o.fileName, { size: 14 }) : (o.icon ? Fam.icon(o.icon, { size: 14 }) : null), h('span', null, o.label));
    el.append(main);
    el.setSelected = (on) => { el.classList.toggle('is-selected', on); main.setAttribute('aria-pressed', String(on)); };
    if (o.removable) el.append(h('button', { type: 'button', class: 'fam-chip__remove', 'aria-label': 'Remove ' + o.label, on: { click: () => o.onRemove && o.onRemove() } }, Fam.icon('close', { size: 12 })));
    return el;
  };

  ui.segmented = function segmented(o) {
    let value = o.value;
    const el = h('div', { class: 'fam-segmented', role: 'radiogroup', 'aria-label': o.label });
    const buttons = o.items.map((item) => {
      const b = h('button', {
        type: 'button', role: 'radio', class: 'fam-segmented__item', dataset: { id: item.id },
        on: { click: () => { if (value !== item.id) { value = item.id; sync(); o.onChange(item.id); } } },
      }, item.icon ? Fam.icon(item.icon, { size: 16 }) : null, h('span', null, item.label));
      return b;
    });
    function sync() { buttons.forEach((b) => { const on = b.dataset.id === value; b.setAttribute('aria-checked', String(on)); b.tabIndex = on ? 0 : -1; b.classList.toggle('is-selected', on); }); }
    el.addEventListener('keydown', (e) => {
      const i = buttons.findIndex((b) => b.dataset.id === value);
      const delta = e.key === 'ArrowRight' || e.key === 'ArrowDown' ? 1 : e.key === 'ArrowLeft' || e.key === 'ArrowUp' ? -1 : 0;
      if (!delta) return;
      e.preventDefault();
      const next = buttons[(i + delta + buttons.length) % buttons.length];
      next.click(); next.focus();
    });
    el.append(...buttons);
    sync();
    el.setValue = (v) => { value = v; sync(); };
    return el;
  };

  ui.tabs = function tabs(o) {
    let value = o.value;
    const el = h('div', { class: 'fam-tabs', role: 'tablist', 'aria-label': o.label });
    const buttons = o.items.map((item) => h('button', {
      type: 'button', role: 'tab', class: 'fam-tabs__tab', dataset: { id: item.id },
      on: { click: () => { if (value !== item.id) { value = item.id; sync(); o.onChange(item.id); } } },
    }, item.icon ? Fam.icon(item.icon, { size: 16 }) : null, h('span', null, item.label), item.badge ? h('span', { class: 'fam-badge' }, String(item.badge)) : null));
    function sync() { buttons.forEach((b) => { const on = b.dataset.id === value; b.setAttribute('aria-selected', String(on)); b.tabIndex = on ? 0 : -1; b.classList.toggle('is-selected', on); }); }
    el.addEventListener('keydown', (e) => {
      const i = buttons.findIndex((b) => b.dataset.id === value);
      const delta = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? -1 : 0;
      if (!delta) return;
      e.preventDefault();
      const next = buttons[(i + delta + buttons.length) % buttons.length];
      next.click(); next.focus();
    });
    el.append(...buttons);
    sync();
    el.setValue = (v) => { value = v; sync(); };
    return el;
  };

  // ---- Status icon (DEC-165) -------------------------------------------------------------------------------------
  // A 16 dp status icon with its accessible name: colour = status, shape = place and fork (status-icon.js). The box is as tall as
  // the surrounding line (1lh) and centres the shape, so it aligns with the title text's centre.
  ui.statusMark = function statusMark(spec, label) {
    const name = spec.status === 'running' ? 'running' : spec.location + (spec.fork ? '-fork' : '') + '-' + spec.status;
    const data = { icon: name, status: spec.status, location: spec.location, fork: String(Boolean(spec.fork)) };
    return h('span', { class: ['fam-bullet', 'fam-status--' + spec.status], role: 'img', 'aria-label': label, title: label, dataset: data }, Fam.statusIcon(spec));
  };
  // The icon of a session. Opts: folders (default: the current project of its computer).
  ui.stateBullet = function stateBullet(session, opts) {
    const folders = (opts && opts.folders) || Fam.model.workspaceFolders(session.computerId);
    const sessions = Fam.lib && Fam.lib.sessions;
    const archived = sessions && sessions.isArchivedNow ? sessions.isArchivedNow(session) : Boolean(session.archivedAt);
    const info = Fam.model.iconOf(session, folders, { archived });
    const word = sessions && sessions.stateWordOf ? sessions.stateWordOf(session).text : '';
    return ui.statusMark(info, Fam.model.describeIcon(info, word));
  };

  // ---- Lists -----------------------------------------------------------------------------------------------------
  function asNode(v) { return v instanceof Node ? v : v === undefined || v === null ? null : document.createTextNode(String(v)); }

  ui.listRow = function listRow(o) {
    const main = h('div', { class: 'fam-row__main' },
      h('div', { class: 'fam-row__title' }, asNode(o.title)),
      o.subtitle ? h('div', { class: 'fam-row__subtitle' }, asNode(o.subtitle)) : null);
    const meta = o.meta ? h('div', { class: 'fam-row__meta' }, asNode(o.meta)) : null;
    const kebab = o.menu ? ui.iconButton({ icon: 'kebab-vertical', label: 'Actions', onClick: (e) => { e.stopPropagation(); ui.menu({ anchor: e.currentTarget, items: o.menu, title: 'Actions' }); } }) : null;
    const press = h('div', { class: 'fam-row__press', tabindex: o.onClick || o.href ? '0' : null, role: o.onClick ? 'button' : null, 'aria-label': o.ariaLabel || null,
      on: { click: (e) => { if (o.onClick) o.onClick(e); }, keydown: (e) => { if (o.onClick && (e.key === 'Enter' || e.key === ' ')) { e.preventDefault(); o.onClick(e); } } } },
      o.leading || o.icon ? h('div', { class: 'fam-row__lead' }, o.leading || Fam.icon(o.icon, { size: 16 })) : null, main, meta);
    const li = h('li', { class: ['fam-row', o.selected ? 'is-selected' : '', o.busy ? 'is-busy' : ''], role: 'listitem', 'aria-current': o.selected ? 'true' : null }, press,
      o.trailing ? h('div', { class: 'fam-row__trail' }, o.trailing) : null, kebab);
    if (o.menu) ui.contextMenu(li, () => o.menu);
    return li;
  };

  ui.list = function list(o) {
    const el = h('ul', { class: 'fam-list', role: 'list', 'aria-label': o.ariaLabel });
    (o.items || []).forEach((i) => el.append(i));
    el.addEventListener('keydown', (e) => {
      const keys = { ArrowDown: 1, ArrowUp: -1 };
      if (!(e.key in keys) && e.key !== 'Home' && e.key !== 'End') return;
      const rows = Array.from(el.querySelectorAll('.fam-row__press[tabindex]'));
      const i = rows.indexOf(document.activeElement);
      if (i < 0) return;
      e.preventDefault();
      const next = e.key === 'Home' ? 0 : e.key === 'End' ? rows.length - 1 : Math.max(0, Math.min(rows.length - 1, i + keys[e.key]));
      rows[next].focus();
    });
    return el;
  };

  // ---- Feedback --------------------------------------------------------------------------------------------------
  // Banner: one 32 dp line (coloured 16 px icon, 12.5 px text with an ellipsis, at most one text action, an x). Neutral surface, 1 px
  // bottom border, no bar and no tint. Tapping the text expands up to 2 more lines. `chip` ({text, onClick}) is the "+N" chip of a group.
  const TONE_ICON = { info: 'info', warning: 'warning', error: 'error', success: 'check' };
  const TONE_PRIORITY = { error: 4, warning: 3, info: 2, success: 1 };
  ui.banner = function banner(o) {
    const tone = o.tone || 'info';
    const message = [o.title, o.text && (o.text instanceof Node ? o.text.textContent : o.text)].filter(Boolean).join(': ');
    const text = h('button', { type: 'button', class: 'fam-banner__text', 'aria-expanded': 'false', title: message, on: { click: () => {
      const open = el.classList.toggle('is-open');
      text.setAttribute('aria-expanded', String(open));
    } } }, message);
    const el = h('div', { class: ['fam-banner', 'fam-banner--' + tone], role: tone === 'error' ? 'alert' : 'status', dataset: { tone } },
      h('span', { class: 'fam-banner__icon' }, Fam.icon(TONE_ICON[tone], { size: 16 })), text);
    if (o.chip) el.append(h('button', { type: 'button', class: 'fam-banner__chip', 'aria-label': o.chip.label || 'Next message', on: { click: o.chip.onClick } }, o.chip.text));
    const action = o.actions && o.actions[0];
    if (action) el.append(h('button', { type: 'button', class: 'fam-banner__action', on: { click: action.onClick } }, action.label));
    if (o.dismissible) el.append(ui.iconButton({ icon: 'close', label: 'Dismiss', size: 14, onClick: () => { el.remove(); if (o.onDismiss) o.onDismiss(); } }));
    return el;
  };

  // At most one banner per pane: the most important is shown, the rest collapse into a "+N" chip that cycles them.
  ui.bannerGroup = function bannerGroup(initial) {
    const host = h('div', { class: 'fam-bannergroup' });
    let specs = [];
    let index = 0;
    function render() {
      Fam.clear(host);
      host.hidden = specs.length === 0;
      if (!specs.length) return;
      const more = specs.length - 1;
      host.append(ui.banner(Object.assign({}, specs[index], more ? { chip: { text: '+' + more, label: more + ' more messages, show next', onClick: () => { index = (index + 1) % specs.length; render(); } } } : {})));
    }
    host.set = (list) => { specs = list.slice().sort((a, b) => (TONE_PRIORITY[b.tone || 'info'] || 0) - (TONE_PRIORITY[a.tone || 'info'] || 0)); index = 0; render(); };
    host.set(initial || []);
    return host;
  };

  ui.skeleton = function skeleton(o) {
    const rows = (o && o.rows) || 3;
    const el = h('div', { class: 'fam-skeleton', 'aria-hidden': 'true' });
    for (let i = 0; i < rows; i += 1) el.append(h('div', { class: 'fam-skeleton__row' }, o && o.avatar ? h('span', { class: 'fam-skeleton__avatar' }) : null, h('span', { class: 'fam-skeleton__line' })));
    return h('div', { role: 'status', 'aria-label': 'Loading' }, el);
  };

  ui.emptyState = function emptyState(o) {
    return h('div', { class: 'fam-empty' },
      o.icon ? Fam.icon(o.icon, { size: 20 }) : null,
      h('h2', { class: 'fam-empty__title' }, o.title),
      o.text ? h('p', { class: 'fam-empty__text' }, asNode(o.text)) : null,
      o.actions && o.actions.length ? h('div', { class: 'fam-empty__actions' }, o.actions.map((a) => ui.button({ label: a.label, variant: a.variant || 'tonal', onClick: a.onClick }))) : null);
  };

  ui.progress = function progress(o) {
    const el = h('div', { class: 'fam-progress', role: 'progressbar', 'aria-label': o.label });
    const bar = h('div', { class: 'fam-progress__bar' });
    el.append(bar);
    function set(v) {
      if (v === undefined || v === null) { el.removeAttribute('aria-valuenow'); el.classList.add('is-indeterminate'); bar.style.width = ''; return; }
      el.classList.remove('is-indeterminate');
      el.setAttribute('aria-valuenow', String(Math.round(v * 100)));
      el.setAttribute('aria-valuemin', '0'); el.setAttribute('aria-valuemax', '100');
      bar.style.width = Math.round(v * 100) + '%';
    }
    set(o.value);
    el.set = set;
    return el;
  };

  ui.spinner = function spinner(label) {
    return h('span', { class: 'fam-spinner', role: 'status', 'aria-label': label || 'Loading' }, Fam.icon('loading~spin', { size: 20 }));
  };

  // Shows `skeleton` only after the delay, then `render(result)` or `error(err)`. Returns the host element.
  ui.whenLoading = function whenLoading(promise, o) {
    const host = h('div', { class: 'fam-loading' });
    const timer = Fam.clock.after(Fam.config.skeletonDelayMs, () => { host.replaceChildren(o.skeleton ? o.skeleton() : ui.skeleton({ rows: 3 })); });
    promise.then((r) => { timer.cancel(); host.replaceChildren(o.render(r)); }, (e) => { timer.cancel(); host.replaceChildren(o.error ? o.error(e) : ui.banner({ tone: 'error', title: 'Could not load', text: String(e && e.message) })); });
    return host;
  };

  // ---- Forms -----------------------------------------------------------------------------------------------------
  ui.textField = function textField(o) {
    const id = Fam.id('tf');
    // The placeholder is the label (kept for assistive tech as a hidden label); a visible label only with o.showLabel.
    const input = h(o.multiline ? 'textarea' : 'input', {
      id, class: ['fam-input', o.mono ? 'is-mono' : ''], type: o.multiline ? null : (o.type || 'text'), value: o.value || '', rows: o.multiline ? (o.rows || 2) : null,
      placeholder: o.placeholder || (o.showLabel ? null : o.label), autocomplete: 'off', 'aria-describedby': id + '-msg',
      on: { input: () => { if (o.onInput) o.onInput(input.value); }, keydown: (e) => { if (o.onSubmit && e.key === 'Enter' && !o.multiline) o.onSubmit(input.value); } },
    });
    const msg = h('div', { class: 'fam-field__msg', id: id + '-msg' });
    const el = h('div', { class: 'fam-field' }, h('label', { class: o.showLabel ? 'fam-field__label' : 'fam-sr-only', for: id }, o.label), input, msg);
    const api = {
      el, input, value: () => input.value, set: (v) => { input.value = v; },
      setError(m) { input.setAttribute('aria-invalid', m ? 'true' : 'false'); msg.textContent = m || o.helper || ''; msg.classList.toggle('is-error', Boolean(m)); },
    };
    api.setError(o.error);
    return api;
  };

  function checkRow(type, o) {
    const id = Fam.id(type);
    const input = h('input', { id, type, class: 'fam-check', checked: Boolean(o.checked), role: type === 'checkbox' && o.switch ? 'switch' : null, on: { change: () => o.onChange && o.onChange(input.checked) } });
    const iconName = o.icon || Fam.icons.forAction(o.label);
    const el = h('label', { class: ['fam-checkrow', o.switch ? 'is-switch' : ''], for: id }, iconName ? Fam.icon(iconName, { size: 16 }) : null, h('span', { class: 'fam-checkrow__text' }, h('span', { class: 'fam-checkrow__label' }, o.label), o.text ? h('span', { class: 'fam-checkrow__help' }, o.text) : null), input);
    return { el, input, value: () => input.checked, set: (v) => { input.checked = v; } };
  }
  ui.switchRow = (o) => checkRow('checkbox', Object.assign({ switch: true }, o));
  ui.checkboxRow = (o) => checkRow('checkbox', o);

  ui.radioGroup = function radioGroup(o) {
    const name = Fam.id('rg');
    const el = h('div', { class: 'fam-radiogroup', role: 'radiogroup', 'aria-label': o.label });
    o.options.forEach((opt) => {
      const id = Fam.id('r');
      const input = h('input', { id, type: 'radio', name, class: 'fam-check', checked: opt.value === o.value, on: { change: () => o.onChange && o.onChange(opt.value) } });
      const optIcon = opt.icon || Fam.icons.forAction(opt.label);
      el.append(h('label', { class: 'fam-checkrow', for: id }, optIcon ? Fam.icon(optIcon, { size: 16 }) : null, h('span', { class: 'fam-checkrow__text' }, h('span', { class: 'fam-checkrow__label' }, opt.label), opt.text ? h('span', { class: 'fam-checkrow__help' }, opt.text) : null), input));
    });
    return { el, value: () => { const c = el.querySelector('input:checked'); return c ? o.options[Array.from(el.querySelectorAll('input')).indexOf(c)].value : undefined; } };
  };

  // Compact ghost dropdown (Addendum W3): the current option label and a chevron in a 28 dp button (32 dp on touch). It opens
  // `ui.menu` anchored to the button with a check on the current value. o: {label, options:[{value,label,icon?}], value, onChange(value),
  // icon? (icon of every option without its own), showLabel?}. Returns {el, input (the button), value(), set(value)}.
  const SELECT_FALLBACK_ICON = 'list-selection';
  ui.select = function select(o) {
    const id = Fam.id('sel');
    let value = o.value;
    const optionOf = (v) => o.options.find((opt) => opt.value === v) || o.options[0];
    const text = h('span', { class: 'fam-select__text' });
    let handle = null;
    const button = h('button', {
      id, type: 'button', class: 'fam-select', 'aria-haspopup': 'menu', 'aria-expanded': 'false',
      on: {
        click: () => open(),
        keydown: (e) => { if (e.key === 'ArrowDown') { e.preventDefault(); open(); } },
      },
    }, text, Fam.icon('chevron-down', { size: 16 }));
    function paint() {
      const current = optionOf(value).label;
      text.textContent = current;
      button.setAttribute('aria-label', o.label + ': ' + current);
      button.title = o.label + ': ' + current;
    }
    function open() {
      if (handle) return;
      button.setAttribute('aria-expanded', 'true');
      handle = ui.menu({
        title: o.label, anchor: button,
        items: o.options.map((opt) => ({
          label: opt.label, icon: opt.icon || Fam.icons.forAction(opt.label) || o.icon || SELECT_FALLBACK_ICON, checked: opt.value === value,
          onClick: () => { if (opt.value !== value) { value = opt.value; paint(); if (o.onChange) o.onChange(value); } },
        })),
      });
      handle.closed.then(() => { handle = null; button.setAttribute('aria-expanded', 'false'); });
    }
    paint();
    const el = h('div', { class: 'fam-field fam-field--select' }, h('label', { class: o.showLabel ? 'fam-field__label' : 'fam-sr-only', for: id }, o.label), button);
    return { el, input: button, value: () => value, set: (v) => { value = v; paint(); } };
  };

  // 40 dp header of a support pane: icon, title, close button.
  ui.paneHeader = function paneHeader(o) {
    return h('div', { class: 'fam-paneheader' }, Fam.icon(o.icon, { size: 16 }), h('span', { class: 'fam-paneheader__title' }, o.title),
      ui.iconButton({ icon: 'close', label: o.closeLabel || 'Close', size: 16, onClick: o.onClose || (() => Fam.router.closeSupport()) }));
  };

  // Scrolls a scroller to the top (smooth, instant under reduced motion).
  ui.scrollToTop = function scrollToTop(el) {
    el.scrollTo({ top: 0, behavior: Fam.layout.get().reducedMotion || window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
  };

  // A block group. A heading is drawn only when `title` is given.
  ui.section = function section(o) {
    return h('section', { class: 'fam-section' }, o.title ? h('h3', { class: 'fam-section__title' }, o.title) : null, o.body);
  };

  ui.fab = function fab(o) {
    return h('button', { type: 'button', class: ['fam-fab', o.extended ? 'is-extended' : ''], 'aria-label': o.label, title: o.label, on: { click: (e) => o.onClick(e) } },
      Fam.icon(o.icon, { size: 24 }), o.extended ? h('span', null, o.label) : null);
  };
}(window.Fam = window.Fam || {}));
