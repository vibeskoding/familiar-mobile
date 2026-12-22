(function (Fam) {
  'use strict';
  // SC-45 Finished / failed (notification N-02). Also watches sessions and posts one notification per session
  // that ends while it is not on screen (US-055.3: updated in place, grouped per computer by the shade).
  const SURFACE = 'SC-45';
  const RUNNING = new Set(['working', 'waiting']);
  const OUTCOMES = {
    done: { channel: 'finished', channelLabel: 'Finished', word: 'is done', publicTitle: 'A session is done', text: 'Open to read the result' },
    failed: { channel: 'failed', channelLabel: 'Failed or stopped', word: 'failed', publicTitle: 'A session failed', text: 'Open to see what happened' },
    stopped: { channel: 'failed', channelLabel: 'Failed or stopped', word: 'stopped', publicTitle: 'A session stopped', text: 'Open to see what happened' },
  };

  const shade = () => Fam.lib.system.shade;
  const keyOf = (sessionId) => 'done:' + sessionId;

  function outcomeOf(session) {
    if (Fam.model.stateOf(session) === 'done') return 'done';
    return session.state === 'failed' ? 'failed' : 'stopped';
  }

  function build(payload) {
    const session = shade().resolveSession(payload.sessionId);
    const computer = shade().computerOf(session);
    if (!session || !computer || !shade().notificationsAllowed() || shade().sessionOnScreen(session.id)) return null;
    const outcome = OUTCOMES[payload.outcome || outcomeOf(session)];
    const key = keyOf(session.id);
    const target = { key, sessionId: session.id, go: () => Fam.router.go(shade().sessionHash(session.id)) };
    const open = () => shade().open(target);
    return {
      id: shade().notificationId(key),
      key,
      sessionId: session.id,
      channel: outcome.channel,
      channelLabel: outcome.channelLabel,
      title: shade().sessionTitle(session) + ' ' + outcome.word,
      text: outcome.text,
      subText: shade().placeLine(session),
      computerId: computer.id,
      computerLabel: Fam.text.safe(computer.name),
      group: computer.id,
      publicTitle: outcome.publicTitle,
      publicText: '',
      whenTs: Fam.clock.now(),
      actions: [{ id: 'open', label: 'Open', onAction: open }],
      onOpen: open,
    };
  }

  Fam.notify.define(SURFACE, { channel: 'finished', build });

  // ---- watcher: working or waiting -> done or stopped posts; back to running cancels --------------------------------
  // Time O(sessions) per store change; space O(sessions) for the last-seen state map.
  const lastState = new Map();
  let resetting = false; // the store reload of an app reset is not a session finishing

  function snapshot(sessions) {
    lastState.clear();
    sessions.forEach((s) => lastState.set(s.id, Fam.model.stateOf(s)));
  }

  function onSessionChange(session) {
    if (resetting) return;
    const before = lastState.get(session.id);
    const now = Fam.model.stateOf(session);
    lastState.set(session.id, now);
    if (before === now || session.kind !== 'background') return;
    if (RUNNING.has(now)) { shade().cancelByKey(keyOf(session.id)); return; }
    if (RUNNING.has(before) && (now === 'done' || now === 'stopped')) Fam.notify.post(SURFACE, { sessionId: session.id });
  }

  Fam.shell.onReady((layer, statusbar, scope) => {
    snapshot(Fam.store.get('sessions') || []);
    scope.subscribe('sessions', (sessions) => (sessions || []).forEach(onSessionChange));
    scope.on('app:before-reset', () => { resetting = true; });
    scope.on('app:reset', () => { snapshot(Fam.store.get('sessions') || []); resetting = false; });
  });
}(window.Fam = window.Fam || {}));
