'use strict';
// Parity batches B4 and B6 (2026-12-23, US-214..US-221): chat history, prompt recall, the flat session menu and Manage directory,
// Focus view, the cache lifetime, loading and starting, Continue here, compaction, replies written line by line, and a chat that
// follows actions made elsewhere. Positive and negative runs. Step functions are serialised into the page: no closure over this file.
const { C } = require('../c.js');
const A = 'chat';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const BUSY = 'Fix flaky login test'; // s01, working
const IDLE = 'Update README badges'; // s05, done and idle
const PANEL = 'Explore caching'; // s08, open in Visual Studio Code
const MORE = ['tap', '=More actions'];
const PUT = (sid, entries) => ['do', 'put ' + entries.length + ' entries in the transcript of ' + sid, (Fam, a) => { Fam.store.set('transcripts.' + a.sid, a.entries.map((e, i) => Object.assign({ id: 'cp' + i, ts: Fam.clock.now() - (a.entries.length - i) * 60000 }, e))); }, { sid, entries }];
const YOU = (text) => ({ type: 'user', text, send: 'sent' });
const AI = (text) => ({ type: 'assistant', text });
const MANY = (n) => Array.from({ length: n }, (_, i) => YOU('prompt number ' + (i + 1)));
const HARDWARE = ['toggle', 'Hardware keyboard attached', true];
const BOX = (want) => ['assert', 'the message box holds ' + JSON.stringify(want), (Fam, a) => { const f = document.querySelector('[data-screen="SC-15"] .chat02-field'); return (!!f && f.value === a) || (f ? JSON.stringify(f.value) : 'no box'); }, want];
const FOCUS_BOX = ['do', 'put the caret in the message box', () => { const f = document.querySelector('[data-screen="SC-15"] .chat02-field'); f.focus(); f.setSelectionRange(f.value.length, f.value.length); }];
const NOT_SENT = (sid) => ['assert', 'nothing was sent or held', (Fam, a) => { const list = Fam.store.get('transcripts.' + a) || []; return (!list.some((e) => e.type === 'user' && String(e.id).indexOf('cp') !== 0) && !(Fam.store.get('ui.queue.' + a) || []).length) || JSON.stringify(list.slice(-2)); }, sid];
const PATCH = (sid, fields) => ['do', 'the computer changes the session ' + sid, (Fam, a) => Fam.store.patchById('sessions', a.sid, a.fields), { sid, fields }];
const NO_NULL = ['assert', 'no "null" or "undefined" is shown', () => !/\b(null|undefined|NaN)\b/.test(document.querySelector('.fam-app').innerText) || document.querySelector('.fam-app').innerText.match(/.{0,40}\b(null|undefined|NaN)\b.{0,40}/)[0]];
// A whole touch press on the message box that the system reads as a long press (context menu), with the finger lifted again.
const PRESS = (title) => ['do', title, () => {
  const f = document.querySelector('.chat02-field');
  const box = f.getBoundingClientRect();
  const at = { bubbles: true, cancelable: true, pointerType: 'touch', clientX: box.left + box.width / 2, clientY: box.top + box.height / 2 };
  f.dispatchEvent(new PointerEvent('pointerdown', at));
  f.dispatchEvent(new MouseEvent('contextmenu', at));
  f.dispatchEvent(new PointerEvent('pointerup', at));
}];

// What stands on the screen of the app lock, and the screens of a chat that is deleted while it is locked.
const DELETE_S05 = ['do', 'the session is deleted on the computer', (Fam) => Fam.store.removeById('sessions', 's05')];
const LOCK_SHOWN = (title) => ['assert', title, () => (Fam.lock.isLocked() && !!document.querySelector('[data-screen="SC-43"]')) || 'locked=' + Fam.lock.isLocked() + ' shown=' + !!document.querySelector('[data-screen="SC-43"]')];
const SHOWN = (id, want) => ['assert', id + (want ? ' stays' : ' is closed'), (Fam, a) => !!document.querySelector('[data-screen="' + a.id + '"]') === a.want || (a.want ? 'closed' : 'still open'), { id, want }];

