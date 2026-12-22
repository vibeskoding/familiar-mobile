(function (Fam) {
  'use strict';
  // Interaction scripts: timelines on the simulated clock, listed in the control panel.
  const defs = new Map();
  const running = new Map();

  function finish(id) {
    if (running.delete(id)) Fam.bus.emit('script:stop', { id });
  }

  Fam.scripts = {
    register(id, def) {
      if (defs.has(id)) throw new Error('Script ' + id + ' already registered');
      defs.set(id, Object.assign({ id }, def));
      Fam.bus.emit('script:register', { id });
    },
    list() { return Array.from(defs.values()).map((d) => ({ id: d.id, title: d.title, description: d.description, running: running.has(d.id) })).sort((a, b) => (a.id < b.id ? -1 : 1)); },
    isRunning(id) { return running.has(id); },
    run(id) {
      const def = defs.get(id);
      if (!def) throw new Error('Unknown script ' + id);
      Fam.scripts.stop(id);
      const scope = Fam.clock.scope();
      const wrap = (fn) => () => { fn(); if (scope.size === 0) finish(id); };
      const api = {
        at(ms, fn) { return scope.after(ms, wrap(fn)); },
        every(ms, fn) { return scope.every(ms, fn); },
        say(text) { Fam.bus.emit('script:say', { id, text }); },
        store: Fam.store, bus: Fam.bus, router: Fam.router, ui: Fam.ui, notify: Fam.notify, clock: Fam.clock, lock: Fam.lock,
      };
      running.set(id, scope);
      Fam.bus.emit('script:start', { id });
      def.run(api);
      if (scope.size === 0) finish(id);
    },
    stop(id) {
      const scope = running.get(id);
      if (!scope) return;
      scope.cancelAll();
      finish(id);
    },
    stopAll() { Array.from(running.keys()).forEach((id) => Fam.scripts.stop(id)); },
    runningCount() { return running.size; },
  };
}(window.Fam = window.Fam || {}));
