(function (Fam) {
  'use strict';
  // App lock (SC-43). The overlay is a registered screen; this module owns the state.
  const MS_PER_MINUTE = 60000;
  const SCREEN = 'SC-43';
  let locked = false;
  let handle = null;
  let waiters = [];

  function settle(value) { const w = waiters; waiters = []; w.forEach((fn) => fn(value)); }

  Fam.lock = {
    isLocked() { return locked; },
    // Also while locked: a lock screen that something else closed is shown again.
    lock() {
      if (locked && Fam.ui.isOpen(SCREEN)) return;
      const wasLocked = locked;
      locked = true;
      Fam.store.set('app.locked', true);
      handle = Fam.ui.open(SCREEN, {});
      if (!wasLocked) Fam.bus.emit('lock:change', { locked: true });
    },
    unlock() {
      if (!locked) return;
      locked = false;
      Fam.store.set('app.locked', false);
      if (handle) { handle.close(true); handle = null; }
      Fam.bus.emit('lock:change', { locked: false });
      settle(true);
    },
    ensureUnlocked() {
      if (!locked) return Promise.resolve(true);
      return new Promise((resolve) => { waiters.push(resolve); });
    },
    reset() { locked = false; handle = null; settle(false); },
  };

  // Return from background: lock when the app was away at least `app.lockAfterMin` minutes.
  Fam.bus.on('app:foreground', (e) => {
    const app = Fam.store.get('app') || {};
    if (app.appLock && e.gapMs >= (app.lockAfterMin || 0) * MS_PER_MINUTE) Fam.lock.lock();
  });
}(window.Fam = window.Fam || {}));
