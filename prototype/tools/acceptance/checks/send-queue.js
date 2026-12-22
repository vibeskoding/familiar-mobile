'use strict';
// Parity batch B1 (2026-12-23, US-194, US-195): Send goes out at once, Queue holds, held messages sit at the end of the chat and send by themselves.
// Positive and negative runs. Step functions are serialised into the page: no closure over this file; the probe is installed by a `do` step.
const { C } = require('../c.js');
const A = 'chat';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const BUSY = 'Fix flaky login test';
const US = ['US-194', 'US-195'];
const TYPE = (text) => ['type', 'field:Message', text];
const QUEUE = (text) => [TYPE(text), ['tap', 'Queue message']];
const END_TURN = ['do', 'the turn ends', (Fam) => { Fam.store.patchById('sessions', 's01', { state: 'done', status: 'idle', workingSince: null }); }];

const TYPE_EDIT = (text) => ['do', 'type in the edit dialog', (Fam, a) => { const f = document.querySelector('.chat02-edit__field'); f.value = a; f.dispatchEvent(new Event('input', { bubbles: true })); }, text];

const PROBE = ['do', 'install the send-queue probe', () => {
  window.__sq = {
    held: () => (Fam.store.get('ui.queue.s01') || []).map((q) => q.text),
    sent: (text) => (Fam.store.get('transcripts.s01') || []).filter((e) => e.type === 'user' && e.text === text),
    blocks: () => Array.from(document.querySelectorAll('.chat02-queue__item')),
    act: (label) => Array.from(document.querySelectorAll('.chat02-queue__act[data-act="' + label + '"]')),
    shown: (sel) => { const e = document.querySelector(sel); return !!e && !e.hidden && e.getBoundingClientRect().width > 0; },
  };
}];

