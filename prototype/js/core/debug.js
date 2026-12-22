(function (Fam) {
  'use strict';
  // Debug overlay (outside the device frame): screens, route, trail, layout, clock. Toggle with Ctrl+Shift+D.
  const h = Fam.h;
  let panel = null;
  let off = [];

  function row(k, v) { return h('div', { class: 'fam-debug__row' }, h('b', null, k + ' '), String(v)); }

  function render() {
    const cur = Fam.router.current();
    const lay = Fam.layout.get();
    const stats = Fam.clock.stats();
    const real = Fam.screens.list().filter((s) => !s.placeholder).length;
    Fam.clear(panel);
    panel.append(h('h2', null, 'Fam.debug'),
      row('route', cur.hash), row('dest', cur.dest),
      row('trail', cur.stack.map((e) => e.screen + '(' + e.slot + ')').join(' > ')),
      row('layout', [lay.sizeClass, lay.heightClass, lay.posture, lay.nav, lay.width + 'x' + lay.height, lay.listDetail ? 'list-detail' : 'single'].join(' ')),
      row('clock', Fam.format.dateTime(stats.now) + ' pending=' + stats.pending + ' real=' + stats.realTimers + (stats.paused ? ' paused' : ' x' + stats.speed)),
      row('screens', real + ' real / ' + Fam.screens.list().length + ' registered'),
      h('ul', { class: 'fam-debug__list' }, Fam.screens.list().map((s) => h('li', { class: s.placeholder ? 'is-placeholder' : 'is-real' }, s.id + ' ' + (typeof s.title === 'function' ? '' : s.title || '') + (s.placeholder ? ' (placeholder)' : '')))));
  }

  Fam.debug = {
    toggle() {
      if (panel) { off.forEach((f) => f()); off = []; panel.remove(); panel = null; return; }
      panel = h('aside', { class: 'fam-debug', 'aria-label': 'Debug overlay' });
      document.body.append(panel);
      render();
      off = [Fam.bus.on('route:change', render), Fam.bus.on('layout:change', render), Fam.bus.on('clock:minute', render)];
    },
    isOpen() { return Boolean(panel); },
  };
  document.addEventListener('keydown', (e) => { if (e.ctrlKey && e.shiftKey && e.key.toLowerCase() === 'd') { e.preventDefault(); Fam.debug.toggle(); } });
}(window.Fam = window.Fam || {}));
