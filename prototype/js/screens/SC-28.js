(function (Fam) {
  'use strict';
  // SC-28 Needs-terminal card: the agent asked something the hook cannot carry (for example an MCP sign-in).
  const h = Fam.h;
  const cards = Fam.lib.chat.cards;

  const body = () => h('p', { class: 'fam-card__lead' }, 'This question can only be answered in the Terminal.');

  function actions(card) {
    const open = Fam.ui.button({ label: 'Open Terminal', icon: 'terminal', variant: 'filled', onClick: () => cards.openTerminal(card) });
    open.dataset.cardFocus = '';
    return [cards.buttonRow(cards.keyed(open, 'terminal'))];
  }

  cards.registerKind('needsTerminal', { icon: 'terminal', title: (card) => cards.escapeText(card.title || 'Needs the Terminal'), body, actions });

  Fam.registerScreen('SC-28', {
    title: 'Needs the Terminal', module: 'chat', kind: 'component',
    render(ctx) {
      const card = cards.find(ctx.params.cardId);
      if (card) ctx.body.append(cards.render(card, ctx, { variant: cards.VARIANT.INLINE }));
    },
  });
}(window.Fam = window.Fam || {}));
