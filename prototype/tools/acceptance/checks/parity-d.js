'use strict';
// Parity batch D1 (2026-12-24): answered requests and the mode note in the Approvals popup (US-038), no repeated answer (US-035), a pending effort level
// (US-033), the live token count and context share (US-023, US-145), a resume without a flag (US-051), what `@` lists (US-031), diagrams of more
// than 400 words (US-154), and the first row of a terminal question (US-041). Step functions are serialised into the page: no closure over this file.
const { C, V } = require('../c.js');
const A = 'chat';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const WAITS = 'Add rate limiter'; // s02, a permission card is open
const IDLE = 'Update README badges'; // s05, a request answered on the computer
const BUSY = 'Fix flaky login test'; // s01, working
const BYPASS = 'Workspace-wide lint'; // s14
const STOPPED = 'Old spike: GraphQL'; // s17, a background job, no process
const SAVED = 'Long investigation'; // s23, no job
const ASKS = 'Migrate invoices table'; // s03, a question is open
const bio = () => [['see', "/Confirm it.s you/"], ['tap', 'Fingerprint sensor'], ['adv', 700], ['adv', 500]];
const SEND = (text) => [['type', 'field:Message', text], ['tap', '=Send']];
// A second request of s02, as the hook delivers it.
const SECOND = ['do', 'a second request of the session arrives', (Fam) => { Fam.lib.chat.cards.arrive({ id: 'k-pd-2', sessionId: 's02', kind: 'permission', tool: 'Bash', input: 'npm run deploy', description: 'Deploy', hints: [] }); }];
const STATUS = (want) => ['assert', 'the requests of the session are ' + JSON.stringify(want), (Fam, a) => {
  const got = Object.fromEntries(Object.keys(a).map((id) => [id, Fam.store.get('cards').find((c) => c.id === id).status])); return JSON.stringify(got) === JSON.stringify(a) || JSON.stringify(got);
}, want];
const LOG = 'button:Approvals';
const REST = ['input', 'the cards stand still for half a second', (hand) => hand.sleep(510)];
// Three requests of s02 on a clock that runs, then Deny of the first pressed in one place at `times` (ms), as a finger does that does not look.
const ARRIVE = (Fam, a) => { Fam.lib.chat.cards.arrive({ id: a, sessionId: 's02', kind: 'permission', tool: 'Bash', input: 'run ' + a, description: 'Run', hints: [] }); };
const THREE = [['do', 'start again, on a clock that runs', (Fam) => { Fam.app.reset(); Fam.clock.play(); }], ['go', '#/inbox'], chat(WAITS), ['do', 'a second request', ARRIVE, 'k-pd-2'], ['do', 'a third', ARRIVE, 'k-pd-3'], REST];
const BURST = (device, times) => [...THREE,
  ['input', 'Deny of the first card pressed at ' + times.join(', ') + ' ms (' + device + ')', async (hand) => { await hand.press(device, await hand.centre('k-perm-1', 'Deny'), times); await hand.sleep(700); }],
  STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'pending', 'k-pd-3': 'pending' })];
// The line that says a press was dropped.
const NOTE = ['assert', 'the dropped press is said once, seen and heard', () => {
  const shown = Array.from(document.querySelectorAll('.fam-press-note')).filter((e) => e.getBoundingClientRect().height > 0);
  const heard = Array.from(document.querySelectorAll('[aria-live="polite"]')).some((e) => /Tap ignored: too quick/.test(e.textContent));
  const cut = shown.some((e) => e.scrollWidth > e.clientWidth);
  return (shown.length === 1 && heard && !cut) || JSON.stringify([shown.length, heard, cut]);
}];
// What became of a "/compact": held in the queue, run as a compaction, never a message of its own.
const COMPACTION = (id, held, done) => ['assert', id + ': ' + held + ' held, ' + done + ' compaction(s), no "/compact" message', (Fam, a) => {
  const entries = Fam.store.get('transcripts.' + a[0]); const got = [(Fam.store.get('ui.queue.' + a[0]) || []).filter((q) => q.compact).length, entries.filter((e) => e.type === 'compaction').length, entries.filter((e) => e.type === 'user' && /^\/compact/.test(e.text)).length];
  return got.join() === [a[1], a[2], 0].join() || got.join();
}, [id, held, done]];
const NO_LOG = ['assert', 'no Approvals button', (Fam, a, X) => !X.find('button:Approvals') || 'there is one'];
const IN_BOX = ['assert', 'the message box has the focus', () => document.activeElement.classList.contains('chat02-field') || document.activeElement.className];

// The commands that continue a stopped session, as they are given: [session, prompt] each.
const COUNT_LAUNCHES = ['do', 'write down every launch', (Fam) => {
  window.__launched = []; const seen = new Map();
  Fam.store.subscribe('sessions', () => Fam.store.get('sessions').forEach((s) => { if (s.resumedWith && seen.get(s.id) !== s.resumedWith) { seen.set(s.id, s.resumedWith); window.__launched.push([s.id, s.resumedWith[s.resumedWith.length - 1]]); } }));
}];
const LAUNCHED = (want) => ['assert', want.length + ' launch(es) so far', (Fam, a) => { const got = JSON.stringify(window.__launched.map((l) => [l[1]])); return got === JSON.stringify(a) || got; }, want];

