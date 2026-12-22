(function (Fam) {
  'use strict';
  // SC-75 Snackbar / toast (owner b15-sys-lib). Engine + API: Fam.lib.system.snackbar.show(spec) -> handle.
  //   spec: {text, action?:{label,onClick}, secondaryAction?:{label,onClick}, durationMs?, tone?,
  //          countdown?:(secondsLeft)=>string, onDismiss?(reason)}
  //   handle: {id, update({text?, action?, secondaryAction?, countdown?}), dismiss()}; `text` replaces a countdown text
  //   reason: 'timeout' | 'action' (either action) | 'dismissed' (the Dismiss button, handle.dismiss()).
  // Two lanes share one host: "transient" (plain, 4 s) and "persistent" (has a countdown, e.g. the 60 s Restore of
  // SC-55). Each lane shows one snackbar at a time and queues the rest, so a long Restore never delays "Copied".
  // Timed by Fam.clock, so pausing the simulated clock pauses the snackbar. Plain snackbars pause while hovered or
  // focused; a persistent one never pauses because it mirrors a real deadline.
  // Complexity: O(1) per show/finish, O(q) to remove a queued entry; memory O(q) for q waiting entries.

  const SCREEN_ID = 'SC-75';
  const COUNTDOWN_TICK_MS = 1000;
  const MS_PER_SECOND = 1000;
  const ICON_SIZE = 16;
  const DISMISS_LABEL = 'Dismiss message';
  const TONE_ICON = Object.freeze({ info: 'info', success: 'check', warning: 'warning', error: 'error' });
  const DEFAULT_TONE = 'info';
  // Things the snackbar must not cover: a screen's dock (composer, card actions) and a bottom sheet's actions.
  const OBSTRUCTION_SELECTOR = '.fam-dock, .fam-sheet[data-presentation="bottom-sheet"]';
  const WATCHED_EVENTS = Object.freeze(['layout:change', 'route:change', 'overlay:open', 'overlay:close']);
  const LANE_NAMES = Object.freeze(['persistent', 'transient']); // top to bottom

  const lanes = {};
  let host = null;
  let stopWatching = null;
  let resizeObserver = null;
  const watched = new Set();

  // ---- host and layout --------------------------------------------------------------------------------------

  function createHost() {
    LANE_NAMES.forEach((name) => {
      lanes[name] = {
        name,
        queue: [],
        current: null,
        el: Fam.h('div', { class: 'fam-snackbar-lane', role: 'status', dataset: { lane: name } }),
      };
    });
    return Fam.h('div', { class: 'fam-snackbar-host', hidden: true },
      LANE_NAMES.map((name) => lanes[name].el));
  }

  // Visible obstructions, from the frame bottom up: [{el, height}] (dp).
  function obstructions() {
    const app = Fam.shell.appEl();
    const bottom = app.getBoundingClientRect().bottom;
    const scale = Fam.device.scale();
    return Array.from(app.querySelectorAll(OBSTRUCTION_SELECTOR))
      .map((el) => ({ el, rect: el.getBoundingClientRect() }))
      .filter(({ rect }) => rect.height > 0)
      .map(({ el, rect }) => ({ el, height: (bottom - rect.top) / scale }));
  }

  // The host keeps out of a separating vertical hinge (it uses the side right of it, where the composer is) and sits
  // above the highest obstruction, which would otherwise be covered by the message.
  function place() {
    const hinge = Fam.layout.get().hinge;
    const vertical = hinge && hinge.orientation === 'vertical' ? hinge : null;
    host.style.setProperty('--fam-snackbar-left', vertical ? (vertical.x + vertical.w) + 'px' : '0px');
    // Tabletop: the docked composer starts right under the fold, so a snackbar "above it" would sit on the fold (no control within 24 dp of it);
    // it stays at the bottom of the lower half instead and may cover its panel for a few seconds.
    const tabletop = hinge && hinge.orientation === 'horizontal';
    const found = obstructions();
    host.style.setProperty('--fam-snackbar-obstruction', (tabletop ? 0 : Math.max(0, ...found.map((o) => o.height))) + 'px');
    watch(found.map((o) => o.el));
  }

  // Observes only what changed: re-observing an element would fire the observer again and again.
  function watch(elements) {
    const next = new Set(elements);
    watched.forEach((el) => { if (!next.has(el)) { resizeObserver.unobserve(el); watched.delete(el); } });
    next.forEach((el) => { if (!watched.has(el)) { resizeObserver.observe(el); watched.add(el); } });
  }

  function startWatching() {
    resizeObserver = new ResizeObserver(place);
    const stops = WATCHED_EVENTS.map((name) => Fam.bus.on(name, place));
    place();
    return () => { stops.forEach((stop) => stop()); resizeObserver.disconnect(); watched.clear(); resizeObserver = null; };
  }

  function ensureMounted() {
    if (!host) host = createHost();
    if (!host.isConnected) (Fam.shell.appEl() || document.body).append(host);
    return host;
  }

  function isIdle() {
    return LANE_NAMES.every((name) => !lanes[name].current);
  }

  // The host watches layout, route and overlay changes only while something is visible.
  function syncHost() {
    if (!host) return;
    const idle = isIdle();
    host.hidden = idle;
    if (idle && stopWatching) { stopWatching(); stopWatching = null; }
    if (!idle && !stopWatching) stopWatching = startWatching();
  }

  // ---- entries ----------------------------------------------------------------------------------------------

  function secondsLeft(entry) {
    return Math.max(0, Math.ceil((entry.deadline - Fam.clock.now()) / MS_PER_SECOND));
  }

  function textOf(entry) {
    const s = entry.spec;
    return Fam.text.safe(s.countdown ? s.countdown(secondsLeft(entry)) : s.text);
  }

  function paintText(entry) {
    if (!entry.view) return;
    const text = textOf(entry);
    entry.view.text.textContent = text;
    entry.view.text.title = text; // the line is cut with an ellipsis; the full text stays available
  }

  function paintActions(entry) {
    if (!entry.view) return;
    Fam.clear(entry.view.actionSlot);
    [entry.spec.action, entry.spec.secondaryAction].filter(Boolean).forEach((action) => {
      entry.view.actionSlot.append(Fam.ui.button({ label: action.label, variant: 'text', onClick: () => runAction(entry, action) }));
    });
  }

  function arm(entry) {
    entry.deadline = Fam.clock.now() + entry.remainingMs;
    entry.expire = Fam.clock.after(entry.remainingMs, () => finish(entry, 'timeout'));
    if (entry.persistent) entry.tick = Fam.clock.every(COUNTDOWN_TICK_MS, () => paintText(entry));
  }

  function disarm(entry) {
    if (entry.expire) entry.expire.cancel();
    if (entry.tick) entry.tick.cancel();
    entry.expire = null;
    entry.tick = null;
  }

  // Plain snackbars hold their remaining time while hovered or focused (WCAG 2.2.1).
  function syncHold(entry) {
    if (entry.done || entry.persistent) return;
    const hold = entry.hover || entry.focus;
    if (hold && entry.expire) {
      entry.remainingMs = Math.max(0, entry.deadline - Fam.clock.now());
      disarm(entry);
    } else if (!hold && !entry.expire) {
      arm(entry);
    }
  }

  function buildView(entry) {
    const s = entry.spec;
    const text = Fam.h('span', { class: 'fam-snackbar__text', aria: { live: 'off' } });
    const actionSlot = Fam.h('span', { class: 'fam-snackbar__action' });
    const el = Fam.h('div', {
      class: 'fam-snackbar',
      dataset: { tone: s.tone, persistent: entry.persistent ? 'true' : null },
      on: {
        pointerenter: () => { entry.hover = true; syncHold(entry); },
        pointerleave: () => { entry.hover = false; syncHold(entry); },
        focusin: () => { entry.focus = true; syncHold(entry); },
        focusout: (e) => {
          if (e.relatedTarget && el.contains(e.relatedTarget)) return;
          entry.focus = false;
          syncHold(entry);
        },
      },
    }, Fam.h('span', { class: 'fam-snackbar__icon' }, Fam.icon(TONE_ICON[s.tone], { size: ICON_SIZE })), text, actionSlot,
    entry.persistent ? null : Fam.ui.iconButton({ icon: 'close', label: DISMISS_LABEL, onClick: () => finish(entry, 'dismissed') }));
    entry.view = { el, text, actionSlot };
    paintText(entry);
    paintActions(entry);
    return el;
  }

  function start(lane, entry) {
    lane.current = entry;
    arm(entry); // first: the countdown text is computed from the deadline
    lane.el.append(buildView(entry));
    syncHost();
  }

  function release(lane, entry) {
    const queued = lane.queue.indexOf(entry);
    if (queued >= 0) lane.queue.splice(queued, 1);
    if (lane.current !== entry) return;
    lane.current = null;
    if (entry.view) entry.view.el.remove();
    const next = lane.queue.shift();
    if (next) start(lane, next);
    syncHost();
  }

  // Order matters: the lane is released first so onDismiss may show the follow-up snackbar at once.
  function finish(entry, reason) {
    if (entry.done) return;
    entry.done = true;
    disarm(entry);
    release(entry.lane, entry);
    if (typeof entry.spec.onDismiss === 'function') entry.spec.onDismiss(reason);
  }

  function runAction(entry, action) {
    finish(entry, 'action');
    if (typeof action.onClick === 'function') action.onClick();
  }

  // ---- public API -------------------------------------------------------------------------------------------

  function normaliseAction(action) {
    return action && action.label ? { label: String(action.label), onClick: action.onClick } : null;
  }

  function normalise(spec) {
    const s = spec || {};
    const duration = Number.isFinite(s.durationMs) && s.durationMs > 0 ? s.durationMs : Fam.config.toastMs;
    return {
      text: String(s.text === undefined || s.text === null ? '' : s.text),
      action: normaliseAction(s.action),
      secondaryAction: normaliseAction(s.secondaryAction),
      durationMs: duration,
      tone: TONE_ICON[s.tone] ? s.tone : DEFAULT_TONE,
      countdown: typeof s.countdown === 'function' ? s.countdown : null,
      onDismiss: s.onDismiss,
    };
  }

  function show(spec) {
    ensureMounted();
    const normalised = normalise(spec);
    const lane = lanes[normalised.countdown ? 'persistent' : 'transient'];
    const entry = {
      id: Fam.id('snackbar'), spec: normalised, lane, persistent: Boolean(normalised.countdown), view: null, done: false,
      remainingMs: normalised.durationMs, deadline: 0, expire: null, tick: null, hover: false, focus: false,
    };
    if (lane.current) lane.queue.push(entry); else start(lane, entry);
    return {
      id: entry.id,
      update(patch) {
        if (entry.done || !patch) return;
        if ('countdown' in patch && typeof patch.countdown === 'function') entry.spec.countdown = patch.countdown;
        if ('text' in patch) { entry.spec.text = String(patch.text); entry.spec.countdown = null; } // fixed text from now on
        if ('action' in patch) entry.spec.action = normaliseAction(patch.action);
        if ('secondaryAction' in patch) entry.spec.secondaryAction = normaliseAction(patch.secondaryAction);
        paintText(entry);
        if ('action' in patch || 'secondaryAction' in patch) paintActions(entry);
      },
      dismiss() { finish(entry, 'dismissed'); },
    };
  }

  // App reset: the clock already dropped the timers; drop the DOM and the queues without calling onDismiss.
  function clearAll() {
    LANE_NAMES.forEach((name) => {
      const lane = lanes[name];
      if (!lane) return;
      [lane.current].concat(lane.queue).forEach((entry) => { if (entry) { entry.done = true; disarm(entry); } });
      lane.current = null;
      lane.queue = [];
      Fam.clear(lane.el);
    });
    syncHost();
  }

  Fam.lib = Fam.lib || {};
  Fam.lib.system = Object.assign(Fam.lib.system || {}, { snackbar: { show } });
  Fam.bus.on('app:before-reset', clearAll);

  // ---- the screen: a demo of every variant for design review ------------------------------------------------

  const COUNTDOWN_DEMO_TEXT = (s) => 'Removed 1 session \u00b7 ' + s + ' s left';
  const DEMOS = Object.freeze([
    { label: 'Copied (4 s)', spec: () => ({ text: 'Copied to clipboard', tone: 'success' }) },
    { label: 'With action (4 s)', spec: () => ({ text: 'Archived 1 session', action: { label: 'Undo', onClick: () => {} } }) },
    { label: 'Error', spec: () => ({ text: 'Could not reach Studio desktop', tone: 'error' }) },
    {
      label: 'Restore (60 s)',
      spec: () => ({
        text: '', durationMs: Fam.config.undoWindowMs, countdown: COUNTDOWN_DEMO_TEXT,
        action: { label: 'Restore', onClick: () => {} },
      }),
    },
  ]);

  Fam.registerScreen(SCREEN_ID, {
    title: 'Snackbar',
    module: 'system',
    kind: 'component',
    render(ctx) {
      const handles = [];
      const buttons = DEMOS.map((demo) => Fam.ui.button({
        label: demo.label,
        variant: 'tonal',
        onClick: () => handles.push(show(demo.spec())),
      }));
      ctx.body.append(Fam.h('div', { class: 'sc75-demo' },
        Fam.h('p', { class: 'sc75-demo__note' }, 'Messages appear above the bottom bar. Plain messages pause while hovered or focused.'),
        Fam.h('div', { class: 'sc75-demo__row' }, buttons)));
      ctx.onDispose(() => handles.forEach((handle) => handle.dismiss()));
    },
  });
}(window.Fam = window.Fam || {}));
