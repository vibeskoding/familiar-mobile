'use strict';
// Parity batch B (2026-12-22): gaps of familiar-vscode that mobile lacked (sweep 3, H-03, H-04, H-05, H-07, H-14, H-16). Each check has a positive run
// and a negative run: H-03 transcript allow-list (US-188) and injected text (US-189), H-04 images (US-190), H-05 /clear and /cd (US-191), H-07 setup
// gates (US-192), H-14 branch (US-193), H-16 mention paths (US-031). Step functions are serialised into the page: no closure over this file.
const { C } = require('../c.js');
const A = 'chat';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const MORE = ['tap', '=More actions'];
// Installed in the page (step functions are serialised and cannot see this file): window.__pb.window.__pb.texts() lists the system rows on screen.
const INSTALL = ['do', 'install the parity-b probe', () => { window.__pb = { texts: () => Array.from(document.querySelectorAll('.fam-tx-system')).map((e) => e.innerText.trim()) }; }];

module.exports = [
  // ---------------------------------------------------------------- H-03 allow-list
  C('PB-01', A, 'H-03, US-188: a user or assistant record that cannot be read is one "Unsupported item" row each, never collapsed; bookkeeping records and an assistant record with no block draw nothing; an assistant record whose first block is an image is unsupported (TP)', ['US-188'], ['SC-15'], 'N', [
    chat('Explore caching'),
    ['assert', 'seven Unsupported item rows (six unreadable records and one unknown first block), each a muted system row with no button, and no "items not shown" row', () => { const r = Array.from(document.querySelectorAll('.fam-tx-unknown')); return (r.length === 7 && r.every((x) => x.innerText.trim() === 'Unsupported item' && !x.querySelector('button')) && !/items? not shown/.test(document.body.innerText)) || r.length; }],
    ['see', 'The hybrid option keeps a small memory cache and spills to disk.'], ['see', 'A tool-use block first is known: the record is drawn.'],
    ['notsee', 'No block at all.'], ['notsee', 'This record starts with a block the app does not know.'], ['notsee', 'queue-operation'], ['notsee', 'file-history-snapshot']]),
  C('PB-02', A, 'H-03, US-188 negative: bookkeeping never gets a row, a sidechain and an error are handled, the first block decides, and a long session with an unknown record shows no "Unsupported item" (TN); the pure rule is exact', ['US-188'], ['SC-15'], 'N', [
    chat('Fix flaky login test'),
    ['assert', 'no Unsupported item in an ordinary session', () => document.querySelectorAll('.fam-tx-unknown').length === 0 || 'a row appeared'],
    ['assert', 'the pure rule: one row per unreadable record, skipped records between them change nothing, a sidechain, an error that is kept, unknown types, empty and null input', () => {
      const t = Fam.lib.system.transcriptAllow; const u = (id) => ({ id, type: 'unreadable', role: 'user' }); const a = (id, blocks) => ({ id, type: 'assistant', text: 'x', blocks });
      const shape = (l) => t.project(l).map((e) => e.type).join(',');
      const out = [
        shape([u('1'), u('2'), a('3'), u('4')]) === 'unsupported,unsupported,assistant,unsupported',
        shape([u('1'), { id: 'q', type: 'queue-operation' }, u('2')]) === 'unsupported,unsupported',
        shape([u('1'), { id: 'c', type: 'assistant', sidechain: true, text: 's' }, u('2')]) === 'unsupported,unsupported',
        shape([{ id: 'e', type: 'error', text: 'API error' }, u('1')]) === 'error,unsupported',
        shape([{ id: 'n', type: 'telemetry_note' }, { id: 'm', type: 'summary', message: { role: 'user' } }]) === '',
        shape([]) === '', shape(null) === '', shape([null, undefined, u('1')]) === 'unsupported',
      ];
      return out.every(Boolean) || out.join();
    }],
    ['assert', 'the first block decides: the six known types draw, any other type is unsupported, no block is skipped, a known first block with an unknown second one draws, no `blocks` field is already parsed', () => {
      const t = Fam.lib.system.transcriptAllow; const one = (blocks) => t.project([{ id: 'a', type: 'assistant', text: 'x', blocks }]).map((e) => e.type).join();
      const known = ['text', 'thinking', 'redacted_thinking', 'tool_use', 'server_tool_use', 'mcp_tool_use'].map((k) => one([{ type: k }]) === 'assistant');
      const out = known.concat([one([{ type: 'image' }]) === 'unsupported', one([{ type: 'document' }, { type: 'text' }]) === 'unsupported', one([{ type: 'text' }, { type: 'image' }]) === 'assistant', one([]) === '', one(undefined) === 'assistant', one([null]) === 'unsupported']);
      return out.every(Boolean) || out.join();
    }],
    chat('Long investigation'), INSTALL,
    ['assert', 'no "Unsupported item" for the unknown record of the long session', () => !window.__pb.texts().some((x) => /Unsupported item/.test(x)) || 'drawn']]),

  // ---------------------------------------------------------------- H-03 injected text
  C('PB-03', A, 'H-03, US-189: injected text is never raw: a reminder is cut from the prompt, a slash command and its output and a task notification are one compact system line each (TP)', ['US-189'], ['SC-15'], 'N', [
    chat('Explore caching'),
    ['see', 'Use the hybrid option, and keep the disk part small.'], ['see', 'Ran /model opus'], ['see', 'Set model to opus …'],
    ['see', 'Background task: Background command "npm run bench" completed (exit code 0)'],
    ['notsee', 'Plan mode is still active'], ['notsee', 'Todo list is empty'], ['notsee', '<system-reminder>'], ['notsee', '<command-name>'], ['notsee', '<task-notification>'], ['notsee', '<local-command-stdout>'],
    ['assert', 'the three system lines have kind note, and the prompt that held only a reminder drew nothing', () => { const n = Array.from(document.querySelectorAll('.fam-tx-system[data-kind="note"]')); return (n.length === 3 && !document.querySelector('[data-key="e-ta-r1"]')) || n.length; }]]),
  C('PB-04', A, 'H-03, US-189 negative: text that only mentions a tag, an unclosed tag and an ordinary prompt stay as the user typed them (TN); the cleaner is exact on its cases', ['US-189'], ['SC-15'], 'N', [
    chat('Explore caching'),
    ['assert', 'cleanPrompt keeps what is not a closed block, cuts what is, and returns one note per command', () => {
      const c = Fam.lib.system.transcriptAllow.cleanPrompt;
      const ok = [
        c('Explain the word system-reminder please').text === 'Explain the word system-reminder please' && !c('Explain the word system-reminder please').changed,
        c('<system-reminder>never closed').text === '<system-reminder>never closed' && c('<system-reminder>never closed').changed === true,
        c('plain').changed === false && c('').text === '' && c(null).text === '' && c(undefined).notes.length === 0,
        c('<system-reminder>a</system-reminder><system-reminder>b</system-reminder>hello').text === 'hello',
        c('<command-name>/compact</command-name>').notes[0] === 'Ran /compact',
        c('<local-command-stdout></local-command-stdout>').notes.length === 0,
        c('<local-command-stdout>one\ntwo</local-command-stdout>').notes[0] === 'one …',
        c('<task-notification><summary>done</summary></task-notification>').notes[0] === 'Background task: done',
        c('<ide_opened_file>The user opened a.ts</ide_opened_file>fix it').text === 'fix it',
        c('x'.repeat(400) === 'x'.repeat(400) ? '<command-name>/' + 'y'.repeat(400) + '</command-name>' : '').notes[0].length <= 160,
      ];
      return ok.every(Boolean) || ok.join();
    }]]),
  C('PB-05', A, 'H-03, US-189: a hidden-tag block of a tool result is never deleted: it leaves the output and stays reachable, collapsed, as "System note" under the row (TP); a result without one has no such row (TN)', ['US-189'], ['SC-15'], 'N', [
    chat('Explore caching'), ['tap', 'Read a file'], ['tap', 'Read, docs/cache.md'],
    ['see', 'Cache design notes'], ['notsee', 'consider whether it is malware'], ['see', 'System note'],
    ['tap', 'System note'], ['see', 'consider whether it is malware'],
    ['assert', 'the block is shown whole, tags included, as inert text', () => { const p = Array.from(document.querySelectorAll('.fam-tx-note pre')).pop(); return (!!p && p.textContent.indexOf('<system-reminder>') === 0 && p.textContent.indexOf('</system-reminder>') > 0) || (p && p.textContent); }],
    chat('Fix flaky login test'),
    ['assert', 'an ordinary session has no System note', () => document.querySelectorAll('.fam-tx-note').length === 0 || 'present'],
    ['assert', 'splitHidden leaves a result without a block untouched and returns every block', () => { const s = Fam.lib.system.transcriptAllow.splitHidden; const a = s('plain\n'); const b = s('a<system-reminder>1</system-reminder>b<system-reminder>2</system-reminder>'); return (a.text === 'plain\n' && a.notes.length === 0 && b.notes.length === 2 && b.text === 'ab' && s(null).text === '') || JSON.stringify([a, b]); }]]),

  // ---------------------------------------------------------------- H-04 images
  C('PB-06', A, 'H-04, US-190: one user record with its pictures shows a 56 dp tile and the file name for each known picture, drops the trailing @path lines and the pasted-content wrapper lines, and a tap opens the viewer (TP)', ['US-190'], ['SC-15', 'SC-69'], 'N', [
    chat('Refactor parser'),
    ['assert', 'two tiles of 56 dp thumbnails with their names, in order, at least 48 dp tall', () => { const t = Array.from(document.querySelectorAll('.fam-tx-imgtile')); const k = Fam.device.scale(); return (t.length === 2 && t.every((x) => Math.abs(x.querySelector('img').getBoundingClientRect().width / k - 56) < 0.6 && x.getBoundingClientRect().height / k >= 47.5) && t[0].innerText.trim() === 'Screenshot_2026-12-21-09-12.png' && t[1].innerText.trim() === 'IMG_0042.jpg') || t.map((x) => x.innerText).join('|'); }],
    ['see', 'Ignore [Image #3].'], ['see', 'expected: 3 modules'],
    ['assert', 'no trailing @path line, no wrapper and no meta text in the page', () => !/familiar\/uploads|pasted_content|\[Image: source/.test(document.body.innerText) || 'shown'],
    ['assert', 'the transcript itself is unchanged: the stored text still holds the lines and the wrapper, and the meta record is stored', () => { const l = Fam.store.get('transcripts.s07'); const e = l.find((x) => x.id === 'e-im-1'); return (/\n@\/home\/dev\/\.cache\/familiar\/uploads\/IMG_0042\.jpg\n/.test(e.text) && /pasted_content/.test(e.text) && l.some((x) => /\[Image: source/.test(x.text))) || 'changed'; }],
    ['tap', 'Open image IMG_0042.jpg, [Image #2]'],
    ['assert', 'the viewer shows that picture', (Fam, a, X) => (X.sees('IMG_0042.jpg') && !!document.querySelector('.fv-image .fv-img-stage')) || 'no viewer'],
    ['press', 'Escape']]),
  C('PB-07', A, 'H-04, US-190 negative: a missing picture draws no tile and its token stays; a meta [Image: source: ...] record is not drawn but a message that only quotes it is (TN, TP); the bubble rules are exact', ['US-190'], ['SC-15'], 'N', [
    chat('Refactor parser'),
    ['assert', 'no tile for old mockup.png, and the meta record has no bubble', () => !Array.from(document.querySelectorAll('.fam-tx-imgtile')).some((x) => /old mockup/.test(x.innerText)) && !document.querySelector('[data-key="e-im-2"]') || 'drawn'],
    ['do', 'the file is back (the record gets a new object)', (Fam) => { Fam.store.update('transcripts.s07', (l) => l.map((e) => (e.id === 'e-im-1' ? Object.assign({}, e, { images: e.images.map((i) => Object.assign({}, i, { missing: false })) }) : e))); }], ['adv', 200],
    ['assert', 'now three tiles', () => document.querySelectorAll('.fam-tx-imgtile').length === 3 || document.querySelectorAll('.fam-tx-imgtile').length],
    ['do', 'a user message that only mentions the meta form', (Fam) => { Fam.lib.chat.turns.append('s07', { id: 'pb-meta', type: 'user', text: 'What does [Image: source: x.png] mean?', send: 'sent' }); }], ['adv', 200],
    ['see', 'What does [Image: source: x.png] mean?'],
    ['assert', 'parse: trailing image lines only, quoted path, non-image line kept, wrapper lines dropped, blocks first, no token shows every picture, repeated token one tile', () => {
      const I = Fam.lib.system.images; const names = (e) => I.tiles(e).map((p) => p.name).join();
      const a = I.parse({ text: 'x [Image #1]\n@src/a.ts\n@/up/a.png\n@"/up/b c.jpg"' });
      const b = I.parse({ text: '<pasted_content id="1">\nkeep me\n</pasted_content>\nrest' });
      const ok = [a.text === 'x [Image #1]\n@src/a.ts', a.pictures.length === 2 && a.pictures[1].name === 'b c.jpg', b.text === 'keep me\nrest',
        names({ text: 'no token\n@/up/a.png\n@/up/b.png' }) === 'a.png,b.png', names({ text: '[Image #1] [Image #1]\n@/up/a.png' }) === 'a.png',
        names({ text: '[Image #2]', images: [{ name: 'one.png' }, { name: 'two.png' }] }) === 'two.png', names({ text: '[Image #9]\n@/up/a.png' }) === '',
        I.parse({ text: null }).text === '', I.parse({}).pictures.length === 0, I.numbersIn('[Image #2] x [Image #10] [Image # 4] [image #5]').join() === '2,10'];
      return ok.every(Boolean) || ok.join();
    }],
    ['assert', 'isImageSourceMeta is exact', () => { const t = Fam.lib.system.transcriptAllow; return (t.isImageSourceMeta({ type: 'user', text: '[Image: source: /a/b.png]' }) && !t.isImageSourceMeta({ type: 'user', text: 'see [Image: source: /a/b.png]' }) && !t.isImageSourceMeta({ type: 'assistant', text: '[Image: source: /a/b.png]' }) && !t.isImageSourceMeta({ type: 'user' })) || 'wrong'; }]]),
  C('PB-08', A, 'H-04, US-190: Attach photo puts [Image #N] in the box with a thumbnail chip, the chip x removes the token; on send the text ends with one @path line per picture, renumbered from 1, the bubble shows the tile and no @path line (TP)', ['US-190'], ['SC-15', 'SC-72'], 'N', [
    chat('Update README badges'),
    ['tap', 'Add to message'], ['tap', 'Attach photo'], ['tap', 'IMG_0042.jpg'], ['adv', 4200],
    ['assert', 'the box holds the token and one chip with a 32 dp thumbnail', (Fam, a, X) => { const f = X.find('field:Message'); const c = document.querySelectorAll('.chat02-imgchip'); const k = Fam.device.scale(); return (f.value.indexOf('[Image #1]') === 0 && c.length === 1 && Math.abs(c[0].querySelector('img').getBoundingClientRect().width / k - 32) < 0.6) || f.value + ' ' + c.length; }],
    ['tap', 'Remove [Image #1]'],
    ['assert', 'the token and the chip are gone', (Fam, a, X) => (X.find('field:Message').value.indexOf('[Image') < 0 && document.querySelectorAll('.chat02-imgchip').length === 0) || X.find('field:Message').value],
    ['tap', 'Add to message'], ['tap', 'Attach photo'], ['tap', 'IMG_0042.jpg'], ['adv', 4200],
    ['assert', 'inside one draft a number is never reused: the next image is number 2', (Fam, a, X) => X.find('field:Message').value.indexOf('[Image #2]') === 0 || X.find('field:Message').value],
    ['type', 'field:Message', '[Image #2] what is wrong here?'], ['tap', 'Send'], ['adv', 900],
    ['assert', 'the stored record: tokens renumbered from 1 and one trailing @path line; the bubble shows one tile and no @path line; the chip row is empty', () => { const e = Fam.store.get('transcripts.s05').filter((x) => x.type === 'user').pop(); const t = Array.from(document.querySelectorAll('.fam-tx-imgtile')).pop(); return (e.text === '[Image #1] what is wrong here?\n@/home/dev/.cache/familiar/uploads/IMG_0042.jpg' && !!t && t.innerText.trim() === 'IMG_0042.jpg' && !/familiar\/uploads/.test(document.body.innerText) && document.querySelectorAll('.chat02-imgchip').length === 0) || JSON.stringify(e.text); }]]),
  C('PB-09', A, 'H-04, US-190 negative: deleting the token by hand drops its chip; compose renumbers by first appearance, quotes a path with a space and leaves an unattached token alone; there is no cap on the number or the size of images (TN, DEC-150)', ['US-190'], ['SC-15', 'SC-72'], 'N', [
    chat('Fix flaky login test'),
    ['do', 'attach twelve images, the largest 24 MiB', (Fam) => { const I = Fam.lib.system.images; let text = ''; for (let i = 0; i < 12; i += 1) { text += I.attach('s01', { name: 'p' + i + '.png', path: '/up/p' + i + '.png', bytes: i === 11 ? 24 * 1048576 : 1024, width: 100, height: 100 }).token + ' '; } Fam.store.set('ui.drafts.s01', text); }], ['adv', 100],
    ['assert', 'all twelve are pending', () => Fam.lib.system.images.pending('s01', Fam.store.get('ui.drafts.s01')).length === 12 || 'fewer'],
    ['do', 'a token is deleted by hand', (Fam) => { Fam.store.set('ui.drafts.s01', Fam.store.get('ui.drafts.s01').replace('[Image #3] ', '')); }],
    ['assert', 'eleven remain and #3 is not among them', () => { const p = Fam.lib.system.images.pending('s01', Fam.store.get('ui.drafts.s01')); return (p.length === 11 && !p.some((i) => i.n === 3)) || p.length; }],
    ['assert', 'compose: renumbered by first appearance, one line per picture (space quoted), a token with no image stays, the draft list is emptied', () => {
      const I = Fam.lib.system.images; Fam.store.set('ui.images.pbc', []);
      I.attach('pbc', { name: 'a b.png', path: '/up/a b.png' }); I.attach('pbc', { name: 'c.png', path: '/up/c.png' });
      const out = I.compose('pbc', 'see [Image #2] then [Image #1] and [Image #7]\n@src/x.ts');
      return (out === 'see [Image #1] then [Image #2] and [Image #7]\n@src/x.ts\n@/up/c.png\n@"/up/a b.png"' && Fam.store.get('ui.images.pbc').length === 0 && I.compose('pbc', 'no pictures') === 'no pictures') || JSON.stringify(out);
    }]]),

  // ---------------------------------------------------------------- H-05 follow /clear and /cd
  C('PB-10', A, 'H-05, US-191: when the computer runs /clear the open screen stays, shows one muted row "Moved to the new session", gets a new CLI session id, and the draft in the box is kept (TP)', ['US-191'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), INSTALL, ['type', 'field:Message', 'a draft I am typing'],
    ['do', 'remember the ids', (Fam) => { window.__pbm = { hash: location.hash, id: Fam.store.get('sessions').find((s) => s.id === 's01').sessionId }; }],
    ['script', 'IS-19'],
    ['see', 'Moved to the new session'],
    ['assert', 'same route, a new session id with the old one kept, one row, draft kept', (Fam, a, X) => { const s = Fam.store.get('sessions').find((x) => x.id === 's01'); return (location.hash === window.__pbm.hash && s.sessionId !== window.__pbm.id && s.previousSessionId === window.__pbm.id && window.__pb.texts().filter((t) => t === 'Moved to the new session').length === 1 && X.find('field:Message').value === 'a draft I am typing') || JSON.stringify([location.hash === window.__pbm.hash, s.sessionId, s.previousSessionId]); }]]),
  C('PB-11', A, 'H-05, US-191 negative: with the computer offline nothing moves and no row appears; when the connection is back the change is applied once (TN, TP)', ['US-191'], ['SC-15'], 'N', [
    chat('Fix flaky login test'), INSTALL,
    ['do', 'the computer cannot be reached', (Fam) => { Fam.store.set('ui.forceState', 'offline'); }], ['adv', 300],
    ['script', 'IS-19'], ['script', 'IS-19'], ['notsee', 'Moved to the new session'],
    ['assert', 'one change is waiting (the second replaced the first)', () => Fam.lib.sessions.follow.pendingCount() === 1 || Fam.lib.sessions.follow.pendingCount()],
    ['do', 'back online', (Fam) => { Fam.store.set('ui.forceState', 'auto'); }], ['adv', 600],
    ['assert', 'applied exactly once', () => window.__pb.texts().filter((t) => t === 'Moved to the new session').length === 1 || window.__pb.texts().join('|')]]),
  C('PB-12', A, 'H-05, US-191: when the computer runs /cd the open screen shows one muted row "Now in atlas-api", the subtitle and Details follow, and the sidebar row changes group (TP)', ['US-191'], ['SC-15', 'SC-09'], 'N', [
    chat('Fix flaky login test'), ['script', 'IS-20'], ['see', 'Now in atlas-api'],
    MORE, ['tap', 'Details'], ['see', '/home/dev/work/atlas-api'], ['press', 'Escape'],
    ['assert', 'the session record follows and nothing else about it changed (id, title, still working)', (Fam) => { const s = Fam.store.get('sessions').find((x) => x.id === 's01'); return (s.cwd === '/home/dev/work/atlas-api' && s.projectId === 'p-atlas-api' && s.title === 'Fix flaky login test' && s.state === 'working') || JSON.stringify([s.cwd, s.projectId]); }]]),
  C('PB-13', A, 'H-05, US-191 negative: a folder no project has is added as a project; a second /cd to the same folder adds a second row only because the folder was asked for again (TN: no crash, no "undefined")', ['US-191'], ['SC-15'], 'N', [
    chat('Fix flaky login test'),
    ['do', 'cd to a new folder, then to one with a trailing slash', (Fam) => { Fam.lib.sessions.follow.cd('s01', '/home/dev/scratch/new-idea'); Fam.lib.sessions.follow.cd('s01', '/home/dev/work/atlas-web/'); }], ['adv', 200],
    ['see', 'Now in new-idea'], ['see', 'Now in atlas-web'], ['notsee', 'undefined'], ['notsee', 'null'],
    ['assert', 'a project exists for the new folder', (Fam) => Fam.store.get('projects').some((p) => p.path === '/home/dev/scratch/new-idea' && p.branch === null) || 'no project']]),

  // ---------------------------------------------------------------- H-07 setup gates
  C('PB-14', A, 'H-07, US-192: a workspace-trust gate is a needs-terminal card named for the step with Open Terminal and Details only; Details lists step, folder and that nothing is sent (TP)', ['US-192'], ['SC-15', 'SC-28'], 'N', [
    chat('Tide UI prototype'), ['script', 'IS-18'],
    ['see', 'Workspace trust is waiting on the computer'], ['see', 'The computer asks whether you trust /Users/dev/sketches/tide-ui.'],
    ['assert', 'the card has exactly two buttons, Open Terminal and Details, and no button that answers or sends anything', () => { const c = Array.from(document.querySelectorAll('[data-card-id]')).pop(); const b = Array.from(c.querySelectorAll('.fam-card__buttons button')).map((x) => x.innerText.trim()); return (b.join('|') === 'Open Terminal|Details' && !/allow|deny|yes|trust|answer|send|enter|accept/i.test(b.join(' '))) || b.join('|'); }],
    ['tap', 'Details'], ['see', 'Workspace trust'], ['see', 'Nothing is sent from this phone for this step.'], ['see', '/Users/dev/sketches/tide-ui'],
    ['press', 'Escape'], ['tap', 'Open Terminal'],
    ['assert', 'the terminal view opened for that session and no key was typed into it', (Fam, a, X) => (!!document.querySelector('[data-screen="SC-16"]') && !Fam.store.get('ui.typed.s20')) || 'no terminal']]),
  C('PB-15', A, 'H-07, US-192: first run, custom API key and sign-in each get their own title and sentence; the API-key and sign-in copy never shows or asks for a secret (TP)', ['US-192'], ['SC-15', 'SC-28'], 'N', [
    chat('Tide UI prototype'), ['script', 'IS-18f'], ['see', 'First-run setup is waiting on the computer'],
    ['script', 'IS-18k'], ['see', 'The API key question is waiting on the computer'], ['see', 'Familiar never reads or shows the key.'],
    ['script', 'IS-18l'], ['see', 'Sign-in is waiting on the computer'], ['see', 'Familiar never handles sign-in.'],
    ['assert', 'three gate cards, each with Open Terminal and Details, and no text field in any of them', () => { const c = Array.from(document.querySelectorAll('[data-card-id]')).filter((x) => /waiting on the computer/.test(x.innerText)); return (c.length === 3 && c.every((x) => x.querySelectorAll('.fam-card__buttons button').length === 2 && !x.querySelector('input, textarea'))) || c.length; }]]),
  C('PB-16', A, 'H-07, US-192: an interactive TUI page is a read-only copy: plain text in a scrollable box, Open Terminal and Details, no Close and no key (TP); an ordinary needs-terminal card keeps its single sentence and no Details (TN)', ['US-192'], ['SC-15', 'SC-28'], 'N', [
    chat('Tide UI prototype'), ['script', 'IS-18p'], ['see', 'The Config page is open on the computer'],
    ['assert', 'the mirror is a pre with the lines, focusable, labelled read-only; the card has no Close', () => { const p = document.querySelector('.fam-card__mirror'); const c = p.closest('[data-card-id]'); return (!!p && p.tabIndex === 0 && /Auto-compact/.test(p.textContent) && p.getAttribute('aria-label') === 'Read-only copy of the page' && !Array.from(c.querySelectorAll('button')).some((b) => /close/i.test(b.innerText + b.getAttribute('aria-label')))) || 'mirror wrong'; }],
    ['assert', 'a page line with markup stays inert text', () => { const g = Fam.lib.sessions.gates; const m = g.mirror({ gate: 'tui', mirror: ['<img src=x onerror=alert(1)>', 'a‮b'] }); return (m.length === 2 && m[0].indexOf('<img') === 0 && m[1].indexOf('‮') < 0) || JSON.stringify(m); }],
    chat('Seed staging data'), ['notsee', 'Details'],
    ['assert', 'the ordinary card is unchanged', () => /This question can only be answered in the Terminal\./.test(document.body.innerText) || 'sentence changed']]),

  // ---------------------------------------------------------------- H-14 and H-16
  C('PB-17', A, 'H-14, US-193: Details shows "Branch" for a repository project and the subtitle adds it from 600 dp (TP); a project that is not a repository, or whose branch is unknown, shows none (TN)', ['US-193'], ['SC-15'], 'N', [
    chat('Add rate limiter'), MORE, ['tap', 'Details'], ['see', 'Branch'], ['see', 'feat/rate-limit'], ['press', 'Escape'],
    ['assert', 'the subtitle carries the branch exactly when the window is 600 dp or wider', (Fam, a, X) => { const t = document.querySelector('[data-screen="SC-15"] .fam-appbar__subtitle, [data-screen="SC-15"] [class*="subtitle"]'); const w = Fam.layout.get().width; return (!!t && (/feat\/rate-limit/.test(t.innerText) === (w >= 600))) || (t ? t.innerText : 'no subtitle'); }],
    ['do', 'the project is not a repository', (Fam) => { Fam.store.patchById('projects', 'p-atlas-api', { git: false, branch: null }); }],
    MORE, ['tap', 'Details'], ['notsee', 'Branch'], ['notsee', 'null'], ['notsee', 'undefined']]),
  C('PB-18', A, 'H-16, US-031.2: a path with a space is inserted as @"path", a path with a double quote as the plain absolute path; the bubble draws @"a b" as one path (TP, TN)', ['US-031'], ['SC-15'], 'N', [
    chat('Fix flaky login test'),
    ['assert', 'mentionToken cases', () => { const m = Fam.lib.chat.composer.mentionToken; const ok = [m('src/a.ts', '/w') === '@src/a.ts', m('my docs/a b.txt', '/w') === '@"my docs/a b.txt"', m('d/a"b.txt', '/w') === '@/w/d/a"b.txt', m('/abs/a"b', '/w') === '@/abs/a"b', m('d/a"b', '/w/') === '@/w/d/a"b', m('a"b', '') === '@a"b', m('tab\there', '/w') === '@"tab\there"']; return ok.every(Boolean) || ok.join(); }],
    ['do', 'a message with a quoted mention arrives', (Fam) => { Fam.lib.chat.turns.append('s01', { id: 'pb-q', type: 'user', text: 'Look at @"my docs/a b.txt" and @src/login.test.ts', send: 'sent' }); }], ['adv', 300],
    ['assert', 'two path buttons, the first with the whole name', () => { const b = Array.from(document.querySelectorAll('[data-key="pb-q"] .fam-tx-path')); return (b.length === 2 && /my docs\/a b\.txt/.test(b[0].getAttribute('aria-label')) && /src\/login\.test\.ts/.test(b[1].getAttribute('aria-label'))) || b.map((x) => x.getAttribute('aria-label')).join('|'); }]]),
];

