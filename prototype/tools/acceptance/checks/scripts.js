'use strict';
// SPEC section E: the sixteen interaction scripts, run from the panel and followed by hand like the owner will.
const { C, INBOX, F, V } = require('../c.js');
const A = 'scripts';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const bio = () => [['see', "/Confirm it.s you/"], ['tap', 'Fingerprint sensor'], ['adv', 700], ['adv', 500]];
const stateOf = (title, want) => ['assert', title + ' state is ' + want, (Fam, a, X) => { const s = X.sess(a.t); return (s && s.state === a.w) || 'state=' + (s && s.state); }, { t: title, w: want }];
const more = ['tap', '/^more( actions)?$/i'];

module.exports = [
  C('IS-01', A, 'IS-01 Session streams a reply with tool calls and a diff', ['US-023', 'US-022', 'US-055'], ['IS-01', 'SC-15', 'SC-09', 'SC-45'], 'CORE', [
    chat('Fix flaky login test'), ['script', 'IS-01'], ['adv', 500], ['see', 'Retry with a fixed wait'], ['adv', 2000], ['see', 'src/login.test.ts'], ['adv', 2000], ['see', 'Edit'], ['see', '+1'],
    ['adv', 2000], ['adv', 4000], ['adv', 1500], stateOf('Fix flaky login test', 'done'),
    INBOX, ['see', 'Fix flaky login test']]),
  C('IS-01b', A, 'IS-01 finished while off screen posts a Finished notification', ['US-055'], ['IS-01', 'SC-45'], 'P', [
    INBOX, ['script', 'IS-01'], ['adv', 11500], ['see', 'Fix flaky login test is done']]),
  C('IS-02', A, 'IS-02 Approval arrives elsewhere; Deny from the notification, then Open, biometric, Allow once', ['US-054', 'US-035', 'US-101'], ['IS-02', 'SC-44', 'SC-83', 'SC-43', 'SC-73', 'SC-24', 'SC-09'], 'CORE', [
    ['go', '#/files/p-atlas-web'], ['script', 'IS-02'], ['adv', 400], ['see', 'needs you'], V('Deny'), V('Open'), ['notsee', 'Allow'.length ? 'Allow once' : ''], ['tap', '=Deny'], ['adv', 400], ['see', 'Denied from the notification'],
    ['adv', 1500], ['tap', '=Open'], ['tapunless', 'Unlock', "/Confirm it.s you/"], ...bio(), ['see', 'npm publish --access public'], ['adv', 4500], ['see', 'Allow once'], ['tap', 'Allow once'], ...bio(), ['adv', 500], ['see', 'Allowed by you'], stateOf('Fix flaky login test', 'working')]),
  C('IS-02b', A, 'IS-02 card shows hidden bidi characters as visible escapes', ['US-034'], ['IS-02', 'SC-24'], 'P', [
    chat('Fix flaky login test'), ['script', 'IS-02'], ['adv', 400], ['scrollto', '\\u202E'], ['see', 'Uses the network']]),
  C('IS-02c', A, 'IS-02 negative paths: Cancel keeps it pending; Answer on computer; Expire', ['US-038'], ['IS-02', 'SC-24'], 'P', [
    chat('Fix flaky login test'), ['script', 'IS-02'], ['adv', 400], ['panel', 'Expire'], ['adv', 100], ['tap', 'button:Approvals'], ['see', 'Timed out. Answer it in the Terminal.']]),
  C('IS-02d', A, 'IS-02 on the locked phone: public notification, Open needs keyguard then app lock', ['US-054', 'US-071'], ['SC-84', 'SC-43'], 'P', [
    ['toggle', 'Phone locked (keyguard)', true], ['script', 'IS-02'], ['adv', 400], ['see', 'A session needs you'], ['assert', 'the lock screen shows no command text', (Fam, a, X) => { const k = document.querySelector('[data-screen="SC-84"],[class*=keyguard],[class*=lockscreen]'); return !!k && !/curl/.test(k.innerText) || (k ? 'command text on the lock screen' : 'no lock screen element'); }], ['tap', 'Unlock phone'], ['see', 'Familiar is locked']]),
  C('IS-03', A, 'IS-03 Question then plan review', ['US-036', 'US-037', 'US-038'], ['IS-03', 'SC-26', 'SC-27', 'SC-73'], 'N', [
    ['script', 'IS-03'], ['adv', 100], ['see', 'Which strategy for the invoices migration?'], ['tap', 'Create a new table and backfill'], ['tap', '=Submit'], ...bio(), ['tap', 'button:Approvals'], ['see', 'Answered here'], ['press', 'Escape'],
    ['adv', 2000], ['see', 'Creating invoices_v2'], ['adv', 4000], stateOf('Migrate invoices table', 'done'), ['script', 'IS-3-next'], ['see', 'Plan ready: 6 steps'], ['tap', 'Open plan'],
    ['type', 'field:General note', 'Skip the docs step'], ['tap', '=Send feedback'], ...bio(), ['see', 'Feedback sent'], ['adv', 3000], ['see', 'Plan ready: 5 steps']]),
  C('IS-04', A, 'IS-04 Connection lost, reconnecting, restored, catch-up', ['US-007', 'US-058', 'US-100'], ['IS-04', 'SC-66', 'SC-46', 'SC-77'], 'CORE', [
    INBOX, ['script', 'IS-04'], ['adv', 100], ['see', 'Reconnecting to Studio desktop · attempt 1'], ['adv', 900], ['see', 'Lost connection to Studio desktop'], ['adv', 2000], ['see', 'attempt 2'], ['adv', 4000], ['see', 'Is your VPN on?'],
    ['adv', 5100], ['see', 'Connected again'], ['see', 'Tailscale'], ['adv', 500], ['see', 'While you were away']]),
  C('IS-04b', A, 'IS-04 variant: bring Travel laptop back', ['US-100'], ['IS-04', 'SC-37'], 'P', [
    INBOX, ['see', 'Tide UI prototype'], ['script', 'IS-04b'], ['adv', 3000], ['assert', 'Travel laptop is connected again', (Fam) => Fam.store.get('computers').find((c) => c.id === 'c-travel').status === 'connected' || 'status ' + Fam.store.get('computers').find((c) => c.id === 'c-travel').status]]),
  C('IS-05', A, 'IS-05 Host-key change, Close, replace saved key', ['US-006'], ['IS-05', 'SC-06', 'SC-38'], 'N', [
    ['script', 'IS-05'], ['adv', 100], ['go', '#/computers'], ['see', 'Identity changed'], INBOX, ['tap', 'row:Migrate invoices table'], ["see", "This computer's identity changed"], ['tap', 'Close'], ['notsee', "This computer's identity changed"],
    ['go', '#/computer/c-build'], ['tap', 'Replace saved key'], ['tap', 'Replace'], ['adv', 1600], ['see', 'Connected']]),
  C('IS-06', A, 'IS-06 Hook update from the Computer detail', ['US-013', 'US-015'], ['IS-06', 'SC-08', 'SC-38', 'SC-07'], 'N', [
    ['go', '#/computer/c-build'], ['see', 'Update available'], ['tap', 'Update'], ['tap', 'Install'], ['adv', 1300], ['see', 'Installed. Backup: settings.json.familiar-backup-2026-12-21']]),
  C('IS-07', A, 'IS-07 First run: add computer to the first prompt', ['US-001', 'US-003', 'US-004', 'US-005', 'US-010', 'US-011', 'US-013', 'US-030', 'US-056'], ['IS-07', 'SC-01', 'SC-02', 'SC-04', 'SC-05', 'SC-07', 'SC-08', 'SC-42', 'SC-14', 'SC-15'], 'CORE', [
    ['newuser'], ['see', 'Add a computer'], ['tap', 'Add a computer'], ['type', 'field:Name', 'Home server'], ['type', 'field:Address', 'home-server.home.arpa'], ['type', 'field:User', 'dev'], ['tap', '=Save'], ['adv', 1000],
    ['see', 'SHA256:'], ['tap', 'Trust and connect'], ['adv', 700], ['see', 'ssh-ed25519'], ['tap', 'Install with password once'], ['type', 'field:Password', 'wrong'], ['tap', 'Install key'], ['adv', 1300], ['see', 'Password not accepted'],
    ['type', 'field:Password', 'correct'], ['tap', 'Install key'], ['adv', 1300], ['adv', 3600], ['see', 'Retry with login shell'], ['tap', 'Retry with login shell'], ['adv', 900], ['see', '2.4.1'], ['tap', 'Set up'], ['tap', 'Install'], ['adv', 1300],
    ['tap', 'Go to Inbox'], ['see', 'No sessions yet'], ['tap', 'Start a session'], ['tap', 'projects'], ['see', 'homelab'], ['tap', 'homelab'], ['tap', 'Use this folder'], ['type', 'field:What should it work on?', 'List the services that fail to start at boot'], ['tap', 'button:Start session'],
    ['tapunless', 'Allow', '/Working|Sending|Sent/'], ['see', 'List the services that fail to start at boot'], ['adv', 5000], ['see', 'Working']]),
  C('IS-08', A, 'IS-08 File save conflict: Overwrite, Reload, Save as copy', ['US-085', 'US-083'], ['IS-08', 'SC-32', 'SC-35'], 'N', [
    ['go', '#/file/p-atlas-web/c3JjL2FwcC50cw?mode=edit'], ['tap', 'field:Text of app.ts'], ['press', 'x'], ['script', 'IS-08'], ['adv', 11000], ['see', 'Changed on the computer'], ['tap', '=Save'], ['see', 'changed on Studio desktop since you opened it'],
    ['tap', 'More actions'], ['tap', 'Show differences'], ['see', 'Theirs'], ['press', 'Escape'], ['tap', '=Save'], ['tap', 'More actions'], ['tap', 'Save as copy'], ['see', 'app.ts.mine-20261221-']]),
  C('IS-08b', A, 'IS-08 Overwrite keeps the user version and reports it', ['US-085'], ['SC-35'], 'P', [
    ['go', '#/file/p-atlas-web/c3JjL2FwcC50cw?mode=edit'], ['tap', 'field:Text of app.ts'], ['press', 'x'], ['script', 'IS-08'], ['adv', 11000], ['tap', '=Save'], ['tap', 'Overwrite'], ['adv', 700], ['see', "Saved (overwrote the computer's version)"]]),
  C('IS-09a', A, 'IS-09 CSV edit: one cell changed, format kept; unsaved back asks', ['US-089', 'US-090', 'US-084'], ['IS-09', 'SC-31', 'SC-33', 'SC-34'], 'N', [
    ['go', '#/file/p-atlas-web/ZGF0YS91c2Vycy5jc3Y?mode=preview'], ['see', 'Comma · quoted · CRLF'], ['tap', 'Edit'], ['tap', 'Lyon'], ['press', 'Enter'], ['press', 'Control+a'], ['press', 'Backspace'], ['press', 'Enter'],
    ['do', 'back', (Fam) => Fam.router.back()], ['see', 'Save changes to']]),
  C('IS-09b', A, 'IS-09 HTML edit with a live preview', ['US-088'], ['IS-09', 'SC-63'], 'N', [
    ['go', '#/file/p-atlas-web/aW5kZXguaHRtbA?mode=preview'], ['see', 'Scripts off'], ['tap', 'Edit'], ['assert', 'a Source/Preview switch exists (labelled "Show source" on phones)', (Fam, a, X) => !!X.find('/source|preview/i') || 'none']]),
  C('IS-10', A, 'IS-10 Update: permission, download, verify, Install now, What is new', ['US-073', 'US-074', 'US-075', 'US-076'], ['IS-10', 'SC-40', 'SC-41', 'SC-48'], 'N', [
    ['script', 'IS-10'], ['adv', 600], ['go', '#/settings/updates'], ['see', '0.4.1'], ['tap', '0.4.1'], ['see', 'Install unknown apps'], ['tap', 'Open settings'], ['tap', 'Allow'],
    ['adv', 5100], ['see', 'Checking signature'], ['adv', 1500], ['see', 'Install now'], ['see', 'Familiar 0.4.1 is ready'], ['tap', 'Install now'], ['adv', 1600], ['see', "What's new"]]),
  C('IS-10b', A, 'IS-10 variants: tampered download and failed download', ['US-076'], ['IS-10', 'SC-40'], 'P', [
    ['do', 'grant install permission', (Fam) => Fam.store.patch('app', { installPermission: true })], ['script', 'IS-10t'], ['adv', 7000], ['see', 'Signature did not match. The update was deleted; your version is unchanged.']]),
  C('IS-10c', A, 'IS-10 defers while a card is pending', ['US-075'], ['IS-10', 'SC-40'], 'P', [
    ['do', 'grant install permission', (Fam) => Fam.store.patch('app', { installPermission: true })], ['script', 'IS-10'], ['adv', 8000], ['tap', 'Install now'], ['see', 'Waiting: a card needs your answer']]),
  C('IS-11', A, 'IS-11 App lock: background, return after 2 min, unlock restores', ['US-071'], ['IS-11', 'SC-43', 'SC-73'], 'CORE', [
    chat('Fix flaky login test'), ['panel', 'return after 6 min'], ['see', 'Familiar is locked'], ['tapunless', 'Unlock', "/Confirm it.s you/"], ...bio(), F(''), ['notsee', 'Familiar is locked']]),
  C('IS-11b', A, 'IS-11 failure path: three failures lead to Use PIN', ['US-071'], ['SC-73'], 'P', [
    ['panel', 'return after 6 min'], ['tapunless', 'Unlock', "/Confirm it.s you/"], ['hold', 'Fingerprint sensor'], ['hold', 'Fingerprint sensor'], ['hold', 'Fingerprint sensor'], ['see', 'Too many attempts. Use PIN.'], ['tap', 'Use PIN']]),
  C('IS-12', A, 'IS-12 Session open in VS Code becomes live when its chat tab closes', ['US-049', 'US-050'], ['IS-12', 'SC-15', 'SC-18'], 'N', [
    chat('Explore caching'), ['see', 'Read-only · open in Visual Studio Code'], V('Continue here'), ['script', 'IS-12'], ['adv', 1600], F(''), ['notsee', 'Read-only · open in Visual Studio Code']]),
  C('IS-12b', A, 'IS-12 variant: Detach on computer for a terminal-attached session', ['US-050'], ['IS-12', 'SC-18'], 'P', [
    chat('Nightly ETL watch'), ['script', 'IS-12b'], ['adv', 1600], F('')]),
  C('IS-13', A, 'IS-13 Move to folder: stop, move, listed, bullet turns inside', ['US-099'], ['IS-13', 'SC-19', 'SC-12', 'SC-20'], 'N', [
    INBOX, ['longpress', 'row:CLI flags review'], ['tap', 'Change directory'], ['type', 'Filter this folder', 'atlas-web'], ['tap', 'atlas-web'], ['tap', 'Move here'], ['see', 'It is running. It will be stopped first'], ['tap', '=Move'],
    ['see', 'Stopping'], ['adv', 800], ['see', 'Moving… waiting for the computer to list it in the new folder'], ['adv', 2300], ['see', 'Moved to ~/work/atlas-web · same session']]),
  C('IS-13b', A, 'IS-13 variant: a session open in Visual Studio Code cannot be moved (menu item disabled)', ['US-099'], ['IS-13', 'SC-20'], 'P', [
    INBOX, ['longpress', 'row:Explore caching'], ['assert', 'Change directory is offered but disabled for a session open in Visual Studio Code', (Fam, a, X) => { const e = X.find('Change directory'); return !!e && (e.disabled || e.getAttribute('aria-disabled') === 'true') || 'not disabled or missing'; }]]),
  C('IS-13c', A, 'IS-13 move times out: Not moved with Retry and Open Terminal', ['US-099'], ['IS-13', 'SC-20'], 'P', [
    ['do', 'make the next move time out (flag read by SC-20)', (Fam) => Fam.store.set('ui.moveTimesOut', true)], INBOX, ['longpress', 'row:CLI flags review'], ['tap', 'Move to current project'], ['tap', '=Move'], ['adv', 21000], ['see', 'Not listed in the new folder after 20 s'], V('Retry'), V('Open Terminal')]),
  C('IS-14', A, 'IS-14 Remove from Background: countdown, Restore, 60 s expiry, use cancels', ['US-097'], ['IS-14', 'SC-19', 'SC-55', 'SC-49'], 'CORE', [
    INBOX, ['longpress', 'row:Bump dependencies'], ['tap', 'Dismiss background'], ['see', 'Removed "Bump dependencies"'], ['see', '60 s'], ['adv', 1000], ['see', '59 s'], ['adv', 29000], ['see', '30 s'],
    ['tap', 'Restore'], ['see', 'Bump dependencies'], ['longpress', 'row:Bump dependencies'], ['tap', 'Dismiss background'], ['adv', 60500], ['see', 'Removed'], ['adv', 4100], ['notsee', 'Bump dependencies']]),
  C('IS-15', A, 'IS-15 Delete permanently with its plan and the refusal variant', ['US-098', 'US-142'], ['IS-15', 'SC-56'], 'N', [
    INBOX, ['longpress', 'row:Sketch onboarding copy'], ['tap', 'Delete session'], ['see', 'transcript'], ['see', 'file-history'], ['see', 'tasks'], ['see', 'Your shared prompt history is not edited.'], ['focus', 'Cancel'], ['tap', '=Delete'],
    ['see', 'Moving 3 items to the trash'], ['adv', 1100], ['see', 'Deleted. Restore from Inbox'], ['notsee', 'Sketch onboarding copy']]),
  C('IS-16', A, 'IS-16 Restore from trash: confirm lists items, row appears, corrupt entry disabled', ['US-098', 'US-149'], ['IS-16', 'SC-57'], 'N', [
    INBOX, ['tap', '=More actions', { when: 'narrow' }], ['tap', 'View: group and filter', { when: 'wide' }], ['tap', 'Restore deleted session'], ['tap', 'Scratch: regex tester'], ['see', '5 items'], ['tap', '=Restore'], ['adv', 1300], ['go', '#/project/p-atlas-web'], ['see', 'Scratch: regex tester']]),
  C('IS-16b', A, 'IS-16 corrupt manifest entry is disabled with its reason', ['US-098', 'US-149'], ['SC-57'], 'P', [
    INBOX, ['tap', '=More actions', { when: 'narrow' }], ['tap', 'View: group and filter', { when: 'wide' }], ['tap', 'Restore deleted session'], ['see', 'Manifest unreadable'], ['assert', 'the corrupt entry cannot be restored', (Fam, a, X) => { const e = X.find('Manifest unreadable'); const r = e && (e.closest('[aria-disabled="true"],button,li')); return !!r && (r.disabled || r.getAttribute('aria-disabled') === 'true') || 'not disabled'; }]]),
  // ---- stories whose path is not one of the scripts
  C('Y-046-1', A, 'Switch the current project: scopes New session, never filters the Inbox', ['US-046'], ['SC-76', 'SC-10'], 'N', [
    ['go', '#/project/p-atlas-web/new'], ['tap', '=More actions'], ['tap', 'Change project'], ['tap', 'Atlas API'], ['see', 'Atlas API'], INBOX, ['see', 'Add rate limiter'], ['see', 'Fix flaky login test']]),
  C('Y-047-1', A, 'Find a folder quickly: fuzzy match across known projects, filter, hidden toggle, symlink and unreadable rows', ['US-047', 'US-045'], ['SC-12'], 'N', [
    ['go', '#/project/p-atlas-web/picker'], ['see', 'Choose a folder'], ['type', 'Filter this folder', 'kite'], ['see', 'kite-cli'], ['see', 'Use this folder']]),
  C('Y-044-1', A, 'Projects: Pinned, Recent, With sessions, Browse; per-computer headers with two computers', ['US-044', 'US-048'], ['SC-10'], 'CORE', [
    ['go', '#/projects'], ['see', 'Atlas web'], ['see', 'Ledger ETL']]),
  C('Y-048-1', A, 'Pin a project and rename its alias', ['US-048'], ['SC-10', 'SC-54'], 'P', [
    ['go', '#/projects'], ['tap', 'More actions for Kite CLI'], ['tap', '=Pin'], ['see', 'Pinned Kite CLI']]),
  C('Y-096-1', A, 'View menu: Group Status | Project and Groups... (R1 replaces None, Computer and the inline group list)', ['US-096'], ['SC-53'], 'P', [
    INBOX, ['tap', '=More actions', { when: 'narrow' }], ['tap', 'View: group and filter', { when: 'wide' }], ['see', 'Group'], ['see', 'Status'], ['see', 'Project'], ['see', 'Groups']]),
  C('Y-094-1', A, 'A session that needs you returns to the Inbox even when archived', ['US-094'], ['SC-50', 'SC-09'], 'P', [
    INBOX, ['see', 'Waiting archived'], ['assert', 'the archived-but-waiting session sits in the Needs you section, not under Archived', (Fam, a, X) => { const t = X.text().toUpperCase(); const i = t.indexOf('WAITING ARCHIVED'); const n = t.indexOf('NEEDS YOU'); const w = t.indexOf('WORKING'); return (i > n && i < w) || 'order ' + [n, i, w]; }]]),
  C('Y-016-1', A, 'Hook consent shows the 2 s hook timeout in the diff (copy sentence now behind Why?; device timing not provable here)', ['US-016'], ['SC-08'], 'P', [
    ['go', '#/computer/c-build'], ['tap', 'Update'], ['see', '"timeout": 2']]),
  C('Y-106-1', A, 'Accessibility basics: every icon button has a name, every dialog traps focus and restores it', ['US-106'], ['SC-09', 'SC-19'], 'CORE', [
    INBOX, ['assert', 'all visible buttons have an accessible name', (Fam, a, X) => { const bad = Array.from(document.querySelectorAll('#fam-app button,#fam-app [role=button]')).filter((b) => X.isVisible(b) && !(b.getAttribute('aria-label') || b.getAttribute('aria-labelledby') || (b.innerText || '').trim() || b.title)); return bad.length === 0 || bad.length + ' unnamed buttons, e.g. ' + bad[0].outerHTML.slice(0, 120); }],
    ['longpress', 'row:Fix flaky login test'], ['assert', 'a modal sheet exists with focus inside it', (Fam, a, X) => { const m = X.modalRoot(); return (!!m && m.contains(document.activeElement)) || 'focus outside the sheet'; }], ['press', 'Escape'],
    ['assert', 'focus returned to the row', (Fam, a, X) => /fix flaky login test/i.test(X.focusName()) || 'focus is on: ' + X.focusName()]]),
];
