(function (Fam) {
  'use strict';
  // Adaptive scaffold (redesign R1): the session list is the sidebar. From 840 dp it is permanent (320 dp, or a 64 dp rail
  // after Ctrl+B); below 840 dp it is the full-width home screen and, inside a session, a modal drawer.
  const h = Fam.h;
  const SLOT_LETTER = { list: 'L', detail: 'D', support: 'S' };
  const LETTER_SLOT = { L: 'list', D: 'detail', S: 'support' };
  const els = {};
  const panes = {};
  const readyQueue = [];
  const sidebarListeners = new Set();
  const state = { collapsed: false, drawerOpen: false, mode: 'home' };
  let ready = false;
  let bootScope = null;
  let swipe = null;

  function build(appEl) {
    els.app = appEl;
    const region = h('main', { class: 'fam-panes', id: 'fam-main' });
    Fam.router.dests.forEach((dest) => {
      const destEl = h('div', { class: 'fam-dest', dataset: { dest }, hidden: true });
      panes[dest] = {};
      ['L', 'D', 'S'].forEach((letter) => {
        const pane = h('div', { class: 'fam-pane', dataset: { slot: letter, shown: 'false' } });
        panes[dest][letter] = pane;
        destEl.append(pane);
      });
      panes[dest].holder = h('div', { class: 'fam-main-empty', hidden: true });
      if (dest === 'inbox') {
        const fallback = Fam.ui.emptyState({ icon: 'inbox', title: 'Pick a session', text: 'Choose a session from the list to see its chat.' });
        fallback.classList.add('fam-main-empty__fallback');
        panes[dest].holder.append(fallback);
        els.mainEmpty = panes[dest].holder;
      }
      panes[dest].D.append(panes[dest].holder);
      region.append(destEl);
    });
    els.drawerScrim = h('div', { class: 'fam-drawer-scrim', hidden: true, on: { click: () => Fam.shell.sidebar.closeDrawer() } });
    els.hinge = h('div', { class: 'fam-hinge', 'aria-hidden': 'true' });
    els.overlays = h('div', { class: 'fam-overlays' });
    els.toasts = h('div', { class: 'fam-toasts' });
    els.system = h('div', { class: 'fam-system' });
    els.measure = h('span', { class: 'fam-measure', 'aria-hidden': 'true' }, '0'.repeat(Fam.config.listGlyphCount));
    appEl.append(region, els.drawerScrim, els.hinge, els.overlays, els.toasts, els.system, els.measure);
    Fam.a11y.mountLive(appEl);
    document.addEventListener('keydown', onKey);
    document.addEventListener('keydown', (e) => { if (e.key === 'Tab' || e.key.indexOf('Arrow') === 0) state.keyboard = true; }, true);
    document.addEventListener('pointerdown', () => { state.keyboard = false; }, true);
    appEl.addEventListener('pointerdown', onPointerDown);
    bootScope = Fam.createScope();
    ready = true;
    readyQueue.splice(0).forEach((fn) => fn(els.system, els.statusbar, bootScope));
  }

  function onKey(e) {
    if (e.key !== 'Escape') return;
    if (Fam.ui.topOverlay()) { e.stopPropagation(); Fam.ui.dismissTop(); return; }
    if (state.drawerOpen) { Fam.shell.sidebar.closeDrawer(); return; }
    const top = Fam.router.current().top;
    if (top && top.slot === 'support') Fam.router.back();
  }

  // Swipe from the left edge opens the drawer inside a session (below 840 dp).
  function onPointerDown(e) {
    const paneEl = e.target.closest && e.target.closest('.fam-pane');
    if (paneEl) state.lastPane = paneEl.dataset.slot;
    const lay = Fam.layout.get();
    const top = Fam.router.current().top;
    if (sidebarPermanent() || !top || top.slot === 'list' || Fam.ui.topOverlay()) return;
    const r = els.app.getBoundingClientRect();
    const x = (e.clientX - r.left) / Fam.device.scale();
    if (x > Fam.config.edgeSwipeZone) return;
    swipe = { x, y: e.clientY, id: e.pointerId };
    const move = (ev) => {
      if (!swipe) return;
      const dx = (ev.clientX - r.left) / Fam.device.scale() - swipe.x;
      if (dx > Fam.config.edgeSwipeDistance) { swipe = null; cleanup(); Fam.shell.sidebar.openDrawer(); }
    };
    const cleanup = () => { window.removeEventListener('pointermove', move); window.removeEventListener('pointerup', end); window.removeEventListener('pointercancel', end); };
    const end = () => { swipe = null; cleanup(); };
    window.addEventListener('pointermove', move);
    window.addEventListener('pointerup', end);
    window.addEventListener('pointercancel', end);
  }

  function findScroller(entry) {
    const body = entry.ctx.body;
    const list = [body].concat(Array.from(entry.el.querySelectorAll('*')).filter((n) => {
      const oy = getComputedStyle(n).overflowY;
      return (oy === 'auto' || oy === 'scroll') && n.scrollHeight > n.clientHeight + 1;
    }));
    return list.find((n) => n.scrollTop > 0) || body;
  }

  // Active pane for a status bar tap: the pane the user touched last, else main.
  function activeEntry() {
    const stack = Fam.router.current().stack;
    const slot = LETTER_SLOT[state.lastPane] || 'detail';
    for (let i = stack.length - 1; i >= 0; i -= 1) if (stack[i].slot === slot) return stack[i];
    return stack[stack.length - 1];
  }

  function tapTop(entry) {
    const target = entry || activeEntry();
    if (!target || !target.ctx) return;
    if (target.tapTop && target.tapTop() === true) return;
    Fam.ui.scrollToTop(target.scroller && document.contains(target.scroller) ? target.scroller : findScroller(target));
  }

  // The sidebar is permanent from 840 dp, except in tabletop posture (list in the lower half, main in the upper half).
  function sidebarPermanent() { const lay = Fam.layout.get(); return lay.listDetail && lay.posture !== 'tabletop'; }

  function measureGlyphs() { return Math.round(els.measure.getBoundingClientRect().width / Fam.device.scale()); }

  // Which pane slots are visible, and in which sidebar mode.
  function computeVisible() {
    const lay = Fam.layout.get();
    const cur = Fam.router.current();
    const stack = cur.stack;
    const top = cur.top;
    const topmost = (slot) => { for (let i = stack.length - 1; i >= 0; i -= 1) if (stack[i].slot === slot) return stack[i]; return null; };
    const entries = { L: topmost('list'), D: topmost('detail'), S: topmost('support') };
    const letter = SLOT_LETTER[top.slot] || 'D';
    const out = { entries, slots: [letter], share: Fam.config.supportShare, supportMin: Fam.config.supportMinWidth, sidebar: 'home', sidebarW: Fam.config.sidebarWidth };
    if (entries.S) {
      const def = Fam.screens.get(entries.S.screen);
      if (def && def.supportShare) out.share = def.supportShare;
      if (def && def.supportMin) out.supportMin = def.supportMin;
    }
    if (Fam.routes.isFull(top.screen) || cur.dest === 'setup') { out.sidebar = 'hidden'; return out; }
    if (lay.posture === 'tabletop' && lay.listDetail) {
      // Tabletop: main (or the hero) in the upper half, the session list in the lower half; inside a session main only.
      if (top.slot === 'list') { out.slots = ['L', 'D']; out.sidebar = 'home'; out.tabletopHome = true; return out; }
      out.sidebar = state.drawerOpen ? 'drawer' : 'hidden';
      out.slots = state.drawerOpen ? [letter, 'L'] : [letter];
      return out;
    }
    if (!lay.listDetail) {
      out.sidebar = top.slot === 'list' ? 'home' : state.drawerOpen ? 'drawer' : 'hidden';
      if (out.sidebar === 'drawer') out.slots = [letter, 'L'];
      return out;
    }
    const vHinge = lay.hinge && lay.hinge.orientation === 'vertical';
    out.sidebar = state.collapsed ? 'rail' : 'permanent';
    out.sidebarW = state.collapsed ? Fam.config.railCollapsedWidth : Fam.config.sidebarWidth;
    // Beside the main pane only when the chat keeps >= 400 dp and the pane gets its minimum width (terminal 560, files 320).
    const besideS = Boolean(entries.S) && lay.supportBeside && lay.width - out.sidebarW >= Fam.config.supportChatMin + out.supportMin;
    out.besideS = besideS;
    if (besideS) out.slots = ['L', 'D', 'S'];
    else out.slots = top.slot === 'support' ? ['L', 'S'] : ['L', 'D'];
    return out;
  }

  function applyPanes() {
    const cur = Fam.router.current();
    if (!cur.top) return;
    const vis = computeVisible();
    state.besideS = Boolean(vis.besideS);
    const cols = vis.tabletopHome ? { L: { x: 0, w: Fam.layout.get().width }, D: { x: 0, w: Fam.layout.get().width } } : Fam.layout.columns(vis.slots.filter((s) => s !== 'L' || vis.sidebar !== 'drawer'), vis.share, vis.sidebarW, vis.supportMin);
    Fam.router.dests.forEach((dest) => { panes[dest].L.parentElement.hidden = dest !== cur.dest; });
    const prevMode = state.mode;
    state.mode = vis.sidebar;
    ['L', 'D', 'S'].forEach((letter) => {
      const pane = panes[cur.dest][letter];
      const shown = vis.slots.indexOf(letter) >= 0;
      const col = cols[letter];
      pane.dataset.shown = String(shown);
      pane.dataset.mode = letter === 'L' ? vis.sidebar : '';
      if (vis.tabletopHome && (letter === 'L' || letter === 'D')) pane.dataset.tt = letter === 'L' ? 'lower' : 'upper'; else delete pane.dataset.tt;
      pane.dataset.divider = String(shown && letter === 'L' && vis.sidebar !== 'drawer' && vis.sidebar !== 'home' && !Fam.layout.get().hinge);
      if (col) { pane.style.setProperty('--pane-x', col.x + 'px'); pane.style.setProperty('--pane-w', col.w + 'px'); }
      pane.setAttribute('aria-label', letter === 'L' ? 'Sessions' : letter === 'D' ? 'Main' : 'Supporting pane');
    });
    const dShown = vis.slots.indexOf('D') >= 0;
    panes[cur.dest].holder.hidden = !(dShown && !vis.entries.D);
    els.drawerScrim.hidden = vis.sidebar !== 'drawer';
    // The drawer is a modal dialog: role, name, aria-modal and a focus trap while it is open.
    const lpane = panes[cur.dest].L;
    if (vis.sidebar === 'drawer' && !state.untrap) {
      lpane.setAttribute('role', 'dialog'); lpane.setAttribute('aria-modal', 'true'); lpane.setAttribute('aria-label', 'Sessions');
      state.untrap = Fam.a11y.trap(lpane);
    } else if (vis.sidebar !== 'drawer' && state.untrap) {
      state.untrap(); state.untrap = null;
      lpane.removeAttribute('role'); lpane.removeAttribute('aria-modal');
    }
    els.app.dataset.sidebar = vis.sidebar;
    els.app.style.setProperty('--fam-fab-clearance', '0px'); // no FABs: the "+" lives in the header (Addendum X)
    Fam.router.dests.forEach((dest) => {
      const stack = Fam.router.stacks()[dest];
      Object.keys(LETTER_SLOT).forEach((letter) => {
        const inSlot = stack.filter((e) => e.slot === LETTER_SLOT[letter]);
        const activeEntry = inSlot[inSlot.length - 1];
        inSlot.forEach((e) => {
          const on = e === activeEntry;
          e.el.dataset.active = String(on);
          if (letter === 'L') e.el.dataset.sidebarMode = vis.sidebar;
          const shown = dest === cur.dest && vis.slots.indexOf(letter) >= 0 && on;
          if (e.ctx) e.ctx._setVisible(shown);
        });
      });
    });
    if (prevMode !== state.mode) notifySidebar();
  }

  function notifySidebar() {
    const snap = { mode: state.mode, collapsed: state.collapsed, drawerOpen: state.drawerOpen };
    Fam.bus.emit('sidebar:change', snap);
    Array.from(sidebarListeners).forEach((fn) => { try { fn(snap); } catch (err) { console.error('sidebar listener failed', err); } });
  }

  function applyAttrs() {
    const lay = Fam.layout.get();
    const a = els.app;
    a.dataset.size = lay.sizeClass; a.dataset.height = lay.heightClass; a.dataset.posture = lay.posture; a.dataset.nav = 'none';
    a.dataset.listDetail = String(lay.listDetail);
    a.dataset.hinge = lay.hinge ? lay.hinge.orientation : 'none';
    a.style.setProperty('--fam-bottom-inset', '0px');
    if (lay.hinge) {
      a.style.setProperty('--fam-hinge-x', lay.hinge.x + 'px'); a.style.setProperty('--fam-hinge-y', lay.hinge.y + 'px');
      a.style.setProperty('--fam-hinge-w', lay.hinge.w + 'px'); a.style.setProperty('--fam-hinge-h', lay.hinge.h + 'px');
    }
    a.style.setProperty('--fam-appbar-actual', (lay.heightClass === 'compact' ? Fam.config.appbarHeightCompact : Fam.config.appbarHeights[lay.sizeClass]) + 'px');
    a.dataset.pointer = Fam.device.pointerFine() ? 'fine' : 'coarse';
  }

  function apply() {
    if (!ready || !Fam.router.current().top) return;
    applyAttrs();
    applyPanes();
    Fam.router.refreshChrome();
  }

  // WCAG 2.4.3: after the drawer closes, focus returns to the control that opened it, else to the open screen's title.
  function restoreDrawerFocus() {
    const back = state.restoreFocus;
    state.restoreFocus = null;
    if (back && back !== document.body && document.contains(back) && back.getClientRects().length) { back.focus({ preventScroll: true }); return; }
    const top = Fam.router.current().top;
    if (top && top.bar) top.bar.title.focus({ preventScroll: true });
  }

  const sidebar = {
    mode() { return state.mode; },
    collapsed() { return state.collapsed; },
    isDrawerOpen() { return state.drawerOpen; },
    setCollapsed(v) { if (state.collapsed !== Boolean(v)) { state.collapsed = Boolean(v); apply(); notifySidebar(); } },
    openDrawer() {
      if (state.drawerOpen || sidebarPermanent()) return;
      state.restoreFocus = document.activeElement;
      state.drawerOpen = true; apply(); notifySidebar();
      const pane = panes[Fam.router.current().dest].L;
      Fam.a11y.focusFirst(pane);
    },
    closeDrawer() {
      if (!state.drawerOpen) return;
      state.drawerOpen = false; apply(); notifySidebar();
      restoreDrawerFocus();
    },
    toggle() {
      if (sidebarPermanent()) sidebar.setCollapsed(!state.collapsed);
      else if (state.drawerOpen) sidebar.closeDrawer(); else sidebar.openDrawer();
    },
    subscribe(fn) { sidebarListeners.add(fn); return () => sidebarListeners.delete(fn); },
    reset() { state.collapsed = false; state.drawerOpen = false; if (state.untrap) { state.untrap(); state.untrap = null; } },
  };

  Fam.shell = {
    build,
    apply,
    measureGlyphs,
    tapTop,
    // Registers a pane's vertical scroller for tap-top; returns the unregister function.
    registerTopScroller(el) {
      const scr = el.closest('.fam-screen');
      const entry = Fam.router.current().stack.find((e) => e.el === scr);
      if (!entry) return () => {};
      entry.scroller = el;
      return () => { if (entry.scroller === el) entry.scroller = null; };
    },
    sidebar,
    openDrawer() { sidebar.openDrawer(); },
    pane(dest, slot) { return panes[dest][SLOT_LETTER[slot]]; },
    appEl() { return els.app; },
    overlayRoot() { return els.overlays; },
    toastRoot() { return els.toasts; },
    mainEmptyHost() { return els.mainEmpty; },
    keyboardActive() { return Boolean(state.keyboard); },
    sidebarPermanent,
    supportBeside() { return Boolean(state.besideS); },
    get systemLayer() { return els.system; },
    get statusbar() { return els.statusbar; },
    setStatusbar(el) { els.statusbar = el; },
    onReady(fn) { if (ready) fn(els.system, els.statusbar, bootScope); else readyQueue.push(fn); },
    isReady() { return ready; },
  };

  Fam.bus.on('route:change', () => { const wasOpen = state.drawerOpen; state.drawerOpen = false; apply(); if (wasOpen) { notifySidebar(); restoreDrawerFocus(); } });
  Fam.bus.on('layout:change', () => { if (sidebarPermanent()) state.drawerOpen = false; apply(); });
}(window.Fam = window.Fam || {}));
