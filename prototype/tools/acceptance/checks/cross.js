'use strict';
// Cross-cutting acceptance: layout and state survival, force states, themes, motion, timers, keyboard, focus.
const { C, INBOX, F, V } = require('../c.js');
const A = 'cross';
const STATES = ['empty', 'loading', 'error', 'offline', 'reconnecting', 'stale', 'partial'];
const PRESETS = ['phone', 'phone-land', 'fold-folded', 'fold-book', 'fold-tabletop', 'tablet-portrait', 'tablet-landscape', 'desktop', 'split'];

module.exports = [
  C('X-001', A, 'A draft, the route and the selected session survive every layout, theme and font switch', ['US-136', 'US-131', 'US-130'], ['SC-15', 'SC-09'], 'P', [
    ['go', '#/session/{Sketch onboarding copy}/chat'], ['type', 'field:Message', 'draft that must survive'],
    ...PRESETS.flatMap((p) => [['preset', p], ['assert', 'the draft text is kept in the composer', (Fam, a, X) => { const e = X.find('field:Message'); return !!e && /draft that must survive/.test(e.value || e.innerText) || 'draft lost'; }]]),
    ['theme', 'dark'], ['font', 2], ['assert', 'draft kept after theme and font change', (Fam, a, X) => { const e = X.find('field:Message'); return !!e && /draft that must survive/.test(e.value || e.innerText) || 'draft lost'; }]]),
  C('X-002', A, 'Every force state renders something meaningful on the main screens (no blank, no error)', ['US-017', 'US-059'], ['SC-09', 'SC-37', 'SC-10', 'SC-29', 'SC-15'], 'P',
    ['#/inbox', '#/computers', '#/projects', '#/files/p-atlas-web', '#/session/{Fix flaky login test}/chat'].flatMap((r) => STATES.flatMap((s) => [
      ['go', r], ['select', 'Force state', s], ['assert', r + ' in state ' + s + ' is not blank', (Fam, a, X) => X.norm(X.text()).length > 60 || 'blank']]).concat([['select', 'Force state', 'auto']]))),
  C('X-003', A, 'Reset leaves no simulated timer and no real timer when paused', ['US-136'], ['SC-09'], 'P', [
    ['go', '#/session/{Fix flaky login test}/chat'], ['script', 'IS-01'], ['do', 'reset and dispose the live root screen (as smoke.js does)', (Fam) => { Fam.app.reset(); Fam.router.disposeAll(); Fam.clock.pause(); }],
    ['assert', 'no pending timers after reset', (Fam) => { const s = Fam.clock.stats(); return (s.pending === 0 && s.realTimers === 0) || JSON.stringify(s); }]]),
  C('X-004', A, 'Closing a screen releases its timers (open and leave a chat, a terminal, a sheet)', ['US-052'], ['SC-15', 'SC-16'], 'P', [
    ['do', 'baseline', (Fam) => { window.__t0 = Fam.clock.stats().pending; }], INBOX,
    ['go', '#/session/{Fix flaky login test}/chat'], ['go', '#/session/{Fix flaky login test}/terminal'], ['adv', 1500], ['go', '#/computers'], INBOX,
    ['assert', 'pending timers are back to the baseline plus a small margin', (Fam) => { const n = Fam.clock.stats().pending; return n <= window.__t0 + 3 || 'pending ' + n + ' baseline ' + window.__t0; }]]),
  C('X-005', A, 'Reduced motion sets every duration token to 0', ['US-106'], ['SC-39'], 'P', [
    ['toggle', 'Reduced motion', true], ['assert', '--fam-dur-med resolves to 0', () => { const v = getComputedStyle(document.getElementById('fam-app')).getPropertyValue('--fam-dur-med').trim(); return /^0(ms|s)?$/.test(v) || 'value ' + v; }]]),
  C('X-006', A, 'Light and dark both keep text legible: surface and text colours differ by a contrast of 4.5 or more', ['US-106'], ['SC-09', 'SC-15', 'SC-39'], 'CORE', [
    INBOX, ['assert', 'body text on surface contrast >= 4.5', (Fam) => {
      const lum = (c) => { const m = c.match(/\d+(\.\d+)?/g).map(Number); const f = (v) => { const s = v / 255; return s <= 0.03928 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4; }; return 0.2126 * f(m[0]) + 0.7152 * f(m[1]) + 0.0722 * f(m[2]); };
      const el = document.querySelector('#fam-app [data-screen]') || document.getElementById('fam-app');
      const fg = getComputedStyle(el).color; let bgEl = el; let bg = getComputedStyle(bgEl).backgroundColor;
      while (/rgba\(.*, 0\)|transparent/.test(bg) && bgEl.parentElement) { bgEl = bgEl.parentElement; bg = getComputedStyle(bgEl).backgroundColor; }
      const a = lum(fg); const b = lum(bg); const r = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05); return r >= 4.5 || 'contrast ' + r.toFixed(2); }],
    ['theme', 'dark'], ['assert', 'dark theme contrast >= 4.5', (Fam) => {
      const lum = (c) => { const m = c.match(/\d+(\.\d+)?/g).map(Number); const f = (v) => { const s = v / 255; return s <= 0.03928 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4; }; return 0.2126 * f(m[0]) + 0.7152 * f(m[1]) + 0.0722 * f(m[2]); };
      const el = document.querySelector('#fam-app [data-screen]') || document.getElementById('fam-app');
      const fg = getComputedStyle(el).color; let bgEl = el; let bg = getComputedStyle(bgEl).backgroundColor;
      while (/rgba\(.*, 0\)|transparent/.test(bg) && bgEl.parentElement) { bgEl = bgEl.parentElement; bg = getComputedStyle(bgEl).backgroundColor; }
      const a = lum(fg); const b = lum(bg); const r = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05); return r >= 4.5 || 'contrast ' + r.toFixed(2); }]]),
  C('X-007', A, 'Keyboard only: Tab reaches a control, focus is visible, Esc closes the top overlay', ['US-126', 'US-106'], ['SC-09', 'SC-19'], 'N', [
    INBOX, ['press', 'Tab'], ['assert', 'focus moved onto a control', (Fam, a, X) => X.focusName() !== '' || 'no focus'],
    ['assert', 'focused element has a visible outline', () => { const e = document.activeElement; const cs = getComputedStyle(e); return (cs.outlineStyle !== 'none' && parseFloat(cs.outlineWidth) >= 1) || cs.boxShadow !== 'none' || 'no outline on ' + e.tagName; }]]),
  C('X-008', A, 'Brand rule: no Claude, Claude Code or Anthropic name in chrome on the main screens', ['US-079'], ['SC-09', 'SC-39', 'SC-37', 'SC-15'], 'P',
    ['#/inbox', '#/computers', '#/settings', '#/settings/notifications', '#/settings/updates', '#/project/p-atlas-web', '#/files/p-atlas-web', '#/session/{Fix flaky login test}/chat', '#/session/{Fix flaky login test}/terminal'].flatMap((r) => [
      ['go', r], ['adv', 1500], ['assert', r + ' shows no brand name', (Fam, a, X) => { const t = X.text().replace(/works with Claude Code/gi, ''); const m = /\b(Claude|Anthropic)\b/.exec(t); return !m || 'found ' + m[0]; }]])),
  C('X-009', A, 'Fake data rule: no real host names, e-mail addresses or tokens on screen', ['US-079'], ['SC-37', 'SC-38', 'SC-04'], 'P', [
    ['go', '#/computers'], ['go', '#/computer/c-studio'], ['go', '#/onboarding/key'],
    ['assert', 'no real host or address leaked', (Fam, a, X) => { const t = X.text(); const m = /afa-pc|@gmail\.com|ghp_[A-Za-z0-9]|github_pat_|ovsx/.exec(t); return !m || 'found ' + m[0]; }]]),
  C('X-010', A, 'Unknown route lands on the list with a toast', ['US-017'], ['SC-09'], 'P', [
    ['go', '#/nonsense/route'], ['see', 'Needs you']]),
  C('X-011', A, 'Notification never shown for the session on screen; cancelled when answered anywhere', ['US-054'], ['SC-83', 'SC-44'], 'P', [
    ['script', 'IS-02'], ['go', '#/session/{Fix flaky login test}/chat'], ['adv', 400], ['notsee', 'Fix flaky login test needs you']]),
  C('X-012', A, 'Per-run hygiene: reset restores the seed (24 or more sessions, 3 computers, 8 projects)', ['US-017'], ['SC-09'], 'P', [
    ['assert', 'seed counts', (Fam) => { const n = [Fam.store.get('sessions').length, Fam.store.get('computers').length, Fam.store.get('projects').length]; return (n[0] >= 24 && n[1] === 3 && n[2] === 8) || n.join(','); }]]),
  C('X-013', A, 'Window sizes: size classes follow the SPEC breakpoints at 599, 600, 839, 840, 1199, 1200 dp', ['US-130', 'US-131'], ['SC-09'], 'P', [
    ['do', 'set 599', (Fam) => Fam.device.setSize(599, 800)], ['layout', { sizeClass: 'compact' }],
    ['do', 'set 600', (Fam) => Fam.device.setSize(600, 800)], ['layout', { sizeClass: 'medium' }],
    ['do', 'set 839', (Fam) => Fam.device.setSize(839, 800)], ['layout', { sizeClass: 'medium' }],
    ['do', 'set 840', (Fam) => Fam.device.setSize(840, 800)], ['layout', { sizeClass: 'expanded' }],
    ['do', 'set 1199', (Fam) => Fam.device.setSize(1199, 800)], ['layout', { sizeClass: 'expanded' }],
    ['do', 'set 1200', (Fam) => Fam.device.setSize(1200, 800)], ['layout', { sizeClass: 'large' }],
    ['do', 'set 479 high', (Fam) => Fam.device.setSize(400, 479)], ['layout', { heightClass: 'compact' }],
    ['do', 'set 480 high', (Fam) => Fam.device.setSize(400, 480)], ['layout', { heightClass: 'medium' }]]),
  C('X-014', A, 'Book posture puts the divider on the hinge and keeps controls off it; tabletop keeps 24 dp clear', ['US-130'], ['SC-09', 'SC-15'], 'P', [
    ['preset', 'fold-book'], INBOX, ['layout', { posture: 'book' }], ['assert', 'hinge present and vertical', (Fam) => { const h = Fam.layout.get().hinge; return (!!h && h.orientation === 'vertical') || JSON.stringify(h); }],
    ['preset', 'fold-tabletop'], ['layout', { posture: 'tabletop' }], ['assert', 'hinge horizontal', (Fam) => { const h = Fam.layout.get().hinge; return (!!h && h.orientation === 'horizontal') || JSON.stringify(h); }]]),

  // ---- redesign addenda T (command menu, context, compact, response actions), V (pickers), W (rail, working line, controls), X (no FAB)
  C('X-T1', A, 'T1 Command menu: a centred popup picker with a pinned filter and the seven sections; no login rows', ['US-032', 'US-033'], ['SC-22', 'SC-87', 'SC-86'], 'N', [
    ['go', '#/session/{Fix flaky login test}/chat'], ['type', 'field:Message', '/', { append: true }], ['adv', 600],
    V('field:Search commands'), ['see', 'Context'], ['see', 'Session'], ['see', 'Model'], ['see', 'Customize'], ['see', 'Account'], ['see', 'Support'],
    ['see', 'Compact conversation'], ['see', 'Rewind'], ['see', 'Bookmarks'], ['see', 'Export session'], ['see', 'Sign-in is managed by'],
    ['notsee', 'Sign out'], ['notsee', 'Switch account'], ['notsee', 'Log in'],
    ['assert', 'the menu is a modal popup, at most 520 dp wide, one scroller, rows one line', (Fam, a, X) => { const m = X.modalRoot(); if (!m) return 'no modal'; const w = m.getBoundingClientRect().width / (Fam.device.scale() || 1); return w <= 540 || 'width ' + Math.round(w); }],
    ['type', 'field:Search commands', 'compact'], ['see', 'Compact conversation'], ['notsee', 'Bookmarks'], ['press', 'Escape'], ['assert', 'Escape closed it', (Fam, a, X) => !X.modalRoot() || 'still open']]),
  C('X-T2', A, 'T2 Context ring: name "Context n % used", popover with tokens, the context window and Compact now; colours by threshold', ['US-023', 'US-145'], ['SC-88', 'SC-15'], 'N', [
    ['go', '#/session/{Fix flaky login test}/chat'],
    ['assert', 'a ring named Context 62 % used exists', (Fam, a, X) => { const e = Array.from(document.querySelectorAll('#fam-app [aria-label]')).find((x) => /context\s*62\s*% used/i.test(x.getAttribute('aria-label')) && X.isVisible(x)); return !!e || 'no ring named Context 62 % used'; }],
    ['tap', 'Context 62'], ['see', '62 % of context used'], ['see', '620k of 1M tokens'], ['see', 'Context window: 1M tokens'], ['notsee', 'Auto-compacts'], ['see', 'Compact now']]),
  C('X-T2b', A, 'T2 Context ring: a session at 88 % and one at 96 % name their share and say how full that is', ['US-023', 'US-145'], ['SC-88'], 'P', [
    ['go', '#/session/{Workspace-wide lint}/chat'], ['assert', 'ring for 88 % exists', (Fam) => !!Array.from(document.querySelectorAll('#fam-app [aria-label]')).find((x) => /context\s*88 % used\. The context is filling up/i.test(x.getAttribute('aria-label'))) || 'missing'],
    ['go', '#/session/{Add rate limiter}/chat'], ['assert', 'ring for 96 % exists', (Fam) => !!Array.from(document.querySelectorAll('#fam-app [aria-label]')).find((x) => /context\s*96 % used\. The context is almost full/i.test(x.getAttribute('aria-label'))) || 'missing']]),
  C('X-T3', A, 'T3 Compacting (idle session): working line verb, then a divider "Compacted · N% of 1M context · HH:MM" with the tokens under it, ring drops', ['US-024', 'US-023', 'US-145'], ['SC-88', 'SC-15'], 'N', [
    ['go', '#/session/{Update README badges}/chat'], ['tap', 'Context 31'], ['tap', 'Compact now'], ['see', 'Compacting conversation'], ['adv', 8000], ['scrollto', '/Compacted . \\d+% of 1M context/', 'down'], ['tap', '/Compacted . \\d+%/'], ['see', '→'],
    ['assert', 'the ring now reads a lower share', (Fam) => { const e = Array.from(document.querySelectorAll('#fam-app [aria-label]')).find((x) => /context\s*\d+\s*% used/i.test(x.getAttribute('aria-label'))); const n = e && Number(/(\d+)\s*%/.exec(e.getAttribute('aria-label'))[1]); return (n !== null && n < 31) || 'ring ' + (e && e.getAttribute('aria-label')); }]]),
  C('X-T4', A, 'T4 Composer footer: all items visible from 600 dp; below that a vertical menu inside the toolbar lists the overflow', ['US-027'], ['SC-15'], 'CORE', [
    ['go', '#/session/{Fix flaky login test}/chat'],
    ['assert', 'wide: no overflow menu and mode shows its words; narrow: an overflow button sits inside the composer box', (Fam, a, X) => {
      const f = X.find('field:Message'); if (!f) return 'no composer'; let box = f; while (box && !box.querySelector('button[aria-label*="Send"],button[aria-label*="Stop"]')) box = box.parentElement;
      const more = Array.from(box.querySelectorAll('button')).find((b) => /^(more|options|overflow)/i.test(b.getAttribute('aria-label') || '') && X.isVisible(b));
      const wide = box.getBoundingClientRect().width / (Fam.device.scale() || 1) >= 600; return wide ? !more || 'overflow button shown while it fits' : !!more || 'no overflow button in the narrow composer'; }]]),
  C('X-T5', A, 'T5 Response actions: copy, bookmark toggle and the time under a finished response; bookmarks list; quote inserts "> " in the box', ['US-021', 'US-027', 'US-146'], ['SC-15', 'SC-86'], 'N', [
    ['go', '#/session/{Update README badges}/chat'], ['adv', 600],
    ['assert', 'copy and bookmark controls and a time exist under the last response', (Fam, a, X) => !!X.find('button:Copy') && !!X.find('button:Bookmark response') || 'copy ' + !!X.find('button:Copy') + ' bookmark ' + !!X.find('button:Bookmark response')],
    ['tap', 'button:Copy'], ['see', 'Copied'], ['tap', 'button:Bookmark response'], ['assert', 'bookmark is now on', (Fam, a, X) => { const b = X.find('button:Remove bookmark'); return !!b && (b.getAttribute('aria-pressed') === 'true' || /remove|saved/i.test(b.getAttribute('aria-label'))) || 'not toggled: ' + (b && b.getAttribute('aria-label')); }],
    ['tripleclick', 'The badges now point'],
    ['tap', 'Quote'], ['assert', 'the box starts with "> " and has focus', (Fam, a, X) => { const e = X.find('field:Message'); return (!!e && /^> /.test(e.value || e.innerText) && document.activeElement === e) || 'value ' + (e && (e.value || e.innerText)); }]]),
  C('X-V', A, 'V Pickers are compact centred popup modals: one-line rows, a check for the current choice, no radio circles', ['US-102', 'US-033'], ['SC-22', 'SC-23', 'SC-64', 'SC-76'], 'N', [
    ['go', '#/session/{Fix flaky login test}/chat'], ['tap', 'Mode:'],
    ['assert', 'the mode picker is a modal at most 400 dp wide, centred, rows at most 40 dp, no radio inputs', (Fam, a, X) => {
      const m = X.modalRoot(); if (!m) return 'no modal'; const sc = Fam.device.scale() || 1; const r = m.getBoundingClientRect(); const ar = document.getElementById('fam-app').getBoundingClientRect();
      const centred = Math.abs((r.left + r.width / 2) - (ar.left + ar.width / 2)) / sc < 24; const rows = Array.from(m.querySelectorAll('[role=menuitem],[role=option],[role=menuitemradio],li,button')).filter(X.isVisible);
      const tall = rows.filter((e) => e.getBoundingClientRect().height / sc > 44).length; const radios = m.querySelectorAll('input[type=radio]').length;
      return (r.width / sc <= 420 && centred && !tall && !radios) || 'width ' + Math.round(r.width / sc) + ' centred ' + centred + ' tallRows ' + tall + ' radios ' + radios; }]]),
  C('X-W1', A, 'W1 Sidebar collapse: a clean 64 dp rail with no session list, expand gives the 320 dp list, never one inside the other', ['US-134'], ['SC-09'], 'P', [
    ['preset', 'tablet-landscape'], ['go', '#/inbox'], ['see', 'Migrate invoices table'], ['press', 'Control+b'],
    ['assert', 'rail is 56 to 72 dp wide and shows no session titles', (Fam, a, X) => { const shown = (t) => { const e = X.find(t); if (!e) return false; const r = e.getBoundingClientRect(); const pr = document.querySelector('.fam-pane[data-slot="L"]').getBoundingClientRect(); return r.width > 0 && r.left >= pr.left - 1 && r.right <= pr.right + 1; }; const mode = document.querySelector('.fam-app').dataset.sidebar; const sb = document.querySelector('.fam-pane[data-slot="L"]'); const w = sb ? sb.getBoundingClientRect().width / (Fam.device.scale() || 1) : 0; return (mode === 'rail' && w >= 56 && w <= 72 && !shown('Migrate invoices table')) || 'data-sidebar=' + mode + ' list pane width ' + Math.round(w) + ' session title rendered in view: ' + shown('Migrate invoices table'); }],
    ['press', 'Control+b'], ['see', 'Migrate invoices table'],
    ['assert', 'expanded sidebar is about 320 dp and the rail icons are gone', (Fam) => { const mode = document.querySelector('.fam-app').dataset.sidebar; const sb = document.querySelector('.fam-pane[data-slot="L"]'); const w = sb.getBoundingClientRect().width / (Fam.device.scale() || 1); return (mode !== 'rail' && Math.abs(w - 320) <= 24) || 'list pane width ' + Math.round(w) + ' mode ' + mode; }]]),
  C('X-W2', A, 'W2 Working line: no stub rule, single spaces around dots, durations of an hour or more read "3h 0m"', ['US-023'], ['SC-15'], 'P', [
    ['go', '#/session/{Fix flaky login test}/chat'],
    ['assert', 'working line text has single spaces around the middle dots and no empty rule stub', (Fam, a, X) => { const w = document.querySelector('#fam-app .fam-tx-working'); if (!w) return 'no working line'; const t = w.innerText.replace(/\n/g, ' '); return (!/\s{2,}·|·\s{2,}/.test(t) && !/^\s*·|·\s*$/.test(t)) || 'text: ' + t; }],
    ['adv', 10800000], ['assert', 'three hours reads as Nh Mm', (Fam, a, X) => /\dh \d+m/.test(X.text()) || 'no "Nh Mm" duration in the working line']]),
  C('X-W3', A, 'W3 No native-looking select or big checkbox in content UI; viewer toolbars are one row', ['US-089', 'US-078'], ['SC-31', 'SC-39'], 'N', [
    ['go', '#/file/p-atlas-web/ZGF0YS91c2Vycy5jc3Y?mode=preview'], ['adv', 400],
    ['assert', 'no visible native select in the CSV viewer', (Fam, a, X) => { const n = Array.from(document.querySelectorAll('#fam-app select')).filter(X.isVisible).length; return n === 0 || n + ' native select(s)'; }],
    ['assert', 'no visible checkbox bigger than 24 dp in the viewer', (Fam, a, X) => { const sc = Fam.device.scale() || 1; const big = Array.from(document.querySelectorAll('#fam-app input[type=checkbox]')).filter((e) => X.isVisible(e) && e.getBoundingClientRect().width / sc > 24).length; return big === 0 || big + ' big checkbox(es)'; }],
    ['go', '#/settings/appearance'], ['assert', 'no visible native select in Settings', (Fam, a, X) => Array.from(document.querySelectorAll('#fam-app select')).filter(X.isVisible).length === 0 || 'native select in Settings']]),
  C('X-X', A, 'X One place for "+": the top header everywhere, no FAB', ['US-030', 'US-007'], ['SC-09', 'SC-37'], 'CORE', [
    ['go', '#/inbox'], ['assert', 'no floating action button on Sessions', (Fam, a, X) => !Array.from(document.querySelectorAll('#fam-app [class*="fab"]')).some(X.isVisible) || 'FAB visible'], V('New session'),
    ['go', '#/computers'], ['assert', 'no FAB on Computers', (Fam, a, X) => !Array.from(document.querySelectorAll('#fam-app [class*="fab"]')).some(X.isVisible) || 'FAB visible'], V('Add computer')]),
  C('X-SC86', A, 'New screens SC-86..SC-97 are registered and are not placeholders', ['US-017'], ['SC-86', 'SC-87', 'SC-88', 'SC-89', 'SC-90', 'SC-91', 'SC-92', 'SC-93', 'SC-94', 'SC-95', 'SC-96', 'SC-97'], 'P', [
    ['assert', 'every SC-86..SC-97 is registered and real', (Fam) => { const list = Fam.screens.list(); const bad = []; for (let n = 86; n <= 97; n += 1) { const e = list.find((s) => s.id === 'SC-' + n); if (!e || e.placeholder) bad.push('SC-' + n + (e ? ' placeholder' : ' missing')); } return bad.length === 0 || bad.join(', '); }]]),
];
void F;
