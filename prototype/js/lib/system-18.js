/*
 * system-18: the decision digest, rows (owner request 2026-12-22, via familiar-vscode; SPEC SC-15 "Decision digest", SC-102; DEC-152, DEC-153).
 * Exposes Fam.lib.system.digestUi: ONE row component with two hosts, the card inside an assistant reply and the sheet SC-102.
 *
 *   parts(entry, env) -> [{md} | {node}] | null     the reply with its fence replaced by the card (chat-01 renders md parts as Markdown); null = no digest
 *   card(sid, msgId, parsedInfo) -> Node            the card of one reply: header (summary, Open all), gate note, rows, notes
 *   row(row, host) -> Node                          one item in any state; host = {sid, gate, onResult(result, row), expanded: Set}
 *   sheet(ctx, sid)                                 the body of SC-102: summary, "N new" bar, three sections, empty state
 *
 * A decision row has icon actions: Undo, Explain (one visible message) and Seen (a green check, the row stays); a waiting question has Explain.
 * A long text ends in an ellipsis with "Show more" after it. The sheet searches number, text, choice, reason and answer, ignoring case and accents.
 * Gestures on an option (DEC-152): a tap sends `{id}: {label}` (or, in draft mode, puts it in the composer); a press shows the exact string above the
 * button after 150 ms and sliding off cancels; a long press (500 ms) takes the other route, with the preview naming it; Shift+click or Shift+Enter and a
 * right-click or the context-menu key (a menu with "Send" and "Put in composer") do the same on a keyboard or mouse. TalkBack custom actions "Send" and
 * "Put in composer" are the Android contract (the web has no equivalent; the menu is the prototype's stand-in). A button never truncates what it sends.
 * Every string shown from the assistant has its hidden characters made visible (`<U+200B>` chips); an option with one is not a button.
 * Complexity: a redraw of the sheet is O(rows shown), at most 50 per section; a row is built once per signature change.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};
  const D = () => Fam.lib.system.digest;

  const PREVIEW_DELAY_MS = 150;
  const PAGE_ROWS = 50;
  const CARD_ROWS = 20;          // rows of a card in a reply, then more on request
  const OPTION_ROWS = 20;        // answers of one question, likewise
  const HIDDEN_CHIPS = 200;      // hidden characters drawn as chips in one text; the later ones show the same <U+XXXX> as plain text
  const SHOWN = new Map();       // how many rows of a card or answers of a question the user has opened
  const CLAMP_CHARS = 240;
  const CLAMP_LINES = 3;
  const NEW_ANNOUNCE_MS = 1000;
  const SLIDE_SLOP_PX = 8;
  const COPY = Object.freeze({
    title: 'Decisions',
    open: 'Open all',
    messageToAgent: 'Message to the agent',
    recommended: 'Recommended',
    review: 'Opens in the box first',
    other: 'Something else…',
    reply: 'Reply…',
    undo: 'Undo',
    seen: 'Seen',
    cancelMore: 'Show more',
    explain: 'Explain',
    asked: 'Asked',
    search: 'Search decisions',
    noMatch: 'No decisions match',
    less: 'Show less',
    queued: 'Queued until the agent is free',
    superseded: 'Replaced by a newer version',
    undone: 'Undo requested',
    textTag: 'Read from text',
    versionNote: 'This list uses a newer format. Update Familiar to use it',
    unreadableNote: 'This list could not be read.',
    failed: 'Not sent',
    retry: 'Retry',
    sending: 'Sending…',
    emptyTitle: 'No decisions yet',
    emptyText: 'When the agent asks you something or decides for you, it appears here.',
    waitingTitle: 'Waiting for you',
    decidedTitle: 'Decided for you',
    earlierTitle: 'Earlier',
    more: 'Show 50 more',
    hintSend: 'Touch and hold to edit before sending',
    hintDraft: 'Touch and hold to send now',
    send: 'Send',
    draft: 'Put in the composer',
    sends: 'Sends',
    drafts: 'Put in the composer',
  });
  const hint = () => (D().answerSends() ? COPY.hintSend : COPY.hintDraft);
  const plural = (n, one, many) => n + ' ' + (n === 1 ? one : many);
  const invalidNote = (n) => plural(n, 'item could not be read', 'items could not be read');
  const newBar = (n) => n + ' new. Show';

  // ---- Visible text: hidden characters shown as chips ---------------------------------------------------------------------

  /** Text nodes with every hidden character replaced by a visible `U+XXXX` chip. `lines` keeps line feeds and tabs (a question may span lines). O(length). */
  function showText(text, lines) {
    const out = [];
    const chars = D().hiddenChars(text).filter((c) => !(lines && (c.cp === 10 || c.cp === 9)));
    let at = 0;
    let rest = '';
    chars.forEach((c, i) => {
      const mark = '<' + c.name + '>';
      if (i < HIDDEN_CHIPS) {
        if (c.at > at) out.push(text.slice(at, c.at));
        out.push(h('span', { class: 'dig-hid', title: 'Hidden character ' + c.name }, mark));
      } else rest += text.slice(at, c.at) + mark;
      at = c.at + (c.cp > 0xffff ? 2 : 1);
    });
    if (rest) out.push(rest);
    if (at < text.length) out.push(text.slice(at));
    return out;
  }

  const plainOf = (text) => showText(text, false).map((n) => (typeof n === 'string' ? n : n.textContent)).join('');

  /**
   * Draws the first page of `list` into `into` (two once more was asked under `key`) and returns "Show N more <unit>s", which the caller places
   * after the rows and which is hidden when nothing is left. A click appends the next page, so no row is drawn again and focus stays on it.
   */
  function pagedInto(into, list, { key, page, unit, draw }) {
    let shown = 0;
    const more = h('button', { type: 'button', class: 'dig-link dig-page' });
    const add = (to) => {
      const before = more.parentNode === into ? more : null;
      list.slice(shown, to).forEach((item, i) => into.insertBefore(draw(item, shown + i), before));
      shown = Math.min(to, list.length);
      const next = Math.min(page, list.length - shown);
      more.hidden = !next;
      more.textContent = 'Show ' + next + ' more ' + unit + (next === 1 ? '' : 's');
      more.setAttribute('aria-label', more.textContent + ' of ' + list.length);
    };
    more.addEventListener('click', () => { SHOWN.set(key, shown + page); add(shown + page); });
    add(Math.max(page, SHOWN.get(key) || 0));
    return more;
  }

  // ---- Press, long press, preview, menu ------------------------------------------------------------------------------------

  /**
   * Wires the gestures of one option button. spec = {sid, label, text, run(gesture)}. `preview` is the bubble above the button; it names the route the
   * gesture takes and shows the exact string (hidden characters cannot occur: an unsafe option is not a button). Returns nothing; the listeners die with the node.
   */
  function bindPress(btn, preview, spec) {
    const state = { timer: null, longTimer: null, long: false, cancelled: false, pointerType: '', suppress: false, down: false };
    const routeText = (gesture) => (D().route(gesture, spec.label, D().gate(spec.sid)) === 'send' ? COPY.sends : COPY.drafts);
    const show = (gesture) => {
      preview.querySelector('.dig-preview__mode').textContent = routeText(gesture);
      preview.hidden = false;
    };
    const clear = () => { clearTimeout(state.timer); clearTimeout(state.longTimer); state.timer = null; state.longTimer = null; preview.hidden = true; state.down = false; };

    btn.addEventListener('pointerdown', (e) => {
      if (e.pointerType === 'mouse' && e.button !== 0) return;
      state.pointerType = e.pointerType;
      state.long = false; state.cancelled = false; state.down = true;
      state.timer = setTimeout(() => show('tap'), PREVIEW_DELAY_MS);
      state.longTimer = setTimeout(() => {
        state.long = true;
        if (navigator.vibrate) navigator.vibrate(10);
        show('alt');
      }, Fam.config.longPressMs);
    });
    btn.addEventListener('pointermove', (e) => {
      if (!state.down) return;
      const r = btn.getBoundingClientRect();
      const outside = e.clientX < r.left - SLIDE_SLOP_PX || e.clientX > r.right + SLIDE_SLOP_PX || e.clientY < r.top - SLIDE_SLOP_PX || e.clientY > r.bottom + SLIDE_SLOP_PX;
      if (outside) { state.cancelled = true; state.suppress = true; clear(); }
    });
    btn.addEventListener('pointerup', () => {
      if (!state.down) return;
      const wasLong = state.long && !state.cancelled;
      clear();
      if (wasLong) { state.suppress = true; spec.run('alt'); }
    });
    btn.addEventListener('pointercancel', () => { state.cancelled = true; clear(); });
    btn.addEventListener('click', (e) => {
      if (state.suppress) { state.suppress = false; e.preventDefault(); return; }
      spec.run(e.shiftKey ? 'alt' : 'tap');
    });
    btn.addEventListener('contextmenu', (e) => {
      e.preventDefault();
      if (state.pointerType === 'touch') return;
      Fam.ui.menu({ anchor: btn, title: 'Answer', items: [
        { label: COPY.send, icon: 'send', onClick: () => spec.run('send') },
        { label: COPY.draft, icon: 'edit', onClick: () => spec.run('draft') },
      ] });
    });
    btn.addEventListener('focus', () => { if (btn.matches(':focus-visible')) show('tap'); });
    btn.addEventListener('blur', () => { if (!state.down) preview.hidden = true; });
  }

  // ---- Results ------------------------------------------------------------------------------------------------------------

  /** One place that tells the user what a gesture did: sent, queued, put in the box, refused or stale. */
  function report(result, row) {
    const say = (text, tone) => { Fam.a11y.announce(text, tone === 'error' ? 'assertive' : 'polite'); Fam.ui.toast({ text }); };
    if (result.action === 'ignored') return;
    if (result.action === 'sent') Fam.a11y.announce('Sent ' + plainOf(result.text), 'polite');
    else if (result.action === 'queued') say(COPY.queued);
    else if (result.action === 'drafted') say(result.note || D().COPY.drafted);
    else if (result.action === 'stale') say(D().COPY.stale, 'error');
    else if (result.reason) say(result.reason, 'error');
    if (result.ok && row) Fam.store.set(D().STORE.hint, true);
  }

  // ---- One row -----------------------------------------------------------------------------------------------------------

  const ageNode = (row) => h('time', { class: 'dig-age', title: Fam.format.dateTime(row.at) }, D().ageOf(row.at));

  /** Where a long text is cut: at its third line end, else at a space near CLAMP_CHARS; -1 when it is short. Never inside a surrogate pair. O(CLAMP_CHARS). */
  function clampPoint(text) {
    let at = -1;
    for (let line = 0; line < CLAMP_LINES; line += 1) {
      at = text.indexOf('\n', at + 1);
      if (at < 0 || at > CLAMP_CHARS) break;
      if (line === CLAMP_LINES - 1) return at;
    }
    if (text.length <= CLAMP_CHARS) return -1;
    const space = text.lastIndexOf(' ', CLAMP_CHARS);
    if (space > CLAMP_CHARS / 2) return space;
    return text.charCodeAt(CLAMP_CHARS - 1) >= 0xd800 && text.charCodeAt(CLAMP_CHARS - 1) <= 0xdbff ? CLAMP_CHARS - 1 : CLAMP_CHARS;
  }

  function clampedText(row, host, text) {
    const cut = clampPoint(text);
    if (cut < 0) return [h('p', { class: 'dig-text' }, showText(text, true))];
    const id = row.rev + ':text';
    const open = host.expanded.has(id);
    const toggle = h('button', { type: 'button', class: 'dig-more', aria: { expanded: String(open) }, on: { click: () => { if (open) host.expanded.delete(id); else host.expanded.add(id); host.redraw(); } } }, open ? COPY.less : COPY.cancelMore);
    return [h('p', { class: 'dig-text', dataset: { clamped: open ? null : 'true' } }, showText(open ? text : text.slice(0, cut).trimEnd(), true), open ? ' ' : '\u2026 ', toggle)];
  }

  function option(row, i, host) {
    const o = row.options[i];
    if (!o.safe) {
      return h('div', { class: 'dig-optwrap' }, h('div', { class: 'dig-opt dig-opt--unsafe', role: 'group', aria: { label: 'Option with hidden characters' } },
        h('span', { class: 'dig-opt__label' }, showText(o.label, false)), h('span', { class: 'dig-opt__note' }, D().COPY.unsafe)));
    }
    const text = D().answerText(row, i);
    const g = host.gate;
    const sendsByDefault = D().route('tap', o.label, g) === 'send';
    const review = D().needsReview(o.label);
    const preview = h('span', { class: 'dig-preview', hidden: true, 'aria-hidden': 'true' }, h('span', { class: 'dig-preview__mode' }), h('code', { class: 'dig-preview__text' }, text));
    const btn = h('button', {
      type: 'button', class: 'dig-opt', dataset: { option: String(i), recommended: o.recommended ? 'true' : null, review: review ? 'true' : null },
      aria: { disabled: sendsByDefault && !g.send.ok ? 'true' : null, label: o.label + (o.recommended ? ', recommended' : '') + '. ' + (sendsByDefault ? COPY.sends : COPY.drafts) + ' ' + text },
    }, h('span', { class: 'dig-opt__label' }, o.label), o.recommended ? h('span', { class: 'dig-rec' }, COPY.recommended) : null,
    review ? h('span', { class: 'dig-review' }, Fam.icon('edit', { size: 14 }), COPY.review) : null);
    bindPress(btn, preview, {
      sid: host.sid, label: o.label,
      run: (gesture) => host.handle(D().act(host.sid, { key: row.key, option: i, rev: row.rev, gesture }), row),
    });
    return h('div', { class: 'dig-optwrap' }, btn, preview);
  }

  function otherButton(row, host) {
    const label = row.options.length ? COPY.other : COPY.reply;
    return h('div', { class: 'dig-optwrap' }, h('button', { type: 'button', class: 'dig-opt dig-opt--other', dataset: { other: 'true' }, aria: { label: label + ' for ' + row.id }, on: { click: () => host.handle(D().other(host.sid, { key: row.key, rev: row.rev }), row) } }, label));
  }

  const iconButton = (act, icon, label, onClick) => h('button', { type: 'button', class: 'dig-btn', dataset: { act }, title: label, aria: { label }, on: { click: onClick } }, Fam.icon(icon, { size: 18 }));
  const nameOf = (row) => (row.kind === 'question' ? 'question ' + row.id : 'decision ' + row.n);

  // Explain asks the agent for a plain explanation; while one is awaited the button is off and the row says so.
  function explainButton(row, host) {
    const asked = host.awaiting.has(D().explainText(row));
    const button = iconButton('explain', 'question', COPY.explain + ' ' + nameOf(row), () => { if (!asked) host.handle(D().explain(host.sid, { key: row.key, rev: row.rev }), row); });
    if (asked) button.setAttribute('aria-disabled', 'true');
    return [asked ? h('span', { class: 'dig-meta', role: 'status' }, COPY.asked) : null, button];
  }

  function seenButton(row, host) {
    const done = row.state === 'seen';
    const button = iconButton('seen', 'check', done ? 'Decision ' + row.n + ' seen' : 'Mark decision ' + row.n + ' as seen', () => {
      if (done) return;
      D().markSeen(host.sid, row.key, row.msg);
      host.redraw();
    });
    if (done) { button.setAttribute('aria-disabled', 'true'); button.dataset.done = 'true'; }
    return button;
  }

  function questionRow(row, host) {
    const waiting = row.queued ? h('p', { class: 'dig-state', role: 'status' }, COPY.queued) : null;
    const stale = row.stale ? h('p', { class: 'dig-state dig-state--warn', role: 'status' }, D().COPY.stale) : null;
    const opts = h('div', { class: 'dig-opts', role: 'group', aria: { label: 'Answers for ' + row.id } });
    const more = pagedInto(opts, row.options, { key: row.rev, page: OPTION_ROWS, unit: 'answer', draw: (o, i) => option(row, i, host) });
    opts.append(more, otherButton(row, host));
    if (row.queued) opts.setAttribute('aria-disabled', 'true');
    return [h('div', { class: 'dig-head' }, h('code', { class: 'dig-id' }, row.id), ageNode(row), h('div', { class: 'dig-actions' }, explainButton(row, host))),
      clampedText(row, host, row.text), stale, waiting, opts, h('p', { class: 'dig-hint' }, COPY.messageToAgent)];
  }

  function decisionRow(row, host) {
    const meta = [row.choice !== undefined ? 'Chosen: ' + row.choice : null, row.evidence !== undefined ? 'Evidence: ' + row.evidence : null].filter(Boolean).join(' · ');
    const canUndo = D().undoText(row) !== undefined;
    const actions = h('div', { class: 'dig-actions' },
      canUndo ? iconButton('undo', 'discard', COPY.undo + ' decision ' + row.n, () => host.handle(D().undo(host.sid, { key: row.key, rev: row.rev }), row)) : null,
      explainButton(row, host), seenButton(row, host));
    return [h('div', { class: 'dig-head' }, h('span', { class: 'dig-id' }, '#' + row.n), ageNode(row), actions), clampedText(row, host, row.text),
      meta ? h('p', { class: 'dig-meta' }, showText(meta, false)) : null,
      row.source === D().SOURCE_TEXT ? h('p', { class: 'dig-tag' }, COPY.textTag) : null,
      !canUndo && row.undoNote ? h('p', { class: 'dig-meta' }, showText(row.undoNote, false)) : null];
  }

  const identOf = (row) => (row.kind === 'question' ? row.id : '#' + row.n);

  function doneLine(row) {
    const a = row.answer;
    if (row.state === 'answered') return 'Answered: ' + a.text;
    if (row.state === 'elsewhere') return 'Answered in the session: ' + a.text;
    if (row.state === 'undone') return COPY.undone;
    return COPY.superseded;
  }

  /** A row that is no longer open: one muted line, a tap expands it to the full text. A failed or sending answer shows its state and Retry. */
  function doneRow(row, host) {
    const id = row.rev + ':open';
    const open = host.expanded.has(id);
    const send = row.answer && row.answer.send;
    const line = h('button', {
      type: 'button', class: 'dig-line', aria: { expanded: String(open) }, on: { click: () => { if (open) host.expanded.delete(id); else host.expanded.add(id); host.redraw(); } },
    }, Fam.icon(row.state === 'superseded' ? 'history' : 'check', { size: 14 }), h('span', { class: 'dig-line__id' }, identOf(row)), h('span', { class: 'dig-line__text' }, showText(doneLine(row), false)),
    h('span', { class: 'dig-age' }, D().ageOf(row.answer ? row.answer.at : row.at)));
    const status = send === 'sending' ? h('p', { class: 'dig-state', role: 'status' }, COPY.sending)
      : send === 'failed' ? h('p', { class: 'dig-state dig-state--warn', role: 'status' }, COPY.failed, ' ', h('button', { type: 'button', class: 'dig-link', on: { click: () => host.retry(row) } }, COPY.retry)) : null;
    const explain = open && row.kind === 'decision' && row.state !== 'superseded' ? h('div', { class: 'dig-actions' }, explainButton(row, host)) : null;
    return [line, status, open ? clampedText(row, host, row.text) : null, explain];
  }

  /** One item in whatever state it is in. data-state and data-key are for tests and styles. */
  function row(r, host) {
    const standing = r.state === 'open' || r.state === 'seen';
    let body = doneRow;
    if (standing) body = r.kind === 'question' ? questionRow : decisionRow;
    return h('div', { class: 'dig-row', role: 'listitem', dataset: { key: r.key, rev: r.rev, state: r.state, kind: r.kind } }, body(r, host));
  }

  /** Everything that changes how a row looks; a redraw replaces a row only when this changes. */
  const signature = (r, host) => JSON.stringify([r.rev, r.state, r.queued, r.stale, r.answer && r.answer.send, r.answer && r.answer.text, host.gate.send.ok, host.gate.send.reason, host.gate.draft.ok,
    host.gate.bypass, D().answerSends(), r.state !== 'superseded' && host.awaiting.has(D().explainText(r)), Array.from(host.expanded).filter((k) => k.indexOf(r.rev) === 0).join(',')]);

  // ---- Host plumbing shared by the card and the sheet ---------------------------------------------------------------------

  const EXPANDED = new Set(); // revisions whose long text or finished row the user opened (shared by the card and the sheet)

  function makeHost(sid, redraw, extra) {
    const host = Object.assign({ sid, expanded: EXPANDED, redraw, gate: D().gate(sid), awaiting: D().awaiting(sid) }, extra);
    host.handle = (result, r) => { report(result, r); if (result.action === 'stale') redraw(true); if (host.after) host.after(result, r); };
    host.retry = (r) => { if (r.answer) Fam.lib.chat.turns.resend(sid, r.answer.msg); };
    return host;
  }

  /** The one line above the rows that says where taps cannot send (and that the box still works), plus the one-time long-press hint. */
  function gateNote(host, withHint) {
    const g = host.gate;
    const lines = [];
    if (!g.send.ok) lines.push(h('p', { class: 'dig-gate', role: 'status' }, Fam.icon('info', { size: 14 }), h('span', null, g.send.reason)));
    if (g.bypass) lines.push(h('p', { class: 'dig-gate', role: 'status' }, Fam.icon('shield', { size: 14 }), h('span', null, D().COPY.bypass)));
    if (withHint && !Fam.store.get(D().STORE.hint) && !Fam.device.pointerFine()) lines.push(h('p', { class: 'dig-hint dig-hint--once' }, hint()));
    return lines;
  }

  // ---- The card in a reply ------------------------------------------------------------------------------------------------

  function noteFor(note) {
    return h('p', { class: 'dig-note' }, Fam.icon('info', { size: 14 }), note.status === 'version' ? COPY.versionNote : COPY.unreadableNote);
  }

  function card(sid, msgId) {
    const root = h('section', { class: 'dig-card', dataset: { digestCard: 'true', msg: msgId }, aria: { label: COPY.title } });
    const host = makeHost(sid, () => paint());
    function paint() {
      host.gate = D().gate(sid);
      host.awaiting = D().awaiting(sid);
      const { rows, index } = D().rowsOf(sid);
      const mine = rows.filter((r) => r.msg === msgId);
      const block = index.blockOf(msgId) || { invalid: 0 };
      const counts = { waiting: mine.filter((r) => r.state === 'open' && r.kind === 'question').length, decided: mine.filter((r) => r.state === 'open' && r.kind === 'decision').length };
      Fam.clear(root);
      const open = h('button', { type: 'button', class: 'dig-link dig-open', aria: { label: COPY.open + ' decisions, reply at ' + Fam.format.time(mine.length ? mine[0].at : 0) }, on: { click: () => Fam.ui.open('SC-102', { sessionId: sid, anchor: open }) } }, COPY.open);
      root.append(h('div', { class: 'dig-card__head' }, h('div', { class: 'dig-card__title', role: 'heading', 'aria-level': '4' }, COPY.title),
        h('span', { class: 'dig-card__sum' }, D().summary(counts)), open));
      gateNote(host, true).forEach((n) => root.append(n));
      const list = h('div', { class: 'dig-rows', role: 'list', aria: { label: 'Items' } });
      const more = pagedInto(list, mine, { key: 'card:' + msgId, page: CARD_ROWS, unit: 'item', draw: (r) => row(r, host) });
      root.append(list, more);
      if (block.invalid) root.append(h('p', { class: 'dig-note' }, Fam.icon('info', { size: 14 }), invalidNote(block.invalid)));
    }
    paint();
    return root;
  }

  /**
   * The parts of a reply for chat-01: the text around the block stays Markdown, the fence becomes the card. Only replies of the main thread are
   * read: the entry must be in the session's own index (a subagent's text, a tool result or a shell record never is).
   */
  function parts(entry, env) {
    if (!env || !env.sessionId || typeof entry.text !== 'string') return null;
    const block = D().blockOf(env.sessionId, entry.id);
    if (!block) return null;
    const seg = D().segments(entry.text);
    if (!seg) return null;
    return seg.parts.map((p) => {
      if (p.kind === 'md') return { md: p.text };
      if (p.kind === 'note') return { node: noteFor(p.note) };
      return { node: card(env.sessionId, entry.id) };
    });
  }

  // ---- The sheet (SC-102) -------------------------------------------------------------------------------------------------

  const SECTION_ORDER = Object.freeze([
    { id: 'waiting', title: COPY.waitingTitle },
    { id: 'decided', title: COPY.decidedTitle },
    { id: 'earlier', title: COPY.earlierTitle, collapsed: true },
  ]);

  function sheet(ctx, sid) {
    const summaryEl = h('p', { class: 'dig-summary', role: 'status' });
    const gateHost = h('div', { class: 'dig-gates' });
    const bar = h('button', { type: 'button', class: 'dig-newbar', hidden: true });
    const barSlot = h('div', { class: 'dig-newslot' }, bar); // zero height, floats at the bottom edge: a bar that appears moves no row
    const empty = h('div', { class: 'dig-empty', hidden: true }, Fam.ui.emptyState({ icon: 'checklist', title: COPY.emptyTitle, text: COPY.emptyText }));
    const sectionsEl = h('div', { class: 'dig-sections' });
    const query = h('input', { type: 'search', class: 'dig-search', placeholder: COPY.search, autocomplete: 'off', aria: { label: COPY.search } });
    const found = h('p', { class: 'dig-summary', role: 'status', hidden: true });
    ctx.body.append(h('div', { class: 'dig-sheet' }, summaryEl, query, found, gateHost, empty, sectionsEl, barSlot));
    let tokens = [];
    const folded = new Map(); // rev and answer -> the folded text searched, so a keystroke does not fold every row again
    const matchesQuery = (r) => {
      if (!tokens.length) return true;
      const id = r.rev + '|' + ((r.answer && r.answer.text) || '');
      if (!folded.has(id)) folded.set(id, D().searchText(r));
      return D().matches(folded.get(id), tokens);
    };

    const recs = new Map(); // rev -> {el, sig}
    const limits = { waiting: PAGE_ROWS, decided: PAGE_ROWS, earlier: PAGE_ROWS };
    const openEarlier = { value: false };
    let layout = null; // {waiting:[rev], decided:[rev], earlier:[rev]} frozen until "N new. Show" or a reopen: no row moves under the pointer
    let known = new Set();
    let lastCount = '';
    let announceTimer = null;
    const host = makeHost(sid, (relayout) => draw(Boolean(relayout)), { after: (result, r) => afterAct(result, r) });

    function afterAct(result, r) {
      if (result.action === 'drafted') { ctx.close(); const field = document.querySelector('.chat02-field'); if (field) field.focus(); return; }
      if (result.action === 'sent' || result.action === 'queued') focusNext(r);
    }

    /** After a send the focus goes to the next waiting item's options, never into the composer (a keyboard or TalkBack user stays in the list). */
    function focusNext(r) {
      const rows = Array.from(sectionsEl.querySelectorAll('.dig-row[data-kind="question"][data-state="open"]'));
      const at = rows.findIndex((el) => el.dataset.rev === r.rev);
      const next = rows.slice(at + 1).concat(rows.slice(0, Math.max(0, at))).find((el) => el.querySelector('button.dig-opt:not([aria-disabled="true"])'));
      const target = next && next.querySelector('button.dig-opt:not([aria-disabled="true"])');
      if (target) target.focus({ preventScroll: false });
    }

    function snapshot(rows) {
      layout = { waiting: [], decided: [], earlier: [] };
      known = new Set();
      rows.forEach((r) => { layout[r.section].push(r.rev); known.add(r.rev); });
      recs.forEach((rec) => rec.el.remove());
      recs.clear();
      Fam.clear(sectionsEl);
    }

    function sectionNode(spec, byRev) {
      const revs = layout[spec.id].filter((rev) => byRev.has(rev) && matchesQuery(byRev.get(rev)));
      const shown = revs.slice(0, limits[spec.id]);
      const collapsed = spec.collapsed && !openEarlier.value && !tokens.length;
      const head = spec.collapsed
        ? h('button', { type: 'button', class: 'dig-sechead dig-sechead--toggle', aria: { expanded: String(!collapsed) }, on: { click: () => { openEarlier.value = !openEarlier.value; draw(false, true); } } },
          h('span', null, spec.title + ' (' + revs.length + ')'), Fam.icon(collapsed ? 'chevron-right' : 'chevron-down', { size: 14 }))
        : h('h3', { class: 'dig-sechead' }, spec.title + ' (' + revs.length + ')');
      const list = h('div', { class: 'dig-seclist', role: 'list', hidden: collapsed, aria: { label: spec.title } });
      shown.forEach((rev) => { const rec = recs.get(rev); if (rec) list.append(rec.el); });
      const more = revs.length > shown.length ? h('button', { type: 'button', class: 'dig-link', on: { click: () => { limits[spec.id] += PAGE_ROWS; draw(false, true); } } }, COPY.more) : null;
      return h('section', { class: 'dig-section', dataset: { section: spec.id }, hidden: revs.length === 0 }, head, list, more);
    }

    // Rows are keyed by revision; one is rebuilt only when its signature changes, so focus and scroll stay while state changes in place.
    function draw(relayout, rebuild) {
      host.gate = D().gate(sid);
      host.awaiting = D().awaiting(sid);
      const { rows, counts } = D().rowsOf(sid);
      const byRev = new Map(rows.map((r) => [r.rev, r]));
      if (!layout || relayout || !rows.length) snapshot(rows);
      const fresh = rows.filter((r) => !known.has(r.rev)).length;
      bar.hidden = fresh === 0;
      bar.textContent = newBar(fresh);
      let changed = rebuild || recs.size === 0;
      Object.keys(layout).forEach((section) => layout[section].forEach((rev) => {
        const r = byRev.get(rev);
        if (!r) return;
        const sig = signature(r, host);
        const rec = recs.get(rev);
        if (rec && rec.sig === sig) return;
        const el = row(r, host);
        if (rec) rec.el.replaceWith(el); else changed = true;
        recs.set(rev, { el, sig });
      }));
      if (changed) { Fam.clear(sectionsEl); SECTION_ORDER.forEach((spec) => sectionsEl.append(sectionNode(spec, byRev))); }
      const hits = tokens.length ? rows.filter(matchesQuery).length : 0;
      query.hidden = rows.length === 0;
      found.hidden = !tokens.length;
      found.textContent = hits ? hits + ' of ' + rows.length : COPY.noMatch;
      empty.hidden = rows.length > 0;
      summaryEl.textContent = D().summary(counts);
      summaryEl.hidden = rows.length === 0;
      Fam.clear(gateHost);
      gateNote(host, true).forEach((n) => gateHost.append(n));
      announceCount(counts.waiting);
      const first = sectionsEl.querySelector('.dig-row[data-state="open"][data-kind="question"] button.dig-opt:not([aria-disabled="true"])');
      sectionsEl.querySelectorAll('[data-autofocus]').forEach((n) => n.removeAttribute('data-autofocus'));
      if (first) first.setAttribute('data-autofocus', '');
    }

    /** One polite announcement of the waiting count, debounced so a burst reads once. */
    function announceCount(waiting) {
      const text = plural(waiting, 'decision waiting', 'decisions waiting');
      if (text === lastCount) return;
      const first = lastCount === '';
      lastCount = text;
      if (first) return;
      if (announceTimer) announceTimer.cancel();
      announceTimer = ctx.after(NEW_ANNOUNCE_MS, () => ctx.announce(text, 'polite'));
    }

    query.addEventListener('input', () => { tokens = D().words(query.value); draw(false, true); });
    // The first Escape clears the search, the next closes the sheet.
    query.addEventListener('keydown', (e) => { if (e.key === 'Escape' && query.value) { e.preventDefault(); e.stopPropagation(); query.value = ''; tokens = []; draw(false, true); } });
    bar.addEventListener('click', () => { draw(true); const first = sectionsEl.querySelector('button.dig-opt:not([aria-disabled="true"])'); if (first) first.focus(); });
    ctx.subscribe('transcripts.' + sid, () => draw(false));
    ctx.subscribe('ui.digest.seen.' + sid, () => draw(false));
    ctx.subscribe('ui.queue.' + sid, () => draw(false));
    ctx.subscribe('sessions', () => draw(false));
    ctx.subscribe('computers', () => draw(false));
    ctx.subscribe('ui.shell.' + sid, () => draw(false));
    ctx.subscribe('ui.composer.' + sid, () => draw(false));
    ctx.subscribe('ui.forceState', () => draw(false));
    ctx.subscribe('settings.digestAnswerSends', () => draw(false));
    draw(true);
  }

  Fam.lib.system.digestUi = { parts, card, row, sheet, showText, COPY };
}(window.Fam = window.Fam || {}));
