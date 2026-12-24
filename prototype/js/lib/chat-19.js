/*
 * chat-19: the sticky prompt of the turn in view (owner "owner feedback 2026-12-22", feature 3). Exposes Fam.lib.chat.stickyTurn.
 * While a long response scrolls, the user message that started the turn stays pinned at the top of the chat scroller. It is a
 * position: sticky strip of zero layout height inside the ONE chat scroller (SPEC 0.6: sticky; it stacks under the floating header, SPEC 0 "Sticky versus floating"), so scrolling and
 * scroll anchoring are unchanged.
 *
 *   stickyTurn.mount(ctx, {sessionId, scroller, list, inset, jumpInset, onPinned, behavior}) -> {refresh(), current(), expanded(), expand(bool), destroy()}
 *     scroller  the chat scroller (ctx.body); list the transcript <ol> (view.el); inset() the height of the opaque chrome above
 *     the strip inside the scroller (the floating header stack without its fade: DEC-151, DEC-190), 0 when none; jumpInset() where a jump
 *     puts the message (the header with its fade); onPinned(bool) whenever the strip shows or goes; behavior() 'smooth' | 'auto' for the jump.
 *   stickyTurn.pick(count, topAt, line) -> index   pure: the last prompt whose top (topAt(i), ascending) is above `line`, -1 when none.
 *
 * Rule: the strip shows the LAST user message whose top has scrolled above the top edge (nothing while no prompt has), pushed up and out
 * by the next prompt as it arrives, like a native sticky header, so a prompt is never covered by the previous one. Tap the text = jump
 * so the message starts at the top edge (its own strip is then hidden); the chevron, a press-and-hold (touch) or a right-click expands it to 6 lines (3 at compact height); it collapses on a swap.
 * The strip is one region with two buttons; the text is Fam.text.safe, never HTML. Cost per scroll event: O(n) over the n rendered
 * user messages for the filter plus O(log n) rectangle reads.
 */
