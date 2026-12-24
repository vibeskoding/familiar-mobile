'use strict';
// Owner feedback 2026-12-22: four chat features (OF1 bookmark list, OF2 side question, OF3 sticky prompt, OF4 tables) and four follow-ups
// (OF5 bookmark entry points, OF6 version drift in the more menu, OF7 the Deny / Allow once pair, OF8 Add folder and Move in the more menu). Each has
// positive and negative runs on the phone, the phone in landscape (compact height), the unfolded book, the tabletop and the tablet.
// The stories are not in the plan yet, so `us` stays empty; the title carries the reference.
const { C, INBOX, V } = require('../c.js');
const A = 'chat';
const OF = ['phone', 'phone-land', 'fold-book', 'fold-tabletop', 'tablet-landscape'];
const ROUTER = 'Try new router (fork)';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const VIEW = [['tap', '=More actions', { when: 'narrow' }], ['tap', '=More actions', { when: 'tabletop' }], ['tap', 'View: group and filter', { when: 'wide,!tabletop' }]];
const SESSION_MENU = ['tap', 'More'];
// Opens the bookmark list from the Sessions header menu (global) or from the session app bar menu (this session).
const GLOBAL_LIST = [INBOX, ...VIEW, ['tap', 'Bookmarks']];
const SESSION_LIST = (t) => [chat(t), SESSION_MENU, ['tap', 'Bookmarks']];
// Scrolls the transcript so that the item `key` starts `a.offset` px below the top edge of the scroller.
const SCROLL_TO = (key, offset) => ['do', 'scroll the transcript to ' + key + ' + ' + offset + ' px', (Fam, a) => {
  const li = document.querySelector('.fam-tx-item[data-key="' + a.key + '"]');
  const sc = li.closest('.fam-body');
  sc.scrollTop += li.getBoundingClientRect().top - Fam.lib.chat.overlays.band(sc).top - a.offset; // offsets count from the top of the visible band, below the floating header (DEC-151)
}, { key, offset }];
// Opens the "Copy table" menu of the first table of a response (scrolled into view first, as a user would; `tap` would take the last one in the DOM).
const OPEN_COPY = (key) => ['do', 'open the copy menu of the first table of ' + key, (Fam, a) => { const b = document.querySelector('.fam-tx-item[data-key="' + a + '"] button[aria-label="Copy table"]'); b.scrollIntoView({ block: 'center' }); b.click(); }, key];
// Scrolls the transcript to its very top (it opens at the newest message).
const TOP = ['do', 'scroll the transcript to the top', () => { document.querySelector('.fam-tx-list').closest('.fam-body').scrollTop = 0; }];
// Check functions are serialised into the page and cannot close over this file: the row reader is installed on window by the first step.
const ROWS = ['do', 'install the row reader of the bookmark list', () => { window.__rows = (X) => Array.from(document.querySelectorAll('[data-screen="SC-86"] .sc86__list > li')).filter(X.isVisible); }];

