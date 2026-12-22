(function (Fam) {
  'use strict';
  // SC-28 Needs-terminal card: the agent asked something the hook cannot carry (for example an MCP sign-in), or a gate before a session
  // (workspace trust, first run, custom API key, sign-in) or an interactive page (US-192, H-07): named for the step, Open Terminal and Details only.
  const h = Fam.h;
  const cards = Fam.lib.chat.cards;
  const gates = () => Fam.lib.sessions.gates;

  function detailsDialog(card) {
    const c = gates().copy(card);
    Fam.ui.sheet({ title: 'Details', body: h('dl', { class: 'fam-card__facts' }, c.facts.map(([k, v]) => h('div', null, h('dt', null, k), h('dd', null, v)))) });
  }

  function body(card) {
    if (!gates().is(card)) return h('p', { class: 'fam-card__lead' }, 'This question can only be answered in the Terminal.');
    const lines = gates().mirror(card);
    return h('div', { class: 'fam-card__gate' }, h('p', { class: 'fam-card__lead' }, gates().copy(card).lead),
      lines ? h('pre', { class: 'fam-card__mirror', tabindex: '0', role: 'group', aria: { label: 'Read-only copy of the page' } }, lines.join('\n')) : null);
  }

  function actions(card) {
    const open = Fam.ui.button({ label: 'Open Terminal', icon: 'terminal', variant: 'filled', onClick: () => cards.openTerminal(card) });
    open.dataset.cardFocus = '';
    const row = [cards.keyed(open, 'terminal')];
    if (gates().is(card)) row.push(cards.keyed(Fam.ui.button({ label: 'Details', variant: 'text', onClick: () => detailsDialog(card) }), 'details-gate'));
    return [cards.buttonRow(...row)];
  }

  const title = (card) => cards.escapeText(gates().is(card) ? gates().copy(card).title : (card.title || 'Needs the Terminal'));

  cards.registerKind('needsTerminal', { icon: 'terminal', title, body, actions });

  Fam.registerScreen('SC-28', {
    title: 'Needs the Terminal', module: 'chat', kind: 'component',
    render(ctx) {
      const card = cards.find(ctx.params.cardId);
      if (card) ctx.body.append(cards.render(card, ctx, { variant: cards.VARIANT.INLINE }));
    },
  });
}(window.Fam = window.Fam || {}));