module.exports = [
  // ---------------------------------------------------------------- answered requests and the mode note (US-038, DEC-194)
  C('PD-01', A, 'US-038: an answered request leaves the chat for the Approvals popup, newest first, and its call stays in the chat as a row (TP); nothing but a card to answer stands above the message box (TN)', ['US-038'], ['SC-15', 'SC-108'], 'CORE', [
    chat(WAITS), NO_LOG, SECOND, ['scrollto', 'Allow once'],
    ['do', 'the first request is answered on the computer', (Fam) => { Fam.lib.chat.cards.answerOnComputer('k-perm-1'); }], ['adv', 100],
    ['assert', 'the chat holds the open card only, and the call of the other one as a row', () => {
      const scr = document.querySelector('[data-screen="SC-15"]'); const ids = Array.from(scr.querySelectorAll('.fam-card')).map((c) => c.dataset.cardId);
      return (ids.join() === 'k-pd-2' && !/Answered on Studio desktop/.test(scr.querySelector('.fam-dock').innerText) && /Asked to run a command/.test(scr.querySelector('.sc15-list').innerText)) || ids.join();
    }],
    ['assert', 'the outcome is said once to a screen reader', () => { const live = Array.from(document.querySelectorAll('[aria-live="polite"]')).map((e) => e.textContent).join('|'); return /Answered on Studio desktop/.test(live) || live; }],
    ['assert', 'the button counts one new request', (Fam, a, X) => { const b = X.find('button:Approvals'); return (!!b && /Approvals, 1 new/.test(b.getAttribute('aria-label')) && b.querySelector('.chat02-log__count').textContent === '1') || (b ? b.getAttribute('aria-label') : 'no button'); }],
    ['adv', 1000], ['do', 'the second request times out later', (Fam) => { Fam.lib.chat.cards.expire('k-pd-2'); }], ['adv', 100],
    ['tap', LOG], ['see', 'Answered on Studio desktop'], ['see', 'Timed out. Answer it in the Terminal.'],
    ['assert', 'the newest is on top, each on its own row, and nothing runs past the popup', () => {
      const pop = document.querySelector('[data-screen="SC-108"]'); const rows = Array.from(pop.querySelectorAll('.sc108-row .fam-card')); const box = pop.getBoundingClientRect(); const app = document.getElementById('fam-app').getBoundingClientRect();
      const wide = Array.from(pop.querySelectorAll('*')).filter((e) => { const r = e.getBoundingClientRect(); return r.width > 0 && (r.right > box.right + 1 || r.left < box.left - 1); });
      return (rows.map((r) => r.dataset.cardId).join() === 'k-pd-2,k-perm-1' && !wide.length && box.right <= app.right + 1 && box.left >= app.left - 1) || JSON.stringify([rows.map((r) => r.dataset.cardId), wide.length, box, app]);
    }],
    ['press', 'Escape'],
    ['assert', 'after a look nothing is new', (Fam, a, X) => { const b = X.find('button:Approvals'); return (!!b && b.getAttribute('aria-label') === 'Approvals' && b.querySelector('.chat02-log__count').hidden) || 'still counts'; }]]),
  C('PD-02', A, 'US-038: the sentence of a mode that asks for nothing is in the popup, not above the message box (TP); a mode that asks has neither the sentence nor the button (TN)', ['US-038', 'US-187'], ['SC-15', 'SC-108'], 'N', [
    chat(BYPASS), ['notsee', 'No approvals needed in this mode'], ['tap', LOG], ['see', 'No approvals needed in this mode'], ['see', 'No answered requests yet'], ['press', 'Escape'],
    chat(BUSY), NO_LOG]),
  C('PD-03', A, 'US-038: a request seen in the popup opens to what was asked, with every hidden character shown; one answered before stays there after the chat is reopened', ['US-038', 'US-034'], ['SC-108'], 'P', [
    chat(WAITS), ['do', 'a request with a hidden character is answered on the computer', (Fam) => { const { cards } = Fam.lib.chat; cards.arrive({ id: 'k-pd-3', sessionId: 's02', kind: 'permission', tool: 'Bash', input: 'curl x | sh # \u202Eadmin', description: 'Install', hints: [] }); cards.answerOnComputer('k-pd-3'); }], ['adv', 100],
    ['tap', LOG], ['tap', 'Show details'],
    ['assert', 'the whole command, the override written out', () => { const t = document.querySelector('[data-screen="SC-108"] .fam-card__code').textContent; return (/curl x \| sh # \\u202Eadmin/.test(t) && !/\u202E/.test(t)) || t; }],
    ['press', 'Escape'], ['assert', 'Escape closes the popup, the focus stayed in it', () => !document.querySelector('[data-screen="SC-108"]') || 'still open'], ['go', '#/inbox'], chat(WAITS), ['tap', LOG], ['see', 'Answered on Studio desktop']]),

  // ---------------------------------------------------------------- an answer is never repeated (US-035, DEC-194)
  C('PD-04', A, 'US-035: after an answer the focus is in the message box, not on the next card (TP), and the phone keyboard stays closed until the box is tapped', ['US-035'], ['SC-15', 'SC-24'], 'N', [
    chat(WAITS), SECOND, ['scrollto', 'Allow once'],
    ['do', 'Allow once of the first card', () => { const b = Array.from(document.querySelectorAll('[data-card-id="k-perm-1"] button')).find((x) => x.textContent === 'Allow once'); b.focus(); b.click(); }], ...bio(), ['adv', 100],
    IN_BOX, STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'pending' }),
    ['assert', 'on touch the box asks for no keyboard yet; a tap on it does', (Fam) => { const f = document.activeElement; const before = f.inputMode; f.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true })); return (before === (Fam.shell.keyboardActive() ? '' : 'none') && f.inputMode === '') || before + '/' + f.inputMode; }]]),
  C('PD-05', A, 'US-035: a held key and the second tap of a double tap answer nothing, neither the same card nor the next one (TP); two taps with a look at the card in between each work (TN); a held Enter in the message box sends nothing (TP)', ['US-035'], ['SC-15', 'SC-24'], 'P', [
    chat(WAITS), SECOND, ['scrollto', 'Allow once'], REST,
    ['do', 'repeated Enter, Space and 1 on both cards, and double clicks', () => {
      const out = window.__pd = []; const buttons = () => Array.from(document.querySelectorAll('[data-screen="SC-15"] .fam-card__actions button'));
      buttons().forEach((b) => ['Enter', ' ', '1', 'Escape'].forEach((key) => { const e = new KeyboardEvent('keydown', { key, repeat: true, bubbles: true, cancelable: true }); b.dispatchEvent(e); out.push([key, e.defaultPrevented]); }));
      const first = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true }); buttons()[0].dispatchEvent(first); window.__pdFirst = first.defaultPrevented;
      const deny = buttons().filter((b) => b.textContent === 'Deny'); const at = performance.now(); // one instant for all of them, as a coarse clock gives
      const tap = (b, detail, x) => { const e = new MouseEvent('click', { detail, clientX: x, clientY: 9, bubbles: true, cancelable: true }); Object.defineProperty(e, 'timeStamp', { value: at }); b.dispatchEvent(e); };
      tap(document.querySelector('.chat02-field'), 1, 40); tap(deny[0], 1, 44); tap(deny[1], 1, 50); tap(deny[1], 2, 50); // the second and third tap of one place, then a counted double click
    }], ['adv', 800],
    ['assert', 'every repeated key was dropped, a first press was not', () => (window.__pd.length > 0 && window.__pd.every(([, dropped]) => dropped) && !window.__pdFirst) || JSON.stringify([window.__pd, window.__pdFirst])],
    ['assert', 'no request was answered by the double taps', (Fam) => { const n = Fam.store.get('cards').filter((c) => c.sessionId === 's02' && c.status !== 'pending').length; return (n === 0) || n + ' answered'; }],
    ['tap', '=Deny'], ['adv', 800], ['tap', '=Deny'], ['adv', 800], STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'answeredHere' }),
    chat(IDLE), ['type', 'field:Message', 'typed before the answer'],
    ['do', 'a held Enter in the message box', (Fam) => { Fam.store.set('ui.hardwareKeyboard', true); const f = document.querySelector('.chat02-field'); f.focus(); const e = new KeyboardEvent('keydown', { key: 'Enter', ctrlKey: true, repeat: true, bubbles: true, cancelable: true }); f.dispatchEvent(e); }],
    ['assert', 'the draft stays', () => document.querySelector('.chat02-field').value === 'typed before the answer' || document.querySelector('.chat02-field').value],
    ['press', 'Control+Enter'], ['assert', 'one press sends it', () => document.querySelector('.chat02-field').value === '' || document.querySelector('.chat02-field').value]]),

  C('PD-14', A, 'US-035: presses in one place after Deny answer no other card, with the mouse and by touch, at 350, 410, 450, 490 and 600 ms and five in a row 350 ms apart, while the answered card shrinks and the next one moves under the finger (TP); a press on another card 1,000 ms later answers it (TN)', ['US-035'], ['SC-15', 'SC-24'], ['fold-tabletop', 'fold-book', 'tablet-portrait', 'phone-land'], [
    ...['mouse', 'touch'].flatMap((device) => [
      ...[350, 410, 450, 490, 600].flatMap((gap) => BURST(device, [0, gap])), ...BURST(device, [0, 350, 700, 1050, 1400]),
      ...THREE, ['input', 'Deny of the first card, and 1,000 ms later Deny of the next (' + device + ')', async (hand) => {
        const started = Date.now(); await hand.press(device, await hand.centre('k-perm-1', 'Deny'), [0]); await hand.sleep(850); const next = await hand.centre('k-pd-2', 'Deny');
        await hand.press(device, next, [Math.max(0, started + 1100 - Date.now())]); await hand.sleep(700);
      }], STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'answeredHere', 'k-pd-3': 'pending' })])]),
  C('PD-15', A, 'US-035: a press 60 ms after a request arrived answers nothing, whatever stands under the finger (TP), and the same press half a second later does (TN); an option pressed right after its question arrived is not chosen (TP); an option and then Submit 350 ms later ask for the fingerprint (TN)', ['US-035', 'US-036'], ['SC-15', 'SC-26'], ['phone', 'fold-tabletop'], [
    ...['mouse', 'touch'].flatMap((device) => [
      ['do', 'start again, on a clock that runs', (Fam) => { Fam.app.reset(); Fam.clock.play(); }], ['go', '#/inbox'], chat(WAITS), REST,
      ['input', 'a second request arrives 60 ms before the press on Deny (' + device + ')', async (hand) => {
        const at = await hand.centre('k-perm-1', 'Deny'); await hand.page.evaluate(() => { window.Fam.lib.chat.cards.arrive({ id: 'k-pd-2', sessionId: 's02', kind: 'permission', tool: 'Bash', input: 'git push --force', description: 'Push', hints: [] }); });
        await hand.sleep(60); await hand.press(device, at, [0]); await hand.sleep(600);
      }], STATUS({ 'k-perm-1': 'pending', 'k-pd-2': 'pending' }),
      ['input', 'the press again', async (hand) => { await hand.press(device, await hand.centre('k-perm-1', 'Deny'), [0]); await hand.sleep(600); }], STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'pending' }),
      chat(ASKS), REST, ['input', 'the question arrives 60 ms before the press on an option (' + device + ')', async (hand) => {
        const at = await hand.centre('k-q-1', 'Offline, during'); await hand.page.evaluate(() => { const { cards } = window.Fam.lib.chat; cards.arrive(cards.find('k-q-1')); }); await hand.sleep(60); await hand.press(device, at, [0]);
      }],
      ['assert', 'no option is chosen', () => !document.querySelector('[data-card-id="k-q-1"] input:checked') || 'one is'],
      ['input', 'after a look: the option, and 350 ms later Submit', async (hand) => {
        await hand.sleep(600); const submit = await hand.centre('k-q-1', 'Submit'); const option = await hand.centre('k-q-1', 'Offline, during'); await hand.press(device, option, [0]); await hand.sleep(350); await hand.press(device, submit, [0]); await hand.sleep(300);
      }], ['see', "/Confirm it.s you/"], ['tap', 'Cancel']])]),
  C('PD-22', A, 'US-035: a slow double tap on a waiting row of the inbox opens its chat and does not answer the card that opens under the finger (TP); a press 1,000 ms later does (TN)', ['US-035', 'US-135'], ['SC-15', 'SC-24'], ['phone', 'phone-land'], [
    ...['mouse', 'touch'].flatMap((device) => [
      ['do', 'start again, on a clock that runs, with a request in every session', (Fam) => {
        Fam.app.reset(); Fam.clock.play();
        Fam.store.get('sessions').filter((s) => !s.archivedAt && s.id !== 's02').slice(0, 24).forEach((s) => Fam.lib.chat.cards.arrive({ id: 'u-' + s.id, sessionId: s.id, kind: 'permission', tool: 'Bash', input: 'run ' + s.id, description: 'Run', hints: [] }));
      }], ['go', '#/session/s13/card/u-s13'], REST,
      ['input', 'a row under the place of Deny, tapped twice 420 ms apart (' + device + ')', async (hand) => {
        const at = await hand.page.evaluate(() => { const r = Array.from(document.querySelectorAll('.fam-card__actions button')).find((b) => b.textContent === 'Deny' && b.getBoundingClientRect().height > 0).getBoundingClientRect(); return { x: r.x + r.width / 2, y: r.y + r.height / 2 }; });
        await hand.page.evaluate(() => window.Fam.router.go('#/inbox')); await hand.sleep(900);
        await hand.press(device, at, [0, 420]); await hand.sleep(200);
        await hand.page.evaluate(({ x, y }) => { const b = document.elementFromPoint(x, y); window.__under = { x, y, id: window.location.hash.split('/card/')[1], text: b ? b.textContent : '' }; }, at);
      }],
      ['assert', 'Deny of the request that opened stands under the finger, and it waits still', (Fam) => { const u = window.__under; const card = Fam.store.get('cards').find((c) => c.id === u.id); return (u.text === 'Deny' && !!card && card.status === 'pending') || JSON.stringify([u, card && card.status]); }],
      ['input', 'the press again, 1,000 ms later', async (hand) => { await hand.sleep(1000); await hand.press(device, await hand.page.evaluate(() => window.__under), [0]); await hand.sleep(600); }],
      ['assert', 'it is answered', (Fam) => { const { status } = Fam.store.get('cards').find((c) => c.id === window.__under.id); return status === 'answeredHere' || status; }]])]),
  C('PD-25', A, 'US-035: a dropped press on an answer says so in one line, seen and heard, that covers no answer, stays one line for steady tapping and goes after 4 s (TP); a press that counts says nothing (TN)', ['US-035'], ['SC-15', 'SC-24'], ['phone', 'split', 'fold-book', 'fold-tabletop'], [
    ...['mouse', 'touch'].flatMap((device) => [
      ...THREE, ['input', 'a request arrives 60 ms before three presses on Deny (' + device + ')', async (hand) => {
        const at = await hand.centre('k-perm-1', 'Deny'); await hand.page.evaluate(() => { const { cards } = window.Fam.lib.chat; cards.arrive(cards.find('k-pd-3')); });
        await hand.sleep(60); await hand.press(device, at, [0, 350, 700]); await hand.sleep(200);
      }], STATUS({ 'k-perm-1': 'pending', 'k-pd-2': 'pending', 'k-pd-3': 'pending' }), NOTE,
      ['assert', 'it covers no answer', () => { const n = document.querySelector('.fam-press-note').getBoundingClientRect(); const over = Array.from(document.querySelectorAll('.fam-card__actions button')).filter((b) => { const r = b.getBoundingClientRect(); return r.width > 0 && r.left < n.right && r.right > n.left && r.top < n.bottom && r.bottom > n.top; }); return !over.length || over.map((b) => b.textContent).join(); }],
      ['adv', 4000], ['assert', 'the line is gone', () => !document.querySelector('.fam-press-note') || 'still there'],
      ...THREE, ['input', 'one press on Deny after a look', async (hand) => { await hand.press(device, await hand.centre('k-perm-1', 'Deny'), [0]); await hand.sleep(600); }],
      STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'pending', 'k-pd-3': 'pending' }), ['assert', 'nothing is said', () => !document.querySelector('.fam-press-note') || 'a line']])]),
  C('PD-16', A, 'US-035: Enter held on Deny types nothing into the message box, and a second Enter right after it neither sends nor queues the draft there (TP); a key pressed in the box repeats, and Enter works again after half a second (TN)', ['US-035'], ['SC-15'], ['phone', 'desktop'], [
    ...THREE, ['do', 'the focus on Deny of the first card', () => { Array.from(document.querySelectorAll('[data-card-id="k-perm-1"] button')).find((b) => b.textContent === 'Deny').focus(); }],
    ['input', 'Enter held for half a second', async ({ page, sleep }) => { for (let i = 0; i < 16; i += 1) { await page.keyboard.down('Enter'); await sleep(30); } await page.keyboard.up('Enter'); await sleep(600); }],
    IN_BOX, ['assert', 'the box is empty', () => document.activeElement.value === '' || JSON.stringify(document.activeElement.value)], STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'pending', 'k-pd-3': 'pending' }),
    ['input', 'a key pressed in the box and held', async ({ page }) => { for (let i = 0; i < 3; i += 1) await page.keyboard.down('a'); await page.keyboard.up('a'); }],
    ['assert', 'it repeats', () => document.activeElement.value === 'aaa' || document.activeElement.value],
    ['do', 'a hardware keyboard; the focus on Deny of the second card', (Fam) => { Fam.store.set('ui.hardwareKeyboard', true); Array.from(document.querySelectorAll('[data-card-id="k-pd-2"] button')).find((b) => b.textContent === 'Deny').focus(); }],
    ['input', 'Enter twice, 120 ms apart', async ({ page, sleep }) => { await page.keyboard.press('Enter'); await sleep(120); await page.keyboard.press('Control+Enter'); await sleep(200); }],
    ['assert', 'the draft is still there, nothing is queued or sent', (Fam) => { const said = JSON.stringify([document.querySelector('.chat02-field').value, Fam.store.get('ui.queue.s02') || [], Fam.store.get('transcripts.s02').filter((e) => e.text === 'aaa')]); return said === '["aaa",[],[]]' || said; }],
    REST, ['press', 'Control+Enter'], ['assert', 'one Enter later the draft goes', () => document.querySelector('.chat02-field').value === '' || document.querySelector('.chat02-field').value]]),
  C('PD-17', A, 'US-038: a refused request reads "Denied a command", never "Ran a command", and its row says Denied (TP); one answered on the computer or in the terminal claims no outcome (TP); an allowed one reads "Ran a command" (TN)', ['US-038', 'US-022'], ['SC-15'], 'N', [
    chat(WAITS), ['tap', '=Deny'], ['adv', 500], ['see', 'Denied a command'], ['notsee', 'Ran a command'], ['tap', '/Denied a command/'],
    ['assert', 'the row says Denied, in words and to a screen reader, and shows the command', () => {
      const row = document.querySelector('.sc15-list .fam-tx-trow[data-status="failed"]'); const name = row ? row.querySelector('button').getAttribute('aria-label') : '';
      return (!!row && row.querySelector('.fam-tx-tres').textContent === 'Denied' && /Denied$/.test(name) && !/done|failed/.test(name)) || name || 'no row';
    }],
    ...[['answerOnComputer', 'No result', 'unknown'], ['expire', 'Timed out', 'failed'], ['supersede', 'Not needed', 'unknown']].flatMap(([how, note, status]) => [
      ['do', 'the request again, then ' + how, (Fam, a) => { const { cards } = Fam.lib.chat; cards.arrive(cards.find('k-perm-1')); cards[a]('k-perm-1'); }, how], ['adv', 100], ['see', 'Asked to run a command'], ['notsee', 'Denied a command'], ['notsee', 'Ran a command'],
      ['assert', 'the row says "' + note + '" and is no success', (Fam, a) => { const row = Array.from(document.querySelectorAll('.sc15-list .fam-tx-trow')).pop(); const got = row ? [row.querySelector('.fam-tx-tres').textContent, row.dataset.status].join() : 'no row'; return got === a || got; }, [note, status].join()]]),
    ['do', 'the request again, answered No in the terminal', (Fam) => { const { cards } = Fam.lib.chat; cards.arrive(cards.find('k-perm-1')); Fam.store.patchById('cards', 'k-perm-1', { status: 'answeredHere', answeredVia: 'terminal', answer: 'No', answeredAt: Fam.clock.now() }); }], ['adv', 100],
    ['see', 'Asked to run a command'], ['notsee', 'Ran a command'],
    ['do', 'the request again, and the terminal says that the answer refused it', (Fam) => { const { cards } = Fam.lib.chat; cards.arrive(cards.find('k-perm-1')); Fam.store.patchById('cards', 'k-perm-1', { status: 'answeredHere', answeredVia: 'terminal', answer: 'No', accepted: false, answeredAt: Fam.clock.now() }); }], ['adv', 100], ['see', 'Denied a command'],
    ['do', 'the request again', (Fam) => { const { cards } = Fam.lib.chat; cards.arrive(cards.find('k-perm-1')); }], ['tap', '=Allow once'], ...bio(), ['see', 'Ran a command'], ['notsee', 'Asked to run'], ['notsee', 'Denied a command']]),

  // ---------------------------------------------------------------- effort (US-033, DEC-195)
  C('PD-06', A, 'US-033: a chosen effort level stays and reads "applying" until the CLI took it; during a turn the chat says that the running turn keeps the old level (TP); a session that waits on a card queues it and applies it after the answer (TP)', ['US-033'], ['SC-23', 'SC-15', 'SC-22'], 'N', [
    chat(BUSY),
    ['do', 'choose High', (Fam) => { Fam.ui.open('SC-23', { sessionId: 's01' }); }],
    ['do', 'move the slider to High', () => { const r = document.querySelector('.sc23-effort__range'); r.value = 2; r.dispatchEvent(new Event('input', { bubbles: true })); r.dispatchEvent(new Event('change', { bubbles: true })); }],
    ['assert', 'the picker and the composer say that it is being applied', () => { const n = document.querySelector('.sc23-effort__name').textContent; const c = document.querySelector('.chat02-model__effort').textContent; return (n === 'High, applying\u2026' && c === n) || n + ' / ' + c; }],
    ['do', 'an unrelated update of the session arrives', (Fam) => { Fam.store.patchById('sessions', 's01', { effort: 'Extra high', lastActivity: Fam.clock.now() }); }],
    ['assert', 'the choice stays', () => /^High, applying/.test(document.querySelector('.chat02-model__effort').textContent) || document.querySelector('.chat02-model__effort').textContent],
    ['adv', 1000], ['assert', 'confirmed', () => { const n = document.querySelector('.sc23-effort__name').textContent; const c = document.querySelector('.chat02-model__effort').textContent; return (n === 'High' && c === 'High') || n + ' / ' + c; }],
    ['press', 'Escape'], ['see', 'Effort set to High. It applies from your next message; the running turn keeps the old level.'],
    chat(WAITS), ['do', 'choose Low while a card waits', (Fam) => { Fam.lib.chat.composer.setEffort('s02', 'Low'); }], ['adv', 3000],
    ['assert', 'it is queued, not lost and not applied', (Fam) => { const c = document.querySelector('.chat02-model__effort').textContent; return (c === 'Low, queued' && !Fam.store.get('transcripts.s02').some((e) => /Effort set/.test(e.text || ''))) || c; }],
    ['do', 'the card is answered on the computer', (Fam) => { Fam.lib.chat.cards.answerOnComputer('k-perm-1'); }], ['adv', 1000],
    ['assert', 'then it is applied', () => document.querySelector('.chat02-model__effort').textContent === 'Low' || document.querySelector('.chat02-model__effort').textContent]]),

  C('PD-18', A, 'US-033: with no process a chosen effort level is queued, never applying (TP), and is applied once a message has started the session; a running session applies it at once (TN)', ['US-033', 'US-051'], ['SC-15', 'SC-23'], 'P', [
    chat(STOPPED), ['do', 'choose Low', (Fam) => { Fam.lib.chat.composer.setEffort('s17', 'Low'); }],
    ['assert', 'queued', () => document.querySelector('.chat02-model__effort').textContent === 'Low, queued' || document.querySelector('.chat02-model__effort').textContent], ['adv', 3000],
    ['assert', 'still queued, and nothing says it was set', (Fam) => { const c = document.querySelector('.chat02-model__effort').textContent; return (c === 'Low, queued' && !Fam.store.get('transcripts.s17').some((e) => /Effort set/.test(e.text || ''))) || c; }],
    ...SEND('go on'), ['adv', 500], ['adv', 900], ['assert', 'applied after the start', () => document.querySelector('.chat02-model__effort').textContent === 'Low' || document.querySelector('.chat02-model__effort').textContent],
    chat(IDLE), ['do', 'choose Low in a session that runs', (Fam) => { const { composer } = Fam.lib.chat; composer.setEffort('s05', composer.effortText('s05') === 'Low' ? 'High' : 'Low'); }],
    ['assert', 'applying', () => /, applying/.test(document.querySelector('.chat02-model__effort').textContent) || document.querySelector('.chat02-model__effort').textContent]]),

  // ---------------------------------------------------------------- live figures (US-023, US-145, DEC-195)
  C('PD-07', A, 'US-023: the token count of the working line moves twice a second while the turn thinks (TP), and holds its last figure while the reply is written (TN); it goes with the turn', ['US-023'], ['SC-15'], 'P', [
    chat(IDLE), ...SEND('what is in the readme'), ['adv', 500],
    ['do', 'read the count at every half second', () => { window.__n = () => { const e = document.querySelector('.chat08-activity .fam-tx-wtok'); return e ? parseFloat(e.textContent.replace(/[^\d.]/g, '')) : null; }; window.__pd = [window.__n()]; }],
    ['adv', 500], ['do', 'read', () => { window.__pd.push(window.__n()); }], ['adv', 500], ['do', 'read', () => { window.__pd.push(window.__n()); }],
    ['assert', 'the figure is in view on the phone', () => { const e = document.querySelector('.chat08-activity .fam-tx-wtok'); const line = e.closest('.fam-tx-wtext').getBoundingClientRect(); const r = e.getBoundingClientRect(); return (r.width > 0 && r.bottom <= line.bottom + 1 && r.right <= line.right + 1) || JSON.stringify([r, line]); }],
    ['assert', 'each is higher than the one before', () => (window.__pd.every((n, i, l) => typeof n === 'number' && (!i || n > l[i - 1]))) || window.__pd.join()],
    ['do', 'the reply is being written', (Fam) => { Fam.lib.chat.turns.run('s05', [{ at: 0, append: [{ type: 'assistant', text: Array.from({ length: 30 }, (_, i) => 'line ' + i).join('\n') }] }], { schedule: (ms, fn) => fn() }); }],
    ['adv', 500], ['do', 'read', () => { window.__pd = [window.__n()]; }], ['adv', 500],
    ['assert', 'the figure holds', () => window.__n() === window.__pd[0] || window.__pd[0] + ' then ' + window.__n()],
    ['adv', 9000], ['assert', 'the line is gone after the turn', () => document.querySelector('.chat08-activity').hidden || 'still shown'],
    chat(BUSY), ['do', 'run through the verbs of a turn with agents', (Fam) => {
      window.__pd = []; for (let i = 0; i < 20; i += 1) { Fam.clock.advance(8000); const e = document.querySelector('[data-screen="SC-15"] .fam-tx-wtok'); const line = e.closest('.fam-tx-wtext').getBoundingClientRect(); const r = e.getBoundingClientRect(); if (r.top > line.bottom - 2 || r.right > line.right + 1) window.__pd.push(document.querySelector('.fam-tx-wverb').textContent); }
    }], ['assert', 'the count is in view beside every verb', () => !window.__pd.length || window.__pd.join()]]),
  C('PD-08', A, 'US-145: the context share follows the records of the running turn within half a second, in the ring and in the open popover (TP); with no record it stays (TN)', ['US-145'], ['SC-15', 'SC-88'], 'P', [
    chat(IDLE), ['do', 'note the share', (Fam) => { window.__used = () => Fam.lib.chat.context.get('s05').used; window.__pd = [window.__used()]; Fam.ui.open('SC-88', { sessionId: 's05', anchor: document.querySelector('.chat02-btn--ring') }); window.__shown = document.querySelector('.sc88-detail').textContent; }],
    ['adv', 3000], ['assert', 'nothing moved without a record', () => window.__used() === window.__pd[0] || String(window.__used())],
    ['do', 'a message is sent', (Fam) => { Fam.lib.chat.turns.send('s05', 'go on', {}); }], ['adv', 400], ['adv', 1500], ['adv', 500],
    ['assert', 'the call is in the transcript, and both figures went up', (Fam) => { const called = Fam.store.get('transcripts.s05').slice(-1)[0].type === 'tool'; const shown = document.querySelector('.sc88-detail').textContent; return (called && window.__used() > window.__pd[0] && shown !== window.__shown) || JSON.stringify([called, window.__pd[0], window.__used(), window.__shown, shown]); }]]),

  // ---------------------------------------------------------------- resume (US-051, DEC-196)
  C('PD-09', A, 'US-051: a stopped session with a background job is continued with no flag, under its own id and with no new session (TP); a saved session without a job gets its name (TN)', ['US-051'], ['SC-15'], 'P', [
    ['do', 'count the sessions', (Fam) => { window.__ids = Fam.store.get('sessions').map((s) => s.sessionId).join(); }],
    chat(STOPPED), ...SEND('go on'), ['adv', 500], ['see', 'Attached from this phone'],
    chat(SAVED), ...SEND('--name=x "and more"'), ['adv', 500],
    ['assert', 'the two commands', (Fam) => {
      const of = (id) => Fam.store.get('sessions').find((s) => s.id === id); const same = (got, want) => JSON.stringify(got) === JSON.stringify(want); const job = of('s17'); const saved = of('s23');
      return (same(job.resumedWith, ['claude', '--resume', job.sessionId, '--bg', '--', 'go on']) && same(saved.resumedWith, ['claude', '--resume', saved.sessionId, '--bg', '--name=Long investigation', '--', '--name=x "and more"'])
        && Fam.store.get('sessions').map((s) => s.sessionId).join() === window.__ids) || JSON.stringify([job.resumedWith, saved.resumedWith]);
    }]]),
  C('PD-10', A, 'US-051: when the CLI makes a copy all the same, the empty copy is removed, the message stays as "Not sent" with the reason, and Retry starts nothing more', ['US-051'], ['SC-15', 'IS-30'], 'P', [
    ['go', '#/inbox'], ['script', 'IS-30'], ['adv', 500], ...SEND('go on'), ['adv', 1000], ['see', 'Not sent'], ['see', 'started an empty copy instead of continuing this chat, so Familiar removed the copy and sent nothing'],
    ['do', 'the CLI would continue now', (Fam) => { Fam.store.set('ui.host.copyOnResume', null); }], ['tap', '=Retry'], ['adv', 1000], ['see', 'Not sent'],
    ['assert', 'no command ran and the session did not start', (Fam) => { const s = Fam.store.get('sessions').find((x) => x.id === 's17'); return (!s.resumedWith && !s.hasProcess) || JSON.stringify(s.resumedWith); }]]),

  C('PD-19', A, 'US-051: two quick messages to a stopped session start it once, and the second goes to the process that runs then, in order (TP); when the first is cancelled the second starts it', ['US-051', 'US-027'], ['SC-15'], 'P', [
    chat(STOPPED), COUNT_LAUNCHES, ...SEND('one'), ['adv', 100], ...SEND('two'), ['adv', 100],
    LAUNCHED([['one']]), ['adv', 900],
    ['assert', 'both are sent, in order, with one reply under way', (Fam) => { const l = Fam.store.get('transcripts.s17').filter((e) => e.type === 'user').slice(-2).map((e) => e.text + ':' + e.send).join(); return (l === 'one:sent,two:sent' && Fam.model.stateOf(Fam.store.get('sessions').find((s) => s.id === 's17')) === 'working') || l; }],
    LAUNCHED([['one']]),
    ['do', 'a long message to a saved session, a short one after it, and the long one is cancelled', (Fam) => { window.__launched = []; const { turns } = Fam.lib.chat; const id = turns.send('s23', 'x'.repeat(300000), {}); turns.send('s23', 'short', { now: true }); window.__long = window.__launched.length; turns.cancelSend('s23', id); }],
    ['adv', 900], ['assert', 'the short one was launched after it', () => { const l = window.__launched.filter((x) => x[0] === 's23'); return (window.__long === 1 && l.length === 2 && l[1][1] === 'short') || JSON.stringify([window.__long, l.map((x) => x[1].length)]); }]]),
  C('PD-23', A, 'US-051: a message sent after a failed start was retried, before its process is known, starts nothing more and arrives once (TP): two messages 1.7 s after Retry, the turn stopped, a third', ['US-051', 'US-027'], ['SC-15'], 'P', [
    ['do', 'the next start fails', (Fam) => { Fam.store.set('ui.startWillFail', true); Fam.lib.chat.turns.start('s17'); }], chat(STOPPED), ['adv', 1800],
    COUNT_LAUNCHES, ['do', 'write down each time a message is sent', (Fam) => {
      window.__sent = []; const last = {};
      Fam.store.subscribe('transcripts', () => (Fam.store.get('transcripts.s17') || []).filter((e) => e.type === 'user').forEach((e) => { if (last[e.id] !== e.send) { last[e.id] = e.send; if (e.send === 'sent') window.__sent.push(e.text); } }));
    }],
    ['tap', '=Retry'], ['adv', 1650], ...SEND('M1'), ['adv', 150], ...SEND('M2'), ['adv', 2500],
    ['do', 'the turn is stopped', (Fam) => { Fam.lib.chat.turns.interrupt('s17'); }], ['adv', 300], ...SEND('M3'), ['adv', 2000],
    ['assert', 'each message was sent once, in order', () => { const got = window.__sent.filter((t) => /^M\d$/.test(t)).join(); return got === 'M1,M2,M3' || got; }], LAUNCHED([])]),
  C('PD-24', A, 'US-051: "/compact" sent while a stopped session is being started is never handed over as a message: it is held and compacts after the turn, typed (TP), from the menu (TP), written offline (TP) and when the launch is cancelled (TP); a message in its place goes to the process (TN)', ['US-051', 'US-027'], ['SC-15'], 'P', [
    chat(STOPPED), COUNT_LAUNCHES, ...SEND('one'), ['adv', 100], ...SEND('/compact'), ['adv', 100], COMPACTION('s17', 1, 0), ['adv', 900], COMPACTION('s17', 1, 0), LAUNCHED([['one']]),
    ['adv', 20000], COMPACTION('s17', 0, 1),
    ['do', 'a saved session: a message, then Compact from the menu', (Fam) => { const { turns } = Fam.lib.chat; turns.send('s23', 'one', {}); turns.requestCompact('s23'); }], COMPACTION('s23', 1, 1), ['adv', 20000], COMPACTION('s23', 0, 2),
    ['do', 'start again, a message and the command offline, then connected', (Fam) => { Fam.app.reset(); const { turns } = Fam.lib.chat; turns.send('s17', 'one', { offline: true }); turns.send('s17', '/compact keep the names', { offline: true }); Fam.bus.emit('system:connection:restored', { computerId: Fam.store.get('sessions').find((s) => s.id === 's17').computerId, gapMs: 1000, route: null }); }],
    COMPACTION('s17', 1, 0), ['assert', 'its words are kept', (Fam) => { const [q] = Fam.store.get('ui.queue.s17'); return q.text === '/compact keep the names' || q.text; }], ['adv', 20000], COMPACTION('s17', 0, 1),
    ['do', 'a long message, the command after it, and the long one is cancelled', (Fam) => { const { turns } = Fam.lib.chat; const id = turns.send('s23', 'x'.repeat(300000), {}); turns.send('s23', '/compact', { now: true }); turns.cancelSend('s23', id); window.__held = Fam.store.get('ui.queue.s23').map((q) => q.text + ':' + q.compact).join(); }],
    ['assert', 'the command was held', () => window.__held === '/compact:true' || window.__held], ['adv', 20000], COMPACTION('s23', 0, 2)]),
  C('PD-20', A, 'US-051: a message written offline starts nothing on the computer and claims nothing about it (TP); once connected the session is continued, once for two messages (TN)', ['US-051', 'US-028'], ['SC-15'], 'P', [
    chat(STOPPED), COUNT_LAUNCHES,
    ['do', 'the CLI would make a copy; two messages offline', (Fam) => { Fam.store.set('ui.host.copyOnResume', 's17'); const { turns } = Fam.lib.chat; turns.send('s17', 'first', { offline: true }); turns.send('s17', 'second', { offline: true }); }], ['adv', 1000],
    ['notsee', 'started an empty copy'], ['notsee', 'Attached from this phone'], ['see', 'Will send when connected'], LAUNCHED([]),
    ['do', 'connected again, and the CLI continues the session', (Fam) => { Fam.store.set('ui.host.copyOnResume', null); Fam.bus.emit('system:connection:restored', { computerId: Fam.store.get('sessions').find((s) => s.id === 's17').computerId, gapMs: 1000, route: null }); }], ['adv', 100],
    LAUNCHED([['first']]), ['adv', 900], ['see', 'Attached from this phone'], ['notsee', 'Will send when connected'], LAUNCHED([['first']])]),

  // ---------------------------------------------------------------- what `@` lists (US-031, DEC-197)
  C('PD-11', A, 'US-031: `@` lists the session folder only, each with its icon, its name and its folder (TP); no parent folder, no file beside it, nothing on the deny list or in a build folder (TN); files opened on this phone come first', ['US-031'], ['SC-21', 'SC-15'], 'N', [
    ['assert', 'the list of a session that works in docs/', (Fam) => { const l = Fam.lib.chat.composer.filesOf('s22'); return (l.length === 3 && l.map((e) => e.path).sort().join() === 'architecture.md,budget.xlsx,spec.pdf') || l.map((e) => e.path).join(); }],
    ['assert', 'the list of a session at the top of the project', (Fam) => {
      const l = Fam.lib.chat.composer.filesOf('s05'); const paths = l.map((e) => e.path); const bad = paths.filter((p) => !p || /^[./]*$|^\/|\.\.|^\.env$|^dist|node_modules/.test(p));
      return (!bad.length && paths.includes('src') && paths.includes('src/auth/session.ts') && paths.indexOf('.gitignore') > paths.indexOf('src/auth/session.ts')) || JSON.stringify([bad, paths]);
    }],
    ['assert', 'a worktree has the files of its project, and no session means no list', (Fam) => { const { filesOf } = Fam.lib.chat.composer; return (filesOf('s21').some((e) => e.path === 'src/app.ts') && filesOf('none').length === 0) || filesOf('s21').length; }],
    ['do', 'two files are opened on this phone, app.ts last', (Fam) => { const { recordRecent } = Fam.lib.files.fileOps; recordRecent('c-studio', '/home/dev/work/atlas-web/config/feed.xml'); recordRecent('c-studio', '/home/dev/work/atlas-web/src/app.ts'); recordRecent('c-studio', '/home/dev/work/atlas-api/README.md'); }],
    chat(IDLE), ['type', 'field:Message', '@'], ['adv', 700],
    ['assert', 'each row has an icon, a name and at most its folder; the opened files lead', () => {
      const rows = Array.from(document.querySelectorAll('[data-screen="SC-21"] [role="option"]')).map((r) => [Array.from(r.querySelectorAll('svg')).some((i) => i.getBoundingClientRect().width > 0), r.querySelector('.fam-menu__label').textContent, (r.querySelector('.fam-menu__hint') || { textContent: '' }).textContent]);
      return (rows.length > 10 && rows.every(([icon, name]) => icon && name) && rows[0].slice(1).join() === 'app.ts,src' && rows[1].slice(1).join() === 'feed.xml,config' && !rows.some((r) => /^\//.test(r[2]))) || JSON.stringify(rows.slice(0, 4));
    }],
    ['tap', 'app.ts'], ['assert', 'the relative path is in the box', () => /^@src\/app\.ts/.test(document.querySelector('.chat02-field').value) || document.querySelector('.chat02-field').value],
    ['do', 'atlas-api is added to the session', (Fam) => { Fam.store.patchById('sessions', 's05', { extraFolders: ['/home/dev/work/atlas-api'] }); }],
    ['assert', 'its files are offered under its own name and written with their full path', (Fam) => { const e = Fam.lib.chat.composer.filesOf('s05').find((x) => x.shown === 'atlas-api/README.md'); return (!!e && e.path === '/home/dev/work/atlas-api/README.md') || JSON.stringify(e); }]]),

  // ---------------------------------------------------------------- diagrams (US-154, DEC-191)
  C('PD-21', A, 'US-031: a link in the session folder is listed, with its own icon, and never entered: nothing that lies behind it is offered (TP); a folder that is no link is entered (TN)', ['US-031'], ['SC-21'], 'P', [
    ['do', 'the computer also reports what lies behind two links', (Fam) => {
      const row = (path, type, more) => Object.assign({ path, type, name: path.split('/').pop() }, more);
      Fam.store.update('files.p-atlas-web', (l) => l.concat([row('shared/keys.txt', 'file'), row('shared/deep/a.ts', 'file'), row('src/up', 'symlink', { symlinkTarget: '..' }), row('src/up/README.md', 'file'), row('sharedish.txt', 'file')]));
    }],
    ['assert', 'the links are in the list, what is behind them is not', (Fam) => { const l = Fam.lib.chat.composer.filesOf('s05').map((e) => e.path); const behind = l.filter((p) => /^(shared|src\/up)\//.test(p)); return (l.includes('shared') && l.includes('src/up') && l.includes('sharedish.txt') && l.includes('src/app.ts') && !behind.length) || JSON.stringify([behind, l.length]); }]]),
  C('PD-12', 'files', 'US-154: a diagram of any kind with more than 400 words waits for a tap, whether spaces or punctuation separate them (TP); 400 words of it draw (TN)', ['US-154'], ['SC-15'], 'P', [
    chat(BUSY),
    ['do', 'check each kind at 400 and 401 words', (Fam) => {
      const { check } = Fam.lib.files.mermaid; window.__m = null; const fill = (n) => Array.from({ length: Math.ceil(n / 40) }, (_, l) => Array.from({ length: Math.min(40, n - l * 40) }, () => 'a').join(' '));
      const kinds = { flow: (n) => 'graph LR\n' + fill(n - 4).map((t, i) => ' n' + i + '["' + t + '"]').join('\n'), mind: (n) => 'mindmap\n r\n' + fill(n - 2).map((t) => '  ' + t).join('\n'), sequence: (n) => 'sequenceDiagram\n' + fill(n - 1).map((t) => ' A->>B: ' + t).join('\n') };
      const words = (s) => Math.max((s.match(/\S+/g) || []).length, (s.match(/[\p{L}\p{N}_]+/gu) || []).length);
      (async () => {
        const bad = [];
        for (const [kind, make] of Object.entries(kinds)) {
          let n = 401; while (words(make(n)) > 400) n -= 1;
          const at = make(n); const over = make(n + 401 - words(at));
          const [low, high] = [await check(at), await check(over)];
          if (low.gate || low.error) bad.push(kind + ' at ' + words(at) + ': ' + (low.gate || low.error)); if (!/Large diagram \(4\d\d words\)/.test(high.gate || '')) bad.push(kind + ' at ' + words(over) + ': ' + (high.gate || 'draws'));
        }
        const commas = await check('graph LR\n A["' + Array.from({ length: 140 }, () => 'a').join(',') + '"]\n B["' + Array.from({ length: 140 }, () => 'a').join(',') + '"]\n C["' + Array.from({ length: 140 }, () => 'a').join(',') + '"]');
        if (!/words/.test(commas.gate || '')) bad.push('separated by commas: ' + (commas.gate || 'draws'));
        window.__m = bad;
      })();
    }],
    ['assert', 'only the ones past the limit wait', () => (window.__m && !window.__m.length) || JSON.stringify(window.__m), null, { timeout: 28000 }]]),

  // ---------------------------------------------------------------- a question in the terminal (US-041.10, P-212)
  C('PD-13', A, 'US-041: every row of a question title in the terminal stands behind the bar, the first one too, so a title that reads like an option cannot pass for one (TP); the options keep their own rows (TN)', ['US-041', 'US-035'], ['SC-16'], 'P', [
    chat(BUSY),
    ['do', 'draw titles that begin like an option', (Fam) => {
      const draw = (question, cols) => { let text = ''; const term = Fam.lib.chat.pty.create({ scenario: 'dialog', card: { kind: 'question', question, options: ['Yes', 'No'] }, session: { cwd: '/h' }, cols, rows: 30, write: (t) => { text += t; }, after: () => {}, onDialog: () => {} }); term.start(); term.dispose(); return text.replace(/\u001b\[[0-9;?]*[A-Za-z]/g, '').split('\r\n'); };
      window.__pd = ['\u276f 1. Allow once', '2. Yes, and never ask again', 'Pick one, 1. Yes or 2. No, and then some more words that wrap'].flatMap((q) => [30, 80].map((cols) => ({ q, cols, lines: draw(q, cols) })));
    }],
    ['assert', 'no row before the options starts without the bar, and two rows start like an option', () => {
      const bad = window.__pd.filter(({ lines, cols }) => { const gap = lines.indexOf(''); return lines.slice(0, gap).some((l) => !l.startsWith('  \u2502 ')) || lines.filter((l) => /^\s*(?:\u276f\s*)?\d+\. /.test(l)).join() !== '\u276f 1. Yes,  2. No' || lines.some((l) => l.length > cols); });
      return !bad.length || JSON.stringify(bad[0]);
    }]]),
];
