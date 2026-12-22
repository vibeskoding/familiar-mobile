(function (Fam) {
  'use strict';
  // Notification state and API. The shade, heads-up and lock screen DOM belong to SC-83 and SC-84 (system builders).
  const surfaces = new Map();
  const items = new Map();
  let counter = 0;
  let shadeOpen = false;

  const api = { clock: Fam.clock, store: Fam.store };

  function channelEnabled(channel) {
    const ch = Fam.store.get('settings.channels');
    return !(ch && ch[channel] === false);
  }

  function emit(event, item) { Fam.bus.emit(event, { id: item.id, item }); }

  function openFromNotification(id, item) {
    Fam.notify.closeShade();
    if (typeof item.onOpen === 'function') item.onOpen(item);
    else if (item.onOpen && item.onOpen.route) Fam.router.go(item.onOpen.route);
    if (!item.ongoing) Fam.notify.cancel(id);
  }

  Fam.notify = {
    define(surfaceId, def) { surfaces.set(surfaceId, def); },
    post(surfaceOrSpec, payload) {
      let spec = surfaceOrSpec;
      let surfaceId;
      if (typeof surfaceOrSpec === 'string') {
        const def = surfaces.get(surfaceOrSpec);
        if (!def) throw new Error('Notification surface ' + surfaceOrSpec + ' is not defined');
        surfaceId = surfaceOrSpec;
        spec = def.build(payload || {}, api);
        if (!spec) return null;
        spec = Object.assign({ channel: def.channel }, spec);
      }
      if (!channelEnabled(spec.channel)) return null;
      const existing = spec.id && items.get(spec.id);
      if (existing) { Fam.notify.update(spec.id, spec); return spec.id; }
      counter += 1;
      const id = spec.id || 'n-' + counter;
      const item = Object.assign({ whenTs: Fam.clock.now(), actions: [], ongoing: false }, spec, { id, surfaceId: surfaceId || spec.surfaceId });
      items.set(id, item);
      emit('shade:post', item);
      return id;
    },
    update(id, patch) {
      const cur = items.get(id);
      if (!cur) return false;
      const next = Object.assign({}, cur, patch, { id });
      items.set(id, next);
      emit('shade:update', next);
      return true;
    },
    cancel(id) { const cur = items.get(id); if (cur) { items.delete(id); emit('shade:cancel', cur); } },
    cancelAll() { Array.from(items.values()).forEach((i) => Fam.notify.cancel(i.id)); },
    list() { return Array.from(items.values()).sort((a, b) => b.whenTs - a.whenTs); },
    get(id) { return items.get(id) || null; },
    openShade() { if (!shadeOpen) { shadeOpen = true; Fam.bus.emit('shade:open'); } },
    closeShade() { if (shadeOpen) { shadeOpen = false; Fam.bus.emit('shade:close'); } },
    isShadeOpen() { return shadeOpen; },
    lockScreenDetails() { return Boolean(Fam.store.get('app.lockScreenDetails')); },
    // Tap on the notification body: unlock the phone and the app first, then open.
    activate(id) {
      const item = items.get(id);
      if (!item) return Promise.resolve(false);
      return Fam.device.requestUnlock().then((ok) => (ok ? Fam.lock.ensureUnlocked() : false)).then((ok) => {
        if (!ok) return false;
        openFromNotification(id, item);
        return true;
      });
    },
    runAction(id, actionId) {
      const item = items.get(id);
      const action = item && item.actions.find((a) => a.id === actionId);
      if (!action) return;
      Fam.bus.emit('shade:action', { id, action: actionId });
      if (action.onAction) action.onAction(item);
    },
    reset() { items.clear(); shadeOpen = false; counter = 0; },
  };

}(window.Fam = window.Fam || {}));
