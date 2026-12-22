(function (Fam) {
  'use strict';
  // SC-44 Needs you (notification N-01) and script IS-02 (approval arrives while the owner is elsewhere).
  const SURFACE = 'SC-44';
  const COMMAND_PREVIEW_CHARS = 28; // 27 characters + the ellipsis, as in SPEC SC-44
  const PUBLIC_TITLE = 'A session needs you';
  const NON_COMMAND_TEXT = {
    question: 'Asks you a question',
    plan: 'Plan ready for your review',
    needsTerminal: 'Needs the Terminal',
  };
  const FALLBACK_TEXT = 'Needs your attention';

  const shade = () => Fam.lib.system.shade;
  const cards = () => Fam.lib.chat.cards;
  const keyOf = (cardId) => 'card:' + cardId;
  const STATUS_PENDING = 'pending';
  const STATUS_QUEUED = 'queued'; // seeded, not delivered yet
  const isPending = (card) => Boolean(card) && card.status === STATUS_PENDING;
  const wasAnswered = (card) => Boolean(card) && card.status !== STATUS_PENDING && card.status !== STATUS_QUEUED;

  function bodyText(card) {
    if (card.kind !== 'permission') return NON_COMMAND_TEXT[card.kind] || FALLBACK_TEXT;
    const verb = card.tool === 'Bash' ? 'run' : 'use ' + Fam.text.safe(card.tool) + ' on';
    return 'Wants to ' + verb + ': ' + shade().ellipsize(cards().firstLine(card.input), COMMAND_PREVIEW_CHARS);
  }

  function actionsFor(card, openAction) {
    if (card.kind !== 'permission') return [openAction];
    // US-054.3, US-054.4: Deny is signed with the deny key and needs no unlock. There is never an Allow action.
    const deny = { id: 'deny', label: 'Deny', onAction: () => cards().answerDeny(card.id, { via: 'notification' }) };
    return [deny, openAction];
  }

  function build(payload) {
    const card = shade().resolveCard(payload.cardId);
    const session = card && shade().resolveSession(card.sessionId);
    const computer = shade().computerOf(session);
    if (!isPending(card) || !session || !computer) return null;
    if (!shade().notificationsAllowed() || shade().sessionOnScreen(session.id)) return null;
    const key = keyOf(card.id);
    const target = { key, sessionId: session.id, go: () => cards().open(card.id) };
    const open = () => shade().open(target);
    return {
      id: shade().notificationId(key),
      key,
      cardId: card.id,
      sessionId: session.id,
      channel: 'needs-you',
      channelLabel: 'Needs you',
      title: shade().sessionTitle(session) + ' needs you',
      text: bodyText(card),
      subText: shade().placeLine(session),
      computerId: computer.id,
      computerLabel: Fam.text.safe(computer.name),
      group: computer.id,
      publicTitle: PUBLIC_TITLE,
      publicText: '',
      whenTs: Fam.clock.now(),
      actions: actionsFor(card, { id: 'open', label: 'Open', onAction: open }),
      onOpen: open,
    };
  }

  Fam.notify.define(SURFACE, { channel: 'needs-you', build });

  // US-054.6: answered anywhere (here, on the computer, expired) cancels the notification at once; so does opening
  // the session. The second rule covers every surface that carries a sessionId.
  function cancelResolvedCards() {
    shade().cancelWhere((n) => n.cardId && !isPending(shade().resolveCard(n.cardId)));
  }

  function cancelForSessionOnScreen() {
    shade().cancelWhere((n) => n.sessionId && shade().sessionOnScreen(n.sessionId));
  }

  Fam.shell.onReady((layer, statusbar, scope) => {
    scope.subscribe('cards', cancelResolvedCards);
    scope.on('route:change', cancelForSessionOnScreen);
  });

  // ---- IS-02 ---------------------------------------------------------------------------------------------------
  const IS02_SESSION = 's01';
  const IS02_NOTIFY_DELAY_MS = 300;
  const IS02_NEXT_VARIANT_DELAY_MS = 1500;
  const CARD_A_ID = 'k-perm-2'; // seeded as 'queued' (SPEC F.4): the curl request with a hidden right-to-left override
  const CARD_B_ID = 'k-perm-2b';
  const VARIANT_B = {
    id: CARD_B_ID, kind: 'permission', tool: 'Bash', input: 'npm publish --access public',
    description: 'Publish the package', hints: ['Uses the network'],
  };
  const TEMPLATE_FIELDS = ['id', 'kind', 'tool', 'input', 'description', 'hints'];

  function templateOf(card) {
    return TEMPLATE_FIELDS.reduce((out, key) => Object.assign(out, { [key]: card[key] }), {});
  }

  function variantA() {
    return templateOf(Fam.data.seed.cards.find((c) => c.id === CARD_A_ID));
  }

  function pendingCardsOf(sessionId) {
    return (Fam.store.get('cards') || []).filter((c) => c.sessionId === sessionId && c.status === 'pending');
  }

  // Idempotent: puts the cards of an earlier run back to 'queued', cancels their notifications and, when nothing
  // else is pending, returns the session to working.
  function resetEntities(session) {
    [CARD_A_ID, CARD_B_ID].forEach((id) => {
      shade().cancelByKey(keyOf(id));
      if (shade().resolveCard(id)) Fam.store.patchById('cards', id, { status: STATUS_QUEUED, arrivedAt: null });
    });
    if (!pendingCardsOf(session.id).length) Fam.store.patchById('sessions', session.id, { state: 'working', waitingFor: null });
  }

  let runToken = 0;

  // Calls fn once when the card leaves 'pending' for any reason; gives up on a newer run or an app reset.
  // Queued (seeded, undelivered) cards are not answers: a store reload must not start the next variant.
  function whenCardResolved(cardId, token, fn) {
    const offs = [];
    const finish = () => offs.splice(0).forEach((off) => off());
    const check = () => {
      if (token !== runToken) { finish(); return; }
      if (!wasAnswered(shade().resolveCard(cardId))) return;
      finish();
      fn();
    };
    offs.push(Fam.store.subscribe('cards', check), Fam.bus.once('app:before-reset', finish));
  }

  function arriveAndNotify(api, template, sessionId) {
    cards().arrive(Object.assign({}, template, { sessionId }));
    api.at(IS02_NOTIFY_DELAY_MS, () => api.notify.post(SURFACE, { cardId: template.id }));
  }

  Fam.scripts.register('IS-02', {
    title: 'Approval request while on another screen',
    description: 'A command approval arrives. Deny from the notification, or Open through unlock to the card and Allow.',
    run(api) {
      const session = shade().resolveSession(IS02_SESSION);
      if (!session) { api.say('Session ' + IS02_SESSION + ' is missing; nothing to approve.'); return; }
      runToken += 1;
      const token = runToken;
      resetEntities(session);
      if (shade().sessionOnScreen(session.id)) api.say('Session on screen: its inline card is the surface, no notification posts.');
      api.at(0, () => {
        api.say('Approval request arrived on ' + session.id + '.');
        arriveAndNotify(api, variantA(), session.id);
        whenCardResolved(CARD_A_ID, token, () => api.clock.after(IS02_NEXT_VARIANT_DELAY_MS, () => {
          api.say('Second request: npm publish.');
          arriveAndNotify(api, VARIANT_B, session.id);
        }));
      });
    },
  });
}(window.Fam = window.Fam || {}));
