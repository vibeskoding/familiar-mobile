/*
 * chat-11: transcript interactions (owner b09-chat-screen). Exposes Fam.lib.chat.quote and Fam.lib.chat.messageMenu.
 * Call at RENDER time; every listener goes through ctx.
 *
 *   quote.mount(ctx, {root, scope, onQuote(text), onAsk(text)})
 *       Selecting text inside `scope` (the transcript list) shows a floating selection menu next to the selection (touch
 *       long-press selection triggers the same selectionchange): Copy, Quote and "Ask about this" (H-11). Copy copies the
 *       selection; Quote calls onQuote(text); Ask calls onAsk(text) (SC-99 with the quote). Quote and Ask clear the selection, Copy
 *       too. The selection survives live updates of the transcript (the menu only follows it). `root` is the positioned screen root
 *       the menu lives in.
 *   messageMenu.open({sessionId, entry, anchor, composer, readOnly})
 *       The user-message menu: Rewind to here, Fork from here, Edit and resend, Copy. Rewind and Edit confirm first
 *       (Cancel has focus) and wait for an idle session; both pre-fill the composer with the message text; Fork opens the new
 *       session with the text in its draft. composer() returns the composer handle, readOnly() the read-only kind or null.
 *   messageMenu.rewind({sessionId, entry, prefill(text)})
 *       The rewind question, also behind /rewind (SC-22): the message, what leaves the conversation, what to restore (conversation, code and
 *       conversation, code), then the result. A refusal or a failure stays in the dialog with its reason and "Open Terminal".
 *   messageMenu.bindLongPress(ctx, scope, onMessage(entryId, bubbleEl))
 *       Long-press (touch) or right-click on a user bubble inside `scope` calls onMessage.
 * Complexity: selection handling is O(1) per selectionchange; the menu is built on demand.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const QUOTE_LABEL = 'Quote';
  const COPY_LABEL = 'Copy';
  const ASK_LABEL = 'Ask about this';
  const MENU_LABEL = 'Selection actions';
  const CHIP_GAP_PX = 6;
  const BUBBLE = '.fam-tx-bubble';
  // chat-01 adds a visually hidden speaker label to every message; it is not part of a quote.
  const SPOKEN_PREFIX = /^(Assistant|You|Error):\s*/;

  // ---- Quote chip ------------------------------------------------------------------------------------------------

  function mountQuote(ctx, opts) {
    const action = (icon, label, name, onClick) => {
      const button = h('button', { type: 'button', class: 'chat11-quote__act', aria: { label: name } }, Fam.icon(icon, { size: 16 }), h('span', null, label));
      button.addEventListener('click', () => {
        const value = text;
        document.getSelection().removeAllRanges();
        hide();
        if (value) onClick(value);
      });
      return button;
    };
    const copy = action('copy', COPY_LABEL, 'Copy selection', (value) => {
      Fam.lib.chat.copyText(value).then((ok) => { Fam.ui.toast({ text: ok ? 'Copied' : 'Could not copy' }); if (ok) ctx.announce('Copied', 'polite'); });
    });
    const chip = h('div', { class: 'chat11-quote', role: 'toolbar', hidden: true, aria: { label: MENU_LABEL } },
      copy, action('format_quote', QUOTE_LABEL, 'Quote selection in the message', opts.onQuote),
      opts.onAsk ? action('comment-discussion', ASK_LABEL, 'Ask about this selection', opts.onAsk) : null);
    opts.root.append(chip);
    let text = '';

    function hide() { chip.hidden = true; text = ''; }

    function selectionInScope() {
      const sel = document.getSelection();
      if (!sel || sel.isCollapsed || !sel.rangeCount) return null;
      const range = sel.getRangeAt(0);
      const node = range.commonAncestorContainer;
      const host = node.nodeType === Node.ELEMENT_NODE ? node : node.parentElement;
      const value = sel.toString().replace(SPOKEN_PREFIX, '').trim();
      return host && opts.scope.contains(host) && value ? { range, value } : null;
    }

    function place(range) {
      const scale = Fam.device && Fam.device.scale ? Fam.device.scale() : 1;
      const rootRect = opts.root.getBoundingClientRect();
      const rect = range.getBoundingClientRect();
      if (rect.bottom < rootRect.top || rect.top > rootRect.bottom) { chip.hidden = true; return; }
      chip.hidden = false;
      const width = chip.offsetWidth * scale;
      const height = chip.offsetHeight * scale;
      const above = rect.top - rootRect.top - height - CHIP_GAP_PX * scale;
      const top = above > 0 ? above : rect.bottom - rootRect.top + CHIP_GAP_PX * scale;
      const left = Math.min(Math.max(0, rect.left - rootRect.left), rootRect.width - width);
      chip.style.top = top / scale + 'px';
      chip.style.left = left / scale + 'px';
    }

    function onSelection() {
      const hit = selectionInScope();
      if (!hit) { hide(); return; }
      text = hit.value;
      place(hit.range);
    }

    // Keep the selection while the chip is pressed.
    chip.addEventListener('pointerdown', (e) => e.preventDefault());
    ctx.listen(document, 'selectionchange', onSelection);
    ctx.listen(opts.root, 'scroll', onSelection, { capture: true, passive: true });
    ctx.onDispose(() => chip.remove());
  }

  // ---- Message menu ----------------------------------------------------------------------------------------------

  const REWIND_MS = 600;
  const REWIND_CHOICES = Object.freeze([
    { value: 'conversation', label: 'Conversation only', needsEdits: false },
    { value: 'both', label: 'Code and conversation', needsEdits: true },
    { value: 'code', label: 'Code only', needsEdits: true },
  ]);
  const REWIND = Object.freeze({
    title: 'Rewind the conversation?',
    message: 'Back to before this message:',
    choice: 'What to restore',
    codeNote: 'Restored files go back whole, losing later changes by anyone. Changes made by shell commands are not undone.',
    codeNone: 'No file was changed from this message on.',
    running: 'Rewinding...',
    done: 'Rewound',
    busy: 'Stop the turn first. A rewind needs an idle session.',
    waiting: 'The session waits for your answer. Answer it first.',
    changed: 'The conversation changed. Close this and try again.',
    failed: 'The rewind could not be started. Nothing was changed.',
  });
  const CONFIRM_EDIT = 'The message goes back to the composer. This message and later ones stay in the history as rewound.';

  function prefill(composer, text) {
    if (composer && !composer.prefill(text)) composer.focus();
  }

  const laterText = (later) => {
    const own = later ? ', ' + (later === 1 ? 'one later message' : later + ' later messages') + ' of yours among them' : '';
    return 'This message and everything after it leave the conversation' + own + '. They stay in the history as rewound, and the message returns to the box.';
  };

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const isWorking = (id) => { const session = sessionOf(id); return Boolean(session) && Fam.model.shownStateOf(session) === 'working'; };

  /** Why a rewind cannot run now, or ''. */
  function refusal(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return REWIND.changed;
    const info = Fam.lib.system.connectionInfo(session.computerId);
    if (!info.writable) return 'Needs a connection to ' + Fam.text.safe(info.name) + '.';
    if ((Fam.lib.chat.turns.holdOf(sessionId) || {}).kind === 'card') return REWIND.waiting;
    return isWorking(sessionId) ? REWIND.busy : '';
  }

  function openRewind(o) {
    const { sessionId, entry } = o;
    const { history } = Fam.lib.chat;
    const facts = history.rewindFacts(sessionId, entry.id);
    if (!facts) return;
    const body = h('div', { class: 'chat11-rewind' });
    const handle = Fam.ui.dialog({ title: REWIND.title, body, dismissible: true });
    const line = (text, attrs) => h('p', Object.assign({ class: 'chat11-rewind__note' }, attrs), text);
    const quote = () => h('blockquote', { class: 'chat11-rewind__quote' }, Fam.text.prose(facts.text));
    const buttons = (...nodes) => h('div', { class: 'chat11-rewind__buttons' }, nodes);

    function refused(reason) {
      const close = Fam.ui.button({ label: 'Close', variant: 'text', onClick: () => handle.close() });
      const terminal = Fam.ui.button({ label: 'Open Terminal', variant: 'filled', onClick: () => { handle.close(); Fam.lib.chat.openTab(sessionId, 'terminal'); } });
      body.replaceChildren(quote(), line(reason, { role: 'alert' }), buttons(close, terminal));
      close.focus();
    }

    function run(choice) {
      const reason = refusal(sessionId);
      if (reason) { refused(reason); return; }
      if (Fam.store.get('ui.forceState') === 'error') { refused(REWIND.failed); return; }
      const result = history.rewind(sessionId, entry.id, choice);
      if (!result.ok) { refused(REWIND.changed); return; }
      handle.close();
      Fam.a11y.announce(REWIND.done, 'polite');
      if (result.text) o.prefill(result.text);
    }

    const reason = refusal(sessionId);
    if (reason) { refused(reason); return; }
    const group = Fam.ui.radioGroup({ label: REWIND.choice, options: REWIND_CHOICES, value: 'conversation' });
    const inputs = Array.from(group.el.querySelectorAll('input'));
    inputs.forEach((input, i) => { input.disabled = REWIND_CHOICES[i].needsEdits && !facts.edits; });
    const note = line(facts.edits ? REWIND.codeNote : REWIND.codeNone);
    const cancel = Fam.ui.button({ label: 'Cancel', variant: 'text', onClick: () => handle.close() });
    const confirm = Fam.ui.button({ label: 'Rewind', variant: 'danger', onClick: () => {
      const choice = group.value();
      [cancel, confirm].concat(inputs).forEach((control) => { control.disabled = true; });
      note.setAttribute('role', 'status');
      note.textContent = REWIND.running;
      Fam.clock.after(REWIND_MS, () => { if (body.isConnected) run(choice); });
    } });
    body.append(line(REWIND.message), quote(), line(laterText(facts.later)), h('p', { class: 'chat11-rewind__legend' }, REWIND.choice), group.el, note, buttons(cancel, confirm));
    cancel.focus();
  }

  async function editFlow(o) {
    const reason = refusal(o.sessionId);
    if (reason) { Fam.ui.toast({ text: reason }); return; }
    const confirmed = await Fam.ui.confirm({ title: 'Edit and resend?', text: CONFIRM_EDIT, confirmLabel: 'Edit', cancelLabel: 'Cancel', tone: 'danger' });
    if (!confirmed) return;
    const result = Fam.lib.chat.history.rewind(o.sessionId, o.entry.id);
    if (result.ok) prefill(o.composer(), result.text);
  }

  function forkFlow(o) {
    const result = Fam.lib.chat.history.fork(o.sessionId, o.entry.id);
    if (!result.ok) return;
    Fam.store.set('ui.drafts.' + result.id, result.text);
    Fam.router.show('SC-15', { sessionId: result.id });
    Fam.ui.toast({ text: 'Forked into a new session' });
  }

  function openMenu(o) {
    const readOnly = Boolean(o.readOnly());
    const locked = readOnly || isWorking(o.sessionId);
    const reason = readOnly ? 'Read-only here' : (locked ? 'Stop the turn first' : undefined);
    Fam.ui.menu({
      anchor: o.anchor, title: 'Message',
      items: [
        { label: 'Rewind to here', icon: 'history', disabled: locked, hint: reason, onClick: () => openRewind({ sessionId: o.sessionId, entry: o.entry, prefill: (text) => prefill(o.composer(), text) }) },
        { label: 'Fork from here', icon: 'fork_right', onClick: () => forkFlow(o) },
        { label: 'Edit and resend', icon: 'edit', disabled: locked, hint: reason, onClick: () => editFlow(o) },
        { label: 'Copy', icon: 'copy', onClick: () => Fam.lib.sessions.actions.copyText(o.entry.text || '', { label: 'Message' }) },
      ],
    });
  }

  function bindLongPress(ctx, scope, onMessage) {
    let timer = null;
    const cancel = () => { if (timer !== null) { clearTimeout(timer); timer = null; } };
    const bubbleOf = (e) => e.target.closest && e.target.closest(BUBBLE);
    const itemOf = (bubble) => bubble.closest('.fam-tx-item[data-type="user"]');
    // Input-gesture timer (a real press duration, as in Fam.ui.contextMenu), not simulated behaviour.
    ctx.listen(scope, 'pointerdown', (e) => {
      const bubble = e.pointerType === 'touch' ? bubbleOf(e) : null;
      if (!bubble || !itemOf(bubble)) return;
      timer = setTimeout(() => { timer = null; onMessage(itemOf(bubble).dataset.key, bubble); }, Fam.config.longPressMs);
    });
    ['pointerup', 'pointermove', 'pointercancel', 'pointerleave'].forEach((t) => ctx.listen(scope, t, cancel));
    ctx.listen(scope, 'contextmenu', (e) => {
      const bubble = bubbleOf(e);
      if (!bubble || !itemOf(bubble)) return;
      e.preventDefault();
      onMessage(itemOf(bubble).dataset.key, bubble);
    });
    ctx.onDispose(cancel);
  }

  Fam.lib.chat.quote = { mount: mountQuote };
  Fam.lib.chat.messageMenu = { open: openMenu, rewind: openRewind, bindLongPress };
}(window.Fam = window.Fam || {}));