(function (Fam) {
  'use strict';
  const isShellRecord = (e) => Boolean(Fam.lib.system && Fam.lib.system.shellMode && Fam.lib.system.shellMode.isRecord(e)); // a shell command is not a prompt (system-16)
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};
  const h = Fam.h;

  const EDGE_EPSILON_PX = 1;
  const USER_ITEMS = ':scope > .fam-tx-item[data-type="user"]';
  const REGION_LABEL = 'Your message for this turn';
  const JUMP_PREFIX = 'Go to your message: ';
  const EXPAND_LABEL = 'Expand message';
  const COLLAPSE_LABEL = 'Collapse message';
  const MESSAGE_ACTIONS = '.fam-tx-undo';

  /** Index of the last of `count` ascending tops (read with topAt(i)) that lies above `line`, -1 when none. O(log count) reads. */
  function pick(count, topAt, line) {
    let lo = 0;
    let hi = count - 1;
    let found = -1;
    while (lo <= hi) {
      const mid = (lo + hi) >> 1;
      if (topAt(mid) < line - EDGE_EPSILON_PX) { found = mid; lo = mid + 1; } else hi = mid - 1;
    }
    return found;
  }

  const entryOf = (sessionId, key) => (Fam.store.get('transcripts.' + sessionId) || []).find((e) => e.id === key) || null;

  function build() {
    const words = h('span', { class: 'chat19__words' });
    const text = h('button', { type: 'button', class: 'chat19__text' }, words);
    const chevron = h('button', { type: 'button', class: 'chat19__chev', aria: { expanded: 'false', label: EXPAND_LABEL }, title: EXPAND_LABEL }, Fam.icon('chevron-down', { size: 16 }));
    const bar = h('div', { class: 'chat19__bar' }, text, chevron);
    const root = h('div', { class: 'chat19', role: 'region', aria: { label: REGION_LABEL }, hidden: true }, bar);
    return { root, bar, text, words, chevron };
  }

  function mount(ctx, o) {
    const parts = build();
    let key = null;
    let shownText = null;
    let open = false;

    // The insets are in CSS px; rectangles are scaled with the device frame.
    const inset = () => (o.inset ? o.inset() : 0);
    const deviceScale = () => (Fam.device && Fam.device.scale ? Fam.device.scale() : 1);
    let pinned = null;
    function reportPinned() {
      const now = !parts.root.hidden && parts.root.dataset.pushed !== 'true';
      if (now === pinned) return;
      pinned = now;
      if (o.onPinned) o.onPinned(now);
    }
    // position: sticky measures from the content box of the scroller, so the scroller's own padding is taken off.
    const stickyTop = () => inset() - (parseFloat(getComputedStyle(o.scroller).paddingTop) || 0);
    const insetScaled = () => inset() * deviceScale();
    const users = () => Array.from(o.list.querySelectorAll(USER_ITEMS)).filter((li) => li.dataset.rewound !== 'true');

    function setExpanded(value) {
      open = Boolean(value) && key !== null;
      parts.root.dataset.expanded = String(open);
      parts.chevron.setAttribute('aria-expanded', String(open));
      const label = open ? COLLAPSE_LABEL : EXPAND_LABEL;
      parts.chevron.setAttribute('aria-label', label);
      parts.chevron.title = label;
      Fam.clear(parts.chevron).append(Fam.icon(open ? 'chevron-up' : 'chevron-down', { size: 16 }));
    }

    function show(nextKey) {
      if (nextKey === null) {
        key = null; shownText = null;
        parts.root.hidden = true;
        parts.root.dataset.pushed = 'false';
        setExpanded(false);
        return;
      }
      const entry = entryOf(o.sessionId, nextKey);
      const text = entry ? Fam.text.prose(entry.text || '') : '';
      if (nextKey !== key) setExpanded(false);
      key = nextKey;
      parts.root.hidden = false;
      if (text !== shownText) {
        shownText = text;
        parts.words.textContent = text;
        parts.text.setAttribute('aria-label', JUMP_PREFIX + Fam.text.truncate(text.replace(/\s+/g, ' '), 80));
      }
    }

    // Native-sticky behaviour by hand: the strip shows the last prompt that has scrolled above the edge and is pushed up and out by the
    // next prompt as it arrives (the offset is 0 until the next prompt is within one strip height of the edge).
    function refresh() {
      const list = users();
      const line = o.scroller.getBoundingClientRect().top + insetScaled();
      const found = list.length ? pick(list.length, (i) => list[i].getBoundingClientRect().top, line) : -1;
      show(found < 0 ? null : list[found].dataset.key);
      if (found < 0) { offsetCodeHeaders(0); reportPinned(); return; }
      const next = list[found + 1];
      const height = parts.bar.offsetHeight;
      const push = next ? Math.min(0, next.getBoundingClientRect().top - (line + height)) : 0;
      parts.bar.style.transform = push ? 'translateY(' + push + 'px)' : '';
      parts.root.dataset.pushed = String(push <= -height + EDGE_EPSILON_PX);
      offsetCodeHeaders(Math.max(0, height + push));
      reportPinned();
    }

    // A code block's header stays in view against the strip, or against the bar's solid edge while none shows (system-09).
    function offsetCodeHeaders(covered) {
      o.scroller.style.setProperty('--fam-cb-top', 'calc(var(--chat19-offset, 0px) + ' + covered + 'px)');
      o.scroller.style.setProperty('--chat19-offset', stickyTop() + 'px');
    }

    function jump() {
      if (key === null) return;
      const li = o.list.querySelector(':scope > .fam-tx-item[data-key="' + CSS.escape(key) + '"]');
      if (!li) return;
      const line = o.scroller.getBoundingClientRect().top + (o.jumpInset ? o.jumpInset() : inset()) * deviceScale();
      setExpanded(false);
      o.scroller.scrollBy({ top: li.getBoundingClientRect().top - line, behavior: o.behavior ? o.behavior() : 'auto' });
      const entries = (Fam.store.get('transcripts.' + o.sessionId) || []).filter((e) => e.type === 'user' && !isShellRecord(e));
      const index = entries.findIndex((e) => e.id === key);
      if (index >= 0) ctx.announce('Turn ' + (index + 1) + ' of ' + entries.length, 'polite');
      const target = li.querySelector(MESSAGE_ACTIONS);
      if (target) target.focus({ preventScroll: true });
    }

    // Press and hold (touch) on the text expands it, as a long press opens the actions of a bubble.
    let holdTimer = null;
    let held = false;
    const cancelHold = () => { if (holdTimer !== null) { clearTimeout(holdTimer); holdTimer = null; } };
    ctx.listen(parts.text, 'pointerdown', (e) => {
      held = false;
      if (e.pointerType !== 'touch') return;
      holdTimer = setTimeout(() => { holdTimer = null; held = true; setExpanded(!open); }, Fam.config.longPressMs);
    });
    ['pointerup', 'pointermove', 'pointercancel', 'pointerleave'].forEach((t) => ctx.listen(parts.text, t, cancelHold));
    ctx.listen(parts.text, 'click', (e) => { if (held) { held = false; e.preventDefault(); return; } jump(); });
    // A right-click, the menu key or a long press on a pointer that sends contextmenu does the same as the chevron.
    ctx.listen(parts.text, 'contextmenu', (e) => { e.preventDefault(); setExpanded(!open); });
    ctx.listen(parts.chevron, 'click', () => setExpanded(!open));
    ctx.onDispose(cancelHold);

    ctx.listen(o.scroller, 'scroll', refresh, { passive: true });
    if (typeof ResizeObserver === 'function' && o.observe) {
      const ro = new ResizeObserver(() => { parts.root.style.setProperty('--chat19-top', stickyTop() + 'px'); refresh(); });
      ro.observe(o.observe);
      ctx.onDispose(() => ro.disconnect());
    }

    parts.root.style.setProperty('--chat19-top', stickyTop() + 'px');
    ctx.onDispose(() => parts.root.remove());
    return { el: parts.root, refresh, current: () => key, expanded: () => open, expand: setExpanded, destroy: () => parts.root.remove() };
  }

  Fam.lib.chat.stickyTurn = { mount, pick };
}(window.Fam = window.Fam || {}));
