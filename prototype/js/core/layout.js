(function (Fam) {
  'use strict';
  // Layout engine: pure computation from the window input to a frozen description, plus pane column math.
  const C = Fam.config;
  const ORDER = ['compact', 'medium', 'expanded', 'large'];
  const listeners = new Set();
  let input = {
    width: 360, height: 800, hinge: null, posture: 'flat', fontScale: 1, theme: 'light',
    reducedMotion: false, focused: true, glyph24: 0, navVisible: true,
  };
  let current = null;

  function sizeClassOf(w) {
    if (w < C.breakpoints.medium) return 'compact';
    if (w < C.breakpoints.expanded) return 'medium';
    if (w < C.breakpoints.large) return 'expanded';
    return 'large';
  }

  function compute(i) {
    const sizeClass = sizeClassOf(i.width);
    const heightClass = i.height < C.heightCompactBelow ? 'compact' : i.height < C.heightMediumBelow ? 'medium' : 'expanded';
    const vHinge = i.hinge && i.hinge.orientation === 'vertical' ? i.hinge : null;
    const wide = i.width >= C.breakpoints.expanded;
    const listW = vHinge ? vHinge.x : C.sidebarWidth;
    // The sidebar stays permanent from 840 dp unless it would be narrower than the minimum glyph count (LS-35).
    const listDetail = wide && listW >= i.glyph24;
    return Object.freeze({
      width: i.width, height: i.height, sizeClass, heightClass,
      orientation: i.width >= i.height ? 'landscape' : 'portrait',
      posture: i.posture, hinge: i.hinge, nav: 'none',
      listDetail, sidebar: listDetail,
      // Capability only: never beside in book or tabletop. The shell also checks the widths (chat >= 400 dp, pane >= its supportMin).
      supportBeside: wide && !i.hinge && i.posture === 'flat', supportSheet: false,
      terminalBeside: i.width >= C.breakpoints.large && !vHinge,
      threePane: i.width >= C.breakpoints.large && !vHinge && listDetail,
      fontScale: i.fontScale, theme: i.theme, reducedMotion: i.reducedMotion, focused: i.focused,
      glyph24: i.glyph24, railWidth: 0, barHeight: 0, railNominal: 0, barNominal: 0, navVisible: false, listWidth: listW,
    });
  }

  // Columns (x, width) for the visible slots, avoiding a vertical hinge. `sidebarW` is the L width (320 or the 64 dp rail).
  function columns(visible, share, sidebarW, supportMin) {
    const L = current;
    const regionW = L.width;
    const out = {};
    const hinge = L.hinge && L.hinge.orientation === 'vertical' ? L.hinge : null;
    const has = (k) => visible.indexOf(k) >= 0;
    if (hinge) {
      const right = { x: hinge.x + hinge.w, w: regionW - hinge.x - hinge.w };
      if (visible.length === 1) { out[visible[0]] = right; return out; }
      const rail = sidebarW && sidebarW <= C.railCollapsedWidth;
      out[visible[0]] = { x: 0, w: visible[0] === 'L' && rail ? sidebarW : hinge.x };
      out[visible[1]] = right;
      return out;
    }
    let x0 = 0;
    let w = regionW;
    if (has('L')) { const lw = visible.length === 1 ? regionW : Math.min(sidebarW || L.listWidth, regionW); out.L = { x: 0, w: lw }; x0 = lw; w = regionW - lw; }
    const s = share || C.supportShare;
    if (has('S') && has('D')) {
      const sw = Math.max(supportMin || C.supportMinWidth, Math.round(w * s));
      out.D = { x: x0, w: w - sw };
      out.S = { x: x0 + w - sw, w: sw };
    } else if (has('D')) { out.D = { x: x0, w };
    } else if (has('S')) { out.S = { x: x0, w }; }
    return out;
  }

  function same(a, b) {
    return a && Object.keys(a).every((k) => (k === 'hinge' ? JSON.stringify(a.hinge) === JSON.stringify(b.hinge) : a[k] === b[k]));
  }

  Fam.layout = {
    get() { return current; },
    configure(partial) {
      input = Object.assign({}, input, partial);
      const next = compute(input);
      if (current && same(current, next)) return;
      current = next;
      Fam.bus.emit('layout:change', current);
      Array.from(listeners).forEach((fn) => { try { fn(current); } catch (err) { console.error('layout listener failed', err); } });
    },
    subscribe(fn) { listeners.add(fn); return () => listeners.delete(fn); },
    isAtLeast(sizeClass) { return ORDER.indexOf(current.sizeClass) >= ORDER.indexOf(sizeClass); },
    columns,
    sizeClassOf,
    input() { return input; },
  };
  current = compute(input);
}(window.Fam = window.Fam || {}));
