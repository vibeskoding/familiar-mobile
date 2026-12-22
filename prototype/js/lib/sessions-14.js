(function (Fam) {
  'use strict';
  /*
   * sessions-14: keep an opened or closed row in place (H-09). Exposes Fam.lib.sessions.scrollHold.
   *
   *   scrollHold.mount(ctx, {scroller, root, onChange(holding)}) -> {holding(), release()}
   *       Opening or closing a disclosure (a button with aria-expanded, or "Show all") inside `root` keeps that control where it was on the
   *       screen: for HOLD_MS after the tap the scroller is moved by the control's drift, again whenever `root` changes size (a late height
   *       change: a diff or output drawn after the open). At the end of the list the scroller cannot move far enough when a row closes, so
   *       the missing distance is added as space under the list (custom property --sc15-hold-pad) until the next scroll by the user.
   *       `onChange(true|false)` lets the screen stop following the tail while the hold lasts.
   * Complexity: O(1) per tap and per resize; one ResizeObserver, released with the screen.
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.sessions = Fam.lib.sessions || {};

  const HOLD_MS = 450;
  const TOGGLE = 'button[aria-expanded], .fam-tx-trunc > button';
  const USER_SCROLL_EVENTS = ['wheel', 'touchmove', 'keydown'];
  const EPSILON_PX = 0.5;
  const PAD_PROP = '--sc15-hold-pad';

  function mount(ctx, opts) {
    const { scroller, root } = opts;
    let anchor = null;
    let top0 = 0;
    let timer = null;

    const scale = () => (Fam.device && Fam.device.scale ? Fam.device.scale() : 1);
    const pad = () => parseFloat(scroller.style.getPropertyValue(PAD_PROP)) || 0;
    const setPad = (px) => { if (px > 0) scroller.style.setProperty(PAD_PROP, px + 'px'); else scroller.style.removeProperty(PAD_PROP); };

    function apply() {
      if (!anchor || !anchor.isConnected) return;
      const drift = (anchor.getBoundingClientRect().top - top0) / scale();
      if (Math.abs(drift) <= EPSILON_PX) return;
      const before = scroller.scrollTop;
      scroller.scrollTop = before + drift;
      const missing = drift - (scroller.scrollTop - before);
      if (missing > EPSILON_PX) { setPad(pad() + missing); scroller.scrollTop = before + drift; }
    }

    function end() {
      anchor = null;
      if (timer) { timer.cancel(); timer = null; }
      if (opts.onChange) opts.onChange(false);
    }

    function begin(button) {
      anchor = button;
      top0 = button.getBoundingClientRect().top;
      if (timer) timer.cancel();
      timer = ctx.after(HOLD_MS, end);
      if (opts.onChange) opts.onChange(true);
      requestAnimationFrame(apply);
    }

    ctx.listen(root, 'click', (e) => {
      const button = e.target.closest ? e.target.closest(TOGGLE) : null;
      if (button && root.contains(button)) begin(button);
    }, { capture: true });
    const observer = new ResizeObserver(apply);
    observer.observe(root);
    ctx.onDispose(() => observer.disconnect());
    USER_SCROLL_EVENTS.forEach((name) => ctx.listen(scroller, name, () => { if (!anchor) setPad(0); }, { passive: true }));
    return { holding: () => anchor !== null, release: end };
  }

  Fam.lib.sessions.scrollHold = { mount, HOLD_MS };
}(window.Fam = window.Fam || {}));
