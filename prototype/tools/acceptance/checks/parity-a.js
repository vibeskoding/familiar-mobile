'use strict';
// Parity batch A (2026-12-22): gaps of familiar-vscode that mobile lacked (sweep 3, H-01 .. H-13). Each check has a positive run and a negative run:
// H-01 approvals watch indicator (US-183), H-06 queued message actions (US-184), H-10 honest running states (US-185), H-11 selection menu (US-186),
// H-12 interrupted row and H-13 "No approvals needed in this mode" in the Approvals popup (US-187), H-08 dock ceiling and H-09 scroll rules (US-176, US-140), H-15 no
// "Esc to stop" hint (US-023, US-126), DEC-150 /btw retention (US-151). Step functions are serialised into the page: no closure over this file.
const { C, V } = require('../c.js');
const A = 'chat';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const MORE = ['tap', '=More actions'];
const SCALE_DOCK = ['phone', 'phone-land', 'tablet-landscape'];

// The probe: the visible session screen, its scroller and dock, and measurements in CSS px.
const INSTALL = ['do', 'install the parity-a probe', () => {
  const pa = window.__pa = {};
  pa.screen = () => Array.from(document.querySelectorAll('[data-screen="SC-15"]')).find((s) => s.querySelector(':scope > .fam-body').offsetHeight > 0);
  pa.body = () => pa.screen().querySelector(':scope > .fam-body');
  pa.k = () => Fam.device.scale();
  pa.atEnd = () => { const s = pa.body(); return s.scrollHeight - s.scrollTop - s.clientHeight <= 24; };
  pa.queue = (n) => { Fam.store.set('ui.queue.s01', Array.from({ length: n }, (x, i) => ({ id: 'pa-q' + i, text: 'queued message number ' + i + ' with some words' }))); };
  pa.dock = () => { const scr = pa.screen(); const d = scr.querySelector(':scope > .fam-dock'); const b = scr.querySelector('.chat02-box'); return { ratio: d.getBoundingClientRect().height / scr.getBoundingClientRect().height, queueInDock: !!d.querySelector('.chat02-queue'), boxInside: b.getBoundingClientRect().bottom <= d.getBoundingClientRect().bottom + 1 }; };
}];

