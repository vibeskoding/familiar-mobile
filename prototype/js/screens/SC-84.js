(function (Fam) {
  'use strict';
  // SC-84 Lock screen (simulated keyguard). Shows notifications in their public version ("A session needs you")
  // unless "Show details on the lock screen" is on. Open and the keyguard prompt wait for "Unlock phone".
  const h = Fam.h;
  const UNLOCK_LABEL = 'Unlock phone';
  const CANCEL_LABEL = 'Cancel';
  const PROMPT_TITLE = 'Unlock to continue';
  const PROMPT_TEXT = 'Unlock your phone to open this notification.';
  const LOCKED_LABEL = 'Lock screen';
  const LIVE_CLASS = 'fam-sr-only';

  const shade = () => Fam.lib.system.shade;

  function createView() {
    const time = h('h2', { class: 'sc84__time' });
    const date = h('p', { class: 'sc84__date' });
    const list = h('ul', { class: 'sc84__list', 'aria-label': 'Notifications' });
    const promptTitle = h('h3', { class: 'sc84__prompt-title' }, PROMPT_TITLE);
    const promptText = h('p', { class: 'sc84__prompt-text' }, PROMPT_TEXT);
    const unlock = Fam.ui.button({ label: UNLOCK_LABEL, variant: 'filled', autofocus: true });
    const cancel = Fam.ui.button({ label: CANCEL_LABEL, variant: 'text' });
    const prompt = h('div', { class: 'sc84__prompt' }, promptTitle, promptText);
    const actions = h('div', { class: 'sc84__actions' }, unlock, cancel);
    const root = h('section', { class: 'sc84', role: 'region', 'aria-label': LOCKED_LABEL, dataset: { screen: 'SC-84', part: 'root', locked: 'false', prompt: 'false' } },
      h('header', { class: 'sc84__clock' }, time, date), list, prompt, actions);
    return { root, time, date, list, unlock, cancel };
  }

  // The rest of the app is inert while the phone is locked: no focus, no screen-reader access.
  function setBehindInert(layer, inert) {
    Array.from(Fam.shell.appEl().children)
      .filter((el) => el !== layer && !el.classList.contains(LIVE_CLASS))
      .forEach((el) => { el.inert = inert; });
  }

  function renderClock(view) {
    const now = Fam.clock.now();
    view.time.textContent = Fam.format.time(now);
    view.date.textContent = Fam.format.date(now);
  }

  function renderList(view) {
    const pub = !Fam.notify.lockScreenDetails();
    Fam.clear(view.list);
    shade().groupByComputer(Fam.notify.list()).forEach((g) => g.items.forEach((n) => {
      view.list.append(h('li', { class: 'sc84__item' }, shade().card(n, { public: pub })));
    }));
  }

  // Keyguard prompt: one pending request at a time; resolved true by any unlock, false by Cancel or Esc.
  function createKeyguard(view, scope) {
    let pending = null; // {promise, resolve}

    function settle(ok) {
      if (!pending) return;
      const { resolve } = pending;
      pending = null;
      view.root.dataset.prompt = 'false';
      resolve(ok);
    }

    function request() {
      if (!Fam.device.phoneLocked()) return Promise.resolve(true);
      if (pending) return pending.promise;
      view.root.dataset.prompt = 'true';
      view.unlock.focus({ preventScroll: true });
      let resolve = null;
      const promise = new Promise((res) => { resolve = res; });
      pending = { promise, resolve };
      return promise;
    }

    view.unlock.addEventListener('click', () => Fam.device.setPhoneLocked(false));
    view.cancel.addEventListener('click', () => settle(false));
    scope.listen(view.root, 'keydown', (e) => {
      if (e.key !== 'Escape' || view.root.dataset.prompt !== 'true') return;
      e.stopPropagation();
      settle(false);
    });
    return { request, settle };
  }

  Fam.shell.onReady((layer, statusbar, scope) => {
    const view = createView();
    const keyguard = createKeyguard(view, scope);
    let opener = null;
    layer.append(view.root);
    shade().mirrorLayout(view.root);
    Fam.device.setKeyguardHandler(keyguard.request);

    function sync() {
      const locked = Fam.device.phoneLocked();
      const was = view.root.dataset.locked === 'true';
      view.root.dataset.locked = String(locked);
      setBehindInert(layer, locked);
      if (locked && !was) { opener = document.activeElement; renderClock(view); renderList(view); view.unlock.focus({ preventScroll: true }); }
      if (!locked) {
        keyguard.settle(true);
        if (was) shade().engageAppLock(); // the phone was locked, so the app was away: app lock follows
        if (was && opener && opener.isConnected) opener.focus({ preventScroll: true });
        if (was) opener = null;
      }
    }

    const refresh = () => { if (view.root.dataset.locked === 'true') renderList(view); };
    ['shade:post', 'shade:update', 'shade:cancel'].forEach((event) => scope.on(event, refresh));
    scope.subscribe('app', refresh);
    scope.on('device:change', sync);
    scope.on('clock:minute', () => { if (view.root.dataset.locked === 'true') { renderClock(view); shade().refreshAges(view.list); } });
    scope.on('app:reset', sync);
    sync();
  });
}(window.Fam = window.Fam || {}));
