(function (Fam) {
  'use strict';
  // chat-03 (owner b08-cards): card frame and lifecycle, shared by SC-24 (permission), SC-26 (question),
  // SC-27 (plan), SC-28 (needs terminal) and system-11 (a CLI prompt, kind 'confirm'). Exposes Fam.lib.chat.cards. Call it at render or click time.
  //
  // An answered or closed card leaves the chat: its call stays there as a tool row (shownEntries), its outcome in the Approvals popup (SC-108, sessions-13).
  // Answering never moves the focus to another card: it goes to the message box, and a held key, a second tap, and a press just after
  // the cards changed press nothing (dropHeldKey, dropStrayPress).
  // Lifecycle: pending -> sending -> answeredHere | failed -> (retry) sending ...
  //            pending -> answeredOnComputer | expired | superseded   (panel, scripts, terminal)
  // Rules held here, once, for every kind: Allow, Submit and Approve need the biometric every time, as does feedback on a plan (US-037.3); a plain
  // Deny or "Keep planning" never does; nothing from a notification carries a message; no "Always allow". With "Answer in chat" off (on by default)
  // no card answers. A kind may give deliver(card) -> true to do its own write at the last moment, and retry(card) instead of a blind resend.
  const h = Fam.h;
  const chat = (Fam.lib.chat = Fam.lib.chat || {});

  const STATUS = Object.freeze({
    PENDING: 'pending', SENDING: 'sending', ANSWERED: 'answeredHere', COMPUTER: 'answeredOnComputer',
    EXPIRED: 'expired', SUPERSEDED: 'superseded', FAILED: 'failed', QUEUED: 'queued',
  });
  const CLOSED = new Set([STATUS.ANSWERED, STATUS.COMPUTER, STATUS.EXPIRED, STATUS.SUPERSEDED]);
  const STATUS_ALIAS = Object.freeze({ answered: STATUS.ANSWERED });
  const KIND = Object.freeze({ PERMISSION: 'permission', QUESTION: 'question', PLAN: 'plan', NEEDS_TERMINAL: 'needsTerminal', CONFIRM: 'confirm' });
  const DECISION = Object.freeze({ ALLOW: 'allow', DENY: 'deny', ANSWER: 'answer', APPROVE: 'approve', KEEP_PLANNING: 'keepPlanning', SKIP: 'skip' });
  const VIA = Object.freeze({ APP: 'app', NOTIFICATION: 'notification', TERMINAL: 'terminal' });
  const VARIANT = Object.freeze({ INLINE: 'inline', DETAIL: 'detail' });

  const SENDING_MS = 400;
  const INLINE_MAX_LINES = 6;
  const SUMMARY_MAX_CHARS = 60;
  const DETAIL_SCREEN = Object.freeze({ permission: 'SC-24', plan: 'SC-27' });
  const WAITING_FOR = Object.freeze({ permission: 'permission', question: 'question', plan: 'plan', needsTerminal: 'terminal', confirm: 'dialog open' });
  const HISTORY_DECISION = Object.freeze({ allow: 'allowed', deny: 'denied', answer: 'answered', approve: 'answered', keepPlanning: 'denied', skip: 'denied' });
  const ANSWER_ICON = Object.freeze({ allow: 'check', deny: 'circle-slash', answer: 'comment', approve: 'check', keepPlanning: 'comment', skip: 'circle-slash' });
  const TITLE_KEY = 'data-card-title';
  const APPROVAL_CAP = 10000;
  const LOG_REASON_CHARS = 1024; // the log copy of a deny reason only (DEC-150, L-13): the full text always goes to the session
  const ELLIPSIS = '\u2026';
  const SHOW_LATER_PATH = 'ui.showLater';
  const RULE_SCOPE = 'This session only';
  // A command is saved as a rule only when it is one plain command: no chaining, pipes, redirects or substitution.
  const COMPOUND = /[;&|`$<>(){}\\\n\r]/;
  const FAIL_NEXT_PATH = 'ui.cardsFailNext';
  const ANSWER_SETTING = 'settings.answerInChat';
  const CHAT_OFF = 'Answering in chat is off. Answer in Terminal.';

  // ---- store access ---------------------------------------------------------------------------------------------
  const allCards = () => Fam.store.get('cards') || [];
  const find = (id) => allCards().find((c) => c.id === id) || null;
  const forSession = (sessionId) => allCards().filter((c) => c.sessionId === sessionId);
  const statusOf = (card) => STATUS_ALIAS[card.status] || card.status || STATUS.PENDING;
  const pending = (sessionId) => forSession(sessionId).filter((c) => statusOf(c) === STATUS.PENDING);
  const isOpenStatus = (status) => status === STATUS.PENDING || status === STATUS.FAILED;
  /** Over: answered here or elsewhere, timed out or no longer needed. A queued card has not arrived yet. */
  const isClosed = (card) => CLOSED.has(statusOf(card));
  const closedAt = (card) => answerTime(card) || card.closedAt || card.arrivedAt || 0;
  const answerTime = (card) => (card.answer && card.answer.at) || card.answeredAt;
  /** The requests of a session that need nothing more, the newest first. O(cards + n log n). */
  const closed = (sessionId) => forSession(sessionId).filter(isClosed).sort((a, b) => closedAt(b) - closedAt(a));

  function sessionOf(card) { return (Fam.store.get('sessions') || []).find((s) => s.id === card.sessionId) || null; }
  function computerOf(card) {
    const session = sessionOf(card);
    return session ? (Fam.store.get('computers') || []).find((c) => c.id === session.computerId) || null : null;
  }
  function projectOf(card) {
    const session = sessionOf(card);
    return session ? (Fam.store.get('projects') || []).find((p) => p.id === session.projectId) || null : null;
  }
  const sessionTitle = (card) => { const s = sessionOf(card); return s ? Fam.text.safe(s.name || s.title || '') : ''; };
  const computerName = (card) => { const c = computerOf(card); return c ? c.name : 'your computer'; };
  const projectName = (card) => {
    const p = projectOf(card);
    return p ? (p.alias && p.alias !== '—' ? p.alias : Fam.path.basename(p.path)) : '';
  };

  function patchCard(card, partial) {
    Fam.store.patchById('cards', card.id, partial);
    Fam.bus.emit('chat:card:changed', { cardId: card.id, sessionId: card.sessionId, status: statusOf(find(card.id)) });
  }

  // ---- verbatim text with control and bidi characters made visible --------------------------------------------
  // The hidden characters are the shared set of Fam.text; a card writes them as \u202E or \u{E0041}. The carriage return of a Windows line end is
  // shown here too: what is approved is shown character for character.
  const escapeOf = (char) => (char.codePointAt(0) > 0xFFFF ? '\\u{' + Fam.text.hexOf(char) + '}' : '\\u' + Fam.text.hexOf(char));
  const segments = (text) => Fam.text.pieces(text).map((s) => (s.hidden === undefined ? s : { hidden: escapeOf(s.hidden) }));
  const escapeText = (text) => segments(text).map((s) => (s.hidden !== undefined ? s.hidden : s.text)).join('');
  const hiddenCount = (text) => segments(text).filter((s) => s.hidden !== undefined).length;
  /** A text on one line: its first line, cut at `max` characters, and how many lines were left out. Nothing goes missing without a mark. */
  function headLine(text, max) {
    const lines = Fam.text.trimEndLines(text).split('\n');
    const first = escapeText(lines[0]);
    return (max ? Fam.text.truncate(first, max) : first) + (lines.length > 1 ? ' … +' + Fam.format.count(lines.length - 1, 'line') : '');
  }
  const visible = (text) => segments(text).map((s) => (s.hidden !== undefined ? h('span', { class: 'fam-card__esc' }, s.hidden) : s.text));

  // The verbatim input block: monospace, wrapped, focusable so a keyboard user can scroll it. Inline cards show
  // up to INLINE_MAX_LINES lines and a "Show all n lines" toggle; the detail view never truncates.
  function commandView(text, opts) {
    const lines = String(text).split('\n');
    const collapsed = lines.length > opts.limit && !opts.expanded;
    const shown = collapsed ? lines.slice(0, opts.limit) : lines;
    const hidden = hiddenCount(text);
    const pre = h('pre', {
      class: 'fam-card__code', tabindex: 0, role: 'region', dataset: { cardFocus: '' }, aria: { label: opts.label },
    }, visible(shown.join('\n')));
    const note = hidden ? h('p', { class: 'fam-card__warn' }, Fam.icon('warning'),
      h('span', 'Contains ' + Fam.format.count(hidden, 'hidden character') + ', shown as escapes')) : null;
    const toggle = lines.length > opts.limit ? keyed(Fam.ui.button({
      label: collapsed ? 'Show all ' + lines.length + ' lines' : 'Show fewer', variant: 'text', onClick: opts.onToggle,
    }), 'lines') : null;
    if (toggle) toggle.setAttribute('aria-expanded', String(!collapsed));
    return h('div', { class: 'fam-card__input' }, pre, note, toggle);
  }

  // Agent-written text is untrusted: shown with the label, never as markup.
  function agentNote(text) {
    return h('p', { class: 'fam-card__agent' }, h('span', { class: 'fam-card__label' }, 'Written by the agent: '), visible(text));
  }

  const keyed = (el, key) => { el.dataset.cardKey = key; return el; };

  // A 36 dp single-line field whose placeholder is its label (no separate visible label, no textarea).
  function lineField(o) {
    const input = h('input', {
      type: 'text', class: 'fam-card__line', value: o.value || '', placeholder: o.label, autocomplete: 'off', aria: { label: o.ariaLabel || o.label },
      on: { input: () => { if (o.onInput) o.onInput(input.value); }, keydown: (e) => { if (e.key === 'Enter' && o.onSubmit) { e.preventDefault(); o.onSubmit(input.value); } } },
    });
    return { el: input, input, value: () => input.value };
  }

  // ---- shared pieces for kind action rows ------------------------------------------------------------------------
  const NOT_CONFIRMED = 'Not confirmed. Nothing was sent.';
  const buttonRow = (...buttons) => h('div', { class: 'fam-card__buttons' }, buttons);
  // The decision pair of an action card (Deny / Allow once, Skip / Submit, Keep planning / Approve, Cancel / Send, Cancel / Always allow): ONE
  // component so the two buttons always match (owner feedback 2026-12-22): text only, no icon on either, the same height, font, radius and width;
  // only the variant tells them apart (secondary: outline, primary: filled, or danger for a destructive primary). Each spec: {label, key, onClick,
  // disabled?, variant?, autofocus?}. Reused by the inline card, the detail pane, SC-25 and every card kind.
  function decisionPair(secondary, primary) {
    const make = (b, variant) => {
      const button = Fam.ui.button({ label: b.label, variant: b.variant || variant, disabled: b.disabled, autofocus: b.autofocus, onClick: b.onClick });
      button.dataset.noAutoIcon = '';
      return b.key ? keyed(button, b.key) : button;
    };
    return h('div', { class: 'fam-card__buttons fam-decision' }, make(secondary, 'outline'), make(primary, 'filled'));
  }
  const withNote = (api, nodes) => {
    const note = api.view().note;
    return note ? [h('p', { class: 'fam-card__note', role: 'status' }, note)].concat(nodes) : nodes;
  };
  // Runs a biometric-gated action; when it was not confirmed the card stays pending and says so.
  async function gated(api, cardId, run) {
    const sent = await run();
    const card = find(cardId);
    if (!sent && card && statusOf(card) === STATUS.PENDING) {
      api.setView({ note: NOT_CONFIRMED });
      api.ctx.announce(NOT_CONFIRMED, 'polite');
    }
  }

  // ---- small formatters -----------------------------------------------------------------------------------------
  function offsetLabel() {
    const total = Fam.config.tzOffsetMin;
    const abs = Math.abs(total);
    const pad = (n) => String(n).padStart(2, '0');
    return (total < 0 ? '-' : '+') + pad(Math.floor(abs / 60)) + ':' + pad(abs % 60);
  }
  const stamp = (ts) => Fam.format.dateTime(ts) + ' ' + offsetLabel();

  const askedBy = (card) => (card.agent ? 'From sub-agent ' + escapeText(card.agent) : '');

  function summary(card) {
    const by = askedBy(card);
    return ask(card) + (by ? ' ' + by : '');
  }

  function ask(card) {
    const kind = card.kind;
    if (kind === KIND.PERMISSION) return 'Allow `' + headLine(card.input || '', SUMMARY_MAX_CHARS) + '`?';
    if (kind === KIND.QUESTION) return 'Answer: ' + Fam.text.truncate(escapeText(card.question || ''), SUMMARY_MAX_CHARS);
    if (kind === KIND.PLAN) return 'Review the plan: ' + escapeText(card.title || 'plan');
    if (kind === KIND.CONFIRM) return 'Answer the prompt: ' + escapeText(card.title || '');
    return 'Open the Terminal: ' + escapeText(card.title || 'needs your input');
  }

  // ---- answer text for the status line ---------------------------------------------------------------------------
  const ANSWER_TEXT = Object.freeze({
    allow: (a, t) => 'Allowed by you at ' + t + (a.rule ? '. Always allowed in this session: ' + a.rule : ''),
    deny: (a, t) => 'Denied by you at ' + t + (a.reason ? '. Reason: ' + a.reason : ''),
    answer: (a, t) => 'Answered here at ' + t + (a.label ? ': ' + a.label : ''),
    skip: (a, t) => 'Skipped by you at ' + t,
    approve: (a, t) => 'Answered here at ' + t + ': plan approved' + (a.modeLabel ? ' (' + a.modeLabel + ')' : ''),
    keepPlanning: (a, t) => (a.reason ? 'Feedback sent at ' + t + ': ' + a.reason : 'Sent back for more planning at ' + t),
  });

  // The terminal builder may store the answer as a plain label with answeredVia/answeredAt on the card.
  function answerOf(card) {
    const a = card.answer;
    if (a && typeof a === 'object') return a;
    return { decision: DECISION.ANSWER, label: a || '', at: card.answeredAt || Fam.clock.now(), via: card.answeredVia || VIA.APP };
  }

  function answerLine(card) {
    const a = answerOf(card);
    const time = Fam.format.time(a.at);
    let text;
    if (a.via === VIA.TERMINAL) text = 'Answered in the terminal on this phone';
    else if (a.via === VIA.NOTIFICATION) text = NOTIFICATION_DENIED + ' · ' + time;
    else text = (ANSWER_TEXT[a.decision] || ANSWER_TEXT.answer)(a, time);
    return { icon: ANSWER_ICON[a.decision] || 'comment', text, title: stamp(a.at) };
  }

  const NOTIFICATION_DENIED = 'Denied from the notification';
  const SENDING_TEXT = Object.freeze({ default: 'Sending your answer…', keepPlanning: 'Feedback sent. Waiting for the computer…' });

  function outcomeOf(card) {
    switch (statusOf(card)) {
      case STATUS.SENDING: return { icon: 'loading~spin', text: SENDING_TEXT[(card.outgoing || {}).decision] || SENDING_TEXT.default };
      case STATUS.ANSWERED: return answerLine(card);
      case STATUS.COMPUTER: return { icon: 'remote', text: 'Answered on ' + computerName(card) };
      case STATUS.EXPIRED: return { icon: 'history', text: 'Timed out. Answer it in the Terminal.' };
      case STATUS.SUPERSEDED: return { icon: 'circle-slash', text: 'No longer needed. The agent moved on.' };
      case STATUS.FAILED: return { icon: 'error', text: 'Not sent' };
      default: return null;
    }
  }

  const outcomeText = (card) => (outcomeOf(card) || { text: '' }).text;

  // ---- the call of a closed card, in the chat ------------------------------------------------------------------------
  const INPUT_FIELD = Object.freeze({ Bash: 'command', Edit: 'path', Write: 'path', Read: 'path', MultiEdit: 'path', NotebookEdit: 'path', WebFetch: 'url', WebSearch: 'query' });
  // What the row says of a call that did not simply run: `outcome` for its words (chat-01), `note` for its right side.
  const REFUSED_NOTE = Object.freeze({ [DECISION.DENY]: 'Denied', [DECISION.SKIP]: 'Skipped', [DECISION.KEEP_PLANNING]: 'Sent back' });
  const UNKNOWN_NOTE = Object.freeze({ [STATUS.COMPUTER]: 'No result', [STATUS.EXPIRED]: 'Timed out', [STATUS.SUPERSEDED]: 'Not needed' });
  const refusal = (decision) => ({ status: 'failed', outcome: 'denied', note: REFUSED_NOTE[decision] });
  const undecided = (status, output) => ({ status: status === STATUS.EXPIRED ? 'failed' : 'ok', outcome: 'unknown', note: UNKNOWN_NOTE[status], output });

  /** What a dialog answered in the terminal decided: a question has only its label, any other one was `accepted` or not; null when that is not known. */
  function decisionOf(card, answer) {
    if (answer.via !== VIA.TERMINAL || card.kind === KIND.QUESTION) return answer.decision;
    if (typeof card.accepted !== 'boolean') return null;
    if (card.accepted) return DECISION.ALLOW;
    return card.kind === KIND.PLAN ? DECISION.KEEP_PLANNING : DECISION.DENY;
  }
  const CALL_OF = Object.freeze({
    [KIND.PERMISSION]: (card) => ({ tool: card.tool, input: { [INPUT_FIELD[card.tool] || 'input']: card.input, description: card.description } }),
    [KIND.QUESTION]: (card) => ({ tool: 'AskUserQuestion', input: { question: card.question } }),
    [KIND.PLAN]: (card) => ({ tool: 'ExitPlanMode', input: { plan: card.plan || card.title } }),
  });

  function resultOf(card) {
    const status = statusOf(card);
    // Answered elsewhere, or not at all: the phone knows no decision, so the row claims none.
    if (status !== STATUS.ANSWERED) return undecided(status, outcomeText(card));
    const a = answerOf(card);
    const decision = decisionOf(card, a);
    if (decision === null) return undecided(STATUS.COMPUTER, a.label || answerLine(card).text);
    if (REFUSED_NOTE[decision]) return Object.assign(refusal(decision), { output: a.reason || answerLine(card).text });
    return { status: 'ok', output: decision === DECISION.ALLOW ? null : a.label || answerLine(card).text };
  }

  const calls = new WeakMap(); // closed card -> its tool row, so a redraw sees the same object

  /** The tool row that stands in the chat for a closed card, or null when the card was no call of the agent (a dialog of the CLI). O(1). */
  function callOf(card, entry) {
    if (!CALL_OF[card.kind]) return null;
    const known = calls.get(card);
    if (known && known.id === entry.id && known.rewound === entry.rewound) return known;
    const call = Object.assign({}, entry, { type: 'tool' }, CALL_OF[card.kind](card), resultOf(card));
    calls.set(card, call);
    return call;
  }

  /**
   * The transcript as the chat draws it: a card to answer stays a card; one that is over is the row of its call, or nothing when the transcript
   * already holds that row ({type: 'tool', cardId}). O(entries + cards).
   */
  function shownEntries(entries) {
    if (!entries.some((e) => e.type === 'card')) return entries;
    const byId = new Map(allCards().map((c) => [c.id, c]));
    const rows = new Set(entries.filter((e) => e.type === 'tool' && e.cardId).map((e) => e.cardId));
    return entries.map((e) => {
      const card = e.type === 'card' ? byId.get(e.cardId) : null;
      if (!card || !isClosed(card)) return e;
      return rows.has(card.id) ? null : callOf(card, e);
    }).filter(Boolean);
  }

  // ---- lifecycle: send, settle, history -------------------------------------------------------------------------
  function releaseSession(card, patch) {
    if (!sessionOf(card) || pending(card.sessionId).length) return;
    Fam.store.patchById('sessions', card.sessionId, Object.assign({ waitingFor: null, status: null }, patch));
  }

  /** The log copy of a free-text reason: cut with a visible ellipsis above LOG_REASON_CHARS code points; the sent answer is never cut. O(n). */
  function logCopy(reason) {
    if (!reason) return null;
    const chars = Array.from(String(reason));
    return chars.length <= LOG_REASON_CHARS ? String(reason) : chars.slice(0, LOG_REASON_CHARS - 1).join('') + ELLIPSIS;
  }

  function recordHistory(card, answer) {
    const permission = card.kind === KIND.PERMISSION;
    Fam.store.append('approvals', {
      id: Fam.id('approval'), cardId: card.id, sessionId: card.sessionId, computerId: (sessionOf(card) || {}).computerId,
      decision: HISTORY_DECISION[answer.decision], tool: permission ? card.tool : card.kind,
      input: permission ? card.input : (answer.label || card.title || card.question || ''), at: answer.at,
      reason: logCopy(answer.reason), via: answer.via,
    });
    Fam.store.update('approvals', (list) => (list.length > APPROVAL_CAP ? list.slice(list.length - APPROVAL_CAP) : list));
  }

  function markNotSent(card) {
    patchCard(card, { status: STATUS.FAILED });
    Fam.lib.system.problemReport.record('card.failed', { state: 'waiting' });
  }

  /** The call the card asks for, when the transcript holds it as a row of its own ({type: 'tool', cardId}): run, or refused with the reason. */
  function settleCall(card, answer) {
    const path = 'transcripts.' + card.sessionId;
    const call = (Fam.store.get(path) || []).find((e) => e.type === 'tool' && e.cardId === card.id && e.status === 'running');
    if (!call) return;
    const refused = HISTORY_DECISION[answer.decision] === 'denied';
    Fam.store.patchById(path, call.id, refused ? Object.assign(refusal(answer.decision), { output: answer.reason || 'Denied' }) : { status: 'ok' });
  }

  function settle(cardId) {
    const card = find(cardId);
    if (!card || statusOf(card) !== STATUS.SENDING) return;
    if (Fam.store.get(FAIL_NEXT_PATH)) {
      Fam.store.set(FAIL_NEXT_PATH, false);
      markNotSent(card);
      return;
    }
    const def = kinds.get(card.kind);
    if (def.deliver && !def.deliver(card)) {
      // A kind that could not write and did not move the card itself leaves it "Not sent", with Retry.
      if (statusOf(find(cardId)) === STATUS.SENDING) markNotSent(find(cardId));
      return;
    }
    const answer = Object.assign({}, card.outgoing, { at: Fam.clock.now() });
    Fam.store.batch(() => {
      patchCard(card, { status: STATUS.ANSWERED, answer, outgoing: null });
      settleCall(card, answer);
      recordHistory(card, answer);
      releaseSession(find(cardId), { state: 'working' });
    });
    if (answer.via === VIA.NOTIFICATION) Fam.ui.toast({ text: NOTIFICATION_DENIED });
    Fam.bus.emit('chat:card:answered', { cardId, sessionId: card.sessionId, decision: answer.decision, source: answer.via });
  }

  const answerInChat = () => !Fam.lib.system.settings || Fam.lib.system.settings.get(ANSWER_SETTING) !== false;

  // outgoing: {decision, via, reason?, label?, ...}. Only an open (pending or failed) card can be sent.
  function send(cardId, outgoing) {
    const card = find(cardId);
    if (!card || !isOpenStatus(statusOf(card)) || !answerInChat()) return false;
    patchCard(card, { status: STATUS.SENDING, outgoing: Object.assign({ via: VIA.APP }, outgoing) });
    Fam.clock.after(SENDING_MS, () => settle(cardId));
    if (outgoing.via !== VIA.NOTIFICATION) focusMessageBox(card.sessionId);
    return true;
  }

  /** The message box of the session's chat takes the focus; false when that chat is not on screen. Never another card: a second press there would answer
   *  a request nobody read. */
  function focusMessageBox(sessionId) {
    const request = { sessionId, taken: false };
    Fam.bus.emit('chat:composer:focus', request);
    return request.taken;
  }

  // ---- a press answers only what the person saw ---------------------------------------------------------------------
  const SETTLE_MS = 500;           // how long the cards must have stood still: an answered card shrinks SENDING_MS after its press
  const DOUBLE_TAP_MS = 300;       // the double-tap time and slop of Android's ViewConfiguration
  const DOUBLE_TAP_SLOP_PX = 100;
  const ANSWER_KEY = /^(?:Enter|Escape| |[1-9])$/;
  const TEXT_FIELD = 'textarea, input:not([type="radio"]):not([type="checkbox"])';
  const ANSWER_CONTROL = '.fam-card__actions, .fam-decision, .fam-card__option';
  const DROPPED_TEXT = 'Tap ignored: too quick. Check the card.';
  // startedAt: when the finger or the button went down, null once its click was judged. last: {at, x, y} of the last tap anywhere in the app, null
  // after typing or choosing an option. movedAt: the last change of the cards or of the screen, or the last press that was dropped. note: the line
  // about the last dropped press.
  const press = { startedAt: null, last: null, movedAt: -Infinity, note: null };

  /** A key still held when its card goes answers nothing on the next one; typing in a note repeats as usual. O(1). */
  function dropHeldKey(event) {
    if (!event.repeat || !ANSWER_KEY.test(event.key)) return;
    if (event.target.matches(TEXT_FIELD) && event.key !== 'Enter' && event.key !== 'Escape') return;
    event.preventDefault();
    event.stopPropagation();
  }

  /**
   * Says that a press did nothing, seen and heard. The line lies on the app bar of the card's own screen and lets taps through: a snackbar would cover
   * the answers of the lowest card. Steady tapping replaces it. O(1).
   */
  function sayDropped(control) {
    if (press.note) press.note.remove();
    const note = Fam.h('p', { class: 'fam-press-note' }, DROPPED_TEXT);
    (control.closest('.fam-screen') || Fam.shell.appEl()).append(note);
    press.note = note;
    Fam.a11y.announce(DROPPED_TEXT, 'polite');
    Fam.clock.after(Fam.config.toastMs, () => note.remove());
  }

  /**
   * A press on an answer (allow, deny, an option, submit) does nothing when a card arrived, moved or left, or its screen opened, less than SETTLE_MS
   * before the finger went down: it was meant for what stood there. Nor does the second tap of a double tap, whatever the first one was on. A dropped
   * press starts the wait again, so steady tapping never answers a second card, and the screen says so. A key acts on the control that has the focus,
   * which moves to no other card, so it is not judged here (dropHeldKey). O(1).
   */
  function dropStrayPress(event) {
    const { last } = press;
    const passedOn = Boolean(last) && event.timeStamp === last.at && event.target.matches('input'); // by its label, to the option: one press
    if (event.detail === 0 || passedOn) return;
    const began = press.startedAt === null ? event.timeStamp : press.startedAt;
    press.startedAt = null;
    press.last = { at: event.timeStamp, x: event.clientX, y: event.clientY };
    if (!event.target.closest(ANSWER_CONTROL) || event.target.matches(TEXT_FIELD)) return;
    const near = Boolean(last) && Math.hypot(event.clientX - last.x, event.clientY - last.y) <= DOUBLE_TAP_SLOP_PX;
    const second = event.detail > 1 || (near && began - last.at < DOUBLE_TAP_MS);
    if (!second && began - press.movedAt >= SETTLE_MS) return;
    press.movedAt = event.timeStamp;
    event.preventDefault();
    event.stopPropagation();
    sayDropped(event.target);
  }

  // One set of listeners for the whole app: the tap before may have been on a menu or a dialog that covered the card.
  document.addEventListener('pointerdown', (event) => { press.startedAt = event.timeStamp; }, true);
  document.addEventListener('click', dropStrayPress, true);
  document.addEventListener('input', () => { press.last = null; }, true);
  const restartWait = () => { press.movedAt = performance.now(); };
  Fam.onBoot(() => { Fam.store.subscribe('cards', restartWait); Fam.bus.on('route:change', restartWait); });

  const confirming = new Set();
  // Biometric gate. Fails closed: no helper, a cancel, a failure or a lockout all leave the card pending. A kind with strongBiometric takes the
  // biometric itself: no device credential is offered, and a credential result does not count.
  async function confirmWithBiometric(card, subtitle) {
    const sys = Fam.lib.system;
    if (!sys || typeof sys.confirmBiometric !== 'function') { console.error('chat-03: system-02 confirmBiometric is missing'); return false; }
    if (confirming.has(card.id)) return false;
    confirming.add(card.id);
    try {
      const strong = Boolean((kinds.get(card.kind) || {}).strongBiometric);
      const result = await sys.confirmBiometric({ title: "Confirm it's you", subtitle, allowCredential: !strong });
      return Boolean(result && result.ok === true && (!strong || result.method === 'biometric'));
    } finally { confirming.delete(card.id); }
  }

  // Runs `outgoing` after the biometric. Resolves true when it was sent, false when not confirmed (card stays pending).
  async function signedSend(cardId, subtitle, outgoing) {
    const card = find(cardId);
    if (!card || !isOpenStatus(statusOf(card))) return false;
    const ok = await confirmWithBiometric(card, subtitle);
    if (!ok) return false;
    return send(cardId, outgoing);
  }

  // The rule SC-25 would save, or null when the request cannot be reduced to one safe rule.
  function ruleOf(card) {
    const input = String(card.input || '').trim();
    if (!card.tool || !input || COMPOUND.test(input) || hiddenCount(input)) return null;
    return card.tool === 'Bash' ? 'Bash(' + input + ':*)' : card.tool + '(' + input + ')';
  }
  const laterEnabled = () => Boolean(Fam.store.get(SHOW_LATER_PATH));

  const onComputer = (card) => ' on ' + computerName(card);

  const actions = {
    allow(cardId) {
      const card = find(cardId);
      if (!card) return Promise.resolve(false);
      return signedSend(cardId, 'Allow once: ' + headLine(card.input || '') + onComputer(card), { decision: DECISION.ALLOW });
    },
    // via 'notification' never carries a reason and needs no unlock or biometric (deny key).
    answerDeny(cardId, opts) {
      const o = opts || {};
      const via = o.via === VIA.NOTIFICATION ? VIA.NOTIFICATION : VIA.APP;
      const reason = via === VIA.APP && o.reason ? String(o.reason).trim() : '';
      return send(cardId, { decision: DECISION.DENY, via, reason: reason || null });
    },
    submitAnswer(cardId, choice) {
      const card = find(cardId);
      if (!card) return Promise.resolve(false);
      return signedSend(cardId, 'Answer: ' + choice.label + onComputer(card), { decision: DECISION.ANSWER, label: choice.label, choices: choice.choices, other: choice.other });
    },
    // SC-25 (Later): approves this request and saves the exact rule for this session. Biometric, as for Allow once.
    async alwaysAllow(cardId) {
      const card = find(cardId);
      const rule = card ? ruleOf(card) : null;
      if (!rule) return false;
      const sent = await signedSend(cardId, 'Always allow: ' + rule + onComputer(card), { decision: DECISION.ALLOW, rule, ruleScope: RULE_SCOPE });
      if (sent) Fam.store.append('sessionRules', { id: Fam.id('rule'), sessionId: card.sessionId, rule, scope: RULE_SCOPE, at: Fam.clock.now() });
      return sent;
    },
    approvePlan(cardId, mode) {
      const card = find(cardId);
      // Every approval states the permission mode it leaves the session in: one without a mode is refused.
      if (!card || !mode || !mode.id) return Promise.resolve(false);
      return signedSend(cardId, 'Approve plan: ' + (card.title || 'plan') + ' (' + mode.label + ')' + onComputer(card),
        { decision: DECISION.APPROVE, mode: mode.id, modeLabel: mode.label });
    },
    skip(cardId) { return send(cardId, { decision: DECISION.SKIP }); },
    keepPlanning(cardId, feedback) {
      return send(cardId, { decision: DECISION.KEEP_PLANNING, reason: feedback ? String(feedback).trim() || null : null });
    },
    retry(cardId) {
      const card = find(cardId);
      return Boolean(card && statusOf(card) === STATUS.FAILED && send(cardId, card.outgoing));
    },
    answerOnComputer(cardId) { return leave(cardId, STATUS.COMPUTER, { state: 'working' }); },
    expire(cardId) { return leave(cardId, STATUS.EXPIRED, {}); },
    supersede(cardId) { return leave(cardId, STATUS.SUPERSEDED, {}); },
    // Simulates a network failure for the next send (control panel and scripts).
    failNext() { Fam.store.set(FAIL_NEXT_PATH, true); },
  };

  // Open or sending -> a terminal status decided outside the phone.
  function leave(cardId, status, sessionPatch) {
    const card = find(cardId);
    if (!card || (!isOpenStatus(statusOf(card)) && statusOf(card) !== STATUS.SENDING)) return false;
    Fam.store.batch(() => {
      patchCard(card, { status, outgoing: null, closedAt: Fam.clock.now() });
      releaseSession(find(cardId), sessionPatch);
    });
    return true;
  }

  // SC-15 shows a card where the transcript has an entry {type:'card', cardId}; chat-09's turns.append fills id and time.
  const appendTranscriptEntry = (card) => Fam.lib.chat.turns.append(card.sessionId, { type: 'card', cardId: card.id });

  const hasTranscriptEntry = (card) => (Fam.store.get('transcripts.' + card.sessionId) || []).some((e) => e.type === 'card' && e.cardId === card.id);

  // Delivers a card (scripts, IS-02/IS-03): pending, its session in "Needs you". Idempotent by id: a seeded 'queued'
  // card or a card from an earlier run is replaced in place, its drafts reset, and gets no second transcript entry.
  function arrive(card) {
    const item = Object.assign({}, card, { status: STATUS.PENDING, arrivedAt: Fam.clock.now(), answer: null, outgoing: null, closedAt: null });
    Fam.store.batch(() => {
      Fam.store.upsert('cards', item);
      Fam.store.set(draftPath(item.id), null);
      Fam.store.patchById('sessions', item.sessionId, { waitingFor: WAITING_FOR[item.kind], state: 'waiting', status: 'waiting' });
      if (!hasTranscriptEntry(item)) appendTranscriptEntry(item);
    });
    Fam.bus.emit('chat:card:arrived', { cardId: item.id, sessionId: item.sessionId });
    return item.id;
  }

  // ---- navigation and focus ---------------------------------------------------------------------------------
  const FOCUS_REQUEST_PATH = 'ui.cardFocusRequest';
  function routeFor(card) {
    const screen = DETAIL_SCREEN[card.kind];
    return screen ? Fam.router.link(screen, { sessionId: card.sessionId, cardId: card.id }) : Fam.router.link('SC-15', { sessionId: card.sessionId });
  }
  function openDetail(card) {
    const screen = DETAIL_SCREEN[card.kind];
    if (screen) Fam.router.setSupport(screen, { sessionId: card.sessionId, cardId: card.id });
  }
  // True when the card's own session is open and shown: its inline card is already on screen.
  const sessionOnScreen = (card) => Fam.router.current().stack.some((e) => e.screen === 'SC-15' && e.params.sessionId === card.sessionId && e.visible);

  // From outside the session (Inbox, notification) this opens the card's session; inside it the card is already there.
  function open(cardId) {
    const card = find(cardId);
    if (!card) return;
    if (sessionOnScreen(card)) { focusCard(cardId); return; }
    if (!DETAIL_SCREEN[card.kind]) Fam.store.set(FOCUS_REQUEST_PATH, card.id);
    Fam.router.go(routeFor(card));
  }
  function openTerminal(card) {
    Fam.router.setSupport('SC-16', { sessionId: card.sessionId, scenario: 'dialog', cardId: card.id });
  }
  function focusCard(cardId) {
    const root = document.querySelector('[data-card-id="' + CSS.escape(cardId) + '"]');
    if (!root) return false;
    root.scrollIntoView({ block: 'center' });
    const target = root.querySelector('[data-card-focus]') || root.querySelector('button, input, textarea');
    if (target) target.focus();
    return Boolean(target);
  }

  // ---- the frame -------------------------------------------------------------------------------------------------
  const kinds = new Map();
  // def: {icon, title(card, variant), body(card, api), actions(card, api) -> Node[], menu?(card, api) -> menu items,
  //       deliver?(card) -> boolean, retry?(card), exclusive?: true when it answers only as the one open request, strongBiometric?: true}
  function registerKind(kind, def) {
    if (kinds.has(kind)) throw new Error('chat-03: kind already registered: ' + kind);
    kinds.set(kind, def);
  }

  const draftPath = (id) => 'ui.cards.' + id;
  const getDraft = (id, part) => Fam.store.get(draftPath(id) + '.' + part) || {};
  const patchDraft = (id, part, partial) => Fam.store.patch(draftPath(id) + '.' + part, partial);

  const MENU_TITLE_CHARS = 30;

  // One line: type icon, the title (the question or the tool and target), and a "more" menu while the card is open.
  // The computer and project show only when the card is outside its session (opts.place).
  function headNode(card, def, state) {
    const title = def.title(card, state.variant);
    const items = state.menuItems;
    const computer = computerOf(card);
    const by = card.agent ? h('p', { class: 'fam-card__by' }, Fam.icon('hubot', { size: 12 }), h('span', null, 'From sub-agent ', visible(card.agent))) : null;
    const heading = h(state.variant === VARIANT.DETAIL ? 'h2' : 'h3', { class: 'fam-card__title', id: state.titleId, tabindex: -1, [TITLE_KEY]: '' }, title);
    const more = items && items.length ? keyed(Fam.ui.iconButton({
      icon: 'ellipsis', label: 'More actions: ' + Fam.text.truncate(title, MENU_TITLE_CHARS), onClick: (e) => Fam.ui.menu({ anchor: e.currentTarget, title: 'More actions', items }),
    }), 'more') : null;
    const where = state.place ? h('p', { class: 'fam-card__where' },
      computer ? h('span', { class: 'fam-card__mono', 'aria-hidden': 'true' }, computer.monogram) : null,
      h('span', [computerName(card), projectName(card)].filter(Boolean).join(' · '))) : null;
    return h('header', { class: 'fam-card__head' },
      h('span', { class: 'fam-card__icon' }, Fam.icon(def.icon, { size: 16 })),
      h('div', { class: 'fam-card__heading' }, heading, by, where), more);
  }

  function statusNodes(card, state) {
    const out = outcomeOf(card);
    if (!out) return [];
    const nodes = [Fam.icon(out.icon), h('span', { class: 'fam-card__outcome-text', title: out.title || null }, visible(out.text))];
    if (statusOf(card) === STATUS.EXPIRED) {
      nodes.push(keyed(Fam.ui.button({ label: 'Open Terminal', icon: 'terminal', variant: 'tonal', onClick: () => openTerminal(card) }), 'terminal'));
    }
    if (state.collapsible) {
      nodes.push(keyed(Fam.ui.button({
        label: state.view.expanded ? 'Hide details' : 'Show details', variant: 'text', onClick: () => patchDraft(card.id, 'view', { expanded: !state.view.expanded }),
      }), 'details'));
      nodes[nodes.length - 1].setAttribute('aria-expanded', String(Boolean(state.view.expanded)));
    }
    return nodes;
  }

  function retryNode(card) {
    const def = kinds.get(card.kind);
    const retry = () => (def.retry ? def.retry(card) : actions.retry(card.id));
    return keyed(Fam.ui.button({ label: 'Retry', icon: 'debug-restart', variant: 'filled', onClick: retry }), 'retry');
  }

  // "Answer in chat" is off: the card shows what waits, and the one way to answer it.
  function offNodes(card) {
    return [h('p', { class: 'fam-card__note', role: 'status' }, CHAT_OFF),
      buttonRow(keyed(Fam.ui.button({ label: 'Open Terminal', icon: 'terminal', variant: 'filled', onClick: () => openTerminal(card) }), 'terminal'))];
  }

  // Mounts one card (a live view of the store entry) and returns its root. ctx owns every subscription.
  // opts: {variant: 'inline' | 'detail', dock?: Element}. With a dock the actions live there (tabletop: lower half).
  function render(card, ctx, opts) {
    const o = opts || {};
    const def = kinds.get(card.kind);
    if (!def) return h('p', { class: 'fam-card__missing' }, 'This request type is not supported in the prototype.');
    const id = card.id;
    const variant = o.variant === VARIANT.DETAIL ? VARIANT.DETAIL : VARIANT.INLINE;
    const titleId = Fam.id('card-title');
    const headEl = h('div', { class: 'fam-card__head-slot' });
    const bodyEl = h('div', { class: 'fam-card__body' });
    const statusEl = h('div', { class: 'fam-card__status', role: 'status' });
    const actionsEl = h('div', { class: 'fam-card__actions' });
    const root = h('article', { class: 'fam-card', role: 'group', 'aria-labelledby': titleId, dataset: { cardId: id, cardKind: card.kind, variant } },
      headEl, bodyEl, statusEl);
    [root, actionsEl].forEach((el) => el.addEventListener('keydown', dropHeldKey, true));
    let latest = card;
    let wasOpen = false;
    // A kind that answers only while it is the one open request also redraws when another request of the session comes or goes.
    const siblings = () => (def.exclusive ? pending(card.sessionId).length : 0);
    let others = siblings();

    const api = {
      variant, ctx, titleId,
      view: () => getDraft(id, 'view'),
      input: () => getDraft(id, 'input'),
      setView: (partial) => patchDraft(id, 'view', partial),
      setInput: (partial) => patchDraft(id, 'input', partial),
      focus: (key) => focusKey(key),
    };

    function focusKey(key) {
      const sel = '[data-card-key="' + key + '"]';
      const target = root.querySelector(sel) || actionsEl.querySelector(sel);
      if (target) target.focus();
    }

    function placeActions(nodes) {
      actionsEl.replaceChildren(...nodes);
      const host = o.dock || root;
      if (nodes.length) { if (actionsEl.parentNode !== host) host.append(actionsEl); } else actionsEl.remove();
    }

    function paint() {
      const current = find(id);
      if (!current) return;
      latest = current;
      const status = statusOf(current);
      const view = api.view();
      const active = document.activeElement;
      const hadFocus = Boolean(active) && (root.contains(active) || actionsEl.contains(active));
      const key = hadFocus ? active.dataset.cardKey || null : null;
      const open = isOpenStatus(status);
      const collapsible = variant === VARIANT.INLINE && !open && status !== STATUS.SENDING;
      const menuItems = status === STATUS.PENDING && def.menu ? def.menu(current, api) : null;
      const state = { variant, titleId, view, collapsible, menuItems, place: Boolean(o.place) };
      root.dataset.status = status;
      root.hidden = status === STATUS.QUEUED;
      headEl.replaceChildren(headNode(current, def, state));
      bodyEl.hidden = collapsible && !view.expanded;
      bodyEl.replaceChildren(...(bodyEl.hidden ? [] : [def.body(current, api)]));
      statusEl.replaceChildren(...statusNodes(current, state));
      const off = current.kind !== KIND.NEEDS_TERMINAL && !answerInChat();
      const pendingNodes = () => (off ? offNodes(current) : def.actions(current, api));
      const actionNodes = status === STATUS.PENDING ? pendingNodes() : status === STATUS.FAILED ? [off ? offNodes(current) : retryNode(current), Fam.lib.system.problemReport.entryButton('card.failed')].flat() : [];
      placeActions(actionNodes);
      const justAnswered = wasOpen && !open;
      wasOpen = open;
      if (hadFocus && !(justAnswered && focusMessageBox(current.sessionId))) restoreFocus(key);
      if (variant === VARIANT.INLINE) announceNew(current, ctx);
    }

    function restoreFocus(key) {
      const sel = key ? '[data-card-key="' + key + '"]' : null;
      const target = (sel && (root.querySelector(sel) || actionsEl.querySelector(sel))) || root.querySelector('[' + TITLE_KEY + ']');
      if (target) { target.focus(); if (target.setSelectionRange && target.type !== 'radio' && target.type !== 'checkbox') target.setSelectionRange(target.value.length, target.value.length); }
    }

    paint();
    ctx.subscribe('cards', () => {
      const now = siblings();
      if (find(id) !== latest || now !== others) { others = now; paint(); }
    });
    ctx.subscribe(draftPath(id) + '.view', paint);
    ctx.subscribe(ANSWER_SETTING, paint);
    ctx.subscribe('computers', paint);
    ctx.onDispose(() => actionsEl.remove());
    if (variant === VARIANT.INLINE) onFirstShow(card, ctx, root);
    return root;
  }

  // Once per delivery: the assertive "needs you" announcement (also when a queued card turns pending while shown).
  function announceNew(card, ctx) {
    if (statusOf(card) !== STATUS.PENDING || getDraft(card.id, 'flags').announced || !ctx.isVisible()) return;
    patchDraft(card.id, 'flags', { announced: true });
    ctx.announce('Needs you: ' + summary(card), 'assertive');
  }

  // Once per card: a pending focus request (from open()) is served when the card first mounts.
  function onFirstShow(card, ctx, root) {
    const id = card.id;
    if (Fam.store.get(FOCUS_REQUEST_PATH) === id) {
      Fam.store.set(FOCUS_REQUEST_PATH, null);
      queueMicrotask(() => { if (root.isConnected) focusCard(id); });
    }
  }

  chat.cards = Object.freeze({
    STATUS, KIND, DECISION, VIA, VARIANT, INLINE_MAX_LINES, APPROVAL_CAP, SENDING_MS, logCopy,
    find, forSession, pending, closed, outcomeText, shownEntries, focusMessageBox, summary, statusOf, computerName, sessionTitle, stamp,
    registerKind, render, arrive, open, openDetail, openTerminal, focusCard, routeFor, signedSend, patchDraft, answerInChat,
    commandView, agentNote, lineField, visible, escapeText, headLine, keyed, buttonRow, decisionPair, withNote, gated,
    answerDeny: actions.answerDeny, allow: actions.allow, alwaysAllow: actions.alwaysAllow, ruleOf, laterEnabled, RULE_SCOPE, submitAnswer: actions.submitAnswer, approvePlan: actions.approvePlan,
    keepPlanning: actions.keepPlanning, retry: actions.retry, answerOnComputer: actions.answerOnComputer,
    expire: actions.expire, skip: actions.skip, supersede: actions.supersede, failNext: actions.failNext,
  });
}(window.Fam = window.Fam || {}));
