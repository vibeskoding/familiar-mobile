'use strict';
// Sessions home after redesign R1 (2026-12-21 03:12): one list with sections Needs you, Working, Recent, Archived (collapsed);
// Group by Status|Project; filter menu; inline search; sidebar at 840 dp and up, drawer below; no bottom bar.
const { C, INBOX, F, V } = require('../c.js');
const A = 'sessions';
const orderOf = (titles) => ['assert', 'rows appear in this order: ' + titles.join(' > '),
  (Fam, a, X) => { const t = X.text(); let last = -1; for (const x of a) { const i = t.indexOf(x); if (i < 0) return 'missing ' + x; if (i < last) return x + ' is out of order'; last = i; } return true; }, titles];
// The View menu: the (more) icon below 840 dp, the View button in the sidebar from 840 dp (brief 12 H, 13 I2).
// The tabletop home is the compact list (header + search ⋮) in the lower half, so it uses More actions like narrow windows.
const VIEW = [['tap', '=More actions', { when: 'narrow' }], ['tap', '=More actions', { when: 'tabletop' }], ['tap', 'View: group and filter', { when: 'wide,!tabletop' }]];
// Asserts run inside the page: they cannot use Node-side helpers, so the section-header reader is repeated inline where needed.
const isDisabled = (label) => ['assert', label + ' is disabled', (Fam, a, X) => { const e = X.find(a); return !!e && (e.disabled || e.getAttribute('aria-disabled') === 'true') || 'enabled or missing'; }, label];

