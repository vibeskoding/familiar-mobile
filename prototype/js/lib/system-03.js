(function (Fam) {
  'use strict';
  // system-03: connection and version-drift helpers (owner b17-connection), used by SC-66, SC-68, SC-37, SC-38 and
  // by every screen that shows a connection banner or a status chip.
  //   Fam.lib.system.connectionInfo(computer|id)           -> {status, label, spoken, icon, tone, writable, reason, ...}
  //   Fam.lib.system.connectionChip(id, {ctx?, onClick?})  -> Node (self-updating when ctx is given)
  //   Fam.lib.system.connectionBanner(ctx, {computerId?})  -> Node (live region, self-updating, hidden when empty)
  //   Fam.lib.system.driftBanner(ctx, {computerId?})       -> Node (same contract)
  //   Fam.lib.system.setConnection / retryNow / connect / disconnect / block / unblock  (state writes)
  // Store truth: computers[].status = connected | connecting | reconnecting | noNetwork | unreachable | authFailed |
  // hostKeyChanged | paused | disconnected, with attempt, routeInUse, lostAt, lastUpdated, feedLagging.
  // Bus: system:connection:changed {computerId, status, prevStatus, attempt, route},
  //      system:connection:restored {computerId, gapMs, route}, system:connection:stale {computerId, stale},
  //      system:connection:retry {computerId} (input). Offline data is stale after 60 s: computers[].stale.
  const h = Fam.h;

  const RESTORED_VISIBLE_MS = 3000;
  const VPN_HINT_FROM_ATTEMPT = 3;
  const FORCED_RECONNECT_ATTEMPT = 2;
  const STALE_AFTER_MS = 60000;
  const FORCED_STALE_AGE_MS = 3 * Fam.MS.minute;
  const MAX_LOG_ENTRIES = 20;
  const RETRY_CONNECT_MS = 1000;
  const CHIP_ICON_PX = 14;
  const TESTED_CLAUDE = Object.freeze({ major: 2, minor: 5 });
  const TESTED_RANGE_LABEL = TESTED_CLAUDE.major + '.' + TESTED_CLAUDE.minor + '.x';
  const FOREVER = Infinity;

  const STATUS = Object.freeze({
    connected: { icon: 'check', tone: 'success', writable: true },
    connecting: { icon: 'loading~spin', tone: 'info', label: 'Connecting' },
    reconnecting: { icon: 'sync', tone: 'warning' },
    noNetwork: { icon: 'debug-disconnect', tone: 'warning', label: 'No network' },
    unreachable: { icon: 'error', tone: 'error', label: 'Unreachable' },
    authFailed: { icon: 'key', tone: 'error', label: 'Sign-in failed' },
    hostKeyChanged: { icon: 'shield', tone: 'error', label: 'Identity changed' },
    paused: { icon: 'debug-pause', tone: 'info', label: 'Paused' },
    disconnected: { icon: 'plug', tone: 'info', label: 'Disconnected' },
  });
  // The one status -> action table (banner, chip owners and file panels share it): retry while a connection
  // attempt can be retried, connect when it was paused or dropped on purpose, nothing for identity and sign-in errors.
  const ACTIONS = Object.freeze({
    retry: Object.freeze({ kind: 'retry', label: 'Retry now', icon: 'refresh' }),
    connect: Object.freeze({ kind: 'connect', label: 'Connect', icon: 'plug' }),
  });
  const ACTION_OF_STATUS = Object.freeze({
    reconnecting: ACTIONS.retry, noNetwork: ACTIONS.retry, unreachable: ACTIONS.retry, paused: ACTIONS.connect, disconnected: ACTIONS.connect,
  });
  const ROUTE_LABEL = Object.freeze({ lan: 'LAN', tailscale: 'Tailscale' });
  // Without a computer id the banner only reports trouble that just happened, not a computer that was never reachable.
  const GLOBAL_BANNER_STATUS = Object.freeze(['reconnecting', 'noNetwork']);
  const DROP_REASON = Object.freeze({
    reconnecting: 'Connection lost', noNetwork: 'No network', unreachable: 'The computer did not answer',
    authFailed: 'This phone\'s key was not accepted', hostKeyChanged: 'The identity of the computer changed',
    paused: 'Paused by the background connection setting', disconnected: 'You disconnected',
  });
  const BLOCKED_UNTIL_PATH = 'ui.connection.blockedUntil.';
  const DISMISSED_PATH = 'ui.SC-68.dismissed';
  const LOG_PATH = 'connectionLog.';
  const LOCAL_NET_PATH = 'app.localNetwork';
  const LOCAL_NET_MIN_OS = 17;

  const computers = () => Fam.store.get('computers') || [];
  const computerById = (id) => computers().find((c) => c.id === id) || null;
  const forceState = () => Fam.store.get('ui.forceState') || 'auto';

  // ---- Pure helpers ------------------------------------------------------------------------------------------------
  function parseVersion(text) {
    const m = /^(\d+)\.(\d+)(?:\.(\d+))?/.exec(String(text || ''));
    return m ? { major: Number(m[1]), minor: Number(m[2]), patch: Number(m[3] || 0) } : null;
  }

  // True when `version` is newer than the newest minor line this app was tested with.
  function exceedsTested(version) {
    const v = parseVersion(version);
    if (!v) return false;
    return v.major > TESTED_CLAUDE.major || (v.major === TESTED_CLAUDE.major && v.minor > TESTED_CLAUDE.minor);
  }

  // The Force state selector acts on every computer; the stored status stays untouched.
  function effective(computer) {
    const force = forceState();
    if (force === 'offline') return Object.assign({}, computer, { status: 'noNetwork' });
    if (force === 'reconnecting') {
      return Object.assign({}, computer, { status: 'reconnecting', attempt: Math.max(computer.attempt || 0, FORCED_RECONNECT_ATTEMPT) });
    }
    return computer;
  }

  function labelOf(computer) {
    const def = STATUS[computer.status];
    if (computer.status === 'connected') return ROUTE_LABEL[computer.routeInUse] || 'Connected';
    if (computer.status === 'reconnecting') return 'Reconnecting · attempt ' + (computer.attempt || 1);
    return def.label;
  }

  function reasonOf(computer, name) {
    if (computer.status === 'connected') return '';
    if (computer.status === 'hostKeyChanged') return 'The identity of ' + name + ' changed';
    return 'Not connected to ' + name;
  }

  // Offline data goes stale 60 s after the last update (a timer flips computers[].stale); connected data is stale
  // when the feed lags or the Force state selector says so.
  function staleInfo(computer) {
    if (computer.status !== 'connected') {
      const aged = typeof computer.lastUpdated === 'number' && Fam.clock.now() - computer.lastUpdated > STALE_AFTER_MS;
      return { stale: computer.stale === true || aged, updatedAt: computer.lastUpdated };
    }
    const forced = forceState() === 'stale';
    const stale = forced || computer.feedLagging === true;
    const updatedAt = forced ? Fam.clock.now() - FORCED_STALE_AGE_MS : computer.lastUpdated;
    return { stale, updatedAt };
  }

  function connectionInfo(arg) {
    const raw = typeof arg === 'string' ? computerById(arg) : arg;
    const computer = effective(raw || { id: String(arg), name: 'this computer', status: 'unreachable' });
    const def = STATUS[computer.status] || STATUS.unreachable;
    const name = Fam.text.safe(computer.name || 'this computer');
    const label = labelOf(Object.assign({}, computer, { status: STATUS[computer.status] ? computer.status : 'unreachable' }));
    const { stale, updatedAt } = staleInfo(computer);
    return {
      computerId: computer.id,
      name,
      status: STATUS[computer.status] ? computer.status : 'unreachable',
      label,
      spoken: computer.status === 'connected' ? 'Connected over ' + label : label,
      icon: def.icon,
      tone: stale && computer.status === 'connected' ? 'warning' : def.tone,
      writable: Boolean(def.writable),
      reason: reasonOf(computer, name),
      attempt: computer.attempt || 0,
      route: computer.routeInUse || null,
      stale,
      updatedAt,
    };
  }

  // ---- State writes ------------------------------------------------------------------------------------------------
  function transitionPatch(prev, patch, now) {
    const next = Object.assign({}, patch);
    delete next.reason;
    const goingUp = next.status === 'connected';
    if (goingUp) Object.assign(next, { attempt: 0, connectedSince: now, lastUpdated: now, feedLagging: false, stale: false });
    if (prev.status === 'connected' && next.status && !goingUp) {
      Object.assign(next, { lostAt: now, lastDropReason: patch.reason || DROP_REASON[next.status] });
    }
    return next;
  }

  function logEvent(computerId, text) {
    const path = LOG_PATH + computerId;
    Fam.store.set(path, (Fam.store.get(path) || []).concat([{ at: Fam.clock.now(), text }]).slice(-MAX_LOG_ENTRIES));
  }

  function logText(after) {
    if (after.status === 'connected') return 'Connected over ' + (ROUTE_LABEL[after.routeInUse] || 'the network');
    return labelOf(after) + (after.status === 'reconnecting' && after.attempt === 1 && after.lastDropReason ? ': ' + after.lastDropReason : '');
  }

  // A computer that stays offline for STALE_AFTER_MS holds stale data until it connects again.
  function markStaleLater(computerId, lostAt) {
    Fam.clock.after(STALE_AFTER_MS, () => {
      const c = computerById(computerId);
      if (c && c.lostAt === lostAt) markStale(computerId);
    });
  }

  // Used by scripts: the offline threshold has passed (the same flip the 60 s timer makes).
  function markStale(computerId) {
    const c = computerById(computerId);
    if (!c || c.status === 'connected' || c.stale === true) return;
    Fam.store.patchById('computers', computerId, { stale: true });
    Fam.bus.emit('system:connection:stale', { computerId, stale: true });
  }

  function setConnection(computerId, patch) {
    const prev = computerById(computerId);
    if (!prev) return;
    const now = Fam.clock.now();
    const next = transitionPatch(prev, patch, now);
    const wasUp = prev.status === 'connected';
    const restoredNow = !wasUp && next.status === 'connected';
    if (restoredNow && prev.lostAt !== undefined) next.reconnectCount = (prev.reconnectCount || 0) + 1;
    Fam.store.patchById('computers', computerId, next);
    const after = Object.assign({}, prev, next);
    const changed = after.status !== prev.status || after.attempt !== prev.attempt || after.routeInUse !== prev.routeInUse;
    if (changed) {
      logEvent(computerId, restoredNow && prev.lostAt !== undefined ? logText(after).replace('Connected', 'Connected again') : logText(after));
      Fam.bus.emit('system:connection:changed', { computerId, status: after.status, prevStatus: prev.status, attempt: after.attempt || 0, route: after.routeInUse || null });
    }
    if (wasUp && next.lostAt !== undefined) markStaleLater(computerId, next.lostAt);
    if (restoredNow) {
      if (prev.stale === true) Fam.bus.emit('system:connection:stale', { computerId, stale: false });
      const since = prev.lostAt !== undefined ? prev.lostAt : (prev.lastUpdated !== undefined ? prev.lastUpdated : now);
      Fam.bus.emit('system:connection:restored', { computerId, gapMs: Math.max(0, now - since), route: after.routeInUse || null });
    }
  }

  // The fake network: a computer refuses connections until its block expires (default: unreachable computers).
  function block(computerId, durationMs) {
    Fam.store.set(BLOCKED_UNTIL_PATH + computerId, durationMs === FOREVER ? FOREVER : Fam.clock.now() + durationMs);
  }

  function unblock(computerId) {
    Fam.store.set(BLOCKED_UNTIL_PATH + computerId, 0);
  }

  function isBlocked(computerId, statusBefore) {
    const until = Fam.store.get(BLOCKED_UNTIL_PATH + computerId);
    if (until === undefined) return statusBefore === 'unreachable';
    return Fam.clock.now() < until;
  }

  // Android 17 and later block LAN addresses until the owner allows local network access (SC-82).
  const lanBlocked = () => Number(Fam.store.get('ui.osLevel')) >= LOCAL_NET_MIN_OS && Fam.store.get(LOCAL_NET_PATH) !== 'granted';

  function firstRoute(computer) {
    const usable = (computer.addresses || []).filter((a) => !(a.route === 'lan' && lanBlocked()));
    return usable.length ? usable[0].route : 'lan';
  }

  // Resolves true when a connection may be tried: the permission is not needed, was granted, or a Tailscale address exists.
  function ensureLocalNetwork(computerId) {
    const computer = computerById(computerId);
    const addresses = (computer && computer.addresses) || [];
    const hasTailscale = addresses.some((a) => a.route === 'tailscale');
    if (!addresses.some((a) => a.route === 'lan') || !lanBlocked()) return Promise.resolve(true);
    if (Fam.store.get(LOCAL_NET_PATH) === 'denied') return Promise.resolve(hasTailscale);
    return Fam.ui.open('SC-82', { computerId }).closed.then((result) => Boolean(result && result.allowed) || hasTailscale);
  }

  // One connection attempt: "connecting" for RETRY_CONNECT_MS, then connected or one more failed attempt.
  function retryNow(computerId) {
    const computer = computerById(computerId);
    if (!computer || computer.status === 'connecting') return;
    const statusBefore = computer.status;
    setConnection(computerId, { status: 'connecting' });
    Fam.clock.after(RETRY_CONNECT_MS, () => {
      const current = computerById(computerId);
      if (!current || current.status !== 'connecting') return;
      if (isBlocked(computerId, statusBefore)) setConnection(computerId, { status: statusBefore, attempt: (computer.attempt || 0) + 1 });
      else setConnection(computerId, { status: 'connected', routeInUse: firstRoute(current) });
    });
  }

  function connect(computerId) {
    const computer = computerById(computerId);
    if (!computer) return;
    if (computer.status === 'hostKeyChanged') { Fam.router.push('SC-06', { computerId }); return; }
    ensureLocalNetwork(computerId).then((ok) => {
      if (ok) retryNow(computerId);
      else Fam.ui.toast({ text: 'Local network access is off, so ' + Fam.text.safe(computer.name) + ' cannot be reached by its LAN address.' });
    });
  }

  function disconnect(computerId) {
    setConnection(computerId, { status: 'disconnected', attempt: 0 });
  }

  function refresh(computerId) {
    Fam.store.patchById('computers', computerId, { feedLagging: false, lastUpdated: Fam.clock.now() });
  }

  Fam.bus.on('system:connection:retry', (e) => retryNow(e.computerId));

  // {label, icon, kind: 'retry' | 'connect'} for a connection status, or null when no action fits.
  function connectionAction(status) {
    return ACTION_OF_STATUS[status] || null;
  }

  // Runs the action of `kind` for a computer (what the banner button and the file panels call).
  function runConnectionAction(kind, computerId) {
    if (kind === 'retry') retryNow(computerId);
    else if (kind === 'connect') connect(computerId);
  }

  // ---- Chip --------------------------------------------------------------------------------------------------------
  function paintChip(el, info) {
    el.className = ['sys03-chip', 'sys03-chip--' + info.tone, info.stale ? 'is-stale' : ''].filter(Boolean).join(' ');
    el.dataset.status = info.status;
    const main = [Fam.icon(info.icon, { size: CHIP_ICON_PX }), h('span', { class: 'sys03-chip__label', text: info.label })];
    if (info.status === 'connected') main.unshift(h('span', { class: 'fam-sr-only', text: 'Connected over ' }));
    const parts = [h('span', { class: 'sys03-chip__main' }, main)];
    if (info.stale) parts.push(h('span', { class: 'sys03-chip__stamp', text: 'Updated ' + Fam.format.age(info.updatedAt) }));
    el.replaceChildren(...parts);
  }

  function connectionChip(computerId, opts) {
    const o = opts || {};
    const el = h(o.onClick ? 'button' : 'span', { type: o.onClick ? 'button' : null, on: o.onClick ? { click: o.onClick } : null });
    if (o.onClick) el.title = 'Computer details';
    paintChip(el, connectionInfo(computerId));
    if (o.ctx) {
      const repaint = () => paintChip(el, connectionInfo(computerId));
      o.ctx.select((state) => ({ list: state.computers, force: (state.ui || {}).forceState }), repaint);
      o.ctx.on('clock:minute', repaint);
    }
    return el;
  }

  // ---- Banner host: one banner per pane (the most important), the rest behind a "+N" chip (system-01 bannerStack) --------
  // One control per action name in a layer: a banner action is hidden when another visible control has the same name
  // (the screen's own button, another banner, or the same banner in the neighbouring pane).
  const BANNER_ACTIONS = '.sys03-banners .fam-sysbanner__slot button';
  const nameOf = (el) => (el.getAttribute('aria-label') || el.textContent || '').trim().toLowerCase();
  const isShown = (el) => el.offsetParent !== null;

  function hasOtherControl(button, name) {
    const layer = button.closest('.fam-sheet') || document.querySelector('.fam-app') || document;
    return Array.from(layer.querySelectorAll('button, [role="button"]')).some((el) => (
      el !== button && !el.closest('.sys03-banners') && isShown(el) && nameOf(el) === name));
  }

  function dedupeBannerActions() {
    const buttons = Array.from(document.querySelectorAll(BANNER_ACTIONS));
    buttons.forEach((b) => { b.hidden = false; });
    const seen = new Set();
    buttons.filter(isShown).forEach((b) => {
      const name = nameOf(b);
      if (seen.has(name) || hasOtherControl(b, name)) b.hidden = true;
      else seen.add(name);
    });
  }

  const scheduleDedupe = () => Promise.resolve().then(dedupeBannerActions);
  ['route:change', 'layout:change', 'overlay:open', 'overlay:close'].forEach((event) => Fam.bus.on(event, scheduleDedupe));

  function createHost(ctx, className, specsFn) {
    const stack = Fam.lib.system.bannerStack({ clock: ctx });
    const host = h('div', { class: className, dataset: { statusLine: '' } }, stack.el);
    function reconcile() {
      stack.set(specsFn());
      host.hidden = stack.count() === 0;
      scheduleDedupe();
    }
    ctx.onDispose(() => stack.dispose());
    reconcile();
    return { host, reconcile };
  }

  // ---- Connection banner (SC-66) -------------------------------------------------------------------------------------
  // One-line banners (M1): everything the owner needs is in the title; the banner shows it on one 32 dp line.
  const SEP = ' · ';
  const joined = (...parts) => parts.filter(Boolean).join(SEP);

  function savedNote(info) {
    return info.updatedAt === undefined ? '' : 'saved ' + Fam.format.time(info.updatedAt);
  }

  function connectionSpecs(info) {
    const retry = { label: ACTIONS.retry.label, onClick: () => runConnectionAction('retry', info.computerId) };
    const open = { label: 'Open computer', onClick: () => Fam.router.push('SC-38', { computerId: info.computerId }) };
    const connectAction = { label: ACTIONS.connect.label, onClick: () => runConnectionAction('connect', info.computerId) };
    const vpn = info.attempt >= VPN_HINT_FROM_ATTEMPT ? 'Is your VPN on?' : '';
    const n = info.name;
    const table = {
      reconnecting: () => ({ tone: 'warning', title: joined('Reconnecting to ' + n, 'attempt ' + (info.attempt || 1), vpn), actions: [retry] }),
      connecting: () => ({ tone: 'info', title: 'Connecting to ' + n, actions: [] }),
      noNetwork: () => ({ tone: 'warning', title: joined('No network', n + ' cannot be reached', savedNote(info)), actions: [retry] }),
      unreachable: () => ({ tone: 'error', title: joined(n + ' did not answer', 'Is it awake?', vpn, savedNote(info)), actions: [retry, open] }),
      authFailed: () => ({ tone: 'error', title: joined('This phone\'s key is not on ' + n, savedNote(info)), actions: [open] }),
      hostKeyChanged: () => ({ tone: 'error', title: joined('The identity of ' + n + ' changed', 'read-only until you review the key'), actions: [open] }),
      paused: () => ({ tone: 'info', title: joined('Updates from ' + n + ' are paused', savedNote(info)), actions: [connectAction] }),
      disconnected: () => ({ tone: 'info', title: joined(n + ' disconnected', savedNote(info)), actions: [connectAction] }),
      connected: () => (info.stale
        ? { tone: 'warning', title: joined('Updates from ' + n + ' are delayed', 'updated ' + Fam.format.age(info.updatedAt)), actions: [{ label: 'Refresh', onClick: () => refresh(info.computerId) }] }
        : null),
    };
    const spec = table[info.status]();
    return spec && Object.assign({ text: '' }, spec);
  }

  function scopedComputerIds(computerId, restored) {
    if (computerId) return [computerId];
    const trouble = computers().filter((c) => GLOBAL_BANNER_STATUS.indexOf(effective(c).status) >= 0).map((c) => c.id);
    return trouble.concat(Array.from(restored.keys()).filter((id) => trouble.indexOf(id) < 0));
  }

  function connectionBanner(ctx, opts) {
    const computerId = opts && opts.computerId;
    const restored = new Map();
    const specFor = (id) => {
      const info = connectionInfo(id);
      if (restored.has(id) && info.status === 'connected') return { key: id, tone: 'success', title: joined('Connected again', info.label), text: '', actions: [] };
      const spec = connectionSpecs(info);
      return spec && Object.assign({ key: id }, spec);
    };
    const { host, reconcile } = createHost(ctx, 'sys03-banners', () => scopedComputerIds(computerId, restored).map(specFor).filter(Boolean));
    host.dataset.kind = 'connection';
    const onRestored = (e) => {
      if (computerId && e.computerId !== computerId) return;
      if (restored.has(e.computerId)) restored.get(e.computerId).cancel();
      restored.set(e.computerId, ctx.after(RESTORED_VISIBLE_MS, () => { restored.delete(e.computerId); reconcile(); }));
      reconcile();
    };
    ctx.on('system:connection:restored', onRestored);
    ctx.select((state) => ({ list: state.computers, force: (state.ui || {}).forceState }), reconcile);
    ctx.on('clock:minute', reconcile);
    return host;
  }

  // ---- Drift banner (SC-68) ------------------------------------------------------------------------------------------
  const dismissedKeys = () => Fam.store.get(DISMISSED_PATH) || [];
  const dismiss = (key) => Fam.store.set(DISMISSED_PATH, dismissedKeys().concat([key]));

  function knownBadSpec() {
    const update = Fam.store.get('update') || {};
    if (!update.knownBad) return null;
    const key = 'knownBad:' + update.current;
    return {
      key, tone: 'error', title: 'This version of Familiar has a known problem', text: 'Update now.',
      actions: [{ label: 'Update now', onClick: () => Fam.ui.open('SC-40') }],
      dismissible: !update.securityFlagged, onDismiss: () => dismiss(key),
    };
  }

  function driftSpec(computerId) {
    const computer = computerId && computerById(computerId);
    if (!computer || !exceedsTested(computer.claudeVersion)) return null;
    const key = 'drift:' + computer.id + ':' + computer.claudeVersion;
    return {
      key, tone: 'warning',
      title: Fam.text.safe(computer.name) + ' runs a newer claude command (' + computer.claudeVersion + ') than this app was tested with (up to ' + TESTED_RANGE_LABEL + ').',
      text: 'Chat may miss details. Terminal always works.',
      actions: [], dismissible: true, onDismiss: () => dismiss(key),
    };
  }

  function driftBanner(ctx, opts) {
    const computerId = opts && opts.computerId;
    const { host, reconcile } = createHost(ctx, 'sys03-banners', () => [knownBadSpec(), driftSpec(computerId)]
      .filter((spec) => spec && dismissedKeys().indexOf(spec.key) < 0));
    host.dataset.kind = 'drift';
    ctx.select((state) => ({ list: state.computers, update: state.update, dismissed: (state.ui || {})['SC-68'] }), reconcile);
    return host;
  }

  Fam.lib = Fam.lib || {};
  Fam.lib.system = Object.assign(Fam.lib.system || {}, {
    connectionInfo, connectionChip, connectionBanner, driftBanner, connectionAction, runConnectionAction,
    setConnection, retryNow, connect, disconnect, refresh, block, unblock, ensureLocalNetwork,
    markStale, versionDrift: exceedsTested, parseVersion, routeLabel: (route) => ROUTE_LABEL[route] || route,
  });
}(window.Fam = window.Fam || {}));
