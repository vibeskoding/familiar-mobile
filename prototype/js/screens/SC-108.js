(function (Fam) {
  'use strict';
  // SC-108 Approvals (parity batch D1; familiar-vscode e90f09b2): the popup of the Approvals button in the composer footer, also in its overflow menu. Params:
  // sessionId, anchor. It holds what needs no answer, so only cards to answer stand above the message box: the sentence of a mode that asks for
  // nothing, and the closed requests, the newest first, one line each with "Show details". Opening it marks them seen; it follows the store.
  const h = Fam.h;
  const TITLE = 'Approvals';
  const EMPTY = 'No answered requests yet';

  function render(ctx, el) {
    const { sessionId } = ctx.params;
    const approvals = Fam.lib.sessions.approvals;
    const cards = Fam.lib.chat.cards;
    el.removeAttribute('aria-labelledby');
    el.setAttribute('aria-label', TITLE);
    const note = h('p', { class: 'sc108-note' });
    const list = h('ul', { class: 'sc108-list', 'aria-label': 'Answered requests' });
    const empty = h('p', { class: 'sc108-empty' }, EMPTY);
    ctx.body.append(h('div', { class: 'sc108' }, h('h2', { class: 'sc108-title', tabindex: -1 }, TITLE), note, list, empty));
    const rows = new Map(); // card id -> its row, kept so an open row stays open and the focus stays in it

    const rowOf = (card) => {
      if (!rows.has(card.id)) rows.set(card.id, h('li', { class: 'sc108-row' }, cards.render(card, ctx, { variant: cards.VARIANT.INLINE })));
      return rows.get(card.id);
    };

    function draw() {
      const info = approvals.log(sessionId);
      note.replaceChildren(...(info.note ? [Fam.icon('info', { size: 14 }), h('span', null, info.note)] : []));
      note.hidden = !info.note;
      const nodes = info.done.map(rowOf);
      if (nodes.length !== list.children.length || nodes.some((node, i) => node !== list.children[i])) list.replaceChildren(...nodes);
      list.hidden = !nodes.length;
      empty.hidden = nodes.length > 0;
      approvals.markSeen(sessionId);
    }

    approvals.paths(sessionId).forEach((path) => ctx.subscribe(path, draw));
    draw();
  }

  Fam.registerScreen('SC-108', {
    title: TITLE,
    module: 'chat',
    kind: 'sheet',
    headless: true,
    presentation: { compact: 'popover', medium: 'popover', expanded: 'popover', large: 'popover' },
    size: 'sm',
    render,
  });
}(window.Fam = window.Fam || {}));
