'use strict';
// Owner request 2026-12-22 (via familiar-vscode): the decision digest (SPEC SC-15 "Decision digest", SC-102; DEC-152..DEC-154; US-177..US-182; libs system-17/18).
// Each check has a positive and a negative run. Step functions are serialised into the page: no closure over this file; data goes in the step's 4th element.
const { C } = require('../c.js');
const A = 'chat';
const CORE = ['phone', 'fold-book', 'tablet-landscape'];
const CLI = 'CLI flags review';
const DOCS = 'Docs sweep';
const WAITING = 'Add rate limiter';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];

// Probes read the DOM and the store the way a user's eyes and the transcript do.
const DG = ['do', 'install the digest probes', () => {
  window.__dg = {
    sheet: () => document.querySelector('[data-screen="SC-102"]'),
    scope: () => window.__dg.sheet() || document,
    btn: (key, text) => Array.from(window.__dg.scope().querySelectorAll('.dig-row[data-key="' + key + '"] button.dig-opt')).find((b) => b.querySelector('.dig-opt__label').innerText.trim() === text),
    row: (key) => window.__dg.scope().querySelector('.dig-row[data-key="' + key + '"]'),
    users: (sid) => Fam.store.get('transcripts.' + sid).filter((e) => e.type === 'user').map((e) => e.text),
    draft: (sid) => Fam.store.get('ui.drafts.' + sid) || '',
    chip: () => document.querySelector('.chat02-digest'),
    field: () => document.querySelector('textarea.chat02-field'),
    reply: (sid, block, lead) => Fam.lib.chat.turns.append(sid, { type: 'assistant', text: (lead || 'A reply.') + '\n\n```familiar-digest\n' + JSON.stringify(block) + '\n```' }),
  };
}];
const SENT = (sid, want, title) => ['assert', title || ('the last prompt in the transcript is exactly ' + JSON.stringify(want)), (Fam, a) => { const u = window.__dg.users(a.sid); return u[u.length - 1] === a.want || JSON.stringify(u.slice(-2)); }, { sid, want }];
const NOT_SENT = (sid, text, title) => ['assert', title || ('nothing was sent: no prompt equals ' + JSON.stringify(text)), (Fam, a) => !window.__dg.users(a.sid).includes(a.text) || 'sent: ' + a.text, { sid, text }];
const DRAFT = (sid, want, title) => ['assert', title || ('the composer holds exactly ' + JSON.stringify(want)), (Fam, a) => window.__dg.draft(a.sid) === a.want || JSON.stringify(window.__dg.draft(a.sid)), { sid, want }];
const OPT = (text, sends) => 'button:' + text + (sends ? '. Sends ' + sends : '');
const CLICK = (key, text, title) => ['do', title || ('click option "' + text + '" of ' + key), (Fam, a) => { window.__dg.btn(a.key, a.text).click(); }, { key, text }];
const OPEN_SHEET = ['do', 'open the Decisions sheet from the chip', () => { window.__dg.chip().click(); }];
const SHEET_UP = ['assert', 'the Decisions sheet is open', () => !!window.__dg.sheet() || 'no sheet'];
const SEED_O4 = ['do', 'add a digest reply with one question to the session', (Fam, a) => { window.__dg.reply(a.sid, { v: 1, items: [{ kind: 'question', id: 'O-77', text: 'Pick one', options: [{ label: 'Alpha', recommended: true }, { label: 'Beta' }] }] }, 'Seeded.'); }, { sid: 's02' }];