module.exports = [
  // ---------------------------------------------------------------- OF1: bookmark list
  C('OF1-1', A, 'Owner feedback 2026-12-22 #1: the bookmark toggle under a response saves {sessionId, entryId, savedAt} and nothing else (no message text, DEC-109); toggling again removes it', [], ['SC-15', 'SC-86'], OF, [
    chat('Update README badges'), ['assert', 'no bookmark yet on this session', (Fam) => Fam.store.get('bookmarks').every((b) => b.sessionId !== 's05') || 'already saved'],
    ['tap', 'Bookmark response'],
    ['assert', 'one new bookmark with exactly the three ids/time fields, no text', (Fam) => {
      const mine = Fam.store.get('bookmarks').filter((b) => b.sessionId === 's05');
      return (mine.length === 1 && Object.keys(mine[0]).sort().join() === 'entryId,savedAt,sessionId' && !/badges/i.test(JSON.stringify(mine[0]))) || JSON.stringify(mine);
    }],
    ['tap', 'Remove bookmark'], ['assert', 'the bookmark is gone', (Fam) => Fam.store.get('bookmarks').every((b) => b.sessionId !== 's05') || 'still saved']]),
  C('OF1-2', A, 'Owner feedback 2026-12-22 #1: the Sessions header menu opens the global list, newest first; a row = first line, session, time; a gone response reads "Response no longer available"', [], ['SC-09', 'SC-86'], OF, [
    ROWS, ...GLOBAL_LIST, ['see', 'Here is how the three options'],
    ['assert', 'four rows, newest first (router table, first version, caching, gone)', (Fam, a, X) => {
      const rows = window.__rows(X).map((li) => li.innerText.replace(/\s+/g, ' '));
      const order = ['Here is how the three options', 'Here is a first version.', 'There are three options', 'Response no longer available'];
      return (rows.length === 4 && order.every((t, i) => rows[i].startsWith(t))) || JSON.stringify(rows);
    }],
    ['assert', 'each row names its session and has a time', (Fam, a, X) => {
      const rows = window.__rows(X).map((li) => li.innerText.replace(/\s+/g, ' '));
      const want = ['Try new router (fork)', 'Try new router', 'Explore caching', 'Weekly notes cleanup'];
      return (rows.every((r, i) => r.includes(want[i]) && /\d\d:\d\d/.test(r))) || JSON.stringify(rows);
    }],
    ['assert', 'the global list has no This session switch', (Fam, a, X) => !X.find('Show: This session') || 'switch shown'],
    ['assert', 'the list is the only scroller of the dialog', (Fam) => document.querySelectorAll('[data-screen="SC-86"] .fam-picker__list').length === 1 || 'more than one list host']]),
  C('OF1-3', A, 'Owner feedback 2026-12-22 #1: the session menu opens the list of THIS session; All sessions widens it; other sessions stay out of the first view', [], ['SC-15', 'SC-86'], OF, [
    ROWS, ...SESSION_LIST(ROUTER), ['see', 'Here is how the three options'], V('Show: This session'),
    ['assert', 'one row, and no row of another session', (Fam, a, X) => { const rows = window.__rows(X); return (rows.length === 1 && !X.sees('Here is a first version.')) || rows.length + ' rows'; }],
    ['tap', 'Show: This session'], ['tap', 'All sessions'], ['see', 'Here is a first version.'],
    ['assert', 'four rows after widening', (Fam, a, X) => window.__rows(X).length === 4 || window.__rows(X).length + ' rows'],
    ['tap', 'Show: All sessions'], ['tap', 'This session'], ['notsee', 'Here is a first version.']]),
  C('OF1-4', A, 'Owner feedback 2026-12-22 #1: tapping a row opens the session and scrolls to the response; a gone response still opens its session without an error', [], ['SC-09', 'SC-15', 'SC-86'], OF, [
    ...GLOBAL_LIST, ['tap', 'row:Here is how the three options'], ['adv', 600],
    ['assert', 'the route is the session of the response', (Fam) => /session\/s13\/chat/.test(location.hash) || location.hash],
    ['assert', 'the saved response is on screen inside the transcript scroller', (Fam) => {
      const li = document.querySelector('.fam-tx-item[data-key="e-tbl-a1"]'); if (!li) return 'response not rendered';
      const r = li.getBoundingClientRect(); const s = Fam.lib.chat.overlays.band(li.closest('.fam-body')); // the visible band: the floating bars cover the rest (DEC-151)
      return (r.top >= s.top - 1 && r.top < s.bottom) || 'response not at or below the top of the visible band: ' + Math.round(r.top) + '..' + Math.round(r.bottom);
    }],
    ['assert', 'the dialog is closed', (Fam, a, X) => !X.modalRoot() || 'dialog still open'],
    ...GLOBAL_LIST, ['tap', 'row:Response no longer available'], ['adv', 600],
    ['assert', 'the session of the gone response opened (no jump target, no error)', (Fam) => /session\/s09\/chat/.test(location.hash) || location.hash]]),
  C('OF1-5', A, 'Owner feedback 2026-12-22 #1: removing a bookmark shows a snackbar; Undo puts it back at the same place; without Undo it stays removed', [], ['SC-86'], OF, [
    ROWS, ...GLOBAL_LIST, ['tap', 'Remove bookmark: Here is a first version.'], ['see', 'Bookmark removed'],
    ['assert', 'three rows left and the removed one is gone', (Fam, a, X) => (window.__rows(X).length === 3 && !X.sees('Here is a first version.')) || window.__rows(X).length + ' rows'],
    ['tap', '=Undo'], ['assert', 'four rows and the restored row is second (original order)', (Fam, a, X) => { const r = window.__rows(X).map((li) => li.innerText); return (r.length === 4 && /^Here is a first version\./.test(r[1])) || JSON.stringify(r); }],
    ['tap', 'Remove bookmark: Here is a first version.'], ['adv', 6000],
    ['assert', 'without Undo the bookmark stays removed', (Fam) => Fam.store.get('bookmarks').every((b) => b.entryId !== 'e53') || 'still saved']]),
  C('OF1-6', A, 'Owner feedback 2026-12-22 #1: empty states: nothing saved at all, and nothing in this session with a way to All sessions', [], ['SC-86'], OF, [
    ['do', 'clear every bookmark', (Fam) => { Fam.store.set('bookmarks', []); }],
    ...GLOBAL_LIST, ['see', 'No saved responses'], ['see', 'Tap the bookmark under a response to keep it here.'], ['notsee', 'Show all sessions'], ['press', 'Escape'],
    ['do', 'save one response of another session', (Fam) => { Fam.store.set('bookmarks', [{ sessionId: 's12', entryId: 'e53', savedAt: Fam.clock.now() }]); }],
    ...SESSION_LIST(ROUTER), ['see', 'No saved responses in this session'], ['tap', 'Show all sessions'], ['see', 'Here is a first version.']]),
  C('OF1-7', A, 'Owner feedback 2026-12-22 #1: the Command menu still reaches the list (this session first), and the list is reachable from three places', [], ['SC-22', 'SC-86'], OF, [
    chat(ROUTER), ['tap', 'Commands'], ['tap', 'Bookmarks'], ['see', 'Here is how the three options'], V('Show: This session'), ['press', 'Escape'],
    ['assert', 'the dialog closed with Escape', (Fam, a, X) => !X.modalRoot() || 'still open']]),

  // ---------------------------------------------------------------- OF2: side question
  C('OF2-1', A, 'Owner feedback 2026-12-22 #2: "+" > Side question opens the dialog; an example question is answered from the session and the transcript does not change', [], ['SC-15', 'SC-99'], OF, [
    chat('Update README badges'),
    ['assert', 'remember the transcript length', (Fam) => { window.__len = Fam.store.get('transcripts.s05').length; return true; }],
    ['tap', 'Add to message'], ['tap', 'Side question'], ['see', 'Ask a quick question about this session.'], ['see', 'not added to the conversation'],
    ['tap', 'Which file did you change last?'], ['see', 'Answering'], ['adv', 1600],
    ['see', 'The last file touched in this session was'], ['see', 'README.md'], ['see', 'Not saved in it.'],
    ['assert', 'the transcript and the draft are untouched', (Fam) => (Fam.store.get('transcripts.s05').length === window.__len && !Fam.store.get('ui.drafts.s05')) || 'transcript grew to ' + Fam.store.get('transcripts.s05').length]]),
  C('OF2-2', A, 'Owner feedback 2026-12-22 #2: typing "/btw <question>" in the box and sending asks it as a side question; a normal message that only contains "btw" is sent as a message', [], ['SC-15', 'SC-99'], OF, [
    chat('Update README badges'),
    ['assert', 'remember the transcript length', (Fam) => { window.__len = Fam.store.get('transcripts.s05').length; return true; }],
    ['type', 'field:Message', '/btw Which tools did you use?'], ['tap', 'Send'], ['see', 'Which tools did you use?'], ['adv', 1600], ['see', 'This session used these tools:'],
    ['assert', 'no user message was added and the box is empty', (Fam, a, X) => { const f = X.find('field:Message'); return (Fam.store.get('transcripts.s05').length === window.__len && (!f || !(f.value || f.innerText))) || 'len ' + Fam.store.get('transcripts.s05').length; }],
    ['press', 'Escape'], ['type', 'field:Message', 'by the way, thanks'], ['tap', 'Send'], ['adv', 500],
    ['assert', 'a plain message is sent to the conversation', (Fam) => Fam.store.get('transcripts.s05').length === window.__len + 1 || 'len ' + Fam.store.get('transcripts.s05').length]]),
  C('OF2-3', A, 'Owner feedback 2026-12-22 #2: it works while a turn runs and does not interrupt it (no new entry, the session keeps working, Stop stays)', [], ['SC-15', 'SC-99'], OF, [
    chat('Fix flaky login test'), V('Stop this turn'),
    ['assert', 'remember the transcript length and that the session works', (Fam) => { window.__len = Fam.store.get('transcripts.s01').length; return Fam.model.stateOf(Fam.store.get('sessions').find((s) => s.id === 's01')) === 'working' || 'not working'; }],
    ['tap', 'Add to message'], ['tap', 'Side question'], ['tap', 'Summarise what you did so far'], ['adv', 1600], ['see', 'So far in this session:'],
    ['assert', 'still working, nothing added', (Fam) => (Fam.model.stateOf(Fam.store.get('sessions').find((s) => s.id === 's01')) === 'working' && Fam.store.get('transcripts.s01').length === window.__len) || 'changed'],
    ['press', 'Escape'], V('Stop this turn')]),
  C('OF2-4', A, 'Owner feedback 2026-12-22 #2: error shows the cause and Retry (which recovers); offline disables the box with the reason and refuses to ask', [], ['SC-99'], OF, [
    chat('Update README badges'), ['do', 'force the error state', (Fam) => { Fam.store.set('ui.forceState', 'error'); }],
    ['tap', 'Add to message'], ['tap', 'Side question'], ['tap', 'Which file did you change last?'], ['adv', 1600],
    ['see', 'Could not get an answer'], ['see', 'The computer could not answer this side question.'], V('Retry'),
    ['do', 'clear the forced state', (Fam) => { Fam.store.set('ui.forceState', 'auto'); }], ['tap', '=Retry'], ['adv', 1600], ['see', 'The last file touched in this session was'], ['notsee', 'Could not get an answer'],
    ['do', 'go offline', (Fam) => { Fam.store.set('ui.forceState', 'offline'); }],
    ['see', 'Side questions run on the computer, so they need a connection.'],
    ['assert', 'the box is disabled and Ask is off', (Fam, a, X) => { const i = document.querySelector('[data-screen="SC-99"] .sc99__input'); const s = X.find('=Ask'); return (!!i && i.disabled && (!s || s.disabled)) || 'enabled'; }],
    ['assert', 'asking is refused with the reason "offline" and creates nothing', (Fam) => { const n = Fam.lib.chat.sideQuestion.list('s05').length; const r = Fam.lib.chat.sideQuestion.ask('s05', 'hello'); return (r.ok === false && r.reason === 'offline' && Fam.lib.chat.sideQuestion.list('s05').length === n) || JSON.stringify(r); }]]),
  C('OF2-5', A, 'Owner feedback 2026-12-22 #2: dismissing keeps the answer (reopen shows it); only the newest 5 earlier questions show, the rest as "N older"; Clear has an Undo', [], ['SC-99'], OF, [
    chat('Update README badges'),
    ['do', 'ask seven questions, one after the other', (Fam) => { for (let i = 1; i <= 7; i += 1) { Fam.lib.chat.sideQuestion.ask('s05', 'Question number ' + i + '?'); Fam.clock.advance(1600); } }],
    ['tap', 'Add to message'], ['tap', 'Side question'], ['see', 'Question number 7?'],
    ['assert', 'five earlier rows and "1 older"', (Fam, a, X) => { const rows = document.querySelectorAll('[data-screen="SC-99"] .sc99__prev'); return (rows.length === 5 && X.sees('1 older')) || rows.length + ' rows'; }],
    ['tap', 'Question number 6?'], ['assert', 'an earlier question can be read again', (Fam) => /Question number 6\?/.test(document.querySelector('[data-screen="SC-99"] .sc99__qtext').innerText) || 'not shown'],
    ['press', 'Escape'], ['assert', 'the dialog closed', (Fam, a, X) => !X.modalRoot() || 'open'],
    ['tap', 'Add to message'], ['tap', 'Side question'], ['tap', 'Clear side questions'], ['see', 'Side questions cleared'], ['notsee', 'Question number 7?'],
    ['tap', '=Undo'], ['assert', 'Undo brought the exchanges back', (Fam) => Fam.lib.chat.sideQuestion.list('s05').length === 7 || Fam.lib.chat.sideQuestion.list('s05').length]]),
  C('OF2-6', A, 'Owner feedback 2026-12-22 #2: the Command menu has a Side question row, and "btw <question>" in its filter asks at once', [], ['SC-22', 'SC-99'], OF, [
    chat('Update README badges'), ['tap', 'Commands'], ['see', 'Side question'],
    ['type', 'field:Search commands', 'btw which command ran last?'], ['see', 'Ask: which command ran last?'], ['see', 'Not added to the conversation'],
    ['press', 'Enter'], ['see', 'which command ran last?'], ['adv', 1600], ['see', 'No command has run in this session yet.']]),
  C('OF2-7', A, 'Owner feedback 2026-12-22 #2 and DEC-150: an empty question is refused, a long one (2,001 and 100,000 characters) is accepted; HTML and bidi text is shown as text', [], ['SC-99'], 'N', [
    chat('Update README badges'),
    ['assert', 'empty and blank are refused (TN); 2001 characters are accepted (TP), the old limit is gone', (Fam) => {
      const q = Fam.lib.chat.sideQuestion; const a = q.ask('s05', ''); const b = q.ask('s05', '   '); const c = q.ask('s05', 'x'.repeat(2001));
      return (a.reason === 'empty' && b.reason === 'empty' && c.ok === true && !('too-long' in q.REASON)) || JSON.stringify([a, b, c]);
    }],
    ['assert', 'a second question while one is answered is refused as busy', (Fam) => Fam.lib.chat.sideQuestion.ask('s05', 'again').reason === 'busy' || 'not busy'],
    ['adv', 1600],
    ['assert', 'parse accepts /btw forms only', (Fam) => { const p = Fam.lib.chat.sideQuestion.parse; return (p('/btw hello').question === 'hello' && p('/BTW').question === '' && p('/btwx hello') === null && p('btw hello') === null && p(' /btw  a b ').question === 'a b') || 'parse mismatch'; }],
    ['do', 'ask a question with markup and a bidi override', (Fam) => { Fam.lib.chat.sideQuestion.ask('s05', '<img src=x onerror=alert(1)> \u202Eevil'); Fam.clock.advance(1600); }],
    ['tap', 'Add to message'], ['tap', 'Side question'],
    ['assert', 'the markup is text and no image or script was created', (Fam) => { const root = document.querySelector('[data-screen="SC-99"]'); return (!root.querySelector('img,script') && /<img src=x/.test(root.innerText)) || 'markup interpreted'; }]]),

  // ---------------------------------------------------------------- OF3: sticky prompt
  C('OF3-1', A, 'Owner feedback 2026-12-22 #3: while a long response scrolls, the prompt of the turn in view is pinned at the top and swaps with the next turn; at the very top and in a one-turn session there is none', [], ['SC-15'], OF, [
    chat(ROUTER), TOP,
    ['assert', 'at the top of the transcript no prompt is pinned', (Fam) => document.querySelector('.chat19').hidden === true || 'pinned at top'],
    SCROLL_TO('e-tbl-a2', -150),
    ['assert', 'the second prompt is pinned', (Fam, a, X) => { const c = document.querySelector('.chat19'); return (!c.hidden && c.dataset.pushed !== 'true' && X.norm(c.innerText).startsWith('Show the benchmark per route')) || X.norm(c.innerText); }],
    SCROLL_TO('e-tbl-a3', -150),
    ['assert', 'the third prompt replaced it', (Fam, a, X) => { const c = document.querySelector('.chat19'); return (!c.hidden && X.norm(c.innerText).startsWith('So which one do we ship')) || X.norm(c.innerText); }],
    SCROLL_TO('e-tbl-a1', -150),
    ['assert', 'scrolling back up pins the earlier prompt again', (Fam, a, X) => { const c = document.querySelector('.chat19'); return (!c.hidden && X.norm(c.innerText).startsWith('Compare the router options')) || X.norm(c.innerText); }],
    chat('Rename env vars'),
    ['assert', 'a session whose single turn fits has no pinned prompt', (Fam) => document.querySelector('.chat19').hidden === true || 'pinned']]),
  C('OF3-2', A, 'Owner feedback 2026-12-22 #3: one-scroller and sticky rules: the strip lives inside the transcript scroller, takes no layout space, floats nothing, and the next prompt pushes it out instead of overlapping', [], ['SC-15'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a2', -150),
    ['assert', 'the strip is a position: sticky child of the transcript scroller with zero height', (Fam) => {
      const c = document.querySelector('.chat19'); const sc = document.querySelector('.fam-tx-list').closest('.fam-body');
      const cs = getComputedStyle(c);
      return (c.parentElement === sc && cs.position === 'sticky' && c.offsetHeight === 0) || cs.position + ' ' + c.offsetHeight + ' ' + (c.parentElement === sc);
    }],
    ['assert', 'the strip sits at the top edge of the scroller and does not extend past the column', (Fam) => {
      const bar = document.querySelector('.chat19__bar').getBoundingClientRect(); const body = document.querySelector('.fam-tx-list').closest('.fam-body'); const sc = body.getBoundingClientRect(); const fade = parseFloat(getComputedStyle(body.parentElement.querySelector(':scope > .sc15-top')).paddingBottom) * Fam.device.scale(); const top = Fam.lib.chat.overlays.band(body).top - fade; // against the solid edge of the floating header stack (DEC-151, DEC-190)
      return (Math.abs(bar.top - top) < 2 && bar.left >= sc.left - 1 && bar.right <= sc.right + 1) || JSON.stringify([bar.top, top, bar.left, bar.right, sc.left, sc.right]);
    }],
    ['assert', 'no second vertical scroller inside the strip or the transcript column', (Fam) => {
      const bad = Array.from(document.querySelectorAll('.chat19, .chat19 *, .fam-tx-list')).filter((e) => /auto|scroll/.test(getComputedStyle(e).overflowY) && e.scrollHeight > e.clientHeight + 1);
      return bad.length === 0 || bad.length + ' nested scrollers';
    }],
    SCROLL_TO('e-tbl-u3', 20),
    ['assert', 'while the next prompt arrives the strip is pushed up and out (no overlap)', (Fam) => {
      const bar = document.querySelector('.chat19__bar').getBoundingClientRect(); const next = document.querySelector('.fam-tx-item[data-key="e-tbl-u3"]').getBoundingClientRect();
      return bar.bottom <= next.top + 1 || 'strip bottom ' + Math.round(bar.bottom) + ' over next prompt top ' + Math.round(next.top);
    }]]),
  C('OF3-3', A, 'Owner feedback 2026-12-22 #3: tapping the strip scrolls to the prompt (it then starts at the top edge and its own strip is gone)', [], ['SC-15'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a2', -150), ['tap', 'Go to your message: Show the benchmark'], ['adv', 800],
    ['assert', 'the prompt starts at the top edge of the transcript', (Fam) => {
      const li = document.querySelector('.fam-tx-item[data-key="e-tbl-u2"]').getBoundingClientRect(); const top = Fam.lib.chat.overlays.band(document.querySelector('.fam-tx-list').closest('.fam-body')).top; // the edge below the floating header (DEC-151)
      return Math.abs(li.top - top) < 3 || 'prompt top ' + Math.round(li.top - top) + ' below the edge';
    }],
    ['assert', 'its own strip is not shown over it (the strip is hidden or pushed out)', (Fam, a, X) => { const c = document.querySelector('.chat19'); return c.hidden || c.dataset.pushed === 'true' || X.norm(c.innerText).startsWith('Compare') || 'strip covers the prompt'; }],
    ['assert', 'focus moved to the actions of that message', (Fam, a, X) => /Message actions/i.test(X.focusName()) || X.focusName()]]),
  C('OF3-4', A, 'Owner feedback 2026-12-22 #3: the chevron expands a long prompt to up to 6 lines (3 at compact height) and collapses it; a long press on the text expands it too', [], ['SC-15'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a3', -150),
    ['assert', 'collapsed: at most 2 lines (1 at compact height) and clipped when the prompt is longer', (Fam) => {
      const t = document.querySelector('.chat19__text'); const lh = parseFloat(getComputedStyle(t).lineHeight); const compact = Fam.layout.get().heightClass === 'compact'; const h = t.getBoundingClientRect().height;
      const w = t.querySelector('.chat19__words'); const clipped = w.scrollHeight > w.clientHeight + 1; window.__collapsed = h;
      return (h <= Math.max(32, lh * (compact ? 1 : 2) + 8) + 1 && (clipped || (!compact && t.clientWidth >= 400))) || 'height ' + h + ' clipped ' + clipped;
    }],
    ['tap', 'Expand message'], ['assert', 'expanded: the whole prompt is shown, within 6 lines (3 at compact height)', (Fam) => {
      const t = document.querySelector('.chat19__text'); const lh = parseFloat(getComputedStyle(t).lineHeight); const compact = Fam.layout.get().heightClass === 'compact';
      const h = t.getBoundingClientRect().height; const c = document.querySelector('.chat19__chev');
      const w = t.querySelector('.chat19__words'); return (c.getAttribute('aria-expanded') === 'true' && w.scrollHeight <= w.clientHeight + 1 && h >= window.__collapsed && h <= lh * (compact ? 3 : 6) + 14 && /mention the deep links/.test(t.innerText.replace(/\s+/g, ' '))) || 'h ' + h + ' collapsed ' + window.__collapsed + ' scroll ' + t.scrollHeight + '/' + t.clientHeight;
    }],
    ['tap', 'Collapse message'], ['assert', 'collapsed again', (Fam) => document.querySelector('.chat19__chev').getAttribute('aria-expanded') === 'false' || 'still expanded'],
    ['longpress', 'Go to your message: So which one'], ['assert', 'a long press (right-click or touch hold) expands the strip', (Fam) => document.querySelector('.chat19__chev').getAttribute('aria-expanded') === 'true' || 'not expanded by hold']]),
  C('OF3-5', A, 'Owner feedback 2026-12-22 #3: fold and posture: in the tabletop the strip stays in the upper half 24 dp clear of the fold; in the book it stays in the chat half; compact height shows one line', [], ['SC-15'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a2', -150),
    ['assert', 'the strip is inside the transcript pane and clear of the hinge', (Fam) => {
      const bar = document.querySelector('.chat19__bar').getBoundingClientRect(); const app = document.getElementById('fam-app').getBoundingClientRect(); const sc = Fam.device.scale() || 1;
      const l = Fam.layout.get(); const hg = l.hinge; if (!hg) return true;
      const top = (bar.top - app.top) / sc; const bottom = (bar.bottom - app.top) / sc; const left = (bar.left - app.left) / sc; const right = (bar.right - app.left) / sc;
      if (hg.orientation === 'horizontal') return bottom <= hg.y - 24 || 'strip bottom ' + Math.round(bottom) + ' within 24 dp of the fold at ' + hg.y;
      return (right <= hg.x || left >= hg.x + hg.w) || 'strip crosses the hinge: ' + Math.round(left) + '..' + Math.round(right);
    }],
    ['assert', 'at compact height the collapsed strip is one line (at most 40 dp tall)', (Fam) => { if (Fam.layout.get().heightClass !== 'compact') return true; const h = document.querySelector('.chat19__bar').getBoundingClientRect().height / (Fam.device.scale() || 1); return h <= 40 || 'height ' + h; }]]),

  // ---------------------------------------------------------------- OF4: tables
  C('OF4-1', A, 'Owner feedback 2026-12-22 #4: a GFM table is a real table: header row, column alignment from :---: , inline code and links in cells, an escaped pipe, an empty cell, clean lines (no zebra)', [], ['SC-15'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a1', 0),
    ['assert', 'a table with 5 header cells and 4 body rows', (Fam) => { const t = document.querySelector('.fam-tx-item[data-key="e-tbl-a1"] table'); return (!!t && t.querySelectorAll('thead th').length === 5 && t.querySelectorAll('tbody tr').length === 4) || 'shape'; }],
    ['assert', 'alignment: Bundle right, Nested routes centred, Option left', (Fam) => {
      const t = document.querySelector('.fam-tx-item[data-key="e-tbl-a1"] table'); const al = (i) => getComputedStyle(t.querySelectorAll('tbody tr:first-child td')[i]).textAlign;
      return (['right', 'end'].includes(al(1)) && al(2) === 'center' && ['left', 'start'].includes(al(0))) || [al(0), al(1), al(2)].join();
    }],
    ['assert', 'inline code and a link inside cells; the escaped pipe and the empty cell render', (Fam) => {
      const t = document.querySelector('.fam-tx-item[data-key="e-tbl-a1"] table');
      const code = t.querySelectorAll('td code').length; const link = !!t.querySelector('td button.fam-tx-link'); const pipe = /#\/a \| b/.test(t.innerText); const empty = Array.from(t.querySelectorAll('tbody tr:last-child td')).some((c) => c.textContent.trim() === '');
      return (code >= 4 && link && pipe && empty) || JSON.stringify({ code, link, pipe, empty });
    }],
    ['assert', 'clean lines: no fill on body rows (no zebra) and no vertical borders', (Fam) => {
      const t = document.querySelector('.fam-tx-item[data-key="e-tbl-a1"] table'); const fills = Array.from(t.querySelectorAll('tbody tr')).map((r) => getComputedStyle(r).backgroundColor); const cell = getComputedStyle(t.querySelector('tbody tr:nth-child(2) td'));
      return (new Set(fills).size === 1 && parseFloat(cell.borderLeftWidth) === 0 && parseFloat(cell.borderRightWidth) === 0 && parseFloat(cell.borderTopWidth) + parseFloat(cell.borderBottomWidth) > 0) || JSON.stringify([fills, cell.borderLeftWidth, cell.borderRightWidth]);
    }],
    ['assert', 'the header row is bold', (Fam) => parseInt(getComputedStyle(document.querySelector('.fam-tx-item[data-key="e-tbl-a1"] th')).fontWeight, 10) >= 600 || 'not bold']]),
  // B3 (DEC-170, owner rule "wrap, no needless horizontal scroll") replaces the first form of this check: cells wrap first.
  C('OF4-2', A, 'Owner feedback 2026-12-22 #4 as changed by B3: cells wrap first; a table scrolls sideways (alone, never the pane or the page) only when its minimum widths do not fit', ['US-201'], ['SC-15'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a1', 0),
    ['assert', 'the five-column table fits its pane at every size: no sideways scroll, and the transcript has none either', (Fam) => {
      const w = document.querySelector('.fam-tx-item[data-key="e-tbl-a1"] .fam-tx-table-wrap'); const sc = document.querySelector('.fam-tx-list').closest('.fam-body');
      return (getComputedStyle(w).overflowX === 'auto' && sc.scrollWidth <= sc.clientWidth + 1 && w.scrollWidth <= w.clientWidth + 1) || 'wrap ' + w.scrollWidth + '/' + w.clientWidth + ' pane ' + sc.scrollWidth + '/' + sc.clientWidth;
    }],
    ['assert', 'the long Notes cell wraps (it is several lines tall)', (Fam) => {
      const cell = document.querySelector('.fam-tx-item[data-key="e-tbl-a1"] table').querySelectorAll('tbody tr')[1].children[4]; const lh = parseFloat(getComputedStyle(cell).lineHeight);
      return cell.getBoundingClientRect().height > lh * 2 || 'height ' + cell.getBoundingClientRect().height;
    }],
    ['assert', 'the eight-column table does not fit a narrow pane: it scrolls inside itself, the transcript does not', (Fam) => {
      const w = document.querySelector('.fam-tx-item[data-key="e-tbl-a2"] .fam-tx-table-wrap'); const sc = document.querySelector('.fam-tx-list').closest('.fam-body');
      return ((w.clientWidth >= 500 || w.scrollWidth > w.clientWidth) && sc.scrollWidth <= sc.clientWidth + 1) || 'wrap ' + w.scrollWidth + '/' + w.clientWidth;
    }],
    ['assert', 'the wrap can be scrolled sideways and reached by keyboard (tabindex 0, named)', (Fam) => { const w = document.querySelector('.fam-tx-item[data-key="e-tbl-a1"] .fam-tx-table-wrap'); return (w.tabIndex === 0 && /^Table, 5 columns, 4 rows$/.test(w.getAttribute('aria-label'))) || w.getAttribute('aria-label'); }]]),
  C('OF4-3', A, 'Owner feedback 2026-12-22 #4: Copy table offers Markdown and TSV; the copies hold every row, keep the alignment row and escape pipes; TSV has one tab-separated line per row', [], ['SC-15'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a1', 0),
    ['do', 'capture the clipboard writes', (Fam) => { window.__clips = []; const w = (t) => { window.__clips.push(t); return Promise.resolve(); }; Object.defineProperty(navigator, 'clipboard', { value: { writeText: w }, configurable: true }); }],
    OPEN_COPY('e-tbl-a1'), V('Copy as Markdown'), V('Copy as TSV'), ['tap', 'Copy as Markdown'], ['see', 'Table copied as Markdown'],
    ['adv', 6000], OPEN_COPY('e-tbl-a1'), ['tap', 'Copy as TSV'], ['see', 'Table copied as TSV'],
    ['assert', 'the Markdown copy has the alignment row and the escaped pipe', (Fam) => {
      const md = window.__clips[0].split('\n'); return (md[0] === '| Option | Bundle | Nested routes | Data loading | Notes |' && md[1] === '| :--- | ---: | :---: | :---: | :--- |' && md.filter((l) => l.startsWith('|')).length === 6 && /#\/a \\\| b/.test(window.__clips[0])) || md.slice(0, 3).join(' / ');
    }],
    ['assert', 'the TSV copy has 5 tab-separated columns on every line, no markup, and the link label as text', (Fam) => {
      const lines = window.__clips[1].trim().split('\n'); return (lines.length === 5 && lines.every((l) => l.split('\t').length === 5) && !/`|\]\(/.test(window.__clips[1]) && /the design note/.test(window.__clips[1])) || lines.map((l) => l.split('\t').length).join();
    }]]),
  C('OF4-4', A, 'Owner feedback 2026-12-22 #4: a table of more than 50 rows shows 50 and "Show all N rows"; small tables have no button; Show all reveals every row; Copy still holds all rows', [], ['SC-15'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a2', 0),
    ['assert', 'the 120-row table shows 50 rows and the button; the 8-row table has none', (Fam, a, X) => {
      const tables = document.querySelectorAll('.fam-tx-item[data-key="e-tbl-a2"] .fam-tx-tbl'); const big = tables[1]; const small = tables[0];
      return (big.querySelectorAll('tbody tr').length === 50 && !!X.find('Show all 120 rows') && !small.querySelector('.fam-tx-trunc > button') && small.querySelectorAll('tbody tr').length === 8) || big.querySelectorAll('tbody tr').length + ' rows';
    }],
    ['do', 'capture the clipboard writes', (Fam) => { window.__clips = []; Object.defineProperty(navigator, 'clipboard', { value: { writeText: (t) => { window.__clips.push(t); return Promise.resolve(); } }, configurable: true }); }],
    ['tap', 'Show all 120 rows'], ['assert', 'all 120 rows are shown and the button is gone', (Fam, a, X) => { const big = document.querySelectorAll('.fam-tx-item[data-key="e-tbl-a2"] .fam-tx-tbl')[1]; return (big.querySelectorAll('tbody tr').length === 120 && !X.find('Show all 120 rows')) || big.querySelectorAll('tbody tr').length + ' rows'; }],
    ['assert', 'the bar says 4 columns, 120 rows', (Fam, a, X) => X.sees('4 columns, 120 rows') || 'no summary'],
    ['do', 'open the copy menu of the big table (scrolled into view first, as a user would)', (Fam, a, X) => { const b = document.querySelectorAll('.fam-tx-item[data-key="e-tbl-a2"] .fam-tx-tbl')[1].querySelector('button[aria-label="Copy table"]'); b.scrollIntoView({ block: 'center' }); b.click(); }],
    ['tap', 'Copy as Markdown'], ['assert', 'the copy has the header, the rule and all 120 rows', (Fam) => window.__clips[0].trim().split('\n').length === 122 || window.__clips[0].trim().split('\n').length]]),
  C('OF4-5', A, 'Owner feedback 2026-12-22 #4: the 50-row boundary: 50 rows has no button, 51 rows shows "Show all 51 rows"; a header-only table, a ragged row and Unicode cells render', [], ['SC-15'], 'N', [
    chat(ROUTER),
    ['assert', 'boundary and edge tables', (Fam) => {
      const host = document.createElement('div'); document.body.append(host);
      const md = (n) => ['| a | b |', '|--|--|'].concat(Array.from({ length: n }, (_, i) => '| ' + i + ' | x |')).join('\n');
      const mount = (text) => { const d = document.createElement('div'); d.append(Fam.lib.chat.renderMarkdown(text, {})); host.append(d); return d; };
      const r50 = mount(md(50)); const r51 = mount(md(51)); const r0 = mount(md(0));
      const ragged = mount('| a | b | c |\n|--|--|--|\n| 1 |\n| 1 | 2 | 3 | 4 |'); const uni = mount('| \u0645\u0631\u062d\u0628\u0627 | \ud83d\ude00 |\n|--|--|\n| \u65e5\u672c\u8a9e | caf\u00e9 |');
      const out = {
        r50: r50.querySelectorAll('tbody tr').length + (r50.querySelector('.fam-tx-trunc > button') ? '+btn' : ''),
        r51: r51.querySelectorAll('tbody tr').length + ':' + ((r51.querySelector('.fam-tx-trunc > button') || {}).textContent || 'nobtn'),
        r0: r0.querySelectorAll('tbody tr').length + ':' + r0.querySelectorAll('th').length,
        ragged: Array.from(ragged.querySelectorAll('tbody tr')).map((r) => r.children.length).join(),
        uni: uni.querySelector('table').innerText.replace(/\s+/g, ' '),
      };
      host.remove();
      return (out.r50 === '50' && out.r51 === '50:Show all 51 rows' && out.r0 === '0:2' && out.ragged === '3,3' && /\u0645\u0631\u062d\u0628\u0627/.test(out.uni) && /caf\u00e9/.test(out.uni)) || JSON.stringify(out);
    }]]),
  C('OF4-6', A, 'Owner feedback 2026-12-22 #4: table cells never run markup: raw HTML is text, a javascript: link is blocked, remote images stay text', [], ['SC-15'], 'N', [
    chat(ROUTER),
    ['assert', 'hostile cells render as text', (Fam) => {
      const d = document.createElement('div'); document.body.append(d);
      d.append(Fam.lib.chat.renderMarkdown('| cell |\n|--|\n| <img src=x onerror=alert(1)> |\n| [go](javascript:alert(1)) |\n| ![p](https://example.invalid/p.png) |', {}));
      const ok = !d.querySelector('img,script,a[href^="javascript"]') && /<img src=x/.test(d.innerText) && /link blocked/.test(d.innerText) && /\[image: p\]/.test(d.innerText);
      const text = d.innerText; d.remove(); return ok || text.slice(0, 160);
    }]]),
  C('OF4-7', A, 'Owner feedback 2026-12-22 #4: tables also render in the side-question answer, and the transcript keeps its one scroller (no scrollable table body)', [], ['SC-15', 'SC-99'], OF, [
    chat(ROUTER), SCROLL_TO('e-tbl-a2', 0),
    ['assert', 'no vertical scroller inside a table', (Fam) => Array.from(document.querySelectorAll('.fam-tx-table-wrap')).every((w) => getComputedStyle(w).overflowY !== 'auto' && getComputedStyle(w).overflowY !== 'scroll') || 'vertical scroller in a table'],
    chat('Update README badges'), ['tap', 'Add to message'], ['tap', 'Side question'], ['tap', 'Which tools did you use?'], ['adv', 1600], ['see', 'Calls'],
    ['assert', 'the answer holds a real table with a Copy table button', (Fam, a, X) => (!!document.querySelector('[data-screen="SC-99"] .sc99__answer table') && !!X.find('Copy table')) || 'no table in the answer']]),

  // ---------------------------------------------------------------- OF5: where the bookmarks are
  C('OF5-1', A, 'Owner feedback 2026-12-22 #5: the Sessions sidebar has a Bookmarks control with the muted count; it opens the global list (all four, every session) in every preset', [], ['SC-09', 'SC-86'], OF, [
    ROWS, INBOX, V('/^Bookmarks, 4 saved$/'),
    ['assert', 'the control is in the top chrome (header or search row), exactly once, and the count is shown', (Fam, a, X) => {
      const b = Array.from(document.querySelectorAll('#fam-app button')).filter((x) => X.isVisible(x) && /^Bookmarks/.test(x.getAttribute('aria-label') || ''));
      const app = document.getElementById('fam-app').getBoundingClientRect(); const sc = Fam.device.scale() || 1;
      return (b.length === 1 && (Fam.layout.get().posture === 'tabletop' || (b[0].getBoundingClientRect().top - app.top) / sc < 120) && /4/.test(b[0].innerText)) || b.length + ' controls';
    }],
    ['tap', '/^Bookmarks, 4 saved$/'], ['see', 'Here is how the three options'],
    ['assert', 'the global list: four rows, no This session switch', (Fam, a, X) => (window.__rows(X).length === 4 && !X.find('Show: This session')) || window.__rows(X).length + ' rows'],
    ['press', 'Escape'],
    ['do', 'remove every bookmark', (Fam) => { Fam.store.set('bookmarks', []); }],
    ['assert', 'with none saved the control is plain "Bookmarks" with no count and still opens the empty list', (Fam, a, X) => { const b = X.find('/^Bookmarks$/'); return (!!b && !/\d/.test(b.innerText)) || 'count still shown'; }],
    ['tap', '/^Bookmarks$/'], ['see', 'No saved responses'], ['see', 'Tap the bookmark under a response to keep it here.']]),
  C('OF5-2', A, 'Owner feedback 2026-12-22 #5: the collapsed rail (wide) and the drawer inside a session (phone) also reach the list', [], ['SC-09', 'SC-15', 'SC-86'], OF, [
    ROWS, chat('Update README badges'),
    ['do', 'wide: collapse the sidebar to the rail; narrow: open the drawer', (Fam, a, X) => { if (X.when('wide,!tabletop')) { Fam.shell.sidebar.setCollapsed(true); } else { Fam.shell.sidebar.openDrawer(); } }],
    ['assert', 'a Bookmarks control is visible (rail icon or drawer header)', (Fam, a, X) => !!X.find('/^Bookmarks/') || 'no control'],
    ['tap', '/^Bookmarks/'], ['see', 'Here is how the three options'],
    ['assert', 'the list is the global one and the drawer is not left open over it', (Fam, a, X) => (window.__rows(X).length === 4 && !X.find('Show: This session') && !Fam.shell.sidebar.isDrawerOpen()) || 'rows ' + window.__rows(X).length + ' drawer ' + Fam.shell.sidebar.isDrawerOpen()]]),
  C('OF5-3', A, 'Owner feedback 2026-12-22 #5: bookmarking a response shows "Saved to Bookmarks" with View, which opens this session\'s list; removing the bookmark shows no such snackbar', [], ['SC-15', 'SC-86'], OF, [
    ROWS, chat('Update README badges'), ['tap', 'Bookmark response'], ['see', 'Saved to Bookmarks'], V('View'), ['tap', '=View'],
    ['see', 'Done. The badges now point to the 0.4.0 release.'], V('Show: This session'),
    ['assert', 'the list holds this session\'s new bookmark and no other session\'s', (Fam, a, X) => (window.__rows(X).length === 1 && !X.sees('Here is a first version.')) || window.__rows(X).length + ' rows'],
    ['press', 'Escape'], ['adv', 6000], ['tap', 'Remove bookmark'], ['adv', 200],
    ['assert', 'removing it shows no "Saved to Bookmarks"', (Fam, a, X) => !X.sees('Saved to Bookmarks') || 'snackbar shown on removal']]),

  // ---------------------------------------------------------------- OF6: version drift lives in the more menu
  C('OF6-1', A, 'Owner feedback 2026-12-22 #6: the session header has no version-drift icon; with drift the more menu starts with "Newer claude version" and the more button has a dot, without drift neither', [], ['SC-15', 'SC-68'], OF, [
    chat('Migrate invoices table'),
    ['assert', 'drift: no drift control in the app bar, a dot on the more button', (Fam, a, X) => {
      const bar = document.querySelector('.fam-appbar'); const stray = Array.from(bar.querySelectorAll('button, [role=img], .fam-icon')).filter((e) => X.isVisible(e) && /newer claude|warning/i.test((e.getAttribute('aria-label') || '') + (e.dataset.icon || '')));
      const more = X.find('=More actions'); return (stray.length === 0 && !!more && more.dataset.attention === 'true') || stray.length + ' stray, dot ' + (more && more.dataset.attention);
    }],
    ['tap', '=More actions'], V('Newer claude version'),
    ['assert', '"Newer claude version" is the first row', (Fam) => /^Newer claude version/.test(document.querySelector('[role=menu] [role=menuitem]').innerText.trim()) || document.querySelector('[role=menu] [role=menuitem]').innerText],
    ['tap', 'Newer claude version'], ['see', 'claude 2.6.0 is newer than tested'], ['see', 'Terminal always works'], V('Open Terminal'), ['press', 'Escape'],
    chat('Fix flaky login test'),
    ['assert', 'no drift: no dot on the more button', (Fam, a, X) => { const more = X.find('=More actions'); return (!!more && more.dataset.attention !== 'true') || 'dot shown'; }],
    ['tap', '=More actions'], ['notsee', 'Newer claude version'], V('Details')]),
  C('OF6-2', A, 'Owner feedback 2026-12-22 #6: Details keeps the version as a fact line, with the drift note only when it applies', [], ['SC-15', 'SC-68'], 'N', [
    chat('Migrate invoices table'), ['tap', '=More actions'], ['tap', 'Details'], ['see', 'claude 2.6.0 · newer than tested (≤ 2.5.x)'], ['press', 'Escape'],
    chat('Fix flaky login test'), ['tap', '=More actions'], ['tap', 'Details'], ['see', 'claude 2.4.1'], ['notsee', 'newer than tested']]),

  // ---------------------------------------------------------------- OF7: one Deny / Allow once pair, no icons
  C('OF7-1', A, 'Owner feedback 2026-12-22 #7: the permission card (inline and the detail pane): Deny and Allow once have the same height, font size, weight, line height and radius, neither has an icon, and each is as wide as its label plus padding and at most 3 times its label (no equal width, DEC-163)', [], ['SC-24', 'SC-15'], OF, [
    chat('Add rate limiter'),
    ['assert', 'the inline pair matches and has no icon', (Fam, a, X) => {
      const pair = document.querySelector('.fam-card .fam-decision'); if (!pair) return 'no pair';
      const b = Array.from(pair.querySelectorAll('button')); const cs = b.map((x) => getComputedStyle(x)); const r = b.map((x) => x.getBoundingClientRect());
      const same = (k) => cs[0][k] === cs[1][k];
      return (b.length === 2 && /^Deny$/.test(b[0].innerText.trim()) && /^Allow once$/.test(b[1].innerText.trim()) && same('fontSize') && same('fontWeight') && same('lineHeight') && same('borderRadius') && Math.abs(r[0].height - r[1].height) < 0.5 && b.every((x) => { const g = document.createRange(); g.selectNodeContents(x); const tw = Math.max(...Array.from(g.getClientRects()).map((q) => q.width)); const c = getComputedStyle(x); const extra = x.getBoundingClientRect().width - tw - parseFloat(c.paddingLeft) - parseFloat(c.paddingRight) - parseFloat(c.borderLeftWidth) - parseFloat(c.borderRightWidth); return extra <= 2 && x.getBoundingClientRect().width <= 3 * tw; }) && b.every((x) => !x.querySelector('svg, .fam-icon'))) || JSON.stringify([cs[0].fontSize, cs[1].fontSize, cs[0].fontWeight, cs[1].fontWeight, r[0].height, r[1].height, r[0].width, r[1].width]);
    }],
    ['do', 'open the detail pane', (Fam) => { Fam.router.setSupport('SC-24', { sessionId: 's02', cardId: 'k-perm-1' }); }],
    ['assert', 'the pane pair matches too (all card pairs on screen are equal)', (Fam) => {
      const pairs = Array.from(document.querySelectorAll('.fam-decision')).filter((p) => p.getBoundingClientRect().width > 0); if (!pairs.length) return 'no pair';
      return pairs.every((pair) => { const b = Array.from(pair.querySelectorAll('button')); const cs = b.map((x) => getComputedStyle(x)); const r = b.map((x) => x.getBoundingClientRect());
        return b.length === 2 && cs[0].fontSize === cs[1].fontSize && cs[0].fontWeight === cs[1].fontWeight && cs[0].lineHeight === cs[1].lineHeight && cs[0].borderRadius === cs[1].borderRadius && Math.abs(r[0].height - r[1].height) < 0.5 && b.every((x) => !x.querySelector('svg, .fam-icon')); }) || 'a pair differs';
    }],
    ['assert', 'the filled one is the only visual difference: Deny has an outline and no fill, Allow once is filled', (Fam) => {
      const b = Array.from(document.querySelector('.fam-decision').querySelectorAll('button')); const d = getComputedStyle(b[0]); const a = getComputedStyle(b[1]);
      return (d.backgroundColor === 'rgba(0, 0, 0, 0)' && parseFloat(d.borderTopWidth) >= 1 && a.backgroundColor !== 'rgba(0, 0, 0, 0)') || d.backgroundColor + ' / ' + a.backgroundColor;
    }]]),
  C('OF7-2', A, 'Owner feedback 2026-12-22 #7: Allow once still needs the biometric (the sheet keeps its fingerprint prompt); Deny does not; no auto-icon is added to either in any dialog', [], ['SC-24', 'SC-73'], 'N', [
    chat('Add rate limiter'), ['tap', 'Allow once'], ['see', 'Confirm it'], ['see', 'Allow once: rm -rf ./build && npm run build'],
    ['assert', 'the biometric sheet shows a fingerprint glyph and its own buttons only', (Fam, a, X) => { const m = X.modalRoot(); return (!!m && !!m.querySelector('svg') && !/Allow once/.test(Array.from(m.querySelectorAll('button')).map((b) => b.innerText).join('|'))) || 'unexpected sheet'; }],
    ['tap', 'Cancel'], ['assert', 'cancelled: the card stays pending', (Fam) => Fam.store.get('cards').find((c) => c.id === 'k-perm-1').status === 'pending' || 'not pending'],
    ['assert', 'the icon map has no auto-icon for the decision words', (Fam) => ['Allow', 'Allow once', 'Approve', 'Deny', 'Reject'].every((w) => Fam.icons.forAction(w) === null) || 'a decision word still maps to an icon']]),
  C('OF7-3', A, 'Owner feedback 2026-12-22 #7: the other cards use the same pair: question (Skip / Submit) and plan review (Keep planning / Approve) match, no icons; the "more" menu is untouched', [], ['SC-26', 'SC-27'], OF, [
    chat('Migrate invoices table'),
    ['assert', 'Skip / Submit match', (Fam) => {
      const pair = document.querySelector('.fam-card .fam-decision'); if (!pair) return 'no pair'; const b = Array.from(pair.querySelectorAll('button')); const cs = b.map((x) => getComputedStyle(x));
      return (b.length === 2 && /^Skip$/.test(b[0].innerText.trim()) && /^Submit$/.test(b[1].innerText.trim()) && cs[0].fontSize === cs[1].fontSize && cs[0].fontWeight === cs[1].fontWeight && Math.abs(b[0].getBoundingClientRect().height - b[1].getBoundingClientRect().height) < 0.5 && b.every((x) => !x.querySelector('svg, .fam-icon'))) || 'pair differs';
    }],
    chat('Plan dark mode'),
    ['assert', 'Keep planning / Approve match', (Fam) => {
      const pairs = Array.from(document.querySelectorAll('.fam-card .fam-decision')); const pair = pairs[pairs.length - 1]; if (!pair) return 'no pair'; const b = Array.from(pair.querySelectorAll('button')); const cs = b.map((x) => getComputedStyle(x));
      return (b.length === 2 && /Keep planning/.test(b[0].innerText) && /^Approve$/.test(b[1].innerText.trim()) && cs[0].fontSize === cs[1].fontSize && cs[0].fontWeight === cs[1].fontWeight && Math.abs(b[0].getBoundingClientRect().height - b[1].getBoundingClientRect().height) < 0.5 && b.every((x) => !x.querySelector('svg, .fam-icon'))) || 'pair differs';
    }]]),
  C('OF7-4', A, 'Owner feedback 2026-12-22 #7: the terminal prompt lists "Allow once" and "Deny" as plain numbered text; the echoed answer carries no check or cross glyph', [], ['SC-16'], 'N', [
    ['do', 'open the terminal on the permission card', (Fam) => { Fam.router.setSupport('SC-16', { sessionId: 's02', scenario: 'dialog', cardId: 'k-perm-1' }); }], ['adv', 4000],
    ['assert', 'the dialog and its answer have no glyphs', (Fam, a, X) => { const t = document.querySelector('#fam-app').innerText; return (/Allow this action\?/.test(t) && /1\. Allow once/.test(t) && /2\. Deny/.test(t) && !/[\u2714\u2716\u2713\u2717]/.test(t)) || t.slice(0, 200); }],
    ['press', 'Enter'], ['adv', 500],
    ['assert', 'after the answer no glyph is printed', (Fam) => !/[\u2714\u2716\u2713\u2717]/.test(document.querySelector('#fam-app').innerText) || 'glyph found']]),

  // ---------------------------------------------------------------- OF8: Add folder and Move in the more menu
  C('OF8-1', A, 'Owner feedback 2026-12-22 #8: the more menu has Add directory... (enabled on a live session) and the two Move items; Move to current project only where it applies', [], ['SC-15', 'SC-12'], OF, [
    chat('Add rate limiter'), ['tap', '=More actions'], V('Add directory…'), V('Move to current project'), V('Change directory…'),
    ['assert', 'all three are enabled and in the order Move to current project, Change directory, Add directory, with no submenu', (Fam) => {
      const names = Array.from(document.querySelectorAll('[role=menu] [role=menuitem]')).map((b) => b.innerText.trim().replace(/\s+/g, ' ')); const i = names.indexOf('Move to current project');
      const dis = Array.from(document.querySelectorAll('[role=menu] [role=menuitem]')).filter((b) => /Add directory|Move to|Change directory/.test(b.innerText) && b.disabled).length;
      return (names.slice(i, i + 3).join('|') === 'Move to current project|Change directory…|Add directory…' && !names.includes('Session actions…') && dis === 0) || names.join('|') + ' disabled ' + dis;
    }],
    ['press', 'Escape'], chat('Fix flaky login test'), ['tap', '=More actions'], V('Add directory…'), ['notsee', 'Move to current project'],
    ['assert', 'a working session: Change directory is disabled with its reason, Add directory is enabled', (Fam, a, X) => { const m = X.find('Change directory…'); const f = X.find('Add directory…'); return (!!m && m.disabled && /working/i.test(m.title) && !!f && !f.disabled) || 'move ' + (m && m.disabled) + ' add ' + (f && f.disabled); }]]),
  C('OF8-2', A, 'Owner feedback 2026-12-22 #8: Add directory is disabled with its reason when the session is not live here (not running, open in VS Code) or the computer is offline', [], ['SC-15', 'SC-12'], OF, [
    chat('Try new router (fork)'), ['tap', '=More actions'],
    ['assert', 'not running: disabled, reason on the row', (Fam, a, X) => { const f = X.find('Add directory…'); return (!!f && f.disabled && /Continue the session first/.test(f.title)) || (f && f.title); }],
    ['press', 'Escape'], chat('Explore caching'), ['tap', '=More actions'],
    ['assert', 'open in VS Code: disabled, read-only reason', (Fam, a, X) => { const f = X.find('Add directory…'); return (!!f && f.disabled && /Read-only here/.test(f.title)) || (f && f.title); }],
    ['press', 'Escape'], chat('Update README badges'), ['do', 'go offline', (Fam) => { Fam.store.set('ui.forceState', 'offline'); }], ['tap', '=More actions'],
    ['assert', 'offline: disabled, the connection reason', (Fam, a, X) => { const f = X.find('Add directory…'); return (!!f && f.disabled && /connect/i.test(f.title)) || (f && f.title); }],
    ['assert', 'the lib refuses while offline', (Fam) => Fam.lib.sessions.folders.availability('s05').ok === false || 'allowed offline']]),
  C('OF8-3', A, 'Owner feedback 2026-12-22 #8: Add directory: picker "Add a directory to this session" starts at the session folder (already part: off), a folder inside is added straight away, the transcript records it, Details and the subtitle list it; settings and the session row are untouched', [], ['SC-12', 'SC-15'], OF, [
    chat('Update README badges'),
    ['do', 'remember settings and session row', (Fam) => { window.__before = JSON.stringify([Fam.store.get('settings'), Fam.store.get('sessions').find((s) => s.id === 's05')]); }],
    ['tap', '=More actions'], ['tap', 'Add directory…'], ['see', 'Add a directory to this session'], ['see', 'Already part of this session'],
    ['assert', 'the button is off for the session folder', (Fam, a, X) => { const b = X.find('=Add directory'); return (!!b && b.disabled) || 'enabled'; }],
    ['tap', 'assets'], ['see', 'For this session only. Nothing is saved to settings.'], ['tap', '=Add directory'], ['see', 'Adding…'], ['adv', 1400], ['see', 'Added assets for this session'],
    ['assert', 'back in the chat, the transcript recorded the folder and nothing else changed', (Fam) => {
      const rec = Fam.store.get('transcripts.s05').filter((e) => e.kind === 'folder-added');
      return (rec.length === 1 && rec[0].path === '/home/dev/work/atlas-web/assets' && window.__before === JSON.stringify([Fam.store.get('settings'), Fam.store.get('sessions').find((s) => s.id === 's05')])) || JSON.stringify(rec);
    }],
    ['see', 'Added /home/dev/work/atlas-web/assets for this session'], ['tap', '=More actions'], ['tap', 'Details'], ['see', '/\\/home\\/dev\\/work\\/atlas-web\\/assets/'], ['see', 'added'],
    ['assert', 'Details lists the folders, cwd first', (Fam) => { const li = Array.from(document.querySelectorAll('.chat05-folders li')).map((e) => e.innerText.trim()); return (li.length === 2 && li[0] === '/home/dev/work/atlas-web' && /assets/.test(li[1])) || JSON.stringify(li); }],
    ['assert', 'the same folder cannot be added twice', (Fam) => Fam.lib.sessions.folders.check('s05', '/home/dev/work/atlas-web/assets') === Fam.lib.sessions.folders.REASON.already || 'allowed twice']]),
  C('OF8-4', A, 'Owner feedback 2026-12-22 #8: a folder outside the session folder triggers the CLI prompt, answered "Yes, for this session" only; a refusal shows its reason and adds nothing; the root and an added folder are refused', [], ['SC-12'], 'N', [
    chat('Update README badges'), ['tap', '=More actions'], ['tap', 'Add directory…'], ['tap', 'work'],
    ['assert', 'the parent folder is selectable', (Fam, a, X) => { const b = X.find('=Add directory'); return (!!b && !b.disabled) || 'disabled'; }],
    ['tap', '=Add directory'], ['see', 'answering the folder prompt with \u201CYes, for this session\u201D'], ['adv', 1400], ['see', 'Added work for this session'],
    chat('Update README badges'), ['tap', '=More actions'], ['tap', 'Add directory…'], ['tap', 'bin'], ['tap', '=Add directory'],
    ['do', 'the session refuses', (Fam) => { Fam.store.set('ui.forceState', 'error'); }], ['adv', 1400],
    ['see', 'The session did not accept this directory. Try again.'],
    ['assert', 'only the first folder was recorded', (Fam) => Fam.store.get('transcripts.s05').filter((e) => e.kind === 'folder-added').length === 1 || 'a refused folder was recorded'],
    ['assert', 'the root and an added folder are refused by the check, another folder is allowed', (Fam) => { const f = Fam.lib.sessions.folders; return (f.check('s05', '/') === f.REASON.root && f.check('s05', '/home/dev/work/atlas-web') === f.REASON.already && f.check('s05', '/home/dev/other') === '') || 'check mismatch'; }]]),
  C('OF8-5', A, 'Owner feedback 2026-12-22 #8: Change directory... in the more menu opens the same flow as the list (the folder picker in move mode); Move to current project is offered only outside the current project', [], ['SC-12', 'SC-20'], 'N', [
    chat('Update README badges'), ['tap', '=More actions'], ['tap', 'Change directory…'], ['see', 'Change directory'], V('=Move here'), ['press', 'Escape'],
    chat('Add rate limiter'), ['tap', '=More actions'], ['tap', 'Move to current project'], ['see', 'From ~/work/atlas-api to ~/work/atlas-web.'], ['press', 'Escape']]),
];
