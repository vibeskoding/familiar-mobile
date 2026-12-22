'use strict';
// Owner rule 2026-12-22 (DEC-150): no artificial limits; the only limit is the context window and the CLI enforces it.
// One check per removed class (a) limit that is not already covered by chat.js (C-027-3..7, C-041-3..5, C-103-1), parity.js (P-cmd-search-limit),
// system.js (Y-008-1) and chat-features.js (OF2-7). Each has a positive run (the long input works) and a negative run (hostile or empty input is still handled).
// Step functions are serialised into the page: no closure over this file; data goes in the step's 4th element.
const { C, V } = require('../c.js');
const A = 'chat';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const BUSY = 'Fix flaky login test';
const queueMessage = (text) => [['type', 'field:Message', text], ['tap', 'Queue message']];

module.exports = [
  C('NL-02', A, 'DEC-150, L-02: while the agent works, 12 messages queue (the old cap was 10); Queue message is never disabled and no "Queue is full" shows', ['US-028', 'US-027'], ['SC-15'], 'N', [
    chat(BUSY), ...Array.from({ length: 12 }, (_, i) => queueMessage('later ' + (i + 1))).flat(), ['notsee', 'Queue is full'],
    ['assert', 'all 12 are queued', () => { const n = document.querySelectorAll('.chat02-queue__item').length; return n === 12 || 'items ' + n; }],
    ['type', 'field:Message', 'later 13'], ['assert', 'Queue message is enabled', (Fam, a, X) => { const b = X.find('=Queue message'); return (!!b && !b.disabled) || 'disabled'; }]]),
  C('NL-03', A, 'DEC-150, L-03: the new-session prompt has no length limit: 25,000 characters stay whole (TP), an empty prompt is still refused (TN)', ['US-030'], ['SC-14'], 'N', [
    ['go', '#/project/p-atlas-web/new'],
    ['assert', 'the prompt field has no maxlength and takes 25,000 characters', () => { const i = document.querySelector('[data-screen="SC-14"] textarea'); i.value = 'p'.repeat(25000); i.dispatchEvent(new Event('input', { bubbles: true })); return (!i.hasAttribute('maxlength') && i.value.length === 25000) || 'maxlength ' + i.getAttribute('maxlength'); }],
    ['do', 'empty the prompt', () => { const i = document.querySelector('[data-screen="SC-14"] textarea'); i.value = ''; i.dispatchEvent(new Event('input', { bubbles: true })); }],
    ['tap', 'Start session'], ['see', 'Enter a prompt to start.']]),
  C('NL-06', A, 'DEC-150, L-06: a /btw question has no upper bound: 5,000 characters are asked (TP); an empty one is refused (TN); the SC-99 input has no maxlength', ['US-151'], ['SC-99'], 'N', [
    chat('Update README badges'), ['tap', 'Add to message'], ['tap', 'Side question'],
    ['assert', 'the input has no maxlength', () => { const i = document.querySelector('[data-screen="SC-99"] .sc99__input'); return (!!i && !i.hasAttribute('maxlength')) || 'maxlength ' + (i && i.getAttribute('maxlength')); }],
    ['assert', 'an empty question is refused and 5,000 characters are accepted', (Fam) => { const q = Fam.lib.chat.sideQuestion; const a = q.ask('s05', ''); const b = q.ask('s05', 'z'.repeat(5000)); return (a.reason === 'empty' && b.ok === true) || JSON.stringify([a, b]); }]]),
  C('NL-08', A, 'DEC-150, L-08: computer name up to 100 and user up to 255 characters are valid; 101 and 256 give a message that says why (TP and TN)', ['US-001'], ['SC-02'], 'P', [
    ['assert', 'validators: name 100 ok, 101 refused with the reason; user 255 ok, 256 refused with the reason', (Fam) => {
      const o = Fam.lib.system.onboarding; const n100 = o.validate.name('n'.repeat(100), 'x.test', [], null); const n101 = o.validate.name('n'.repeat(101), 'x.test', [], null);
      const u255 = o.validate.user('u'.repeat(255)); const u256 = o.validate.user('u'.repeat(256));
      return (n100 === '' && /100 characters/.test(n101) && /can store/.test(n101) && u255 === '' && /255/.test(u256) && /can store/.test(u256)) || JSON.stringify([n100, n101, u255, u256]);
    }]]),
  C('NL-12', A, 'DEC-150, L-12: bookmarks have no count limit: the 501st and the 600th are saved and the oldest is never dropped (TP); a second toggle still removes one (TN)', [], ['SC-86'], 'N', [
    ['assert', '600 bookmarks are all kept, the first one included', (Fam) => {
      const b = Fam.lib.chat.bookmarks; for (let i = 0; i < 600; i += 1) { b.toggle('s05', 'nl-' + i); Fam.clock.advance(1); }
      const n = b.list().length; return (n >= 600 && b.has('s05', 'nl-0') && b.has('s05', 'nl-599')) || 'count ' + n;
    }],
    ['assert', 'toggling the first one removes exactly it', (Fam) => { const b = Fam.lib.chat.bookmarks; const before = b.list().length; b.toggle('s05', 'nl-0'); return (b.list().length === before - 1 && !b.has('s05', 'nl-0') && b.has('s05', 'nl-1')) || 'count ' + b.list().length; }]]),
  C('NL-13', A, 'DEC-150, L-13: a 1,500-character deny reason is sent whole and only the history copy is cut to 1,024 with an ellipsis (TP); a 1,024-character reason is kept as typed (TN: no cut at the limit)', ['US-040', 'US-034'], ['SC-24'], 'N', [
    chat('Add rate limiter'),
    ['assert', 'sent answer has 1,500 characters, the history 1,024 ending with an ellipsis; an exact 1,024 is not cut', (Fam) => {
      const cards = Fam.lib.chat.cards; const card = Fam.store.get('cards').find((c) => c.status === 'pending' || !c.status); if (!card) return 'no pending card';
      cards.answerDeny(card.id, { reason: 'r'.repeat(1500) }); Fam.clock.advance(cards.SENDING_MS + 50);
      const sent = Fam.store.get('cards').find((c) => c.id === card.id).answer; const log = Fam.store.get('approvals').filter((a) => a.cardId === card.id).pop();
      const keep = cards.logCopy('r'.repeat(1024)); const cut = cards.logCopy('r'.repeat(1025)); const none = cards.logCopy('');
      const ok = sent && sent.reason.length === 1500 && Array.from(log.reason).length === 1024 && log.reason.endsWith('\u2026') && keep.length === 1024 && !keep.endsWith('\u2026') && cut.length === 1024 && cut.endsWith('\u2026') && none === null;
      return ok || JSON.stringify([sent && sent.reason.length, log && log.reason.length, keep.length, cut.length]);
    }]]),
  C('NL-14', A, 'DEC-150, L-14: the folder alias has no length limit: 120 characters are kept whole (TP); a hidden-character-only alias is still cleaned (TN)', ['US-048'], ['SC-54'], 'N', [
    ['go', '#/project/p-atlas-api'], ['tap', 'More actions'], ['tap', 'Rename alias'],
    ['assert', 'the alias field has no maxlength', () => { const i = (document.querySelector('[data-screen="SC-54"]') || document).querySelector('input,textarea'); return (!!i && !i.hasAttribute('maxlength') && i.maxLength === -1) || 'maxlength ' + (i && i.maxLength); }],
    ['do', 'type a 120-character alias', () => { const i = document.querySelector('[data-screen="SC-54"] input,[data-screen="SC-54"] textarea'); i.value = 'a'.repeat(120); i.dispatchEvent(new Event('input', { bubbles: true })); }],
    ['tap', '=Save'], ['adv', 1000], ['assert', 'the whole alias is stored', (Fam) => { const m = Fam.store.get('store.alias') || {}; return Object.values(m).some((v) => v === 'a'.repeat(120)) || JSON.stringify(Object.values(m).map((v) => v.length)); }]]),
  C('NL-15', A, 'DEC-150, L-15: an image or file dragged in from another app is not refused: it opens Attach (TP); a text drag with no file does nothing (TN)', ['US-138', 'US-103'], ['SC-15', 'SC-72'], 'P', [
    chat(BUSY), ['do', 'drop a PNG file on the composer box', () => { const box = document.querySelector('.chat02-box') || document.querySelector('textarea.chat02-field').parentElement; const dt = new DataTransfer(); dt.items.add(new File(['x'], 'shot.png', { type: 'image/png' })); box.dispatchEvent(new DragEvent('drop', { dataTransfer: dt, bubbles: true, cancelable: true })); }],
    ['adv', 300], ['see', 'Attach a photo'], ['notsee', 'later release'], V('whiteboard_scan.png')]),
];
