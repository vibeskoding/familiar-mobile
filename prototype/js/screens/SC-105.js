(function (Fam) {
  'use strict';
  // SC-105 Prompt cache lifetime (familiar-vscode F-046): the popover of the composer's cache clock. Params: sessionId, anchor.
  // One two-part control, "5 min | 1 hour", the current one marked (the chosen setting, else what the last reply used). A choice writes
  // the CLI's `promptCacheTtl` user setting of the computer (CLI 2.1.242 or later), so it holds for every session there from the next
  // request. States: "Saving...", "Saved", "Could not save.", not connected (off, with the reason).
  const h = Fam.h;
  const SAVE_MS = 600;
  const STATE_PATH = 'ui.cacheTtlSave.';
  const CHOICES = Object.freeze([['5m', '5 min'], ['1h', '1 hour']]);
  const STATUS_TEXT = Object.freeze({ saving: 'Saving...', saved: 'Saved', failed: 'Could not save.' });

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const clock = () => Fam.lib.sessions.cacheClock;

  function currentOf(session) {
    const chosen = clock().settingOf(session.computerId);
    if (chosen) return chosen;
    const last = clock().compute(Fam.store.get('transcripts.' + session.id), { now: Fam.clock.now(), working: false });
    return last.ttlMs === clock().TTL_MS['1h'] ? '1h' : '5m';
  }

  // The write goes on when the popover closes: it is the computer's setting, not the popover's state.
  function save(computerId, ttl) {
    Fam.store.set(STATE_PATH + computerId, 'saving');
    Fam.clock.after(SAVE_MS, () => {
      const ok = Fam.store.get('ui.forceState') !== 'error' && Fam.lib.system.connectionInfo(computerId).writable;
      if (ok) {
        Fam.lib.chat.agentConfig.read(computerId);
        Fam.store.set('ui.agentConfig.' + computerId + '.' + clock().SETTING, ttl);
      }
      Fam.store.set(STATE_PATH + computerId, ok ? 'saved' : 'failed');
    });
  }

  function render(ctx, el) {
    const { sessionId } = ctx.params;
    const session = sessionOf(sessionId);
    if (!session) { ctx.close(); return; }
    const { computerId } = session;
    Fam.store.set(STATE_PATH + computerId, '');
    el.removeAttribute('aria-labelledby');
    el.setAttribute('aria-label', 'Cache lifetime');

    const buttons = CHOICES.map(([ttl, label]) => h('button', { type: 'button', class: 'sc105-choice', dataset: { ttl }, on: { click: () => choose(ttl) } },
      Fam.icon('check', { size: 16 }), h('span', null, label)));
    const status = h('p', { class: 'sc105-status', role: 'status' });
    const note = h('p', { class: 'sc105-note' });
    ctx.body.append(h('div', { class: 'sc105' }, h('p', { class: 'sc105-title' }, 'Cache lifetime'),
      h('div', { class: 'sc105-choices', role: 'group', aria: { label: 'Cache lifetime' } }, buttons), status, note));

    function choose(ttl) {
      const live = sessionOf(sessionId);
      if (!live || currentOf(live) === ttl || Fam.store.get(STATE_PATH + computerId) === 'saving') return;
      save(computerId, ttl);
    }

    function draw() {
      const live = sessionOf(sessionId);
      if (!live) { ctx.close(); return; }
      const info = Fam.lib.system.connectionInfo(computerId);
      const current = currentOf(live);
      const state = Fam.store.get(STATE_PATH + computerId) || '';
      buttons.forEach((button) => {
        button.setAttribute('aria-pressed', String(button.dataset.ttl === current));
        button.disabled = !info.writable;
      });
      status.dataset.state = state;
      status.textContent = STATUS_TEXT[state] || '';
      note.textContent = info.writable ? 'Applies from the next request, in every session on ' + Fam.text.safe(info.name) + '.'
        : 'Needs a connection to ' + Fam.text.safe(info.name) + '.';
    }

    [STATE_PATH + computerId, 'ui.agentConfig.' + computerId, 'sessions', 'computers', 'ui.forceState', 'transcripts.' + sessionId].forEach((path) => ctx.subscribe(path, draw));
    draw();
  }

  Fam.registerScreen('SC-105', {
    title: 'Cache lifetime',
    module: 'chat',
    kind: 'sheet',
    headless: true,
    presentation: { compact: 'popover', medium: 'popover', expanded: 'popover', large: 'popover' },
    size: 'sm',
    render,
  });
}(window.Fam = window.Fam || {}));
