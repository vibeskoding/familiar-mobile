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
const bio = () => [['see', "/Confirm it.s you/"], ['tap', 'Fingerprint sensor'], ['adv', 700], ['adv', 500]];
const SEND = (text) => [['type', 'field:Message', text], ['tap', '=Send']];
// A second request of s02, as the hook delivers it.
const SECOND = ['do', 'a second request of the session arrives', (Fam) => { Fam.lib.chat.cards.arrive({ id: 'k-pd-2', sessionId: 's02', kind: 'permission', tool: 'Bash', input: 'npm run deploy', description: 'Deploy', hints: [] }); }];
const STATUS = (want) => ['assert', 'the requests of the session are ' + JSON.stringify(want), (Fam, a) => {
  const got = Object.fromEntries(Object.keys(a).map((id) => [id, Fam.store.get('cards').find((c) => c.id === id).status])); return JSON.stringify(got) === JSON.stringify(a) || JSON.stringify(got);
}, want];
const LOG = 'button:Approvals';
const NO_LOG = ['assert', 'no Approvals button', (Fam, a, X) => !X.find('button:Approvals') || 'there is one'];
const IN_BOX = ['assert', 'the message box has the focus', () => document.activeElement.classList.contains('chat02-field') || document.activeElement.className];

module.exports = [
  // ---------------------------------------------------------------- answered requests and the mode note (US-038, DEC-194)
  C('PD-01', A, 'US-038: an answered request leaves the chat for the Approvals popup, newest first, and its call stays in the chat as a row (TP); nothing but a card to answer stands above the message box (TN)', ['US-038'], ['SC-15', 'SC-108'], 'CORE', [
    chat(WAITS), NO_LOG, SECOND, ['scrollto', 'Allow once'],
    ['do', 'the first request is answered on the computer', (Fam) => { Fam.lib.chat.cards.answerOnComputer('k-perm-1'); }], ['adv', 100],
    ['assert', 'the chat holds the open card only, and the call of the other one as a row', () => {
      const scr = document.querySelector('[data-screen="SC-15"]'); const ids = Array.from(scr.querySelectorAll('.fam-card')).map((c) => c.dataset.cardId);
      return (ids.join() === 'k-pd-2' && !/Answered on Studio desktop/.test(scr.querySelector('.fam-dock').innerText) && /Ran a command/.test(scr.querySelector('.sc15-list').innerText)) || ids.join();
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

  // ---------------------------------------------------------------- an answer is never repeated (US-035, DEC-195)
  C('PD-04', A, 'US-035: after an answer the focus is in the message box, not on the next card (TP), and the phone keyboard stays closed until the box is tapped', ['US-035'], ['SC-15', 'SC-24'], 'N', [
    chat(WAITS), SECOND, ['scrollto', 'Allow once'],
    ['do', 'Allow once of the first card', () => { const b = Array.from(document.querySelectorAll('[data-card-id="k-perm-1"] button')).find((x) => x.textContent === 'Allow once'); b.focus(); b.click(); }], ...bio(), ['adv', 100],
    IN_BOX, STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'pending' }),
    ['assert', 'on touch the box asks for no keyboard yet; a tap on it does', (Fam) => { const f = document.activeElement; const before = f.inputMode; f.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true })); return (before === (Fam.shell.keyboardActive() ? '' : 'none') && f.inputMode === '') || before + '/' + f.inputMode; }]]),
  C('PD-05', A, 'US-035: a held key and the second tap of a double tap answer nothing, neither the same card nor the next one (TP); two separate taps each work (TN); a held Enter in the message box sends nothing (TP)', ['US-035'], ['SC-15', 'SC-24'], 'P', [
    chat(WAITS), SECOND, ['scrollto', 'Allow once'],
    ['do', 'repeated Enter, Space and 1 on both cards, and double clicks', () => {
      const out = window.__pd = []; const buttons = () => Array.from(document.querySelectorAll('[data-screen="SC-15"] .fam-card__actions button'));
      buttons().forEach((b) => ['Enter', ' ', '1', 'Escape'].forEach((key) => { const e = new KeyboardEvent('keydown', { key, repeat: true, bubbles: true, cancelable: true }); b.dispatchEvent(e); out.push([key, e.defaultPrevented]); }));
      const first = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true }); buttons()[0].dispatchEvent(first); window.__pdFirst = first.defaultPrevented;
      const deny = buttons().filter((b) => b.textContent === 'Deny'); const tap = (b, detail, x) => b.dispatchEvent(new MouseEvent('click', { detail, clientX: x, clientY: 9, bubbles: true, cancelable: true }));
      tap(document.querySelector('.chat02-field'), 1, 40); tap(deny[0], 1, 44); tap(deny[1], 1, 50); tap(deny[1], 2, 50); // the second and third tap of one place, then a counted double click
    }], ['adv', 800],
    ['assert', 'every repeated key was dropped, a first press was not', () => (window.__pd.length > 0 && window.__pd.every(([, dropped]) => dropped) && !window.__pdFirst) || JSON.stringify([window.__pd, window.__pdFirst])],
    ['assert', 'no request was answered by the double taps', (Fam) => { const n = Fam.store.get('cards').filter((c) => c.sessionId === 's02' && c.status !== 'pending').length; return (n === 0) || n + ' answered'; }],
    ['do', 'two taps far apart, one on each card', () => {
      const deny = Array.from(document.querySelectorAll('[data-screen="SC-15"] .fam-card__actions button')).filter((b) => b.textContent === 'Deny');
      deny.forEach((b, i) => b.dispatchEvent(new MouseEvent('click', { detail: 1, clientX: 900 + i * 400, clientY: 9, bubbles: true, cancelable: true })));
    }], ['adv', 800], STATUS({ 'k-perm-1': 'answeredHere', 'k-pd-2': 'answeredHere' }),
    chat(IDLE), ['type', 'field:Message', 'typed before the answer'],
    ['do', 'a held Enter in the message box', (Fam) => { Fam.store.set('ui.hardwareKeyboard', true); const f = document.querySelector('.chat02-field'); f.focus(); const e = new KeyboardEvent('keydown', { key: 'Enter', ctrlKey: true, repeat: true, bubbles: true, cancelable: true }); f.dispatchEvent(e); }],
    ['assert', 'the draft stays', () => document.querySelector('.chat02-field').value === 'typed before the answer' || document.querySelector('.chat02-field').value],
    ['press', 'Control+Enter'], ['assert', 'one press sends it', () => document.querySelector('.chat02-field').value === '' || document.querySelector('.chat02-field').value]]),

  // ---------------------------------------------------------------- effort (US-033, DEC-196)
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

  // ---------------------------------------------------------------- live figures (US-023, US-145, DEC-197)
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

  // ---------------------------------------------------------------- resume (US-051, DEC-198)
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

  // ---------------------------------------------------------------- what `@` lists (US-031, DEC-199)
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

  // ---------------------------------------------------------------- diagrams (US-154, DEC-200)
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

  // ---------------------------------------------------------------- a question in the terminal (US-041, DEC-201)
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
