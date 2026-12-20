(function (Fam) {
  'use strict';
  // SC-27 Plan review. Inline: a summary card "Plan ready: n steps" + Review plan. Detail (support pane): the Markdown
  // plan, "Keep planning" (feedback is sent as the deny message, no biometric) and "Approve" with a mode (biometric).
  const h = Fam.h;
  const cards = Fam.lib.chat.cards;

  const MODES = Object.freeze([
    { id: 'ask', label: 'Approve and ask before edits', short: 'Ask before edits' },
    { id: 'accept', label: 'Approve and accept edits', short: 'Accept edits' },
  ]);
  const NUMBERED_STEP = /^\s*\d+[.)]\s/;
  const SECTION_HEADING = /^#{2,3}\s/;

  const markdownOf = (card) => {
    if (card.markdown || card.plan || card.text) return String(card.markdown || card.plan || card.text);
    return (card.steps || []).map((step, i) => (i + 1) + '. ' + step).join('\n');
  };

  // Steps = numbered list items; plans without a numbered list count their "##"/"###" sections. O(lines).
  function stepCount(card) {
    if (Array.isArray(card.steps)) return card.steps.length;
    const lines = markdownOf(card).split('\n');
    const numbered = lines.filter((l) => NUMBERED_STEP.test(l)).length;
    return numbered || lines.filter((l) => SECTION_HEADING.test(l)).length;
  }
  const headingOf = (card) => 'Plan ready: ' + Fam.format.count(stepCount(card), 'step');

  function planNode(card) {
    const markdown = markdownOf(card);
    const render = Fam.lib.chat.renderMarkdown;
    const content = render ? render(markdown) : h('pre', { class: 'fam-card__code' }, cards.visible(markdown));
    return h('div', { class: 'fam-card__plan', tabindex: 0, role: 'region', 'aria-label': 'Plan', dataset: { cardFocus: '' } }, content);
  }

  const PEEK_LINES = 3;
  const peekOf = (card) => markdownOf(card).split('\n').filter((l) => l.trim() && !/^#\s/.test(l)).slice(0, PEEK_LINES).join('\n');

  function reviewButton(card) {
    const button = cards.keyed(Fam.ui.button({ label: 'Open plan', variant: 'text', onClick: (e) => { e.stopPropagation(); cards.openDetail(card); } }), 'review');
    button.setAttribute('aria-label', 'Review plan');
    return button;
  }

  function body(card, api) {
    if (api.variant === cards.VARIANT.INLINE) {
      return h('div', { class: 'fam-card__peekbox', on: { click: () => cards.openDetail(card) } },
        h('p', { class: 'fam-card__peek' }, cards.visible(peekOf(card))), reviewButton(card));
    }
    const titled = card.title && !/^#\s/.test(markdownOf(card).trimStart());
    return h('div', { class: 'fam-card__stack' }, titled ? h('p', { class: 'fam-card__lead' }, cards.visible(card.title)) : null, planNode(card));
  }

  // Two modes = one segmented row (I1), not two radio rows.
  function modeGroup(api) {
    return Fam.ui.segmented({
      label: 'When approved', items: MODES.map((m) => ({ id: m.id, label: m.short })), value: api.input().planMode || MODES[0].id,
      onChange: (id) => api.setInput({ planMode: id }),
    });
  }

  function feedbackForm(card, api) {
    const send = () => { cards.keepPlanning(card.id, field.value()); api.setInput({ feedback: '' }); api.setView({ feedbackOpen: false }); };
    const field = cards.lineField({
      label: 'What should change? (optional)', ariaLabel: 'Feedback: what should change? (optional)', value: api.input().feedback || '',
      onInput: (value) => api.setInput({ feedback: value }), onSubmit: send,
    });
    cards.keyed(field.input, 'feedback');
    return [
      field.el,
      cards.buttonRow(
        cards.keyed(Fam.ui.button({ label: 'Cancel', variant: 'text', onClick: () => { api.setView({ feedbackOpen: false }); api.focus('keep'); } }), 'cancel'),
        cards.keyed(Fam.ui.button({ label: 'Send', variant: 'tonal', onClick: send }), 'send-feedback')),
    ];
  }

  const approve = (card, api, mode) => cards.gated(api, card.id, () => cards.approvePlan(card.id, mode));
  const chosenMode = (api) => MODES.find((m) => m.id === (api.input().planMode || MODES[0].id));

  function actions(card, api) {
    if (api.view().feedbackOpen) return feedbackForm(card, api);
    const keep = cards.keyed(Fam.ui.button({
      label: 'Keep planning', variant: 'text', onClick: () => { api.setView({ feedbackOpen: true, note: null }); api.focus('feedback'); },
    }), 'keep');
    const approveBtn = cards.keyed(Fam.ui.button({
      label: 'Approve', icon: api.variant === cards.VARIANT.DETAIL ? 'verified' : null, variant: 'filled', onClick: () => approve(card, api, chosenMode(api)),
    }), 'approve');
    const row = cards.buttonRow(keep, approveBtn);
    return cards.withNote(api, api.variant === cards.VARIANT.DETAIL ? [modeGroup(api), row] : [row]);
  }

  // Inline cards approve in the default mode; the other mode is one tap away in the header menu.
  const menuItems = (card, api) => (api.variant === cards.VARIANT.INLINE
    ? [{ label: MODES[1].label, icon: 'check', onClick: () => approve(card, api, MODES[1]) }] : []);

  cards.registerKind('plan', { icon: 'checklist', title: headingOf, body, actions, menu: menuItems });

  Fam.registerScreen('SC-27', {
    title: 'Plan review', module: 'chat', kind: 'pane', slot: 'support', parent: 'SC-15',
    render(ctx) {
      const card = cards.find(ctx.params.cardId);
      if (!card) {
        ctx.body.append(Fam.ui.emptyState({ icon: 'info', title: 'This plan no longer exists', text: 'It may have been answered on your computer.' }));
        return;
      }
      ctx.setTitle(cards.sessionTitle(card));
      ctx.body.append(cards.render(card, ctx, { variant: cards.VARIANT.DETAIL, dock: ctx.dock, place: true }));
    },
  });
}(window.Fam = window.Fam || {}));
