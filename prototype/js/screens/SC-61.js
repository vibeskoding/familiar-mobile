(function (Fam) {
  'use strict';
  // SC-61 Approval history. Local only, works offline. Newest first; tap a row to expand the full input.
  // Params: sessionId (optional): from the session overflow only that session, from Settings all sessions.
  const h = Fam.h;
  const cards = Fam.lib.chat.cards;

  const PAGE_SIZE = 50;
  const EXPAND_PATH = 'ui.SC-61.expanded';
  const SHOWN_PATH = 'ui.SC-61.shown';
  const FORCE_PATH = 'ui.forceState';
  const OFFLINE_STATES = new Set(['offline', 'reconnecting']);
  const VIEW = Object.freeze({
    allowed: { icon: 'check', label: 'Allowed' },
    denied: { icon: 'circle-slash', label: 'Denied' },
    answered: { icon: 'comment', label: 'Answered' },
  });
  const DECISION_ALIAS = Object.freeze({ allow: 'allowed', deny: 'denied', answer: 'answered', approve: 'answered', keepPlanning: 'denied' });

  const viewOf = (entry) => {
    const key = String(entry.decision || '').toLowerCase();
    return VIEW[key] || VIEW[DECISION_ALIAS[entry.decision]] || VIEW.answered;
  };
  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id) || null;
  const computerNameOf = (session) => {
    const computer = session ? (Fam.store.get('computers') || []).find((c) => c.id === session.computerId) : null;
    return computer ? computer.name : '';
  };

  // Newest first, capped. O(n log n) in the entries kept (cap 10,000).
  function entriesFor(sessionId) {
    const all = Fam.store.get('approvals') || [];
    const mine = sessionId ? all.filter((e) => e.sessionId === sessionId) : all.slice();
    return mine.sort((a, b) => b.at - a.at).slice(0, cards.APPROVAL_CAP);
  }

  function describe(entry) {
    const session = sessionOf(entry.sessionId);
    const view = viewOf(entry);
    const line = cards.escapeText(cards.firstLine(entry.input || ''));
    const tool = cards.escapeText(entry.tool || '');
    const place = [session ? cards.escapeText(session.name || session.title || '') : '', computerNameOf(session)].filter(Boolean).join(' · ');
    const via = entry.via === cards.VIA.NOTIFICATION ? ' · From the notification' : '';
    return { view, line, tool, place, stamp: cards.stamp(entry.at) + via };
  }

  // One line per entry (36 dp): decision icon, "Tool: first line of the input", age. Session, computer, the exact time
  // and the full verbatim input appear when the row is expanded.
  function rowFor(entry, expanded, toggle) {
    const d = describe(entry);
    const li = Fam.ui.listRow({
      leading: Fam.icon(d.view.icon, { size: 16, label: d.view.label }),
      title: h('span', { class: 'sc61-line' }, h('strong', null, d.tool), ': ', h('span', { class: 'sc61-input' }, d.line)),
      meta: Fam.format.age(entry.at), onClick: () => toggle(entry.id), ariaLabel: [d.view.label, d.tool, d.line, d.place, d.stamp].filter(Boolean).join(', '),
    });
    li.dataset.entryId = entry.id;
    li.querySelector('.fam-row__press').setAttribute('aria-expanded', String(expanded));
    if (expanded) {
      li.append(h('div', { class: 'sc61-detail' },
        h('p', { class: 'sc61-where' }, [d.view.label, d.place, d.stamp].filter(Boolean).join(' · ')),
        cards.commandView(entry.input || '', { limit: Infinity, expanded: true, label: 'Full input, verbatim', onToggle: () => {} }),
        entry.reason ? h('p', { class: 'sc61-where' }, 'Reason: ', cards.visible(entry.reason)) : null));
    }
    return li;
  }

  Fam.registerScreen('SC-61', {
    title: 'Approval history', module: 'chat', kind: 'pane', slot: 'support', parent: 'SC-15',
    render(ctx) {
      const requested = ctx.params.sessionId || null;
      const known = requested ? (Fam.store.get('sessions') || []).find((s) => s.id === requested || s.sessionId === requested) : null;
      const sessionId = known ? known.id : requested;
      const host = h('div', { class: 'sc61-host' });
      ctx.body.append(host);

      const expandedMap = () => Fam.store.get(EXPAND_PATH) || {};
      const toggle = (id) => Fam.store.patch(EXPAND_PATH, { [id]: !expandedMap()[id] });
      const showMore = () => Fam.store.set(SHOWN_PATH, (Fam.store.get(SHOWN_PATH) || PAGE_SIZE) + PAGE_SIZE);

      const focusedEntryId = () => {
        const row = document.activeElement && document.activeElement.closest ? document.activeElement.closest('[data-entry-id]') : null;
        return row && host.contains(row) ? row.dataset.entryId : null;
      };

      // The history is local, so only empty, loading and error change it; offline states add a reassurance line.
      function forcedView(force) {
        if (force === 'loading') return Fam.ui.skeleton({ rows: 4 });
        if (force === 'error') {
          return Fam.ui.banner({ tone: 'error', title: 'Could not read the approval history', text: 'Try again. Nothing was lost.', actions: [{ label: 'Retry', onClick: paint }] });
        }
        return null;
      }

      function paint() {
        const restoreId = focusedEntryId();
        const force = Fam.store.get(FORCE_PATH) || 'auto';
        const forced = forcedView(force);
        if (forced) { host.replaceChildren(forced); return; }
        const entries = force === 'empty' ? [] : entriesFor(sessionId);
        const offlineNote = OFFLINE_STATES.has(force)
          ? Fam.ui.banner({ tone: 'info', text: 'Works offline. This history is stored on this phone only.' }) : null;
        if (!entries.length) {
          host.replaceChildren(Fam.ui.emptyState({ icon: 'history', title: 'No approvals yet', text: 'Your answers to cards appear here. They stay on this phone.' }));
          return;
        }
        const shown = Fam.store.get(SHOWN_PATH) || PAGE_SIZE;
        const expanded = expandedMap();
        const list = Fam.ui.list({ ariaLabel: 'Approvals, newest first', items: entries.slice(0, shown).map((e) => rowFor(e, Boolean(expanded[e.id]), toggle)) });
        const more = entries.length > shown
          ? Fam.ui.button({ label: 'Show more (' + (entries.length - shown) + ')', variant: 'text', onClick: showMore }) : null;
        host.replaceChildren(offlineNote || '', list, more || '');
        const row = restoreId ? list.querySelector('[data-entry-id="' + CSS.escape(restoreId) + '"] .fam-row__press') : null;
        if (row) row.focus();
      }
      paint();
      ctx.subscribe('approvals', paint);
      ctx.subscribe(EXPAND_PATH, paint);
      ctx.subscribe(SHOWN_PATH, paint);
      ctx.subscribe(FORCE_PATH, paint);
    },
  });
}(window.Fam = window.Fam || {}));
