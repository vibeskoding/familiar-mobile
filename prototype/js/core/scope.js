(function (Fam) {
  'use strict';
  // A scope owns every subscription, timer and listener of one screen or overlay; dispose() releases all of them.
  Fam.createScope = function createScope() {
    const disposers = [];
    const clockScope = Fam.clock.scope();
    let disposed = false;
    const add = (fn) => { if (disposed) fn(); else disposers.push(fn); };
    const scope = {
      get disposed() { return disposed; },
      onDispose: add,
      subscribe(path, fn, opts) { const off = Fam.store.subscribe(path, fn, opts); add(off); return off; },
      select(selector, cb, equals) { const off = Fam.store.select(selector, cb, equals); add(off); return off; },
      on(event, fn) { const off = Fam.bus.on(event, fn); add(off); return off; },
      after(ms, fn) { return clockScope.after(ms, fn); },
      every(ms, fn) { return clockScope.every(ms, fn); },
      listen(target, type, fn, opts) {
        target.addEventListener(type, fn, opts);
        add(() => target.removeEventListener(type, fn, opts));
      },
      timers() { return clockScope.size; },
      dispose() {
        if (disposed) return;
        disposed = true;
        clockScope.cancelAll();
        while (disposers.length) disposers.pop()();
      },
    };
    return scope;
  };
}(window.Fam = window.Fam || {}));
