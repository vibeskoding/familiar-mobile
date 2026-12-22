(function (Fam) {
  'use strict';
  /*
   * sessions-08: pull-to-refresh gesture (owner b03-inbox). Exposes Fam.lib.sessions.pullToRefresh.
   *
   * pullToRefresh(ctx, scroller, {onRefresh, isEnabled, indicatorClass}) -> {indicator, setRefreshing(bool)}
   *   - Touch and mouse drag down at scrollTop 0 stretch `indicator` (a Node the caller puts at the top of the
   *     scrolled content) and call onRefresh() on release past the threshold. Keyboard users use the caller's
   *     Refresh action; the indicator is decorative (aria-hidden), the caller announces the result.
   *   - The pull distance is published as the CSS variable --ptr-pull (px) and the data attributes
   *     data-ptr="idle|pulling|ready|refreshing" on `indicator`; the caller's stylesheet draws it.
   *   - All listeners go through ctx.listen, so they are removed when the screen closes. Call at render time.
   */
  const PULL_THRESHOLD_DP = 72;
  const PULL_MAX_DP = 120;
  const PULL_RESISTANCE = 0.5;
  const CLICK_SUPPRESS_DP = 6;

  const PHASE = Object.freeze({ idle: 'idle', pulling: 'pulling', ready: 'ready', refreshing: 'refreshing' });

  function pullToRefresh(ctx, scroller, options) {
    const indicator = Fam.h('div', {
      class: options.indicatorClass,
      dataset: { ptr: PHASE.idle },
      aria: { hidden: 'true' },
    }, Fam.h('span', { class: options.indicatorClass + '-icon' }, Fam.icon('arrow-down', { size: 20 })));

    let startY = null;
    let pull = 0;
    let refreshing = false;
    let movedFar = false;

    function paint(phase, distance) {
      indicator.dataset.ptr = phase;
      indicator.style.setProperty('--ptr-pull', distance + 'px');
    }

    function reset() {
      startY = null;
      pull = 0;
      paint(refreshing ? PHASE.refreshing : PHASE.idle, refreshing ? PULL_THRESHOLD_DP : 0);
    }

    function canStart() { return !refreshing && options.isEnabled() && scroller.scrollTop <= 0; }

    function begin(y) { if (canStart()) startY = y; }

    // Returns true when the move is a pull the caller must keep from scrolling the page.
    function move(y) {
      if (startY === null) return false;
      const dy = y - startY;
      if (dy <= 0 || scroller.scrollTop > 0) { reset(); return false; }
      pull = Math.min(PULL_MAX_DP, dy * PULL_RESISTANCE);
      movedFar = movedFar || dy > CLICK_SUPPRESS_DP;
      window.getSelection().removeAllRanges();
      paint(pull >= PULL_THRESHOLD_DP ? PHASE.ready : PHASE.pulling, pull);
      return true;
    }

    function release() {
      if (startY === null) return;
      const fire = pull >= PULL_THRESHOLD_DP;
      reset();
      if (fire) options.onRefresh();
    }

    function setRefreshing(on) {
      refreshing = on;
      reset();
    }

    ctx.listen(scroller, 'touchstart', (e) => {
      movedFar = false;
      if (e.touches.length === 1) begin(e.touches[0].clientY);
    }, { passive: true });
    ctx.listen(scroller, 'touchmove', (e) => { if (move(e.touches[0].clientY) && e.cancelable) e.preventDefault(); }, { passive: false });
    ctx.listen(scroller, 'touchend', release);
    ctx.listen(scroller, 'touchcancel', reset);

    ctx.listen(scroller, 'mousedown', (e) => { movedFar = false; if (e.button === 0) begin(e.clientY); });
    ctx.listen(document, 'mousemove', (e) => { if (move(e.clientY)) e.preventDefault(); });
    ctx.listen(document, 'mouseup', release);
    // A drag that ended on a row must not also open it.
    ctx.listen(scroller, 'click', (e) => {
      if (!movedFar) return;
      movedFar = false;
      e.stopPropagation();
      e.preventDefault();
    }, { capture: true });

    paint(PHASE.idle, 0);
    return { indicator, setRefreshing };
  }

  Fam.lib.sessions = Fam.lib.sessions || {};
  Fam.lib.sessions.pullToRefresh = pullToRefresh;
}(window.Fam = window.Fam || {}));