module.exports = [
  C('DG-1', A, 'Owner request 2026-12-22 (via familiar-vscode): a reply with a familiar-digest block shows rows instead of the fence (the text around it stays, the block is never shown as code); a reply with a numbered "Decided for you" list gets a card of decided items tagged "Read from text" and never a question button', ['US-177'], ['SC-15'], CORE, [
    chat(CLI), DG, ['see', 'Which layout for the --help output?'], ['see', 'Use Mermaid for the flag diagrams'], ['see', 'Evidence: CLAUDE.md:42'],
    ['assert', 'the fence is gone: no code block holds the tag or the JSON', () => !Array.from(document.querySelectorAll('pre,code')).some((e) => /familiar-digest|"kind"/.test(e.textContent)) || 'a code block shows the block'],
    ['assert', 'the text before and after the block stays', () => /I finished the flag audit/.test(document.body.innerText) && /The full diff is in the Changes tab/.test(document.body.innerText) || 'text missing'],
    ['assert', 'a question row has option buttons; the decided rows have none', () => !!window.__dg.btn('q:O-4', 'Yes') && !window.__dg.row('d:12').querySelector('button.dig-opt') || 'wrong controls'],
    chat(DOCS), DG, ['see', 'Read from text'], ['see', 'Moved the install steps into README.md'],
    ['assert', 'three decided rows tagged "Read from text" and not one answer button (a question is never read from prose)', () => document.querySelectorAll('.dig-tag').length === 3 && document.querySelectorAll('.dig-opt').length === 0 || (document.querySelectorAll('.dig-tag').length + ' tags, ' + document.querySelectorAll('.dig-opt').length + ' buttons')],
    ['assert', 'the numbered list stays readable in the reply text', () => /Renamed docs\/old to docs\/archive/.test(document.body.innerText) || 'list text missing']]),
  C('DG-2', A, 'DEC-152: a tap on an option sends exactly "{id}: {label}" as a visible user message, built from the visible fields; a tap on Seen or on a decided row sends nothing', ['US-178'], ['SC-15'], CORE, [
    chat(CLI), DG, NOT_SENT('s15', 'O-4: Yes'),
    ['tap', OPT('Yes, recommended', 'O-4: Yes')], SENT('s15', 'O-4: Yes'), ['see', 'Answered: Yes'],
    ['assert', 'the message is a plain prompt: no biometric sheet and no card was raised', () => !document.querySelector('[data-screen="SC-73"]') || 'a biometric sheet opened'],
    ['assert', 'the row collapsed to one line and the question has no buttons left', () => !window.__dg.row('q:O-4').querySelector('button.dig-opt') || 'buttons remain'],
    ['do', 'tap Seen on decision 13', () => { window.__dg.row('d:13').querySelector('button.dig-btn').click(); }],
    ['assert', 'Seen sent nothing (the last prompt is still the answer)', () => { const u = window.__dg.users('s15'); return u[u.length - 1] === 'O-4: Yes' || u[u.length - 1]; }]]),
  C('DG-3', A, 'DEC-152: a long press puts the text in the composer as a draft and sends nothing; a press shows the exact string and sliding off the button cancels; a short tap afterwards still sends', ['US-178'], ['SC-15'], 'P', [
    chat(CLI), DG, ['hold', OPT('No', 'O-4: No')],
    DRAFT('s15', 'O-4: No'), NOT_SENT('s15', 'O-4: No'),
    ['assert', 'focus is in the message box', () => document.activeElement === window.__dg.field() || document.activeElement.className],
    ['assert', 'the row is still open: a draft answers nothing', () => window.__dg.row('q:O-4').dataset.state === 'open' || window.__dg.row('q:O-4').dataset.state],
    ['do', 'clear the box', (Fam) => { Fam.store.set('ui.drafts.s15', ''); }],
    ['tap', OPT('Yes, recommended', 'O-4: Yes')], SENT('s15', 'O-4: Yes', 'a plain tap after the long press sends')]),
  C('DG-19', A, 'DEC-152: pressing an option shows the exact string above it ("Sends" and the text) after 150 ms; sliding off the button before release cancels: nothing is sent or drafted', ['US-178'], ['SC-15'], 'P', [
    chat(CLI), DG,
    ['do', 'press the "No" button of O-4 and keep it down', () => { const b = window.__dg.btn('q:O-4', 'No'); b.scrollIntoView({ block: 'center' }); const r = b.getBoundingClientRect(); window.__pt = { x: r.left + 6, y: r.top + 6, b }; b.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, pointerType: 'touch', clientX: r.left + 6, clientY: r.top + 6, button: 0 })); }],
    ['assert', 'the bubble names the route and shows exactly "O-4: No"', () => { const p = window.__pt.b.parentElement.querySelector('.dig-preview'); return (!p.hidden && /Sends/.test(p.innerText) && p.querySelector('.dig-preview__text').textContent === 'O-4: No') || (p.hidden ? 'hidden' : p.innerText); }, null, { timeout: 1500 }],
    ['do', 'slide off the button and release', () => { const t = window.__pt; t.b.dispatchEvent(new PointerEvent('pointermove', { bubbles: true, pointerType: 'touch', clientX: t.x, clientY: t.y - 120 })); t.b.dispatchEvent(new PointerEvent('pointerup', { bubbles: true, pointerType: 'touch', clientX: t.x, clientY: t.y - 120 })); }],
    ['assert', 'the bubble is gone', () => window.__pt.b.parentElement.querySelector('.dig-preview').hidden || 'still shown'],
    NOT_SENT('s15', 'O-4: No'), DRAFT('s15', '', 'nothing was put in the composer')]),
  C('DG-4', A, 'DEC-152: an option with control, bidi or zero-width characters is shown with visible <U+...> chips, is not a button and is never marked Recommended (also when the assistant marked it); the other options and a safe recommended option keep working', ['US-177', 'US-178'], ['SC-15'], CORE, [
    chat(CLI), DG, ['see', '<U+200B>'], ['see', '<U+202E>'], ['see', 'Use "Something else…"'],
    ['assert', 'no button carries a hidden-character label; "main" is a button', () => !Array.from(document.querySelectorAll('button.dig-opt')).some((b) => /​|‮|U\+200B|U\+202E/.test(b.textContent)) && !!window.__dg.btn('q:O-20', 'main') || 'wrong'],
    ['assert', 'no option of O-20 is marked Recommended, though the assistant marked the hidden one', () => !window.__dg.row('q:O-20').querySelector('[data-recommended="true"]') && !/Recommended/.test(window.__dg.row('q:O-20').innerText) || 'a recommended mark'],
    ['assert', 'the safe recommended option of O-9 is marked and says "Recommended"', () => /Recommended/.test(window.__dg.btn('q:O-9', 'Two columns').closest('.dig-optwrap').innerText) || 'no mark'],
    ['assert', 'the question text shows its hidden character', () => /Release to which branch\?<U\+200B>/.test(window.__dg.row('q:O-20').innerText) || window.__dg.row('q:O-20').innerText.slice(0, 80)],
    ['assert', 'the send path refuses an unsafe option even when asked directly', () => { const d = Fam.lib.system.digest; const r = d.rowsOf('s15').rows.find((x) => x.key === 'q:O-20'); const out = d.act('s15', { key: 'q:O-20', option: 0, rev: r.rev, gesture: 'tap' }); return (out.action === 'refused' && out.kind === 'unsafe' && d.answerText(r, 0) === undefined && d.answerText(r, 1) === 'O-20: main') || JSON.stringify(out); }]]),
  C('DG-5', A, 'DEC-152, US-181: while a card waits for the answer a digest tap is refused (nothing sent, the reason shows once at the top, buttons are aria-disabled); the box still takes a long press; a session that is not waiting still sends', ['US-181'], ['SC-15'], 'P', [
    chat(WAITING), DG, SEED_O4,
    ['assert', 'the card shows the question', () => !!window.__dg.btn('q:O-77', 'Alpha') || 'no row'],
    ['assert', 'the buttons are aria-disabled and the reason line shows', () => window.__dg.btn('q:O-77', 'Alpha').getAttribute('aria-disabled') === 'true' && /A card is waiting for your answer/.test(document.querySelector('.dig-gate').innerText) || 'not disabled'],
    CLICK('q:O-77', 'Alpha'), NOT_SENT('s02', 'O-77: Alpha'), ['see', 'A card is waiting for your answer'],
    ['hold', OPT('Beta', 'O-77: Beta')], DRAFT('s02', 'O-77: Beta', 'a long press still puts it in the composer'), NOT_SENT('s02', 'O-77: Beta'),
    chat(CLI), DG, ['tap', OPT('Yes, recommended', 'O-4: Yes')], SENT('s15', 'O-4: Yes', 'in a session that does not wait, the same tap sends')]),
  C('DG-6', A, 'DEC-152: in bypass permissions mode a tap puts the text in the composer as a draft instead of sending (no approval card could stand between a misleading label and an action); in the default mode it sends', ['US-181'], ['SC-15'], 'P', [
    chat(CLI), DG,
    ['do', 'switch the session to bypass permissions', (Fam) => { Fam.lib.chat.composer.setComposerMeta('s15', { modeId: 'bypassPermissions', mode: 'Bypass permissions' }); }],
    ['assert', 'the reason line says the answer goes to the box', () => /Bypass permissions is on/.test(document.querySelector('.dig-gate').innerText) || 'no line', null, { timeout: 1500 }],
    ['tap', OPT('Yes, recommended')], DRAFT('s15', 'O-4: Yes'), NOT_SENT('s15', 'O-4: Yes'),
    ['do', 'clear the box and back to the default mode', (Fam) => { Fam.store.set('ui.drafts.s15', ''); Fam.lib.chat.composer.setComposerMeta('s15', { modeId: 'default', mode: 'Default' }); }],
    ['tap', OPT('Yes, recommended')], SENT('s15', 'O-4: Yes', 'in the default mode the same tap sends')]),
  C('DG-7', A, 'DEC-152: a tap on an older revision sends nothing, says "This changed. Review it again." and the rows show the newer revision; a tap on the newer row sends exactly once', ['US-178'], ['SC-102', 'SC-15'], 'P', [
    chat(CLI), DG, OPEN_SHEET, SHEET_UP,
    ['do', 'keep a reference to the old "Yes" button of O-4', () => { window.__old = window.__dg.btn('q:O-4', 'Yes'); }],
    ['do', 'the assistant asks O-4 again with a different text', () => { window.__dg.reply('s15', { v: 1, items: [{ kind: 'question', id: 'O-4', text: 'Allow a hook that runs lint instead?', options: [{ label: 'Yes' }, { label: 'No' }] }] }, 'Changed my mind.'); }],
    ['see', '1 new. Show'], ['assert', 'the old row is replaced in place: "Replaced by a newer version"', () => /Replaced by a newer version/.test(window.__dg.row('q:O-4').innerText) || window.__dg.row('q:O-4').innerText],
    ['do', 'tap the OLD button', () => { window.__old.click(); }],
    ['see', 'This changed. Review it again.'], NOT_SENT('s15', 'O-4: Yes', 'the stale tap sent nothing'),
    ['assert', 'the stale tap refreshed the rows: the bar is gone and the newer text is shown', () => document.querySelector('.dig-newbar').hidden && /Allow a hook that runs lint instead\?/.test(window.__dg.sheet().innerText) || 'not refreshed'],
    ['do', 'tap the NEW "Yes"', () => { window.__dg.btn('q:O-4', 'Yes').click(); }], SENT('s15', 'O-4: Yes', 'the tap on the current row sent'),
    ['assert', 'exactly one prompt was sent', () => window.__dg.users('s15').filter((t) => t === 'O-4: Yes').length === 1 || 'sent more than once']]),
  C('DG-8', A, 'DEC-153: the chip shows the waiting count ("3", name "3 decisions waiting. Open the list"), goes down when one is answered, is quiet with "decided" when only unseen decisions stand, and is hidden at 0 and 0; the Command menu row "Decisions" opens an empty state when nothing exists', ['US-180'], ['SC-15', 'SC-22', 'SC-102'], CORE, [
    chat(CLI), DG, ['assert', 'the chip reads 3 and is named', () => { const c = window.__dg.chip(); return (!c.hidden && /3/.test(c.innerText) && c.getAttribute('aria-label') === '3 decisions waiting. Open the list') || (c.getAttribute('aria-label')); }],
    ['tap', OPT('Yes, recommended', 'O-4: Yes')], ['assert', 'the count went down to 2', () => window.__dg.chip().getAttribute('aria-label') === '2 decisions waiting. Open the list' || window.__dg.chip().getAttribute('aria-label')],
    ['do', 'answer the other two questions and mark the decisions Seen', (Fam) => { Fam.store.append('transcripts.s15', { id: 'e-x1', type: 'user', ts: Fam.clock.now(), text: 'O-9: One column' }); Fam.store.append('transcripts.s15', { id: 'e-x2', type: 'user', ts: Fam.clock.now(), text: 'O-20: main' }); }],
    ['assert', 'only decisions stand: the chip is quiet and says decided', () => { const c = window.__dg.chip(); return (c.dataset.quiet === 'true' && c.getAttribute('aria-label') === '2 decisions decided. Open the list') || c.getAttribute('aria-label'); }],
    ['do', 'mark both decisions Seen', (Fam) => { const r = Fam.lib.system.digest.rowsOf('s15').rows.filter((x) => x.kind === 'decision'); r.forEach((x) => Fam.lib.system.digest.markSeen('s15', x.key, x.msg)); }],
    ['assert', 'the chip is hidden at 0 and 0', () => window.__dg.chip().hidden || 'visible'],
    ['do', 'open the Command menu', () => { document.querySelector('.chat02-btn--slash').click(); }], ['tap', 'Decisions'], SHEET_UP, ['see', 'Nothing waiting · 0 decided'],
    chat('Update README badges'), DG, ['assert', 'a session without a digest has no chip', () => window.__dg.chip().hidden || 'visible'],
    ['do', 'open the Command menu', () => { document.querySelector('.chat02-btn--slash').click(); }], ['tap', 'Decisions'], SHEET_UP, ['see', 'No decisions yet'], ['see', 'When the agent asks you something or decides for you, it appears here.']]),
  C('DG-9', A, 'DEC-153: while the sheet is open a new item is counted in an "N new. Show" bar and no row moves under the pointer; the bar inserts them; without a new item there is no bar', ['US-180'], ['SC-102'], 'P', [
    chat(CLI), DG, OPEN_SHEET, SHEET_UP,
    ['assert', 'no new-items bar yet', () => document.querySelector('.dig-newbar').hidden || 'bar shown'],
    ['do', 'remember the order and place of the rows', () => { window.__before = Array.from(window.__dg.sheet().querySelectorAll('.dig-row')).map((r) => r.dataset.key + '@' + Math.round(r.getBoundingClientRect().top)); }],
    ['do', 'a new question arrives', () => { window.__dg.reply('s15', { v: 1, items: [{ kind: 'question', id: 'O-31', text: 'A new question?', options: [{ label: 'Yes' }] }] }, 'One more.'); }],
    ['assert', 'the bar says "1 new. Show"', () => { const b = document.querySelector('.dig-newbar'); return (!b.hidden && b.textContent === '1 new. Show') || b.textContent; }],
    ['assert', 'every row is where it was and the new one is not inserted', () => { const now = Array.from(window.__dg.sheet().querySelectorAll('.dig-row')).map((r) => r.dataset.key + '@' + Math.round(r.getBoundingClientRect().top)); return (JSON.stringify(now) === JSON.stringify(window.__before) && !window.__dg.row('q:O-31')) || JSON.stringify(now); }],
    ['tap', 'button:=1 new. Show'], ['assert', 'the new row is in and the bar is gone', () => !!window.__dg.row('q:O-31') && document.querySelector('.dig-newbar').hidden || 'not inserted']]),
  C('DG-10', A, 'US-181: offline the option buttons are aria-disabled with the reason, a tap sends nothing and is never held in the offline queue, and a long press still puts the text in the composer; read-only: no box, both routes refuse with the reason', ['US-181'], ['SC-15'], 'P', [
    chat(CLI), DG, ['do', 'go offline', (Fam) => { Fam.store.set('ui.forceState', 'offline'); }], ['adv', 400],
    ['assert', 'the buttons are disabled and the reason names the computer', () => window.__dg.btn('q:O-4', 'Yes').getAttribute('aria-disabled') === 'true' && /Not connected to Studio desktop\. You can put the answer in the composer\./.test(document.querySelector('.dig-gate').innerText) || 'not disabled'],
    CLICK('q:O-4', 'Yes'), NOT_SENT('s15', 'O-4: Yes'),
    ['assert', 'nothing waits in the offline queue', (Fam) => (Fam.store.get('ui.queue.s15') || []).length === 0 || 'queued'],
    ['hold', OPT('No', 'O-4: No')], DRAFT('s15', 'O-4: No', 'offline, a long press puts it in the composer'),
    ['do', 'back online, then the session opens elsewhere (read-only)', (Fam) => { Fam.store.set('ui.forceState', 'auto'); Fam.store.set('ui.drafts.s15', ''); Fam.store.patchById('sessions', 's15', { attachedElsewhere: true }); }], ['adv', 400],
    ['assert', 'read-only: the reason shows and no box exists', () => /Read-only: attached in Terminal/.test(document.querySelector('.dig-gate').innerText) && window.__dg.field().offsetHeight === 0 || 'wrong'],
    ['do', 'ask for both routes directly', () => { const d = Fam.lib.system.digest; const r = d.rowsOf('s15').rows.find((x) => x.key === 'q:O-4'); window.__r = [d.act('s15', { key: 'q:O-4', option: 0, rev: r.rev, gesture: 'tap' }), d.act('s15', { key: 'q:O-4', option: 0, rev: r.rev, gesture: 'alt' })]; }],
    ['assert', 'both were refused and nothing was sent or drafted', () => window.__r.every((x) => x.action === 'refused') && !window.__dg.users('s15').includes('O-4: Yes') && window.__dg.draft('s15') === '' || JSON.stringify(window.__r)]]),
  C('DG-11', A, 'DEC-153: a digest item is not "Needs you": adding open questions to a session leaves the Needs you count, the sticky bar and the sidebar unchanged (a card that blocks the CLI does count)', ['US-181', 'US-180'], ['SC-09', 'SC-15'], 'P', [
    ['go', '#/inbox'], DG,
    ['do', 'read the Needs you count', () => { window.__n0 = /NEEDS YOU\s*\n?\s*(\d+)/i.exec(document.body.innerText)[1]; }],
    ['do', 'add three open questions to a session', (Fam) => { window.__dg.reply('s06', { v: 1, items: [1, 2, 3].map((i) => ({ kind: 'question', id: 'N-' + i, text: 'Q' + i, options: [{ label: 'a' }] })) }, 'Three questions.'); }],
    ['assert', 'the Needs you count is the same and the session is not listed in it', () => { const n = /NEEDS YOU\s*\n?\s*(\d+)/i.exec(document.body.innerText)[1]; return (n === window.__n0 && Fam.lib.system.digest.chip('s06').waiting === 3) || (n + ' vs ' + window.__n0); }],
    chat('Bump dependencies'), DG, ['assert', 'the session has no sticky "Needs you" bar though three questions wait', () => !document.querySelector('.chat08-needs:not([hidden])') || 'a Needs you bar'],
    chat(WAITING), DG, SEED_O4, ['assert', 'a card that blocks the CLI still counts: the session is waiting and the digest question is a separate thing', () => Fam.model.stateOf((Fam.store.get('sessions') || []).find((s) => s.id === 's02')) === 'waiting' || 'not waiting']]),
  C('DG-12', A, 'DEC-152: Undo is two steps: the tap puts exactly "undo #12" in the composer and sends nothing; Send in the composer sends it and the row reads "Undo requested"; a decision with undoable false has no Undo button', ['US-179'], ['SC-15', 'SC-102'], 'P', [
    chat(CLI), DG, OPEN_SHEET, SHEET_UP,
    ['assert', 'decision 12 has Undo and Seen; decision 13 has Seen only and its note', () => /Undo/.test(window.__dg.row('d:12').innerText) && !/Undo/.test(window.__dg.row('d:13').querySelector('.dig-actions').innerText) && /Nothing changed, so there is nothing to undo\./.test(window.__dg.row('d:13').innerText) || 'wrong controls'],
    ['do', 'tap Undo on decision 12', () => { window.__dg.row('d:12').querySelector('button.dig-btn').click(); }],
    DRAFT('s15', 'undo #12', 'step one: the composer holds exactly undo #12'), NOT_SENT('s15', 'undo #12', 'step one sent nothing'),
    ['assert', 'the sheet closed and focus is in the box', () => !window.__dg.sheet() && document.activeElement === window.__dg.field() || 'focus elsewhere'],
    ['tap', 'button:Send'], SENT('s15', 'undo #12', 'step two: Send sent it'),
    OPEN_SHEET, SHEET_UP, ['assert', 'the row reads "Undo requested"', () => window.__dg.row('d:12').dataset.state === 'undone' && /Undo requested/.test(window.__dg.row('d:12').innerText) || window.__dg.row('d:12').dataset.state]]),
  C('DG-23', A, 'DEC-152: Undo never joins a draft, because the sent text must be ONLY "undo #{n}": with a non-empty composer Undo is refused with "Send or clear your message first, then Undo.", the draft is left exactly as it was and nothing is written or sent; with an empty composer it gives exactly "undo #12"', ['US-179'], ['SC-15'], 'P', [
    chat(CLI), DG,
    ['do', 'type a half-written message', (Fam) => { Fam.store.set('ui.drafts.s15', 'keep me'); }], ['adv', 300],
    ['do', 'tap Undo on decision 12', () => { window.__dg.row('d:12').querySelector('button.dig-btn').click(); }],
    ['see', 'Send or clear your message first, then Undo.'],
    DRAFT('s15', 'keep me', 'the draft is untouched'), NOT_SENT('s15', 'undo #12'), NOT_SENT('s15', 'keep me\n\nundo #12'),
    ['do', 'clear the box and wait out the notice', (Fam) => { Fam.store.set('ui.drafts.s15', ''); }], ['adv', 6000],
    ['do', 'tap Undo again', () => { window.__dg.row('d:12').querySelector('button.dig-btn').click(); }],
    DRAFT('s15', 'undo #12', 'an empty composer gives exactly undo #12'), NOT_SENT('s15', 'undo #12')]),
  C('DG-24', A, 'DEC-152: a whitespace-only draft counts as empty and is REPLACED, so the composer holds exactly "undo #12" (Undo) or exactly the answer (long press); a draft with text ("x") is still refused by Undo and kept by a long press, which appends after a blank line', ['US-179', 'US-178'], ['SC-15'], 'P', [
    chat(CLI), DG,
    ['do', 'the box holds only blanks', (Fam) => { Fam.store.set('ui.drafts.s15', '   '); }], ['adv', 300],
    ['do', 'tap Undo on decision 12', () => { window.__dg.row('d:12').querySelector('button.dig-btn').click(); }],
    DRAFT('s15', 'undo #12', 'blanks replaced: the box holds exactly undo #12'),
    ['do', 'blanks again, then a long-press answer', (Fam) => { Fam.store.set('ui.drafts.s15', ' \n '); }], ['adv', 6000],
    ['hold', OPT('No', 'O-4: No')], DRAFT('s15', 'O-4: No', 'the long press also replaces blanks'),
    ['do', 'a draft with text, then Undo', (Fam) => { Fam.store.set('ui.drafts.s15', 'x'); }], ['adv', 6000],
    ['do', 'tap Undo', () => { window.__dg.row('d:12').querySelector('button.dig-btn').click(); }],
    DRAFT('s15', 'x', 'a draft of x is still refused by Undo and untouched'), ['see', 'Send or clear your message first, then Undo.']]),
  C('DG-14', A, 'DEC-152: Seen is local: it collapses the decision to a muted line and lowers the decided count, and sends nothing to the session', ['US-179'], ['SC-15', 'SC-102'], 'P', [
    chat(DOCS), DG, ['assert', 'the chip is quiet and says 3 decided', () => window.__dg.chip().getAttribute('aria-label') === '3 decisions decided. Open the list' || window.__dg.chip().getAttribute('aria-label')],
    ['do', 'tap Seen on decision 1', () => { window.__dg.row('d:1').querySelector('button.dig-btn:last-child').click(); }],
    ['assert', 'the row is one muted line "Seen" and the count is 2', () => window.__dg.row('d:1').dataset.state === 'seen' && window.__dg.chip().getAttribute('aria-label') === '2 decisions decided. Open the list' || window.__dg.row('d:1').dataset.state],
    ['assert', 'nothing was sent: the transcript holds no new prompt', () => window.__dg.users('s22').length === 1 || 'a prompt was sent'],
    ['assert', 'the Seen mark holds the key and the reply id only, never text', (Fam) => { const v = Fam.store.get('ui.digest.seen.s22'); return (Array.isArray(v) && v.length === 1 && v[0] === 'd:1|e-dg-f1') || JSON.stringify(v); }]]),
  C('DG-15', A, 'US-182: Settings has "Answer buttons send at once"; switched off, a tap puts the text in the composer and a long press sends it (the gestures swap); the default (on) is covered by DG-2 and DG-3', ['US-182'], ['SC-39', 'SC-15'], 'P', [
    ['go', '#/settings/sessions'], ['see', 'Answer buttons send at once'],
    ['do', 'switch the setting off', (Fam) => { Fam.lib.system.settings.set('settings.digestAnswerSends', false); }],
    chat(CLI), DG, ['assert', 'the one-time hint names the swapped gesture', () => /Touch and hold to send now/.test(document.body.innerText) || 'no hint'], ['tap', OPT('Yes, recommended')], DRAFT('s15', 'O-4: Yes', 'draft mode: a tap puts it in the composer'), NOT_SENT('s15', 'O-4: Yes'),
    ['do', 'clear the box', (Fam) => { Fam.store.set('ui.drafts.s15', ''); }],
    ['hold', OPT('No')], SENT('s15', 'O-4: No', 'draft mode: a long press sends'),
    ['assert', 'the hint is gone after the first use', () => !/Touch and hold to/.test(document.body.innerText) || 'hint still shown']]),
  C('DG-16', A, 'DEC-152: in Shell state a tap still sends and leaves the shell draft and the Shell state alone; putting text in the composer (long press, Undo, Something else) is refused with "Leave shell mode to put this in the box."', ['US-181'], ['SC-15'], 'P', [
    chat(CLI), DG, ['do', 'enter Shell with a half-typed command', (Fam) => { Fam.store.set('ui.shell.s15', true); Fam.store.set('ui.drafts.s15', 'ls -la'); }], ['adv', 300],
    ['hold', OPT('Two columns, recommended', 'O-9: Two columns')], ['see', 'Leave shell mode to put this in the box.'],
    DRAFT('s15', 'ls -la', 'the refused long press left the shell draft alone'),
    ['tap', OPT('No', 'O-4: No')], SENT('s15', 'O-4: No', 'a tap sends in Shell state'),
    ['assert', 'the Shell state and the shell draft are untouched', (Fam) => (Fam.store.get('ui.shell.s15') === true && window.__dg.draft('s15') === 'ls -la') || window.__dg.draft('s15')]]),
  C('DG-17', A, 'DEC-152: a label that holds an @ mention, a newline, a leading ! or / or is longer than 200 characters goes only through the draft route, whatever the gesture, and the button says so; a plain label of the same question still sends', ['US-178'], ['SC-15'], 'P', [
    chat(CLI), DG, ['see', 'Opens in the box first'],
    ['tap', OPT('Table, as written in @docs/help-layout.md')],
    DRAFT('s15', 'O-9: Table, as written in @docs/help-layout.md', 'a tap puts the mention in the box'), NOT_SENT('s15', 'O-9: Table, as written in @docs/help-layout.md'),
    ['assert', 'the review rule holds for each trigger (pure)', () => { const d = Fam.lib.system.digest; return [['a @b', true], ['mail a@b.c', false], ['one\ntwo', true], ['/clear', true], ['!rm', true], ['x'.repeat(200), false], ['x'.repeat(201), true], ['plain', false]].every(([t, want]) => d.needsReview(t) === want) || 'wrong'; }],
    ['do', 'clear the box', (Fam) => { Fam.store.set('ui.drafts.s15', ''); }],
    ['tap', OPT('One column', 'O-9: One column')], SENT('s15', 'O-9: One column', 'a plain label sends')]),
  C('DG-18', A, 'DEC-153: the footer overflow order is clock, model, ring, mode word, chip, "/": when the chip has moved into the composer menu the menu row reads "Decisions · 3 waiting" and the menu button carries the dot; when it fits, the chip stays', ['US-180'], ['SC-15'], ['phone', 'phone:fs2'], [
    chat(CLI), DG, ['adv', 300],
    ['assert', 'the order is respected: a later item is never moved before an earlier one', () => {
      const f = document.querySelector('.chat02-footer'); const moved = (sel) => { const e = f.querySelector(sel); return !!e && !e.hidden && e.dataset.overflow === 'true'; };
      const order = ['.chat02-clock', '.chat02-model', '.chat02-btn--ring', '.chat02-digest', '.chat02-btn--slash'];
      const flags = order.map((s) => (f.querySelector(s) && !f.querySelector(s).hidden ? moved(s) : null)).filter((x) => x !== null);
      const firstFalse = flags.indexOf(false); return firstFalse < 0 || flags.slice(firstFalse).every((x) => x === false) || JSON.stringify(flags);
    }],
    ['assert', 'a chip that moved shows as a menu row and the dot on the menu button; a chip that stayed is visible', () => {
      const f = document.querySelector('.chat02-footer'); const chip = f.querySelector('.chat02-digest'); const more = f.querySelector('.chat02-btn--more');
      if (chip.dataset.overflow !== 'true') return chip.offsetWidth > 0 || 'chip not visible';
      more.click(); const ok = /Decisions · 3 waiting/.test(document.body.innerText) && more.dataset.dot === 'true'; document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true })); return ok || 'no row or dot';
    }]]),
  C('DG-20', A, 'DEC-153: the sheet is a bottom sheet on compact and medium windows and a centred modal from 840 dp; it never sits across a hinge; Esc closes it and returns the focus to the chip', ['US-180'], ['SC-102'], ['phone', 'tablet-landscape', 'fold-book', 'fold-tabletop'], [
    chat(CLI), DG, ['do', 'focus the chip and open the sheet', () => { window.__dg.chip().focus(); window.__dg.chip().click(); }], SHEET_UP,
    ['assert', 'the presentation follows the size class', (Fam) => { const want = Fam.layout.get().width >= Fam.config.breakpoints.expanded ? 'dialog' : 'bottom-sheet'; return window.__dg.sheet().dataset.presentation === want || (window.__dg.sheet().dataset.presentation + ' vs ' + want); }],
    ['assert', 'a title, a summary and three sections are there', () => /Decisions/.test(window.__dg.sheet().innerText) && /3 decisions waiting · 2 decided/.test(window.__dg.sheet().innerText) && window.__dg.sheet().querySelectorAll('.dig-section:not([hidden])').length === 3 || 'content'],
    ['press', 'Escape'], ['assert', 'closed, focus back on the chip', () => !window.__dg.sheet() && document.activeElement === window.__dg.chip() || document.activeElement.className]]),
  C('DG-13', A, 'DEC-151 and US-176 still hold with the chip and a digest-heavy reply: at the end of the scroll the last line is fully visible above the composer (floating layout rule R3), and no horizontal overflow', ['US-176', 'US-178'], ['SC-15'], ['phone', 'fold-book', 'tablet-landscape', 'fold-tabletop', 'phone:fs2'], [
    chat(CLI), DG,
    ['do', 'a digest-heavy reply: 12 questions of 6 options each, with long labels', () => { window.__dg.reply('s15', { v: 1, items: Array.from({ length: 12 }, (_, i) => ({ kind: 'question', id: 'H-' + i, text: 'Heavy question ' + i + ' with a long text that wraps over several lines on a narrow screen, to make the card tall.', options: Array.from({ length: 6 }, (_, j) => ({ label: 'Option ' + j + ' with a somewhat longer label', recommended: j === 0 })) })) }, 'Lots of questions.'); }],
    ['do', 'scroll the transcript to its end and measure the first painted frame', () => {
      const scr = Array.from(document.querySelectorAll('[data-screen="SC-15"]')).find((s) => s.querySelector(':scope > .fam-body').offsetHeight > 0);
      const sc = scr.querySelector(':scope > .fam-body'); window.__fl = { m: null };
      sc.scrollTop = sc.scrollHeight;
      requestAnimationFrame(() => requestAnimationFrame(() => {
        const dock = scr.querySelector(':scope > .fam-dock'); const list = sc.querySelector('.fam-tx-list');
        const items = Array.from(list.querySelectorAll(':scope > .fam-tx-item')).filter((e) => !e.hidden && e.offsetHeight > 0);
        const last = items[items.length - 1]; const view = sc.getBoundingClientRect();
        const floor = dock.offsetHeight > 0 ? Math.min(dock.getBoundingClientRect().top, view.bottom) : view.bottom;
        window.__fl.m = { lastGap: floor - last.getBoundingClientRect().bottom, over: sc.scrollWidth - sc.clientWidth, chip: !!document.querySelector('.chat02-digest') && !document.querySelector('.chat02-digest').hidden };
      }));
    }],
    ['assert', 'the last line is fully visible above the composer', () => (window.__fl.m && window.__fl.m.lastGap >= -0.5) || JSON.stringify(window.__fl.m)],
    ['assert', 'no horizontal overflow and the chip is there', () => (window.__fl.m.over <= 1 && window.__fl.m.chip) || JSON.stringify(window.__fl.m)]]),
  C('DG-22', A, 'DEC-152: a double tap sends one message (one flight per item, the second tap within 800 ms is ignored and not reported as stale); an answered item cannot be answered again', ['US-178'], ['SC-15'], 'P', [
    chat(CLI), DG,
    ['do', 'tap the "Yes" button twice in the same moment', () => { const b = window.__dg.btn('q:O-4', 'Yes'); b.click(); b.click(); }],
    ['assert', 'exactly one prompt "O-4: Yes" was sent', () => window.__dg.users('s15').filter((t) => t === 'O-4: Yes').length === 1 || window.__dg.users('s15').join(' | ')],
    ['assert', 'no "This changed" notice was raised for the second tap', () => !/This changed\. Review it again\./.test(document.body.innerText) || 'stale notice'],
    ['adv', 100], ['do', 'the same button again after the window (a later tap on a changed row)', (Fam) => { Fam.lib.system.digest.act('s15', { key: 'q:O-4', option: 0, rev: Fam.lib.system.digest.rowsOf('s15').index.latest.get('q:O-4').id, gesture: 'tap' }); }],
    ['assert', 'still one prompt: an answered item cannot be answered again', () => window.__dg.users('s15').filter((t) => t === 'O-4: Yes').length === 1 || 'sent twice']]),
  C('DG-21', A, 'DEC-154 (pure rules, a sample of the shared corpus digestParse): a block with v 2 or invalid JSON stays a code block with a note; a ~~~ fence and a longer closing fence are read; a 4-space indented fence and a fence inside another fence are not; the numbered list is read only outside a fence and gives decisions only', ['US-177'], ['SC-15'], 'P', [
    chat(CLI), DG,
    ['assert', 'fence rules', () => {
      const d = Fam.lib.system.digest; const blk = '{"v":1,"items":[{"kind":"question","id":"A-1","text":"t","options":[{"label":"x"}]}]}';
      const n = (text) => d.parseMessage(text).items.length;
      const cases = [
        ['```familiar-digest\n' + blk + '\n```', 1], ['~~~familiar-digest\n' + blk + '\n~~~', 1], ['````familiar-digest\n' + blk + '\n`````', 1], ['```familiar-digest\n' + blk + '\n``', 0],
        ['    ```familiar-digest\n    ' + blk + '\n    ```', 0], ['```text\n```familiar-digest\n' + blk + '\n```\n```', 0], ['```familiar-digest extra\n' + blk + '\n```', 0],
        ['```familiar-digest\n' + blk.replace('"v":1', '"v":2') + '\n```', 0],
      ];
      const bad = cases.filter(([t, want]) => n(t) !== want).map(([t]) => t.slice(0, 20));
      const v2 = d.parseMessage('```familiar-digest\n' + blk.replace('"v":1', '"v":2') + '\n```'); const junk = d.parseMessage('```familiar-digest\nnot json\n```');
      const list = d.parseMessage('Decided for you:\n1. one\n2. two');
      const inFence = d.parseMessage('```\nDecided for you:\n1. one\n```');
      return (!bad.length && v2.notes[0].status === 'version' && junk.notes[0].status === 'invalid' && list.source === 'text' && list.items.length === 2 && list.items.every((i) => i.kind === 'decision') && inFence.items.length === 0) || JSON.stringify({ bad, v2: v2.notes, junk: junk.notes });
    }],
    ['assert', 'an unreadable block stays a code block with its note in the transcript', (Fam) => { Fam.lib.chat.turns.append('s15', { type: 'assistant', text: 'Newer list.\n\n```familiar-digest\n{"v":2,"items":[]}\n```' }); return true; }],
    ['see', 'This list uses a newer format. Update Familiar to use it'],
    ['assert', 'the code block is still shown', () => Array.from(document.querySelectorAll('pre')).some((p) => /"v":2/.test(p.textContent)) || 'no code block']]),
];
