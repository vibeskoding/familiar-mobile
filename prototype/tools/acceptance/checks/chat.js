'use strict';
const { C, INBOX, F, V } = require('../c.js');
const A = 'chat';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const bio = (tap) => [['see', "/Confirm it.s you/"], ['tap', tap || 'Fingerprint sensor'], ['adv', 700], ['adv', 500]];
const OK = () => bio();
// Compact app bar: ⋮ is "More"; the session's actions, End session… among them, are items of it.
const more = ['tap', 'More'];
const sessionActions = [['tap', 'More']];
// The transcript renders the newest 80 items; reveal older ones until a text is in the DOM (self-contained: runs in the page).
const EARLIER = (text) => ['do', 'load earlier items until "' + text + '" is rendered', (Fam, a, X) => { for (let i = 0; i < 40 && !X.sees(a); i += 1) { const b = X.find('earlier items'); if (!b) break; b.click(); } }, text];
// The composer is a text area; its text is value or innerText.
const COMPOSER_HAS = (title, re) => ['assert', title, (Fam, a, X) => { const e = X.find('field:Message'); const v = e ? (e.value || e.innerText || '') : ''; return new RegExp(a).test(v) || JSON.stringify(v); }, re];
// Open the user-message menu on the first user bubble (chat-11: Copy, Edit and resend, Fork from here, Rewind to here).
const PICK = (label) => ['do', 'choose "' + label + '" in the mode list', (Fam, a, X) => { const e = X.find(a); if (e) e.click(); }, label];
const msgMenu = (item) => [['tap', 'Message actions'], ['tap', item]];
const stateOf = (title, want, opts) => ['assert', title + ' state is ' + want, (Fam, a, X) => { const s = X.sess(a.t); return (s && s.state === a.w) || 'state=' + (s && s.state); }, { t: title, w: want }].concat(opts ? [opts] : []);