module.exports = [
  // ---------------------------------------------------------------- chat history (US-214)
  C('BC-CH1', A, 'US-214: Chat history lists your prompts newest first; a search finds both sides with "You" or "AI" and the words marked; a tap scrolls to the message and tints it (TP)', ['US-214'], ['SC-15', 'SC-104'], 'N', [
    chat(IDLE), PUT('s05', [YOU('Fix the Café badge'), AI('I changed the **badge** row.'), YOU('Now the licence')]), MORE, ['tap', 'Chat history'],
    ['assert', 'your prompts only, newest first', () => { const t = Array.from(document.querySelectorAll('[data-screen="SC-104"] .sc104-row__text')).map((e) => e.textContent); return t.join('|') === 'Now the licence|Fix the Café badge' || t.join('|'); }],
    ['type', 'field:Search this chat', 'BADGE'],
    ['assert', 'both sides, newest first, the hit marked, the accents and case aside', () => { const rows = Array.from(document.querySelectorAll('[data-screen="SC-104"] .sc104-row')); const got = rows.map((r) => r.querySelector('.sc104-row__role').textContent + ':' + r.querySelector('mark').textContent); return got.join('|') === 'AI:badge|You:badge' || got.join('|'); }],
    ['type', 'field:Search this chat', 'cafe'], ['see', '1 message'], ['tap', '/Fix the Café badge/'],
    ['assert', 'the sheet closed and the message is tinted and has the focus', () => { const hit = document.querySelector('[data-screen="SC-15"] .fam-tx-item.sc15-hit'); return (!document.querySelector('[data-screen="SC-104"]') && !!hit && hit.textContent.indexOf('Fix the Café badge') >= 0 && document.activeElement === hit) || 'not jumped'; }],
    ['adv', 1600], ['assert', 'the tint is gone', () => !document.querySelector('.sc15-hit') || 'still tinted'], NO_NULL]),
  C('BC-CH2', A, 'US-214: no match, no messages and no connection each say so; tool output and thoughts are never searched (TN)', ['US-214'], ['SC-104'], 'P', [
    chat(IDLE), PUT('s05', [YOU('list the files'), { type: 'tool', tool: 'Bash', input: { command: 'ls' }, output: 'secretname.txt', status: 'ok' }, { type: 'thinking', text: 'secretname is here' }]), MORE, ['tap', 'Chat history'],
    ['type', 'field:Search this chat', 'secretname'], ['see', 'No matches.'], ['type', 'field:Search this chat', ''], ['see', '1 message'],
    PUT('s05', []), ['see', 'No messages yet.'],
    ['do', 'the computer goes offline', (Fam) => Fam.store.set('ui.forceState', 'offline')], ['see', 'Needs a connection to Studio desktop.'], NO_NULL]),
  C('BC-CH3', A, 'US-214: 120 prompts come in pages of 50 with no cap; a hit far up is drawn before the jump (limit)', ['US-214'], ['SC-104', 'SC-15'], 'P', [
    chat(IDLE), PUT('s05', MANY(120)), MORE, ['tap', 'Chat history'], ['see', '120 messages'],
    ['assert', 'the first page holds 50', () => document.querySelectorAll('.sc104-row').length === 50 || String(document.querySelectorAll('.sc104-row').length)],
    ['tap', 'Show more'], ['tap', 'Show more'],
    ['assert', 'all 120, and no button left', () => (document.querySelectorAll('.sc104-row').length === 120 && document.querySelector('.sc104-more').hidden) || 'not all'],
    ['tap', '/^prompt number 1 /'],
    ['assert', 'the first message is on the page and tinted', () => { const hit = document.querySelector('.fam-tx-item.sc15-hit'); return (!!hit && /prompt number 1(?!\d)/.test(hit.textContent)) || 'not drawn'; }]]),
  C('BC-CH4', A, 'US-214: from 600 dp the app bar has a Chat history button; on a phone it is the first chat item of the menu', ['US-214'], ['SC-15', 'SC-104'], 'N', [
    chat(IDLE),
    ['assert', 'the button only from 600 dp', () => { const narrow = Fam.layout.get().sizeClass === 'compact'; const b = document.querySelector('.fam-appbar [data-view="history"]'); return (narrow ? !b : !!b) || 'narrow=' + narrow + ' button=' + !!b; }],
    MORE, ['assert', 'first chat item', () => { const names = Array.from(document.querySelectorAll('[role=menu] [role=menuitem]')).map((e) => e.innerText.trim()); const first = names.filter((n) => n !== 'Files')[0]; return /^Chat history/.test(first) || names.join('|'); }]]),
  // ---------------------------------------------------------------- prompt recall (US-215)
  C('BC-RC1', A, 'US-215: with a hardware keyboard Up walks your prompts newest first, Down returns and the draft comes back; nothing is sent (TP)', ['US-215'], ['SC-15'], 'N', [
    chat(IDLE), PUT('s05', [YOU('first prompt'), AI('ok'), YOU('second prompt'), YOU('second prompt')]), HARDWARE, ['type', 'field:Message', 'my draft'], FOCUS_BOX,
    ['do', 'caret to the start', () => document.activeElement.setSelectionRange(0, 0)],
    ['press', 'ArrowUp'], BOX('second prompt'), ['press', 'ArrowUp'], BOX('first prompt'), ['press', 'ArrowUp'], BOX('first prompt'),
    ['press', 'End'], ['press', 'ArrowDown'], BOX('second prompt'), ['press', 'ArrowDown'], BOX('my draft'),
    ['assert', 'the stored draft never changed', () => Fam.store.get('ui.drafts.s05') === 'my draft' || String(Fam.store.get('ui.drafts.s05'))], NOT_SENT('s05')]),
  C('BC-RC2', A, 'US-215: without a hardware keyboard, on a later or wrapped line, or with a modifier, Up is left to the box (TN)', ['US-215'], ['SC-15'], 'P', [
    chat(IDLE), PUT('s05', [YOU('old prompt')]), ['type', 'field:Message', ''], FOCUS_BOX, ['press', 'ArrowUp'], BOX(''),
    HARDWARE, ['type', 'field:Message', 'line one\nline two'], FOCUS_BOX, ['press', 'ArrowUp'], BOX('line one\nline two'),
    ['type', 'field:Message', 'a long line that wraps in the box '.repeat(6)], FOCUS_BOX, ['press', 'ArrowUp'],
    ['assert', 'the wrapped text stays', () => document.querySelector('.chat02-field').value.indexOf('a long line') === 0 || document.querySelector('.chat02-field').value],
    ['type', 'field:Message', ''], FOCUS_BOX, ['press', 'Shift+ArrowUp'], BOX(''), ['press', 'ArrowDown'], BOX(''), ['press', 'ArrowUp'], BOX('old prompt')]),
  C('BC-RC3', A, 'US-215: "Previous prompts" in "+" lists them; a tap puts the text in the box, after a draft, and never sends', ['US-215'], ['SC-15', 'SC-104'], 'N', [
    chat(IDLE), PUT('s05', [YOU('run the tests'), YOU('update the readme')]), ['tap', 'Add to message'], ['tap', 'Previous prompts'], ['see', 'Previous prompts'],
    ['tap', '/run the tests/'], BOX('run the tests'), ['tap', 'Add to message'], ['tap', 'Previous prompts'], ['tap', '/update the readme/'], BOX('run the tests\n\nupdate the readme'), NOT_SENT('s05')]),
  C('BC-RC4', A, 'US-215: a touch long press on the empty box opens the list; with text in the box it does not (TP and TN)', ['US-215'], ['SC-15', 'SC-104'], 'P', [
    chat(IDLE), PUT('s05', [YOU('run the tests')]),
    PRESS('long press the empty box'), ['see', 'Previous prompts'], ['press', 'Escape'],
    ['type', 'field:Message', 'typing'], PRESS('long press a box with text'),
    ['assert', 'no list', () => !document.querySelector('[data-screen="SC-104"]') || 'opened']]),
  C('BC-RC5', A, 'US-215: a quote or an answer put in the box while a prompt is recalled goes into the draft, which is never lost', ['US-215'], ['SC-15'], 'P', [
    chat(IDLE), PUT('s05', [YOU('old prompt'), AI('an answer to quote')]), HARDWARE, ['type', 'field:Message', 'my draft'], FOCUS_BOX,
    ['do', 'caret to the start', () => document.activeElement.setSelectionRange(0, 0)], ['press', 'ArrowUp'], BOX('old prompt'),
    ['tripleclick', 'an answer to quote'], ['tap', 'Quote selection'], BOX('my draft\n> an answer to quote\n'),
    ['assert', 'the stored draft is the box', () => Fam.store.get('ui.drafts.s05') === 'my draft\n> an answer to quote\n' || JSON.stringify(Fam.store.get('ui.drafts.s05'))],
    FOCUS_BOX, ['do', 'caret to the start', () => document.activeElement.setSelectionRange(0, 0)], ['press', 'ArrowUp'], BOX('old prompt'),
    ['do', 'an answer button puts its text in the box', (Fam) => Fam.bus.emit('chat:composer:put', { sessionId: 's05', text: 'O-4: yes' })],
    BOX('my draft\n> an answer to quote\n\nO-4: yes'), NOT_SENT('s05')]),
  // ---------------------------------------------------------------- session menu and Manage directory (US-216)
  C('BC-SM1', A, 'US-216: the chat menu is one flat list with the familiar-vscode labels in order, the destructive item last and red, no submenu', ['US-216'], ['SC-15'], 'N', [
    chat(IDLE), MORE,
    ['assert', 'labels in order', () => {
      const names = Array.from(document.querySelectorAll('[role=menu] [role=menuitem]')).map((e) => e.querySelector('.fam-menu__label') ? e.querySelector('.fam-menu__label').textContent.trim() : e.innerText.trim().split('\n')[0]);
      const want = ['Open in Terminal', 'Rename session…', 'Change directory…', 'Add directory…', 'Manage directory…', 'Compact conversation', 'Restart', 'Dismiss background…', 'Copy title', 'Copy session ID', 'Copy directory', 'Delete session…'];
      let at = -1;
      const out = want.filter((w) => { const i = names.indexOf(w); if (i > at) { at = i; return false; } return true; });
      if (out.length) return 'out of order or missing: ' + out.join() + ' in ' + names.join('|');
      return (names[names.length - 1] === 'Delete session…' && !names.some((n) => /Session actions|Add folder|Move to folder|Remove from Background|Delete permanently/.test(n))) || names.join('|');
    }],
    ['assert', 'Delete is the danger item', () => { const d = Array.from(document.querySelectorAll('[role=menu] .fam-menu__item.is-danger')).map((e) => e.innerText.trim()); return d.some((t) => /^Delete session/.test(t)) && !d.some((t) => /Dismiss/.test(t)) || d.join(); }]]),
  C('BC-SM2', A, 'US-216: Manage directory shows the primary, the added and the settings directories, follows changes and points to /permissions', ['US-216'], ['SC-106'], 'N', [
    chat(IDLE), MORE, ['tap', 'Manage directory'], ['see', 'Primary'], ['see', 'Added in this session'], ['see', 'From settings'], ['see', '~/work/design-tokens'], ['see', 'None'],
    ['do', 'a directory is added at the computer', (Fam) => Fam.store.append('transcripts.s05', { id: 'cp-dir', type: 'system', kind: 'folder-added', path: '/home/dev/work/shared-ui', ts: Fam.clock.now(), text: 'Added' })],
    ['see', '/home/dev/work/shared-ui'], ['see', 'To remove a directory, run /permissions in the terminal.'], NO_NULL,
    ['tap', 'Open Terminal'], ['assert', 'the terminal view', () => Fam.router.activeSupport() === 'SC-16' || String(Fam.router.activeSupport())]]),
  C('BC-SM3', A, 'F-119: a directory whose name holds an invisible or control character is refused; ordinary Unicode names are not (TP and TN)', ['US-216'], ['SC-12'], 'P', [
    chat(IDLE),
    ['assert', 'refused and accepted names', () => {
      const f = Fam.lib.sessions.folders;
      const bad = ['/home/dev/a\u200Bb', '/home/dev/a\u202Eb', '/home/dev/a\nb', '/home/dev/\u2066x', '/home/dev/a\u00ADb'];
      const good = ['/home/dev/café', '/home/dev/proyek baru', '/home/dev/日本', '/home/dev/a-b_c.d'];
      const wrong = bad.filter((p) => !/invisible/.test(f.check('s05', p))).concat(good.filter((p) => f.check('s05', p) !== ''));
      return wrong.length === 0 || JSON.stringify(wrong);
    }]]),
  C('BC-SM4', A, 'US-216: Add directory is off with its reason for a session that is not running; Manage directory still opens (TN)', ['US-216'], ['SC-15'], 'P', [
    chat(PANEL), MORE,
    ['assert', 'off, with the reason', () => { const b = Array.from(document.querySelectorAll('[role=menuitem]')).find((e) => /^Add directory/.test(e.innerText.trim())); return (!!b && b.disabled && /Read-only|open in Visual Studio Code/i.test(b.innerText + b.title)) || (b ? b.innerText : 'no item'); }],
    ['assert', 'Manage directory is offered', () => Array.from(document.querySelectorAll('[role=menuitem]')).some((e) => /^Manage directory/.test(e.innerText.trim()) && !e.disabled) || 'off']]),
  // ---------------------------------------------------------------- compaction (US-218)
  C('BC-CP1', A, 'US-218: Compact now during a turn is held ("Compacts when this turn ends."), once, and runs at the turn end: divider with percent and time, no /compact bubble', ['US-218'], ['SC-15', 'SC-88'], 'N', [
    chat(BUSY), ['tap', 'Context 62'], ['see', 'Compacts when this turn ends.'], ['tap', 'Compact now'], ['see', 'Compacts when this turn ends.'],
    ['tap', 'Context 62'], ['assert', 'a second request is off', () => { const b = document.querySelector('[data-screen="SC-88"] .sc88-action'); return (!!b && b.disabled) || 'enabled'; }], ['press', 'Escape'],
    ['assert', 'one held compaction, only removable', () => { const q = Fam.store.get('ui.queue.s01') || []; const item = document.querySelector('.chat02-queue__item'); const acts = item ? Array.from(item.querySelectorAll('[data-act]')).map((b) => b.dataset.act).join() : ''; return (q.length === 1 && q[0].compact === true && acts === 'Remove') || JSON.stringify([q, acts]); }],
    ['do', 'the turn ends', (Fam) => Fam.store.patchById('sessions', 's01', { state: 'done', status: 'idle', workingSince: null })], ['adv', 600], ['see', 'Compacting conversation'], ['adv', 5000],
    ['scrollto', '/Compacted · \\d+% of 1M context · \\d\\d:\\d\\d/'],
    ['assert', 'no /compact bubble and nothing held', () => (!(Fam.store.get('transcripts.s01') || []).some((e) => e.text === '/compact') && !(Fam.store.get('ui.queue.s01') || []).length) || 'left'], NO_NULL]),
  C('BC-CP3', A, 'US-218: with a queued message ahead, a held compaction says it waits for the queued messages; once that one is removed it says it runs at the turn end', ['US-218'], ['SC-15', 'SC-88'], 'N', [
    chat(BUSY), ['type', 'field:Message', 'first this'], ['tap', 'Queue message'],
    ['tap', 'Context 62'], ['see', 'Compacts after the queued messages are sent or removed.'], ['notsee', 'Compacts when this turn ends.'], ['tap', 'Compact now'], ['see', 'Compacts after the queued messages are sent or removed.'], ['notsee', 'Compacts when this turn ends.'],
    ['do', 'remove the queued message', () => { document.querySelector('.chat02-queue__act[data-act="Remove"]').click(); }], ['adv', 300],
    
    ['assert', 'the held compaction is alone and reads that it runs at the turn end', () => { const tags = Array.from(document.querySelectorAll('.chat02-queue__tag'), (e) => e.textContent); return tags.join('|') === 'Compacts when this turn ends.' || tags.join('|'); }]]),
  C('BC-CP2', A, 'US-218: a "Prompt is too long" row offers Compact now; another error does not (TP and TN); an automatic compaction reads "Auto-compacted"', ['US-218'], ['IS-27', 'SC-15'], 'N', [
    chat(IDLE), ['script', 'IS-27'], ['see', 'Prompt is too long.'], ['tap', 'Compact now'], ['see', 'Compacting conversation'], ['adv', 5000], ['see', '/Compacted · \\d+% of 1M context/'],
    PUT('s05', [YOU('x'), { type: 'error', text: 'Overloaded. Try again.' }, { type: 'compaction', auto: true, before: 970000, after: 90000, limit: 1000000 }, { type: 'compaction' }]),
    ['see', '/Auto-compacted · 97% of 1M context · \\d\\d:\\d\\d/'], ['notsee', 'Compact now'], NO_NULL]),
  // ---------------------------------------------------------------- Focus view, the time, the cache clock (US-217, US-219)
  C('BC-FV1', A, 'US-217: Focus view keeps tool calls, diffs and thoughts as one-line headers that a tap opens; off again the view is as before', ['US-217'], ['SC-15'], 'N', [
    chat(IDLE), PUT('s05', [YOU('go'), { type: 'thinking', text: 'private thought' }, { type: 'tool', tool: 'Bash', input: { command: 'npm test' }, output: '20 passed', status: 'ok' }, { type: 'diff', path: 'src/a.ts', diff: '@@ -1 +1 @@\n-a\n+b', added: 1, removed: 1 }, AI('done')]),
    ['do', 'turn Focus view on', (Fam) => Fam.store.set('ui.focusView', true)], ['see', 'Ran a command'], ['see', 'Edited a.ts'], ['see', 'Thinking'], ['notsee', 'private thought'], ['notsee', '20 passed'],
    ['tap', '/Ran a command/'], ['see', 'npm test'], ['tap', '/Edited a.ts/'], ['see', 'src/a.ts'],
    ['do', 'turn it off', (Fam) => Fam.store.set('ui.focusView', false)], ['notsee', 'Edited a.ts'], ['see', 'src/a.ts']]),
  C('BC-TM1', A, 'F-114: the time of your message stands above its bubble', ['US-217'], ['SC-15'], 'P', [
    chat(IDLE), PUT('s05', [YOU('when')]),
    ['assert', 'above', () => { const t = document.querySelector('.fam-tx-user time'); const b = document.querySelector('.fam-tx-user .fam-tx-bubble'); return (!!t && !!b && t.getBoundingClientRect().bottom <= b.getBoundingClientRect().top + 1) || 'not above'; }]]),
  C('BC-CC1', A, 'US-219: the cache clock is a button; 5 min or 1 hour with the current one marked; a choice saves and holds for the next reply', ['US-219'], ['SC-15', 'SC-105'], 'N', [
    chat(IDLE), PUT('s05', [YOU('hi'), { type: 'assistant', text: 'hello', cache: { ttl: '5m', tokens: 100 } }]),
    ['do', 'press the clock (in the footer or its overflow menu)', () => { const c = document.querySelector('.chat02-clock'); if (c.dataset.overflow === 'true') { document.querySelector('.chat02-btn--more').click(); Array.from(document.querySelectorAll('[role=menuitem]')).find((e) => /cache/i.test(e.innerText)).click(); } else c.click(); }],
    ['see', 'Cache lifetime'], ['assert', '5 min is current', () => document.querySelector('.sc105-choice[data-ttl="5m"]').getAttribute('aria-pressed') === 'true' || 'not marked'],
    ['tap', '1 hour'], ['see', 'Saving...'], ['adv', 700], ['see', 'Saved'],
    ['assert', 'marked and written', () => (document.querySelector('.sc105-choice[data-ttl="1h"]').getAttribute('aria-pressed') === 'true' && Fam.store.get('ui.agentConfig.c-studio.promptCacheTtl') === '1h') || 'not written'],
    ['assert', 'the next reply uses it', () => { Fam.lib.chat.turns.append('s05', { id: 'cc-next', type: 'assistant', text: 'again' }); return (Fam.store.get('transcripts.s05').find((e) => e.id === 'cc-next').cache.ttl === '1h') || 'old lifetime'; }], NO_NULL]),
  C('BC-CC2', A, 'US-219: a failed write says "Could not save." and keeps the old choice; offline the choices are off (TN)', ['US-219'], ['SC-105'], 'P', [
    chat(IDLE), ['do', 'open the popover', (Fam) => Fam.ui.open('SC-105', { sessionId: 's05' })],
    ['do', 'the computer refuses writes', (Fam) => Fam.store.set('ui.forceState', 'error')], ['tap', '1 hour'], ['adv', 700], ['see', 'Could not save.'],
    ['assert', 'nothing written', () => !Fam.store.get('ui.agentConfig.c-studio.promptCacheTtl') || 'written'],
    ['do', 'offline', (Fam) => Fam.store.set('ui.forceState', 'offline')], ['see', 'Needs a connection to Studio desktop.'],
    ['assert', 'both off', () => Array.from(document.querySelectorAll('.sc105-choice')).every((b) => b.disabled) || 'on']]),
  // ---------------------------------------------------------------- loading, starting, Continue here (US-220)
  C('BC-LD1', A, 'US-220: loading shows nothing under 150 ms, then a bar and one line, after 10 s the slow line (limit)', ['US-220'], ['SC-15'], 'P', [
    chat(IDLE), ['do', 'the transcript is being read', (Fam) => Fam.store.set('ui.forceState', 'loading')], ['adv', 100],
    ['assert', 'nothing yet', () => document.querySelector('.chat08-opening').hidden === true || 'shown'],
    ['adv', 100], ['see', 'Loading this session...'], ['notsee', 'This is taking longer than usual.'], ['adv', 10000], ['see', 'This is taking longer than usual.'],
    ['do', 'it arrives', (Fam) => Fam.store.set('ui.forceState', 'auto')], ['notsee', 'Loading this session...']]),
  C('BC-LD2', A, 'US-220: a new session takes messages while it starts and sends them once; a failed start keeps them, says so and Retry sends them', ['US-220'], ['IS-28', 'SC-14', 'SC-15'], 'P', [
    ['go', '#/inbox'], ['script', 'IS-28'], ['type', 'field:Prompt', 'start here'], ['tap', '=Start session'], ['tapif', 'Not now'], ['adv', 200], ['see', 'Starting the session...'],
    ['type', 'field:Message', 'held one'], ['tap', 'Queue message'], ['adv', 2000], ['see', 'Could not start the session.'], ['see', 'held one'],
    ['type', 'field:Message', 'still typing'], ['tap', '=Retry'], ['adv', 200], ['see', 'Starting the session...'], ['adv', 4000], ['notsee', 'Could not start the session.'],
    ['assert', 'the held message is waiting for the turn or sent once, the typed text stays', () => {
      const s = Fam.store.get('sessions').find((x) => x.firstPrompt === 'start here');
      const sent = (Fam.store.get('transcripts.' + s.id) || []).filter((e) => e.text === 'held one').length;
      const held = (Fam.store.get('ui.queue.' + s.id) || []).filter((e) => e.text === 'held one').length;
      return (sent + held === 1 && document.querySelector('.chat02-field').value === 'still typing') || JSON.stringify([sent, held, document.querySelector('.chat02-field').value]);
    }], NO_NULL]),
  C('BC-CT1', A, 'US-221: Continue here asks first; Cancel stays read-only; confirmed, the tab closes and the chat is live', ['US-221'], ['SC-15'], 'N', [
    chat(PANEL), ['tap', '=Continue here'], ['see', 'The tab on Studio desktop closes.'], ['notsee', 'stay held'], ['tap', 'Cancel'],
    ['assert', 'still read-only', () => Fam.store.get('sessions').find((s) => s.id === 's08').inPanel === true || 'taken'],
    ['tap', '=Continue here'], ['tap', '=Continue here'], ['see', 'Now running in the background'],
    ['assert', 'writable', () => { const s = Fam.store.get('sessions').find((x) => x.id === 's08'); return (s.inPanel === false && !!document.querySelector('[data-screen="SC-15"] .chat02-field') && !document.querySelector('.chat02-box').hidden) || 'read-only'; }]]),
  C('BC-CT2', A, 'US-221: where the tab cannot be closed (terminal attach, offline, another window) the steps are shown and nothing changes (TN)', ['US-221'], ['SC-15', 'SC-18'], 'P', [
    chat(PANEL), PATCH('s08', { inPanel: false, inOtherWindow: true }), ['tap', '=Continue here'], ['see', 'How to continue here'], ['notsee', 'closes.'], ['press', 'Escape'],
    PATCH('s08', { inPanel: true, inOtherWindow: false }), ['do', 'offline', (Fam) => Fam.store.set('ui.forceState', 'offline')], ['tap', '=Continue here'], ['see', 'How to continue here'],
    ['assert', 'unchanged', () => Fam.store.get('sessions').find((s) => s.id === 's08').inPanel === true || 'changed']]),
  C('BC-CT3', A, 'US-221: a takeover sends nothing: a queued message stays held until "Send now", and what is queued after it waits behind it (TP and TN)', ['US-221', 'US-194'], ['SC-15'], 'N', [
    chat(PANEL), ['do', 'a message was queued before the panel took the session', (Fam) => Fam.store.set('ui.queue.s08', [{ id: 'q-held', text: 'held: deploy now' }])],
    ['tap', '=Continue here'], ['see', 'Queued messages stay held until you send them.'], ['tap', '=Continue here'], ['adv', 3000], ['see', 'Held until you send it'],
    ['do', 'another one is queued', (Fam) => Fam.store.append('ui.queue.s08', { id: 'q-later', text: 'and then this' })], ['adv', 3000],
    ['assert', 'nothing was sent', () => ((Fam.store.get('ui.queue.s08') || []).length === 2 && !Fam.store.get('transcripts.s08').some((e) => e.text === 'held: deploy now' || e.text === 'and then this')) || JSON.stringify(Fam.store.get('ui.queue.s08'))],
    ['tap', '/Send now queued message: held: deploy now/'], ['adv', 900],
    ['assert', 'the held one is sent once, the later one still waits for the turn', () => (Fam.store.get('transcripts.s08').filter((e) => e.text === 'held: deploy now').length === 1 && (Fam.store.get('ui.queue.s08') || []).length === 1) || JSON.stringify(Fam.store.get('ui.queue.s08'))],
    ['adv', 12000], ['assert', 'then it goes by itself', () => Fam.store.get('transcripts.s08').filter((e) => e.text === 'and then this').length === 1 || JSON.stringify(Fam.store.get('ui.queue.s08'))]]),
  // ---------------------------------------------------------------- replies line by line (US-222)
  C('BC-ST1', A, 'US-222: a reply appears line by line and the turn ends after its last line; with the setting off it appears whole (TP and TN)', ['US-222'], ['SC-15', 'SC-39'], 'P', [
    chat(IDLE), ['do', 'a turn with a four line reply', (Fam) => { Fam.store.patchById('sessions', 's05', { state: 'working', status: 'busy' }); Fam.lib.chat.turns.run('s05', [{ at: 100, append: [{ id: 'st-1', type: 'assistant', text: 'line one\nline two\nline three\n**line four**' }], end: true }]); }],
    ['adv', 150], ['assert', 'the first line, still working', () => { const e = Fam.store.get('transcripts.s05').find((x) => x.id === 'st-1'); return (e.streaming === true && e.text === 'line one' && Fam.store.get('sessions').find((s) => s.id === 's05').state === 'working') || JSON.stringify(e); }],
    ['adv', 100], ['see', 'line two'], ['notsee', 'line four'], ['adv', 500],
    ['assert', 'whole, formatted, the turn over', () => { const e = Fam.store.get('transcripts.s05').find((x) => x.id === 'st-1'); return (e.streaming === false && Array.from(document.querySelectorAll('.fam-tx-assistant strong')).some((s) => s.textContent === 'line four') && Fam.store.get('sessions').find((s) => s.id === 's05').state === 'done') || JSON.stringify(e); }],
    ['do', 'setting off', (Fam) => { Fam.store.set('app.streamReplies', false); Fam.store.patchById('sessions', 's05', { state: 'working', status: 'busy' }); Fam.lib.chat.turns.run('s05', [{ at: 100, append: [{ id: 'st-2', type: 'assistant', text: 'a\nb\nc' }], end: true }]); }],
    ['adv', 150], ['assert', 'whole at once', () => { const e = Fam.store.get('transcripts.s05').find((x) => x.id === 'st-2'); return (!e.streaming && e.text === 'a\nb\nc') || JSON.stringify(e); }]]),
  C('BC-ST2', A, 'US-222: Stop keeps the lines already written; a reply of 20,000 lines is drawn in at most 40 steps (limit)', ['US-222'], ['SC-15'], 'P', [
    chat(IDLE), ['do', 'start a long reply', (Fam) => { Fam.store.patchById('sessions', 's05', { state: 'working', status: 'busy' }); window.__st = { steps: 0 }; Fam.lib.chat.turns.run('s05', [{ at: 100, append: [{ id: 'st-3', type: 'assistant', text: 'x\n'.repeat(20000) }], end: true }]); Fam.store.subscribe('transcripts.s05', () => { window.__st.steps += 1; }); }],
    ['adv', 350], ['do', 'stop', (Fam) => Fam.lib.chat.turns.interrupt('s05')], ['adv', 5000],
    ['assert', 'partial, not streaming, no more patches', () => { const e = Fam.store.get('transcripts.s05').find((x) => x.id === 'st-3'); return (e.streaming === false && e.text.length > 0 && e.text.length < 40000 && window.__st.steps < 10) || JSON.stringify([e.streaming, e.text.length, window.__st.steps]); }],
    ['do', 'let one run out', (Fam) => { Fam.store.patchById('sessions', 's05', { state: 'working', status: 'busy' }); window.__st.steps = 0; Fam.lib.chat.turns.run('s05', [{ at: 100, append: [{ id: 'st-4', type: 'assistant', text: 'y\n'.repeat(20000) }], end: true }]); }],
    ['adv', 6000], ['assert', 'at most 40 drawings and the end', () => { const e = Fam.store.get('transcripts.s05').find((x) => x.id === 'st-4'); return (e.streaming === false && window.__st.steps <= 42) || String(window.__st.steps); }]]),
  // ---------------------------------------------------------------- actions from elsewhere (US-223)
  C('BC-DL1', A, 'US-223: the delete question names the queued messages; deleting drops them, closes the chat\'s pane and viewers; a restore opens the chat again', ['US-223'], ['SC-56', 'SC-15', 'SC-106'], 'N', [
    chat(IDLE), ['do', 'two held messages', (Fam) => Fam.store.set('ui.queue.s05', [{ id: 'q1', text: 'one' }, { id: 'q2', text: 'two' }])],
    ['do', 'ask to delete', (Fam) => { Fam.store.patchById('sessions', 's05', { state: 'done' }); Fam.ui.open('SC-56', { sessionIds: 's05' }); }], ['see', '2 queued messages will be discarded.'], ['press', 'Escape'],
    ['do', 'one sheet of the chat is open when it is deleted elsewhere', (Fam) => Fam.ui.open('SC-106', { sessionId: 's05' })], ['see', 'From settings'],
    ['do', 'delete from the list', (Fam) => { Fam.lib.sessions.actions.stop('s05'); window.__dl = Fam.lib.sessions.actions.deletePermanently('s05'); }],
    ['see', 'This session no longer exists'],
    ['assert', 'the sheet closed, nothing held, no menu left', () => (!document.querySelector('[data-screen="SC-106"]') && !(Fam.store.get('ui.queue.s05') || []).length && !document.querySelector('.fam-appbar [data-view="more"]')) || 'left over'],
    ['do', 'restore it', (Fam) => Fam.lib.sessions.actions.restoreFromTrash(window.__dl.trashId)], ['adv', 100],
    ['assert', 'the chat is back', () => (!!document.querySelector('[data-screen="SC-15"] .fam-tx-list') && !/no longer exists/.test(document.querySelector('.fam-app').innerText)) || 'not reopened'], NO_NULL]),
  C('BC-DL3', A, 'US-223: a delete behind the app lock closes the screens that name the session and never the lock; a lock that was closed comes back (TP and TN)', ['US-223', 'US-071'], ['SC-43', 'SC-15'], 'N', [
    chat(IDLE), ['do', 'two viewers are open, one of this chat and one of another, then the app locks', (Fam) => { Fam.ui.open('SC-103', { title: 'Code', text: 'other', sessionId: 's01' }); Fam.ui.open('SC-103', { title: 'Code', text: 'mine', sessionId: 's05' }); Fam.lock.lock(); }],
    DELETE_S05, ['adv', 100], LOCK_SHOWN('the lock stays'),
    ['assert', 'only the viewer of the deleted chat is closed', () => { const texts = Array.from(document.querySelectorAll('[data-screen="SC-103"]')).map((e) => e.innerText); return (texts.length === 1 && texts[0].indexOf('other') >= 0) || texts.join('|'); }],
    ['do', 'something closes every overlay, then the app is asked to lock again', (Fam) => { Fam.ui.closeAll(); Fam.lock.lock(); }], LOCK_SHOWN('the lock is back'),
    ['do', 'return from the background after a long time', (Fam) => { Fam.ui.closeAll(); Fam.bus.emit('app:foreground', { gapMs: 1e9 }); }], LOCK_SHOWN('the resume locks'),
    ['do', 'unlock', (Fam) => Fam.lock.unlock()], SHOWN('SC-43', false)]),
  C('BC-DL4', A, 'US-223: a sheet the user cannot dismiss stays when the session it names is deleted (TN)', ['US-223'], ['SC-73', 'SC-15'], 'P', [
    chat(IDLE), ['do', 'the system prompt for this session is open', (Fam) => Fam.ui.open('SC-73', { sessionId: 's05' })], SHOWN('SC-73', true),
    DELETE_S05, ['adv', 100], SHOWN('SC-73', true)]),
  C('BC-DL2', A, 'F-151: "Ungrouped" is named only when a group exists', ['US-223'], ['SC-09'], 'P', [
    ['go', '#/inbox'],
    ['assert', 'the name follows the groups', () => {
      const g = Fam.lib.sessions.groupBackground;
      const rows = [{ id: 'a', title: 'a' }];
      const none = g(rows, [])[0].name;
      const some = g(rows, [{ id: 'g1', name: 'One' }]).map((s) => s.name);
      return (none === 'Sessions' && some.join() === 'One,Ungrouped') || none + ' / ' + some.join();
    }]]),
  C('BC-ID1', A, 'A session with no state shows the idle icon and the word Idle, never Working (TN)', ['US-195'], ['SC-09', 'SC-15'], 'N', [
    chat(IDLE), PATCH('s05', { state: undefined, status: undefined }), MORE, ['tap', 'Details'],
    ['assert', 'Details says Idle', () => { const dl = document.querySelector('.chat05-details'); return (!!dl && /State\s*Idle/.test(dl.innerText.replace(/\n+/g, ' '))) || (dl ? dl.innerText : 'no details'); }],
    ['press', 'Escape'],
    ['assert', 'the icon, the word, the list details and the composer agree', () => { const s = Fam.store.get('sessions').find((x) => x.id === 's05'); const word = Fam.lib.sessions.stateWordOf(s).text; const stop = document.querySelector('.chat02-btn--stop'); const details = JSON.stringify(Fam.lib.sessions.detailRows(s)); return (Fam.model.statusOf(s) === 'idle' && word === 'Idle' && stop.hidden && details.indexOf('Working') < 0 && details.indexOf('Idle') >= 0) || word + ' ' + Fam.model.statusOf(s) + ' ' + details; }]]),
];
