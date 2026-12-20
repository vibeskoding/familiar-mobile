(function (Fam) {
  'use strict';
  // SC-25 Always allow (rule confirm, Later). Shows the exact rule and where it is saved. Cancel has initial focus;
  // "Always allow" needs the biometric. Reached from the SC-24 overflow only when "Show Later features" is on.
  const h = Fam.h;
  const cards = Fam.lib.chat.cards;

  Fam.registerScreen('SC-25', {
    title: 'Always allow', module: 'chat', kind: 'sheet', size: 'sm',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    render(ctx) {
      const card = cards.find(ctx.params.cardId);
      const rule = card ? cards.ruleOf(card) : null;
      if (!rule) {
        ctx.body.append(h('p', { class: 'sc25-lead' }, "This request can't be saved as one rule."));
        ctx.dock.append(Fam.ui.button({ label: 'Got it', variant: 'text', autofocus: true, onClick: () => ctx.close(false) }));
        return;
      }
      const note = h('p', { class: 'sc25-note', role: 'status' });
      ctx.body.append(h('div', { class: 'sc25-body' },
        h('p', { class: 'sc25-lead' }, 'Allow every request that matches this rule, without asking again?'),
        h('pre', { class: 'sc25-rule', tabindex: 0, role: 'region', 'aria-label': 'Rule' }, cards.visible(rule)),
        h('p', { class: 'sc25-where' }, Fam.icon('lock'), h('span', 'Saved: ' + cards.RULE_SCOPE)),
        note));
      const confirm = Fam.ui.button({
        label: 'Always allow', icon: 'shield', variant: 'filled',
        onClick: async () => {
          const sent = await cards.alwaysAllow(card.id);
          if (sent) { ctx.close(true); return; }
          note.textContent = 'Not confirmed. Nothing was saved or sent.';
        },
      });
      ctx.dock.append(Fam.ui.button({ label: 'Cancel', variant: 'text', autofocus: true, onClick: () => ctx.close(false) }), confirm);
    },
  });
}(window.Fam = window.Fam || {}));
