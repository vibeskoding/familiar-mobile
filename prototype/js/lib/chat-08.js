/*
 * chat-08: transcript overlays of the chat screen (owner b09-chat-screen). Exposes Fam.lib.chat.overlays; call at
 * RENDER time. Every subscription and timer goes through ctx, so closing the screen leaves nothing running.
 *
 *   overlays.activityRow(ctx, {sessionId}) -> Node        Button "4m . Bash npm test . 2 agents >" (K3); tapping opens
 *                                                         SC-85. Ticks each simulated second only while the session
 *                                                         works. Reads the transcript (running tool, agents), then
 *                                                         sessions[].currentTool / .activity / .agentsRunning / .workingSince.
 *   overlays.activitySnapshot(sessionId) -> {running, runningAgent, agents, recent, agentsRunning}
 *                                                         pure view of the transcript: the running tool, subagent entries,
 *                                                         the last 20 tools (top level and nested), running agent count.
 *   overlays.openActivity(sessionId, agentId?)            SC-85: a sheet below 1200 dp, the support pane from 1200 dp.
 *   overlays.toolLine(tool) / toolIcon(tool) shared by the activity line and the panels (durations and tokens: Fam.format.duration / Fam.format.tokens).
 *   overlays.scrollButtons({onUp, onDown}) -> {el, set({up, down, count})}   S4 floating up/down buttons, bottom-right.
 *   overlays.needsYouBar(ctx, {sessionId, scroller}) -> {el, refresh()}
 *                                                         "Needs you: <summary>" + Review, shown while a pending card
 *                                                         is off screen in `scroller`. Uses Fam.lib.chat.cards
 *                                                         (pending, summary, focusCard, openDetail).
 *   overlays.floatInsets(ctx, {scroller, top, dock, pinned, toTail, onChange}) -> {top(), topEdge() (without the fade), bottom(), refresh()}
 *                                                         Floating bars (owner requirement 2026-12-22, DEC-151): sets the scroller's
 *                                                         padding and scroll-padding to the part of `top` and `dock` that lies over it,
 *                                                         in the frame of any resize (ResizeObserver), and re-sticks the tail while `pinned()`.
 *   overlays.band(scroller) -> {top, bottom}              the visible band of a floating-bar scroller in client coordinates (scaled).
 *   overlays.cardSlot(ctx, {cardId, dockHost, renderNode}) -> Node
 *                                                         Places a card: inline in the transcript, or, in tabletop
 *                                                         posture, a pending question or plan card in `dockHost` (the
 *                                                         lower half) with a short note left in the transcript.
 *   overlays.capVisible(ctx, host, max)                   Shows at most `max` naturally visible children of `host`
 *                                                         (priority = DOM order); the rest get data-capped="true" and
 *                                                         a "+N" chip at the right cycles through them.
 *   overlays.opening(ctx, {onRetry}) -> {el, set(kind)}   What stands for a chat that is not there yet (familiar-vscode F-091, F-107):
 *                                                         'loading' | 'starting' shows nothing for 150 ms, then one 2 dp bar and one
 *                                                         line, after 10 s the slow line; 'failed' the refusal and Retry; null nothing.
 *                                                         Setting the same kind again keeps its clock.
 * Complexity: needsYouBar.refresh is O(pending cards) with one selector query each; the ticker is O(1) per second.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const TICK_MS = 1000;
  const REVIEW_LABEL = 'Review';
  const OPENING_SHOW_MS = 150;
  const OPENING_SLOW_MS = 10000;
  const OPENING_TEXT = Object.freeze({ loading: 'Loading this session...', starting: 'Starting the session...', failed: 'Could not start the session.' });
  const OPENING_SLOW_TEXT = 'This is taking longer than usual.';
  const ON_SCREEN_SHARE = 0.5;
  const ACTIVITY_SCREEN = 'SC-85';
  const COMPACT_PHASE = 'compacting conversation';
  const COMPACT_VERB = 'Compacting conversation';
  const FALLBACK_SUMMARY = 'A card needs your answer';
  const LOWER_HALF_KINDS = new Set(['question', 'plan', 'confirm']);
  const LOWER_HALF_NOTE = 'Answer in the lower half of the screen.';

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const cardsApi = () => Fam.lib.chat.cards;

  // ---- Tool and agent view of the transcript (pure) ----------------------------------------------------------------

  const TOOL_ICONS = { Read: 'file', Edit: 'edit', Write: 'new-file', Bash: 'terminal', Grep: 'search', Glob: 'search', Web: 'globe', WebFetch: 'globe', Task: 'hubot' };
  const GENERIC_TOOL_ICON = 'tools';
  const RECENT_TOOLS = 20;
  const toolIcon = (tool) => TOOL_ICONS[tool && tool.tool] || GENERIC_TOOL_ICON;
  const targetOf = (tool) => { const i = tool.input || {}; return i.command || i.pattern || i.path || i.url || i.query || ''; };
  // What the tool was asked to do on one line: hidden characters visible as in the approval cards, further lines counted.
  const toolLine = (tool) => cardsApi().escapeText(tool.tool || 'Tool') + (targetOf(tool) ? ' ' + cardsApi().headLine(targetOf(tool)) : '');
  const childrenOf = (agent) => agent.children || agent.tools || [];
  const isFailed = (status) => status === 'failed' || status === 'error';

  function snapshot(sessionId) {
    const list = Fam.store.get('transcripts.' + sessionId) || [];
    const tools = [];
    const agents = [];
    let running = null;
    let runningAgent = null;
    list.forEach((e) => {
      if (e.type === 'tool') { tools.push(e); if (e.status === 'running') running = e; return; }
      if (e.type !== 'subagent') return;
      agents.push(e);
      if (e.status === 'running') runningAgent = e;
      childrenOf(e).forEach((c) => { tools.push(c); if (!running && e.status === 'running' && c.status === 'running') running = c; });
    });
    const recent = tools.map((t, i) => ({ t, i })).sort((x, y) => (y.t.ts - x.t.ts) || (y.i - x.i)).slice(0, RECENT_TOOLS).map((x) => x.t);
    return { running, runningAgent, agents, recent, agentsRunning: agents.filter((a) => a.status === 'running').length };
  }

  // SC-85 is the Agents panel, a popup modal on every size.
  function openActivity(sessionId, agentId) {
    Fam.ui.open(ACTIVITY_SCREEN, { sessionId, agentId });
  }

  // Phase words for the working line: the live phase of the turn, else the running tool line.
  function phaseOf(session, snap) {
    if (session.activityLive && session.activityLive.phase) return session.activityLive.phase;
    return snap.running ? toolLine(snap.running) : session.activity || null;
  }

  function agentsText(session) {
    const n = Fam.lib.chat.agents ? Fam.lib.chat.agents.counts(session.id).running : session.agentsRunning || 0;
    return n ? n + (n === 1 ? ' agent' : ' agents') : '';
  }

  function activityRow(ctx, opts) {
    const working = h('span', { class: 'chat08-activity__working' });
    const root = h('button', { class: 'chat08-activity', type: 'button', hidden: true, on: { click: () => openActivity(opts.sessionId) } },
      working, Fam.icon('chevron-right', { size: 16 }));
    let since = null;
    let ticker = null;
    let counter = null; // the CLI's status line, read more often than the second
    let phase = null;
    let agents = '';
    let live = {};

    // S1 working line (chat-01): "Working... 1m 3s" with the dot pair, then the tool and agents. No "Esc to stop" hint (H-15, owner taste
    // "no extras"): the Stop button and Esc (US-126.2) work without it.
    // While the computer is not connected nothing is live: the line freezes to the last known state.
    const connected = (session) => !Fam.lib.system || !Fam.lib.system.connectionInfo || Fam.lib.system.connectionInfo(session.computerId).writable !== false;

    function paint() {
      const session = sessionOf(opts.sessionId);
      if (session && !connected(session)) {
        working.replaceChildren(h('span', { class: 'chat08-activity__frozen' }, 'Last seen working \u00b7 ' + Fam.format.time(session.lastActivity)));
        return;
      }
      const compacting = live.phase === COMPACT_PHASE;
      working.replaceChildren(Fam.lib.chat.workingLine({
        turnId: live.verbSeed || String(since), elapsedMs: Fam.clock.now() - since, phase: compacting ? null : phase,
        verb: compacting ? COMPACT_VERB : undefined, tokens: Fam.lib.chat.turns.screenTokens(opts.sessionId), agents,
      }));
      root.title = 'Session activity';
    }

    // Between two paints only the count changes, so the dots keep their rhythm.
    function paintCount() {
      const node = working.querySelector('.fam-tx-wtok');
      const tokens = Fam.lib.chat.turns.screenTokens(opts.sessionId);
      if (node && tokens !== null) node.textContent = Fam.lib.chat.tokensPart(tokens);
    }

    function stop() {
      if (ticker) ticker.cancel();
      if (counter) counter.cancel();
      ticker = null;
      counter = null;
      since = null;
      root.hidden = true;
    }

    function sync() {
      const session = sessionOf(opts.sessionId);
      if (!session || Fam.model.shownStateOf(session) !== 'working') { stop(); return; }
      if (session.workingSince) since = session.workingSince;
      else if (since === null) since = session.lastActivity || Fam.clock.now();
      const snap = snapshot(opts.sessionId);
      phase = phaseOf(session, snap);
      agents = agentsText(session);
      live = session.activityLive || {};
      root.hidden = false;
      paint();
      if (!ticker) ticker = ctx.every(TICK_MS, paint);
      if (!counter) counter = ctx.every(Fam.lib.chat.turns.SCREEN_READ_MS, paintCount);
    }

    ctx.subscribe('sessions', sync, { immediate: true });
    ctx.subscribe('transcripts.' + opts.sessionId, sync);
    ctx.subscribe('computers', paint);
    ctx.on('chat:agent:open', (p) => { if (p && p.sessionId === opts.sessionId) openActivity(opts.sessionId, p.agentId); });
    return root;
  }

  // S4: two round ghost buttons stacked at the bottom-right of the transcript. Down shows when the view is more than a
  // screen from the bottom (with the count of unseen entries), up when a previous turn exists above the viewport.
  function scrollButtons(opts) {
    const make = (cls, icon, label, onClick) => h('button', { class: 'chat08-fab ' + cls, type: 'button', title: label, aria: { label }, on: { click: onClick } }, Fam.icon(icon, { size: 18 }));
    const up = make('chat08-fab--up', 'arrow-up', 'Previous message', opts.onUp);
    const down = make('chat08-fab--down', 'arrow-down', 'Jump to latest', opts.onDown);
    const badge = h('span', { class: 'chat08-fab__count', 'aria-hidden': 'true' });
    down.append(badge);
    const el = h('div', { class: 'chat08-fab-anchor', hidden: true }, h('div', { class: 'chat08-fabs' }, up, down));
    return {
      el,
      set(state) {
        up.hidden = !state.up;
        down.hidden = !state.down;
        el.hidden = !state.up && !state.down;
        badge.textContent = state.count > 0 ? String(state.count) : '';
        down.setAttribute('aria-label', state.count > 0 ? 'Jump to latest (' + state.count + ')' : 'Jump to latest');
      },
    };
  }

  // ---- Floating bars (DEC-151) -----------------------------------------------------------------------------------------
  // The transcript scroller runs the full height of the screen; the header stack and the dock float over it. Their overlap is the
  // scroller's padding, so the first line rests below the header and the last above the composer, at any size and keyboard state.
  const FLOAT_EPSILON_PX = 0.05;
  const deviceScale = () => (Fam.device && Fam.device.scale ? Fam.device.scale() : 1);

  function band(scroller) {
    const rect = scroller.getBoundingClientRect();
    const scale = deviceScale();
    return { top: rect.top + (Number(scroller.dataset.insetTop) || 0) * scale, bottom: rect.bottom - (Number(scroller.dataset.insetBottom) || 0) * scale };
  }

  function floatInsets(ctx, o) {
    const { scroller, top, dock } = o;
    const state = { top: 0, bottom: 0, fade: 0 };
    const cssPx = (value) => Math.max(0, Math.ceil(value / deviceScale() - FLOAT_EPSILON_PX));

    function measure() {
      const view = scroller.getBoundingClientRect();
      if (!view.height) return null; // a hidden screen keeps its last values; it measures again when shown
      const bar = top.getBoundingClientRect();
      const tray = dock.getBoundingClientRect();
      return { top: bar.height ? cssPx(bar.bottom - view.top) : 0, bottom: tray.height ? cssPx(view.bottom - tray.top) : 0, fade: bar.height ? parseFloat(getComputedStyle(top).paddingBottom) || 0 : 0 };
    }

    // `settle` is a silent measurement (a screen that was just shown: the caller then places the view itself), so it never moves the scroll.
    function apply(settle) {
      const next = measure();
      if (!next || (next.top === state.top && next.bottom === state.bottom)) return;
      const stick = settle !== true && o.pinned();
      Object.assign(state, next);
      scroller.style.setProperty('--sc15-top-h', next.top + 'px');
      scroller.style.setProperty('--sc15-bottom-h', next.bottom + 'px');
      scroller.dataset.insetTop = String(next.top);
      scroller.dataset.insetBottom = String(next.bottom);
      if (stick) o.toTail();
      o.onChange();
    }

    const observer = new ResizeObserver(() => apply());
    [scroller, top, dock].forEach((node) => observer.observe(node));
    ctx.onDispose(() => observer.disconnect());
    ctx.onLayout(() => apply());
    apply(true);
    return {
      refresh: () => apply(true),
      top: () => state.top,
      topEdge: () => Math.max(0, state.top - state.fade),
      bottom: () => state.bottom,
    };
  }

  const cardNode = (scroller, cardId) => scroller.querySelector('[data-card-id="' + CSS.escape(cardId) + '"]');

  // A card counts as on screen when at least half of it (or half of the viewport, for a tall card) is visible.
  function overlapsViewport(node, scroller) {
    const rect = node.getBoundingClientRect();
    const view = band(scroller);
    const visible = Math.min(rect.bottom, view.bottom) - Math.max(rect.top, view.top);
    return visible >= Math.min(rect.height, view.bottom - view.top) * ON_SCREEN_SHARE;
  }

  function pendingCards(sessionId) {
    const api = cardsApi();
    if (api) return api.pending(sessionId);
    return (Fam.store.get('cards') || []).filter((c) => c.sessionId === sessionId && c.status === 'pending');
  }

  // Review scrolls to the card and focuses its first action button (Deny), as US-135 says; without one it falls back to
  // the card library's own initial focus.
  function review(card, hosts) {
    const api = cardsApi();
    if (!api) return;
    const node = hosts.map((host) => host && cardNode(host, card.id)).find(Boolean);
    if (!node) { api.openDetail(card); return; }
    const first = node.querySelector('.fam-card__actions button:not([disabled])');
    if (!first) { api.focusCard(card.id); return; }
    first.scrollIntoView({ block: 'nearest' });
    first.focus();
  }

  function needsYouBar(ctx, opts) {
    const text = h('p', { class: 'chat08-needs__text' });
    const button = Fam.ui.button({ label: REVIEW_LABEL, variant: 'tonal', onClick: () => review(target, [opts.scroller, opts.docks]) });
    const root = h('div', { class: 'chat08-needs', role: 'group', 'aria-label': 'Needs you', hidden: true }, Fam.icon('shield', { size: 16 }), text, button);
    let target = null;

    function refresh() {
      // From 840 dp the sidebar already shows the ask and the count, and the card is inline: never a third copy.
      const pending = Fam.layout.get().width >= Fam.config.breakpoints.expanded ? [] : pendingCards(opts.sessionId);
      const offscreen = pending.filter((c) => {
        if (opts.docks && cardNode(opts.docks, c.id)) return false;
        const node = cardNode(opts.scroller, c.id);
        return !node || !overlapsViewport(node, opts.scroller);
      });
      target = offscreen[0] || null;
      root.hidden = !target;
      if (!target) return;
      const more = pending.length > 1 ? ' \u00b7 ' + (pending.length - 1) + ' more' : '';
      const api = cardsApi();
      text.textContent = 'Needs you: ' + Fam.text.safe(api ? api.summary(target) : FALLBACK_SUMMARY) + more;
    }

    ctx.subscribe('cards', refresh);
    ctx.listen(opts.scroller, 'scroll', refresh, { passive: true });
    return { el: root, refresh };
  }

  function cardSlot(ctx, opts) {
    const node = opts.renderNode();
    const note = h('p', { class: 'chat08-cardslot__note', hidden: true }, LOWER_HALF_NOTE);
    const slot = h('div', { class: 'chat08-cardslot' }, note);
    let attached = false;
    let offCards = null;
    let offLayout = null;

    function place() {
      if (slot.isConnected) attached = true;
      else if (attached) { offCards(); offLayout(); node.remove(); return; }
      const card = (Fam.store.get('cards') || []).find((c) => c.id === opts.cardId);
      const lower = Boolean(card) && Fam.layout.get().posture === 'tabletop' && LOWER_HALF_KINDS.has(card.kind) && card.status === 'pending';
      const host = lower ? opts.dockHost : slot;
      if (node.parentNode !== host) host.append(node);
      note.hidden = !lower;
    }

    offCards = ctx.subscribe('cards', place);
    offLayout = ctx.onLayout(place);
    return slot;
  }

  function capVisible(ctx, host, max) {
    const shown = (el) => !el.hidden && !el.dataset.chip && el.textContent.trim() !== '';
    const chip = h('button', { type: 'button', class: 'chat08-more', hidden: true, dataset: { chip: 'true' }, 'aria-label': 'Show the next banner' });
    let offset = 0;

    function setChip(count) {
      const text = '+' + count;
      if (chip.textContent !== text) chip.textContent = text;
      if (chip.hidden !== (count === 0)) chip.hidden = count === 0;
    }

    function apply() {
      const live = Array.from(host.children).filter(shown);
      const first = live.length ? offset % live.length : 0;
      Array.from(host.children).forEach((el) => {
        if (el.dataset.chip) return;
        const i = live.indexOf(el);
        const capped = i >= 0 && (i - first + live.length) % live.length >= max;
        if (el.dataset.capped !== String(capped)) el.dataset.capped = String(capped);
      });
      setChip(Math.max(0, live.length - max));
    }

    chip.addEventListener('click', () => { offset += 1; apply(); });
    host.append(chip);
    const observer = new MutationObserver(apply);
    observer.observe(host, { subtree: true, childList: true, characterData: true, attributes: true, attributeFilter: ['hidden'] });
    ctx.onDispose(() => observer.disconnect());
    apply();
  }

  function opening(ctx, opts) {
    const bar = h('div', { class: 'chat08-opening__bar', role: 'progressbar', aria: { label: 'Loading chat' } });
    const text = h('p', { class: 'chat08-opening__text', role: 'status' });
    const slow = h('p', { class: 'chat08-opening__slow', role: 'status' });
    const retry = Fam.ui.button({ label: 'Retry', variant: 'tonal', onClick: () => opts.onRetry() });
    const el = h('div', { class: 'chat08-opening', hidden: true }, bar, text, slow, retry);
    let current = null;
    let timers = [];

    function paint(kind) {
      const failed = kind === 'failed';
      el.hidden = false;
      el.dataset.kind = kind;
      bar.hidden = failed;
      retry.hidden = !failed;
      text.textContent = OPENING_TEXT[kind];
    }

    function set(kind) {
      if (kind === current) return;
      current = kind;
      timers.forEach((timer) => timer.cancel());
      timers = [];
      el.hidden = true;
      slow.textContent = '';
      if (kind === 'failed') paint(kind);
      else if (kind) timers = [ctx.after(OPENING_SHOW_MS, () => paint(kind)), ctx.after(OPENING_SLOW_MS, () => { slow.textContent = OPENING_SLOW_TEXT; })];
    }

    return { el, set };
  }

  Fam.lib.chat.overlays = {
    opening,
    activityRow, scrollButtons, needsYouBar, cardSlot, capVisible, floatInsets, band,
    activitySnapshot: snapshot, openActivity, toolLine, toolIcon, childrenOf, isFailed,
  };
}(window.Fam = window.Fam || {}));
