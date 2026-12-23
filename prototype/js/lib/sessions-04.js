(function (Fam) {
  'use strict';
  /*
   * sessions-04: view model of the Sessions home (SC-09) and its hero (owner b03-inbox). DOM-free, pure functions.
   * Exposes Fam.lib.sessions.inboxView. Call at render time only.
   *
   * viewState = 'content' | 'empty' | 'loading' | 'error' | 'offline' | 'reconnecting' | 'stale' | 'partial'
   *   (the panel's Force state, or derived from the computers' status and feed lag when it is 'auto').
   * Needs-you asks: askFor(session, cards) is the line shown under a waiting row ("Wants to run: npm test");
   *   reviewTargetOf(session, cards) is where its Review button goes (the card, or the chat).
   */
  const sessionsLib = (Fam.lib.sessions = Fam.lib.sessions || {});

  const FORCE_AUTO = 'auto';
  const STATUS_CONNECTED = 'connected';
  const STATUS_RECONNECTING = ['connecting', 'reconnecting'];
  const STALE_DEMO_AGE_MS = 3 * Fam.MS.minute;
  const READ_ONLY_VIEWS = Object.freeze(['offline', 'reconnecting']);

  function isOffline(computers) {
    return computers.length > 0 && computers.every((c) => c.status !== STATUS_CONNECTED);
  }

  // staleSince: the oldest update time (ms) among connected computers whose feed lags (>60 s), else null.
  function resolveViewState({ force, computers, sessionCount, staleSince }) {
    if (force && force !== FORCE_AUTO) return force;
    if (sessionCount === 0) return 'empty';
    if (isOffline(computers)) return computers.some((c) => STATUS_RECONNECTING.includes(c.status)) ? 'reconnecting' : 'offline';
    return staleSince !== null && staleSince !== undefined ? 'stale' : 'content';
  }

  function isReadOnly(viewState) { return READ_ONLY_VIEWS.includes(viewState); }

  // Stamp shown when the panel forces the stale view while the feed is in fact fresh.
  function staleDemoTs(now) { return now - STALE_DEMO_AGE_MS; }

  // Time of the last successful refresh: the feed stamp, else the newest computer stamp, else now.
  function feedTimestamp({ feedUpdatedAt, computers, now }) {
    if (Number.isFinite(feedUpdatedAt)) return feedUpdatedAt;
    const stamps = computers.map((c) => c.lastUpdated).filter(Number.isFinite);
    return stamps.length ? Math.max(...stamps) : now;
  }

  // {text, stale}. "Updated 13:58"; in the stale view "Updated 3 min ago".
  function feedStamp({ viewState, ts, now }) {
    if (viewState === 'stale') return { text: 'Updated ' + Fam.format.age(ts), stale: true };
    return { text: 'Updated ' + Fam.format.time(ts), stale: false };
  }

  // ---- Pending asks and the main-area hero (R1) -----------------------------------------------------------------
  const HERO_MAX_CARDS = 3;
  const ASK_MAX_CHARS = 90;
  const TOOL_VERB = Object.freeze({ Bash: 'run', Edit: 'edit', Write: 'edit', MultiEdit: 'edit' });
  const REVIEW_SCREEN = Object.freeze({ permission: 'SC-24', plan: 'SC-27', needsTerminal: 'SC-16', question: 'SC-15', confirm: 'SC-15' });
  const WAIT_FALLBACK = Object.freeze({
    permission: 'Waiting for your permission', question: 'Asking you a question', plan: 'Plan ready for your review',
    terminal: 'Needs the terminal',
  });

  const oneLine = (text) => Fam.text.truncate(Fam.text.safe(text).replace(/\s+/g, ' ').trim(), ASK_MAX_CHARS);

  // {lead, code}: `code` is the command or path to show in monospace, '' when the ask is plain words.
  function askParts(card, session) {
    if (!card) return { lead: WAIT_FALLBACK[session.waitingFor] || 'Needs you', code: '' };
    if (card.kind === 'permission') return { lead: 'Wants to ' + (TOOL_VERB[card.tool] || 'use') + ': ', code: oneLine(card.input || card.tool) };
    if (card.kind === 'question') return { lead: oneLine(card.question), code: '' };
    if (card.kind === 'plan') return { lead: 'Plan ready: ' + oneLine(card.title), code: '' };
    return { lead: oneLine(card.title), code: '' };
  }

  function askText(card, session) {
    const parts = askParts(card, session);
    return parts.lead + parts.code;
  }

  // The oldest pending card of the session, or null. O(cards).
  function pendingCardOf(session, cards) {
    const mine = cards.filter((c) => c.sessionId === session.id && c.status === 'pending');
    return mine.length ? mine.reduce((a, b) => (a.arrivedAt <= b.arrivedAt ? a : b)) : null;
  }

  function askFor(session, cards) { return askText(pendingCardOf(session, cards), session); }

  // {screen, params}: the card's own screen (permission, plan), else the terminal or the chat.
  function reviewTargetOf(session, cards) {
    const card = pendingCardOf(session, cards);
    const screen = card ? REVIEW_SCREEN[card.kind] : 'SC-15';
    const params = card && (screen === 'SC-24' || screen === 'SC-27') ? { sessionId: session.id, cardId: card.id } : { sessionId: session.id };
    return { screen, params };
  }

  // The first HERO_MAX_CARDS Needs-you sessions (already ordered, oldest wait first) with their ask and Review target.
  // -> {cards:[{session, ask, parts, review}], more: number}
  function heroCards(needsSessions, cards) {
    const shown = needsSessions.slice(0, HERO_MAX_CARDS).map((session) => (
      { session, ask: askFor(session, cards), parts: askParts(pendingCardOf(session, cards), session), review: reviewTargetOf(session, cards) }));
    return { cards: shown, more: Math.max(0, needsSessions.length - shown.length) };
  }

  // "Alerts are off" banner (US-056.2): shown while notifications are refused, hidden for 7 days after a dismissal.
  const ALERTS_HIDDEN_AFTER_DISMISS_MS = 7 * Fam.MS.day;

  function alertsBannerVisible({ allowed, dismissedAt, now }) {
    if (allowed !== false) return false;
    return !Number.isFinite(dismissedAt) || now - dismissedAt >= ALERTS_HIDDEN_AFTER_DISMISS_MS;
  }

  // "4 need you · 3 working": the one-line summary of the compact hero (tabletop upper half).
  function summaryLine({ needsYou, working }) {
    const parts = [];
    if (needsYou) parts.push(needsYou === 1 ? '1 needs you' : needsYou + ' need you');
    if (working) parts.push(working + ' working');
    return parts.length ? parts.join(' · ') : 'Nothing needs you';
  }

  Object.assign(sessionsLib, {
    inboxView: Object.freeze({
      resolveViewState, isReadOnly, staleDemoTs, feedTimestamp, feedStamp, askText, pendingCardOf, askFor, reviewTargetOf,
      heroCards, askParts, summaryLine, alertsBannerVisible, ALERTS_HIDDEN_AFTER_DISMISS_MS, HERO_MAX_CARDS,
    }),
  });
}(window.Fam = window.Fam || {}));
