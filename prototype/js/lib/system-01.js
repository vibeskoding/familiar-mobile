(function (Fam) {
  'use strict';
  // system-01: quiet one-line banner (redesign O2) and a one-banner-per-pane stack (owner b15-sys-lib).
  //   Fam.lib.system.banner({id?, tone, title?, text?, actions?, dismissible?, onDismiss?, trailing?, live?, autoHideMs?,
  //     clock?}) -> {el, update(patch), dismiss(), isDismissed()}
  //   Fam.lib.system.bannerStack({clock?}) -> {el, set(specs), count(), dispose()}
  // Banner: one 32 dp line, a 16 px tone icon, 12.5 px regular text cut with an ellipsis (the title, else the text),
  // at most one text action (the first of `actions`), and an x when dismissible. No bar, no tint: neutral surface and
  // a 1 px bottom border. Tapping the text shows title and text inline in at most 3 lines. The full text is the
  // accessible name of the text button. `trailing` is a node placed before the x (the stack puts its "+N" chip there).
  // Stack: shows only the most important spec (error, warning, info, success; then list order). The others collapse
  // into a "+N" chip that cycles through them. Specs need a unique `key`; a spec that leaves the list is forgotten, a
  // dismissed one stays hidden while its key stays in the list. `autoHideMs` runs on `clock` (pass the screen ctx so
  // it is disposed with the screen). Complexity: set() is O(n log n) for n specs; n is at most a handful per pane.

  const ICON_SIZE = 16;
  const TONE_ICON = Object.freeze({ info: 'info', success: 'check', warning: 'warning', error: 'error' });
  const DEFAULT_TONE = 'info';
  const TONE_RANK = Object.freeze({ error: 0, warning: 1, info: 2, success: 3 });
  const LIVE_ROLE = Object.freeze({ polite: 'status', assertive: 'alert' });
  const DEFAULT_LIVE = 'polite';
  const LABEL = Object.freeze({
    dismiss: 'Dismiss',
    chip: (n) => '+' + n,
    chipName: (n) => n + (n === 1 ? ' more notice. Show the next one.' : ' more notices. Show the next one.'),
  });

  const plain = (value) => Fam.text.safe(value instanceof Node ? value.textContent : String(value === undefined || value === null ? '' : value));

  function summaryOf(spec) { return spec.title ? plain(spec.title) : plain(spec.text); }
  function fullTextOf(spec) { return [spec.title, spec.text].filter(Boolean).map(plain).join(' '); }
  function firstAction(spec) { return spec.actions && spec.actions.length ? spec.actions[0] : null; }

  function liveRegion(id, live) {
    if (live === 'off') return Fam.h('div', { class: 'fam-sysbanner-live', id: id || null });
    const politeness = LIVE_ROLE[live] ? live : DEFAULT_LIVE;
    return Fam.h('div', { class: 'fam-sysbanner-live', id: id || null, role: LIVE_ROLE[politeness], aria: { atomic: 'true' } });
  }

  // ---- banner -----------------------------------------------------------------------------------------------

  function banner(spec) {
    const state = { spec: Object.assign({}, spec), dismissed: false, expanded: false, timer: null };
    const region = liveRegion(state.spec.id, state.spec.live);
    const clock = state.spec.clock || Fam.clock;

    const iconSlot = Fam.h('span', { class: 'fam-sysbanner__icon' });
    const text = Fam.h('button', { type: 'button', class: 'fam-sysbanner__text', on: { click: toggle } });
    const actionSlot = Fam.h('span', { class: 'fam-sysbanner__slot' });
    const trailingSlot = Fam.h('span', { class: 'fam-sysbanner__slot' });
    const close = Fam.h('button', { type: 'button', class: 'fam-sysbanner__close', aria: { label: LABEL.dismiss }, title: LABEL.dismiss, on: { click: () => finish('dismissed') } },
      Fam.icon('close', { size: ICON_SIZE }));
    const root = Fam.h('div', { class: 'fam-sysbanner' }, iconSlot, text, actionSlot, trailingSlot, close);
    region.append(root);

    function finish(reason) {
      if (state.dismissed) return;
      state.dismissed = true;
      if (state.timer) state.timer.cancel();
      region.remove();
      if (typeof state.spec.onDismiss === 'function') state.spec.onDismiss(reason);
    }

    function toggle() {
      state.expanded = !state.expanded;
      paint();
    }

    function paintIcon(tone) {
      const name = TONE_ICON[tone];
      if (iconSlot.dataset.name === name) return;
      iconSlot.dataset.name = name;
      iconSlot.replaceChildren(Fam.icon(name, { size: ICON_SIZE }));
    }

    // The button calls the latest onClick, so a caller can pass fresh closures without a rebuild (and without losing focus).
    function paintAction(action) {
      const key = action ? String(action.label) : '';
      if (actionSlot.dataset.key === key) return;
      actionSlot.dataset.key = key;
      actionSlot.replaceChildren();
      if (!action) return;
      actionSlot.append(Fam.h('button', {
        type: 'button',
        class: 'fam-sysbanner__action',
        on: { click: () => { const current = firstAction(state.spec); if (current && current.onClick) current.onClick(); } },
      }, key));
    }

    function paint() {
      const s = state.spec;
      const tone = TONE_ICON[s.tone] ? s.tone : DEFAULT_TONE;
      const summary = summaryOf(s);
      const full = fullTextOf(s);
      root.dataset.tone = tone;
      root.dataset.expanded = String(state.expanded);
      paintIcon(tone);
      text.textContent = state.expanded ? full : summary;
      text.setAttribute('aria-expanded', String(state.expanded));
      if (full !== summary) text.setAttribute('aria-label', full); else text.removeAttribute('aria-label');
      paintAction(firstAction(s));
      trailingSlot.replaceChildren(...(s.trailing ? [s.trailing] : []));
      close.hidden = !s.dismissible;
    }

    function armAutoHide() {
      if (state.timer) state.timer.cancel();
      state.timer = null;
      if (state.spec.autoHideMs > 0) state.timer = clock.after(state.spec.autoHideMs, () => finish('timeout'));
    }

    paint();
    armAutoHide();
    return {
      el: region,
      update(patch) {
        if (state.dismissed) return;
        state.spec = Object.assign(state.spec, patch);
        paint();
        if ('autoHideMs' in patch) armAutoHide();
      },
      dismiss() { finish('dismissed'); },
      isDismissed() { return state.dismissed; },
    };
  }

  // ---- stack (at most one banner per pane) -------------------------------------------------------------------

  const byImportance = (a, b) => (TONE_RANK[a.spec.tone] === undefined ? TONE_RANK.info : TONE_RANK[a.spec.tone])
    - (TONE_RANK[b.spec.tone] === undefined ? TONE_RANK.info : TONE_RANK[b.spec.tone]) || a.order - b.order;

  function bannerStack(options) {
    const clock = (options && options.clock) || Fam.clock;
    const region = liveRegion(null, DEFAULT_LIVE);
    region.classList.add('fam-sysbanner-stack');
    region.hidden = true;
    const chip = Fam.h('button', { type: 'button', class: 'fam-sysbanner__chip', on: { click: cycle } });
    const dismissed = new Set();
    const timers = new Map();
    let items = []; // {key, spec, order}
    let visible = []; // not dismissed, by importance
    let shownKey = null;
    let shown = null; // {key, handle}

    function forget(key) {
      dismissed.delete(key);
      const timer = timers.get(key);
      if (timer) timer.cancel();
      timers.delete(key);
    }

    function hide(key, reason) {
      const item = items.find((it) => it.key === key);
      dismissed.add(key);
      if (item && typeof item.spec.onDismiss === 'function') item.spec.onDismiss(reason);
      refresh();
    }

    function armAutoHide(item) {
      if (!(item.spec.autoHideMs > 0) || timers.has(item.key)) return;
      timers.set(item.key, clock.after(item.spec.autoHideMs, () => hide(item.key, 'timeout')));
    }

    function render() {
      const item = visible.find((it) => it.key === shownKey);
      if (!item) {
        if (shown) shown.handle.el.remove();
        shown = null;
        region.hidden = true;
        return;
      }
      const others = visible.length - 1;
      chip.textContent = LABEL.chip(others);
      chip.setAttribute('aria-label', LABEL.chipName(others));
      const spec = Object.assign({}, item.spec, {
        live: 'off', clock, trailing: others > 0 ? chip : null, onDismiss: (reason) => hide(item.key, reason),
      });
      delete spec.autoHideMs;
      region.hidden = false;
      if (shown && shown.key === item.key && !shown.handle.isDismissed()) {
        shown.handle.update(spec);
        return;
      }
      const hadFocus = document.activeElement === chip;
      if (shown) shown.handle.el.remove();
      shown = { key: item.key, handle: banner(spec) };
      region.append(shown.handle.el);
      if (hadFocus) chip.focus();
    }

    function refresh() {
      visible = items.filter((it) => !dismissed.has(it.key)).sort(byImportance);
      if (!visible.some((it) => it.key === shownKey)) shownKey = visible.length ? visible[0].key : null;
      render();
    }

    function cycle() {
      if (visible.length < 2) return;
      const index = visible.findIndex((it) => it.key === shownKey);
      shownKey = visible[(index + 1) % visible.length].key;
      render();
    }

    return {
      el: region,
      set(specs) {
        items = (specs || []).filter(Boolean).map((spec, order) => ({ key: spec.key, spec, order }));
        const keys = new Set(items.map((it) => it.key));
        Array.from(new Set([...dismissed, ...timers.keys()])).filter((key) => !keys.has(key)).forEach(forget);
        items.forEach(armAutoHide);
        refresh();
      },
      count() { return visible.length; },
      dispose() {
        timers.forEach((timer) => timer.cancel());
        timers.clear();
        items = [];
        refresh();
      },
    };
  }

  Fam.lib = Fam.lib || {};
  Fam.lib.system = Object.assign(Fam.lib.system || {}, { banner, bannerStack });
}(window.Fam = window.Fam || {}));
