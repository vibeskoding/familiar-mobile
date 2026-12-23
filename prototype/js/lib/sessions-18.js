(function (Fam) {
  'use strict';
  /*
   * sessions-18: setup gates before a session and the mirror of interactive TUI pages (parity batch B, H-07, US-192, DEC-162). Exposes
   * Fam.lib.sessions.gates. The card is the needs-terminal card (SC-28) named for the step; it has only the actions that need no keystroke:
   * Open Terminal and Details. The app sends nothing to the computer for these cards. A workspace-trust
   * screen that is recognised is answered in the chat instead (system-11, DEC-174); any other layout and the other gates stay here.
   *
   *   Card fields: {kind: 'needsTerminal', gate: 'trust'|'firstRun'|'apiKey'|'login'|'tui', where?: folder | page name, mirror?: string[]}
   *   gates.is(card) -> boolean;  gates.copy(card) -> {title, lead, facts: [[label, value]]}  (pure; `where` is shown with Fam.text.safe)
   *   gates.mirror(card) -> string[] | null   the read-only copy of a TUI page, drawn as plain text (never as HTML)
   *   gates.template(gate, sessionId) -> a card to hand to cards.arrive (demo data)
   *   gates.details(card)  the Details dialog of a gate card
   * Scripts: IS-18 workspace trust (recognised), IS-18u workspace trust in an unknown layout, IS-18f first run, IS-18k custom API key, IS-18l sign-in, IS-18p a TUI page (/config) mirrored read-only.
   * They act on the session on screen, or Tide UI prototype. Familiar never reads or shows a key or token (product rule).
   * Complexity: O(1) per call; the mirror is O(lines).
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.sessions = Fam.lib.sessions || {};

  const DEFAULT_SESSION = 's20';
  const GATES = Object.freeze(['trust', 'firstRun', 'apiKey', 'login', 'tui']);
  const NOTHING_SENT = 'Nothing is sent from this phone for this step.';
  const WHY = 'This step is not a prompt Familiar recognises, so it opens the Terminal instead of answering for you.';
  const ONE_KEY = 'Sends one key only after you tap a button and confirm with your fingerprint, and only if the computer still shows this prompt.';
  const ANSWERABLE_WHY = 'This prompt is one Familiar recognises.';
  const TUI_LINES = Object.freeze([
    'Config', '', '> Auto-compact              on', '  Theme                     Dark', '  Verbose output            off', '  Editor mode               normal', '', 'Enter to change · Esc to close',
  ]);

  const COPY = Object.freeze({
    trust: (where) => ({
      title: 'Workspace trust is waiting on the computer',
      lead: 'The computer asks whether you trust ' + where + '. Answer it in the Terminal; you come back to the chat after.',
      facts: [['Step', 'Workspace trust'], ['Folder', where]],
    }),
    firstRun: () => ({
      title: 'First-run setup is waiting on the computer',
      lead: 'This is the first start on that computer, and it asks a few setup questions. Answer them in the Terminal.',
      facts: [['Step', 'First run']],
    }),
    apiKey: () => ({
      title: 'The API key question is waiting on the computer',
      lead: 'The computer asks whether to use an API key it found in its environment. Answer it in the Terminal. Familiar never reads or shows the key.',
      facts: [['Step', 'Custom API key']],
    }),
    login: () => ({
      title: 'Sign-in is waiting on the computer',
      lead: 'The computer asks you to sign in. Finish it in the Terminal; Familiar never handles sign-in.',
      facts: [['Step', 'Sign-in']],
    }),
    tui: (where) => ({
      title: where + ' is open on the computer',
      lead: 'This page is open in the terminal. The lines below are a read-only copy; use the Terminal to change anything.',
      facts: [['Step', 'Interactive page'], ['Page', where]],
    }),
  });

  const is = (card) => Boolean(card) && card.kind === 'needsTerminal' && GATES.indexOf(card.gate) >= 0;

  function copy(card) {
    const where = Fam.text.safe(String(card.where === undefined || card.where === null ? '' : card.where));
    const c = COPY[card.gate](where);
    const answerable = card.kind === 'confirm';
    c.facts = c.facts.concat([['What Familiar does', answerable ? ONE_KEY : NOTHING_SENT], ['Why', answerable ? ANSWERABLE_WHY : WHY]]);
    return c;
  }

  const mirror = (card) => (card.gate === 'tui' && Array.isArray(card.mirror) ? card.mirror.map((l) => Fam.text.safe(String(l))) : null);

  function template(gate, sessionId) {
    const session = (Fam.store.get('sessions') || []).find((s) => s.id === sessionId) || {};
    const where = gate === 'trust' ? (session.cwd || '/home/dev/work') : gate === 'tui' ? 'The Config page' : undefined;
    const card = { id: Fam.id('k-gate'), sessionId, kind: 'needsTerminal', gate, where };
    if (gate === 'tui') card.mirror = TUI_LINES.slice();
    card.title = copy(card).title;
    return card;
  }

  function details(card) {
    const h = Fam.h;
    Fam.ui.sheet({ title: 'Details', body: h('dl', { class: 'fam-card__facts' }, copy(card).facts.map(([k, v]) => h('div', null, h('dt', null, k), h('dd', null, v)))) });
  }

  Fam.lib.sessions.gates = { GATES, is, copy, mirror, template, details };

  const target = () => Fam.router.selection().sessionId || DEFAULT_SESSION;
  Fam.scripts.register('IS-18', {
    title: 'Workspace trust is waiting on the computer',
    description: 'A trust prompt Familiar recognises: answered in the chat with a fingerprint.',
    run() {
      const sid = target();
      const session = (Fam.store.get('sessions') || []).find((s) => s.id === sid);
      const confirmations = Fam.lib.system.confirmations;
      confirmations.present(sid, confirmations.sample('trust', { subject: session.cwd }));
    },
  });
  [['IS-18u', 'trust', 'Workspace trust is waiting on the computer (unknown layout)'], ['IS-18f', 'firstRun', 'First-run setup is waiting on the computer'],
    ['IS-18k', 'apiKey', 'The API key question is waiting on the computer'], ['IS-18l', 'login', 'Sign-in is waiting on the computer'],
    ['IS-18p', 'tui', 'An interactive page (Config) is open on the computer (read-only copy)']].forEach(([id, gate, title]) => {
    Fam.scripts.register(id, {
      title, description: 'A needs-terminal card named for the step, with Open Terminal and Details only; nothing is sent from the phone.',
      run() { Fam.lib.chat.cards.arrive(template(gate, target())); },
    });
  });
}(window.Fam = window.Fam || {}));
