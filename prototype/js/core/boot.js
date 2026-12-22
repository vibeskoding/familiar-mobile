(function (Fam) {
  'use strict';
  // Boot and app-level reset. Order: store, device frame, shell, panel, boot hooks, router.
  const MS_PER_MINUTE = 60000;

  function bumpSearchFocus() {
    const cur = Fam.store.get('ui.sessions') || {};
    Fam.store.set('ui.sessions', Object.assign({}, cur, { focusSearch: (cur.focusSearch || 0) + 1 }));
  }

  // Ctrl+K search, Ctrl+B sidebar, Ctrl+N new session, Ctrl+/ shortcuts.
  function onGlobalKey(e) {
    if (!e.ctrlKey || e.altKey || !Fam.booted) return;
    const key = e.key.toLowerCase();
    // Session view toggles, only while a session is focused in main.
    if (Fam.router.selection().sessionId && ((key === '`' && !e.shiftKey) || (key === 'e' && e.shiftKey))) {
      e.preventDefault();
      Fam.bus.emit(key === 'e' ? 'session:toggle-files' : 'session:toggle-terminal', { sessionId: Fam.router.selection().sessionId });
      return;
    }
    if (e.shiftKey) return;
    if (key === 'k') {
      e.preventDefault();
      const top = Fam.router.current().top;
      if (!Fam.layout.get().listDetail && top && top.slot !== 'list') Fam.shell.sidebar.openDrawer();
      if (Fam.shell.sidebar.collapsed()) Fam.shell.sidebar.setCollapsed(false);
      bumpSearchFocus();
    } else if (key === 'b') {
      e.preventDefault();
      Fam.shell.sidebar.toggle();
    } else if (key === 'n') {
      const ui = Fam.store.get('ui.sessions') || {};
      const computers = Fam.store.get('computers') || [];
      const computer = computers.find((c) => c.id === ui.computer) || computers.find((c) => c.status === 'connected') || computers[0];
      if (!computer || !computer.currentProjectId) return;
      e.preventDefault();
      Fam.router.go(Fam.routes.link('SC-14', { projectId: computer.currentProjectId }));
    } else if (key === '/' && Fam.screens.has('SC-67')) {
      e.preventDefault();
      Fam.ui.open('SC-67', {});
    }
  }

  // Input modality: focus rings show only after a key press (base.css reads html[data-modality]); touch and mouse switch them off.
  function trackModality() {
    const root = document.documentElement;
    const set = (value) => { if (root.dataset.modality !== value) root.dataset.modality = value; };
    set('pointer');
    document.addEventListener('keydown', (e) => { if (!e.ctrlKey && !e.metaKey && !e.altKey || e.key === 'Tab') set('keyboard'); }, true);
    ['pointerdown', 'mousedown', 'touchstart'].forEach((type) => document.addEventListener(type, () => set('pointer'), true));
  }

  function boot() {
    trackModality();
    Fam.store.init(Fam.data.create());
    const stage = document.getElementById('fam-stage');
    const panelHost = document.getElementById('fam-panel-host');
    const appEl = Fam.device.build(stage);
    Fam.shell.build(appEl);
    Fam.panel.build(panelHost);
    Fam.device.start();
    Fam.onBootHooks.forEach((fn) => fn());
    Fam.router.start();
    Fam.shell.apply();
    document.addEventListener('keydown', onGlobalKey);
    Fam.store.subscribe('ui.hardwareKeyboard', () => Fam.shell.apply());
    Fam.booted = true;
    Fam.bus.emit('app:boot');
  }

  Fam.boot = boot;

  Fam.app = {
    // Disposes every screen, timer and notification, restores the seed and starts at the first destination.
    reset() {
      Fam.bus.emit('app:before-reset');
      Fam.scripts.stopAll();
      Fam.ui.resetOverlays();
      Fam.lock.reset();
      Fam.shell.sidebar.reset();
      Fam.notify.reset();
      Fam.router.disposeAll();
      Fam.clock.reset();
      Fam.store.reset();
      Fam.router.reset();
      Fam.shell.apply();
      Fam.bus.emit('app:reset');
    },
    startAsNewUser() {
      Fam.app.reset();
      Fam.store.batch(() => { Fam.store.patch('app', { onboarded: false }); Fam.store.set('computers', []); Fam.store.set('projects', []); Fam.store.set('sessions', []); });
      Fam.router.reset('setup');
    },
    backgroundFor(ms) {
      Fam.bus.emit('app:background', { at: Fam.clock.now() });
      Fam.clock.advance(ms);
      Fam.bus.emit('app:foreground', { gapMs: ms });
    },
    minutes(n) { return n * MS_PER_MINUTE; },
  };

  document.addEventListener('DOMContentLoaded', boot);
}(window.Fam = window.Fam || {}));