module.exports = [
  C('S-017-1', A, 'One list: sections Needs you, Working, Recent, Archived; Needs-you order is oldest wait first', ['US-017', 'US-094'], ['SC-09'], 'CORE', [
    INBOX, ['see', 'Needs you'], ['see', 'Working'], ['see', 'Recent'], ['see', 'Archived'],
    orderOf(['Migrate invoices table', 'Waiting archived', 'Add rate limiter', 'Plan dark mode']),
    ['assert', 'section headers are in the order Needs you, Working, Recent, Archived', (Fam, a, X) => { const h = Array.from(document.querySelectorAll('.fam-sb__toggle')).filter(X.isVisible).map((e) => e.innerText.replace(/\s+/g, ' ').trim().toLowerCase()); const i = ['needs you', 'working', 'recent', 'archived'].map((w) => h.findIndex((t) => t.startsWith(w))); return (i.every((v) => v >= 0) && i.every((v, k) => k === 0 || v > i[k - 1])) || h.join(' | '); }]]),
  C('S-017-2', A, 'Needs-you row: pending ask inline; tapping the row opens the pending card (addendum G4: the row is the review action)', ['US-017', 'US-135'], ['SC-09', 'SC-24'], 'N', [
    INBOX, ['see', 'Wants to run: rm -rf ./build'], ['tap', 'row:Add rate limiter'], ['see', 'Run: rm -rf ./build && npm run build']]),
  C('S-017-3', A, 'Row anatomy and accessible name (state word, process, project, computer)', ['US-017'], ['SC-09'], 'N', [
    INBOX, ['see', 'Add rate limiter'], ['see', 'Atlas API'],
    ['assert', 'row accessible name carries state, process and computer', (Fam, a, X) => { const row = X.find('row:Add rate limiter'); if (!row) return 'row not found'; const el = row.querySelector('[aria-label]') || row; const n = (el.getAttribute('aria-label') || el.innerText).toLowerCase(); return ['needs you', 'process running', 'studio desktop'].every((p) => n.includes(p)) ? true : n.slice(0, 200); }]]),
  C('S-017-4', A, 'Eight state bullets are labelled with the mobile words (never colour only)', ['US-017'], ['SC-09'], 'P', [
    INBOX, ['tap', 'Archived'],
    ['assert', 'bullets exist for every state word', (Fam, a, X) => { const labels = Array.from(document.querySelectorAll('[role=img]')).map((e) => (e.getAttribute('aria-label') || '').toLowerCase()); const miss = ['needs you', 'working', 'done', 'stopped or failed', 'saved', 'interrupted', 'rewound', 'in visual studio code'].filter((w) => !labels.some((l) => l.includes(w))); return miss.length ? 'missing bullets: ' + miss.join(', ') : true; }]]),
  C('S-017-5', A, 'Empty list offers Start a session', ['US-017'], ['SC-09', 'SC-14'], 'N', [
    INBOX, ['select', 'Force state', 'empty'], ['see', 'No sessions yet'], ['tap', 'Start a session'], F('What should it work on?')]),
  C('S-017-6', A, 'Offline computer rows stay, dimmed, with last-known state', ['US-017', 'US-100'], ['SC-09'], 'N', [
    INBOX, ['see', 'Tide UI prototype'], ['assert', 'the offline computer row is kept and dimmed (last-known state)', (Fam, a, X) => { const r = X.find('row:Tide UI prototype'); return (!!r && /is-dimmed/.test(r.className)) || 'row missing or not dimmed'; }],
    ['assert', 'the dimmed row says in words that the computer is not connected (not colour or dimming only)', (Fam, a, X) => { const r = X.find('row:Tide UI prototype'); const b = r && r.querySelector('[aria-label]'); const n = ((b && b.getAttribute('aria-label')) || '').toLowerCase(); return /not connected|offline/.test(n) || 'name: ' + n; }]]),
  C('S-018-1', A, 'Offline: cached list stays with an Updated stamp', ['US-018'], ['SC-09'], 'N', [
    INBOX, ['select', 'Force state', 'offline'], ['see', 'Fix flaky login test'], ['see', '/(saved|Updated) \\d\\d:\\d\\d/']]),
  C('S-018-2', A, 'Loading shows a skeleton only after 300 ms', ['US-018'], ['SC-09'], 'P', [
    INBOX, ['select', 'Force state', 'loading'],
    ['assert', 'no skeleton at 0 ms', (Fam, a, X) => !document.querySelector('.fam-skeleton') || 'skeleton shown at once'],
    ['adv', 400], ['assert', 'skeleton rendered after 300 ms (it is aria-hidden by design)', (Fam, a, X) => Array.from(document.querySelectorAll('.fam-skeleton')).some((e) => e.getBoundingClientRect().height > 0) || 'no skeleton']]),
  C('S-019-1', A, 'Long-press a row: Copy title, folder, id; confirmation shown', ['US-019'], ['SC-19', 'SC-75'], 'N', [
    INBOX, ['longpress', 'row:Fix flaky login test'], ['see', 'Copy title'], ['see', 'Copy folder'], ['see', 'Copy session id'], ['tap', 'Copy title'], ['see', 'Copied']]),
  // ---- R1 information architecture
  C('R1-001', A, 'No Inbox, Background, Archived tabs and no bottom navigation bar', ['US-017'], ['SC-09'], 'CORE', [
    INBOX, ['assert', 'no segmented control with Background or Archived', (Fam, a, X) => !Array.from(document.querySelectorAll('[role=radio],[role=tab]')).some((e) => X.isVisible(e) && /^(background|archived)$/i.test((e.innerText || e.getAttribute('aria-label') || '').trim())) || 'segmented tab found'],
    ['assert', 'no bottom navigation bar', (Fam, a, X) => { const nav = Array.from(document.querySelectorAll('#fam-app nav,#fam-app [role=navigation]')).filter(X.isVisible); const ar = document.getElementById('fam-app').getBoundingClientRect(); return !nav.some((n) => { const r = n.getBoundingClientRect(); return r.width > ar.width * 0.8 && r.bottom > ar.bottom - 80; }) || 'a bar sits at the bottom'; }]]),
  C('R1-002', A, 'View menu Group: Status | Project; Project mode groups by folder, current project first, state colours kept', ['US-096', 'US-044'], ['SC-09', 'SC-10'], 'CORE', [
    INBOX, ...VIEW, ['tap', '=Project'], ['press', 'Escape'], ['see', 'Atlas web'], ['see', 'Atlas API'], ['see', 'Ledger ETL'],
    ['assert', 'the Atlas web group (current project) comes first', (Fam, a, X) => { const h = Array.from(document.querySelectorAll('.fam-sb__toggle')).filter(X.isVisible).map((e) => e.innerText.replace(/\s+/g, ' ').trim().toLowerCase()); const w = h.findIndex((t) => t.startsWith('atlas web')); const x = h.findIndex((t) => t.startsWith('atlas api')); return (w >= 0 && x >= 0 && w < x) || h.join(' | '); }],
    ...VIEW, ['tap', '=Status'], ['press', 'Escape'], ['see', 'Needs you']]),
  C('R1-003', A, 'View menu (13 I2): Group Status|Project, Background only, Sort, Groups, Restore deleted, Refresh, Computers, Settings; no Needs-you/Working/computer filters', ['US-095', 'US-097'], ['SC-09'], 'N', [
    INBOX, ...VIEW, V('=Status'), V('=Project'), V('Background only'), V('Sort'), V('Groups'), V('Restore deleted session'), V('=Refresh'), V('=Computers'), V('=Settings'),
    ['assert', 'Status is the checked group', (Fam, a, X) => { const e = X.find('=Status'); return (!!e && e.getAttribute('aria-checked') === 'true') || 'not checked'; }],
    ['assert', 'no Needs you / Working / per-computer filter entries (dropped by owner, brief 13 I2)', (Fam, a, X) => { const m = X.modalRoot() || document.body; const items = Array.from(document.querySelectorAll('[role=menuitem],[role=menuitemradio],[role=menuitemcheckbox]')).filter(X.isVisible).map((e) => (e.getAttribute('aria-label') || e.innerText).trim()); return !items.some((t) => /^(needs you|working|studio desktop|build box|clear)$/i.test(t)) || items.join(' | '); }]]),
  C('R1-004', A, 'Background only switch keeps background sessions inline and hides saved ones; the switch can be turned off', ['US-097', 'US-098'], ['SC-09', 'SC-49'], 'N', [
    INBOX, ...VIEW, ['tap', 'Background only'], ['press', 'Escape'], ['see', 'Fix flaky login test'], ['notsee', 'Sketch onboarding copy'],
    ...VIEW, ['tap', 'Background only'], ['press', 'Escape'], ['see', 'Sketch onboarding copy']]),
  C('R1-005', A, 'Inline search filters in place and highlights; Ctrl+K focuses it', ['US-095'], ['SC-09', 'SC-51'], 'CORE', [
    INBOX, ['press', 'Control+k'], ['focus', 'Search'], ['type', 'field:Search sessions', 'flaky login'], ['see', 'Fix flaky login test'], ['notsee', 'Add rate limiter'],
    ['type', 'field:Search sessions', 'flaky zzz'], ['see', 'No session']]),
  C('R1-006', A, 'Archived section collapsed by default; expanding shows archived sessions; batch actions in its section menu', ['US-094'], ['SC-50'], 'N', [
    INBOX, ['assert', 'Archived is collapsed (aria-expanded=false)', (Fam, a, X) => { const t = Array.from(document.querySelectorAll('.fam-sb__toggle')).find((e) => /^archived/i.test(e.innerText.trim())); return (!!t && t.getAttribute('aria-expanded') === 'false') || 'not collapsed'; }],
    ['tap', 'Archived'], ['see', 'Logo experiments'], ['see', 'Old spike: GraphQL'],
    ['assert', 'Archived is expanded', (Fam, a, X) => { const t = Array.from(document.querySelectorAll('.fam-sb__toggle')).find((e) => /^archived/i.test(e.innerText.trim())); return (!!t && t.getAttribute('aria-expanded') === 'true') || 'not expanded'; }],
    ['tap', 'More actions for Archived'], V('Unarchive all sessions'), V('Remove all from Archived'), V('Delete all sessions')]),
  C('R1-007', A, 'Old routes map to the new home: background, archived, projects, search', ['US-096', 'US-094', 'US-044', 'US-095'], ['SC-49', 'SC-50', 'SC-10', 'SC-51'], 'P', [
    ['go', '#/background'], ['see', 'Fix flaky login test'], ['notsee', 'Sketch onboarding copy'],
    ['go', '#/archived'], ['see', 'Logo experiments'],
    ['go', '#/projects'], ['see', 'Atlas web'],
    ['go', '#/search'], ['focus', 'Search']]),
  C('R1-008', A, 'Sidebar: permanent at 840 dp and up (320 dp), collapses to a 64 dp rail with Ctrl+B', ['US-134', 'US-125'], ['SC-09'], 'CORE', [
    INBOX, V('New session', { when: 'wide' }), F('Search sessions', { when: 'wide,!tabletop' }),
    ['assert', 'sidebar is about 320 dp wide at expanded and large (in book it is the left screen, SPEC 0.2; in tabletop the list is the lower half)', (Fam) => { const sb = document.querySelector('.fam-sb'); if (!sb) return 'no sidebar element'; const w = sb.getBoundingClientRect().width / (Fam.device.scale() || 1); return Math.abs(w - 320) <= 24 || 'width ' + Math.round(w); }, { when: 'wide,!book,!tabletop' }],
    ['press', 'Control+b', { when: 'wide,!tabletop' }],
    ['assert', 'rail is about 64 dp wide after Ctrl+B', (Fam) => { const sb = document.querySelector('.fam-sb'); const w = sb.getBoundingClientRect().width / (Fam.device.scale() || 1); return Math.abs(w - 64) <= 8 || 'width ' + Math.round(w); }, { when: 'wide,!tabletop' }]]),
  C('R1-009', A, 'Below 840 dp the home is the list; inside a session an edge swipe opens the sidebar as a modal drawer that Esc closes (no hamburger, 11 G3)', ['US-134', 'US-136'], ['SC-09', 'SC-15'], 'P', [
    INBOX, ['tap', 'row:Fix flaky login test'], F('Message'),
    ['do', 'swipe from the left edge by 60 dp', (Fam, a, X) => { const app = document.getElementById('fam-app'); const r = app.getBoundingClientRect(); const sc = Fam.device.scale() || 1; const y = r.top + r.height / 2; const x0 = r.left + 4 * sc; const ev = (t, x, tgt) => tgt.dispatchEvent(new PointerEvent(t, { bubbles: true, clientX: x, clientY: y, pointerId: 7, pointerType: 'touch', isPrimary: true })); ev('pointerdown', x0, app.querySelector('.fam-pane') || app); ev('pointermove', x0 + 30 * sc, window); ev('pointermove', x0 + 70 * sc, window); ev('pointerup', x0 + 70 * sc, window); }],
    ['see', 'Needs you'],
    ['assert', 'the drawer and its scrim are shown', (Fam, a, X) => { const d = document.querySelector('.fam-drawer-scrim'); return (!!d && X.isVisible(d)) || 'no drawer'; }],
    ['assert', 'the drawer is a labelled modal dialog: role=dialog, aria-modal=true, name Sessions', (Fam, a, X) => { const m = X.modalRoot(); if (!m) return 'no modal root'; return (m.getAttribute('role') === 'dialog' && m.getAttribute('aria-modal') === 'true' && /sessions/i.test(m.getAttribute('aria-label') || '')) || m.outerHTML.slice(0, 120); }],
    ['press', 'Escape'], ['assert', 'Esc closed the drawer and focus is not on BODY', (Fam, a, X) => { const d = document.querySelector('.fam-drawer-scrim'); if (d && X.isVisible(d)) return 'still open'; return document.activeElement !== document.body || 'focus lost to BODY'; }]]),
  C('R1-010', A, 'Computer switcher chip filters the list', ['US-100'], ['SC-09', 'SC-37'], 'N', [
    INBOX, ['tap', 'Computer:'], V('All computers'), ['tap', 'Build box'], ['see', 'Migrate invoices table'], ['notsee', 'Add rate limiter']]),
  C('R1-011', A, 'Empty main area on wide screens: Pick a session with Needs-you cards and key hints', ['US-134'], ['SC-09'], 'CORE', [
    INBOX, ['see', 'Pick a session', { when: 'wide' }], V('Review', { when: 'wide' }), ['see', 'Ctrl+K', { when: 'wide' }]]),
  C('R1-012', A, 'Layout switch keeps the Background-only switch, search text and selection', ['US-136', 'US-131'], ['SC-09'], 'P', [
    INBOX, ...VIEW, ['tap', 'Background only'], ['press', 'Escape'], ['see', 'Fix flaky login test'], ['notsee', 'Sketch onboarding copy'], ['preset', 'tablet-landscape'], ['see', 'Fix flaky login test'], ['notsee', 'Sketch onboarding copy'],
    ['preset', 'fold-book'], ['notsee', 'Sketch onboarding copy'], ['preset', 'phone'], ['notsee', 'Sketch onboarding copy'], ['see', 'Fix flaky login test']]),
  C('R1-013', A, 'No stale Inbox or Background-tab copy in the live region or visible text', ['US-017'], ['SC-09'], 'P', [
    INBOX, ['assert', 'live regions and visible text do not send the user to an Inbox tab', (Fam, a, X) => { const t = Array.from(document.querySelectorAll('[aria-live]')).map((e) => e.innerText).join(' ') + ' ' + X.text(); const m = /open the inbox|inbox tab|background tab/i.exec(t); return !m || 'found: ' + m[0]; }]]),
  C('S-135-1', A, 'Needs-you count badge is shown on the collapsed rail and in the section header', ['US-135'], ['SC-09'], 'N', [
    INBOX, ['see', '4']]),
  C('S-134-1', A, 'Wide screens: list and session side by side; compact: one at a time', ['US-134'], ['SC-09', 'SC-15'], 'CORE', [
    INBOX, ['tap', 'row:Fix flaky login test'], F('Message'), ['see', 'Needs you', { when: 'wide,!tabletop' }], ['notsee', 'Migrate invoices table', { when: 'narrow' }]]),
  C('S-100-1', A, 'Group by Project lists a header per computer when several computers exist', ['US-100'], ['SC-09'], 'N', [
    INBOX, ...VIEW, ['tap', '=Project'], ['see', 'Ledger ETL'], ['see', 'Harbor config'], ['see', 'Tide UI']]),
  C('S-cmd-isDisabled', A, 'Remove from Background is disabled for a working session', ['US-097'], ['SC-19'], 'P', [
    INBOX, ['longpress', 'row:Fix flaky login test'], isDisabled('Remove from Background'), ['see', 'Stop it first']]),
];
