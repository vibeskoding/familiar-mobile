(function (Fam) {
  'use strict';
  // Fam.lib.system.shade: helpers shared by the notification surfaces SC-44..SC-48 (owner b18-shade).
  // Everything is read at call time; nothing here touches the DOM.
  const SESSION_SCREEN = 'SC-15';
  const MISSING_SESSION_TITLE = 'This session no longer exists';
  const MISSING_SESSION_TEXT = 'It may have been deleted on the computer.';
  const MISSING_SESSION_ACTION = 'Go to Sessions';

  const list = (path) => Fam.store.get(path) || [];
  const idOf = (item) => item.id;

  function resolveSession(idLike) {
    return list('sessions').find((s) => s.id === idLike || s.sessionId === idLike) || null;
  }

  function resolveCard(cardId) {
    return list('cards').find((c) => c.id === cardId) || null;
  }

  function computerOf(session) {
    return session ? list('computers').find((c) => idOf(c) === session.computerId) || null : null;
  }

  function projectOf(session) {
    return session ? list('projects').find((p) => idOf(p) === session.projectId) || null : null;
  }

  function sessionTitle(session) {
    return Fam.text.safe((session && (session.name || session.title)) || 'Session');
  }

  // "Studio desktop · Atlas API": the sub-text of a notification. Untrusted names pass through Fam.text.safe.
  function placeLine(session) {
    const computer = computerOf(session);
    const project = projectOf(session);
    return [computer && computer.name, project && (project.alias || Fam.path.basename(project.path))].filter(Boolean).map(Fam.text.safe).join(' · ');
  }

  function ellipsize(text, maxChars) {
    return Fam.text.truncate(Fam.text.safe(text), maxChars);
  }

  // US-054.6: a notification never posts for the session the user is looking at.
  function sessionOnScreen(sessionId) {
    if (Fam.notify.isShadeOpen() || Fam.device.phoneLocked() || Fam.lock.isLocked()) return false;
    const top = Fam.router.current().top;
    if (!top || top.screen !== SESSION_SCREEN) return false;
    const shown = resolveSession(top.params.sessionId);
    const asked = resolveSession(sessionId);
    return Boolean(shown && asked && shown.id === asked.id);
  }

  // SC-42: when the system permission is denied nothing is posted.
  function notificationsAllowed() {
    return Fam.store.get('app.notificationsAllowed') !== false;
  }

  function notificationId(key) {
    return 'n-' + key;
  }

  function cancelWhere(predicate) {
    Fam.notify.list().filter(predicate).forEach((n) => Fam.notify.cancel(n.id));
  }

  function cancelByKey(key) {
    cancelWhere((n) => n.key === key);
  }

  function unlockPhone() {
    return Fam.device.phoneLocked() ? Promise.resolve(Fam.device.requestUnlock()).then(Boolean) : Promise.resolve(true);
  }

  // Grace period (US-054.5): no new app lock within `app.lockAfterMin` minutes of the last app unlock.
  let lastAppUnlockAt = null;
  Fam.bus.on('lock:change', (e) => { if (!e.locked) lastAppUnlockAt = Fam.clock.now(); });
  Fam.bus.on('app:reset', () => { lastAppUnlockAt = null; });

  function graceActive() {
    const app = Fam.store.get('app') || {};
    return lastAppUnlockAt !== null && Fam.clock.now() - lastAppUnlockAt < (app.lockAfterMin || 0) * Fam.MS.minute;
  }

  // A notification or a keyguard unlock brings the app back from outside: app lock engages when it is on and the
  // grace period has passed (SPEC IS-02: Open -> keyguard -> app lock SC-43 -> SC-73).
  function engageAppLock() {
    if (Fam.store.get('app.appLock') && !Fam.lock.isLocked() && !graceActive()) Fam.lock.lock();
  }

  // App lock (SC-43 then SC-73) when it is on and the grace period has passed; Fam.lock owns the unlock.
  function unlockApp() {
    engageAppLock();
    if (!Fam.lock.isLocked()) return Promise.resolve(true);
    const attempt = Fam.lock.ensureUnlocked ? Fam.lock.ensureUnlocked() : Fam.lock.unlock();
    return Promise.resolve(attempt).then(() => !Fam.lock.isLocked());
  }

  // Device unlock, then app lock. Resolves false when either is declined: the notification then stays (US-054.5).
  function unlockAll() {
    return unlockPhone().then((ok) => (ok ? unlockApp() : false));
  }

  function sessionHash(sessionId) {
    return Fam.router.link(SESSION_SCREEN, { sessionId });
  }

  function showMissingSession() {
    Fam.ui.dialog({
      title: MISSING_SESSION_TITLE,
      text: MISSING_SESSION_TEXT,
      dismissible: true,
      actions: [{ label: MISSING_SESSION_ACTION, variant: 'filled', autofocus: true, onClick: () => Fam.router.switchDest('inbox') }],
    });
  }

  // The "Open" behaviour of a notification (body tap and Open button), US-054.5, .7 and .8.
  // `target`: {key, sessionId?, go()}. Resolves true when the app navigated.
  function open(target) {
    return unlockAll().then((unlocked) => {
      if (!unlocked) return false;
      Fam.notify.closeShade();
      cancelByKey(target.key);
      if (target.sessionId && !resolveSession(target.sessionId)) { showMissingSession(); return false; }
      target.go();
      return true;
    });
  }

  // ---- notification list model and card (shared by the shade SC-83 and the lock screen SC-84) --------------------
  const APP_NAME = 'Familiar';
  const NO_GROUP = 'app';
  const NEEDS_YOU = 'needs-you';
  const CHANNEL_ICON = { 'needs-you': 'bell-dot', finished: 'check', failed: 'error', connection: 'debug-disconnect', foreground: 'plug', update: 'cloud-download' };
  const FALLBACK_ICON = 'bell';
  const DISMISS_LABEL = 'Dismiss';

  // Order inside a group: needs-you first, then newest first. Groups: newest first, the app group last.
  // Time O(n log n), space O(n) for n notifications.
  function groupByComputer(items) {
    const groups = new Map();
    items.forEach((n) => {
      const key = n.group || NO_GROUP;
      if (!groups.has(key)) groups.set(key, { key, label: n.group ? n.computerLabel : APP_NAME, items: [] });
      groups.get(key).items.push(n);
    });
    const rank = (n) => (n.channel === NEEDS_YOU ? 0 : 1);
    const newest = (g) => Math.max(...g.items.map((n) => n.whenTs));
    groups.forEach((g) => g.items.sort((a, b) => rank(a) - rank(b) || b.whenTs - a.whenTs));
    return Array.from(groups.values()).sort((a, b) => (a.key === NO_GROUP) - (b.key === NO_GROUP) || newest(b) - newest(a));
  }

  // Mirrors the size class and hinge of the window onto a system surface so its CSS can avoid the hinge.
  function mirrorLayout(root) {
    const apply = (lay) => {
      root.dataset.size = lay.sizeClass;
      root.dataset.posture = lay.posture;
      root.dataset.hinge = lay.hinge ? lay.hinge.orientation : 'none';
    };
    apply(Fam.layout.get());
    Fam.layout.subscribe(apply);
  }

  function refreshAges(root) {
    root.querySelectorAll('.fam-ncard__age').forEach((el) => { el.textContent = Fam.format.age(Number(el.dataset.ts)); });
  }

  // One notification. `opts.public` draws the lock-screen version (public title only, no command, path or project).
  function card(n, opts) {
    const h = Fam.h;
    const pub = Boolean(opts && opts.public);
    const titleId = Fam.id('ncard');
    const title = pub ? n.publicTitle || APP_NAME : n.title;
    const text = pub ? n.publicText : n.text;
    const lines = [
      h('span', { class: 'fam-ncard__meta' }, Fam.icon(CHANNEL_ICON[n.channel] || FALLBACK_ICON, { size: 14 }),
        h('span', null, APP_NAME + ' · ' + (n.channelLabel || n.channel)), h('span', null, ' · '),
        h('span', { class: 'fam-ncard__age', dataset: { ts: n.whenTs } }, Fam.format.age(n.whenTs))),
      h('span', { class: 'fam-ncard__title', id: titleId }, title),
      text ? h('span', { class: 'fam-ncard__text' }, text) : null,
      !pub && n.subText ? h('span', { class: 'fam-ncard__sub' }, n.subText) : null,
    ];
    const body = h('button', { type: 'button', class: 'fam-ncard__body', dataset: { act: 'body' }, on: { click: () => Fam.notify.activate(n.id) } }, lines);
    const actions = (n.actions || []).map((a) => h('button', { type: 'button', class: 'fam-ncard__action', dataset: { act: a.id }, on: { click: () => Fam.notify.runAction(n.id, a.id) } }, a.label));
    const dismiss = n.ongoing ? null : h('button', { type: 'button', class: 'fam-ncard__dismiss', dataset: { act: 'dismiss' }, 'aria-label': DISMISS_LABEL + ' ' + title, title: DISMISS_LABEL, on: { click: () => Fam.notify.cancel(n.id) } }, Fam.icon('close', { size: 14 }));
    return h('article', { class: 'fam-ncard', dataset: { nid: n.id, channel: n.channel }, 'aria-labelledby': titleId },
      body, actions.length ? h('div', { class: 'fam-ncard__actions' }, actions) : null, dismiss);
  }

  Fam.lib.system = Fam.lib.system || {};
  Fam.lib.system.shade = {
    resolveSession, resolveCard, computerOf, projectOf, sessionTitle, placeLine, ellipsize,
    sessionOnScreen, notificationsAllowed, notificationId, cancelWhere, cancelByKey,
    sessionHash, engageAppLock, unlockPhone, unlockApp, unlockAll, open, groupByComputer, mirrorLayout, refreshAges, card,
  };
}(window.Fam = window.Fam || {}));
