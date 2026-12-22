(function (Fam) {
  'use strict';
  const h = Fam.h;
  const DESTS = ['inbox', 'setup'];
  const normDest = (d) => (d === 'setup' ? 'setup' : 'inbox');
  const MAX_VISIBLE_ACTIONS = 2;

  // ---- Screen registry -------------------------------------------------------------------------------------------
  const screens = new Map();

  Fam.registerScreen = function registerScreen(id, def) {
    const existing = screens.get(id);
    if (existing && !existing.placeholder) throw new Error('Screen ' + id + ' is already registered');
    if (typeof def.render !== 'function') throw new Error('Screen ' + id + ' needs render(ctx, el)');
    screens.set(id, Object.assign({ id, kind: 'pane', module: 'unknown' }, def, { placeholder: Boolean(def.placeholder) }));
  };

  Fam.screens = {
    get(id) { return screens.get(id); },
    has(id) { return screens.has(id); },
    list() { return Array.from(screens.values()); },
  };

  Fam.placeholder = function placeholder(id) {
    const row = Fam.catalogById[id];
    if (!row) throw new Error('No catalog entry for ' + id);
    Fam.registerScreen(id, {
      placeholder: true, title: row.title, module: row.module, kind: row.kind, route: row.route,
      render(ctx) {
        ctx.setTitle(row.title);
        ctx.body.append(Fam.ui.emptyState({
          icon: 'tools',
          title: id + ' ' + row.title,
          text: 'Placeholder. Owned by the ' + row.module + ' module; the builder replaces js/screens/' + id + '.js.',
        }), h('pre', { class: 'fam-placeholder__params' }, 'params: ' + JSON.stringify(ctx.params) + '\nroute: ' + (row.route || 'none (overlay)')));
      },
    });
  };

  // ---- Router state ----------------------------------------------------------------------------------------------
  const stacks = {};
  DESTS.forEach((d) => { stacks[d] = []; });
  let active = 'inbox';

  const titleOf = (def, params) => (typeof def.title === 'function' ? def.title(params) : def.title || def.id);

  function defaultSlot(id, def, opts) {
    return (opts && opts.slot) || (Fam.routes.slotOf(id) !== 'detail' ? Fam.routes.slotOf(id) : (def && def.slot) || 'detail');
  }

  // ---- ctx -------------------------------------------------------------------------------------------------------
  function buildAppbar(entry) {
    const back = Fam.h('span', { class: 'fam-appbar__lead' });
    const title = h('h1', { class: 'fam-appbar__title', tabindex: '-1' });
    const subtitle = h('p', { class: 'fam-appbar__subtitle' });
    const actions = h('div', { class: 'fam-appbar__actions' });
    const el = h('header', { class: 'fam-appbar' }, back, h('div', { class: 'fam-appbar__text' }, title, subtitle), actions);
    return { el, back, title, subtitle, actions, entry };
  }

  function renderBack(bar) {
    const entry = bar.entry;
    const idx = stacks[entry.dest].indexOf(entry);
    const lay = Fam.layout.get();
    const closing = entry.slot === 'support' && Fam.shell.supportBeside();
    const isFirstDetail = idx > 0 && entry.slot === 'detail' && stacks[entry.dest].slice(0, idx).every((e) => e.slot === 'list');
    const sig = idx <= 0 || (isFirstDetail && Fam.shell.sidebarPermanent()) ? 'none' : String(closing);
    if (bar.sig === sig) return;
    bar.sig = sig;
    Fam.clear(bar.back);
    if (sig === 'none') return;
    bar.back.append(Fam.ui.iconButton({
      icon: closing ? 'close' : 'arrow-left', label: closing ? 'Close pane' : 'Back', onClick: () => Fam.router.back(),
    }));
  }

  function createCtx(entry, def, root, scope, bar, body, dock) {
    const visibilityListeners = new Set();
    const ctx = {
      id: entry.screen, params: entry.params, entry,
      appbar: bar.el, body, dock,
      store: Fam.store,
      layout: Fam.layout,
      setTitle(text) { bar.title.textContent = text; root.setAttribute('aria-label', text); },
      setSubtitle(text) { bar.subtitle.textContent = text || ''; bar.subtitle.hidden = !text; },
      setActions(list) {
        Fam.clear(bar.actions);
        const shown = list.slice(0, MAX_VISIBLE_ACTIONS);
        const rest = list.slice(MAX_VISIBLE_ACTIONS);
        shown.forEach((a) => {
          const btn = Fam.ui.iconButton({ icon: a.icon, label: a.label, onClick: () => (a.menu ? Fam.ui.menu({ anchor: btn, items: a.menu, title: a.label }) : a.onClick()) });
          if (a.badge) btn.append(h('span', { class: 'fam-badge', 'aria-hidden': 'true' }, String(a.badge)));
          bar.actions.append(btn);
        });
        if (rest.length) {
          const more = Fam.ui.iconButton({ icon: 'kebab-vertical', label: 'More actions', onClick: () => Fam.ui.menu({
            anchor: more, title: 'More actions', items: rest.flatMap((a) => (a.menu ? a.menu : [{ label: a.label, icon: a.icon, onClick: a.onClick }])),
          }) });
          bar.actions.append(more);
        }
      },
      subscribe: scope.subscribe, select: scope.select, on: scope.on, after: scope.after, every: scope.every,
      listen: scope.listen, onDispose: scope.onDispose,
      onLayout(fn) { const off = Fam.layout.subscribe(fn); scope.onDispose(off); fn(Fam.layout.get()); return off; },
      isVisible() { return entry.visible !== false; },
      onVisibility(fn) { visibilityListeners.add(fn); scope.onDispose(() => visibilityListeners.delete(fn)); },
      announce(text, politeness) { Fam.a11y.announce(text, politeness); },
      close(result) { if (entry.overlay) entry.overlay.close(result); },
      focusFirst() { Fam.a11y.focusFirst(body); },
      // Tap-top: fn() returns true when it handled the tap (e.g. the chat steps to the previous turn); otherwise the shell scrolls the scroller to the top.
      onTapTop(fn) { entry.tapTop = fn; scope.onDispose(() => { entry.tapTop = null; }); },
      // Makes `el` the pane's only vertical scroller: ctx.body stops scrolling and lays out as a flex column in which `el` fills the
      // space (every wrapper between them too). Also the tap-top target. `setScroller(null)` restores the default.
      setScroller(el) {
        if (entry.scrollChain) entry.scrollChain.forEach((n) => { n.classList.remove('fam-scroll-chain', 'fam-scroller'); });
        body.classList.remove('fam-body--own-scroll');
        entry.scroller = el || null;
        entry.scrollChain = null;
        if (!el || !body.contains(el)) return;
        const chain = [el];
        for (let n = el.parentElement; n && n !== body; n = n.parentElement) chain.push(n);
        chain.forEach((n, i) => n.classList.add(i === 0 ? 'fam-scroller' : 'fam-scroll-chain'));
        body.classList.add('fam-body--own-scroll');
        entry.scrollChain = chain;
      },
      tapTop() { Fam.shell.tapTop(entry); },
      guardBack(fn) { entry.guard = fn; scope.onDispose(() => { entry.guard = null; }); },
      signal: undefined,
      _setVisible(v) { if (entry.visible === v) return; entry.visible = v; visibilityListeners.forEach((fn) => fn(v)); },
    };
    ctx.setTitle(titleOf(def, entry.params));
    ctx.setSubtitle('');
    return ctx;
  }

  Fam.createScreenCtx = createCtx;

  function buildScreen(entry, def, host) {
    const scope = Fam.createScope();
    const bar = buildAppbar(entry);
    const subbar = h('div', { class: 'fam-subbar' });
    const body = h('div', { class: 'fam-body' });
    const dock = h('div', { class: 'fam-dock' });
    if (def.chrome === false) bar.el.hidden = true;
    bar.el.addEventListener('click', (e) => { if (!e.target.closest('button, a, input, select, textarea, [role="button"]')) Fam.shell.tapTop(entry); });
    const root = h('section', {
      class: 'fam-screen', dataset: { screen: entry.screen, slot: entry.slot, wide: def.wide ? 'true' : 'false', chrome: def.chrome === false ? 'none' : 'app', tabletop: def.tabletop || 'split' }, role: 'region', 'aria-label': titleOf(def, entry.params),
    }, bar.el, subbar, body, dock);
    host.append(root);
    const ctx = createCtx(entry, def, root, scope, bar, body, dock);
    ctx.subbar = subbar;
    // The sub-bar (banner line) height feeds the tabletop body height so the body ends above the hinge clearance (layout.css).
    const subbarWatch = new ResizeObserver(() => root.style.setProperty('--fam-subbar-h', subbar.offsetHeight + 'px'));
    subbarWatch.observe(subbar);
    scope.onDispose(() => subbarWatch.disconnect());
    entry.scope = scope; entry.ctx = ctx; entry.el = root; entry.bar = bar;
    entry.visible = false;
    try { const cleanup = def.render(ctx, root); if (typeof cleanup === 'function') scope.onDispose(cleanup); } catch (err) {
      console.error('Screen ' + entry.screen + ' failed to render', err);
      body.append(Fam.ui.banner({ tone: 'error', title: 'This screen failed to load', text: String(err && err.message) }));
    }
    renderBack(bar);
    return root;
  }
  Fam.buildScreen = buildScreen;

  function disposeEntry(entry) {
    if (entry.scope) entry.scope.dispose();
    if (entry.el) entry.el.remove();
  }

  // ---- Stack operations ------------------------------------------------------------------------------------------
  function mountEntry(screen, params, dest, opts) {
    const def = screens.get(screen);
    if (!def) throw new Error('Unknown screen ' + screen);
    dest = normDest(dest);
    const entry = { key: Fam.id('entry'), screen, params: Object.freeze(Object.assign({}, params)), slot: defaultSlot(screen, def, opts), dest };
    buildScreen(entry, def, Fam.shell.pane(dest, entry.slot));
    stacks[dest].push(entry);
    renderBack(entry.bar);
    return entry;
  }

  function truncate(dest, length) {
    const stack = stacks[dest];
    while (stack.length > length) disposeEntry(stack.pop());
  }

  function pushRoot(dest) { mountEntry(Fam.routes.rootOf(dest), {}, dest); }

  function refreshChrome() {
    Object.keys(stacks).forEach((d) => stacks[d].forEach((e) => { if (e.bar) renderBack(e.bar); }));
  }

  function currentHash() {
    const top = stacks[active][stacks[active].length - 1];
    if (!top) return '#/inbox';
    return Fam.routes.link(top.screen, top.params) || '#/' + active;
  }

  function changed(userInitiated) {
    const hash = currentHash();
    if (window.location.hash !== hash) {
      try { history.replaceState(null, '', hash); } catch (e) { /* history is unavailable in some embedded contexts */ }
    }
    Fam.bus.emit('route:change', { dest: active, top: Fam.router.current().top, hash });
    if (userInitiated) Fam.router.focusTop();
  }

  const sameEntry = (e, d) => e.screen === d.screen && e.slot === (d.slot || e.slot)
    && Fam.shallowEqual(e.params, Object.assign({}, d.params));

  Fam.router = {
    dests: DESTS,
    go(hash) {
      const r = Fam.routes.resolve(hash);
      if (!r) { Fam.router.switchDest('inbox'); Fam.ui.toast({ text: 'That link does not exist. Opened the Inbox.' }); return false; }
      if (r.action === 'lock') { Fam.lock.lock(); return true; }
      active = normDest(r.dest);
      if (r.ui) { const cur = Fam.store.get('ui.sessions') || {}; Fam.store.set('ui.sessions', Object.assign({}, cur, r.ui(cur))); }
      const desired = [{ screen: Fam.routes.rootOf(active), params: {}, slot: 'list' }].concat(r.chain);
      const stack = stacks[active];
      let keep = 0;
      while (keep < stack.length && keep < desired.length && sameEntry(stack[keep], desired[keep])) keep += 1;
      truncate(active, keep);
      desired.slice(keep).forEach((d) => mountEntry(d.screen, d.params, active, { slot: d.slot }));
      changed(true);
      return true;
    },
    push(id, params, opts) {
      const dest = normDest((opts && opts.dest) || active);
      active = dest;
      if (!stacks[dest].length) pushRoot(dest);
      mountEntry(id, params, dest, opts);
      changed(true);
    },
    show(id, params, opts) {
      const dest = normDest((opts && opts.dest) || active);
      active = dest;
      if (!stacks[dest].length) pushRoot(dest);
      truncate(dest, 1);
      mountEntry(id, params, dest, opts);
      changed(true);
    },
    replace(id, params, opts) {
      const stack = stacks[active];
      if (stack.length > 1) disposeEntry(stack.pop());
      mountEntry(id, params, active, opts);
      changed(true);
    },
    // Returns true/false, or a Promise<boolean> when the top entry has a back guard (ctx.guardBack).
    back() {
      if (Fam.ui.topOverlay()) return Fam.ui.dismissTop();
      if (Fam.shell.sidebar.isDrawerOpen()) { Fam.shell.sidebar.closeDrawer(); return true; }
      const stack = stacks[active];
      if (stack.length <= 1) return false;
      const top = stack[stack.length - 1];
      const pop = () => { if (stack[stack.length - 1] !== top) return false; disposeEntry(stack.pop()); changed(true); return true; };
      if (!top.guard) return pop();
      return Promise.resolve(top.guard()).then((allow) => (allow ? pop() : false));
    },
    switchDest(rawDest) {
      const dest = normDest(rawDest);
      if (dest === active) truncate(dest, 1);
      else { active = dest; if (!stacks[dest].length) pushRoot(dest); }
      changed(true);
    },
    setSupport(id, params) {
      const stack = stacks[active];
      for (let i = stack.length - 1; i >= 0; i -= 1) if (stack[i].slot === 'support') { disposeEntry(stack[i]); stack.splice(i, 1); }
      mountEntry(id, params, active, { slot: 'support' });
      changed(true);
    },
    // Icon toggles of the session app bar: opens the screen in the support slot (replacing another support screen), or closes it.
    toggleSupport(id, params) {
      const top = stacks[active][stacks[active].length - 1];
      if (top && top.slot === 'support' && top.screen === id) Fam.router.closeSupport();
      else Fam.router.setSupport(id, params);
    },
    activeSupport() {
      const stack = stacks[active];
      for (let i = stack.length - 1; i >= 0; i -= 1) if (stack[i].slot === 'support') return stack[i].screen;
      return null;
    },
    closeSupport() {
      const stack = stacks[active];
      for (let i = stack.length - 1; i >= 0; i -= 1) if (stack[i].slot === 'support') { disposeEntry(stack[i]); stack.splice(i, 1); }
      changed(true);
    },
    // The main-area selection, for highlighting rows in the sidebar.
    selection() {
      const out = { sessionId: null, projectId: null, computerId: null, screen: null };
      const stack = stacks[active];
      for (let i = stack.length - 1; i >= 0; i -= 1) {
        const e = stack[i];
        if (e.slot === 'list') continue;
        if (!out.screen) out.screen = e.screen;
        ['sessionId', 'projectId', 'computerId'].forEach((k) => { if (!out[k] && e.params[k]) out[k] = e.params[k]; });
      }
      return out;
    },
    current() {
      const stack = stacks[active];
      return { dest: active, stack: stack.slice(), top: stack[stack.length - 1], hash: currentHash() };
    },
    stacks() { return stacks; },
    link(id, params) { return Fam.routes.link(id, params); },
    disposeAll() { DESTS.forEach((d) => truncate(d, 0)); },
    reset(dest) {
      DESTS.forEach((d) => truncate(d, 0));
      active = normDest(dest || (Fam.store.get('app.onboarded') === false ? 'setup' : 'inbox'));
      pushRoot(active);
      changed(false);
    },
    focusTop() {
      const top = Fam.router.current().top;
      // Moving focus to the heading helps keyboard and screen reader users; a pointer user gets no focus ring.
      if (top && top.bar && Fam.shell.keyboardActive()) top.bar.title.focus({ preventScroll: true });
    },
    refreshChrome,
    start() {
      const hash = window.location.hash;
      if (hash && hash !== '#' && hash !== '#/') {
        active = 'inbox';
        if (Fam.store.get('app.onboarded') === false) { Fam.router.reset('setup'); return; }
        pushRoot('inbox');
        Fam.router.go(hash);
        return;
      }
      Fam.router.reset();
    },
    activeScopes() {
      return DESTS.reduce((n, d) => n + stacks[d].length, 0);
    },
  };

  window.addEventListener('hashchange', () => {
    if (window.location.hash !== currentHash() && stacks[active].length) Fam.router.go(window.location.hash);
  });
  Fam.bus.on('layout:change', refreshChrome);
}(window.Fam = window.Fam || {}));
