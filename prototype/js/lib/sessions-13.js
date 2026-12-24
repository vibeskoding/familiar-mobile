(function (Fam) {
  'use strict';
  /*
   * sessions-13: approvals indicator (H-01) and the "no approvals" line (H-13). Exposes Fam.lib.sessions.approvals. Reads only; the install
   * flow is SC-08 (US-013).
   *
   *   approvals.watch(sessionId)   -> {state: 'watching'|'not-watching'|'unknown', sentence, computerId}
   *       Whether an approval card from this session can reach the phone: the cards-and-alerts hook of the session's computer is installed
   *       (computers[].hook 'installed' or 'outdated'), missing or declined, or not read yet (no value). One sentence, shown in
   *       Details > Approvals and read by a screen reader as the row.
   *   approvals.detailRow(sessionId, {onSetUp}) -> [label, Node]   the Details row: the sentence and, only when not watching, a button
   *       "Set up approvals" (opens the consent sheet SC-08 for that computer; `onSetUp` runs first, to close the Details dialog).
   *   approvals.setUp(sessionId)   opens SC-08 for the session's computer.
   *   approvals.warns(sessionId)   -> boolean; the dot on the session's ⋮ shows only when not watching (never for unknown).
   *   approvals.noPrompts(sessionId) -> boolean; the session's mode asks for nothing (auto, bypass), so no card will come.
   *   approvals.log(sessionId) -> {note, done, fresh}   what the Approvals popup (SC-108) holds: the sentence of a mode that asks for nothing ('' in any
   *       other), the closed requests, the newest first, and how many of them the popup has not shown yet (store `ui.approvalsSeen.<sessionId>`).
   *   approvals.paths(sessionId) -> [path]   the store paths the popup and its button follow
   *   approvals.markSeen(sessionId)   the popup shows them all now
   * Complexity: O(computers + cards) per call.
   */
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.sessions = Fam.lib.sessions || {};

  const SETUP_SCREEN = 'SC-08';
  const NO_PROMPT_MODES = Object.freeze(['auto', 'bypassPermissions']);
  const WATCHING_HOOKS = Object.freeze(['installed', 'outdated']);
  const NOTE_TEXT = 'No approvals needed in this mode';
  const COPY = Object.freeze({
    label: 'Approvals',
    setUp: 'Set up approvals',
    watching: 'Watching. Approval cards from this session reach this phone.',
    notWatching: 'Not watching. Approval cards from this session cannot reach this phone; answer them in Terminal.',
    unknown: 'Not checked yet. Reading this computer’s settings.',
  });

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const computerOf = (session) => (Fam.store.get('computers') || []).find((c) => c.id === session.computerId);

  function watch(sessionId) {
    const session = sessionOf(sessionId);
    const computer = session && computerOf(session);
    const hook = computer && computer.hook;
    const computerId = computer ? computer.id : null;
    if (!hook) return { state: 'unknown', sentence: COPY.unknown, computerId };
    if (WATCHING_HOOKS.includes(hook)) return { state: 'watching', sentence: COPY.watching, computerId };
    return { state: 'not-watching', sentence: COPY.notWatching, computerId };
  }

  const warns = (sessionId) => watch(sessionId).state === 'not-watching';

  function setUp(sessionId) {
    const info = watch(sessionId);
    if (info.computerId) Fam.ui.open(SETUP_SCREEN, { computerId: info.computerId, mode: 'install' });
  }

  function detailRow(sessionId, opts) {
    const info = watch(sessionId);
    const button = info.state === 'not-watching'
      ? Fam.ui.button({ label: COPY.setUp, variant: 'tonal', onClick: () => { if (opts && opts.onSetUp) opts.onSetUp(); setUp(sessionId); } })
      : null;
    if (button) button.classList.add('sess13-setup');
    return [COPY.label, h('div', { class: 'sess13-row', dataset: { state: info.state } }, h('span', null, info.sentence), button)];
  }

  function noPrompts(sessionId) {
    const composer = Fam.lib.chat && Fam.lib.chat.composer;
    const mode = composer && composer.modes ? composer.modes.currentId(sessionId) : null;
    return NO_PROMPT_MODES.includes(mode);
  }

  const seenPath = (sessionId) => 'ui.approvalsSeen.' + sessionId;

  function log(sessionId) {
    const cards = Fam.lib.chat && Fam.lib.chat.cards;
    const done = cards ? cards.closed(sessionId) : [];
    const seen = new Set(Fam.store.get(seenPath(sessionId)) || []);
    return { note: noPrompts(sessionId) ? NOTE_TEXT : '', done, fresh: done.filter((card) => !seen.has(card.id)).length };
  }

  const paths = (sessionId) => ['sessions', 'cards', 'ui.composer.' + sessionId, seenPath(sessionId)];

  function markSeen(sessionId) {
    const info = log(sessionId);
    if (info.fresh) Fam.store.set(seenPath(sessionId), info.done.map((card) => card.id));
  }

  Fam.lib.sessions.approvals = { watch, detailRow, setUp, warns, noPrompts, log, paths, markSeen };
}(window.Fam = window.Fam || {}));
