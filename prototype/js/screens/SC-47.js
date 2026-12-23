(function (Fam) {
  'use strict';
  // SC-47 Background connection (notification N-04): persistent, minimum importance, kept in step with the sessions.
  // Policy B: it goes away 10 minutes after nothing works or waits.
  const SURFACE = 'SC-47';
  const KEY = 'background';
  const IDLE_CANCEL_MS = 10 * Fam.MS.minute;
  const DISCONNECTED_PATH = 'ui.SC-47.disconnected';
  const DISCONNECT_TOAST = 'Background connection stopped. It starts again when a session works.';
  const TAP_TEXT = 'Tap to open Sessions';
  // Values of app.backgroundPolicy, set in SC-39 Settings.
  const POLICY = Object.freeze({ WHILE_RUNNING: 'whileRunning', ALWAYS: 'always', APP_OPEN: 'appOpen' });

  const shade = () => Fam.lib.system.shade;

  // Counts over connected computers only. Time O(computers + sessions).
  function summary() {
    const connected = new Set((Fam.store.get('computers') || []).filter((c) => c.status === 'connected').map((c) => c.id));
    const states = (Fam.store.get('sessions') || [])
      .filter((s) => connected.has(s.computerId) && s.kind === 'background')
      .map((s) => Fam.model.shownStateOf(s));
    return {
      computers: connected.size,
      working: states.filter((s) => s === 'working').length,
      waiting: states.filter((s) => s === 'waiting').length,
    };
  }

  function summaryLine(counts) {
    const parts = ['Connected to ' + Fam.format.count(counts.computers, 'computer')];
    if (counts.working) parts.push(counts.working + ' working');
    if (counts.waiting) parts.push(counts.waiting + (counts.waiting === 1 ? ' needs you' : ' need you'));
    return parts.join(' · ');
  }

  function disconnect() {
    Fam.store.set(DISCONNECTED_PATH, true);
    shade().cancelByKey(KEY);
    Fam.bus.emit('system:background:disconnect', {});
    Fam.ui.toast({ text: DISCONNECT_TOAST });
  }

  function lockNow() {
    Fam.notify.closeShade();
    Fam.lock.lock();
  }

  function build() {
    if (!shade().notificationsAllowed()) return null;
    const open = () => shade().open({ key: KEY, go: () => Fam.router.switchDest('inbox') });
    return {
      id: shade().notificationId(KEY),
      key: KEY,
      channel: 'foreground',
      channelLabel: 'Background connection',
      title: summaryLine(summary()),
      text: TAP_TEXT,
      ongoing: true,
      headsUp: false,
      publicTitle: 'Familiar is connected',
      publicText: '',
      whenTs: Fam.clock.now(),
      actions: [
        { id: 'disconnect', label: 'Disconnect', onAction: disconnect },
        { id: 'lock', label: 'Lock now', onAction: lockNow },
      ],
      onOpen: open,
    };
  }

  Fam.notify.define(SURFACE, { channel: 'foreground', build });

  // Keeps the notification in step with the store. `idle` is the pending 10-minute cancel, `wasActive` the last
  // seen "something works or waits".
  function createKeeper(scope) {
    let idle = null;
    let wasActive = false;

    const posted = () => Fam.notify.list().find((n) => n.key === KEY);
    const stopIdle = () => { if (idle) { idle.cancel(); idle = null; } };
    const startIdle = () => {
      if (idle || !posted()) return;
      idle = scope.after(IDLE_CANCEL_MS, () => { idle = null; shade().cancelByKey(KEY); });
    };

    // whileRunning: posted while something works or waits, cancelled 10 min after; always: posted while any computer
    // is connected; appOpen: never posted (no background connection).
    function sync() {
      const policy = Fam.store.get('app.backgroundPolicy') || POLICY.WHILE_RUNNING;
      if (policy === POLICY.APP_OPEN) { stopIdle(); wasActive = false; shade().cancelByKey(KEY); return; }
      const counts = summary();
      const active = counts.working + counts.waiting > 0 || (policy === POLICY.ALWAYS && counts.computers > 0);
      if (active && !wasActive) Fam.store.set(DISCONNECTED_PATH, false);
      wasActive = active;
      if (!active) { startIdle(); return; }
      stopIdle();
      if (Fam.store.get(DISCONNECTED_PATH)) return;
      const current = posted();
      if (!current || current.title !== summaryLine(counts)) Fam.notify.post(SURFACE, {});
    }

    function reset() { idle = null; wasActive = false; sync(); }
    return { sync, reset };
  }

  Fam.shell.onReady((layer, statusbar, scope) => {
    const keeper = createKeeper(scope);
    scope.subscribe('sessions', keeper.sync);
    scope.subscribe('computers', keeper.sync);
    scope.subscribe('app', keeper.sync);
    scope.on('app:reset', keeper.reset);
    keeper.sync();
  });
}(window.Fam = window.Fam || {}));
