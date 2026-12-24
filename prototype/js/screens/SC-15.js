/*
 * SC-15 Session: Chat (owner b09-chat-screen). The integration screen: session app bar with Terminal and Files toggles (chat-05),
 * transcript (chat-01), banners (chat-04, system-03), activity row, scroll buttons, "Needs you" bar (chat-08), cards
 * (chat-03) and composer (chat-02). Also registers script IS-01 (a streaming reply with tool calls and a diff).
 * All state lives in the store; every subscription, listener and timer is registered through ctx.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const chat = () => Fam.lib.chat;

  const SCREEN = 'SC-15';
  const TAIL_SLACK_PX = 24;
  const SAVE_STEP_PX = 64;
  const PAGE_FRACTION = 0.9;
  const FILE_SCREEN = 'SC-31';
  const IMAGE_SCREEN = 'SC-69';
  const HOW_TO_SHEET = 'SC-18';
  const IS01_SESSION = 's01';
  const IS01_SENT_AT_MS = 400;
  const MAX_BANNERS = 1;
  const CONTINUE_LABEL = 'Continue here';
  const CONTINUE_PROMPT = 'Familiar: this session was stopped so it could continue here while it was working. Continue where you left off.';
  const JUMP_HIGHLIGHT_MS = 1500;
  const TAP_TOP_SLACK_PX = 2;
  const RUN_TICK_MS = 1000;
  const MAX_EARLIER_PAGES = 50;
  const JUMP_FLAG = 'ui.chatJump';
  const IS27_SESSION = 's05';
  const IS27_TEXT = 'Add the badge table for every package in the repository.';
  const IS28_PROJECT = 'p-atlas-web';
  const IS29_SESSION = 's02';
  const IS29_CARD = 'k-perm-1';
  const IS30_SESSION = 's17';
  const IS17_SESSION = 's10';
  const IS17_ENTRY = 'is17-user';
  const IS17_TEXT = 'Continue with the empty state copy.';
  const IS01_BUBBLE = 'Retry with a fixed wait';
  const TEXT_FIELD = /^(INPUT|TEXTAREA|SELECT)$/;

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const cardOf = (id) => (Fam.store.get('cards') || []).find((c) => c.id === id);
  const uiPath = (key, id) => 'ui.' + SCREEN + '.' + key + '.' + id;
  const titleOfSession = (s) => Fam.text.safe(s.name || s.title);
  const toast = (text) => Fam.ui.toast({ text });

  // ---- Transcript states -----------------------------------------------------------------------------------------

  function stateView(ctx, kind, sessionId) {
    const openTerminal = () => chat().openTab(sessionId, 'terminal');
    if (kind === 'error') {
      const report = Fam.lib.system.problemReport;
      report.record('transcript.failed');
      const view = Fam.ui.emptyState({
        icon: 'error', title: 'Could not read this session\u2019s transcript',
        text: 'The computer did not return the transcript. Try again, or use the Terminal.',
        actions: [
          { label: 'Retry', variant: 'filled', onClick: () => Fam.store.set('ui.forceState', 'auto') },
          { label: 'Open Terminal', onClick: openTerminal },
        ],
      });
      if (report.enabled()) view.append(report.entryButton('transcript.failed'));
      return view;
    }
    return Fam.ui.emptyState({ icon: 'comment', title: 'No messages yet', text: 'Send the first message below.' });
  }

  function stateKindOf(entries) {
    const forced = Fam.store.get('ui.forceState');
    if (forced === 'loading' || forced === 'error' || forced === 'empty') return forced;
    return entries.length ? null : 'empty';
  }

  // ---- Transcript, tail tracking and the scroll buttons ---------------------------------------------------------------

  function transcriptHandlers(ctx, sessionId, parts) {
    const fileParams = (e) => ({ ownerId: sessionId, pathB64: Fam.b64.encode(e.path), line: e.line === undefined ? undefined : String(e.line) });
    const showFile = (e) => Fam.router.setSupport(FILE_SCREEN, fileParams(e));
    return {
      // The file is checked again at the tap (B3): a file gone since the reply was drawn says so instead of opening.
      openFile: (e) => Fam.lib.system.replyLinks.open(sessionId, e, showFile),
      openImage: (entry) => Fam.router.setSupport(IMAGE_SCREEN, fileParams(entry)),
      openChatImage: (o) => Fam.router.setSupport(IMAGE_SCREEN, { chat: o.sessionId + ':' + o.entryId + ':' + o.n }),
      openSession: (id) => Fam.router.go(Fam.router.link(SCREEN, { sessionId: id })),
      retry: (entry) => chat().turns.resend(sessionId, entry.id),
      cancelSend: (entry) => { if (chat().turns.cancelSend(sessionId, entry.id)) ctx.announce('Sending cancelled. The message is kept; use Retry.', 'polite'); },
      messageMenu: (entry, anchor) => openMessageMenu(sessionId, entry, anchor, parts),
      compactNow: () => {
        const turns = chat().turns;
        const result = turns.requestCompact(sessionId);
        if (!result.ok || result.queued) toast(result.ok ? turns.compactLaterText(sessionId) : result.reason);
      },
      renderCard: (entry) => {
        const card = cardOf(entry.cardId);
        if (!card || !chat().cards) return null;
        return chat().overlays.cardSlot(ctx, {
          cardId: card.id, dockHost: parts.cardDock, renderNode: () => chat().cards.render(card, ctx, { variant: 'inline' }),
        });
      },
    };
  }

  // The menu anchors to the whole bubble, so it opens below it (or above when there is no room) and never covers its text.
  function openMessageMenu(sessionId, entry, anchor, parts) {
    const bubble = anchor.closest && anchor.closest('.fam-tx-item') ? anchor.closest('.fam-tx-item').querySelector('.fam-tx-bubble') : null;
    chat().messageMenu.open({ sessionId, entry, anchor: bubble || anchor, composer: () => parts.composer, readOnly: () => parts.watcher.kind() });
  }

  function mountTranscript(ctx, sessionId, parts) {
    const scroller = ctx.body;
    const view = chat().createTranscript({
      sessionId, scroller, handlers: transcriptHandlers(ctx, sessionId, parts),
      state: chat().storeExpandState(Fam.store, uiPath('expanded', sessionId)),
    });
    // G6: each tap steps up to the start of the previous turn (the user message above the viewport).
    const userItemsAbove = (slack) => {
      const top = chat().overlays.band(scroller).top + slack;
      return Array.from(view.el.querySelectorAll('[data-type="user"]')).filter((li) => li.getBoundingClientRect().top < top);
    };
    // A previous turn exists when a user message lies above the start of the turn in view (that start included).
    const previousTurnExists = () => userItemsAbove(TAP_TOP_SLACK_PX).length > 1 || hasEarlier();

    const hasEarlier = () => Boolean(view.el.querySelector('.fam-tx-earlier:not([hidden])'));

    const saved = Fam.store.get(uiPath('scroll', sessionId)) || { following: true, top: 0 };
    let following = saved.following;
    let holding = false; // H-09: a row was just opened or closed; the tail does not pull the view away while it is held
    let lastKey = null;
    let seen = 0;
    let count = 0;
    let lastSavedTop = saved.top;

    const atTail = () => scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight <= TAIL_SLACK_PX;
    const save = () => Fam.store.set(uiPath('scroll', sessionId), { following, top: scroller.scrollTop });

    // S4: the down button shows beyond one screen from the bottom, the up button while a previous turn exists; both hide
    // while the composer has focus at compact height (the keyboard is open).
    function updateButtons() {
      const distance = scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight;
      const keyboard = Fam.layout.get().heightClass === 'compact' && ctx.dock.contains(document.activeElement);
      parts.scrollButtons.set({
        down: distance > scroller.clientHeight && !keyboard, count: following ? 0 : count - seen,
        up: !keyboard && previousTurnExists(),
      });
    }

    function toTail() {
      scroller.scrollTop = scroller.scrollHeight;
      following = true;
      seen = count;
      updateButtons();
    }

    function onScroll() {
      const wasFollowing = following;
      following = atTail();
      if (following) seen = count;
      updateButtons();
      if (following !== wasFollowing || Math.abs(scroller.scrollTop - lastSavedTop) >= SAVE_STEP_PX) {
        lastSavedTop = scroller.scrollTop;
        save();
      }
    }

    function restore() {
      if (following) toTail(); else scroller.scrollTop = saved.top;
    }

    // DEC-151: the header stack and the dock float over this scroller; their overlap is its padding (kept to the frame of any resize).
    let sticky = null;
    const insets = chat().overlays.floatInsets(ctx, {
      scroller, top: parts.top, dock: ctx.dock, pinned: () => following && !holding && ctx.isVisible(), toTail,
      onChange: () => { updateButtons(); parts.needs.refresh(); if (sticky) sticky.refresh(); },
    });

    // Loading and starting have their own quiet state (no skeleton, no empty-chat words while they last).
    const opening = chat().overlays.opening(ctx, { onRetry: () => chat().turns.start(sessionId) });
    const starting = () => { const s = sessionOf(sessionId) || {}; return Boolean(s.starting || s.startFailed); };
    function syncOpening() {
      const s = sessionOf(sessionId) || {};
      const loading = stateKindOf(Fam.store.get('transcripts.' + sessionId) || []) === 'loading' ? 'loading' : null;
      opening.set(s.startFailed ? 'failed' : (s.starting ? 'starting' : loading));
    }

    const shown = (list) => (chat().cards ? chat().cards.shownEntries(list) : list);

    // A card that is over leaves the chat for the Approvals popup, and its call stands in its place. The focus it held goes to the message box.
    const closedNow = () => (chat().cards ? chat().cards.closed(sessionId) : []);
    let closedIds = closedNow().map((card) => card.id);
    function onCards() {
      const closed = closedNow();
      const ids = closed.map((card) => card.id);
      if (ids.join() === closedIds.join()) return;
      const known = new Set(closedIds);
      closedIds = ids;
      const held = document.activeElement && document.activeElement.closest('[data-card-id]');
      onEntries(Fam.store.get('transcripts.' + sessionId));
      if (!ctx.isVisible()) return;
      closed.filter((card) => !known.has(card.id)).forEach((card) => ctx.announce(chat().cards.outcomeText(card), 'polite'));
      if (held && !held.isConnected) chat().cards.focusMessageBox(sessionId);
    }

    function onEntries(entries) {
      const list = shown(entries || []);
      const kind = stateKindOf(list);
      Fam.clear(parts.state);
      syncOpening();
      if (kind && kind !== 'loading' && !starting()) parts.state.append(stateView(ctx, kind, sessionId));
      count = list.length;
      view.el.hidden = Boolean(kind);
      view.sync(kind ? [] : list);
      if (sticky) sticky.refresh();
      const arrived = noteLastItem();
      if (following && !holding && ctx.isVisible()) {
        if (arrived && startsTallBlock(arrived)) { following = false; seen = count; updateButtons(); } else toTail();
      } else updateButtons();
      parts.needs.refresh();
    }

    // H-09: the last item of the list, when it is new since the previous sync (null otherwise).
    function noteLastItem() {
      const items = view.el.querySelectorAll(':scope > .fam-tx-item');
      const li = items[items.length - 1];
      const key = li ? li.dataset.key : null;
      const fresh = lastKey !== null && key !== null && key !== lastKey;
      lastKey = key;
      return fresh ? li : null;
    }

    // H-09: a finished block taller than the visible band is read from its first line: the view stops at its top instead of jumping to its end.
    function startsTallBlock(li) {
      if (li.dataset.type === 'user') return false;
      const band = chat().overlays.band(scroller);
      const rect = li.getBoundingClientRect();
      if (rect.height <= band.bottom - band.top) return false;
      scroller.scrollTop += (rect.top - band.top) / Fam.device.scale();
      return true;
    }

    // H-09: Send snaps to the end at once (so also under reduced motion) and follows the tail again.
    function snapToEnd() { toTail(); }

    // A hit of Chat history or of message search (US-104.4): draw it if it is further up, scroll to it, tint it briefly, give it the
    // focus and stop following the tail.
    let pendingJump = null;

    function applyJump() {
      if (!pendingJump || !ctx.isVisible()) return;
      const key = view.keyOfEntry(pendingJump);
      pendingJump = null;
      if (!key || !view.scrollToKey(key)) return;
      following = false;
      seen = count;
      save();
      const item = view.itemEl(key);
      item.classList.add('sc15-hit');
      item.tabIndex = -1;
      item.focus({ preventScroll: true });
      ctx.announce('Showing the message.', 'polite');
      ctx.after(JUMP_HIGHLIGHT_MS, () => item.classList.remove('sc15-hit'));
    }

    function onJumpFlag(flag) {
      if (!flag || flag.sessionId !== sessionId) return;
      pendingJump = flag.entryId;
      Fam.store.set(JUMP_FLAG, null);
      applyJump();
    }

    // A running tool line shows its elapsed time; refresh it each simulated second while the session works.
    let runTick = null;
    let live = false;
    function syncRunTick() {
      const session = sessionOf(sessionId);
      const working = Boolean(session) && Fam.model.shownStateOf(session) === 'working';
      if (view.setLive && working !== live) { live = working; view.setLive(working); }
      if (working && !runTick) runTick = ctx.every(RUN_TICK_MS, () => view.refreshRunning && view.refreshRunning());
      else if (!working && runTick) { runTick.cancel(); runTick = null; }
    }
    ctx.subscribe('sessions', syncRunTick, { immediate: true });
    ctx.subscribe('sessions', syncOpening);
    parts.state.before(opening.el);

    ctx.on('chat:compaction:start', (e) => { if (e.sessionId === sessionId) toTail(); });
    ctx.listen(scroller, 'scroll', onScroll, { passive: true });
    ctx.listen(ctx.dock, 'focusin', updateButtons);
    ctx.listen(ctx.dock, 'focusout', updateButtons);
    ctx.onVisibility((visible) => { if (visible) { insets.refresh(); restore(); applyJump(); parts.needs.refresh(); if (sticky) sticky.refresh(); } });
    ctx.onLayout(() => { if (following && ctx.isVisible()) toTail(); else updateButtons(); parts.needs.refresh(); if (sticky) sticky.refresh(); });
    ctx.subscribe('transcripts.' + sessionId, onEntries, { immediate: true });
    ctx.subscribe('cards', onCards);
    ctx.subscribe('ui.forceState', () => onEntries(Fam.store.get('transcripts.' + sessionId)));
    ctx.subscribe(JUMP_FLAG, onJumpFlag, { immediate: true });
    ctx.onDispose(() => view.destroy());
    parts.list.append(view.el);
    // Feature 3 (owner feedback 2026-12-22): the prompt of the turn in view stays pinned at the top of this scroller (chat-19).
    sticky = chat().stickyTurn.mount(ctx, {
      sessionId, scroller, list: view.el, inset: insets.topEdge, jumpInset: insets.top, observe: parts.top,
      onPinned: (pinned) => { scroller.closest('.fam-screen').dataset.pinned = String(pinned); },
      behavior: () => (Fam.layout.get().reducedMotion ? 'auto' : 'smooth'),
    });
    ctx.body.prepend(sticky.el);
    sticky.refresh();
    chat().quote.mount(ctx, { root: scroller.closest('.fam-screen'), scope: view.el, onQuote: (text) => parts.composer && parts.composer.insertQuote(text),
      onAsk: (text) => Fam.ui.open('SC-99', { sessionId, quote: text }) });
    chat().messageMenu.bindLongPress(ctx, view.el, (entryId, bubble) => {
      const entry = (Fam.store.get('transcripts.' + sessionId) || []).find((e) => e.id === entryId);
      if (entry) openMessageMenu(sessionId, entry, bubble, parts);
    });
    function announceTurn(item) {
      const users = (Fam.store.get('transcripts.' + sessionId) || []).filter((e) => e.type === 'user' && !Fam.lib.system.shellMode.isRecord(e));
      const index = users.findIndex((e) => e.id === item.dataset.key);
      if (index >= 0) ctx.announce('Turn ' + (index + 1) + ' of ' + users.length, 'polite');
    }

    function stepUp() {
      let above = userItemsAbove(-TAP_TOP_SLACK_PX);
      for (let page = 0; !above.length && page < MAX_EARLIER_PAGES && hasEarlier(); page += 1) {
        view.loadEarlier();
        above = userItemsAbove(-TAP_TOP_SLACK_PX);
      }
      const behavior = Fam.layout.get().reducedMotion ? 'auto' : 'smooth';
      const target = above[above.length - 1];
      const delta = target ? target.getBoundingClientRect().top - chat().overlays.band(scroller).top : -scroller.scrollTop;
      scroller.scrollBy({ top: delta, behavior });
      if (target) announceTurn(target);
      return true;
    }

    if (ctx.onTapTop) ctx.onTapTop(stepUp);
    // A page is the visible band, not the scroller: the part under the bars is not read.
    const page = () => (scroller.clientHeight - insets.top() - insets.bottom()) * PAGE_FRACTION;
    Fam.lib.sessions.scrollHold.mount(ctx, { scroller, root: view.el, onChange: (on) => { holding = on; if (!on) { following = atTail(); updateButtons(); } } });
    const followTail = () => { if (following && ctx.isVisible()) toTail(); };
    return { toTail, snapToEnd, followTail, stepUp, scrollBy: (dir) => scroller.scrollBy({ top: dir * page() }) };
  }

  // ---- Banners ---------------------------------------------------------------------------------------------------

  // O2: one banner line at most (the most important); the rest collapse into a "+N" chip. Version drift is an app bar
  // icon (chat-05) and read-only is the composer line, so neither is a banner.
  function mountBanners(ctx, session, watcher, host) {
    const system = Fam.lib.system;
    if (system && system.connectionBanner) host.append(system.connectionBanner(ctx, { computerId: session.computerId }));
    host.append(chat().readOnly.banner(ctx, watcher));
    host.append(chat().readOnly.resumedBanner(ctx, { sessionId: session.id }));
    chat().overlays.capVisible(ctx, host, MAX_BANNERS);
  }

  // ---- Composer --------------------------------------------------------------------------------------------------

  function writableOf(computerId) {
    const info = Fam.lib.system && Fam.lib.system.connectionInfo;
    return info ? info(computerId).writable : true;
  }

  function mountComposer(ctx, session, watcher, host, scroll) {
    const sessionId = session.id;
    const composer = chat().composer.mount(ctx, host, {
      sessionId,
      queueHost: scroll.queueHost,
      onQueued: () => scroll.snapToEnd(),
      onQueueResized: () => scroll.followTail(),
      placeholder: 'Message ' + Fam.text.safe(Fam.path.basename(session.cwd || 'session')) + '\u2026',
      onSend: (text, meta) => {
        if (!meta.fromQueue || meta.now) scroll.snapToEnd(); // H-09: a send from this phone shows the end; a held message that flushes later does not move the view
        return chat().turns.dispatch(sessionId, text, meta);
      },
      onInterrupt: () => chat().turns.interrupt(sessionId),
    });
    function applyMode() {
      const kind = watcher.kind();
      if (kind) {
        composer.setReadOnlyReason(chat().readOnly.reasonFor(kind, sessionOf(sessionId)), {
          label: CONTINUE_LABEL, onClick: () => chat().readOnly.continueHere(sessionId, () => Fam.ui.open(HOW_TO_SHEET, { sessionId })),
        });
        composer.setMode('readonly');
      } else {
        composer.setMode(writableOf(session.computerId) ? 'normal' : 'offline');
      }
    }
    watcher.onChange((kind, prev) => {
      applyMode();
      if (!kind && prev) prefillContinue();
    });

    // P-136: continuing a session that had to be stopped while it was working pre-fills (never sends) a prompt.
    function prefillContinue() {
      const session = sessionOf(sessionId);
      if (!session || !session.stoppedWhileWorking) return;
      Fam.store.patchById('sessions', sessionId, { stoppedWhileWorking: false });
      if (!Fam.store.get('ui.drafts.' + sessionId)) composer.insertText(CONTINUE_PROMPT);
    }
    ctx.subscribe('computers', applyMode, { immediate: true });
    return composer;
  }

  // ---- Keyboard --------------------------------------------------------------------------------------------------

  function bindKeys(ctx, sessionId, scroll) {
    ctx.listen(document, 'keydown', (e) => {
      if (!ctx.isVisible() || e.defaultPrevented) return;
      if (e.ctrlKey && e.key === '.') { e.preventDefault(); chat().turns.interrupt(sessionId); return; }
      const paging = e.key === 'PageUp' || e.key === 'PageDown';
      if (paging && !TEXT_FIELD.test(e.target.tagName)) { e.preventDefault(); scroll.scrollBy(e.key === 'PageUp' ? -1 : 1); }
    });
  }

  // P4: tabletop keeps the composer at the top of the lower half and fills the rest (the half's single scroller, class
  // fam-dock__fill of the shell) with the live activity panel. Created and removed on posture changes.
  function dockActivityInTabletop(ctx, sessionId) {
    let host = null;
    let panel = null;
    ctx.onLayout((layout) => {
      const wanted = layout.posture === 'tabletop';
      if (wanted && !panel) {
        host = h('div', { class: 'fam-dock__fill sc15-activity' });
        ctx.dock.append(host);
        panel = chat().activity.mount(ctx, host, { sessionId, embedded: true });
      } else if (!wanted && panel) {
        panel.destroy();
        host.remove();
        panel = null;
        host = null;
      }
    });
  }

  // ---- The CLI's own prompts -------------------------------------------------------------------------------------

  // A session the CLI reports as waiting on a dialog shows a card for it (system-11), never "Working". Observing sends nothing.
  function watchPrompts(ctx, sessionId) {
    let queued = false;
    const observe = () => {
      if (queued) return;
      queued = true;
      queueMicrotask(() => { queued = false; if (sessionOf(sessionId)) Fam.lib.system.confirmations.observe(sessionId); });
    };
    ['sessions', 'computers', Fam.lib.system.confirmations.screenPath(sessionId)].forEach((path) => ctx.subscribe(path, observe));
    observe();
  }

  // ---- Deleted session -------------------------------------------------------------------------------------------

  // Deleted or dismissed from anywhere (familiar-vscode F-150): its pane, sheets and viewers close; a restore opens the chat again.
  function closeViewsOf(sessionId) {
    Fam.ui.closeForSession(sessionId);
    const support = Fam.router.current().stack.find((e) => e.slot === 'support');
    if (support && Fam.ui.namesSession(support.params, sessionId)) Fam.router.closeSupport();
  }

  function followSession(ctx, sessionId) {
    let gone = false;
    ctx.subscribe('sessions', () => {
      const session = sessionOf(sessionId);
      if (!session && !gone) { gone = true; showDeleted(ctx); closeViewsOf(sessionId); }
      else if (session && gone) {
        gone = false;
        const top = Fam.router.current().top;
        if (top && top.screen === SCREEN && top.params.sessionId === sessionId) Fam.router.replace(SCREEN, { sessionId });
      }
    });
  }

  // Opened on a session that does not exist (an old link, a deleted one): a restore draws the chat.
  function followDeleted(ctx, sessionId) {
    ctx.subscribe('sessions', () => {
      const top = Fam.router.current().top;
      if (sessionOf(sessionId) && top && top.screen === SCREEN && top.params.sessionId === sessionId) Fam.router.replace(SCREEN, { sessionId });
    });
  }

  function showDeleted(ctx) {
    Fam.clear(ctx.body);
    Fam.clear(ctx.dock);
    ctx.body.append(Fam.ui.emptyState({
      icon: 'trash', title: 'This session no longer exists', text: 'It was deleted on the computer or from this phone.',
      actions: [{ label: 'Go to Inbox', variant: 'filled', onClick: () => Fam.router.switchDest('inbox') }],
    }));
  }

  // ---- Screen ----------------------------------------------------------------------------------------------------

  function render(ctx, el) {
    const sessionId = ctx.params.sessionId;
    const session = sessionOf(sessionId);
    if (!session) { showDeleted(ctx); followDeleted(ctx, sessionId); return; }

    chat().sessionHeader(ctx, { sessionId });

    const watcher = chat().readOnly.watch(ctx, sessionId);
    const parts = {
      banners: h('div', { class: 'sc15-banners' }),
      top: h('div', { class: 'sc15-top' }),
      state: h('div', { class: 'sc15-state' }),
      list: h('div', { class: 'sc15-list' }),
      queue: h('div', { class: 'sc15-queue' }),
      cardDock: h('div', { class: 'sc15-card-dock' }),
    };
    parts.activity = chat().overlays.activityRow(ctx, { sessionId });
    parts.scrollButtons = chat().overlays.scrollButtons({ onDown: () => scroll.toTail(), onUp: () => scroll.stepUp() });
    parts.needs = chat().overlays.needsYouBar(ctx, { sessionId, scroller: ctx.body, docks: parts.cardDock });
    const composerHost = h('div', { class: 'sc15-composer' });

    // DEC-151: the app bar, the sub-bar and the banner line form one floating header stack over the full-height transcript.
    parts.top.append(ctx.appbar, ctx.subbar, parts.banners);
    el.prepend(parts.top);
    ctx.body.append(parts.state, parts.list, parts.activity, parts.queue, parts.scrollButtons.el);
    ctx.dock.append(parts.cardDock, parts.needs.el, composerHost);
    mountBanners(ctx, session, watcher, parts.banners);
    const scroll = mountTranscript(ctx, sessionId, parts);
    parts.watcher = watcher;
    const composer = mountComposer(ctx, session, watcher, composerHost, Object.assign({ queueHost: parts.queue }, scroll));
    parts.composer = composer;
    scroll.followTail();
    // A compaction held from a popover or an error row joins the end of the chat too; the composer has drawn it by now.
    ctx.subscribe('ui.queue.' + sessionId, () => scroll.followTail());
    bindKeys(ctx, sessionId, scroll);
    dockActivityInTabletop(ctx, sessionId);
    watchPrompts(ctx, sessionId);

    ctx.focusFirst = () => composer.focus();
    followSession(ctx, sessionId);
  }

  Fam.registerScreen(SCREEN, {
    title: (params) => {
      const session = sessionOf(params.sessionId);
      return session ? titleOfSession(session) : 'Session';
    },
    module: 'chat', kind: 'pane', slot: 'detail', dest: 'inbox', parent: 'SC-09',
    render,
  });

  // ---- IS-01: a streaming reply with tool calls and a diff (SPEC E) -----------------------------------------------

  Fam.scripts.register('IS-01', {
    title: 'Session streams a reply with tool calls and a diff',
    description: 'Fix flaky login test: user bubble, Read, Edit with diff, Bash, then a Markdown reply; ends done.',
    run(api) {
      const turns = Fam.lib.chat.turns;
      const scenario = turns.scenarios[IS01_SESSION];
      scenario.reset(IS01_SESSION);
      const bubble = turns.append(IS01_SESSION, { id: 'is01-user', type: 'user', text: IS01_BUBBLE, send: 'sending' });
      api.at(IS01_SENT_AT_MS, () => api.store.patchById('transcripts.' + IS01_SESSION, bubble, { send: 'sent' }));
      turns.run(IS01_SESSION, scenario.steps(), { schedule: (ms, fn) => api.at(IS01_SENT_AT_MS + ms, fn) });
    },
  });

  // ---- IS-27: the conversation no longer fits (familiar-vscode F-084, F-086) ------------------------------------------

  Fam.scripts.register('IS-27', {
    title: 'A message is too long for the context',
    description: 'README badges (s05): the reply is "Prompt is too long"; the row offers Compact now.',
    run(api) {
      api.store.update('transcripts.' + IS27_SESSION, (list) => (list || []).filter((e) => !String(e.id).startsWith('is27-')));
      const turns = Fam.lib.chat.turns;
      turns.append(IS27_SESSION, { id: 'is27-user', type: 'user', text: IS27_TEXT, send: 'sent' });
      turns.append(IS27_SESSION, { id: 'is27-error', type: 'error', text: 'Prompt is too long.' });
    },
  });

  // ---- IS-28: a new session that does not start (familiar-vscode F-107) ------------------------------------------------

  Fam.scripts.register('IS-28', {
    title: 'The next new session fails to start',
    description: 'Start a session in atlas-web: after the starting line it says "Could not start the session." with Retry; nothing typed is lost.',
    run(api) {
      api.store.set('ui.startWillFail', true);
      Fam.router.go(Fam.router.link('SC-14', { projectId: IS28_PROJECT }));
    },
  });

  // ---- IS-29: a tool call waits for permission (familiar-vscode F-128) ---------------------------------------------------

  Fam.scripts.register('IS-29', {
    title: 'A tool call waits for permission',
    description: 'Add rate limiter (s02): the call of the open card is a row of its own, "Waiting for permission"; it runs once the card is allowed.',
    run(api) {
      const path = 'transcripts.' + IS29_SESSION;
      const card = (api.store.get('cards') || []).find((c) => c.id === IS29_CARD);
      const call = { id: 'is29-call', type: 'tool', ts: Fam.clock.now(), tool: card.tool, input: { command: card.input, description: card.description }, status: 'running', cardId: card.id };
      api.store.update(path, (list) => {
        const rest = (list || []).filter((e) => e.id !== call.id);
        const at = rest.findIndex((e) => e.type === 'card' && e.cardId === card.id);
        return rest.slice(0, at).concat([call], rest.slice(at));
      });
    },
  });

  // ---- IS-30: the CLI copies a session instead of continuing it (familiar-vscode 16c949ab) ------------------------------

  Fam.scripts.register('IS-30', {
    title: 'The CLI copies a session instead of continuing it',
    description: 'Old spike: GraphQL (s17) has a background job and no process. A message to it starts an empty copy: the copy is removed, nothing is sent and the chat says why; a second try starts nothing.',
    run(api) {
      api.store.set('ui.host.copyOnResume', IS30_SESSION);
      Fam.router.go(Fam.router.link(SCREEN, { sessionId: IS30_SESSION }));
    },
  });

  // ---- IS-17: the session was resumed on the computer (US-051); shows the dismissible "Resumed on" banner --------------

  Fam.scripts.register('IS-17', {
    title: 'Session resumed on the computer',
    description: 'Sketch onboarding copy (s10) is continued at the computer: banner "Resumed on Studio desktop" and a message tagged from computer.',
    run(api) {
      api.store.update('transcripts.' + IS17_SESSION, (list) => (list || []).filter((e) => e.id !== IS17_ENTRY));
      api.store.set('ui.SC-15.dismissedResumed.' + IS17_SESSION, false);
      api.store.patchById('sessions', IS17_SESSION, { resumedOnComputer: true });
      Fam.lib.chat.turns.append(IS17_SESSION, { id: IS17_ENTRY, type: 'user', text: IS17_TEXT, fromComputer: true, send: 'sent' });
    },
  });
}(window.Fam = window.Fam || {}));

