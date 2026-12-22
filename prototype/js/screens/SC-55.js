(function (Fam) {
  'use strict';
  const h = Fam.h;
  const TICK_MS = 1000;
  const TITLE = 'Pending removals';

  const A = () => Fam.lib.sessions.actions;
  const S = () => Fam.lib.sessions;
  const find = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const secondsLeft = (s) => Math.max(0, Math.ceil((s.removePendingUntil - Fam.clock.now()) / TICK_MS));
  const countdownText = (s) => secondsLeft(s) + ' s';

  // Companion list of the removal snackbar (SC-75): several removals wait, each with its own Restore and countdown.
  Fam.registerScreen('SC-55', {
    title: TITLE,
    module: 'sessions',
    kind: 'sheet',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'sm',
    render(ctx) {
      const list = h('ul', { class: 'sc55-list', 'aria-label': TITLE });
      const lead = h('p', { class: 'sc55-lead' }, 'Removed sessions leave the list when the timer ends. Using one cancels its removal.');
      const empty = h('p', { class: 'sc55-empty' }, 'No sessions waiting for removal');
      const restoreAll = Fam.ui.button({ label: 'Restore all', variant: 'filled', autofocus: true, onClick: () => A().restoreAllRemovals() });
      const counters = new Map();
      ctx.body.append(lead, list, empty);

      function row(id) {
        const s = find(id);
        const label = Fam.text.safe(S().labelOf(s));
        const counter = h('span', { class: 'sc55-count' }, countdownText(s));
        counters.set(id, counter);
        const restore = Fam.ui.button({ label: 'Restore', variant: 'text', onClick: () => A().restoreRemoval(id) });
        restore.setAttribute('aria-label', 'Restore "' + label + '"');
        return h('li', { class: 'sc55-row' }, h('span', { class: 'sc55-title' }, label), counter, restore);
      }

      function draw() {
        const ids = A().pendingRemovals();
        counters.clear();
        list.replaceChildren(...ids.map(row));
        lead.hidden = !ids.length;
        empty.hidden = ids.length > 0;
        restoreAll.hidden = !ids.length;
      }

      function tick() {
        counters.forEach((counter, id) => { const s = find(id); if (s) counter.textContent = countdownText(s); });
      }

      ctx.dock.append(h('div', { class: 'sc55-actions' },
        restoreAll));
      ctx.subscribe('sessions', draw);
      ctx.every(TICK_MS, tick);
      draw();
    },
  });
}(window.Fam = window.Fam || {}));
