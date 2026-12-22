(function (Fam) {
  'use strict';
  const listeners = new Map();

  function off(event, fn) {
    const set = listeners.get(event);
    if (set) set.delete(fn);
  }

  Fam.bus = {
    on(event, fn) {
      if (!listeners.has(event)) listeners.set(event, new Set());
      listeners.get(event).add(fn);
      return () => off(event, fn);
    },
    once(event, fn) {
      const stop = Fam.bus.on(event, (payload) => { stop(); fn(payload); });
      return stop;
    },
    off,
    emit(event, payload) {
      const set = listeners.get(event);
      if (!set) return;
      Array.from(set).forEach((fn) => { if (set.has(fn)) fn(payload); });
    },
    count() {
      let n = 0;
      listeners.forEach((s) => { n += s.size; });
      return n;
    },
  };
}(window.Fam = window.Fam || {}));
