'use strict';
// Owner requirement 2026-12-22 (DEC-151, US-176): the transcript runs the full height of the session screen; the header stack and the dock
// (composer with its toolbar and status rows) float over it. At the bottom of the scroll the last line is fully visible above the composer,
// at the top the first line is fully below the header, whatever resizes the bars. Each check has a positive and a negative run (FL-7).
// Rules covered (shared wording with familiar-vscode): R1 bottom padding = measured height of the whole bottom group, same frame, a view at the end stays at the end;
// R2 top padding = header height; R3 scroll until the last line is clear of the bottom bars and the first of the header, and no further; R4 the fade is a gradient strip, no blur;
// R5 the bars take the pointer, the fade strips do not, no horizontal overflow, one wrapper element.
// Step functions are serialised into the page: no closure over this file; data goes in the step's 4th element.
const { C } = require('../c.js');
const A = 'chat';
const US = ['US-176'];
const SC = ['SC-15'];
const PRESETS = ['phone', 'fold-book', 'tablet-landscape', 'fold-tabletop', 'phone:fs2'];
const LONG = 'Try new router (fork)';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];

// The probe reads the DOM as a user sees it: the last line is the bottom edge of the last rendered block, the first line the top edge of the first.
const INSTALL = ['do', 'install the floating-layout probe', () => {
  const TOL = 0.5;
  const fl = window.__fl = { m: null };
  const screen = () => Array.from(document.querySelectorAll('[data-screen="SC-15"]')).find((s) => s.querySelector(':scope > .fam-body').offsetHeight > 0);
  const body = () => screen().querySelector(':scope > .fam-body');
  const visible = (e) => !e.hidden && e.offsetHeight > 0;
  fl.body = body;
  fl.measure = () => {
    const scr = screen(); const sc = body();
    const top = scr.querySelector(':scope > .sc15-top'); const dock = scr.querySelector(':scope > .fam-dock');
    const list = sc.querySelector('.fam-tx-list');
    const items = Array.from(list.querySelectorAll(':scope > .fam-tx-item')).filter(visible);
    const working = sc.querySelector('.chat08-activity:not([hidden])');
    const last = working && visible(working) ? working : items[items.length - 1];
    const first = Array.from(list.children).filter(visible)[0];
    const rect = (e) => e.getBoundingClientRect();
    const view = rect(sc);
    const hasDock = dock.offsetHeight > 0;
    const floor = hasDock ? Math.min(rect(dock).top, view.bottom) : view.bottom;
    return {
      lastGap: floor - rect(last).bottom, firstGap: rect(first).top - rect(top).bottom,
      padBottom: parseFloat(getComputedStyle(sc).paddingBottom), padTop: parseFloat(getComputedStyle(sc).paddingTop),
      overlapBottom: view.bottom - floor, overlapTop: rect(top).bottom - view.top, dockH: dock.offsetHeight, topH: top.offsetHeight,
      posture: Fam.layout.get().posture, scale: Fam.device.scale(),
      atEnd: sc.scrollHeight - sc.scrollTop - sc.clientHeight <= 1.5, scrollWidthOver: sc.scrollWidth - sc.clientWidth,
    };
  };
  // Run a change, then read what the FIRST frame after it painted: rAF in the next frame's callback runs before that frame's layout, so a nested
  // rAF reads the state of the frame that contained the change (a padding set one frame late fails here).
  fl.after = (change) => {
    fl.m = null;
    change();
    requestAnimationFrame(() => requestAnimationFrame(() => { fl.m = fl.measure(); }));
  };
  fl.bottom = () => { const s = body(); s.scrollTop = s.scrollHeight; };
  fl.topEdge = () => { body().scrollTop = 0; };
  fl.TOL = TOL;
}];
const AT_BOTTOM = ['do', 'scroll the transcript to its end', () => window.__fl.after(window.__fl.bottom)];
const AT_TOP = ['do', 'scroll the transcript to its start', () => window.__fl.after(window.__fl.topEdge)];
const LAST_OK = (title) => ['assert', title || 'the last line is fully visible above the composer',
  () => { const m = window.__fl.m; return (m && m.lastGap >= -window.__fl.TOL) || JSON.stringify(m); }];
