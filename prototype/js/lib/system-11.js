(function (Fam) {
  'use strict';
  /*
   * system-11: prompts the CLI shows on the computer, answered from the chat (option B, DEC-174; US-205, US-206). Exposes
   * Fam.lib.system.confirmations and registers the card kind 'confirm'.
   *
   * Security rules, all held here:
   *   1. Only a RECOGNISED prompt has buttons: a screen of a CLI version on the signed list whose bottom rows are exactly one of the kinds below.
   *      Anything else gets the "Open Terminal" card and no key is ever sent.
   *   2. Nothing is sent without a tap on a button and a biometric.
   *   3. The screen is read again right before the key; a prompt that changed or left sends nothing.
   *   4. One key: the number of the option that carries the tapped label in that last read. Never a bare Enter, never typed text.
   *   5. No button grants more than once ("don't ask again", "all future servers") or needs typing: those stay in the Terminal.
   *   6. No button while another request of the session is open, while offline, or with "Answer in chat" off.
   * A permission, plan or question prompt also needs the transcript's one unresolved call, and the screen must show exactly that call; the card shows
   * the call, not the screen. The layouts are placeholders until SPK-56 records the real ones: the shipped table holds recorded screens only.
   *
   *   confirmations.recognise(screen, version) -> {prompt, subject, input, options:[{n,label}], offered:[label]} | null
   *       screen = {rows: [string], call?: {tool, input}} (the computer's terminal, bottom aligned). O(total row length).
   *   confirmations.observe(sessionId)  the host reports the session's state: makes, replaces or closes the card. Sends nothing.
   *   confirmations.answer(cardId, label) -> Promise<boolean>   the only route to a key.
   *   confirmations.present(sessionId, screen)  demo and tests: the computer shows `screen` and reports the session as waiting.
   *   confirmations.sample(prompt, over) -> screen
   * Store: ui.screen.<sid> = the simulated terminal of the computer; ui.keys.<sid> = every key sent to it.
   */
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};
  const cards = Fam.lib.chat.cards;

  /** CLI versions whose prompt screens are recorded and pass the contract run. Placeholder values until SPK-56. */
  const SIGNED_VERSIONS = Object.freeze(['2.4.0', '2.4.1']);
  const DIALOG_WAIT = 'dialog open';
  const DIALOG_TITLE = 'A dialog is open on the computer';
  const NOTHING_SENT = 'Nothing was sent.';
  const CHANGED = 'This prompt changed. ' + NOTHING_SENT;
  const GONE = 'No longer waiting. ' + NOTHING_SENT;
  const SEVERAL = 'More than one request is open, so no button answers this one. Answer in Terminal.';
  const TERMINAL_ONLY = 'Other choices of this prompt are only in the Terminal.';

  const RULE = /^─{8,}$/;
  const OPTION = /^(?:❯ )?([1-9])\. (.+)$/;
  const BAR = '│ ';
  const QUESTION_FREE = 'Type something else';
  // A rendered terminal row holds no control character: one that does is not a screen, and nothing is read from it.
  const CONTROL = /[\u0000-\u001F\u007F-\u009F]/;

  /** Strips ASCII spaces only: what is left is shown verbatim, so no other character may be dropped. O(length). */
  function strip(row) {
    const text = String(row);
    let from = 0;
    let to = text.length;
    while (from < to && text[from] === ' ') from += 1;
    while (to > from && text[to - 1] === ' ') to -= 1;
    return text.slice(from, to);
  }

  const same = (a, b) => a.length === b.length && a.every((x, i) => x === b[i]);
  const linesOf = (text) => String(text === undefined || text === null ? '' : text).split('\n').map(strip).filter(Boolean);
  const after = (row, prefix) => (row && row.startsWith(prefix) && row.length > prefix.length ? row.slice(prefix.length) : null);

  // Each kind: the exact footer; `head(rows, call)` reads the rows between the rule and the options into {subject, input} or null;
  // `labels(found, call)` the exact option labels; `offered(found, call)` those that get a button, the refusal first.
  const KINDS = Object.freeze({
    trust: {
      footer: 'Enter to confirm · Esc to exit',
      head: (rows) => (rows.length === 2 && rows[0] === 'Do you trust the files in this folder?' ? { subject: rows[1] } : null),
      labels: () => ['Yes, proceed', 'No, exit'],
      offered: () => ['No, exit', 'Yes, proceed'],
    },
    mcp: {
      footer: 'Enter to confirm · Esc to cancel',
      head: (rows) => {
        const name = rows.length === 2 && rows[0] === 'New MCP server found in this project' ? after(rows[1], 'Server: ') : null;
        return name === null ? null : { subject: name };
      },
      labels: () => ['Use this and all future MCP servers in this project', 'Use this MCP server', 'Continue without using this MCP server'],
      offered: () => ['Continue without using this MCP server', 'Use this MCP server'],
    },
    network: {
      footer: 'Esc to cancel',
      head: (rows) => {
        const ok = rows.length === 3 && rows[0] === 'Network request outside of sandbox' && rows[2] === 'Do you want to allow this connection?';
        const host = ok ? after(rows[1], 'Host: ') : null;
        return host === null ? null : { subject: host };
      },
      labels: (found) => ['Yes', 'Yes, and don’t ask again for ' + found.subject, 'No'],
      offered: () => ['No', 'Yes'],
    },
    permission: {
      footer: 'Tab to amend · Esc to cancel',
      head: (rows, call) => {
        if (!call || call.tool !== 'Bash' || rows.length < 3 || rows[0] !== 'Bash command' || rows[rows.length - 1] !== 'Do you want to proceed?') return null;
        const command = linesOf(call.input && call.input.command);
        const body = rows.slice(1, -1);
        if (!command.length || !same(body, command.map((line) => BAR + line))) return null;
        return { subject: command.join('\n'), input: String(call.input.command) };
      },
      labels: (found, call, seen) => (seen.length >= 2 && seen[0] === 'Yes' && seen[seen.length - 1] === 'No' && seen.slice(1, -1).every((l) => l.startsWith('Yes, ')) ? seen : []),
      offered: () => ['No', 'Yes'],
    },
    plan: {
      footer: 'Esc to cancel',
      head: (rows, call) => {
        const plan = call && call.tool === 'ExitPlanMode' && call.input ? String(call.input.plan || '') : '';
        const first = linesOf(plan)[0];
        const ok = first && rows.length === 3 && rows[0] === 'Here is the plan:' && rows[1] === first && rows[2] === 'Would you like to proceed?';
        return ok ? { subject: first, input: plan } : null;
      },
      labels: () => ['Yes, and use auto mode', 'Yes, manually approve edits', 'Tell Claude what to change'],
      offered: () => ['Yes, and use auto mode', 'Yes, manually approve edits'],
    },
    question: {
      footer: '↑/↓ to navigate · Enter to select · Esc to cancel',
      head: (rows, call) => {
        const asked = call && call.tool === 'AskUserQuestion' && call.input ? strip(call.input.question || '') : '';
        return asked && rows.length === 1 && rows[0] === asked ? { subject: asked } : null;
      },
      labels: (found, call) => (Array.isArray(call.input.options) ? call.input.options.map(strip).concat(QUESTION_FREE) : []),
      offered: (found, call) => call.input.options.map(strip),
    },
  });

  /** `[{n, label}]` of the option rows that end at `end`, numbered 1..k without a gap, and the index of the first; or null. O(k). */
  function optionsAbove(rows, end) {
    let from = end;
    while (from > 0 && OPTION.test(rows[from - 1])) from -= 1;
    const options = [];
    for (let i = from; i < end; i += 1) {
      const found = OPTION.exec(rows[i]);
      if (Number(found[1]) !== options.length + 1) return null;
      options.push({ n: options.length + 1, label: found[2] });
    }
    return options.length >= 2 ? { options, from } : null;
  }

  function matchKind(prompt, rows, call) {
    const kind = KINDS[prompt];
    if (rows[rows.length - 1] !== kind.footer) return null;
    const list = optionsAbove(rows, rows.length - 1);
    if (!list) return null;
    let rule = list.from - 1;
    while (rule >= 0 && !RULE.test(rows[rule])) rule -= 1;
    if (rule < 0) return null;
    const found = kind.head(rows.slice(rule + 1, list.from), call);
    if (!found) return null;
    const seen = list.options.map((o) => o.label);
    if (!same(seen, kind.labels(found, call, seen))) return null;
    const offered = kind.offered(found, call);
    // A label carried by two options cannot say which key it is.
    if (offered.some((label) => seen.indexOf(label) !== seen.lastIndexOf(label))) return null;
    return { prompt, subject: found.subject, input: found.input === undefined ? found.subject : found.input, options: list.options, offered };
  }

  /** The one kind the bottom of the screen is, or null: an unknown version, layout or text is never guessed. O(total row length x kinds). */
  function recognise(screen, version) {
    if (!screen || !Array.isArray(screen.rows) || !SIGNED_VERSIONS.includes(version)) return null;
    const rows = screen.rows.map(strip).filter(Boolean);
    if (rows.length < 4 || rows.some((row) => CONTROL.test(row))) return null;
    const found = Object.keys(KINDS).map((prompt) => matchKind(prompt, rows, screen.call)).filter(Boolean);
    return found.length === 1 ? found[0] : null;
  }

  // ---- the session, its screen and its card -----------------------------------------------------------------------

  const screenPath = (sid) => 'ui.screen.' + sid;
  const keysPath = (sid) => 'ui.keys.' + sid;
  const sessionOf = (sid) => (Fam.store.get('sessions') || []).find((s) => s.id === sid) || null;
  const computerOf = (session) => (Fam.store.get('computers') || []).find((c) => c.id === session.computerId) || null;
  const isWaiting = (session) => session.status === 'waiting' || Boolean(session.waitingFor);
  const writable = (computerId) => {
    const info = Fam.lib.system.connectionInfo;
    return info ? info(computerId).writable !== false : true;
  };

  function readPrompt(sid) {
    const session = sessionOf(sid);
    const computer = session && computerOf(session);
    if (!computer || !isWaiting(session)) return null;
    const screen = Fam.store.get(screenPath(sid));
    const found = recognise(screen, computer.claudeVersion);
    // The fingerprint binds a card to one prompt: any change of version, kind, subject, input or option makes another.
    return found ? Object.assign(found, { version: computer.claudeVersion, fingerprint: JSON.stringify([sid, computer.claudeVersion, found.prompt, found.subject, found.input, found.options]) }) : null;
  }

  const TITLES = Object.freeze({
    trust: 'Trust this folder?', mcp: 'Use a new MCP server?', network: 'Allow a network connection?',
    permission: 'Permission prompt on the computer', plan: 'Plan approval on the computer', question: 'Question on the computer',
  });

  function cardOf(sid, found) {
    return {
      id: Fam.id('k-confirm'), sessionId: sid, kind: 'confirm', prompt: found.prompt, gate: found.prompt === 'trust' ? 'trust' : undefined,
      where: found.prompt === 'trust' ? found.subject : undefined,
      title: found.prompt === 'question' ? found.subject : TITLES[found.prompt],
      subject: found.subject, input: found.input, options: found.offered, all: found.options.map((o) => o.label), fingerprint: found.fingerprint,
    };
  }

  // The card of a prompt that took the place of another one says that nothing was sent to the old one.
  function arriveChanged(sid, found) {
    const next = cardOf(sid, found);
    cards.arrive(next);
    cards.patchDraft(next.id, 'view', { note: CHANGED });
    Fam.a11y.announce(CHANGED, 'assertive');
  }

  const isDialog = (card) => card.kind === 'confirm' || (card.kind === 'needsTerminal' && Boolean(card.dialog));

  /**
   * The host reports the session's state. A recognised prompt gets a card; a dialog that is not recognised (or a waiting session whose computer has
   * no hook) gets the Open Terminal card; a hook card, being the better one, is never doubled, so with the hook installed a permission, plan or
   * question prompt gets none here. A dialog that left closes its card. A tap already on its way keeps its card: `deliver` checks. Sends nothing.
   */
  function observe(sid) {
    const session = sessionOf(sid);
    if (!session) return;
    const all = cards.forSession(sid);
    if (all.some((c) => isDialog(c) && cards.statusOf(c) === cards.STATUS.SENDING)) return;
    const open = all.filter((c) => cards.statusOf(c) === cards.STATUS.PENDING || cards.statusOf(c) === cards.STATUS.FAILED);
    if (!isWaiting(session)) {
      open.filter(isDialog).forEach((card) => cards.answerOnComputer(card.id));
      return;
    }
    if (open.some((card) => !isDialog(card))) return;
    const hooked = Fam.lib.sessions.approvals.watch(sid).state !== 'not-watching';
    const found = readPrompt(sid);
    if (found && !(hooked && HOOKABLE.includes(found.prompt))) {
      if (open.some((card) => card.kind === 'confirm' && card.fingerprint === found.fingerprint)) return;
      const replaced = open.some((card) => card.kind === 'confirm');
      open.forEach((card) => cards.supersede(card.id));
      if (replaced) arriveChanged(sid, found); else cards.arrive(cardOf(sid, found));
      return;
    }
    open.filter((card) => card.kind === 'confirm').forEach((card) => cards.supersede(card.id));
    if ((session.waitingFor === DIALOG_WAIT || !hooked) && !cards.pending(sid).length) {
      cards.arrive({ id: Fam.id('k-dialog'), sessionId: sid, kind: 'needsTerminal', dialog: true, title: DIALOG_TITLE });
    }
  }

  // ---- answering ---------------------------------------------------------------------------------------------------

  const others = (card) => cards.pending(card.sessionId).filter((c) => c.id !== card.id);
  const connected = (card) => { const s = sessionOf(card.sessionId); return Boolean(s) && writable(s.computerId); };

  /** A tap on an offered label: biometric first; the key goes out in `deliver`. Resolves true when the confirmation passed. */
  function answer(cardId, label) {
    const card = cards.find(cardId);
    if (!card || card.kind !== 'confirm' || !card.options.includes(label) || others(card).length || !connected(card)) return Promise.resolve(false);
    const what = label + ': ' + cards.escapeText(card.subject) + ' on ' + cards.computerName(card);
    return cards.signedSend(cardId, what, { decision: cards.DECISION.ANSWER, label });
  }

  /** The atomic point: read the screen again, and only the same prompt gets one key, the number its tapped label has now. */
  function deliver(card) {
    const label = card.outgoing.label;
    const found = readPrompt(card.sessionId);
    // No connection, or another request arrived meanwhile: nothing is written and the card reads "Not sent".
    if (!connected(card) || others(card).length) return false;
    if (!found) {
      cards.supersede(card.id);
      Fam.ui.toast({ text: GONE });
      Fam.a11y.announce(GONE, 'assertive');
      return false;
    }
    if (found.fingerprint !== card.fingerprint) {
      cards.supersede(card.id);
      arriveChanged(card.sessionId, found);
      return false;
    }
    const option = found.options.find((o) => o.label === label);
    Fam.store.batch(() => {
      Fam.store.append(keysPath(card.sessionId), String(option.n));
      Fam.store.set(screenPath(card.sessionId), null);
    });
    return true;
  }

  // ---- card --------------------------------------------------------------------------------------------------------

  const INPUT_LABEL = Object.freeze({
    trust: 'Folder, verbatim', mcp: 'Server name, verbatim', network: 'Host, verbatim', permission: 'Command, verbatim', plan: 'Plan, verbatim', question: 'Question, verbatim',
  });
  const LEAD = Object.freeze({
    trust: 'The computer asks whether you trust this folder. A trusted folder’s settings can run commands on the computer, and the computer remembers the choice.',
    mcp: 'A server set up in this project wants to start. It runs as a program on the computer, and the computer remembers the choice for this project.',
    network: 'A sandboxed command wants to reach a host outside the sandbox.',
    permission: 'The computer asks before it runs this command.',
    plan: 'The computer asks you to approve this plan.',
    question: 'The computer asks a question.',
  });
  // Prompts a hook card would have carried, had the hook package been installed.
  const HOOKABLE = Object.freeze(['permission', 'plan', 'question']);

  /** Why there is no full card, with the way to get one; null when the computer's hook is installed. */
  function setupNote(card) {
    const approvals = Fam.lib.sessions.approvals;
    if (approvals.watch(card.sessionId).state !== 'not-watching') return null;
    const button = Fam.ui.button({ label: 'Set up cards', variant: 'tonal', onClick: () => approvals.setUp(card.sessionId) });
    return h('div', { class: 'fam-card__setup' },
      h('p', { class: 'fam-card__text' }, 'Cards are not set up on ' + cards.computerName(card) + ', so approvals, questions and plans wait in the Terminal.'),
      cards.keyed(button, 'setup'));
  }

  function body(card, api) {
    const view = api.view();
    return h('div', { class: 'fam-card__stack' },
      h('p', { class: 'fam-card__lead' }, LEAD[card.prompt]),
      cards.commandView(card.input, {
        limit: cards.INLINE_MAX_LINES, expanded: view.showAll, label: INPUT_LABEL[card.prompt], onToggle: () => api.setView({ showAll: !view.showAll }),
      }),
      card.all.length > card.options.length ? h('p', { class: 'fam-card__agent' }, TERMINAL_ONLY) : null,
      HOOKABLE.includes(card.prompt) ? setupNote(card) : null);
  }

  const openTerminal = (card, variant) => cards.keyed(Fam.ui.button({ label: 'Open Terminal', icon: 'terminal', variant: variant || 'text', onClick: () => cards.openTerminal(card) }), 'terminal');

  function answerButtons(card, api) {
    const offline = !connected(card);
    const specs = card.options.map((label, i) => ({ label: cards.escapeText(label), key: 'option-' + i, disabled: offline, onClick: () => cards.gated(api, card.id, () => answer(card.id, label)) }));
    if (specs.length === 2) return [cards.decisionPair(specs[0], specs[1])];
    return [h('div', { class: 'fam-card__options' }, specs.map((spec) => {
      const button = Fam.ui.button({ label: spec.label, variant: 'outline', disabled: spec.disabled, onClick: spec.onClick });
      button.dataset.noAutoIcon = '';
      return cards.keyed(button, spec.key);
    }))];
  }

  function actions(card, api) {
    if (others(card).length) return [h('p', { class: 'fam-card__note', role: 'status' }, SEVERAL), cards.buttonRow(openTerminal(card, 'filled'))];
    const row = [openTerminal(card)];
    if (card.gate) row.push(cards.keyed(Fam.ui.button({ label: 'Details', variant: 'text', onClick: () => Fam.lib.sessions.gates.details(card) }), 'details-gate'));
    const offline = connected(card) ? [] : [h('p', { class: 'fam-card__note', role: 'status' }, 'Connect to ' + cards.computerName(card) + ' to answer.')];
    return cards.withNote(api, offline.concat(answerButtons(card, api), cards.buttonRow(...row)));
  }

  cards.registerKind('confirm', {
    icon: 'shield', title: (card) => cards.escapeText(card.title), body, actions, deliver, retry: (card) => answer(card.id, card.outgoing.label), exclusive: true,
  });

  // ---- demo data ----------------------------------------------------------------------------------------------------

  const rule = '────────────────────────';
  const numbered = (labels) => labels.map((label, i) => (i ? '  ' : '❯ ') + (i + 1) + '. ' + label);
  const screenOf = (prompt, head, labels, call) => ({ rows: ['  earlier output of the session', rule].concat(head, numbered(labels), [KINDS[prompt].footer]), call: call || null });
  const DEMO = Object.freeze({
    trust: { subject: '/home/dev/work/atlas-web' },
    mcp: { subject: 'postgres-readonly' },
    network: { subject: 'registry.example.invalid' },
    permission: { command: 'rm -rf ./dist && npm run build' },
    plan: { plan: '# Cache the session list\n\n1. Add a store.\n2. Read it first.' },
    question: { question: 'Which port should the server use?', options: ['3000', '8080'] },
  });

  function sample(prompt, over) {
    const d = Object.assign({}, DEMO[prompt], over);
    const labels = (found, call, seen) => KINDS[prompt].labels(found, call, seen);
    if (prompt === 'trust') return screenOf(prompt, ['Do you trust the files in this folder?', d.subject], labels(d));
    if (prompt === 'mcp') return screenOf(prompt, ['New MCP server found in this project', 'Server: ' + d.subject], labels(d));
    if (prompt === 'network') return screenOf(prompt, ['Network request outside of sandbox', 'Host: ' + d.subject, 'Do you want to allow this connection?'], labels(d));
    if (prompt === 'permission') {
      return screenOf(prompt, ['Bash command'].concat(linesOf(d.command).map((l) => BAR + l), 'Do you want to proceed?'), ['Yes', 'Yes, and don’t ask again for this command', 'No'],
        { tool: 'Bash', input: { command: d.command } });
    }
    if (prompt === 'plan') return screenOf(prompt, ['Here is the plan:', linesOf(d.plan)[0], 'Would you like to proceed?'], labels(d), { tool: 'ExitPlanMode', input: { plan: d.plan } });
    const call = { tool: 'AskUserQuestion', input: { question: d.question, options: d.options } };
    return screenOf(prompt, [d.question], labels(d, call), call);
  }

  function present(sid, screen, waitingFor) {
    Fam.store.batch(() => {
      Fam.store.set(screenPath(sid), screen);
      Fam.store.patchById('sessions', sid, { status: 'waiting', waitingFor: waitingFor || DIALOG_WAIT });
    });
    observe(sid);
  }

  Fam.lib.system.confirmations = { SIGNED_VERSIONS, recognise, observe, answer, present, sample, setupNote, screenPath, keysPath };

  // ---- scripts ------------------------------------------------------------------------------------------------------

  const DEFAULT_SESSION = 's05';
  const target = () => Fam.router.selection().sessionId || DEFAULT_SESSION;
  const scripted = (id, title, description, run) => Fam.scripts.register(id, { title, description, run() { run(target()); } });
  const RECOGNISED = 'A recognised prompt: the card shows the real name verbatim, one button per choice and a fingerprint.';
  scripted('IS-21', 'A sub-agent asks for permission', 'A permission card that names the sub-agent "Write the fix".', (sid) => {
    cards.arrive({ id: Fam.id('k-sub'), sessionId: sid, kind: 'permission', tool: 'Bash', agent: 'Write the fix', input: 'npx vitest run src/auth', description: 'Run the auth tests', hints: [] });
  });
  scripted('IS-22', 'The computer asks to use a new MCP server', RECOGNISED, (sid) => present(sid, sample('mcp')));
  scripted('IS-23', 'A sandboxed command wants a network connection', RECOGNISED, (sid) => present(sid, sample('network')));
  scripted('IS-24', 'A dialog Familiar does not recognise is open', 'The card says to answer in the Terminal; no button sends anything.',
    (sid) => present(sid, { rows: [rule, 'Pick an output style', '❯ 1. Default', '  2. Explanatory', 'Enter to confirm · Esc to cancel'] }));
  scripted('IS-25', 'A permission prompt on a computer without the hook package', 'The cards were declined on the computer: the card reads the prompt, and offers Set up cards.', (sid) => {
    const session = sessionOf(sid);
    Fam.store.patchById('computers', session.computerId, { hook: 'declined' });
    present(sid, sample('permission'), 'permission prompt');
  });
}(window.Fam = window.Fam || {}));