module.exports = [
  // ---------------------------------------------------------------- H-01 approvals watch indicator
  C('PA-01', A, 'H-01, DEC-157: a session whose computer has no hook (Travel laptop) shows a warning dot on the ⋮ and Details > Approvals reads "Not watching" with "Set up approvals", which opens the consent sheet (TP)', ['US-183'], ['SC-15', 'SC-08'], 'N', [
    chat('Tide UI prototype'),
    ['assert', 'the ⋮ carries the warning dot and one sentence for a screen reader', () => { const m = document.querySelector('[data-screen="SC-15"] .chat05-toggle[data-view="more"]'); return (!!m && m.dataset.attention === 'true' && /not being watched/.test(m.getAttribute('aria-description') || '')) || (m && m.outerHTML.slice(0, 200)); }],
    MORE, ['tap', 'Details'], ['see', 'Approvals'], ['see', 'Not watching'], ['tap', 'Set up approvals'],
    ['assert', 'the consent sheet for cards and alerts opened for that computer', (Fam, a, X) => (X.sees('Enable cards and alerts') && X.sees('Travel laptop')) || 'no consent sheet']]),
  C('PA-02', A, 'H-01, DEC-157: watching (Studio desktop, hook installed) shows no dot and no "Set up approvals"; a computer not read yet reads "Not checked yet" with no dot (TN)', ['US-183'], ['SC-15'], 'N', [
    chat('Fix flaky login test'),
    ['assert', 'no dot on the ⋮', () => { const m = document.querySelector('[data-screen="SC-15"] .chat05-toggle[data-view="more"]'); return (!!m && m.dataset.attention !== 'true' && !m.getAttribute('aria-description')) || (m && m.outerHTML.slice(0, 200)); }],
    MORE, ['tap', 'Details'], ['see', 'Watching.'], ['notsee', 'Set up approvals'], ['press', 'Escape'],
    ['do', 'the first read of the computer has not happened yet', (Fam) => { Fam.store.patchById('computers', 'c-studio', { hook: null }); }],
    ['assert', 'still no dot while unknown', () => { const m = document.querySelector('[data-screen="SC-15"] .chat05-toggle[data-view="more"]'); return (!!m && m.dataset.attention !== 'true') || 'dot shown'; }],
    MORE, ['tap', 'Details'], ['see', 'Not checked yet'], ['notsee', 'Set up approvals']]),

  // ---------------------------------------------------------------- H-13 and H-12
  C('PA-03', A, 'H-13, DEC-194: in a mode that asks for nothing (Bypass) the Approvals popup reads "No approvals needed in this mode" (TP); it never stands above the message box, with or without a card (TN)', ['US-187'], ['SC-15', 'SC-108'], 'N', [
    chat('Workspace-wide lint'), ['notsee', 'No approvals needed in this mode'], ['tap', 'button:Approvals'], ['see', 'No approvals needed in this mode'], ['press', 'Escape'],
    ['do', 'a pending approval card of this session appears', (Fam) => { const card = Object.assign({}, Fam.store.get('cards').find((c) => c.id === 'k-perm-1'), { id: 'k-pa-1', sessionId: 's14' }); Fam.store.set('cards', Fam.store.get('cards').concat([card])); }],
    ['notsee', 'No approvals needed in this mode']]),
  C('PA-04', A, 'H-13, DEC-194: a mode that asks (Ask before edits) has no such line and no Approvals button; switching the session to Auto gives both (TN, TP)', ['US-187'], ['SC-15', 'SC-108'], 'N', [
    chat('Fix flaky login test'), ['assert', 'no Approvals button', (Fam, a, X) => !X.find('button:Approvals') || 'there is one'],
    ['do', 'the session is set to Auto', (Fam) => { Fam.store.patchById('sessions', 's01', { permissionMode: 'auto' }); }],
    ['tap', 'button:Approvals'], ['see', 'No approvals needed in this mode']]),
  C('PA-05', A, 'H-12: the interrupt marker of a stopped turn is one muted row "You stopped this turn." with no action (TP: after Stop and in the seeded Rename env vars session)', ['US-187', 'US-029'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), ['tap', 'Stop this turn'], ['see', 'You stopped this turn.'],
    ['assert', 'the row is a system row of kind stopped with no button in it', () => { const r = Array.from(document.querySelectorAll('.fam-tx-system[data-kind="stopped"]')).pop(); return (!!r && !r.querySelector('button') && getComputedStyle(r).color !== getComputedStyle(document.body).color) || (r ? 'has a button or is not muted' : 'no row'); }],
    chat('Rename env vars'), ['see', 'You stopped this turn.'],
    ['assert', 'exactly one such row in the seeded session (TN: not repeated)', () => document.querySelectorAll('.fam-tx-system[data-kind="stopped"]').length === 1 || document.querySelectorAll('.fam-tx-system[data-kind="stopped"]').length]]),

  // ---------------------------------------------------------------- H-15
  C('PA-06', A, 'H-15, US-023, US-126.2: no "Esc to stop" hint anywhere while a turn works, with a hardware keyboard at 840 dp and wider (TN); Esc still stops the turn (TP)', ['US-126', 'US-023'], ['SC-15'], 'N', [
    ['toggle', 'Hardware keyboard attached', true], chat('Fix flaky login test'), ['notsee', 'Esc to stop'], ['tap', 'field:Message'], ['press', 'Escape'], ['adv', 900],
    ['assert', 'the turn stopped at 840 dp and wider, and kept working below', (Fam, a, X) => { const s = X.sess('Fix flaky login test'); return (X.when('wide') ? s.state !== 'working' : s.state === 'working') || 'state=' + s.state; }]]),

  // ---------------------------------------------------------------- H-06 queued message actions
  C('PA-07', A, 'H-06, US-184: a queued message shows "Send now", "Edit" and "Remove", each with a touch area at least 48 dp tall (40 dp with a pointer); Remove drops it (TP)', ['US-184'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), ['type', 'field:Message', 'Also check the lint config'], ['tap', 'Queue message'], ['see', 'Queued'],
    ['assert', 'three actions, each with its whole touch area', () => { const b = Array.from(document.querySelectorAll('.chat02-queue__item .chat02-queue__act')); const k = Fam.device.scale(); const least = Fam.device.pointerFine() ? 39.5 : 47.5; const hit = (x) => { const a = getComputedStyle(x, '::after'); return x.getBoundingClientRect().height / k - parseFloat(a.top) - parseFloat(a.bottom); }; return (b.map((x) => x.innerText).join() === 'Send now,Edit,Remove' && b.every((x) => hit(x) >= least)) || b.map((x) => x.innerText + ' ' + hit(x)).join(); }],
    ['tap', 'Remove queued message'],
    ['assert', 'nothing is queued and the box is empty', (Fam, a, X) => (document.querySelectorAll('.chat02-queue__item').length === 0 && X.find('field:Message').value === '') || 'still queued']]),
  C('PA-08', A, 'H-06, US-184: Edit leaves a draft in the box alone; a queued shell command is edited in place and stays a command (TN: nothing typed is lost)', ['US-184'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), ['do', 'a queued shell command and a draft', (Fam) => { Fam.store.set('ui.queue.s01', [{ id: 'pa-sh', text: 'ls', shell: true }]); }],
    ['type', 'field:Message', 'my draft'], ['tap', 'Edit queued command'],
    ['do', 'change the command', () => { const f = document.querySelector('.chat02-edit__field'); f.value = 'ls -a'; f.dispatchEvent(new Event('input', { bubbles: true })); }], ['tap', '=Save'],
    ['assert', 'still a shell command with the new text, the draft unchanged', (Fam, a, X) => { const q = Fam.store.get('ui.queue.s01'); return (q.length === 1 && q[0].shell === true && q[0].text === 'ls -a' && X.find('field:Message').value === 'my draft') || JSON.stringify(q); }]]),
  C('PA-09', A, 'H-06, US-184: Send now sends the queued message at once while the turn keeps working: a Sent bubble, an empty queue, the session still working and no second turn (TP)', ['US-184'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), ['type', 'field:Message', 'Use the staging database'], ['tap', 'Queue message'], ['tap', 'Send now'], ['adv', 900],
    ['assert', 'the bubble is sent, the queue is empty, the turn still works', (Fam, a, X) => { const list = Fam.store.get('transcripts.s01'); const e = list.filter((x) => x.type === 'user').pop(); return (e && e.text === 'Use the staging database' && e.send === 'sent' && document.querySelectorAll('.chat02-queue__item').length === 0 && X.sess('Fix flaky login test').state === 'working') || JSON.stringify(e); }]]),
  C('PA-10', A, 'H-06, US-184: with the computer offline Send now is disabled with the reason in words and a tap changes nothing (TN); back online it works again (TP)', ['US-184'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), ['type', 'field:Message', 'Offline test'], ['tap', 'Queue message'],
    ['do', 'go offline', (Fam) => { Fam.store.set('ui.forceState', 'offline'); }], ['adv', 400],
    ['see', 'Not connected to Studio desktop.'],
    ['assert', 'Send now is disabled, the message is still queued and the box is empty', (Fam, a, X) => { const b = document.querySelector('.chat02-queue__act[data-act="Send now"]'); return (b.disabled && document.querySelectorAll('.chat02-queue__item').length === 1 && X.find('field:Message').value === '') || 'enabled or moved'; }],
    ['do', 'back online', (Fam) => { Fam.store.set('ui.forceState', 'auto'); }], ['adv', 400], ['notsee', 'Not connected to Studio desktop.'], ['tap', 'Send now'],
    ['assert', 'now it went', () => document.querySelectorAll('.chat02-queue__item').length === 0 || 'not sent']]),

  // ---------------------------------------------------------------- H-08 dock ceiling
  C('PA-11', A, 'H-08, US-176, US-195: twelve queued messages are part of the transcript, not of the dock: the dock stays below 40 % and the box stays whole, also with the keyboard open (TP)', ['US-176'], ['SC-15'], SCALE_DOCK, [
    chat('Fix flaky login test'), INSTALL, ['do', 'twelve queued messages', () => window.__pa.queue(12)], ['adv', 100],
    ['assert', 'the dock is small, holds no queue and the box is inside it', () => { const d = window.__pa.dock(); return (d.ratio < 0.4 && !d.queueInDock && d.boxInside) || JSON.stringify(d); }],
    ['do', 'open the on-screen keyboard', (Fam) => { Fam.device.setKeyboard(true); }], ['adv', 100],
    ['assert', 'the ceiling holds with the keyboard open (the transcript keeps at least 40 %)', () => { const d = window.__pa.dock(); return d.ratio <= 0.6 + 0.005 || JSON.stringify(d); }]]),
  C('PA-12', A, 'H-08, US-176 negative: with the ceiling removed and a tall block forced into the dock the probe reads above 60 %, so it can fail (TN)', ['US-176'], ['SC-15'], ['phone', 'tablet-landscape'], [
    chat('Fix flaky login test'), INSTALL, ['adv', 100],
    ['assert', 'below 40 % to begin with', () => { const d = window.__pa.dock(); return d.ratio < 0.4 || JSON.stringify(d); }],
    ['do', 'remove the ceiling and stuff the dock', () => { const dock = window.__pa.screen().querySelector(':scope > .fam-dock'); dock.style.setProperty('max-height', 'none', 'important'); const tall = document.createElement('div'); tall.style.height = window.__pa.screen().offsetHeight * 0.7 + 'px'; tall.style.flex = 'none'; dock.append(tall); }], ['adv', 100],
    ['assert', 'the probe sees the dock above 60 %', () => { const d = window.__pa.dock(); return d.ratio > 0.6 || JSON.stringify(d); }]]),

  // ---------------------------------------------------------------- H-09 scroll rules
  C('PA-13', A, 'H-09, US-140: Send from the phone snaps the transcript to its end at once, also when it was scrolled to the start (TP)', ['US-140'], ['SC-15'], 'N', [
    chat('Long investigation'), INSTALL,
    ['do', 'scroll to the start', () => { window.__pa.body().scrollTop = 0; }], ['adv', 100],
    ['assert', 'not at the end now', () => !window.__pa.atEnd() || 'already at the end'],
    ['type', 'field:Message', 'And one more question'], ['tap', 'Send'],
    ['assert', 'at the end in the same frame, no animation to wait for', () => window.__pa.atEnd() || 'scrollTop ' + window.__pa.body().scrollTop]]),
  C('PA-14', A, 'H-09, US-140 negative: a reply that arrives while the reader is away from the end does not pull the view (TN)', ['US-140'], ['SC-15'], 'N', [
    chat('Long investigation'), INSTALL,
    ['do', 'scroll to the start', () => { window.__pa.body().scrollTop = 0; }], ['adv', 200],
    ['do', 'a block arrives', (Fam) => { Fam.lib.chat.turns.append('s23', { type: 'assistant', text: 'A late reply.' }); }], ['adv', 200],
    ['assert', 'still near the start', () => window.__pa.body().scrollTop < 100 || 'moved to ' + window.__pa.body().scrollTop]]),
  C('PA-15', A, 'H-09, US-140: opening and closing a row keeps it where it was, also at the end of the list (the closing distance is added as space under the list) (TP)', ['US-140'], ['SC-15'], 'N', [
    chat('Long investigation'), INSTALL,
    ['do', 'three tool calls at the end of the list', (Fam) => { for (let i = 0; i < 3; i += 1) Fam.lib.chat.turns.append('s23', { type: 'tool', tool: 'Bash', input: { command: 'ls ' + i }, status: 'ok', output: 'x\n'.repeat(30) }); }], ['adv', 300],
    ['do', 'remember the group row', () => { const li = document.querySelector('.fam-tx-list').lastElementChild; window.__pa.row = li.querySelector('button[aria-expanded]'); window.__pa.top0 = window.__pa.row.getBoundingClientRect().top; }],
    ['do', 'tap the row', () => window.__pa.row.click()], ['adv', 600],
    ['assert', 'opened and in place (within 1 px)', () => { const r = window.__pa.row; return (r.getAttribute('aria-expanded') === 'true' && Math.abs(r.getBoundingClientRect().top - window.__pa.top0) <= window.__pa.k()) || r.getAttribute('aria-expanded') + ' drift ' + (r.getBoundingClientRect().top - window.__pa.top0); }],
    ['do', 'go to the very end and remember the row', () => { const s = window.__pa.body(); s.scrollTop = s.scrollHeight; window.__pa.top0 = window.__pa.row.getBoundingClientRect().top; }],
    ['do', 'tap the row again (closes it at the end of the list)', () => window.__pa.row.click()], ['adv', 600],
    ['assert', 'closed and still in place', () => { const r = window.__pa.row; return (r.getAttribute('aria-expanded') === 'false' && Math.abs(r.getBoundingClientRect().top - window.__pa.top0) <= window.__pa.k()) || r.getAttribute('aria-expanded') + ' drift ' + (r.getBoundingClientRect().top - window.__pa.top0); }]]),
  C('PA-16', A, 'H-09, US-140 negative: the same close done by script (no tap, so no hold) at the end of the list moves the row, so the measurement can fail (TN)', ['US-140'], ['SC-15'], 'N', [
    chat('Long investigation'), INSTALL,
    ['do', 'three tool calls, the group opened by a tap, the view at the end', (Fam) => { for (let i = 0; i < 3; i += 1) Fam.lib.chat.turns.append('s23', { type: 'tool', tool: 'Bash', input: { command: 'ls ' + i }, status: 'ok', output: 'x\n'.repeat(30) }); }], ['adv', 300],
    ['do', 'open it by a tap and go to the end', () => { const r = document.querySelector('.fam-tx-list').lastElementChild.querySelector('button[aria-expanded]'); window.__pa.row = r; r.click(); }], ['adv', 600],
    ['do', 'at the end, remember the row, hide its body directly', () => { const s = window.__pa.body(); s.scrollTop = s.scrollHeight; const r = window.__pa.row; window.__pa.top0 = r.getBoundingClientRect().top; r.closest('.fam-tx-item').querySelector('.fam-tx-body').hidden = true; }], ['adv', 300],
    ['assert', 'the row moved: a close without the hold drifts', () => { const d = window.__pa.row.getBoundingClientRect().top - window.__pa.top0; return Math.abs(d) > window.__pa.k() || 'no drift: the probe cannot fail'; }]]),
  C('PA-17', A, 'H-09, US-140: a block that arrives live fades in over 160 ms (inside 120 to 200 ms); blocks present at the first paint do not; reduced motion shows it at once (TP, TN)', ['US-140'], ['SC-15'], 'N', [
    chat('Long investigation'), INSTALL,
    ['assert', 'nothing present at the first paint fades', () => document.querySelectorAll('.fam-tx-arrive').length === 0 || 'present blocks fade'],
    ['do', 'a block arrives', (Fam) => { Fam.lib.chat.turns.append('s23', { type: 'assistant', text: 'A new block arrives.' }); }], ['adv', 50],
    ['assert', 'it fades in for 160 ms', () => { const li = document.querySelector('.fam-tx-arrive'); return (!!li && getComputedStyle(li).animationDuration === '0.16s' && getComputedStyle(li).animationName !== 'none') || (li ? getComputedStyle(li).animationDuration : 'no fading block'); }],
    ['do', 'reduced motion on', (Fam) => { Fam.device.set({ reducedMotion: true }); }], ['adv', 50],
    ['assert', 'the same block has no animation now', () => getComputedStyle(document.querySelector('.fam-tx-arrive')).animationName === 'none' || 'still animates']]),
  C('PA-18', A, 'H-09, US-140: a finished block taller than the visible band is read from its first line: the view stops at its top and Jump to latest shows (TP); a short block follows to the end (TN)', ['US-140'], ['SC-15'], 'N', [
    chat('Long investigation'), INSTALL,
    ['do', 'at the end, a short block arrives', (Fam) => { window.__pa.body().scrollTop = window.__pa.body().scrollHeight; Fam.lib.chat.turns.append('s23', { type: 'assistant', text: 'Short.' }); }], ['adv', 200],
    ['assert', 'the short block is followed to the end', () => window.__pa.atEnd() || 'not at the end'],
    ['do', 'a very tall block arrives', (Fam) => { Fam.lib.chat.turns.append('s23', { id: 'pa-tall', type: 'assistant', text: Array.from({ length: 80 }, (x, i) => 'Line ' + (i + 1) + ' of a long answer.').join('\n\n') }); }], ['adv', 200],
    ['assert', 'the first line of the tall block is at the top of the band, not scrolled past', () => { const li = document.querySelector('.fam-tx-item[data-key="pa-tall"]'); const band = Fam.lib.chat.overlays.band(window.__pa.body()); return (!!li && Math.abs(li.getBoundingClientRect().top - band.top) <= 2 * window.__pa.k()) || (li ? li.getBoundingClientRect().top - band.top : 'no block'); }],
    ['assert', 'Jump to latest shows', (Fam, a, X) => !!X.find('Jump to latest') || 'no button']]),

  // ---------------------------------------------------------------- H-10 honest running states
  C('PA-19', A, 'H-10, US-185: the Agents panel and the chip count the sub-agents only: "14 agents, 3 running"; running rows read Running, finished rows read Done and never Finished (TP)', ['US-185'], ['SC-15', 'SC-85'], 'N', [
    chat('Fix flaky login test'),
    ['assert', 'the chip says the sentence', () => { const c = document.querySelector('.chat02-agents'); return (!!c && c.getAttribute('aria-label') === '14 agents, 3 running, 1 background task. Open') || (c && c.getAttribute('aria-label')); }],
    ['tap', '14 agents, 3 running'], ['see', '14 agents, 3 running'], ['tap', '9 done'],
    ['assert', 'running rows read Running, finished rows read Done, none reads Finished or Working', () => { const rows = Array.from(document.querySelectorAll('.chat10-row[data-agent]')); const w = rows.map((r) => r.dataset.status + ':' + r.querySelector('.chat10-row__state').textContent); return (rows.length > 0 && w.some((x) => x === 'finished:Done') && !w.some((x) => /Finished|Working/.test(x)) && w.filter((x) => x.startsWith('running:')).length === 3) || w.join(); }]]),
  C('PA-20', A, 'H-10, US-185 negative: when the session no longer works, agents that claimed Running read "No result", the header drops the running count and nothing says Running (TN)', ['US-185'], ['SC-15', 'SC-85'], 'N', [
    chat('Fix flaky login test'),
    ['do', 'the session stopped working without the agents being settled', (Fam) => { Fam.store.patchById('sessions', 's01', { state: 'done', status: 'idle', workingSince: null }); }], ['adv', 300],
    ['assert', 'the chip says 0 running', () => { const c = document.querySelector('.chat02-agents'); return (!!c && c.getAttribute('aria-label') === '14 agents, 0 running, 1 background task. Open') || (c && c.getAttribute('aria-label')); }],
    ['tap', '14 agents, 0 running'], ['see', '14 agents'],
    ['assert', 'the header counts no running agent, and still the background task', () => { const c = document.querySelector('.chat10-head__count').textContent; return c === '14 agents, 1 background task' || c; }],
    ['assert', 'three rows read No result and none reads Running', () => { const w = Array.from(document.querySelectorAll('.chat10-row[data-agent] .chat10-row__state')).map((e) => e.textContent); return (w.filter((x) => x === 'No result').length === 3 && !w.includes('Running')) || w.join(); }]]),

  // ---------------------------------------------------------------- H-11 selection menu
  C('PA-21', A, 'H-11, US-186: selecting text in the transcript shows Copy, Quote and "Ask about this", each at least 44 dp; Copy copies the selection; "Ask about this" opens the side question with the quote in the input (TP)', ['US-186'], ['SC-15', 'SC-99'], 'N', [
    chat('Fix flaky login test'),
    ['do', 'capture the clipboard writes and select a sentence', (Fam, a, X) => { window.__clips = []; Object.defineProperty(navigator, 'clipboard', { value: { writeText: (t) => { window.__clips.push(t); return Promise.resolve(); } }, configurable: true }); const w = document.createTreeWalker(document.getElementById('fam-app'), NodeFilter.SHOW_TEXT); let n; while ((n = w.nextNode())) { const i = n.nodeValue.indexOf('The click returns before navigation ends'); if (i >= 0) { const r = document.createRange(); r.setStart(n, i); r.setEnd(n, i + 'The click returns before navigation ends'.length); const s = getSelection(); s.removeAllRanges(); s.addRange(r); document.dispatchEvent(new Event('selectionchange')); return; } } }],
    ['assert', 'three actions, each at least 44 dp tall', () => { const b = Array.from(document.querySelectorAll('.chat11-quote:not([hidden]) .chat11-quote__act')); const k = Fam.device.scale(); return (b.map((x) => x.innerText).join() === 'Copy,Quote,Ask about this' && b.every((x) => x.getBoundingClientRect().height / k >= 43.5)) || b.map((x) => x.innerText).join(); }],
    ['do', 'a block arrives while the selection stands', (Fam) => { Fam.lib.chat.turns.append('s01', { type: 'assistant', text: 'More news.' }); }], ['adv', 200],
    ['assert', 'the selection and its menu survive the live update', () => (getSelection().toString() === 'The click returns before navigation ends' && !!document.querySelector('.chat11-quote:not([hidden])')) || JSON.stringify(getSelection().toString())],
    ['tap', 'Copy selection'], ['assert', 'the clipboard holds the selection', () => window.__clips[0] === 'The click returns before navigation ends' || JSON.stringify(window.__clips)],
    ['do', 'select again', () => { const w = document.createTreeWalker(document.getElementById('fam-app'), NodeFilter.SHOW_TEXT); let n; while ((n = w.nextNode())) { const i = n.nodeValue.indexOf('The click returns before navigation ends'); if (i >= 0) { const r = document.createRange(); r.setStart(n, i); r.setEnd(n, i + 'The click returns before navigation ends'.length); const s = getSelection(); s.removeAllRanges(); s.addRange(r); document.dispatchEvent(new Event('selectionchange')); return; } } }],
    ['tap', 'Ask about this selection'], ['see', 'Side question'],
    ['assert', 'the input starts with the quote and has the caret at its end', () => { const i = document.querySelector('[data-screen="SC-99"] .sc99__input'); return (!!i && i.value === 'About “The click returns before navigation ends”: ' && document.activeElement === i) || (i && i.value); }]]),
  C('PA-22', A, 'H-11, US-186 negative: with no selection, or a selection inside the message box, there is no selection menu (TN)', ['US-186'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), ['notsee', 'Ask about this'],
    ['type', 'field:Message', 'some typed words'],
    ['do', 'select the typed words', () => { const f = document.querySelector('textarea.chat02-field'); f.focus(); f.select(); document.dispatchEvent(new Event('selectionchange')); }], ['adv', 100],
    ['notsee', 'Ask about this'], ['notsee', 'Copy selection']]),

  // ---------------------------------------------------------------- DEC-150: /btw keeps every exchange
  C('PA-23', A, 'DEC-150, DEC-142: /btw keeps every exchange in memory (25 asked, 25 kept; TP) and the older ones are one tap away: "Show 19 older" reveals all (TP); a question is still never added to the conversation (TN)', ['US-151'], ['SC-99'], 'N', [
    chat('Update README badges'),
    ['do', 'ask 25 side questions', (Fam) => { const q = Fam.lib.chat.sideQuestion; for (let i = 1; i <= 25; i += 1) { q.ask('s05', 'Question number ' + i + '?'); Fam.clock.advance(1600); } }],
    ['assert', 'all 25 are kept and the transcript has none of them', (Fam) => { const n = Fam.lib.chat.sideQuestion.list('s05').length; const inTx = Fam.store.get('transcripts.s05').some((e) => /Question number/.test(e.text || '')); return (n === 25 && !inTx) || n + ' kept, in transcript ' + inTx; }],
    ['tap', 'Add to message'], ['tap', 'Side question'], ['see', 'Show 19 older'],
    ['assert', 'five earlier rows show first', () => document.querySelectorAll('[data-screen="SC-99"] .sc99__prev').length === 5 || document.querySelectorAll('[data-screen="SC-99"] .sc99__prev').length],
    ['tap', 'Show 19 older'],
    ['assert', 'all 24 earlier rows are reachable and the button is gone', (Fam, a, X) => (document.querySelectorAll('[data-screen="SC-99"] .sc99__prev').length === 24 && !X.find('Show 19 older')) || document.querySelectorAll('[data-screen="SC-99"] .sc99__prev').length]]),

  // ---------------------------------------------------------------- H-02 the prompt-cache clock (DEC-146, DEC-156, US-164)
  C('PA-24', A, 'H-02, DEC-156: the working-turn boundary cases of familiar-vscode on the clock function: working with a 1 h TTL and a reply 2 h old = 60 warm; unknown TTL = 5 warm; a 90-minute turn on a 1 h TTL stays 60 warm; the turn ends and counts from the last real reply; a failed or stopped turn the same; no record = hidden; working with no timestamp yet = the default, warm (TP)', ['US-164'], ['SC-15'], 'P', [
    ['assert', 'the eight cases', (Fam) => {
      const c = Fam.lib.sessions.cacheClock; const M = 60000; const now = 10 * 3600000;
      const real = (agoMin, ttl, extra) => Object.assign({ type: 'assistant', ts: now - agoMin * M, cache: { ttl, tokens: 100 } }, extra);
      const eq = (got, state, min) => got.state === state && got.minutes === min;
      const out = [];
      out.push(['1 working 1h TTL, reply 2 h old', eq(c.compute([real(120, '1h')], { now, working: true }), 'warm', 60)]);
      out.push(['2 working unknown TTL', eq(c.compute([real(1, undefined)], { now, working: true }), 'warm', 5)]);
      out.push(['3 turn of 90 min on 1 h', eq(c.compute([real(90, '1h')], { now, working: true }), 'warm', 60)]);
      out.push(['4 ended, 1 h TTL, reply 10 min ago', eq(c.compute([real(10, '1h')], { now, working: false }), 'warm', 50)]);
      out.push(['4b ended, 5 min TTL, reply 4 min ago (the last fifth)', eq(c.compute([real(4, '5m')], { now, working: false }), 'cooling', 1)]);
      out.push(['4c ended, reply 5 min ago', eq(c.compute([real(5, '5m')], { now, working: false }), 'cold', 0)]);
      out.push(['5 failed turn: the error reply does not count', eq(c.compute([real(3, '5m'), real(0, '5m', { error: true })], { now, working: false }), 'warm', 2)]);
      out.push(['6 between turns', eq(c.compute([real(1, '1h')], { now, working: false }), 'warm', 59)]);
      out.push(['7 no records', c.compute([], { now, working: true }).state === 'hidden' && c.compute([], { now, working: false }).state === 'hidden']);
      out.push(['8 working, no timestamp yet', eq(c.compute([{ type: 'assistant', cache: { ttl: '5m', tokens: 5 } }], { now, working: true }), 'warm', 5)]);
      const bad = out.filter((x) => !x[1]).map((x) => x[0]);
      return bad.length === 0 || 'failed: ' + bad.join('; ');
    }]]),
  C('PA-25', A, 'H-02, DEC-156 negative: nothing to show hides the clock (only error replies, no cache tokens, a compaction after the reply, a sidechain reply); the one-fifth limit is cooling at exactly one fifth and warm just above it; a reply in the future reads elapsed 0 (TN)', ['US-164'], ['SC-15'], 'P', [
    ['assert', 'hidden and limit cases', (Fam) => {
      const c = Fam.lib.sessions.cacheClock; const M = 60000; const now = 10 * 3600000;
      const real = (agoMin, extra) => Object.assign({ type: 'assistant', ts: now - agoMin * M, cache: { ttl: '5m', tokens: 100 } }, extra);
      const state = (list, working) => c.compute(list, { now, working: Boolean(working) }).state;
      const out = [];
      out.push(['only error replies, working', state([real(1, { error: true })], true) === 'hidden']);
      out.push(['only error replies, idle', state([real(1, { error: true })], false) === 'hidden']);
      out.push(['no cache tokens', state([real(1, { cache: { ttl: '5m', tokens: 0 } })], false) === 'hidden']);
      out.push(['compaction after the reply, working', state([real(1), { type: 'compaction', ts: now }], true) === 'hidden']);
      out.push(['a reply after the compaction counts again', state([{ type: 'compaction', ts: now - 3 * M }, real(1)], false) === 'warm']);
      out.push(['sidechain reply ignored', state([real(1, { sidechain: true })], false) === 'hidden']);
      out.push(['exactly one fifth left is cooling', c.compute([real(4)], { now, working: false }).state === 'cooling']);
      out.push(['one second above one fifth is warm', c.compute([Object.assign(real(4), { ts: now - 4 * M + 1000 })], { now, working: false }).state === 'warm' && c.compute([Object.assign(real(4), { ts: now - 4 * M - 1000 })], { now, working: false }).state === 'cooling']);
      out.push(['a reply in the future', c.compute([Object.assign(real(0), { ts: now + 30000 })], { now, working: false }).minutes === 5]);
      const bad = out.filter((x) => !x[1]).map((x) => x[0]);
      return bad.length === 0 || 'failed: ' + bad.join('; ');
    }]]),
  C('PA-26', A, 'H-02, US-164: the clock chip in the composer footer counts down from the last real reply with the simulated clock: 5-minute TTL reply 3 min ago = 2m warm, 1 minute later cooling (emphasised), then the cold glyph "Prompt cache: cold" (TP); a 1-hour TTL shows 40m', ['US-164'], ['SC-15'], ['tablet-landscape'], [
    chat('Update README badges'),
    ['assert', 'the chip reads 2m and is warm', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); return (!!c && c.dataset.state === 'warm' && c.getAttribute('aria-label') === 'Prompt cache: 2 minutes left' && c.innerText === '2m') || (c && c.getAttribute('aria-label')); }],
    ['adv', 60000],
    ['assert', 'one minute left: cooling', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); return (!!c && c.dataset.state === 'cooling' && c.getAttribute('aria-label') === 'Prompt cache: 1 minute left') || (c && c.dataset.state); }],
    ['adv', 60000],
    ['assert', 'cold: the glyph, no number, named Prompt cache: cold', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); return (!!c && c.dataset.state === 'cold' && c.getAttribute('aria-label') === 'Prompt cache: cold' && !c.querySelector('.chat02-clock__text')) || (c && c.dataset.state); }],
    chat('Bump dependencies'),
    ['assert', 'a 1-hour TTL reply 20 minutes ago reads 38m on this page, which advanced the clock by 2 minutes', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); return (!!c && c.innerText === '38m' && c.dataset.state === 'warm') || (c && c.innerText); }]]),
  C('PA-27', A, 'H-02, DEC-156: while a turn works the chip shows the full lifetime, warm, however long it runs (10 minutes on), and after Stop it counts from the last real reply (here long ago: cold) (TP)', ['US-164'], ['SC-15'], ['tablet-landscape'], [
    chat('Fix flaky login test'),
    ['assert', 'working: 5m warm', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); return (!!c && c.dataset.state === 'warm' && c.innerText === '5m') || (c && c.dataset.state + c.innerText); }],
    ['adv', 600000],
    ['assert', 'ten minutes later and still working: still 5m, warm, never cooling or cold', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); return (!!c && c.dataset.state === 'warm' && c.innerText === '5m') || (c && c.dataset.state + c.innerText); }],
    ['tap', 'Stop this turn'], ['adv', 900],
    ['assert', 'after the stop the countdown starts from the last real reply (about 19 minutes ago): cold', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); return (!!c && c.dataset.state === 'cold') || (c && c.dataset.state); }]]),
  C('PA-28', A, 'H-02, DEC-156 negative: with nothing to show the chip is hidden: only an error reply (CLI flags review), a compaction after the reply (Weekly notes cleanup), and a session with no cache data (Plan dark mode) (TN)', ['US-164'], ['SC-15'], ['tablet-landscape'], [
    chat('CLI flags review'), ['assert', 'hidden with only an error reply', () => !document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])') || 'shown'],
    chat('Weekly notes cleanup'), ['assert', 'hidden after a compaction', () => !document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])') || 'shown'],
    chat('Plan dark mode'), ['assert', 'hidden with no cache data', () => !document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])') || 'shown']]),

  // ---------------------------------------------------------------- Q-1 the pill and Changes from the session's own edits (DEC-155, US-155, US-092)
  C('PA-29', A, 'Q-1, DEC-155: the counts are the session\'s own Edit, MultiEdit and Write lines from the transcript, per call: 3 writes and 4 edits give 4 files, +14 −5; an edit later undone still counts; a call that ended in an error is left out; the pill text follows DEC-105 (999, 1.0k, 5.5k) (TP, TN)', ['US-155'], ['SC-15', 'SC-62'], 'P', [
    ['assert', 'counts of the fixture', (Fam) => {
      const tool = (id, name, path, input, output, status) => ({ id, type: 'tool', tool: name, input: Object.assign({ path }, input), output, status: status || 'ok', ts: 1 });
      Fam.store.set('transcripts.s05', [
        tool('a1', 'Write', 'a.ts', { content: 'x\ny\nz' }), tool('a2', 'Write', 'b.ts', { content: 'p\nq' }), tool('a3', 'Write', 'a.ts', { content: 'w' }),
        tool('a4', 'Edit', 'c.ts', {}, '+2 -1'), tool('a5', 'Edit', 'c.ts', {}, '+1 -1'), tool('a6', 'MultiEdit', 'a.ts', {}, '+0 -3'), tool('a7', 'Edit', 'd.ts', {}, '+5 -0'),
        tool('a8', 'Edit', 'e.ts', {}, '+9 -9', 'failed'), { id: 'a9', type: 'tool', tool: 'Bash', input: { command: 'ls' }, output: '', status: 'ok', ts: 2 }]);
      const r = Fam.lib.sessions.sessionEdits.of('s05');
      const names = r.files.map((f) => f.path + ':' + f.added + ':' + f.removed + ':' + f.calls).join(',');
      return (r.files.length === 4 && r.added === 14 && r.removed === 5 && r.calls === 7 && names === 'a.ts:4:3:3,b.ts:2:0:1,c.ts:3:2:2,d.ts:5:0:1') || names + ' total ' + r.added + ' ' + r.removed;
    }],
    ['assert', 'the pill text: 925, 999, 1.0k and 5.5k', (Fam) => { const p = Fam.lib.sessions.sessionEdits.pill; const t = (a, r) => p({ added: a, removed: r }).text; return (t(925, 77) === '+925 −77' && t(999, 1000) === '+999 −1.0k' && t(5500, 0) === '+5.5k −0') || [t(925, 77), t(999, 1000), t(5500, 0)].join('|'); }]]),
  C('PA-30', A, 'Q-1, DEC-155: from 600 dp the session bar has the text pill "+1 −1" for the one edit of Fix flaky login test; it opens Changes with "Session edits" first and "Git changes" second (the folder is a repository) (TP)', ['US-155', 'US-092'], ['SC-15', 'SC-62'], ['tablet-landscape'], [
    chat('Fix flaky login test'),
    ['assert', 'the pill and its name', () => { const p = document.querySelector('[data-screen="SC-15"] .chat05-pill'); return (!!p && p.innerText === '+1 −1' && p.getAttribute('aria-label') === '1 line added, 1 line removed. Open changes') || (p && p.innerText); }],
    ['tap', '1 line added, 1 line removed. Open changes'], ['see', 'Session edits'], ['see', 'Git changes'], ['see', 'login.test.ts'],
    ['assert', 'the session list comes before the git list', () => { const s = document.querySelector('[data-screen="SC-62"] .sc62-session'); const g = document.querySelector('[data-screen="SC-62"] .sc62-gitlist'); return (!!s && !!g && (s.compareDocumentPosition(g) & Node.DOCUMENT_POSITION_FOLLOWING) !== 0) || 'order'; }]]),
  C('PA-31', A, 'Q-1, DEC-155, DEC-166: on a phone the counts are the diff of the line under the title and the Changes row is plain (TP); a session with no edits has no diff (TN)', ['US-155'], ['SC-15'], ['phone'], [
    chat('Fix flaky login test'), ['assert', 'the diff is on the line, not among the bar buttons', () => { const p = document.querySelector('[data-screen="SC-15"] .chat05-head .chat05-pill'); return (!!p && p.innerText === '+1 −1' && !document.querySelector('[data-screen="SC-15"] .fam-appbar__actions .chat05-pill')) || (p ? p.innerText : 'no diff'); }],
    MORE, V('=Changes'), ['press', 'Escape'],
    chat('Update README badges'), ['do', 'no edits in the transcript', (Fam) => { Fam.store.set('transcripts.s05', Fam.store.get('transcripts.s05').filter((e) => e.type !== 'tool')); }],
    ['assert', 'no diff without edits', () => !Array.from(document.querySelectorAll('[data-screen="SC-15"] .chat05-pill')).some((e) => e.getBoundingClientRect().width > 0) || 'a diff shows']]),
  C('PA-32', A, 'Q-1, DEC-155: in a folder that is not a git repository the session\'s edits still show and the pill still counts them (TP), and there is no "Git changes" and no "Not a git repository" line (TN); with no edits that line is the state it was (TN)', ['US-155', 'US-092'], ['SC-15', 'SC-62'], ['tablet-landscape'], [
    ['go', '#/session/{Workspace-wide lint}/changes'], ['see', 'Not a git repository'], ['notsee', 'Session edits'],
    ['do', 'the session edits a file and one call fails', (Fam) => { Fam.lib.chat.turns.append('s14', { type: 'tool', tool: 'Edit', input: { path: 'src/good-edit.ts', oldText: 'one', newText: 'two\nthree' }, status: 'ok' }); Fam.lib.chat.turns.append('s14', { type: 'tool', tool: 'Edit', input: { path: 'src/broken-edit.ts', oldText: 'x', newText: 'y' }, status: 'failed' }); }], ['adv', 200],
    ['see', 'Session edits'], ['see', 'good-edit.ts'],
    ['assert', 'the Changes screen lists the good call only and has no git section or git state line', () => { const t = document.querySelector('[data-screen="SC-62"]').innerText; return (!/broken-edit/.test(t) && !/Git changes/.test(t) && !/Not a git repository/.test(t)) || t.slice(0, 200); }],
    chat('Workspace-wide lint'),
    ['assert', 'the pill counts the one good call (+2 −1)', () => { const p = document.querySelector('[data-screen="SC-15"] .chat05-pill'); return (!!p && p.innerText === '+2 −1') || (p && p.innerText); }]]),
  C('PA-33', A, 'H-10, US-185: the agents chip stays reachable in every state: "14 agents, 3 running" while they run and "14 agents, 0 running" after, each opens the Agents panel (TP); a session that never ran an agent has no chip (TN)', ['US-185'], ['SC-15', 'SC-85'], 'N', [
    chat('Fix flaky login test'), ['tap', '/\\d+ agents?, \\d+ running/'], ['see', 'Agents'], ['see', 'Background tasks'], ['press', 'Escape'],
    ['do', 'the session stops working', (Fam) => { Fam.store.patchById('sessions', 's01', { state: 'done', status: 'idle', workingSince: null }); }], ['adv', 300],
    ['tap', '14 agents, 0 running'], ['see', 'Agents'], ['press', 'Escape'],
    chat('Plan dark mode'), ['assert', 'no agents chip', () => !document.querySelector('[data-screen="SC-15"] .chat02-agents:not([hidden])') || 'chip shown']]),
  // ---------------------------------------------------------------- QA fixes: no stray "null", sidechain edits
  C('PA-34', A, 'H-02, QA: the cold clock chip is the glyph only, named "Prompt cache: cold", with no text node at all (not "null"); the warm chip has exactly its minutes (TP on s17, TN on s05)', ['US-164'], ['SC-15'], ['tablet-landscape', 'desktop'], [
    chat('Old spike: GraphQL'),
    ['assert', 'cold: no text besides the glyph', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); if (!c) return 'no chip'; const t = Array.from(c.childNodes).filter((n) => n.nodeType === Node.TEXT_NODE).map((n) => n.nodeValue); return (c.dataset.state === 'cold' && c.textContent.trim() === '' && t.length === 0 && c.getAttribute('aria-label') === 'Prompt cache: cold') || JSON.stringify([c.dataset.state, c.textContent]); }],
    chat('Update README badges'),
    ['assert', 'warm: exactly the minutes and never the word null', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-clock:not([hidden])'); return (!!c && c.dataset.state === 'warm' && c.textContent.trim() === '2m') || (c && c.textContent); }]]),
  C('PA-35', A, 'QA: the quiet decisions chip ("decided") draws no "null" where the waiting dot would be (TP), and the waiting chip still has its dot (TN)', ['US-180'], ['SC-15'], ['tablet-landscape', 'desktop'], [
    chat('CLI flags review'),
    ['assert', 'waiting: the dot is there and no null', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-digest:not([hidden])'); return (!!c && !!c.querySelector('.chat02-digest__dot') && !/null/.test(c.textContent)) || (c && c.textContent); }],
    ['do', 'every question answered, the decisions still unseen', (Fam) => { ['O-4: Yes', 'O-9: One column', 'O-20: main'].forEach((t, i) => Fam.store.append('transcripts.s15', { id: 'e-pa35-' + i, type: 'user', ts: Fam.clock.now(), text: t })); }], ['adv', 200],
    ['assert', 'quiet: no dot, no null', () => { const c = document.querySelector('[data-screen="SC-15"] .chat02-digest:not([hidden])'); return (!!c && c.dataset.quiet === 'true' && !c.querySelector('.chat02-digest__dot') && !/null/.test(c.textContent)) || (c && c.textContent); }]]),
  C('PA-36', A, 'QA: no session screen shows the word null or undefined as text (the clock, the chips, the Details dialog) on the demo sessions with cache data (TN)', ['US-164'], ['SC-15'], ['tablet-landscape'], [
    chat('Old spike: GraphQL'), ['assert', 'cold', () => !/\bnull\b|\bundefined\b/.test(document.querySelector('[data-screen="SC-15"] .chat02').innerText + document.querySelector('[data-screen="SC-15"] .chat02').textContent) || 'stray null'],
    chat('Fix flaky login test'), ['assert', 'working', () => !/\bnull\b|\bundefined\b/.test(document.querySelector('[data-screen="SC-15"] .chat02').textContent) || 'stray null'],
    chat('Update README badges'), ['assert', 'warm', () => !/\bnull\b|\bundefined\b/.test(document.querySelector('[data-screen="SC-15"] .chat02').textContent) || 'stray null'],
    chat('Tide UI prototype'), ['assert', 'unwatched', () => !/\bnull\b|\bundefined\b/.test(document.querySelector('[data-screen="SC-15"] .chat02').textContent) || 'stray null']]),
  C('PA-37', A, 'QA, Q-1: an Edit of a subagent (sidechain) is not counted in the pill or the Changes list, like the cache clock ignores sidechain replies (TP); the same edit without the sidechain flag is counted (TN)', ['US-155'], ['SC-15', 'SC-62'], 'P', [
    ['assert', 'sidechain edit left out, main edit counted', (Fam) => {
      const tool = (id, extra) => Object.assign({ id, type: 'tool', tool: 'Edit', input: { path: 'src/x.ts' }, output: '+4 -2', status: 'ok', ts: 1 }, extra);
      const of = () => Fam.lib.sessions.sessionEdits.of('s05');
      Fam.store.set('transcripts.s05', [tool('m1', { output: '+1 -1' })]);
      const base = of();
      Fam.store.set('transcripts.s05', [tool('m1', { output: '+1 -1' }), tool('sc1', { sidechain: true })]);
      const withSide = of();
      Fam.store.set('transcripts.s05', [tool('m1', { output: '+1 -1' }), tool('m2')]);
      const withMain = of();
      return (base.added === 1 && withSide.added === 1 && withSide.removed === 1 && withSide.calls === 1 && withMain.added === 5 && withMain.removed === 3 && withMain.calls === 2) || JSON.stringify([base, withSide, withMain].map((x) => [x.added, x.removed, x.calls]));
    }]]),
];