const FIRST_OK = (title) => ['assert', title || 'the first line is fully below the header',
  () => { const m = window.__fl.m; return (m && m.firstGap >= -window.__fl.TOL) || JSON.stringify(m); }];
// The scroll padding equals the bar's overlap (within 1 CSS px of rounding), in the frame the bar was resized.
const PAD_EQUALS = ['assert', 'the computed scroll padding equals the height the header and the dock cover (top and bottom, within 1 px)',
  () => { const m = window.__fl.m; const k = m && m.scale; return (m && Math.abs(m.padBottom - m.overlapBottom / k) <= 1.5 && Math.abs(m.padTop - m.overlapTop / k) <= 1.5) || JSON.stringify(m); }];
const FIELD = () => document.querySelector('textarea.chat02-field');
const SET_TEXT = ['do', 'the composer holds the given text (it grows or shrinks)', (Fam, a) => {
  window.__fl.dockBefore = window.__fl.measure().dockH;
  window.__fl.after(() => {
    const f = document.querySelector('textarea.chat02-field');
    f.focus(); f.value = a; f.dispatchEvent(new InputEvent('input', { inputType: 'insertText', bubbles: true }));
  });
}, null];
const LINES = (n) => ['do', SET_TEXT[1], SET_TEXT[2], Array.from({ length: n }, (x, i) => 'line ' + (i + 1)).join('\n')];
const STAYS_AT_END = (title) => ['assert', title || 'the view stayed at the end', () => window.__fl.m.atEnd || 'scrolled away from the end: ' + JSON.stringify(window.__fl.m)];
// R3: no further than the last line; a further scroll at the end moves nothing, and the slack under the last line is only the list padding and the fade (24 px at most).
const NO_FURTHER = ['assert', 'a further scroll at the end moves nothing, and the slack under the last line is at most 24 px (list padding and fade)', () => {
  const s = window.__fl.body(); const before = s.scrollTop; s.scrollTop = before + 500;
  const m = window.__fl.measure();
  return (s.scrollTop === before && m.lastGap <= 24) || JSON.stringify({ before, after: s.scrollTop, lastGap: m.lastGap });
}];

