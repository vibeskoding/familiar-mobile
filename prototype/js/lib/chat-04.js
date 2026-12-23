/*
 * chat-04: read-only sessions (owner b09-chat-screen). Exposes Fam.lib.chat.readOnly; call at RENDER time.
 * A session is read-only on the phone while it is open in a Visual Studio Code chat panel ('vscode') or attached in a
 * terminal on the computer ('terminal'): a second writer would fork the conversation (UX-32, US-049, US-050).
 * There is no read-only banner (Addendum O): the composer slot shows one line instead (chat-02 setReadOnlyReason).
 *
 *   readOnly.kindOf(session)                 -> null | 'vscode' | 'terminal'
 *   readOnly.continueHere(sessionId, howTo)  "Continue here" (familiar-vscode F-108): a session held by the Visual Studio Code panel of a
 *                                             connected computer is taken over after "Continue here?"; the tab there closes and nothing is
 *                                             sent: queued messages stay held until "Send now". Where it cannot be (a terminal attach,
 *                                             another window, no connection) `howTo()` shows the steps instead.
 *   readOnly.reasonFor(kind, session)        -> composer line text, e.g. "Read-only \u00b7 attached in Terminal on Build box"
 *   readOnly.watch(ctx, sessionId)           -> watcher {kind(), onChange(fn(kind, prevKind))}; store-driven, disposed with ctx
 *   readOnly.banner(ctx, watcher, {sessionId}) -> Node: the one-line notice "Now running in the background" shown for
 *                                             NOTICE_MS after the live switch (O2 banner: 32 dp, neutral, no bar).
 *   readOnly.resumedBanner(ctx, {sessionId}) -> Node: "Resumed on <computer>" while sessions[].resumedOnComputer is set
 *                                             (US-051); dismissible, remembered in ui.SC-15.dismissedResumed.<id>.
 * Complexity: kindOf is O(1); watch does one O(sessions) lookup per store change of 'sessions'.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const NOTICE_MS = 4000;
  const KIND_VSCODE = 'vscode';
  const KIND_TERMINAL = 'terminal';
  const FALLBACK_COMPUTER = 'the computer';
  const DISMISSED_PATH = 'ui.SC-15.dismissedResumed';
  const DISMISS_LABEL = 'Dismiss';
  const RESUMED_TEXT = 'Now running in the background. You can continue here.';
  const REASON = {
    [KIND_VSCODE]: 'open in Visual Studio Code on ',
    [KIND_TERMINAL]: 'attached in Terminal on ',
  };

  const sessionOf = (sessionId) => (Fam.store.get('sessions') || []).find((s) => s.id === sessionId);

  function computerNameOf(session) {
    const computer = session && (Fam.store.get('computers') || []).find((c) => c.id === session.computerId);
    return computer ? Fam.text.safe(computer.name) : FALLBACK_COMPUTER;
  }

  function kindOf(session) {
    if (!session) return null;
    if (session.inPanel || session.inOtherWindow) return KIND_VSCODE;
    return session.attachedElsewhere ? KIND_TERMINAL : null;
  }

  const canTakeOver = (session) => Boolean(session) && session.inPanel === true && Fam.lib.system.connectionInfo(session.computerId).writable;

  function continueHere(sessionId, howTo) {
    const session = sessionOf(sessionId);
    if (!canTakeOver(session)) { howTo(); return; }
    const running = session.status === 'busy';
    const queued = (Fam.store.get('ui.queue.' + sessionId) || []).length > 0;
    Fam.ui.confirm({
      title: 'Continue here?', confirmLabel: 'Continue here',
      text: 'The tab on ' + computerNameOf(session) + ' closes.' + (running ? ' A turn is running there; it stops.' : '')
        + (queued ? ' Queued messages stay held until you send them.' : ''),
    }).then((ok) => {
      const live = sessionOf(sessionId);
      if (!ok) return;
      if (!canTakeOver(live)) { howTo(); return; } // it changed while the question was open
      Fam.store.batch(() => { // held first: the session turning writable must not send anything
        Fam.lib.chat.turns.keepHeld(sessionId);
        Fam.store.patchById('sessions', sessionId, { inPanel: false, kind: 'background', state: 'done', status: 'idle', hasProcess: true, stoppedWhileWorking: running });
      });
    });
  }

  function watch(ctx, sessionId) {
    const listeners = new Set();
    let kind = kindOf(sessionOf(sessionId));
    ctx.subscribe('sessions', () => {
      const next = kindOf(sessionOf(sessionId));
      if (next === kind) return;
      const prev = kind;
      kind = next;
      Array.from(listeners).forEach((fn) => fn(kind, prev));
    });
    return {
      kind() { return kind; },
      onChange(fn) { listeners.add(fn); return () => listeners.delete(fn); },
    };
  }

  function banner(ctx, watcher) {
    const root = h('div', { class: 'chat04-banner', role: 'status', hidden: true, dataset: { kind: 'resumed' } },
      Fam.icon('check', { size: 16 }), h('p', { class: 'chat04-banner__text' }, RESUMED_TEXT));
    let timer = null;

    function hide() {
      if (timer) timer.cancel();
      timer = null;
      root.hidden = true;
    }

    watcher.onChange((kind, prev) => {
      if (kind || !prev) { hide(); return; }
      root.hidden = false;
      ctx.announce(RESUMED_TEXT, 'polite');
      if (timer) timer.cancel();
      timer = ctx.after(NOTICE_MS, hide);
    });
    return root;
  }

  function resumedBanner(ctx, opts) {
    const root = h('div', { class: 'chat04-banner', role: 'status', hidden: true, dataset: { kind: 'info' } });
    const dismissedPath = DISMISSED_PATH + '.' + opts.sessionId;

    function draw() {
      const session = sessionOf(opts.sessionId);
      const show = Boolean(session && session.resumedOnComputer) && !Fam.store.get(dismissedPath);
      Fam.clear(root);
      root.hidden = !show;
      if (!show) return;
      root.append(
        Fam.icon('remote', { size: 16 }),
        h('p', { class: 'chat04-banner__text' }, 'Resumed on ' + computerNameOf(session)),
        Fam.ui.iconButton({ icon: 'close', label: DISMISS_LABEL, onClick: () => Fam.store.set(dismissedPath, true) }),
      );
    }

    ctx.subscribe('sessions', draw);
    ctx.subscribe(DISMISSED_PATH, draw, { immediate: true });
    return root;
  }

  Fam.lib.chat.readOnly = {
    continueHere,
    resumedBanner,
    NOTICE_MS,
    kindOf,
    reasonFor(kind, session) { return 'Read-only \u00b7 ' + (REASON[kind] || '') + computerNameOf(session); },
    watch,
    banner,
  };
}(window.Fam = window.Fam || {}));
