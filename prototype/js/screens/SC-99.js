/*
 * SC-99 Side question (owner "owner feedback 2026-12-22", feature 2; lib chat-18). A centred popup modal (picker rules, 520 px) where the
 * user asks a quick question about the current session WITHOUT adding it to the conversation, like the CLI's /btw: the answer lives in this
 * dialog only (never in the transcript), it works while a turn runs and does not interrupt it, it uses no tools, and the dialog can be
 * dismissed at any time (Esc, scrim, Back); an answer in progress keeps running and is there when the dialog is opened again.
 *
 * Params: sessionId, quote? ("Ask about this": the input starts with the selected text, the user adds the question), question? (ask at once; "/btw <question>" in the composer or the Command menu; kept in the box when nothing can be asked now), draft? (text for the box), from? ('SC-22' adds a back button).
 * Entry points: composer + menu > Side question, typing "/btw <question>" in the composer, Command menu > Session > Side question.
 * Layout: title row (icon, "Side question", muted "/btw", Clear) > ONE scroller (earlier questions dimmed, the current question and its
 * state) > a pinned question row (input + Ask). States: empty (hint + three example questions), asking (working dots), answer (Markdown,
 * Copy as raw Markdown), error (cause + Retry), offline or read-only (reason, input disabled; earlier answers stay readable), a folder not trusted yet (the same, with
 * "Open Terminal", where the computer asks for it).
 * Keyboard: Enter asks, Esc closes; earlier rows are buttons. Complexity: O(exchanges) per redraw; none are dropped (DEC-150), the older ones sit behind "Show N older".
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;

  const SESSION_FILE_SCREEN = 'SC-31';
  const QUOTE_PREFIX = 'About \u201c';
  const QUOTE_SUFFIX = '\u201d: ';
  const COPIED = 'Answer copied';
  const COPY = Object.freeze({
    title: 'Side question',
    placeholder: 'Ask about this session\u2026',
    intro: 'Ask a quick question about this session. It is not added to the conversation, uses no tools and does not interrupt the agent.',
    footnote: 'From this conversation only. Not saved in it.',
    errorTitle: 'Could not get an answer',
    cleared: 'Side questions cleared',
    gone: 'This session no longer exists',
  });
  const SUGGESTIONS = Object.freeze(['Which file did you change last?', 'Summarise what you did so far', 'Which tools did you use?']);
  const sq = () => Fam.lib.chat.sideQuestion;

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id) || null;
  const oneLine = (text) => Fam.text.prose(String(text || '').replace(/\s+/g, ' ').trim());

  function copyAnswer(text) {
    const copier = Fam.lib.system && Fam.lib.system.onboarding && Fam.lib.system.onboarding.copyText;
    if (copier) { copier(text); Fam.ui.toast({ text: COPIED }); return; }
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).then(() => Fam.ui.toast({ text: COPIED }), () => Fam.ui.toast({ text: 'Could not copy' }));
  }

  function answerNode(ctx, sessionId, exchange) {
    const show = (e) => { ctx.close(); Fam.router.setSupport(SESSION_FILE_SCREEN, { ownerId: sessionId, pathB64: Fam.b64.encode(e.path), line: e.line ? String(e.line) : undefined }); };
    const handlers = { openFile: (e) => Fam.lib.system.replyLinks.open(sessionId, e, show) };
    const copy = Fam.ui.iconButton({ icon: 'copy', label: 'Copy answer', size: 16, onClick: () => copyAnswer(exchange.answer) });
    return h('div', { class: 'sc99__answer', aria: { label: 'Answer' }, role: 'group' },
      h('div', { class: 'sc99__md fam-tx-assistant' }, Fam.lib.chat.renderMarkdown(exchange.answer, handlers, sessionId)),
      h('div', { class: 'sc99__foot' }, h('span', { class: 'sc99__note' }, COPY.footnote), copy));
  }

  function stateNode(ctx, sessionId, exchange, retry) {
    if (exchange.status === 'asking') {
      return h('div', { class: 'sc99__asking', role: 'status' }, Fam.lib.chat.workingLine({ verb: 'Answering' }));
    }
    if (exchange.status === 'error') {
      return h('div', { class: 'sc99__error', role: 'alert' }, Fam.icon('error', { size: 16 }),
        h('div', { class: 'sc99__errtext' }, h('strong', null, COPY.errorTitle), h('span', null, exchange.error)),
        Fam.ui.button({ label: 'Retry', variant: 'tonal', disabled: !retry.enabled, onClick: retry.run }));
    }
    return answerNode(ctx, sessionId, exchange);
  }

  function questionNode(exchange) {
    return h('div', { class: 'sc99__q' }, Fam.icon('comment', { size: 16 }), h('p', { class: 'sc99__qtext' }, Fam.text.prose(exchange.question)));
  }

  function earlierRows(earlier, onPick, olderShown, onShowOlder) {
    const newest = earlier.slice().reverse();
    const shown = olderShown ? newest : newest.slice(0, sq().SHOWN_EARLIER);
    const older = newest.length - shown.length;
    return h('div', { class: 'sc99__earlier', role: 'group', aria: { label: 'Earlier side questions' } },
      shown.map((x) => h('button', { type: 'button', class: 'sc99__prev', on: { click: () => onPick(x.id) } },
        h('span', { class: 'sc99__prevq' }, oneLine(x.question)), h('span', { class: 'sc99__preva' }, x.status === 'answered' ? oneLine(x.answer) : (x.status === 'asking' ? 'Answering\u2026' : 'No answer')))),
      older > 0 ? h('button', { type: 'button', class: 'sc99__older', on: { click: onShowOlder } }, 'Show ' + older + ' older') : null);
  }

  function render(ctx) {
    const sessionId = ctx.params.sessionId;
    if (!sessionOf(sessionId)) {
      ctx.body.append(Fam.ui.emptyState({ icon: 'trash', title: COPY.gone }));
      return;
    }
    let viewId = null;
    let olderShown = false;
    const seen = new Map();
    const clear = Fam.ui.iconButton({ icon: 'clear-all', label: 'Clear side questions', size: 16, onClick: () => {
      const removed = sq().clear(sessionId);
      viewId = null;
      ctx.announce(COPY.cleared, 'polite');
      Fam.ui.toast({ text: COPY.cleared, action: { label: 'Undo', onClick: () => sq().restore(sessionId, removed) } });
    } });
    const trailing = h('span', { class: 'sc99__tools' }, h('span', { class: 'sc99__cmd', 'aria-hidden': 'true' }, '/btw'), clear);
    const host = Fam.lib.chat.cmdSheet.mount(ctx, { icon: 'comment', title: COPY.title, trailing }).list;
    host.classList.add('sc99__host');

    const input = h('input', {
      type: 'text', class: 'sc99__input', placeholder: COPY.placeholder, 'aria-label': COPY.title, autocomplete: 'off', spellcheck: 'false',
      dataset: Fam.device.pointerFine() || Fam.shell.keyboardActive() || ctx.params.quote ? { autofocus: '' } : { noAutofocus: '' },
    });
    const send = Fam.ui.iconButton({ icon: 'send', label: 'Ask', size: 16, onClick: () => submit(input.value) });
    const row = h('form', { class: 'sc99__ask', on: { submit: (e) => { e.preventDefault(); submit(input.value); } } }, input, send);
    host.parentElement.append(row);

    function submit(text) {
      const result = sq().ask(sessionId, text);
      if (!result.ok) { if (result.reason !== 'empty') ctx.announce(sq().REASON[result.reason] || sq().availability(sessionId).reason || 'Could not ask', 'assertive'); return; }
      input.value = '';
      viewId = null;
      input.focus({ preventScroll: true });
    }

    // Ask is enabled when the session can take a question, none is being answered and the box has text. O(exchanges).
    function syncControls() {
      const exchanges = sq().list(sessionId);
      const gate = sq().availability(sessionId);
      const asking = exchanges.some((x) => x.status === 'asking');
      input.disabled = !gate.ok;
      input.placeholder = gate.ok ? COPY.placeholder : 'Not available';
      send.disabled = !gate.ok || asking || !input.value.trim();
      clear.hidden = exchanges.length === 0;
    }

    function announceChanges(exchanges) {
      exchanges.forEach((x) => {
        if (seen.get(x.id) !== x.status && x.status !== 'asking') ctx.announce(x.status === 'answered' ? 'Answer ready' : 'Could not get an answer', 'polite');
        seen.set(x.id, x.status);
      });
    }

    function empty(gate) {
      if (!gate.ok) {
        const status = h('div', { class: 'fam-picker__status', role: 'status' }, Fam.icon('info', { size: 16 }), h('span', null, gate.reason));
        return gate.kind === 'untrusted' ? h('div', { class: 'sc99__gate' }, status, Fam.ui.button({ label: 'Open Terminal', variant: 'tonal', onClick: askTrust })) : status;
      }
      return h('div', { class: 'sc99__empty' }, h('p', { class: 'sc99__intro' }, COPY.intro),
        h('div', { class: 'sc99__suggest', role: 'group', aria: { label: 'Examples' } }, SUGGESTIONS.map((text) => h('button', { type: 'button', class: 'sc99__sugg', on: { click: () => submit(text) } }, Fam.icon('comment', { size: 16 }), h('span', null, text)))));
    }

    // The computer asks its own trust question in the terminal (SC-13); the app never answers it.
    // This dialog closes first, so it does not stand over the terminal; once the folder is trusted it is back with the question in the box.
    async function askTrust() {
      const { computerId, cwd } = sessionOf(sessionId);
      const draft = input.value;
      ctx.close();
      const result = await Fam.ui.open('SC-13', { computerId, sessionId, path: cwd }).closed;
      if (!result || !result.trusted) return;
      Fam.lib.sessions.trustFolder(computerId, cwd);
      Fam.router.closeSupport();
      Fam.ui.open('SC-99', { sessionId, draft });
    }

    function draw() {
      const exchanges = sq().list(sessionId);
      const gate = sq().availability(sessionId);
      const current = exchanges.find((x) => x.id === viewId) || exchanges[exchanges.length - 1] || null;
      Fam.clear(host);
      if (!current) host.append(empty(gate));
      else {
        const earlier = exchanges.filter((x) => x !== current);
        const block = h('section', { class: 'sc99__current', tabindex: '-1', aria: { label: 'Current side question' } }, questionNode(current),
          stateNode(ctx, sessionId, current, { enabled: gate.ok, run: () => sq().retry(sessionId, current.id) }));
        const parts = [];
        if (earlier.length) parts.push(earlierRows(earlier, (id) => { viewId = id; draw(); host.querySelector('.sc99__current').focus(); }, olderShown, () => { olderShown = true; draw(); }));
        if (!gate.ok) parts.push(empty(gate));
        host.append(...parts, block);
        host.scrollTop = host.scrollHeight;
      }
      syncControls();
      announceChanges(exchanges);
    }

    ctx.listen(input, 'input', syncControls);
    ctx.subscribe('ui.btw.' + sessionId, draw);
    ctx.subscribe('computers', draw);
    ctx.subscribe('trust.folders', draw);
    ctx.subscribe('ui.forceState', draw);
    draw();
    const quoted = (ctx.params.quote || '').replace(/\s+/g, ' ').trim();
    if (quoted) {
      input.value = QUOTE_PREFIX + quoted + QUOTE_SUFFIX; // "Ask about this" (H-11): the selection leads, the user types the question after it
      input.focus({ preventScroll: true });
      input.setSelectionRange(input.value.length, input.value.length);
      syncControls();
    }
    const initial = (ctx.params.question || '').trim();
    if (initial && sq().availability(sessionId).ok) submit(initial);
    else if (initial || ctx.params.draft) { input.value = initial || ctx.params.draft; syncControls(); }
  }

  Fam.registerScreen('SC-99', {
    title: COPY.title, module: 'chat', kind: 'sheet', size: 'pmd', headless: true, picker: true,
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    render,
  });
}(window.Fam = window.Fam || {}));
