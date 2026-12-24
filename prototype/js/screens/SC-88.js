(function (Fam) {
  'use strict';
  // SC-88 Context window usage (owner b07b-composer, addendum T2): a small anchored popover opened from the ring in the
  // composer footer, the composer's ⋮ menu and the Command menu. Params: sessionId, anchor.
  // It shows the share, the tokens, one 4 px bar in the pie's colour, from 80 % a line that says how full it is, the session's context window and one action, "Compact now". While a turn
  // runs or a card waits it says what the compaction waits for and queues (familiar-vscode F-086); it is off, with the reason,
  // when the session is read-only or not connected, or when a compaction already waits. Redraws with the store.
  const h = Fam.h;
  const BAR_LABEL = 'Context window used';

  /** {off, note}: whether "Compact now" can be asked, and the line under it. */
  function compactState(sessionId) {
    const session = (Fam.store.get('sessions') || []).find((s) => s.id === sessionId);
    if (!session) return { off: true, note: 'This session is not available' };
    const readOnlyKind = Fam.lib.chat.readOnly.kindOf(session);
    if (readOnlyKind) return { off: true, note: Fam.lib.chat.readOnly.reasonFor(readOnlyKind, session) };
    const info = Fam.lib.system.connectionInfo(session.computerId);
    if (!info.writable) return { off: true, note: 'Needs a connection to ' + Fam.text.safe(info.name) };
    const turns = Fam.lib.chat.turns;
    const later = turns.isBusy(sessionId) || Boolean(turns.holdOf(sessionId));
    return { off: turns.isCompactQueued(sessionId), note: later || turns.isCompactQueued(sessionId) ? turns.compactLaterText(sessionId) : '' };
  }

  function render(ctx, el) {
    const { sessionId } = ctx.params;
    const usage = Fam.lib.chat.context;
    el.removeAttribute('aria-labelledby');
    el.setAttribute('aria-label', 'Context window usage');

    const headline = h('p', { class: 'sc88-headline', role: 'status' });
    const detail = h('p', { class: 'sc88-detail' });
    const level = h('p', { class: 'sc88-level', role: 'status' });
    const bar = Fam.ui.progress({ label: BAR_LABEL });
    bar.classList.add('sc88-bar');
    const note = h('p', { class: 'sc88-note' });
    const reason = h('p', { class: 'sc88-reason', id: Fam.id('sc88-reason') });
    const action = Fam.ui.button({ label: 'Compact now', icon: 'fold', variant: 'tonal', onClick: compactNow });
    action.classList.add('sc88-action');
    ctx.body.append(h('div', { class: 'sc88' }, headline, detail, bar, level, note, action, reason));

    function draw() {
      const info = usage.get(sessionId);
      bar.set(info.share);
      headline.textContent = usage.percent(info.share) + ' % of context used';
      detail.textContent = usage.format(info.used) + ' of ' + usage.format(info.limit) + ' tokens';
      const filled = usage.noteOf(info.share);
      level.textContent = filled ? filled + '.' : '';
      level.hidden = !filled;
      note.textContent = 'Context window: ' + usage.format(info.limit) + ' tokens';
      const state = compactState(sessionId);
      action.disabled = state.off;
      reason.textContent = state.note;
      reason.hidden = !state.note;
      if (state.note) action.setAttribute('aria-describedby', reason.id);
      else action.removeAttribute('aria-describedby');
    }

    function compactNow() {
      ctx.close({ compact: true });
      const turns = Fam.lib.chat.turns;
      if (turns.requestCompact(sessionId).queued) Fam.ui.toast({ text: turns.compactLaterText(sessionId) });
    }

    ctx.subscribe('context.' + sessionId, draw);
    ctx.subscribe('sessions', draw);
    ctx.subscribe('computers', draw);
    ctx.subscribe('ui.queue.' + sessionId, draw);
    ctx.subscribe('ui.forceState', draw);
    draw();
  }

  Fam.registerScreen('SC-88', {
    title: 'Context window usage',
    module: 'chat',
    kind: 'sheet',
    headless: true,
    presentation: { compact: 'popover', medium: 'popover', expanded: 'popover', large: 'popover' },
    size: 'sm',
    render,
  });
}(window.Fam = window.Fam || {}));
