(function (Fam) {
  'use strict';
  // SC-83 Notification shade and heads-up (simulated Android system UI). Notification state lives in Fam.notify
  // (core); this file only draws it: heads-up card, status-bar icons, the pull-down shade.
  const h = Fam.h;
  const MAX_STATUS_ICONS = 4;
  const PULL_THRESHOLD_PX = Fam.config.statusbarHeight;
  const CHANNEL_ICON = { 'needs-you': 'bell-dot', finished: 'check', failed: 'error', connection: 'debug-disconnect', update: 'cloud-download' };
  const FALLBACK_ICON = 'bell';
  const SHADE_LABEL = 'Notifications';
  const EMPTY_TITLE = 'No notifications';
  const EMPTY_TEXT = 'New alerts from your computers show up here.';
  const FOCUS_FALLBACK = '[data-act="close"]';

  const shade = () => Fam.lib.system.shade;
  const byId = (id) => Fam.notify.list().find((n) => n.id === id) || null;
  const showsDetails = () => Fam.notify.lockScreenDetails();

  // What a screen reader hears: never the command or path while the phone is locked without details.
  function spokenText(n) {
    if (Fam.device.phoneLocked() && !showsDetails()) return n.publicTitle || n.title;
    return n.text ? n.title + '. ' + n.text : n.title;
  }

  function wantsHeadsUp(n) {
    return n.headsUp !== false && n.channel !== 'foreground' && !Fam.device.phoneLocked() && !Fam.notify.isShadeOpen();
  }

  // ---- DOM skeleton ------------------------------------------------------------------------------------------------
  function createView() {
    const headsUp = h('div', { class: 'sc83__headsup', dataset: { open: 'false' } });
    const scrim = h('div', { class: 'sc83__scrim', on: { click: () => Fam.notify.closeShade() } });
    const time = h('h2', { class: 'sc83__time' });
    const date = h('p', { class: 'sc83__date' });
    const clearAll = Fam.ui.button({ label: 'Clear all', variant: 'text', onClick: clearDismissible });
    clearAll.dataset.act = 'clear';
    const close = Fam.ui.iconButton({ icon: 'chevron-up', label: 'Close notifications', onClick: () => Fam.notify.closeShade() });
    close.dataset.act = 'close';
    const body = h('div', { class: 'sc83__scroll' });
    const panel = h('section', { class: 'sc83__shade', role: 'dialog', 'aria-modal': 'true', 'aria-label': SHADE_LABEL },
      h('header', { class: 'sc83__head' }, h('div', null, time, date), h('div', { class: 'sc83__tools' }, clearAll, close)), body);
    const root = h('div', { class: 'sc83', dataset: { screen: 'SC-83', part: 'root', shade: 'closed' } }, headsUp, scrim, panel);
    return { root, headsUp, scrim, panel, body, time, date, clearAll };
  }

  function clearDismissible() {
    Fam.notify.list().filter((n) => !n.ongoing).forEach((n) => Fam.notify.cancel(n.id));
  }

  function groupSection(group) {
    const items = group.items.map((n) => h('li', { class: 'sc83__item' }, shade().card(n)));
    return h('section', { class: 'sc83__group', 'aria-label': group.label },
      h('h3', { class: 'sc83__group-title' }, group.label + ' · ' + group.items.length), h('ul', { class: 'sc83__list' }, items));
  }

  // ---- shade --------------------------------------------------------------------------------------------------------
  function createShade(view, scope) {
    let opener = null;
    let release = null;

    function focusSnapshot() {
      const active = document.activeElement;
      const card = active && active.closest && active.closest('[data-nid]');
      return view.panel.contains(active) ? { nid: card && card.dataset.nid, act: active.dataset && active.dataset.act } : null;
    }

    function restoreFocus(snap) {
      if (!snap) return;
      const sel = snap.nid ? '[data-nid="' + CSS.escape(snap.nid) + '"] [data-act="' + snap.act + '"]' : '[data-act="' + snap.act + '"]';
      const target = view.panel.querySelector(sel) || view.panel.querySelector(FOCUS_FALLBACK);
      if (target) target.focus({ preventScroll: true });
    }

    function render() {
      const snap = focusSnapshot();
      const items = Fam.notify.list();
      const now = Fam.clock.now();
      view.time.textContent = Fam.format.time(now);
      view.date.textContent = Fam.format.date(now);
      view.clearAll.disabled = !items.some((n) => !n.ongoing);
      Fam.clear(view.body);
      if (!items.length) view.body.append(Fam.ui.emptyState({ icon: 'bell-slash', title: EMPTY_TITLE, text: EMPTY_TEXT }));
      else shade().groupByComputer(items).forEach((g) => view.body.append(groupSection(g)));
      restoreFocus(snap);
    }

    function open() {
      if (Fam.device.phoneLocked()) { Fam.notify.closeShade(); return; } // the lock screen lists them instead (SC-84)
      view.root.dataset.shade = 'open';
      opener = document.activeElement;
      release = Fam.a11y.trap(view.panel);
      render();
      Fam.a11y.focusFirst(view.panel);
    }

    function close() {
      if (view.root.dataset.shade === 'closed') return;
      view.root.dataset.shade = 'closed';
      if (release) { release(); release = null; }
      if (opener && opener.isConnected) opener.focus({ preventScroll: true });
      opener = null;
    }

    scope.listen(view.root, 'keydown', (e) => {
      if (e.key !== 'Escape' || view.root.dataset.shade !== 'open') return;
      e.stopPropagation();
      Fam.notify.closeShade();
    });
    return { open, close, render, isOpen: () => view.root.dataset.shade === 'open' };
  }

  // ---- heads-up -----------------------------------------------------------------------------------------------------
  // One card at a time for headsUpMs of simulated time; later ones wait in a queue. Hover or focus pauses the timer.
  function createHeadsUp(view, scope) {
    const queue = [];
    let current = null;

    function arm() {
      if (current) current.timer = scope.after(Fam.config.headsUpMs, hide);
    }

    function pause() {
      if (current && current.timer) { current.timer.cancel(); current.timer = null; }
    }

    function resume() {
      if (current && !current.timer) arm();
    }

    function showNext() {
      if (current || !queue.length) return;
      const n = byId(queue.shift());
      if (!n) { showNext(); return; }
      current = { id: n.id, timer: null };
      Fam.clear(view.headsUp).append(shade().card(n, { public: Fam.device.phoneLocked() }));
      view.headsUp.dataset.open = 'true';
      arm();
    }

    function hide() {
      if (!current) return;
      pause();
      current = null;
      view.headsUp.dataset.open = 'false';
      Fam.clear(view.headsUp);
      showNext();
    }

    function enqueue(id) {
      queue.push(id);
      showNext();
    }

    function drop(id) {
      const i = queue.indexOf(id);
      if (i >= 0) queue.splice(i, 1);
      if (current && current.id === id) hide();
    }

    function refresh(n) {
      if (current && current.id === n.id) Fam.clear(view.headsUp).append(shade().card(n));
    }

    function clearAll() {
      queue.length = 0;
      hide();
    }

    ['pointerenter', 'focusin'].forEach((type) => scope.listen(view.headsUp, type, pause));
    ['pointerleave', 'focusout'].forEach((type) => scope.listen(view.headsUp, type, resume));
    return { enqueue, drop, refresh, clearAll };
  }

  // ---- status bar: notification icons and the pull-down gesture ------------------------------------------------------
  function createStatus(scope, toggle) {
    let host = null;
    let cluster = null;

    function mount() {
      const bar = Fam.shell.statusbar;
      if (host === bar || !bar) return;
      host = bar;
      const button = h('button', { type: 'button', class: 'sc83__status-button', 'aria-expanded': 'false', 'aria-haspopup': 'dialog', on: { click: toggle } });
      cluster = h('span', { class: 'sc83__status', dataset: { screen: 'SC-83', part: 'status' } }, button);
      bar.append(cluster);
      let startY = null;
      scope.listen(bar, 'pointerdown', (e) => { startY = e.clientY; });
      scope.listen(document, 'pointermove', (e) => {
        if (startY !== null && e.clientY - startY > PULL_THRESHOLD_PX * Fam.device.scale()) { startY = null; Fam.notify.openShade(); }
      });
      scope.listen(document, 'pointerup', () => { startY = null; });
    }

    function iconsFor(items) {
      const channels = [];
      items.forEach((n) => { if (n.channel !== 'foreground' && channels.indexOf(n.channel) < 0) channels.push(n.channel); });
      return channels.slice(0, MAX_STATUS_ICONS).map((c) => Fam.icon(CHANNEL_ICON[c] || FALLBACK_ICON, { size: 14 }));
    }

    function render(items, open) {
      mount();
      if (!cluster) return;
      const button = cluster.firstChild;
      const count = items.length;
      Fam.clear(button).append(...iconsFor(items));
      if (!button.firstChild) button.append(Fam.icon(FALLBACK_ICON, { size: 14 }));
      button.setAttribute('aria-label', SHADE_LABEL + (count ? ', ' + count : ''));
      button.setAttribute('aria-expanded', String(open));
    }
    return { render };
  }

  // ---- wiring -------------------------------------------------------------------------------------------------------
  Fam.shell.onReady((layer, statusbar, scope) => {
    const view = createView();
    const shadeUi = createShade(view, scope);
    const headsUp = createHeadsUp(view, scope);
    const status = createStatus(scope, () => (shadeUi.isOpen() ? Fam.notify.closeShade() : Fam.notify.openShade()));
    const seen = new Set(); // ids already announced, so an in-place update does not alert again
    layer.append(view.root);
    shade().mirrorLayout(view.root);

    const renderStatus = () => status.render(Fam.notify.list(), shadeUi.isOpen());
    const redraw = () => {
      if (shadeUi.isOpen()) shadeUi.render();
      renderStatus();
    };

    scope.on('shade:post', ({ id }) => {
      const n = byId(id);
      if (!n) return;
      const first = !seen.has(id);
      seen.add(id);
      redraw();
      if (!first) { headsUp.refresh(n); return; }
      Fam.a11y.announce(spokenText(n), n.channel === 'needs-you' ? 'assertive' : 'polite');
      if (wantsHeadsUp(n)) headsUp.enqueue(id);
    });
    scope.on('shade:update', ({ id }) => { redraw(); const n = byId(id); if (n) headsUp.refresh(n); });
    scope.on('shade:cancel', ({ id }) => { seen.delete(id); headsUp.drop(id); redraw(); });
    scope.on('shade:open', () => { headsUp.clearAll(); shadeUi.open(); renderStatus(); });
    scope.on('shade:close', () => { shadeUi.close(); renderStatus(); });
    scope.on('device:change', () => { if (Fam.device.phoneLocked()) { headsUp.clearAll(); Fam.notify.closeShade(); } });
    scope.on('clock:minute', () => { if (shadeUi.isOpen()) shade().refreshAges(view.panel); });
    scope.on('app:reset', () => { seen.clear(); headsUp.clearAll(); shadeUi.close(); redraw(); });
    redraw();
  });
}(window.Fam = window.Fam || {}));
