(function (Fam) {
  'use strict';
  // SC-88 Context window usage (owner b07b-composer, addendum T2): a small anchored popover opened from the ring in the
  // composer footer, the composer's ⋮ menu and the Command menu. Params: sessionId, anchor.
  // It shows the share, the tokens, one 4 px bar, the session's context window and one action, "Compact now", which is
  // disabled with a reason while the session works or is read-only. It redraws when the store's `context.<id>` changes.
  const h = Fam.h;
  const BAR_LABEL = 'Context window used';

  /** Why "Compact now" is unavailable, or null. Working and read-only are the two states chat-09's compaction refuses. */
  function blockedReason(sessionId) {
    const session = (Fam.store.get('sessions') || []).find((s) => s.id === sessionId);
    if (!session) return 'This session is not available';
    const readOnlyKind = Fam.lib.chat.readOnly.kindOf(session);
    if (readOnlyKind) return Fam.lib.chat.readOnly.reasonFor(readOnlyKind, session);
    return Fam.lib.chat.turns.isBusy(sessionId) ? 'Available when the agent is idle' : null;
  }

  function render(ctx, el) {
    const { sessionId } = ctx.params;
    const usage = Fam.lib.chat.context;
    el.removeAttribute('aria-labelledby');
    el.setAttribute('aria-label', 'Context window usage');

    const headline = h('p', { class: 'sc88-headline', role: 'status' });
    const detail = h('p', { class: 'sc88-detail' });
    const bar = Fam.ui.progress({ label: BAR_LABEL });
    bar.classList.add('sc88-bar');
    const note = h('p', { class: 'sc88-note' });
    const reason = h('p', { class: 'sc88-reason', id: Fam.id('sc88-reason') });
    const action = Fam.ui.button({ label: 'Compact now', icon: 'fold', variant: 'tonal', onClick: compactNow });
    action.classList.add('sc88-action');
    ctx.body.append(h('div', { class: 'sc88' }, headline, detail, bar, note, action, reason));

    function draw() {
      const info = usage.get(sessionId);
      bar.dataset.tone = usage.toneOf(info.share);
      bar.set(info.share);
      headline.textContent = usage.percent(info.share) + ' % of context used';
      detail.textContent = usage.format(info.used) + ' of ' + usage.format(info.limit) + ' tokens';
      note.textContent = 'Context window: ' + usage.format(info.limit) + ' tokens';
      const blocked = blockedReason(sessionId);
      action.disabled = Boolean(blocked);
      reason.textContent = blocked || '';
      reason.hidden = !blocked;
      if (blocked) action.setAttribute('aria-describedby', reason.id);
      else action.removeAttribute('aria-describedby');
    }

    function compactNow() {
      ctx.close({ compact: true });
      usage.compact(sessionId, { auto: false });
    }

    ctx.subscribe('context.' + sessionId, draw);
    ctx.subscribe('sessions', draw);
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