module.exports = [
  C('FL-1', A, 'Owner requirement 2026-12-22 (DEC-151) R1, R3: at the bottom of the scroll the last line is fully visible above the composer and no further (a further scroll moves nothing), and the scroll padding equals the dock height', US, SC, PRESETS, [
    chat(LONG), INSTALL, AT_BOTTOM, LAST_OK(), PAD_EQUALS, STAYS_AT_END(), NO_FURTHER]),
  C('FL-2', A, 'Owner requirement 2026-12-22 (DEC-151) R2, R3: at the top of the scroll the first line is fully below the header and no further, and the scroll padding equals the header height', US, SC, PRESETS, [
    chat(LONG), INSTALL, AT_TOP, FIRST_OK(), PAD_EQUALS,
    ['assert', 'the slack above the first line is at most 24 px (list padding and fade), and a further scroll up moves nothing', () => { const s = window.__fl.body(); s.scrollTop = -500; const m = window.__fl.measure(); return (s.scrollTop === 0 && m.firstGap <= 24) || JSON.stringify(m); }]]),
  C('FL-3', A, 'Owner requirement 2026-12-22 (DEC-151) R1: the last line stays above the dock while the composer grows from 1 to 12 lines and shrinks again, in the first frame of each change, and the view at the end stays at the end', US, SC, PRESETS, [
    chat(LONG), INSTALL, AT_BOTTOM, LAST_OK(),
    LINES(12), LAST_OK('the last line is still fully visible after the composer grew to 12 lines'), PAD_EQUALS, STAYS_AT_END('the view at the end stayed at the end while the composer grew'),
    ['assert', 'the dock really grew (the probe is not vacuous); in tabletop the dock is the fixed lower half and only has to keep its size', () => (window.__fl.m.posture === 'tabletop' ? window.__fl.m.dockH >= window.__fl.dockBefore : window.__fl.m.dockH > window.__fl.dockBefore) || JSON.stringify([window.__fl.m.dockH, window.__fl.dockBefore])],
    LINES(2), LAST_OK('the last line is fully visible after the composer shrank to 2 lines'), PAD_EQUALS, STAYS_AT_END('the view stayed at the end while the composer shrank'),
    LINES(1), LAST_OK('the last line is fully visible with one line again'), PAD_EQUALS, STAYS_AT_END(),
    ['do', 'clear the text', () => { const f = document.querySelector('textarea.chat02-field'); f.value = ''; f.dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); }]]),
  C('FL-4', A, 'Owner requirement 2026-12-22 (DEC-151) R1, R2: the Shell state of the composer (a "!" in the empty box adds its chip row) keeps the last line fully visible, and a banner under the header keeps the first line below the header stack', US, SC, PRESETS, [
    chat(LONG), INSTALL, AT_BOTTOM,
    ['do', 'remember the dock height', () => { window.__fl.dockBefore = window.__fl.measure().dockH; }],
    ['type', 'field:Message', '!', { append: true }],
    ['do', 'read the first frame after the Shell state', () => window.__fl.after(() => {})],
    ['assert', 'the composer is in Shell state', () => document.querySelector('.chat02').dataset.shell === 'true' || 'not in Shell'],
    LAST_OK('the last line is fully visible with the Shell row'), PAD_EQUALS,
    ['do', 'leave Shell', () => { document.querySelector('.chat02-shellchip').click(); }],
    ['do', 'a connection banner appears under the header and the view goes to the start', (Fam) => { Fam.store.set('ui.forceState', 'reconnecting'); window.__fl.after(window.__fl.topEdge); }],
    ['assert', 'the banner line is shown', () => /Reconnecting/.test(document.querySelector('.sc15-banners').innerText) || document.querySelector('.sc15-banners').innerText],
    FIRST_OK('the first line is below the header stack including the banner'), PAD_EQUALS,
    ['do', 'back to auto', (Fam) => { Fam.store.set('ui.forceState', 'auto'); }]]),
  C('FL-5', A, 'Owner requirement 2026-12-22 (DEC-151) R1, R2: the "Needs you" bar stacks in the dock without covering the last line, and the pinned prompt of the turn in view sits flush under the header and is not covered by it', US, SC, PRESETS, [
    chat(LONG), INSTALL,
    ['do', 'a pending permission card of this session that is not in the transcript (so the bar shows)', (Fam) => {
      const card = Object.assign({}, Fam.store.get('cards').find((c) => c.id === 'k-perm-1'), { id: 'k-fl-1', sessionId: 's13' });
      Fam.store.set('cards', Fam.store.get('cards').concat([card]));
    }],
    AT_BOTTOM,
    ['assert', 'the "Needs you" bar shows below 840 dp (from 840 dp the sidebar carries it)', () => Fam.layout.get().width >= Fam.config.breakpoints.expanded || !!document.querySelector('.chat08-needs:not([hidden])') || 'no bar'],
    LAST_OK('the last line is fully visible with the bar in the dock'), PAD_EQUALS,
    ['do', 'scroll into the middle of the transcript', () => window.__fl.after(() => { const s = window.__fl.body(); s.scrollTop = s.scrollHeight / 2; })],
    ['assert', 'a pinned prompt shows, its top edge is flush with the solid edge of the header stack (within 2 px) and the header does not cover it', () => {
      const bar = document.querySelector('.chat19:not([hidden]) .chat19__bar');
      if (!bar) return 'no pinned prompt';
      const scr = window.__fl.body().parentElement; const top = scr.querySelector(':scope > .sc15-top');
      const solid = top.getBoundingClientRect().bottom - parseFloat(getComputedStyle(top).paddingBottom) * Fam.device.scale(); // without the fade
      const r = bar.getBoundingClientRect();
      const hit = document.elementFromPoint(r.left + r.width / 2, r.top + Math.min(r.height / 2, 12));
      return (Math.abs(r.top - solid) <= 2 && hit && bar.contains(hit)) || JSON.stringify({ gap: r.top - solid, covered: !(hit && bar.contains(hit)) });
    }]]),
  C('FL-6', A, 'Owner requirement 2026-12-22 (DEC-151) R1, R2: with the on-screen keyboard open on the phone the window shrinks, the composer rides above the keyboard and the last line stays fully visible; closing it restores the layout', US, SC, ['phone', 'phone:fs2'], [
    chat(LONG), INSTALL, AT_BOTTOM, LAST_OK(),
    ['do', 'open the on-screen keyboard (the window shrinks by the keyboard height)', (Fam) => window.__fl.after(() => Fam.device.setKeyboard(true))],
    ['assert', 'the window is shorter by exactly the keyboard height', (Fam) => Fam.layout.get().height === Fam.device.state().h - Fam.config.softKeyboardHeight || String(Fam.layout.get().height)],
    ['assert', 'the dock ends at the bottom of the window, above the keyboard', () => { const app = document.getElementById('fam-app').getBoundingClientRect(); const d = document.querySelector('[data-screen="SC-15"][data-active="true"] > .fam-dock').getBoundingClientRect(); return Math.abs(d.bottom - app.bottom) <= 1 || d.bottom + ' vs ' + app.bottom; }],
    LAST_OK('the last line is fully visible with the keyboard open'), PAD_EQUALS,
    ['do', 'scroll to the start with the keyboard open', () => window.__fl.after(window.__fl.topEdge)],
    FIRST_OK('the first line is fully below the header with the keyboard open'),
    ['do', 'close the keyboard', (Fam) => window.__fl.after(() => { Fam.device.setKeyboard(false); window.__fl.bottom(); })],
    LAST_OK('the last line is fully visible after the keyboard closed'), PAD_EQUALS]),
  C('FL-7', A, 'Owner requirement 2026-12-22 (DEC-151) R1, R2, negative probe: a deliberately wrong padding (0) makes the same measurement fail, so FL-1 and FL-2 can fail; the probe is not vacuous', US, SC, PRESETS, [
    chat(LONG), INSTALL,
    ['do', 'force the bottom padding to 0 and scroll to the end', () => window.__fl.after(() => { const s = window.__fl.body(); s.style.setProperty('--sc15-bottom-h', '0px'); window.__fl.bottom(); })],
    ['assert', 'the probe reports the last line hidden under the composer (skipped where the composer is not over the transcript: tabletop)', () => { const m = window.__fl.m; return m.posture === 'tabletop' || m.lastGap < -window.__fl.TOL || JSON.stringify(m); }],
    ['do', 'force the top padding to 0 and scroll to the start', () => window.__fl.after(() => { const s = window.__fl.body(); s.style.setProperty('--sc15-top-h', '0px'); window.__fl.topEdge(); })],
    ['assert', 'the probe reports the first line hidden under the header', () => { const m = window.__fl.m; return m.firstGap < -window.__fl.TOL || JSON.stringify(m); }],
    ['assert', 'the padding assertion also fails when the padding is wrong', () => { const m = window.__fl.m; const k = m.scale; return !(Math.abs(m.padTop - m.overlapTop / k) <= 1.5) || 'the padding check passed with a wrong padding'; }]]),
  C('FL-8', A, 'Owner requirement 2026-12-22 (DEC-151) R4: no backdrop-filter anywhere (the measured allowance is none: the bars are opaque with a gradient fade); the bars are positioned over the transcript, not in its flow', US, SC, ['phone', 'fold-book', 'tablet-landscape', 'fold-tabletop'], [
    chat(LONG), INSTALL,
    ['assert', 'no element of the app has a backdrop-filter', () => {
      const bad = Array.from(document.querySelectorAll('#fam-app *')).filter((e) => { const s = getComputedStyle(e); return (s.backdropFilter && s.backdropFilter !== 'none') || (s.webkitBackdropFilter && s.webkitBackdropFilter !== 'none'); });
      return bad.length === 0 || bad.length + ' elements, first ' + bad[0].className;
    }],
    ['assert', 'the header stack is positioned over the transcript (absolute) and the transcript starts at the top of the screen', () => {
      const scr = window.__fl.body().parentElement; const top = scr.querySelector(':scope > .sc15-top');
      return (getComputedStyle(top).position === 'absolute' && window.__fl.body().offsetTop === 0) || getComputedStyle(top).position + ' ' + window.__fl.body().offsetTop;
    }],
    ['assert', 'the dock is positioned over the transcript (absolute) except in tabletop, where it is the lower half', () => {
      const scr = window.__fl.body().parentElement; const dock = scr.querySelector(':scope > .fam-dock');
      return getComputedStyle(dock).position === 'absolute' || getComputedStyle(dock).position;
    }]]),
  C('FL-9', A, 'Owner requirement 2026-12-22 (DEC-151) R5: the bars take the pointer and the fade strips do not; no horizontal overflow; one wrapper element (the screen holds the header stack, the transcript and the dock, nothing more)', US, SC, ['phone', 'fold-book', 'tablet-landscape', 'fold-tabletop'], [
    chat(LONG), INSTALL, AT_BOTTOM,
    ['assert', 'a point on the header bar hits the bar; a point in the header fade strip hits the transcript, not the bar', () => {
      const scr = window.__fl.body().parentElement; const top = scr.querySelector(':scope > .sc15-top'); const r = top.getBoundingClientRect();
      const fade = (parseFloat(getComputedStyle(top).paddingBottom) || 0) * Fam.device.scale(); const x = r.left + r.width / 2;
      const onBar = document.elementFromPoint(x, r.top + 4); const inFade = document.elementFromPoint(x, r.bottom - fade / 2);
      return (onBar && top.contains(onBar) && inFade && !top.contains(inFade) && window.__fl.body().contains(inFade)) || JSON.stringify({ bar: onBar && onBar.className, fade: inFade && inFade.className });
    }],
    ['assert', 'a point on the composer hits the dock; a point in the dock fade strip hits the transcript (not in tabletop, where the dock is the lower half and has no fade)', () => {
      const scr = window.__fl.body().parentElement; const dock = scr.querySelector(':scope > .fam-dock'); const r = dock.getBoundingClientRect();
      if (Fam.layout.get().posture === 'tabletop') return true;
      const fade = (parseFloat(getComputedStyle(dock).paddingTop) || 0) * Fam.device.scale(); const x = r.left + r.width / 2;
      const onBar = document.elementFromPoint(x, r.top + fade + 20); const inFade = document.elementFromPoint(x, r.top + fade / 2);
      return (onBar && dock.contains(onBar) && inFade && !dock.contains(inFade) && window.__fl.body().contains(inFade)) || JSON.stringify({ bar: onBar && onBar.className, fade: inFade && inFade.className });
    }],
    ['assert', 'no horizontal overflow in the transcript or the app', () => { const m = window.__fl.measure(); const app = document.getElementById('fam-app'); return (m.scrollWidthOver <= 0 && app.scrollWidth <= app.clientWidth) || JSON.stringify([m.scrollWidthOver, app.scrollWidth, app.clientWidth]); }],
    ['assert', 'the screen holds exactly the header stack, the transcript and the dock (one wrapper element, no extra layers)', () => {
      const kids = Array.from(window.__fl.body().parentElement.children).map((c) => c.className.split(' ')[0]).filter((c) => c !== 'chat11-quote'); // the quote chip is a transient overlay of its own library
      return (kids.length === 3 && kids[0] === 'sc15-top' && kids[1] === 'fam-body' && kids[2] === 'fam-dock') || kids.join(',');
    }]]),
];