module.exports = [
  C('C-020-1', A, 'Open a session: transcript visible, no attach side effect', ['US-020'], ['SC-15'], 'CORE', [
    INBOX, ['tap', 'row:Fix flaky login test'], ['see', 'The login test fails 1 in 5 runs'], ['notsee', 'Attached from this phone'], F('Message')]),
  C('C-020-2', A, 'Long transcript: scrolled up shows Jump to latest', ['US-020'], ['SC-15'], 'P', [
    chat('Long investigation'), ['do', 'scroll the transcript to its top', (Fam, a, X) => { const s = X.scroller(); if (s) s.scrollTop = 0; }], V('Jump to latest'), ['tap', 'Jump to latest'], ['assert', 'Jump to latest is hidden again at the bottom', (Fam, a, X) => !X.find('Jump to latest') || 'still shown']]),
  C('C-021-1', A, 'Assistant text is safe: raw HTML as text, remote images as text, real link target, IDN punycode', ['US-021'], ['SC-15'], 'P', [
    chat('Long investigation'), EARLIER('<script>alert(1)</script>'), ['scrollto', '<script>alert(1)</script>'], ['see', '<script>alert(1)</script>'],
    ['assert', 'no script element or remote image is in the frame', (Fam) => { const app = document.getElementById('fam-app'); return !app.querySelector('script') && !Array.from(app.querySelectorAll('img')).some((i) => /^https?:/.test(i.getAttribute('src') || '')) || 'script or remote img found'; }],
    ['scrollto', 'xn--exmple-4nf.test']]),
  C('C-022-1', A, 'S1/S5: a finished tool group is one plain-language header with a diff stat; tapping expands one row per call (tool, target, result size)', ['US-022'], ['SC-15'], 'N', [
    chat('Add rate limiter'), ['see', '/Read 2 files, edited a file, ran 2 commands, searched once/'], ['tap', '/^Read 2 files, edited a file/'],
    ['see', 'src/middleware/rate-limit.ts'], ['see', 'npx vitest run src/middleware'],
    ['assert', 'the group lists 6 call rows', (Fam, a, X) => { const n = document.querySelectorAll('#fam-app .fam-tx-tlist > li').length; return n === 6 || 'rows=' + n; }],
    ['tap', 'Collapse'], ['assert', 'the rows are hidden again', (Fam, a, X) => Array.from(document.querySelectorAll('#fam-app .fam-tx-tlist > li')).every((e) => !X.isVisible(e)) || 'rows still visible']]),
  C('C-022-2', A, 'Diff block: word highlight, wrap toggle, file name opens the file', ['US-022', 'US-026'], ['SC-15', 'SC-31'], 'N', [
    chat('Update README badges'), ['scrollto', 'README.md'], ['see', 'v0.4.0'], ['tap', 'Wrap'], ['tap', 'button:Open README.md'], ['assert', 'README.md opened in the viewer with the Preview | Source modes (R1; below 400 dp it is one icon toggle named Show Source or Show Preview)', (Fam, a, X) => (!!X.find('Preview') && !!X.find('Source')) || !!X.find('/^Show (Source|Preview)$/') || X.text().slice(0, 120)]]),
  C('C-023-1', A, 'S6/W2: working line = three brand dots, a verb from the S6 list, then elapsed, phase and tokens; ticks; no stub rule', ['US-023'], ['SC-15'], 'N', [
    chat('Fix flaky login test'),
    ['assert', 'the working line has 3 dots, one S6 verb, an elapsed time and the activity, with single spaces around the middle dots', (Fam, a, X) => {
      const w = document.querySelector('#fam-app .fam-tx-working'); if (!w || !X.isVisible(w)) return 'no working line';
      const t = Array.from(w.querySelector('.fam-tx-wtext').children).map((e) => X.norm(e.textContent)).join(' ');
      const verbs = ['Prowling', 'Pawing through', 'Sniffing around', 'Kneading', 'Pouncing', 'Purring', 'Stalking the bug', 'Batting at it', 'Chasing the cursor', 'Whisker-twitching', 'Tail-flicking', 'Stretching', 'Circling', 'Tiptoeing', 'Perching', 'Eyeing it', 'Nudging', 'Pacing', 'Untangling yarn', 'Sharpening claws', 'Compacting conversation'];
      const dots = w.querySelectorAll('.fam-tx-wdots i').length;
      const verb = verbs.some((v) => t.indexOf(v + '…') === 0);
      const time = /· (\d+h \d+m|\d+m( \d+s)?|\d+s)( |$)/.test(t);
      return (dots === 3 && verb && time && !/\s{2,}/.test(t) && !/Working/.test(t)) || 'dots=' + dots + ' text=' + JSON.stringify(t);
    }],
    ['assert', 'no cat glyph and no stub rule inside the line', (Fam, a, X) => { const w = document.querySelector('#fam-app .fam-tx-working'); return (!!w && !w.querySelector('svg,[class*=rule]') && !/Working on it/.test(w.textContent)) || 'extra glyph, rule or old wording'; }],
    ['do', 'remember', (Fam, a, X) => { const w = document.querySelector('#fam-app .fam-tx-working'); window.__w = w ? w.textContent : ''; }], ['adv', 2000],
    ['assert', 'the elapsed time changed', (Fam, a, X) => { const w = document.querySelector('#fam-app .fam-tx-working'); return (!!w && w.textContent !== window.__w) || 'unchanged: ' + (w && w.textContent); }],
    ['see', '/vitest/']]),
  C('C-024-1', A, 'Compaction divider, subagent chip, unknown item, large item', ['US-024', 'US-020'], ['SC-15'], 'P', [
    chat('Long investigation'), EARLIER('Large item (1.2 MiB)'), ['scrollto', 'Large item (1.2 MiB)'], EARLIER('Ran an agent'), ['notsee', 'Unsupported item'], ['notsee', 'telemetry_note'], ['scrollto', 'Ran an agent'], ['tap', 'Ran an agent'], ['assert', 'the subagent row shows its name and 7 steps or tools', (Fam, a, X) => (/Subagent/.test(X.text()) && /7 (steps|tools)/.test(X.text())) || 'no Subagent / 7 tools row'], EARLIER('Compacted \u00b7'), ['scrollto', 'Compacted \u00b7']]),
  C('C-027-1', A, 'Send: Sending then Sent; on-screen Enter is a newline', ['US-027'], ['SC-15'], 'CORE', [
    chat('Sketch onboarding copy'), ['type', 'field:Message', 'Draft the empty state'], ['tap', 'Send'], ['see', 'Sending'], ['adv', 500], ['see', 'Sent'], ['see', 'Draft the empty state']]),
  C('C-027-2', A, 'Hardware Enter sends, Shift+Enter is a newline', ['US-027', 'US-126'], ['SC-15'], 'P', [
    ['toggle', 'Hardware keyboard attached', true], chat('Sketch onboarding copy'), ['tap', 'field:Message'], ['press', 'a'], ['press', 'Shift+Enter'], ['press', 'b'],
    ['assert', 'Shift+Enter inserted a newline', (Fam, a, X) => { const e = X.find('field:Message'); return /a\nb/.test(e.value || e.innerText) || JSON.stringify(e.value); }], ['press', 'Enter'], ['see', 'Sending']]),
  C('C-027-8', A, 'DEC-64: "Enter sends" off in Settings reaches the composer: hardware Enter is a newline and Ctrl+Enter sends', ['US-027', 'US-126'], ['SC-39', 'SC-15'], 'P', [
    ['toggle', 'Hardware keyboard attached', true], ['go', '#/settings/keyboard'],
    ['do', 'switch "Enter sends the message" off', () => { Array.from(document.querySelectorAll('label')).find((l) => /Enter sends the message/.test(l.textContent)).querySelector('input').click(); }],
    ['assert', 'the setting is off', (Fam) => Fam.lib.system.settings.get('app.enterSends') === false || 'still on'],
    chat('Sketch onboarding copy'), ['tap', 'field:Message'], ['press', 'a'], ['press', 'Enter'], ['press', 'b'], ['notsee', 'Sending'],
    ['assert', 'Enter inserted a newline', (Fam, a, X) => { const e = X.find('field:Message'); return /a\nb/.test(e.value) || JSON.stringify(e.value); }], ['press', 'Control+Enter'], ['see', 'Sending']]),
  C('C-027-3', A, 'DEC-150: no message size limit; 102,401 bytes is sent: no counter, no "Message too long", Send enabled (TN: the old refusal is gone)', ['US-027'], ['SC-15'], 'P', [
    chat('Sketch onboarding copy'), ['type', 'field:Message', 'x'.repeat(102401)], ['notsee', 'Message too long'], ['notsee', '/of 102,400 bytes/'],
    ['assert', 'Send is enabled above the old 102,400-byte cap (TP)', (Fam, a, X) => { const e = X.find('=Send'); return !!e && !e.disabled && e.getAttribute('aria-disabled') !== 'true' || 'disabled'; }],
    ['tap', 'Send'], ['see', 'Sending'], ['adv', 1000], ['see', 'Sent'],
    ['assert', 'the whole 102,401-byte message is in the transcript (nothing cut)', () => { const b = Array.from(document.querySelectorAll('.fam-tx-bubble')).pop(); const t = b ? Array.from(b.childNodes).filter((n) => n.nodeType === 3).map((n) => n.textContent).join('') : ''; return t.length === 102401 || 'length ' + t.length; }]]),
  C('C-027-4', A, 'DEC-150, US-027.4: a 1 MiB message is sent in chunks with progress and Cancel; Cancel keeps the text (Not sent, Retry); Retry sends it whole', ['US-027'], ['SC-15'], 'P', [
    chat('Sketch onboarding copy'), ['do', 'fill the composer with 1 MiB', (Fam, a) => { const f = document.querySelector('textarea.chat02-field'); f.value = a.text; f.dispatchEvent(new InputEvent('input', { inputType: 'insertText', data: 'x', bubbles: true })); }, { text: 'y'.repeat(1048576) }], ['notsee', 'Message too long'], ['tap', 'Send'],
    ['adv', 300], ['see', '/Sending \\d+ %/'], V('Cancel'),
    ['tap', 'Cancel'], ['see', 'Not sent'], V('Retry'), ['assert', 'no Cancel button is left', (Fam, a, X) => !Array.from(document.querySelectorAll('.fam-tx-meta button')).some((b) => /^Cancel$/.test(b.innerText.trim())) || 'Cancel still shown'],
    ['tap', 'Retry'], ['adv', 400], ['see', '/Sending \\d+ %/'], ['adv', 2000], ['see', 'Sent'], ['notsee', 'Not sent'],
    ['assert', 'the whole 1 MiB message was delivered byte-identical (TP) and no Cancel is left', () => { const b = Array.from(document.querySelectorAll('.fam-tx-bubble')).pop(); const t = b ? Array.from(b.childNodes).filter((n) => n.nodeType === 3).map((n) => n.textContent).join('') : ''; return (t === 'y'.repeat(1048576) && !document.querySelector('.fam-tx-meta button')) || 'length ' + t.length; }]]),
  C('C-027-5', A, 'DEC-150: an unknown slash command is sent as typed (TP); a known one is not changed; nothing is blocked client-side (TN)', ['US-027', 'US-032'], ['SC-15'], 'P', [
    chat('Sketch onboarding copy'), ['type', 'field:Message', '/frobnicate --now'], ['assert', 'Send is enabled for an unknown command', (Fam, a, X) => { const e = X.find('=Send'); return !!e && !e.disabled || 'disabled'; }],
    ['tap', 'Send'], ['see', 'Sending'], ['see', '/frobnicate --now'], ['notsee', 'Unknown command'], ['adv', 500], ['see', 'Sent']]),
  C('C-027-6', A, 'DEC-150, US-175: /exit and /quit in the composer detach: system row, nothing sent or queued (TP); "/exit now" and "say /exit" are sent as typed (TN)', ['US-175', 'US-027'], ['SC-15'], 'P', [
    chat('Sketch onboarding copy'), ['type', 'field:Message', '/exit'], ['tap', 'Send'], ['see', 'Detached. The session keeps running.'], ['notsee', 'Sending'],
    ['assert', 'the composer is empty and no user bubble /exit exists', (Fam, a, X) => { const e = X.find('field:Message'); const b = Array.from(document.querySelectorAll('.fam-tx-bubble')).some((x) => /^\s*You: \/exit\s*$/.test(x.innerText)); return (!(e.value || '') && !b) || 'value ' + e.value + ' bubble ' + b; }],
    ['type', 'field:Message', '/quit'], ['tap', 'Send'], ['assert', 'a second row for /quit', () => Array.from(document.querySelectorAll('.fam-tx-system')).filter((e) => e.innerText.includes('Detached. The session keeps running.')).length === 2 || 'rows ' + Array.from(document.querySelectorAll('.fam-tx-system')).filter((e) => e.innerText.includes('Detached. The session keeps running.')).length],
    ['type', 'field:Message', '/exit now'], ['tap', 'Send'], ['see', 'Sending'], ['see', '/exit now']]),
  C('C-027-7', A, 'DEC-150: /exit detaches also while the agent works: nothing is queued', ['US-175', 'US-027'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), ['type', 'field:Message', '/exit'], ['tap', '=Send'], ['see', 'Detached. The session keeps running.'], ['notsee', 'Queued']]),
  C('C-041-3', A, 'DEC-150, US-175: Terminal: an unknown slash command is sent as typed and answered by the program (TP), never "Unknown command" (TN)', ['US-041', 'US-175'], ['SC-16'], 'N', [
    ['go', '#/session/{Fix flaky login test}/terminal'], ['adv', 1500], ['see', 'esc to interrupt'], ['do', 'focus the terminal input', () => { const e = document.querySelector('textarea[aria-label="Terminal input"]'); if (e) e.focus(); }],
    ['press', '/'], ['press', 'f'], ['press', 'o'], ['press', 'o'], ['press', 'Enter'], ['adv', 1500], ['notsee', 'Unknown command'], ['see', '/foo'], ['see', 'Noted.']]),
  C('C-041-4', A, 'DEC-150, US-175: Terminal: /exit and Ctrl+D on an empty prompt detach (row, nothing sent); Ctrl+D on a non-empty prompt does nothing', ['US-041', 'US-175'], ['SC-16'], 'N', [
    ['go', '#/session/{Fix flaky login test}/terminal'], ['adv', 1500], ['see', 'esc to interrupt'], ['do', 'focus the terminal input', () => { const e = document.querySelector('textarea[aria-label="Terminal input"]'); if (e) e.focus(); }],
    ['press', '/'], ['press', 'e'], ['press', 'x'], ['press', 'i'], ['press', 't'], ['press', 'Enter'], ['adv', 1500], ['see', 'Detached. The session keeps running.'], ['notsee', 'Noted.'],
    ['press', 'a'], ['press', 'Control+d'], ['assert', 'one row only: a non-empty prompt is not a detach', () => document.body.innerText.split('Detached. The session keeps running.').length === 2 || 'two rows'],
    ['press', 'Backspace'], ['press', 'Control+d'], ['assert', 'an empty prompt detaches again', () => document.body.innerText.split('Detached. The session keeps running.').length === 3 || 'rows ' + (document.body.innerText.split('Detached. The session keeps running.').length - 1)]]),
  C('C-041-5', A, 'DEC-150: Terminal paste has no cap: 100,000 characters and a 5,000-character line pass whole (TP); control characters are still removed (TN)', ['US-041'], ['SC-16'], 'N', [
    ['assert', 'sanitizePaste keeps every character', (Fam) => { const P = Fam.lib.chat.pty; const big = 'a'.repeat(100000); return (P.sanitizePaste(big).length === 100000 && P.sanitizePaste('l'.repeat(5000) + '\nx').length === 5002) || 'cut'; }],
    ['assert', 'control characters and ESC are still removed', (Fam) => { const P = Fam.lib.chat.pty; return P.sanitizePaste('a\x1b[201~b\x07c') === 'a[201~bc' || P.sanitizePaste('a\x1b[201~b\x07c'); }],
    ['assert', 'a bracketed paste of 100,000 characters reaches the program whole', (Fam) => { const P = Fam.lib.chat.pty; const got = []; P.createDecoder((t) => got.push(t))(P.encodePaste('b'.repeat(100000), true)); return (got.length === 1 && got[0].type === 'paste' && got[0].text.length === 100000) || JSON.stringify(got.map((g) => g.text && g.text.length)); }]]),
  C('C-028-1', A, 'Offline: composer stays on, message queues as Will send when connected', ['US-028'], ['SC-15', 'SC-66'], 'N', [
    ['script', 'IS-04'], ['adv', 500], chat('Sketch onboarding copy'), ['type', 'field:Message', 'Also draft the empty state copy'], ['tap', 'Send'], ['see', 'Will send when connected']]),
  C('C-029-1', A, 'While working Send becomes Stop this turn; interrupt shows You stopped this turn', ['US-029'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), V('Stop this turn'), ['tap', 'Stop this turn'], ['see', 'You stopped this turn']]),
  C('C-029-2', A, 'End session asks a confirm; Esc never interrupts', ['US-029'], ['SC-58', 'SC-15'], 'P', [
    chat('Fix flaky login test'), ...sessionActions, ['tap', 'End session'], ['see', 'Interrupt only stops the current turn'], ['focus', 'Cancel'], ['press', 'Escape'], ['notsee', 'Interrupt only stops the current turn'], stateOf('Fix flaky login test', 'working'), ['assert', 'the working line is still shown', () => !!document.querySelector('#fam-app .fam-tx-working') || 'no working line']]),
  C('C-126-2', A, 'Esc in the composer stops a running turn from 840 dp with a hardware keyboard, and never below 840 dp; no "Esc to stop" hint is drawn (US-126.2, H-15)', ['US-126'], ['SC-15'], 'N', [
    ['toggle', 'Hardware keyboard attached', true], chat('Fix flaky login test'), ['notsee', 'Esc to stop'], ['tap', 'field:Message'], ['press', 'Escape'], ['adv', 900],
    ['assert', 'the turn stopped', (Fam, a, X) => { const s = X.sess(a); return (s && s.state !== 'working') || 'state=' + (s && s.state); }, 'Fix flaky login test', { when: 'wide' }],
    stateOf('Fix flaky login test', 'working', { when: 'narrow' })]),
  C('C-030-1', A, 'New session: prompt, Start, Sending then Working within 5 s', ['US-030'], ['SC-14', 'SC-15'], 'N', [
    ['go', '#/project/p-atlas-web/new'], ['type', 'field:What should it work on?', 'List the failing tests'], ['tap', '=Start session'], ['see', 'List the failing tests'], ['see', 'Sending'], ['adv', 5000], ['see', 'Working']]),
  C('C-030-2', A, 'New session offline: Will start when connected', ['US-030'], ['SC-14'], 'P', [
    ['go', '#/project/p-atlas-web/new'], ['select', 'Force state', 'offline'], ['type', 'field:What should it work on?', 'Hello'], ['tap', '=Queue session'], ['see', 'Will start when connected']]),
  C('C-031-1', A, 'Mention with @: fuzzy list inserts @path', ['US-031'], ['SC-21'], 'N', [
    chat('Fix flaky login test'), ['type', 'field:Message', '@login', { append: true }], ['adv', 600], ['see', 'login.test.ts'], ['tap', 'login.test.ts'],
    ['assert', 'composer now holds @src/login.test.ts', (Fam, a, X) => { const e = X.find('field:Message'); return /@src\/login\.test\.ts /.test(e.value || e.innerText) || e.value; }]]),
  C('C-031-2', A, 'Mention: no match shows empty state', ['US-031'], ['SC-21'], 'P', [chat('Fix flaky login test'), ['type', 'field:Message', '@zzzzqq', { append: true }], ['adv', 600], ['see', 'No file matches']]),
  C('C-032-1', A, 'T1: typing / in the Command menu filter lists built-in commands and project skills; interactive ones are marked Terminal', ['US-032'], ['SC-22'], 'N', [
    chat('Fix flaky login test'), ['tap', 'Commands'], ['see', 'Attach file'], ['type', 'field:Search commands', '/'], ['see', '/compact'], ['see', '/model'], ['see', '/cost'], ['see', '/review'], ['see', '/cd'], ['see', '/lint-fix'], ['see', '/release-notes'],
    ['assert', 'the /cd row is marked Terminal (opens in the Terminal)', (Fam, a, X) => { const r = Array.from(document.querySelectorAll('[aria-modal=true] button')).find((b) => /^\/cd\b/.test(X.norm(b.innerText))); return (!!r && /Terminal/.test(r.innerText)) || 'cd row: ' + (r && X.norm(r.innerText)); }]]),
  C('C-033-1', A, 'Model picker (composer footer, or overflow when narrow): choose Sonnet 5.5', ['US-033'], ['SC-23'], 'N', [
    chat('Fix flaky login test'), ['do', 'open the model picker: the inline chip from 600 dp, else the composer overflow', (Fam, a, X) => { const chip = X.find('Model:') || X.find('/^(Opus|Sonnet|Haiku) 5\\.5 (Low|Medium|High|Extra high)$/'); if (chip) { chip.click(); return; } const m = X.find('More composer options'); if (m) m.click(); }],
    ['do', 'when the overflow is open, choose its Model row', (Fam, a, X) => { const row = X.find('Model:'); if (row && !X.find('Effort')) row.click(); }],
    ['see', 'Opus 5.5'], ['see', 'Sonnet 5.5'], ['see', 'Haiku 5.5'], V('Effort'),
    ['do', 'drag the Effort slider to its first and last step and read each value', (Fam, a, X) => { const r = X.find('Effort'); window.__e = []; [0, Number(r.max)].forEach((v) => { r.value = v; r.dispatchEvent(new Event('input', { bubbles: true })); r.dispatchEvent(new Event('change', { bubbles: true })); window.__e.push(r.getAttribute('aria-valuetext')); }); }],
    ['assert', 'the slider reads Low at the first step and Extra high at the last, each being applied', () => (window.__e[0] === 'Low, applying\u2026' && window.__e[1] === 'Extra high, applying\u2026') || JSON.stringify(window.__e)],
    ['tap', 'Sonnet 5.5'],
    ['do', 'reopen the overflow when the picker closed it', (Fam, a, X) => { if (!X.find('Model:')) { const m = X.find('More composer options'); if (m) m.click(); } }],
    ['assert', 'the model chip now names Sonnet 5.5', (Fam, a, X) => { const e = X.find('Model:') || X.find('/^(Opus|Sonnet|Haiku) 5\\.5 (Low|Medium|High|Extra high)$/'); return (!!e && /Sonnet 5\.5/.test(e.getAttribute('aria-label') + ' ' + e.innerText)) || (e ? e.innerText : 'no model control'); }]]),
  C('C-034-1', A, 'Permission card shows the full verbatim command, hints, agent text, Deny and Allow once', ['US-034'], ['SC-24'], 'CORE', [
    chat('Add rate limiter'), ['scrollto', 'Run: rm -rf ./build && npm run build'], ['see', 'rm -rf ./build && npm run build'], ['see', 'Written by the agent'], ['see', 'Clean the build folder and rebuild'], ['see', 'Deletes files'], V('Deny'), V('Allow once'),
    ['assert', 'focus is not on Allow once (never the default)', (Fam, a, X) => !/allow once/i.test(X.focusName()) || X.focusName()]]),
  C('C-035-1', A, 'Allow once needs the biometric every time, then the card answers', ['US-035'], ['SC-24', 'SC-73'], 'N', [
    chat('Add rate limiter'), ['scrollto', 'Allow once'], ['tap', 'Allow once'], ...OK(), ['tap', 'button:Approvals'], ['see', 'Allowed by you'], stateOf('Add rate limiter', 'working')]),
  C('C-035-2', A, 'Biometric Cancel leaves the card pending and sends nothing', ['US-035'], ['SC-73', 'SC-24'], 'P', [
    chat('Add rate limiter'), ['scrollto', 'Allow once'], ['tap', 'Allow once'], ['see', "/Confirm it.s you/"], ['tap', '=Cancel'], ['see', 'Allow once'], ['notsee', 'Allowed by you'], stateOf('Add rate limiter', 'waiting')]),
  C('C-035-3', A, 'Biometric failures: Not recognised, then Too many attempts, Use PIN works', ['US-035', 'US-071'], ['SC-73'], 'P', [
    chat('Add rate limiter'), ['scrollto', 'Allow once'], ['tap', 'Allow once'], ['hold', 'Fingerprint sensor'], ['see', 'Not recognised. Try again.'], ['hold', 'Fingerprint sensor'], ['hold', 'Fingerprint sensor'], ['see', 'Too many attempts. Use PIN.'], ['tap', 'Use PIN']]),
  C('C-035-4', A, 'Deny with optional reason', ['US-035'], ['SC-24'], 'N', [
    chat('Add rate limiter'), ['scrollto', 'Deny'], ['tap', 'button:More actions: Run'], ['tap', 'Deny with reason'], V('field:Tell it why'), ['type', 'field:Tell it why', 'Do not touch production'], ['tap', '=Deny'], ['adv', 800], ['tap', 'button:Approvals'], ['see', 'Denied by you'], ['see', 'Reason: Do not touch production']]),
  C('C-035-5', A, 'No keyboard shortcut approves: Enter on the page never answers', ['US-035', 'US-126'], ['SC-24'], 'P', [
    chat('Add rate limiter'), ['scrollto', 'Allow once'], ['press', 'Control+Enter'], ['press', 'Enter'], ['notsee', 'Allowed by you'], stateOf('Add rate limiter', 'waiting')]),
  C('C-036-1', A, 'Question card: choose an option, Submit with biometric', ['US-036'], ['SC-26', 'SC-73'], 'N', [
    chat('Migrate invoices table'), ['scrollto', 'Which strategy for the invoices migration?'], ['tap', 'Create a new table and backfill'], ['tap', '=Submit'], ...OK(), ['tap', 'button:Approvals'], ['see', 'Answered here']]),
  C('C-036-2', A, 'Question card: Other with text', ['US-036'], ['SC-26'], 'P', [
    chat('Migrate invoices table'), ['scrollto', 'Other'], ['tap', 'Other'], ['type', 'field:Your own answer', 'Dual write for a week'], ['tap', '=Submit'], ...OK(), ['tap', 'button:Approvals'], ['see', 'Answered here']]),
  C('C-037-1', A, 'Plan review: summary card, Open plan link, a general note sent as feedback after the fingerprint (US-037.3)', ['US-037'], ['SC-27'], 'N', [
    chat('Plan dark mode'), ['scrollto', 'Plan ready: 6 steps'], ['tap', 'Open plan'], ['see', 'Dark mode for the settings page'], ['type', 'field:General note', 'Skip the docs step'], ['tap', '=Send feedback'], ...OK(), ['see', 'Feedback sent']]),
  C('C-037-2', A, 'Plan review: approve with manual edits or with auto mode, both behind the biometric (DEC-176)', ['US-037'], ['SC-27', 'SC-73'], 'N', [
    chat('Plan dark mode'), ['scrollto', 'Plan ready: 6 steps'], ['tap', 'Open plan'], V('Approve, ask before edits'), V('Approve, use auto mode'), ['tap', 'Approve, ask before edits'], ...OK(), ['see', 'Answered here']]),
  C('C-038-1', A, 'Card lifecycle: expired, answered on computer', ['US-038'], ['SC-24'], 'P', [
    chat('Refactor parser'), ['tap', 'button:Approvals'], ['see', 'Timed out. Answer it in the Terminal.'], V('Open Terminal'), ['press', 'Escape'],
    chat('Update README badges'), ['tap', 'button:Approvals'], ['see', 'Answered on Studio desktop']]),
  C('C-038-2', A, 'Card lifecycle: failed to send shows Not sent and Retry', ['US-038'], ['SC-24'], 'P', [
    ['do', 'make the next card send fail (test hook ui.cardsFailNext)', (Fam) => { Fam.store.set('ui.cardsFailNext', true); }], chat('Add rate limiter'), ['scrollto', 'Allow once'], ['tap', 'Allow once'], ...OK(), ['see', 'Not sent'], V('Retry')]),
  C('C-039-1', A, 'Needs-terminal card sends the user to the Terminal', ['US-039'], ['SC-28', 'SC-16'], 'N', [
    chat('Seed staging data'), ['scrollto', 'This question can only be answered in the Terminal'], ['tap', 'Open Terminal'], ['assert', 'the Terminal route is open', () => /\/terminal/.test(location.hash) || location.hash]]),
  C('C-040-1', A, 'Approval history: 12 entries, 7 Allowed, 3 Denied, 2 Answered, local time with offset', ['US-040'], ['SC-61'], 'P', [
    ['go', '#/settings/privacy'], ['tap', 'Approval history'],
    ['assert', 'rows carry the decision in their accessible name: 7 Allowed, 3 Denied, 2 Answered (the glyph is icon-only)', (Fam, a, X) => { const r = Array.from(document.querySelectorAll('#fam-app [aria-label]')).map((e) => e.getAttribute('aria-label')); const n = (w) => r.filter((l) => l.startsWith(w + ', ')).length; return (n('Allowed') === 7 && n('Denied') === 3 && n('Answered') === 2) || 'allowed ' + n('Allowed') + ' denied ' + n('Denied') + ' answered ' + n('Answered'); }],
    ['do', 'expand each Denied row until the reason shows', (Fam, a, X) => { const rows = Array.from(document.querySelectorAll('#fam-app .fam-row__press')).filter((e) => (e.getAttribute('aria-label') || '').startsWith('Denied, ')); for (const r of rows) { if (/Do not touch production/.test(X.text())) break; r.click(); } }],
    ['see', 'Do not touch production'], ['see', '/\\+07:00/'],
    ['assert', '12 entries', (Fam, a, X) => { const n = (Fam.store.get('approvals') || []).length; return n === 12 || 'count ' + n; }]]),
  C('C-129-1', A, 'Mode button sits inside the composer box with the mode word; modes listed with one-line effects', ['US-129', 'US-102'], ['SC-15', 'SC-64'], 'CORE', [
    chat('Fix flaky login test'), V('Mode: Ask before edits'),
    ['assert', 'the mode button and the text field share one composer box (no separate chip row)', (Fam, a, X) => { const m = X.find('Mode:'); const f = X.find('field:Message'); if (!m || !f) return 'mode or field missing'; let e = f; while (e && !e.contains(m)) e = e.parentElement; return (!!e && e !== document.body && e.getBoundingClientRect().height < 320 && !!e.querySelector('button[aria-label*="Send"],button[aria-label*="Stop"]')) || 'mode button is outside the box that holds the field and Send'; }],
    ['tap', 'Mode: Ask before edits'], ['see', 'Ask before edits'], ['see', 'Edit automatically'], ['see', 'Plan'], ['see', 'Auto']]),
  C('C-129-2', A, 'Edit automatically takes one confirmation and no biometric (brief section 10)', ['US-102'], ['SC-64', 'SC-73'], 'N', [
    chat('Fix flaky login test'), ['tap', 'Mode: Ask before edits'], PICK('Edit automatically'), ['see', 'The agent will edit files without asking'], ['tap', '=Change'], ['notsee', "/Confirm it.s you/"], ['see', 'Edit automatically']]),
  C('C-129-3', A, 'Bypass: offered only where the session allows it (true positive and true negative)', ['US-102'], ['SC-64', 'SC-15'], 'N', [
    ['assert', 'seed has at least 2 sessions allowing bypassPermissions and one currently in it', (Fam) => { const s = Fam.store.get('sessions'); const a = s.filter((x) => (x.permissionModes || []).includes('bypassPermissions')); return (a.length >= 2 && a.some((x) => x.permissionMode === 'bypassPermissions')) || 'allowing: ' + a.length; }],
    ['do', 'open a session that allows bypass but is not in it', (Fam) => { const s = Fam.store.get('sessions').find((x) => (x.permissionModes || []).includes('bypassPermissions') && x.permissionMode !== 'bypassPermissions'); Fam.router.go('#/session/' + (s.id || s.sessionId) + '/chat'); }],
    ['tap', 'Mode:'], ['see', 'Bypass permissions'], ['see', 'Runs every tool without asking. No approval cards will appear.'], PICK('Bypass permissions'),
    ['see', 'Runs every tool without asking'], ['notsee', "/Confirm it.s you/"], ['tap', '=Change'], ['notsee', "/Confirm it.s you/"], ['see', 'Bypass'],
    ['assert', 'the mode button now reads Bypass in the warning colour', () => { const m = Array.from(document.querySelectorAll('#fam-app button')).find((b) => /^mode:.*bypass/i.test(b.getAttribute('aria-label') || '')); return !!m || 'mode button label is not Mode: Bypass...'; }]]),
  C('C-129-4', A, 'Bypass is never listed for a session that does not allow it, in the menu or in the Shift+Tab cycle', ['US-102'], ['SC-64'], 'P', [
    ['do', 'open a session without bypass', (Fam) => { const s = Fam.store.get('sessions').find((x) => !(x.permissionModes || []).includes('bypassPermissions')); Fam.router.go('#/session/' + (s.id || s.sessionId) + '/chat'); }],
    ['tap', 'Mode:'], ['notsee', 'Bypass permissions'], ['press', 'Escape'],
    ['toggle', 'Hardware keyboard attached', true], ['tap', 'field:Message'], ['press', 'Shift+Tab'], ['press', 'Shift+Tab'], ['press', 'Shift+Tab'], ['press', 'Shift+Tab'], ['press', 'Shift+Tab'], ['press', 'Shift+Tab'],
    ['notsee', 'Bypass permissions']]),
  C('C-135-1', A, 'Sticky Needs-you bar when the card is off-screen (below 840 dp only; the sidebar carries it above); Review focuses its first button', ['US-135'], ['SC-15', 'SC-24'], 'P', [
    ['preset', 'phone-land'], chat('Add rate limiter'), ['do', 'scroll the transcript to its top so the card is off-screen', (Fam, a, X) => { const s = X.scroller(); if (s) s.scrollTop = 0; }], ['see', 'Needs you:'], ['tap', 'Review'], ['assert', 'focus moved to a card button', (Fam, a, X) => /deny|allow/i.test(X.focusName()) || X.focusName()]]),
  C('C-041-1', A, 'Terminal tab: fake TUI, input echo, /help prints lines, extra keys row', ['US-041'], ['SC-16'], 'N', [
    ['go', '#/session/{Fix flaky login test}/terminal'], ['adv', 1500], ['see', 'esc to interrupt'], V('Tab'), V('Esc'), V('Ctrl'), ['press', '/'], ['press', 'h'], ['press', 'e'], ['press', 'l'], ['press', 'p'], ['press', 'Enter']]),
  C('C-041-2', A, 'Hardware keyboard hides the extra keys row', ['US-041', 'US-126'], ['SC-16'], 'P', [
    ['toggle', 'Hardware keyboard attached', true], ['go', '#/session/{Fix flaky login test}/terminal'], ['adv', 1500], ['assert', 'extra keys hidden', (Fam, a, X) => !X.find('=Ctrl') || 'Ctrl key still visible']]),
  C('C-042-1', A, 'Password prompt: input hidden and not saved', ['US-042'], ['SC-16'], 'P', [
    ['go', '#/session/{Fix flaky login test}/terminal'], ['adv', 1500], ['do', 'focus the terminal input (a visually hidden textarea named "Terminal input")', (Fam, a, X) => { const e = document.querySelector('textarea[aria-label="Terminal input"]'); if (e) e.focus(); }],
    ...Array.from('sudo apt install ripgrep').map((ch) => ['press', ch]), ['press', 'Enter'], ['see', '[sudo] password for dev:'], ['see', 'Password mode: input hidden, not saved'], ['press', 'x'], ['press', 'x'], ['press', 'x'], ['press', 'x'], ['notsee', 'xxxx']]),
  C('C-043-1', A, 'Trust a new folder in the Terminal, then return to chat', ['US-043', 'US-099'], ['SC-13', 'SC-16', 'SC-15'], 'N', [
    ['go', '#/project/p-kite/new'], ['type', 'field:What should it work on?', 'Review the flags'], ['tap', '=Start session'], ['see', 'The computer asks whether you trust'], ['tap', 'Open Terminal'], ['adv', 1500],
    ['see', 'Do you trust the files in this folder?'], ['press', '1'], ['press', 'Enter'], ['see', 'Folder trusted']]),
  C('C-049-1', A, 'Session open in VS Code is read-only; Continue here asks first, and offline shows the how-to sheet', ['US-049'], ['SC-18', 'SC-15'], 'CORE', [
    chat('Explore caching'), ['see', '/Read-only . open in Visual Studio Code on Studio desktop/'], ['assert', 'the composer slot is one read-only line: no text field and no Send', (Fam, a, X) => (!X.find('field:Message') && !X.find('=Send')) || 'composer still shown'],
    ['tap', 'Continue here'], ['see', 'The tab on Studio desktop closes.'], ['tap', 'Cancel'], ['see', '/Read-only . open in Visual Studio Code/'],
    ['do', 'the computer goes offline', (Fam) => Fam.store.set('ui.forceState', 'offline')], ['tap', 'Continue here'], ['see', 'close the chat tab'], ['tap', 'Got it'], ['notsee', 'Got it']]),
  C('C-050-1', A, 'Session attached in a terminal elsewhere stays read-only', ['US-050'], ['SC-18'], 'P', [
    chat('Nightly ETL watch'), ['see', '/Read-only . attached in Terminal on Build box/'], ['see', 'Continue here'], ['assert', 'no composer while attached elsewhere', (Fam, a, X) => !X.find('field:Message') || 'composer shown']]),
  C('C-051-1', A, 'Continue a saved session: Resumed banner is dismissible', ['US-051'], ['SC-15'], 'P', [
    ['script', 'IS-17'], chat('Sketch onboarding copy'), ['see', 'Resumed on Studio desktop'], ['tap', 'Dismiss'], ['notsee', 'Resumed on Studio desktop']]),
  C('C-052-1', A, 'Leaving a session never stops it', ['US-052'], ['SC-15', 'SC-09'], 'N', [
    chat('Fix flaky login test'), INBOX, stateOf('Fix flaky login test', 'working'), ['see', 'Working']]),
  C('C-053-1', A, 'Messages typed at the computer carry a from computer tag', ['US-053'], ['SC-15'], 'P', [chat('Update README badges'), ['scrollto', 'from computer']]),
  C('C-025-1', A, 'Chat image thumbnail opens the image viewer', ['US-025', 'US-063'], ['SC-15', 'SC-69'], 'N', [
    chat('Update README badges'), ['scrollto', 'badges-preview.png'], ['tap', 'badges-preview.png'], ['see', 'PNG']]),
  C('C-103-1', A, 'Attach a photo: picker, upload with progress and Cancel, token [Image #N] added to the message with a chip (US-190); DEC-150: no size refusal, a 24 MiB photo is offered and uploaded', ['US-103'], ['SC-72'], 'P', [
    chat('Fix flaky login test'), ['tap', 'Add to message'], ['tap', 'Attach photo'], ['notsee', 'too large'], ['notsee', 'limit 20 MiB'],
    ['assert', 'the 24 MiB photo is enabled (TN: not refused)', (Fam, a, X) => { const e = X.find('whiteboard_scan.png'); return (!!e && !e.disabled) || 'disabled or missing'; }],
    ['tap', 'whiteboard_scan.png'], ['adv', 500], ['see', '/Uploading whiteboard_scan.png . \\d+ %/'], V('Cancel'),
    ['tap', 'Cancel'], ['see', 'IMG_0042.jpg'], COMPOSER_HAS('Cancel adds nothing to the message', '^$'),
    ['tap', 'whiteboard_scan.png'], ['adv', 3000], COMPOSER_HAS('the token of the photo is added to the message (US-190)', '^\\[Image #1\\]'), ['see', '[Image #1] whiteboard_scan.png']]),
  C('C-103-2', A, 'Attach a small photo: the upload ends by itself and the token is added (US-190)', ['US-103'], ['SC-72'], 'P', [
    chat('Fix flaky login test'), ['tap', 'Add to message'], ['tap', 'Attach photo'], ['tap', 'IMG_0042.jpg'], ['adv', 1000], COMPOSER_HAS('the token of the photo is added to the message (US-190)', '^\\[Image #1\\]'), ['see', '[Image #1] IMG_0042.jpg']]),
  C('C-137-1', A, 'Terminal beside the chat from 1200 dp; it replaces the chat below that, and always in book and tabletop (US-133.1)', ['US-137'], ['SC-16', 'SC-15'], 'CORE', [
    chat('Fix flaky login test'), ['tap', 'Terminal (Ctrl+'], ['adv', 1500], ['see', 'esc to interrupt'], F('Message', { when: 'large' })]),
  C('C-138-1', A, 'Drag a file from the Files pane into the prompt inserts @path', ['US-138'], ['SC-29', 'SC-15'], 'P', [
    ['preset', 'tablet-landscape'], chat('Fix flaky login test'), ['press', 'Control+b'], ['tap', 'Files (Ctrl+Shift+E)'], ['tap', 'treeitem:src'], ['drag', 'treeitem:login.test.ts', 'field:Message'],
    ['assert', 'composer holds @src/login.test.ts', (Fam, a, X) => { const e = X.find('field:Message'); return /login\.test\.ts/.test(e.value || e.innerText) || e.value; }]]),
  C('C-130-1', A, 'Tabletop: transcript above the fold, composer and card buttons below, none on the fold', ['US-130'], ['SC-15'], 'P', [
    ['preset', 'fold-tabletop'], chat('Add rate limiter'),
    ['assert', 'composer sits in the lower half', (Fam, a, X) => { const l = Fam.layout.get(); const e = X.find('field:Message'); const ar = document.getElementById('fam-app').getBoundingClientRect(); const r = e.getBoundingClientRect(); const sc = Fam.device.scale() || 1; return ((r.top - ar.top) / sc >= l.hinge.y + l.hinge.h) || 'composer y=' + Math.round((r.top - ar.top) / sc) + ' hinge=' + l.hinge.y; }]]),
  C('C-130-2', A, 'Book posture: Inbox left, chat right, divider on the hinge', ['US-130'], ['SC-09', 'SC-15'], 'P', [
    ['preset', 'fold-book'], INBOX, ['tap', 'row:Fix flaky login test'], ['see', '/needs you\\s*\\(?4/'], F('Message')]),
  C('C-133-1', A, 'A file opened from the chat shows in the supporting pane beside it from 1200 dp; it replaces the chat below that, and always in book and tabletop (US-133.1)', ['US-133', 'US-026'], ['SC-15', 'SC-31'], 'CORE', [
    chat('Fix flaky login test'), ['tap', 'Edit, src/login.test.ts'], ['tap', 'Open src/login.test.ts'],
    ['assert', 'the file is shown in a viewer screen (beside the chat from 1200 dp, replacing it below that)', (Fam, a, X) => Array.from(document.querySelectorAll('[data-screen]')).some((e) => X.isVisible(e) && !/^SC-(15|09|83|84)$/.test(e.dataset.screen) && /login\.test\.ts/.test(e.innerText)) || 'no viewer: ' + Array.from(document.querySelectorAll('[data-screen]')).filter((e) => X.isVisible(e)).map((e) => e.dataset.screen).join(',')],
    F('Message', { when: 'large' })]),
  // ---- Addendum S (brief section 24, owner 04:11): quote, fork, rewind, scroll buttons ----
  C('C-141-1', A, 'S2: selecting text in an assistant block shows a Quote chip; tapping it inserts a Markdown quote into the composer and focuses it', ['US-020', 'US-027', 'US-139'], ['SC-15'], 'N', [
    chat('Fix flaky login test'),
    ['do', 'select the sentence "The click returns before navigation ends." in the transcript', (Fam, a, X) => { const w = document.createTreeWalker(document.getElementById('fam-app'), NodeFilter.SHOW_TEXT); let n; while ((n = w.nextNode())) { const i = n.nodeValue.indexOf('The click returns before navigation ends'); if (i >= 0) { const r = document.createRange(); r.setStart(n, i); r.setEnd(n, i + 'The click returns before navigation ends'.length); const s = document.getSelection(); s.removeAllRanges(); s.addRange(r); return; } } }],
    ['see', 'Quote'], ['tap', 'Quote selection'],
    // B3 (owner rule, DEC-172): the caret is on the next line; no blank line follows the quote.
    COMPOSER_HAS('the composer text itself holds the quote: "> selection" then one line break, no blank line', '^> The click returns before navigation ends\\n$'),
    ['assert', 'the composer has focus', (Fam, a, X) => /message/i.test(X.focusName()) || X.focusName()], ['notsee', 'Quote selection']]),
  C('C-141-2', A, 'S2 negative: with no selection there is no Quote chip, and an empty tap changes nothing', ['US-020', 'US-139'], ['SC-15'], 'P', [
    chat('Fix flaky login test'), ['notsee', 'Quote selection'],
    ['do', 'select text inside the composer area only (outside the transcript)', (Fam, a, X) => { const e = X.find('field:Message'); if (e && e.focus) e.focus(); document.getSelection().removeAllRanges(); }],
    ['notsee', 'Quote selection'], COMPOSER_HAS('the composer is still empty', '^$')]),
  C('C-142-1', A, 'S3: Fork from here creates "Fork of <title>", opens it with the message text in the composer, and leaves the original untouched', ['US-020', 'US-052', 'US-139'], ['SC-15', 'SC-19'], 'N', [
    chat('Fix flaky login test'), ...msgMenu('Fork from here'),
    ['assert', 'a new session "Fork of Fix flaky login test" exists and is open', (Fam, a, X) => { const f = (Fam.store.get('sessions') || []).find((s) => s.title === 'Fork of Fix flaky login test' || s.name === 'Fork of Fix flaky login test'); return (!!f && location.hash.indexOf(f.id || f.sessionId) >= 0) || (f ? 'exists but not open: ' + location.hash : 'no fork session'); }],
    COMPOSER_HAS('the composer holds the forked message text', 'The login test fails 1 in 5 runs'),
    ['assert', 'the original session is still there under its own title', (Fam, a, X) => !!X.sess('Fix flaky login test') || 'original missing'],
    ['see', 'Fork of Fix flaky login test']]),
  C('C-142-2', A, 'S3: Rewind to here confirms first (Cancel has focus); Cancel changes nothing; Rewind marks later entries rewound and pre-fills the composer', ['US-020', 'US-139'], ['SC-15'], 'N', [
    chat('Update README badges'), ...msgMenu('Rewind to here'), ['see', 'This message and everything after it leave the conversation'], ['see', 'They stay in the history as rewound'], ['focus', 'Cancel'],
    ['tap', '=Cancel'], ['notsee', 'This message and everything after it leave the conversation'], COMPOSER_HAS('Cancel left the composer empty', '^$'),
    ['assert', 'Cancel marked nothing rewound', () => !document.querySelector('#fam-app .fam-tx-list [class*="rewound"],#fam-app .fam-tx-list [data-rewound],#fam-app .fam-tx-list [data-state="rewound"]') || 'rewound marker present after Cancel'],
    ...msgMenu('Rewind to here'), ['tap', '=Rewind'], ['adv', 700],
    COMPOSER_HAS('the composer is pre-filled with the rewound message', 'Update the README badges|Looks good'),
    ['assert', 'later entries are marked rewound', () => !!document.querySelector('#fam-app .fam-tx-list [class*="rewound"],#fam-app .fam-tx-list [data-rewound],#fam-app .fam-tx-list [data-state="rewound"]') || 'no rewound marker in the transcript']]),
  C('C-142-3', A, 'S3: the message menu lists Copy, Edit and resend, Fork from here, Rewind to here, each with an icon', ['US-020', 'US-139'], ['SC-15'], 'P', [
    chat('Fix flaky login test'), ['tap', 'Message actions'], V('Copy'), V('Edit and resend'), V('Fork from here'), V('Rewind to here'),
    ['assert', 'every menu item has an icon', (Fam, a, X) => { const m = X.modalRoot() || document.querySelector('[role=menu]'); const items = Array.from((m || document).querySelectorAll('[role=menuitem],button')).filter((e) => X.isVisible(e) && /^(Copy|Edit and resend|Fork from here|Rewind to here)/.test(X.norm(e.innerText))); return (items.length === 4 && items.every((e) => e.querySelector('svg,.fam-icon'))) || 'items=' + items.length; }]]),
  C('C-143-1', A, 'S4: Jump to latest shows only when more than one screen from the bottom, and scrolls to the bottom', ['US-020', 'US-140'], ['SC-15'], 'N', [
    chat('Long investigation'), ['assert', 'Jump to latest is hidden at the bottom', (Fam, a, X) => !X.find('Jump to latest') || 'shown at the bottom'],
    ['do', 'scroll the transcript to its top', (Fam, a, X) => { const s = X.scroller(); if (s) s.scrollTop = 0; }], V('Jump to latest'), ['tap', 'Jump to latest'],
    ['assert', 'the transcript is at the bottom again', (Fam, a, X) => { const s = X.scroller(); return (!!s && s.scrollHeight - s.scrollTop - s.clientHeight < 60) || 'scrollTop=' + (s && s.scrollTop); }], ['assert', 'Jump to latest is hidden again', (Fam, a, X) => !X.find('Jump to latest') || 'still shown']]),
  C('C-143-2', A, 'S4: Previous message scrolls to the start of the previous turn, loads nothing extra, and is absent when no turn is above', ['US-020', 'US-140'], ['SC-15'], 'N', [
    chat('Long investigation'), V('Previous message'),
    ['do', 'remember the position and the rendered item count', (Fam, a, X) => { const s = X.scroller(); window.__p = { top: s.scrollTop, n: document.querySelectorAll('#fam-app .fam-tx-item').length }; }],
    ['tap', 'Previous message'],
    ['assert', 'it only scrolled up: position decreased, item count unchanged', (Fam, a, X) => { const s = X.scroller(); const n = document.querySelectorAll('#fam-app .fam-tx-item').length; return (s.scrollTop < window.__p.top && n === window.__p.n) || 'top ' + window.__p.top + '->' + s.scrollTop + ' items ' + window.__p.n + '->' + n; }],
    chat('Update README badges'), ['assert', 'no previous turn above: the button is absent', (Fam, a, X) => !X.find('Previous message') || 'shown with nothing above']]),
  C('C-143-3', A, 'S4: both floating buttons stay hidden while the composer is focused with the keyboard open at compact height', ['US-020'], ['SC-15'], 'P', [
    ['preset', 'phone-land'], chat('Long investigation'), ['tap', 'field:Message'],
    ['do', 'scroll the transcript up so both buttons would show', (Fam, a, X) => { const s = X.scroller(); if (s) s.scrollTop = Math.max(0, s.scrollTop - 3 * s.clientHeight); }],
    ['assert', 'neither button is shown while typing', (Fam, a, X) => (!X.find('Jump to latest') && !X.find('Previous message')) || 'a floating button is visible']]),
  // ---- Addendum T (brief section 25), V (27), X (29) ----
  C('C-144-1', A, 'T1/V: the / button opens the Command menu as a centred modal with a pinned filter and every section; no sign-in rows', ['US-032'], ['SC-22'], 'N', [
    chat('Fix flaky login test'), ['tap', 'Commands'],
    ['assert', 'a modal dialog named "Command menu", centred, with a scrim', (Fam, a, X) => { const m = X.modalRoot(); if (!m || !/Command menu/i.test(m.getAttribute('aria-label') || '')) return 'no Command menu modal'; const r = m.getBoundingClientRect(); const ap = document.getElementById('fam-app').getBoundingClientRect(); return (Math.abs(r.x + r.width / 2 - (ap.x + ap.width / 2)) < ap.width * 0.15 && !!document.querySelector('[class*=scrim]')) || 'not centred or no scrim'; }],
    ['see', 'Attach file'], V('field:Search commands'), ['see', 'Context'], ['see', 'Session'], ['see', 'Model'], ['see', 'Customize'], ['see', 'Settings'], ['see', 'Account'], ['see', 'Support'],
    ['see', 'Attach file'], ['see', 'Rewind'], ['see', 'Bookmarks'], ['see', 'Export session'], ['see', 'Compact conversation'], ['see', 'Clear and start fresh'], ['see', 'MCP servers'], ['see', 'Hooks'], ['see', 'Usage'], ['see', 'Report a problem'],
    ['see', 'Sign-in is managed by claude on the computer'], ['notsee', 'Sign out'], ['notsee', 'Switch account'], ['notsee', 'Log in'],
    ['assert', 'rows are one line (at most 44 dp tall)', (Fam, a, X) => { const m = X.modalRoot(); const sc = (Fam.device && Fam.device.scale && Fam.device.scale()) || 1; const rows = Array.from(m.querySelectorAll('button')).filter((b) => X.isVisible(b)); const tall = rows.filter((b) => b.getBoundingClientRect().height / sc > 44); return (rows.length > 15 && tall.length === 0) || 'rows=' + rows.length + ' tall=' + tall.map((b) => X.norm(b.innerText).slice(0, 30)).join(','); }],
    ['press', 'Escape'], ['assert', 'Escape closes it', (Fam, a, X) => !X.modalRoot() || 'still open']]),
  C('C-144-2', A, 'T1: filtering matches labels, typing / at the start opens the menu, a row acts (Open in Terminal switches the view)', ['US-032'], ['SC-22'], 'P', [
    chat('Fix flaky login test'), ['tap', 'Commands'], ['type', 'field:Search commands', 'rewind'], ['see', 'Rewind'], ['notsee', 'MCP servers'],
    ['type', 'field:Search commands', 'zzzzqq'], ['notsee', 'Rewind'], ['type', 'field:Search commands', 'Open in Terminal'], ['tap', 'Open in Terminal'],
    ['assert', 'the Terminal view is open', () => /\/terminal/.test(location.hash) || location.hash]]),
  C('C-144-3', A, 'T1: typing / at the start of the box opens the Command menu', ['US-032'], ['SC-22'], 'P', [
    chat('Fix flaky login test'), ['type', 'field:Message', '/', { append: true }],
    ['assert', 'the Command menu is open', (Fam, a, X) => { const m = X.modalRoot(); return (!!m && /Command menu/i.test(m.getAttribute('aria-label') || '')) || 'not open'; }]]),
  C('C-145-1', A, 'T2: the context ring names its share per session and opens a popover with Compact now', ['US-024', 'US-145'], ['SC-15', 'SC-88'], 'N', [
    chat('Fix flaky login test'), V('Context 62 % used'), ['tap', 'Context 62 % used'], ['see', '62 % of context used'], ['see', '620k of 1M tokens'], ['see', 'Context window: 1M tokens'], ['notsee', 'Auto-compacts'], V('Compact now'),
    ['see', 'Compacts when this turn ends.'],
    ['go', '#/session/{Workspace-wide lint}/chat'], V('Context 88 % used'), ['go', '#/session/{Update README badges}/chat'], V('Context 31 % used')]),
  C('C-145-2', A, 'T3: Compact now on an idle session runs at once and shows the working line with the verb "Compacting conversation"', ['US-024', 'US-145'], ['SC-15', 'SC-88'], 'N', [
    chat('Update README badges'), ['tap', 'Commands'], ['tap', 'Compact conversation'],
    ['assert', 'the working line verb is "Compacting conversation…" with elapsed time', (Fam, a, X) => { const w = document.querySelector('#fam-app .fam-tx-working'); return (!!w && /^Compacting conversation…/.test(X.norm(w.innerText))) || (w ? X.norm(w.innerText) : 'no working line'); }]]),
  C('C-145-3', A, 'T3: when compaction ends the transcript gets "Compacted · N% of 1M context · HH:MM", its tokens under it, and the ring falls', ['US-024', 'US-145'], ['SC-15', 'SC-88'], 'N', [
    chat('Update README badges'), ['tap', 'Commands'], ['tap', 'Compact conversation'], ['adv', 8000],
    ['see', '/Compacted . \\d+% of 1M context . \\d\\d:\\d\\d/'], ['tap', '/Compacted . \\d+%/'], ['see', '/\\d+k . \\d+k tokens/'],
    ['assert', 'the ring dropped below its old 31 %', (Fam, a, X) => { const r = X.find('/^Context \\d+ % used$/'); const m = r && /(\d+) %/.exec(r.getAttribute('aria-label')); return (!!m && Number(m[1]) < 31) || (r ? r.getAttribute('aria-label') : 'no ring'); }]]),
  C('C-146-1', A, 'T4: from 600 dp every footer item shows and there is no composer overflow; on a phone the overflow lists the rest with live values', ['US-129'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), V('Commands'), V('Context'), V('Mode:'), V('Stop this turn'),
    ['assert', 'wide: no overflow button and the model, clock and mode words are inline', (Fam, a, X) => { if (!X.when('wide')) return true; const o = !X.find('More composer options'); const m = X.sees('/(Opus|Sonnet|Haiku) 5\\.5[\\s·]+(Low|Medium|High|Extra high)/'); const w = X.sees('Ask before edits'); return (o && m && w) || 'noOverflow=' + o + ' model=' + m + ' modeWords=' + w; }],
    ['assert', 'phone: the overflow exists and lists Model and the clock', (Fam, a, X) => { if (!X.when('narrow')) return true; const m = X.find('More composer options'); if (!m) return 'no overflow button'; m.click(); return true; }],
    ['assert', 'phone: overflow rows carry live values', (Fam, a, X) => { if (!X.when('narrow')) return true; return (!!X.find('Model:') && !!X.find('Prompt cache')) || 'rows missing'; }]]),
  C('C-147-1', A, 'T5: a finished response has Copy and Bookmark icon buttons; Bookmark toggles and Copy shows Copied', ['US-020', 'US-146'], ['SC-15', 'SC-86'], 'N', [
    chat('Update README badges'), V('Copy response'), V('Bookmark response'),
    ['tap', 'Bookmark response'], ['assert', 'the bookmark is pressed and relabelled', (Fam, a, X) => { const b = X.find('Remove bookmark'); return (!!b && b.getAttribute('aria-pressed') === 'true') || 'not pressed'; }],
    ['tap', 'Remove bookmark'], V('Bookmark response'), ['tap', 'Copy response'], ['see', 'Copied']]),
  C('C-148-1', A, 'V: the mode and model pickers are centred modals with a scrim, one-line rows, a check for the current choice and no radio circles', ['US-102', 'US-033'], ['SC-23', 'SC-64'], 'N', [
    chat('Fix flaky login test'), ['tap', 'Mode: Ask before edits'],
    ['assert', 'mode picker: centred modal, scrim, no radio circles, a check on the current row, rows at most 44 dp tall', (Fam, a, X) => { const m = X.modalRoot(); if (!m) return 'no modal'; const r = m.getBoundingClientRect(); const ap = document.getElementById('fam-app').getBoundingClientRect(); const sc = (Fam.device && Fam.device.scale && Fam.device.scale()) || 1; const rows = Array.from(m.querySelectorAll('button,label,[role=menuitemradio]')).filter((e) => X.isVisible(e)); const tall = rows.filter((e) => e.getBoundingClientRect().height / sc > 44); const radios = Array.from(m.querySelectorAll('input[type=radio]')).filter((e) => X.isVisible(e)).length; return (Math.abs(r.x + r.width / 2 - (ap.x + ap.width / 2)) < ap.width * 0.15 && !!document.querySelector('[class*=scrim]') && radios === 0 && !!m.querySelector('[aria-checked=true],[aria-current],[data-checked=true]') && tall.length === 0) || 'radios=' + radios + ' tall=' + tall.length + ' rows=' + rows.length; }],
    ['press', 'Escape'], ['assert', 'Escape closes the mode picker', (Fam, a, X) => !X.modalRoot() || 'still open'],
    ['do', 'open the model picker', (Fam, a, X) => { const chip = X.find('Model:') || X.find('/^(Opus|Sonnet|Haiku) 5\\.5 (Low|Medium|High|Extra high)$/'); if (chip) { chip.click(); return; } const m = X.find('More composer options'); if (m) m.click(); }],
    ['do', 'choose the Model row from the overflow when it is open', (Fam, a, X) => { const row = X.find('Model:'); if (row && !X.find('Effort')) row.click(); }],
    ['assert', 'model picker: centred modal with a scrim', (Fam, a, X) => { const m = X.modalRoot(); if (!m) return 'no modal'; const r = m.getBoundingClientRect(); const ap = document.getElementById('fam-app').getBoundingClientRect(); return (Math.abs(r.x + r.width / 2 - (ap.x + ap.width / 2)) < ap.width * 0.15 && !!document.querySelector('[class*=scrim]')) || 'not centred'; }]]),
  C('C-149-1', A, 'X: "+" lives in the top header; there is no floating add button on Sessions or Computers', ['US-030'], ['SC-09', 'SC-37'], 'N', [
    INBOX, V('New session'),
    ['assert', 'New session is in the header (top 80 dp), exactly once, and no FAB exists', (Fam, a, X) => { const ap = document.getElementById('fam-app').getBoundingClientRect(); const sc = (Fam.device && Fam.device.scale && Fam.device.scale()) || 1; const bs = Array.from(document.querySelectorAll('#fam-app button')).filter((b) => X.isVisible(b) && /^New session$/i.test(b.getAttribute('aria-label') || X.norm(b.innerText))); const top = bs.every((b) => (b.getBoundingClientRect().top - ap.top) / sc < 80); const fab = Array.from(document.querySelectorAll('#fam-app [class*=fab]')).filter((e) => X.isVisible(e)).length; return (bs.length >= 1 && top && fab === 0) || 'buttons=' + bs.length + ' top=' + top + ' fab=' + fab; }],
    ['go', '#/computers'], V('Add computer'),
    ['assert', 'Add computer is an app-bar icon at the top', (Fam, a, X) => { const ap = document.getElementById('fam-app').getBoundingClientRect(); const sc = (Fam.device && Fam.device.scale && Fam.device.scale()) || 1; const b = X.find('Add computer'); return (!!b && (b.getBoundingClientRect().top - ap.top) / sc < 80 && !Array.from(document.querySelectorAll('#fam-app [class*=fab]')).some((e) => X.isVisible(e))) || 'not in the top bar'; }]]),
  C('C-148-2', A, 'V: the @ file picker is a centred modal with a scrim and one-line rows (no tag boxes)', ['US-031'], ['SC-21'], 'N', [
    chat('Fix flaky login test'), ['type', 'field:Message', '@login', { append: true }], ['adv', 600],
    ['assert', 'centred modal with a scrim; rows one line (at most 44 dp)', (Fam, a, X) => { const m = X.modalRoot(); if (!m) return 'no modal'; const r = m.getBoundingClientRect(); const ap = document.getElementById('fam-app').getBoundingClientRect(); const sc = (Fam.device && Fam.device.scale && Fam.device.scale()) || 1; const rows = Array.from(m.querySelectorAll('button,[role=option]')).filter((e) => X.isVisible(e) && /login/.test(e.innerText)); const tall = rows.filter((e) => e.getBoundingClientRect().height / sc > 44); return (Math.abs(r.x + r.width / 2 - (ap.x + ap.width / 2)) < ap.width * 0.15 && !!document.querySelector('[class*=scrim]') && rows.length > 0 && tall.length === 0) || 'rows=' + rows.length + ' tall=' + tall.length; }]]),
];
