(function (Fam) {
  'use strict';
  // SC-24 Permission card: inline in the transcript (registered kind 'permission') and full detail (this screen).
  // Allow once needs the biometric every time; Deny never does. Tab order: More (header), Deny, Allow once.
  const h = Fam.h;
  const cards = Fam.lib.chat.cards;

  const TOOL_VERB = Object.freeze({ Bash: 'Run', Edit: 'Edit', Write: 'Write', Read: 'Read' });
  const INPUT_LABEL = Object.freeze({ Bash: 'Command, verbatim' });
  const COMING_LATER = 'Always allow… (Coming later)';
  const NO_RULE = 'Always allow… (can\'t be saved as one rule)';
  const TARGET_MAX_CHARS = 48;

  // "Run: npm test": the tool's verb (or its name) and a short target. Hidden characters are made visible.
  const titleOf = (card) => (TOOL_VERB[card.tool] || cards.escapeText(card.tool || 'Tool')) + ': '
    + Fam.text.truncate(cards.escapeText(cards.firstLine(card.input || '')), TARGET_MAX_CHARS);

  function diffNode(card) {
    const text = Array.isArray(card.diff) ? card.diff.join('\n') : String(card.diff);
    const render = Fam.lib.chat.renderDiff;
    return render ? render(text, { path: card.path }) : h('pre', { class: 'fam-card__code' }, cards.visible(text));
  }

  function hintsNode(hints) {
    return h('ul', { class: 'fam-card__chips', 'aria-label': 'Risks' },
      hints.map((hint) => h('li', { class: 'fam-card__chip' }, Fam.icon('warning', { size: 12 }), hint)));
  }

  function body(card, api) {
    const view = api.view();
    const limit = api.variant === cards.VARIANT.DETAIL ? Infinity : cards.INLINE_MAX_LINES;
    return h('div', { class: 'fam-card__stack' },
      cards.commandView(card.input || '', {
        limit, expanded: view.showAll, label: INPUT_LABEL[card.tool] || 'Input, verbatim', onToggle: () => api.setView({ showAll: !view.showAll }),
      }),
      card.diff ? diffNode(card) : null,
      card.hints && card.hints.length ? hintsNode(card.hints) : null,
      card.description ? cards.agentNote(card.description) : null);
  }

  // Header menu: the choices that are not the one-tap Deny / Allow once.
  function menuItems(card, api) {
    const rule = cards.ruleOf(card);
    const later = cards.laterEnabled();
    return [
      { label: 'Deny with reason…', icon: 'comment', onClick: () => { api.setView({ reasonOpen: true }); api.focus('reason'); } },
      {
        label: !later ? COMING_LATER : rule ? 'Always allow…' : NO_RULE, icon: 'shield', disabled: !later || !rule,
        onClick: () => Fam.ui.open('SC-25', { cardId: card.id }),
      },
    ];
  }

  function reasonForm(card, api) {
    const id = card.id;
    const send = () => { cards.answerDeny(id, { via: cards.VIA.APP, reason: field.value() }); api.setInput({ reason: '' }); api.setView({ reasonOpen: false }); };
    const field = cards.lineField({ label: 'Tell it why (optional)', value: api.input().reason || '', onInput: (value) => api.setInput({ reason: value }), onSubmit: send });
    cards.keyed(field.input, 'reason');
    return [
      field.el,
      cards.buttonRow(
        cards.keyed(Fam.ui.button({ label: 'Cancel', variant: 'text', onClick: () => api.setView({ reasonOpen: false }) }), 'cancel'),
        cards.keyed(Fam.ui.button({ label: 'Deny', variant: 'danger', onClick: send }), 'send-deny')),
    ];
  }

  function actions(card, api) {
    const id = card.id;
    if (api.view().reasonOpen) return reasonForm(card, api);
    const deny = cards.keyed(Fam.ui.button({ label: 'Deny', variant: 'text', onClick: () => cards.answerDeny(id, { via: cards.VIA.APP }) }), 'deny');
    const allow = cards.keyed(Fam.ui.button({
      label: 'Allow once', icon: 'verified', variant: 'filled', onClick: () => cards.gated(api, id, () => cards.allow(id)),
    }), 'allow');
    return cards.withNote(api, [cards.buttonRow(deny, allow)]);
  }

  cards.registerKind('permission', { icon: 'shield', title: titleOf, body, actions, menu: menuItems });

  Fam.registerScreen('SC-24', {
    title: 'Permission request', module: 'chat', kind: 'pane', slot: 'support', parent: 'SC-15',
    render(ctx) {
      const card = cards.find(ctx.params.cardId);
      if (!card) {
        ctx.body.append(Fam.ui.emptyState({ icon: 'info', title: 'This request no longer exists', text: 'It may have been answered on your computer.' }));
        return;
      }
      ctx.setTitle(cards.sessionTitle(card));
      ctx.body.append(cards.render(card, ctx, { variant: cards.VARIANT.DETAIL, dock: ctx.dock, place: true }));
    },
  });

  // Panel controls for IS-02's negative paths: they act on the newest pending card, wherever it is.
  const newestPending = () => (Fam.store.get('cards') || []).filter((c) => cards.statusOf(c) === cards.STATUS.PENDING)
    .sort((a, b) => (b.arrivedAt || 0) - (a.arrivedAt || 0))[0] || null;

  function registerCardControl(id, title, description, act) {
    Fam.scripts.register(id, {
      title, description,
      run(api) {
        const card = newestPending();
        if (!card) { api.say('No card is waiting.'); return; }
        act(card.id);
      },
    });
  }
  registerCardControl('card-computer', 'Answer on computer', 'Answer on computer: the newest pending card is answered at the computer (US-038).', cards.answerOnComputer);
  registerCardControl('card-expire', 'Expire', 'Expire: the newest pending card times out; it must be answered in the Terminal (US-038).', cards.expire);
}(window.Fam = window.Fam || {}));