module.exports = [
  C('SQ-01', A, 'While the turn works Send goes out at once (one bubble, nothing held, same turn); Queue holds and sends nothing', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, TYPE('steer now'), ['tap', '=Send'], ['adv', 900],
    ['assert', 'one sent bubble, nothing held, the turn still works, the box is empty', (Fam, a, X) => { const e = window.__sq.sent('steer now'); return (e.length === 1 && e[0].send === 'sent' && window.__sq.held().length === 0 && X.sess('Fix flaky login test').state === 'working' && X.find('field:Message').value === '') || JSON.stringify([e, window.__sq.held()]); }],
    ...QUEUE('hold this'),
    ['assert', 'held, not sent', () => (window.__sq.held().join() === 'hold this' && window.__sq.sent('hold this').length === 0) || JSON.stringify(window.__sq.held())]]),
  C('SQ-02', A, 'DEC-64: hardware Enter sends at once while working and never queues; Shift+Enter is a newline; the on-screen keyboard Enter sends nothing', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, TYPE('soft enter'), ['press', 'Enter'], ['adv', 500],
    ['assert', 'without a hardware keyboard Enter sends and holds nothing', () => (window.__sq.sent('soft enter').length === 0 && window.__sq.held().length === 0) || 'sent or held'],
    ['toggle', 'Hardware keyboard attached', true], TYPE('two lines'), ['press', 'Shift+Enter'], ['adv', 500],
    ['assert', 'Shift+Enter sent nothing', () => Fam.store.get('transcripts.s01').every((e) => !String(e.text || '').startsWith('two lines')) || 'sent'],
    TYPE('hw enter'), ['press', 'Enter'], ['press', 'Enter'], ['adv', 900],
    ['assert', 'two presses of Enter send one bubble and queue nothing', () => (window.__sq.sent('hw enter').length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.sent('hw enter'))]]),
  C('SQ-03', A, 'Held messages are the last blocks of the transcript (not in the dock), oldest first, numbered for a screen reader; more than 6 lines fold, 6 do not', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, ...QUEUE('1\n2\n3\n4\n5\n6'), ...QUEUE('1\n2\n3\n4\n5\n6\n7'), ['adv', 300],
    ['assert', 'in the scroller after the transcript, none in the dock', () => { const q = document.querySelector('.chat02-queue'); const list = document.querySelector('[data-screen="SC-15"] .sc15-list'); return (!!q.closest('.fam-body') && !q.closest('.fam-dock') && !!(list.compareDocumentPosition(q) & Node.DOCUMENT_POSITION_FOLLOWING)) || 'placed wrong'; }],
    ['assert', 'numbered 1 of 2 and 2 of 2', () => { const t = window.__sq.blocks().map((b) => b.querySelector('.fam-sr-only').textContent); return t.join('|') === 'Queued message 1 of 2: |Queued message 2 of 2: ' || t.join('|'); }],
    ['assert', 'only the 7-line one offers Show more', () => { const m = window.__sq.blocks().map((b) => !b.querySelector('.chat02-queue__more').hidden); return m.join() === 'false,true' || m.join(); }],
    ['tap', 'Show more'],
    ['assert', 'unfolded, the button reads Show less', () => { const b = window.__sq.blocks()[1]; const t = b.querySelector('.chat02-queue__text'); return (t.scrollHeight <= t.clientHeight + 1 && b.querySelector('.chat02-queue__more').textContent === 'Show less') || 'folded'; }]]),
  C('SQ-04', A, 'The queue sends by itself, one per turn: the block becomes the bubble without a fade, leaves the queue, and the next one waits for the next turn', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, ...QUEUE('first held'), ...QUEUE('second held'), ['adv', 2000],
    ['assert', 'nothing leaves while the turn works', () => window.__sq.held().length === 2 || 'left'],
    END_TURN, ['adv', 700],
    ['assert', 'the head is one bubble without a fade, the second is still held', () => { const li = Array.from(document.querySelectorAll('.fam-tx-item[data-type="user"]')).pop(); return (window.__sq.sent('first held').length === 1 && window.__sq.held().join() === 'second held' && window.__sq.blocks().length === 1 && !li.classList.contains('fam-tx-arrive')) || JSON.stringify(window.__sq.held()); }],
    ['adv', 12000], ['adv', 1500],
    ['assert', 'after that turn the second went once and the queue is empty', () => (window.__sq.sent('first held').length === 1 && window.__sq.sent('second held').length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.held())]]),
  C('SQ-05', A, 'Edit queued message: empty text cannot be saved, Cancel keeps the old text, Save replaces it; Remove drops it', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, ...QUEUE('draft one'), ['tap', 'Edit queued message'], ['see', 'Edit queued message'],
    TYPE_EDIT('   '),
    ['assert', 'Save is disabled for blank text', () => Array.from(document.querySelectorAll('.chat02-edit button')).find((b) => b.textContent === 'Save').disabled || 'enabled'],
    TYPE_EDIT('changed'), ['tap', '=Cancel'],
    ['assert', 'Cancel kept the text', () => window.__sq.held().join() === 'draft one' || window.__sq.held().join()],
    ['tap', 'Edit queued message'], TYPE_EDIT('draft two'), ['tap', '=Save'],
    ['assert', 'saved', () => window.__sq.held().join() === 'draft two' || window.__sq.held().join()],
    ['tap', 'Remove queued message'],
    ['assert', 'gone, never sent', () => (window.__sq.held().length === 0 && window.__sq.sent('draft two').length === 0) || 'still there']]),
  C('SQ-06', A, 'A message sent while its edit dialog is open says so, cannot be saved and stays copyable', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, ...QUEUE('goes first'), ['tap', 'Edit queued message'], END_TURN, ['adv', 700],
    ['see', 'This message was already sent.'],
    ['assert', 'the text is there, read-only, no Save', () => { const f = document.querySelector('.chat02-edit__field'); const s = Array.from(document.querySelectorAll('.chat02-edit button')).find((b) => b.textContent === 'Save'); return (f.value === 'goes first' && f.readOnly && s.hidden && window.__sq.sent('goes first').length === 1) || f.value; }]]),
  C('SQ-07', A, 'A card waits: Send is replaced by Queue, Enter holds, nothing is written; only Send now is off ("Answer the card first."), Edit and Remove work; answered, the edited text goes once', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, ['do', 'a card waits', (Fam) => { Fam.store.patchById('sessions', 's01', { state: 'waiting' }); }], ['toggle', 'Hardware keyboard attached', true], TYPE('after the card'),
    ['assert', 'no Send, a Queue button', () => (!window.__sq.shown('.chat02-btn--send') && window.__sq.shown('.chat02-btn--queue')) || 'buttons'],
    ['press', 'Enter'], ['see', 'Answer the card first.'], ['adv', 2000],
    ['assert', 'held and not written; Send now off, Edit and Remove on', () => (window.__sq.held().join() === 'after the card' && window.__sq.sent('after the card').length === 0 && window.__sq.act('Send now')[0].disabled && !window.__sq.act('Edit')[0].disabled && !window.__sq.act('Remove')[0].disabled) || JSON.stringify(window.__sq.held())],
    ['tap', 'Edit queued message'], TYPE_EDIT('after the card, edited'), ['tap', '=Save'],
    ...QUEUE('to be removed'), ['tap', 'Remove queued message: to be removed'],
    ['assert', 'edited and removed while the card waits', () => window.__sq.held().join() === 'after the card, edited' || window.__sq.held().join()],
    END_TURN, ['adv', 700],
    ['assert', 'sent once', () => (window.__sq.sent('after the card, edited').length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.held())]]),
  C('SQ-08', A, 'Offline the block reads "Will send when connected"; Send now is off, Edit and Remove work; back online with the turn over it goes once', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, ...QUEUE('offline one'), ['do', 'go offline', (Fam) => { Fam.store.set('ui.forceState', 'offline'); }], ['adv', 300], END_TURN, ['adv', 2000],
    ['see', 'Will send when connected'],
    ['assert', 'still held, Send now off, Edit on', () => (window.__sq.held().length === 1 && window.__sq.act('Send now')[0].disabled && !window.__sq.act('Edit')[0].disabled) || 'sent'],
    ['do', 'back online', (Fam) => { Fam.store.set('ui.forceState', 'auto'); }], ['adv', 900],
    ['assert', 'sent once', () => (window.__sq.sent('offline one').length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.held())]]),
  C('SQ-09', A, 'A starting session holds the message and sends it once when started; a compacting one holds it and releases it when compaction stops', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, END_TURN, ['do', 'the session is starting', (Fam) => { Fam.store.patchById('sessions', 's01', { starting: true }); }],
    TYPE('early words'), ['tap', 'Queue message'], ['adv', 1500], ['see', 'Starting the session...'],
    ['assert', 'held while starting', () => window.__sq.sent('early words').length === 0 || 'sent'],
    ['do', 'started', (Fam) => { Fam.store.patchById('sessions', 's01', { starting: false }); }], ['adv', 900],
    ['assert', 'sent once', () => (window.__sq.sent('early words').length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.held())],
    ['adv', 12000], ['do', 'compact', (Fam) => { Fam.lib.chat.turns.compact('s01'); }], ['adv', 600],
    TYPE('after compaction'), ['tap', 'Queue message'], ['see', 'Compacting the conversation.'],
    ['do', 'compaction stops without finishing', (Fam) => { Fam.lib.chat.turns.interrupt('s01'); }], ['adv', 900],
    ['assert', 'released once', () => (window.__sq.sent('after compaction').length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.held())]]),
  C('SQ-10', A, 'The Queue button stays in the footer (never behind the ⋮) and the footer does not overflow; with an empty box there is Stop only', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE,
    ['assert', 'empty box while working: Stop, no Send, no Queue', () => (window.__sq.shown('.chat02-btn--stop') && !window.__sq.shown('.chat02-btn--send') && !window.__sq.shown('.chat02-btn--queue')) || 'buttons'],
    TYPE('text'), ['adv', 100],
    ['assert', 'Stop, Queue and Send fit', () => { const f = document.querySelector('.chat02-footer'); return (['stop', 'queue', 'send'].every((n) => window.__sq.shown('.chat02-btn--' + n)) && f.scrollWidth <= f.clientWidth) || 'overflow ' + f.scrollWidth + '/' + f.clientWidth; }]]),
  C('SQ-11', A, 'A compaction that ends normally releases the queue once', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, END_TURN, ['do', 'compact', (Fam) => { Fam.lib.chat.turns.compact('s01'); }], ['adv', 600], ...QUEUE('held over compaction'),
    ['assert', 'held while compacting', () => window.__sq.sent('held over compaction').length === 0 || 'sent'],
    ['adv', 6000],
    ['assert', 'sent once, queue empty', () => (window.__sq.sent('held over compaction').length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.held())]]),
  C('SQ-12', A, 'Long held messages: the snap to the end counts "Show more", so the last one is whole above the composer', US, ['SC-15'], ['phone', 'tablet-portrait'], [
    chat(BUSY), PROBE, ...QUEUE('1\n2\n3\n4\n5\n6\n7'), ...QUEUE('1\n2\n3\n4\n5\n6\n7\n8'), ...QUEUE('1\n2\n3\n4\n5\n6\n7\n8\n9'), ['adv', 500],
    ['assert', 'at the end, the last block above the dock', () => { const scr = Array.from(document.querySelectorAll('[data-screen="SC-15"]')).find((e) => e.getBoundingClientRect().width); const b = scr.querySelector(':scope > .fam-body'); const gap = b.scrollHeight - b.scrollTop - b.clientHeight; const last = window.__sq.blocks().pop().getBoundingClientRect().bottom; const dock = scr.querySelector(':scope > .fam-dock').getBoundingClientRect().top; return (gap <= 1 && last <= dock + 1) || 'gap ' + gap + ', last ' + last + ', dock ' + dock; }]]),
  C('SQ-13', A, 'With a draft in a working turn the footer never overflows, at 100 % and 200 % font: the agents sentence shortens first', US, ['SC-15'], ['phone', 'fold-book', 'tablet-landscape', 'split'], [
    chat(BUSY), PROBE, TYPE('draft'), ['adv', 300],
    ['assert', 'no overflow at 100 %', () => { const f = Array.from(document.querySelectorAll('.chat02-footer')).find((e) => e.getBoundingClientRect().width); return f.scrollWidth <= f.clientWidth || 'over ' + (f.scrollWidth - f.clientWidth); }],
    ['do', '200 % font', (Fam) => { Fam.device.set({ fontScale: 2 }); }], ['adv', 500],
    ['assert', 'no overflow at 200 %', () => { const f = Array.from(document.querySelectorAll('.chat02-footer')).find((e) => e.getBoundingClientRect().width); return f.scrollWidth <= f.clientWidth || 'over ' + (f.scrollWidth - f.clientWidth); }]]),
  C('SQ-14', A, 'A starting session holds a shell command too, and a digest tap would be held', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, END_TURN, ['do', 'the session is starting', (Fam) => { Fam.store.patchById('sessions', 's01', { starting: true }); }], ['toggle', 'Hardware keyboard attached', true],
    ['type', 'field:Message', '!'], ['type', 'field:Message', 'ls'], ['press', 'Enter'], ['adv', 1500],
    ['assert', 'the command is held and did not run', () => { const q = Fam.store.get('ui.queue.s01') || []; return (q.length === 1 && q[0].shell === true && !Fam.store.get('transcripts.s01').some((e) => String(e.text).includes('<bash-input>ls<'))) || JSON.stringify(q); }],
    ['assert', 'the digest gate queues', () => Fam.lib.system.digest.gate('s01').working === true || 'sends'],
    ['do', 'started', (Fam) => { Fam.store.patchById('sessions', 's01', { starting: false }); }], ['adv', 900],
    ['assert', 'ran once', () => (Fam.store.get('transcripts.s01').filter((e) => String(e.text).includes('<bash-input>ls<')).length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.held())]]),
  C('SQ-15', A, 'Held messages go out while another screen is shown', US, ['SC-15'], 'N', [
    chat(BUSY), PROBE, ...QUEUE('sent while away'), ['go', '#/inbox'], ['adv', 300], END_TURN, ['adv', 900],
    ['assert', 'sent once without returning to the chat', () => (window.__sq.sent('sent while away').length === 1 && window.__sq.held().length === 0) || JSON.stringify(window.__sq.held())]]),
];
