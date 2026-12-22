/*
 * chat-11: transcript interactions (owner b09-chat-screen). Exposes Fam.lib.chat.quote and Fam.lib.chat.messageMenu.
 * Call at RENDER time; every listener goes through ctx.
 *
 *   quote.mount(ctx, {root, scope, onQuote(text)})
 *       Selecting text inside `scope` (the transcript list) shows a floating "Quote" chip next to the selection (touch
 *       long-press selection triggers the same selectionchange). Tapping the chip calls onQuote(text) and clears the
 *       selection. `root` is the positioned screen root the chip lives in.
 *   messageMenu.open({sessionId, entry, anchor, composer, readOnly})
 *       The user-message menu: Rewind to here, Fork from here, Edit and resend, Copy. Rewind and Edit confirm first
 *       (Cancel has focus); both pre-fill the composer with the message text; Fork opens the new session with the text
 *       in its draft. composer() returns the composer handle, readOnly() the read-only kind or null.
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
  const CHIP_GAP_PX = 6;
  const BUBBLE = '.fam-tx-bubble';
  // chat-01 adds a visually hidden speaker label to every message; it is not part of a quote.
  const SPOKEN_PREFIX = /^(Assistant|You|Error):\s*/;

  // ---- Quote chip ------------------------------------------------------------------------------------------------

  function mountQuote(ctx, opts) {
    const chip = h('button', { type: 'button', class: 'chat11-quote', hidden: true, 'aria-label': 'Quote selection in the message' },
      Fam.icon('format_quote', { size: 16 }), h('span', null, QUOTE_LABEL));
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
    chip.addEventListener('click', () => {
      const value = text;
      document.getSelection().removeAllRanges();
      hide();
      if (value) opts.onQuote(value);
    });
    ctx.listen(document, 'selectionchange', onSelection);
    ctx.listen(opts.root, 'scroll', hide, { capture: true, passive: true });
    ctx.onDispose(() => chip.remove());
  }

  // ---- Message menu ----------------------------------------------------------------------------------------------

  const CONFIRM_REWIND = 'The conversation goes back to this message. Later messages stay in the history as rewound.';
  const CONFIRM_EDIT = 'The message goes back to the composer. This message and later ones stay in the history as rewound.';

  function prefill(composer, text) {
    if (composer && !composer.prefill(text)) composer.focus();
  }

  async function rewindFlow(o, edit) {
    const confirmed = await Fam.ui.confirm({
      title: edit ? 'Edit and resend?' : 'Rewind to this message?', text: edit ? CONFIRM_EDIT : CONFIRM_REWIND,
      confirmLabel: edit ? 'Edit' : 'Rewind', cancelLabel: 'Cancel', tone: 'danger',
    });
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
    const locked = Boolean(o.readOnly());
    const reason = locked ? 'Read-only here' : undefined;
    Fam.ui.menu({
      anchor: o.anchor, title: 'Message',
      items: [
        { label: 'Rewind to here', icon: 'history', disabled: locked, reason, onClick: () => rewindFlow(o, false) },
        { label: 'Fork from here', icon: 'fork_right', onClick: () => forkFlow(o) },
        { label: 'Edit and resend', icon: 'edit', disabled: locked, reason, onClick: () => rewindFlow(o, true) },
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
  Fam.lib.chat.messageMenu = { open: openMenu, bindLongPress };
}(window.Fam = window.Fam || {}));
