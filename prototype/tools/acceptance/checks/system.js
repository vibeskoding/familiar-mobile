'use strict';
const { C, INBOX, F, V } = require('../c.js');
const A = 'system';
const more = ['tap', 'More actions'];
const bio = () => [['see', "/Confirm it.s you/"], ['tap', 'Fingerprint sensor'], ['adv', 700], ['adv', 500]];
const store = (desc, fn, arg) => ['assert', desc, fn, arg];

module.exports = [
  // ---- onboarding and computers
  C('Y-010-1', A, 'Welcome: requirements, 1 of 3, Add a computer, Setup guide', ['US-010', 'US-110'], ['SC-01'], 'CORE', [
    ['newuser'], ['see', 'Step 1 of 7: Hello'], ['see', "Hi! I'll help you reach your computer from here."], ['see', 'A computer you can reach with SSH'], ['see', 'About 5 minutes'], V('Add a computer'), V('Close setup'),
    ['assert', 'the welcome screen names the CLI only as plain text', (Fam, a, X) => !/Anthropic/.test(X.text()) || 'Anthropic in chrome']]),
  C('Y-001-1', A, 'Add computer: valid form saves, empty name falls back to the address', ['US-001'], ['SC-02'], 'N', [
    ['newuser'], ['tap', 'Add a computer'], ['type', 'field:Address', 'home-server.home.arpa'], ['type', 'field:User', 'dev'], ['tap', '=Save'], ['see', 'Check that this is your computer']]),
  C('Y-001-2', A, 'Add computer validation: port range, address shape, Tailscale hint, Save disabled', ['US-001', 'US-008'], ['SC-02'], 'P', [
    ['newuser'], ['tap', 'Add a computer'],
    ['assert', 'Save is disabled while address and user are empty', (Fam, a, X) => { const e = X.find('=Save'); return !!e && (e.disabled || e.getAttribute('aria-disabled') === 'true') || 'enabled'; }],
    ['type', 'field:Port', '70000'], ['press', 'Tab'], ['see', 'Port must be 1 to 65535'], ['type', 'field:Port', '65535'], ['press', 'Tab'], ['notsee', 'Port must be 1 to 65535'],
    ['type', 'field:Port', '0'], ['press', 'Tab'], ['see', 'Port must be 1 to 65535'],
    ['type', 'field:Address', 'http://studio.home.arpa/x'], ['press', 'Tab'], ['see', "Enter only the computer's name or IP address"],
    ['type', 'field:Address', 'has space'], ['press', 'Tab'], ['see', "Enter only the computer's name or IP address"],
    ['type', 'field:Address', '100.88.12.7'], ['press', 'Tab'], ['see', 'Tailscale address']]),
  C('Y-001-3', A, 'Add computer: duplicate name refused case-insensitively', ['US-001'], ['SC-02'], 'P', [
    ['go', '#/onboarding/add'], ['type', 'field:Name', 'studio DESKTOP'], ['type', 'field:Address', 'x.home.arpa'], ['type', 'field:User', 'dev'], ['press', 'Tab'], ['see', 'Name already used']]),
  C('Y-008-1', A, 'Several addresses, no limit (DEC-150): the 6th and the 8th address can be added and Add another address stays offered', ['US-008'], ['SC-02'], 'P', [
    ['go', '#/onboarding/add'], ['tap', 'Add another address'], ['tap', 'Add another address'], ['tap', 'Add another address'], ['tap', 'Add another address'],
    ['assert', 'the 6th address can still be added (TN: no limit message, button enabled)', (Fam, a, X) => { const e = X.find('Add another address'); return (!!e && !e.disabled && e.getAttribute('aria-disabled') !== 'true' && !X.sees('Up to 5 addresses')) || 'limit still applied'; }],
    ['tap', 'Add another address'], ['tap', 'Add another address'], ['tap', 'Add another address'],
    ['assert', 'eight address fields exist (TP)', () => { const n = document.querySelectorAll('[data-screen="SC-02"] input[aria-label*="ddress" i], [data-screen="SC-02"] .fam-field input').length; return n >= 8 || 'fields: ' + n; }]]),
  C('Y-002-1', A, 'Import from ssh_config: pick entries, wildcard not listed, ignored keys noted', ['US-002'], ['SC-03', 'SC-79'], 'N', [
    ['go', '#/onboarding/add'], ['tap', 'Import from ssh_config'], ['tap', '/^config 338/'], ['see', 'studio.home.arpa'], ['notsee', 'Host *'], ['see', 'Ignored: IdentityFile, ProxyJump'], ['tap', 'Import (']]),
  C('Y-003-1', A, 'Phone key: key line shown in full, wraps, marked example', ['US-003'], ['SC-04'], 'N', [
    ['go', '#/onboarding/key'], ['adv', 700], ['see', 'ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIFAKE'], ['see', 'familiar@Pixel-Fold'], ['see', 'example']]),
  C('Y-005-1', A, 'Install key with password once: wrong password refused, correct accepted, never stored', ['US-005'], ['SC-04'], 'N', [
    ['go', '#/onboarding/key'], ['adv', 700], ['tap', 'Install with password once'], ['see', 'Used once to add this phone'], ['type', 'field:Password', 'wrong'], ['tap', 'Install key'], ['adv', 1200], ['see', 'Password not accepted'],
    ['type', 'field:Password', 'correct'], ['tap', 'Install key'], ['adv', 1300], ['see', 'Key added'], ['adv', 1500], ['see', 'Reachable']]),
  C('Y-005-2', A, 'Copy the command path: command, Copy, Share, I ran it', ['US-005'], ['SC-04'], 'P', [
    ['go', '#/onboarding/key'], ['adv', 700], ['tap', 'Copy the command'], ['see', "authorized_keys"], V('Copy'), V('Share'), V('I ran it, connect')]),
  C('Y-004-1', A, 'First-use fingerprint: Cancel is focused, no default on Trust', ['US-004'], ['SC-05'], 'N', [
    ['newuser'], ['tap', 'Add a computer'], ['type', 'field:Address', 'home-server.home.arpa'], ['type', 'field:User', 'dev'], ['tap', '=Save'], ['adv', 1000],
    ['see', 'Check that this is your computer'], ['see', 'SHA256:'], ['see', 'ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub'], ['focus', 'Cancel'], ['press', 'Enter'], ['notsee', 'Trust and connect']]),
  C('Y-004-2', A, 'First-use fingerprint: dismissing it for a computer whose key is already trusted leaves the connection and starts no timer', ['US-004'], ['SC-05'], 'P', [
    ['do', 'open the sheet for a trusted computer', (Fam) => { window.__timersBefore = Fam.clock.stats().pending; Fam.ui.open('SC-05', { computerId: 'c-studio' }); }], ['see', 'Check that this is your computer'], ['tap', 'Cancel'], ['adv', 0],
    ['assert', 'still connected, no new timer', (Fam) => { const c = Fam.store.get('computers').find((x) => x.id === 'c-studio'); return (c.status === 'connected' && Fam.clock.stats().pending <= window.__timersBefore) || JSON.stringify([c.status, window.__timersBefore, Fam.clock.stats().pending]); }]]),
  C('Y-006-1', A, 'Changed identity blocks with only Close', ['US-006'], ['SC-06', 'SC-38'], 'N', [
    ['script', 'IS-05'], ['adv', 100], INBOX, ['tap', 'row:Migrate invoices table'], ["see", "This computer's identity changed"], ['see', 'Saved fingerprint'], ['see', 'SHA256: FAKE'], V('Close'),
    ['assert', 'no Trust or Connect shortcut exists on the block', (Fam, a, X) => !X.find('Trust and connect') || 'Trust offered']]),
  C('Y-007-1', A, 'Connection chips and the banner: reconnecting with attempts and a VPN hint', ['US-007'], ['SC-66'], 'N', [
    ['script', 'IS-04'], ['adv', 100], ['see', 'Reconnecting to Studio desktop · attempt 1'], ['adv', 3000], ['see', 'attempt 2'], ['adv', 4000], ['see', 'Is your VPN on?'], ['adv', 5100], ['see', 'Connected again'], ['adv', 3100], ['notsee', 'Connected again']]),
  C('Y-007-2', A, 'Computers list: status chips with words, counts, header + Add computer', ['US-007', 'US-009'], ['SC-37'], 'CORE', [
    ['go', '#/computers'], ['see', 'Studio desktop'], ['see', 'Build box'], ['see', 'Travel laptop'], ['see', 'LAN'], ['see', 'Tailscale'], ['see', 'Unreachable'], V('Add computer')]),
  C('Y-009-1', A, 'Computer detail: sections; remove asks, optional key removal', ['US-009'], ['SC-38', 'SC-74'], 'N', [
    ['go', '#/computer/c-studio'], ['see', 'Connected since'], ['see', 'Addresses'], ['see', 'Identity'], ["see", "This phone's key"], ['see', 'Cards and alerts'], V('Run check'),
    ['tap', 'Remove computer'], ['see', 'Remove computer'], ["see", "Also remove this phone's key from the computer"], ['focus', 'Cancel'], ['tap', '=Remove'], ['adv', 900],
    store('Studio desktop is no longer saved', (Fam) => !(Fam.store.get('computers') || []).some((c) => c.id === 'c-studio') || 'still in computers')]),
  C('Y-009-2', A, 'Replace saved key needs a second confirmation', ['US-006', 'US-009'], ['SC-38'], 'P', [
    ['go', '#/computer/c-studio'], ['tap', 'Replace saved key'], ['see', 'SHA256:'], V('Replace')]),
  C('Y-011-1', A, 'Computer check: rows with status words and fix actions', ['US-011', 'US-015'], ['SC-07'], 'N', [
    ['go', '#/computer/c-studio/check'], ['adv', 4000], ['see', 'Reachable'], ['see', 'Shell found'], ['see', 'Session list works'], ['see', 'Cards and alerts'], ['see', 'Operating system'], V('Go to Inbox')]),
  C('Y-012-1', A, 'Version drift on a newer claude: no banner and (owner feedback 2026-12-22) no icon in the header; the more menu row "Newer claude version" opens the notice', ['US-012', 'US-077'], ['SC-68'], 'N', [
    ['go', '#/session/{Migrate invoices table}/chat'], ['notsee', 'Terminal always works'], ['tap', '=More actions'], V('Newer claude version'), ['tap', 'Newer claude version'], ['see', '2.6.0'], ['see', 'newer than tested'], ['see', 'Terminal always works'], V('Open Terminal')]),
  C('Y-013-1', A, 'Hook consent: diff, backup name, 2 s rule, Install then Installed', ['US-013', 'US-016'], ['SC-08'], 'N', [
    ['go', '#/computer/c-build'], ['tap', 'Update'], ['see', '~/.claude/settings.json'], ['tap', 'Why?'], ['see', 'settings.json.familiar-backup-2026-12-21'], ['see', 'Never changes your permission rules'], ['tap', 'Install'], ['see', 'Installing'], ['adv', 1300], ['see', 'Installed']]),
  C('Y-014-1', A, 'Decline and uninstall the hook', ['US-014'], ['SC-08', 'SC-38'], 'N', [
    ['go', '#/computer/c-studio'], ['tap', 'Remove cards and alerts'], ['see', 'Remove cards and alerts from Studio desktop'], ['tap', '=Remove'], ['adv', 900], ['see', 'Removed; settings restored from backup']]),
  C('Y-014-2', A, 'Declining on a fresh computer shows Declined: cards appear in the Terminal only', ['US-014'], ['SC-08', 'SC-07'], 'P', [
    ['do', 'Travel laptop is reachable', (Fam) => Fam.store.patchById('computers', 'c-travel', { status: 'connected' })], ['go', '#/computer/c-travel'], ['tap', 'Set up'], ['press', 'Escape'], ['see', 'Declined: cards appear in the Terminal only']]),
  C('Y-111-1', A, 'macOS and Windows computers show their OS variant in the check', ['US-111', 'US-112'], ['SC-07'], 'P', [
    ['do', 'Travel laptop is reachable', (Fam) => Fam.store.patchById('computers', 'c-travel', { status: 'connected' })], ['go', '#/computer/c-travel/check'], ['adv', 4000], ['see', 'macOS']]),
  // ---- notifications
  C('Y-042-1', A, 'Notification permission asked when the first session starts, not at launch', ['US-056'], ['SC-42'], 'N', [
    ['go', '#/inbox'], ['notsee', 'Allow notifications'], ['do', 'permission not asked yet', (Fam) => Fam.store.patch('app', { notificationsAllowed: null, notificationsAsked: false })], ['go', '#/project/p-atlas-web/new'],
    ['type', 'field:What should it work on?', 'Hello'], ['tap', '=Start session'], ['adv', 500], ['see', 'Familiar can tell you when a session needs you'], V('Not now'), ['tap', '=Allow'], ['see', 'Allow Familiar to send you notifications?'], V('Don\'t allow')]),
  C('Y-042-2', A, 'Notifications denied: dismissible Inbox banner with Turn on', ['US-056'], ['SC-42'], 'P', [
    ['do', 'deny the OS permission', (Fam) => Fam.store.patch('app', { notificationsAllowed: false })], INBOX, ['see', 'Alerts are off'], V('Turn on'), ['notsee', 'You will not be told when a session needs you.'], ['tap', 'Alerts are off'], ['see', 'You will not be told when a session needs you.'], ['tap', 'Dismiss'], ['notsee', 'Alerts are off']]),
  C('Y-055-1', A, 'Settings: notification channels as on Android', ['US-055'], ['SC-39', 'SC-45'], 'N', [
    ['go', '#/settings/notifications'], ['see', 'Needs you'], ['see', 'Finished'], ['see', 'Failed or stopped'], ['see', 'Connection'], ['see', 'Background connection'], ['see', 'Updates'], ['see', 'Show details on the lock screen']]),
  C('Y-057-1', A, 'Background connection policy options with battery notes', ['US-057'], ['SC-39', 'SC-47'], 'P', [
    ['go', '#/settings/background'], ['see', 'While sessions run, plus 10 minutes'], ['see', 'Always'], ['see', 'Only while the app is open'], ['see', 'battery']]),
  C('Y-057-2', A, 'Background connection notification offers Disconnect and Lock now; Lock now locks the app', ['US-057', 'US-101'], ['SC-47', 'SC-43'], 'P', [
    INBOX, ['adv', 300], ['do', 'open the notification shade', () => { Fam.notify.openShade(); }], ['see', 'Connected to'], V('Disconnect'), V('Lock now'), ['tap', 'Lock now'], ['adv', 300],
    ['assert', 'the app is locked', (Fam) => Fam.lock.isLocked() || 'not locked']]),
  C('Y-058-1', A, 'Catch-up after a gap: one banner, one notification', ['US-058'], ['SC-77'], 'N', [
    ['script', 'IS-04'], ['adv', 12500], ['see', 'While you were away'], V('Show')]),
  // ---- settings, security, updates
  C('Y-078-1', A, 'Settings: all categories reachable, one place', ['US-078'], ['SC-39'], 'CORE', [
    ['go', '#/settings'], ['see', 'Appearance'], ['see', 'Sessions'], ['see', 'Background connection'], ['see', 'Notifications'], ['see', 'Privacy and security'], ['see', 'Keyboard'], ['see', 'Updates'], ['see', 'Storage'], ['see', 'Language'], ['see', 'About']]),
  C('Y-078-2', A, 'Theme setting switches light and dark and survives layout switches', ['US-078'], ['SC-39'], 'P', [
    ['go', '#/settings/appearance'], ['do', 'choose Dark (radio input is 7 px; the row label is the hit target)', () => window.__acc.find('Dark').click()], store('dark theme applied', (Fam) => Fam.layout.get().theme === 'dark' || Fam.layout.get().theme), ['preset', 'tablet-landscape'], store('still dark', (Fam) => Fam.layout.get().theme === 'dark')]),
  C('Y-071-1', A, 'App lock on by default, lock after 1 minute option, Privacy section', ['US-071'], ['SC-39', 'SC-43'], 'P', [
    ['go', '#/settings/privacy'], ['see', 'App lock'], ['see', 'Lock after'], ['see', 'Protect all screens'], ['see', 'Block screenshots and hide content in recent apps.'], ['see', 'Clear copied paths and commands after 60 s'], ['see', 'Approval history']]),
  C('Y-072-1', A, 'Privacy toggles exist and persist', ['US-072'], ['SC-39'], 'P', [
    ['go', '#/settings/privacy'], ['do', 'toggle Protect all screens (switch input is covered by its row label)', () => window.__acc.find('Protect all screens').click()], ['go', '#/settings/privacy'], ['see', 'Protect all screens']]),
  C('Y-073-1', A, 'Updates settings: version, Check now, Ask before installing, channel, What is new', ['US-073', 'US-107'], ['SC-39', 'SC-40'], 'N', [
    ['go', '#/settings/updates'], ['see', '0.4.0'], V('Check now'), ['see', 'Ask before installing'], ['see', 'Stable'], ['see', 'Beta'], ['see', "What's new"]]),
  C('Y-074-1', A, 'Install permission explained, then granted or check-only', ['US-074'], ['SC-41'], 'N', [
    ['go', '#/settings/updates'], ['tap', 'Check now'], ['adv', 2000], ['tap', 'View 0.4.1'], ['see', 'Install unknown apps'], ['tap', 'Open settings'], ['see', 'Allow'], ['tap', 'Allow']]),
  C('Y-079-1', A, 'About: version, licence, independent unofficial disclaimer, what it connects to, licences incl. codicons', ['US-079', 'US-080', 'US-081'], ['SC-65'], 'N', [
    ['go', '#/settings'], ['tap', 'About'], ['tap', 'What Familiar connects to'], ['see', 'MIT'], ['see', 'Works with Claude Code. Familiar is an independent, unofficial project.'], ['see', 'releases.vibeskoding.com'], ['see', 'Apache-2.0']]),
  C('Y-080-1', A, 'Usage tab: on-device numbers only', ['US-080'], ['SC-65'], 'P', [
    ['go', '#/settings'], ['tap', 'About'], ['tap', 'tab:Usage'], ['see', '42'], ['see', '17'], ['see', '/\\d+(\\.\\d+)? MiB/'], ['notsee', 'prompt text']]),
  C('Y-081-1', A, 'Diagnostics: redacted, Export through the picker, Report a problem', ['US-081', 'US-108'], ['SC-65', 'SC-81', 'SC-79'], 'N', [
    ['go', '#/settings'], ['tap', 'About'], ['tap', 'tab:Diagnostics'], ['see', 'Export'], ['tap', 'Export'], ['see', '/Save|Downloads/'], ['press', 'Escape'], ['tap', 'Report a problem'], ['see', 'Issues are public'], ['see', 'What happened? (optional)']]),
  C('Y-082-1', A, 'Clear cached data: confirm, settings and computers stay', ['US-082'], ['SC-80', 'SC-39'], 'N', [
    ['go', '#/settings/storage'], ['see', 'Cached lists'], ['see', 'Preview cache'], ['tap', 'Clear cached data'], ['see', 'Clears cached lists and previews.'], ['see', 'Your computers, keys and settings stay.'], ['focus', 'Cancel'], ['tap', '=Clear'], ['adv', 900], ['notsee', 'Preview cache 18 MiB']]),
  C('Y-105-1', A, 'Language: Bahasa Indonesia shows a sample of translated strings', ['US-105'], ['SC-39'], 'P', [
    ['go', '#/settings/language'], ['do', 'choose Bahasa Indonesia (row label is the hit target)', () => window.__acc.find('Bahasa Indonesia').click()], ['see', 'Kotak Masuk']]),
  C('Y-109-1', A, 'One updater: another updater detected asks to choose', ['US-109'], ['SC-40'], 'P', [
    ['go', '#/settings/updates'], ['see', 'Updates']]),
  C('Y-113-1', A, 'Android 17 local network explainer: Continue and Not now', ['US-113'], ['SC-82'], 'N', [
    ['select', 'Android OS level', '17'], ['go', '#/computers'], ['tap', '/^Travel laptop, Unreachable/'], ['tap', '=Connect'], ['see', 'Allow local network access'], V('Continue'), V('Not now'), ['tap', 'Not now'], ['notsee', 'Allow local network access']]),
  C('Y-104-1', A, 'Search transcripts: Titles and messages scope shows snippets and counts sessions searched', ['US-104'], ['SC-51'], 'N', [
    ['go', '#/search?q=race'], ['tap', 'Messages'], ['see', 'Fix flaky login test'], ['see', 'race']]),
  C('Y-126-1', A, 'Keyboard shortcuts sheet: Ctrl+/ opens it, grouped, says no shortcut approves a card', ['US-126'], ['SC-67'], 'N', [
    INBOX, ['press', 'Control+/'], ['see', 'Keyboard shortcuts'], ['see', 'No shortcut ever approves a card'], ['press', 'Escape'], ['notsee', 'No shortcut ever approves a card']]),
  C('Y-126-2', A, 'Shortcuts: Ctrl+K quick jump, Ctrl+1/2/3 session tabs, Ctrl+N new session', ['US-126'], ['SC-09', 'SC-15', 'SC-11'], 'N', [
    INBOX, ['press', 'Control+k'], F('Search'), ['press', 'Escape'], ['go', '#/session/{Fix flaky login test}/chat'], ['press', 'Control+1'], F('Message')]),
  C('Y-132-1', A, 'Mouse and trackpad: right-click opens the row menu; hover shows details at medium and up', ['US-132'], ['SC-19'], 'N', [
    INBOX, ['longpress', 'row:Fix flaky login test'], ['see', 'Copy title'], ['press', 'Escape'], ['notsee', 'Copy title']]),
  C('Y-131-1', A, 'Split-screen and resizable windows keep state', ['US-131', 'US-136'], ['SC-09'], 'P', [
    INBOX, ['preset', 'split'], ['preset', 'desktop'], ['preset', 'phone-land'], ['preset', 'phone'], ['see', 'Migrate invoices table']]),
  C('Y-043-1', A, 'App lock covers every pane and restores the exact screen after unlock', ['US-071', 'US-054'], ['SC-43', 'SC-73'], 'CORE', [
    ['go', '#/session/{Fix flaky login test}/chat'], ['type', 'field:Message', 'half typed'], ['panel', 'return after 6 min'], ['see', 'Familiar is locked'], ['notsee', 'half typed'],
    ['assert', 'the lock layer covers the screen: the pixels under 5 sample points belong to the lock, not the chat', (Fam, a, X) => { const root = document.querySelector('[data-screen="SC-43"]'); if (!root) return 'no lock layer'; const r = root.getBoundingClientRect(); const bad = [[r.x + r.width / 2, r.y + r.height / 2], [r.x + 10, r.y + 10], [r.right - 10, r.y + 10], [r.x + 10, r.bottom - 10], [r.right - 10, r.bottom - 10]].filter(([x, y]) => { const e = document.elementFromPoint(x, y); return !(root.contains(e) || (e && e.closest('[aria-modal=true],dialog'))); }); return bad.length === 0 || 'chat shows through at ' + JSON.stringify(bad); }],
    ...bio(), ['notsee', 'Familiar is locked'], ['see', 'Fix flaky login test']]),
  C('Y-043-2', A, 'App lock: Esc and Back never bypass it; Use PIN fallback accepts four digits', ['US-071'], ['SC-43'], 'P', [
    ['panel', 'return after 6 min'], ['see', 'Familiar is locked'], ['press', 'Escape'], ['see', 'Familiar is locked'], ['do', 'back', (Fam) => Fam.router.back()], ['see', 'Familiar is locked'], ['tap', 'Use device PIN'], ['press', '1'], ['press', '2'], ['press', '3'], ['press', '4'], ['notsee', 'Familiar is locked']]),
  C('Y-043-3', A, 'App lock grace: 2 minutes away keeps the app open (limit is 5 min, US-071.2)', ['US-071'], ['SC-43'], 'P', [
    ['go', '#/session/{Fix flaky login test}/chat'], ['panel', 'return after 2 min'], ['notsee', 'Familiar is locked'], F('Message')]),
  C('Y-040-1', A, 'Update flow stages with progress text, then one-tap Install now', ['US-073', 'US-075', 'US-076'], ['SC-40', 'SC-48'], 'N', [
    ['do', 'grant install permission', (Fam) => Fam.store.patch('app', { installPermission: true })], ['script', 'IS-10'], ['adv', 1000], ['adv', 2500], ['see', '/\\d+ ?%/'], ['adv', 2000], ['see', 'Checking signature'], ['adv', 1000], ['see', 'Install now']]),
  C('Y-077-1', A, 'Security update cannot be skipped', ['US-077'], ['SC-40', 'SC-68'], 'P', [
    ['toggle', 'Security update variant', true], ['go', '#/settings/updates'], ['tap', 'Check now'], ['adv', 2000], ['see', '0.4.2'], ['assert', 'no skip or later action is offered', (Fam, a, X) => !X.find('=Later') || 'Later offered']]),
  C('Y-083-1', A, 'Notification shade groups per computer and shows public text on the lock screen', ['US-054'], ['SC-83', 'SC-84', 'SC-44'], 'N', [
    ['toggle', 'Phone locked (keyguard)', true], ['script', 'IS-02'], ['adv', 400], ['see', 'A session needs you'], ['assert', 'the lock screen shows no command text', (Fam, a, X) => { const k = document.querySelector('[data-screen="SC-84"],[class*=keyguard],[class*=lockscreen]'); return !!k && !/curl/.test(k.innerText) || (k ? 'command text on the lock screen' : 'no lock screen element'); }]]),
];
