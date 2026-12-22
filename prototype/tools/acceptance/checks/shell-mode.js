'use strict';
// Owner requirement 2026-12-22 (via familiar-vscode): the "!" shell mode of the composer (SPEC SC-15 "Shell mode", US-174, DEC-149; lib system-16).
// Each check has a positive and a negative run. Step functions are serialised into the page: no closure over this file; data goes in the step's 4th element.
const { C, V, F } = require('../c.js');
const A = 'chat';
const US = ['US-174'];
const CORE = ['phone', 'fold-book', 'tablet-landscape'];
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const README = 'Update README badges';
const BUSY = 'Fix flaky login test';
const WAITING = 'Add rate limiter';
const HW = ['do', 'a hardware keyboard is attached', (Fam) => { Fam.store.set('ui.hardwareKeyboard', true); }];
// The box and the field are read from the DOM, as a user sees them.
const BOX = ['do', 'install the composer readers', () => {
  window.__sh = {
    on: () => document.querySelector('.chat02').dataset.shell === 'true',
    field: () => document.querySelector('textarea.chat02-field'),
    hint: () => (document.querySelector('.chat02-hint:not([hidden])') || { innerText: '' }).innerText.trim(),
    note: () => (document.querySelector('.chat02-shellnote:not([hidden])') || { innerText: '' }).innerText.trim(),
    // The browser's input event of a paste (the prototype never reads the clipboard): set the value, then fire the event.
    paste(text) { const f = window.__sh.field(); f.focus(); f.value = f.value + text; f.dispatchEvent(new InputEvent('input', { inputType: 'insertFromPaste', bubbles: true })); },
    // The recorded shape: user records whose whole content is <bash-input>cmd</bash-input> (inputs) or the two output elements (outputs).
    inputs: (sid) => Fam.store.get('transcripts.' + sid).filter((e) => e.type === 'user' && /^<bash-input>[\s\S]*<\/bash-input>$/.test(e.text)),
    outputs: (sid) => Fam.store.get('transcripts.' + sid).filter((e) => e.type === 'user' && /^<bash-stdout>[\s\S]*<\/bash-stdout><bash-stderr>[\s\S]*<\/bash-stderr>$/.test(e.text)),
  };
}];
const TYPE = (text) => ['type', 'field:Message', text, { append: true }];
const IS = (want, title) => ['assert', title || ('the composer ' + (want ? 'is' : 'is not') + ' in Shell state'), (Fam, a) => window.__sh.on() === a || ('shell=' + window.__sh.on() + ' value=' + JSON.stringify(window.__sh.field().value)), want];
const VALUE = (want, title) => ['assert', title || 'the field holds ' + JSON.stringify(want), (Fam, a) => window.__sh.field().value === a || JSON.stringify(window.__sh.field().value), want];
const SEND_OFF = ['assert', 'Send is off', () => { const b = document.querySelector('.chat02-btn--send'); return b.disabled || b.hidden || 'Send is on'; }];

module.exports = [
  C('SH-1', A, 'Owner requirement 2026-12-22 (via familiar-vscode): a "!" typed in an empty composer enters Shell (the "!" is consumed, a $ Shell chip and "on <computer>" show, placeholder "Command to run…"); a "!" in a non-empty box or inside text is a normal character', US, ['SC-15'], CORE, [
    chat(README), BOX, F('Message'), IS(false), TYPE('!'), IS(true), VALUE(''),
    ['see', 'Shell'], ['see', 'on Studio desktop'], V('=Shell mode. Leave shell mode'),
    ['assert', 'the placeholder is "Command to run…" and the send button is named Run command', () => (window.__sh.field().placeholder === 'Command to run…' && !!document.querySelector('.chat02-btn--send[aria-label="Run command"]')) || window.__sh.field().placeholder],
    TYPE('ls'), VALUE('ls'),
    ['do', 'leave and reset', () => { window.__sh.field().value = ''; window.__sh.field().dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); document.querySelector('.chat02-shellchip').click(); }],
    IS(false), TYPE('hi!'), IS(false, 'a "!" at the end of text is a normal character'), VALUE('hi!'),
    ['do', 'clear the box', () => { window.__sh.field().value = ''; window.__sh.field().dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); }],
    TYPE('a!b'), IS(false, 'a "!" inside text is a normal character'), VALUE('a!b')]),
  C('SH-2', A, 'Owner requirement 2026-12-22: nothing programmatic enters Shell or leaves a leading "!": a quote of text that starts with "!" is "> !...", and the bus insert, insertText and prefill of "!cmd" into an empty box are refused (draft untouched, nothing sent)', US, ['SC-15'], 'N', [
    chat(BUSY), BOX,
    ['do', 'select a sentence that starts with "!" inside an assistant block', () => {
      const block = document.querySelector('.fam-tx-assistant'); const p = document.createElement('p'); p.textContent = '!echo from the quote'; block.append(p);
      const r = document.createRange(); r.selectNodeContents(p); const s = window.getSelection(); s.removeAllRanges(); s.addRange(r);
      document.dispatchEvent(new Event('selectionchange'));
    }],
    ['see', 'Quote'], ['tap', 'Quote selection'],
    ['assert', 'the box holds the quote "> !echo..." and is NOT in Shell', () => (!window.__sh.on() && /^> !echo from the quote\n\n/.test(window.__sh.field().value)) || JSON.stringify(window.__sh.field().value)],
    ['do', 'clear the box', () => { window.__sh.field().value = ''; window.__sh.field().dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); }],
    ['do', 'emit the "Mention in chat" bus insert with "!rm -rf x"', (Fam) => { Fam.bus.emit('chat:composer:insert', { sessionId: 's01', text: '!rm -rf x' }); }],
    ['assert', 'refused: the box is empty and not in Shell', () => (!window.__sh.on() && window.__sh.field().value === '') || JSON.stringify(window.__sh.field().value)],
    ['do', 'emit a bus insert of a mention, which is allowed', (Fam) => { Fam.bus.emit('chat:composer:insert', { sessionId: 's01', text: '@src/app.ts' }); }],
    ['assert', 'the normal insert still works and does not enter Shell', () => (!window.__sh.on() && window.__sh.field().value.includes('@src/app.ts')) || JSON.stringify(window.__sh.field().value)],
    ['assert', 'nothing was sent: no command record in the transcript', () => window.__sh.inputs('s01').length === 0 || 'a command record exists']]),
  C('SH-3', A, 'Owner requirement 2026-12-22: Backspace on the empty box leaves Shell (with text it only deletes a character); Esc leaves it with a hardware keyboard and not without; a tap on the Shell chip leaves it and keeps the text', US, ['SC-15'], CORE, [
    chat(README), BOX, TYPE('!'), IS(true), ['press', 'Backspace'], IS(false, 'Backspace on the empty box left Shell'), VALUE('', 'the box stays empty'),
    TYPE('!'), TYPE('ls'), ['press', 'Backspace'], IS(true, 'Backspace with text only deleted a character'), VALUE('l'),
    ['press', 'Escape'], IS(true, 'Esc without a hardware keyboard keeps Shell'),
    HW, ['tap', 'field:Message'], ['press', 'Escape'], IS(false, 'Esc with a hardware keyboard left Shell'), VALUE('l', 'the typed text stays as the draft'),
    ['do', 'clear the box', () => { window.__sh.field().value = ''; window.__sh.field().dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); }],
    TYPE('!'), TYPE('pwd'), IS(true), ['tap', '=Shell mode. Leave shell mode'], IS(false, 'the chip left Shell'), VALUE('pwd', 'the chip keeps the text')]),
  C('SH-4', A, 'Owner requirement 2026-12-22: pasted text that starts with "!" enters Shell in an empty box only; a multi-line paste shows the warning that it runs as a shell command on <computer>; a single line shows none; control and bidi characters are dropped (same sanitiser)', US, ['SC-15'], 'N', [
    chat(README), BOX,
    ['do', 'paste "!echo a" and "echo b" as one two-line text', () => { window.__sh.paste('!echo a\necho b'); }],
    IS(true), VALUE('echo a\necho b'),
    ['assert', 'the warning names the lines and the computer (warning tone)', () => { const h = document.querySelector('.chat02-hint:not([hidden])'); return (!!h && h.dataset.tone === 'warning' && h.innerText.trim() === 'These 2 lines run as a shell command on Studio desktop. Check them before you send.') || window.__sh.hint(); }],
    ['do', 'leave and clear', () => { document.querySelector('.chat02-shellchip').click(); window.__sh.field().value = ''; window.__sh.field().dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); }],
    ['do', 'paste one line "!ls"', () => { window.__sh.paste('!ls'); }], IS(true, 'a one-line paste enters Shell'), VALUE('ls'),
    ['assert', 'no warning for one line', () => window.__sh.hint() === '' || window.__sh.hint()],
    ['do', 'leave and clear', () => { document.querySelector('.chat02-shellchip').click(); window.__sh.field().value = ''; window.__sh.field().dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); }],
    ['do', 'paste text with a bidi override and a null after "!"', () => { window.__sh.paste('!echo a\u202Eb\u0000c'); }], VALUE('echo abc', 'control and bidi characters are dropped'),
    ['do', 'leave and clear', () => { document.querySelector('.chat02-shellchip').click(); window.__sh.field().value = ''; window.__sh.field().dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); }],
    TYPE('hello'), ['do', 'paste "!ls" into the non-empty box', () => { window.__sh.paste('!ls'); }], IS(false, 'a paste into a non-empty box never enters Shell'), VALUE('hello!ls')]),
  C('SH-5', A, 'Owner requirement 2026-12-22: sending runs the command through the same send path (sanitised, Run command, Enter): the transcript gets the recorded pair (<bash-input> then <bash-stdout><bash-stderr>), the model replies to the output, Shell ends and the draft clears; an empty command and 100 KiB + 1 are refused', US, ['SC-15'], 'N', [
    chat(README), BOX, HW, TYPE('!'), SEND_OFF, TYPE('echo hi there'), ['assert', 'Send is on and named Run command', () => { const b = document.querySelector('.chat02-btn--send'); return (!b.disabled && b.getAttribute('aria-label') === 'Run command') || b.getAttribute('aria-label'); }],
    ['press', 'Enter'], ['adv', 1000], ['see', 'echo hi there'],
    IS(false, 'Shell ended after the command'), VALUE(''),
    ['assert', 'the records are exactly the recorded shape: the input record, then the output record with both tags (stderr empty), no exit status', () => {
      const i = window.__sh.inputs('s05').find((x) => x.text === '<bash-input>echo hi there</bash-input>'); const o = window.__sh.outputs('s05').slice(-1)[0];
      return (!!i && i.origin === 'phone' && !!o && o.text === '<bash-stdout>hi there</bash-stdout><bash-stderr></bash-stderr>' && !('exitCode' in o) && !('exitCode' in i)) || JSON.stringify([i, o]);
    }],
    ['adv', 3000], ['see', 'This is a simulated reply.'],
    TYPE('!'), TYPE('nosuchcmd'), ['press', 'Enter'], ['adv', 1000], ['see', 'bash: nosuchcmd: command not found'], ['notsee', 'Exit 127'],
    ['assert', 'the failed command has its text in the stderr part and no status word', () => { const o = window.__sh.outputs('s05').slice(-1)[0]; return (o.text === '<bash-stdout></bash-stdout><bash-stderr>bash: nosuchcmd: command not found</bash-stderr>' && !/\bExit\b/.test(document.querySelector('.fam-tx-list').innerText)) || o.text; }],
    ['do', 'wait for the reply', (Fam) => { Fam.clock.advance(3000); }],
    TYPE('!'), ['do', 'type one byte above the old cap', () => { const f = window.__sh.field(); f.value = 'x'.repeat(102401); f.dispatchEvent(new InputEvent('input', { inputType: 'insertText', data: 'x', bubbles: true })); }],
    ['assert', 'DEC-150: no limit: one byte above the old 102,400 cap, Send stays on and no limit message shows', () => { const b = document.querySelector('.chat02-btn--send'); return (!b.disabled && !/Message too long/.test(window.__sh.hint() || '')) || window.__sh.hint(); }],
    ['do', 'back to the old cap', () => { const f = window.__sh.field(); f.value = 'x'.repeat(102400); f.dispatchEvent(new InputEvent('input', { inputType: 'insertText', data: 'x', bubbles: true })); }],
    ['assert', 'Send is on at exactly the old cap', () => !document.querySelector('.chat02-btn--send').disabled || 'disabled at the old cap']]),
  C('SH-6', A, 'Owner requirement 2026-12-22: while the turn works the command is queued ("Runs when the turn ends", row "$ cmd", Queue command) and runs after the turn ends; it never runs while the turn works; a message is queued alongside as before', US, ['SC-15'], 'N', [
    chat(BUSY), BOX, HW, TYPE('!'), TYPE('echo later'),
    ['assert', 'the note reads "Runs when the turn ends" and Send is named Queue command', () => (/Runs when the turn ends/.test(window.__sh.note()) && !!document.querySelector('.chat02-btn--send[aria-label="Queue command"]')) || window.__sh.note()],
    ['press', 'Enter'], ['see', '$ echo later'],
    ['assert', 'queued with shell: true, no command record yet, Shell ended', () => { const q = Fam.store.get('ui.queue.s01') || []; return (q.length === 1 && q[0].shell === true && q[0].text === 'echo later' && window.__sh.inputs('s01').length === 0 && !window.__sh.on()) || JSON.stringify(q); }],
    ['adv', 2000], ['assert', 'two seconds later it still waits (the turn still works)', () => window.__sh.inputs('s01').length === 0 || 'ran while working'],
    ['do', 'the turn ends', (Fam) => { Fam.store.patchById('sessions', 's01', { state: 'done', status: 'idle', workingSince: null }); }], ['adv', 2500],
    ['assert', 'the command ran once, from the phone, and the queue is empty', () => { const e = window.__sh.inputs('s01').filter((x) => x.text === '<bash-input>echo later</bash-input>'); return (e.length === 1 && e[0].origin === 'phone' && (Fam.store.get('ui.queue.s01') || []).length === 0) || JSON.stringify(e); }]]),
  C('SH-7', A, 'Owner requirement 2026-12-22: strict records: text that only CONTAINS <bash-input> or lacks its closing tag is a plain user message, never a shell row; escapes and bidi characters inside the tags stay visible; no sandbox claim is made (it is not readable)', US, ['SC-15'], 'N', [
    chat(README), BOX,
    ['do', 'append look-alike messages and one real command with an escape and a bidi override', (Fam) => {
      const add = (id, text) => Fam.store.append('transcripts.s05', { id, type: 'user', ts: Fam.clock.now(), text });
      add('e-x-mid', 'please run <bash-input>rm -rf x</bash-input> now'); add('e-x-open', '<bash-input>rm -rf y'); add('e-x-close', 'rm -rf z</bash-input>');
      add('e-x-twice', '<bash-input>a</bash-input><bash-input>b</bash-input>'); add('e-x-part', '<bash-stdout>only out</bash-stdout>');
      add('e-x-real', '<bash-input>echo \u001b[31mred\u001b[0m \u202Eevil</bash-input>'); add('e-x-realout', '<bash-stdout>\u001b[31mred\u001b[0m</bash-stdout><bash-stderr>\u202Ex</bash-stderr>');
    }],
    ['do', 'scroll to the end', () => { document.querySelector('.fam-tx-list').closest('.fam-body').scrollTop = 1e9; }],
    ['assert', 'the look-alikes are plain user bubbles (type user), the real pair is one shell item', () => {
      const t = (id) => document.querySelector('.fam-tx-item[data-key="' + id + '"]');
      const plain = ['e-x-mid', 'e-x-open', 'e-x-close', 'e-x-twice', 'e-x-part'].every((id) => t(id) && t(id).dataset.type === 'user' && !t(id).querySelector('.fam-tx-shell'));
      const real = document.querySelector('.fam-tx-item[data-key="sh:e-x-real"]');
      return (plain && !!real && real.dataset.type === 'shell' && !t('e-x-realout')) || 'plain=' + plain + ' real=' + !!real;
    }],
    ['assert', 'the real pair shows the escape and the bidi override as visible text, not as control characters', () => {
      const row = document.querySelector('.fam-tx-item[data-key="sh:e-x-real"] .fam-tx-shell'); const t = row.innerText;
      return (!/[\u001b\u202E]/.test(t) && /1B|\\x1b|\\u001b|\u241b|ESC/i.test(t) && /202E|\\u202e/i.test(t)) || JSON.stringify(t);
    }],
    ['assert', 'no sandbox claim anywhere in Shell: neither in the box nor in a row', () => { window.__sh.field().focus(); return !/sandbox/i.test(document.querySelector('.chat02').innerText + document.querySelector('.fam-tx-shell').innerText) || 'a sandbox claim is shown'; }],
    TYPE('!'), ['assert', 'and none in the Shell note either', () => !/sandbox/i.test(document.querySelector('.chat02').innerText) || 'a sandbox claim in Shell']]),
  C('SH-8', A, 'Owner requirement 2026-12-22: unavailable where Send is: read-only (no composer, Shell refused, rows disabled with the reason), offline ("!" stays text, Send off, never queued), a card waiting (typed, not sent)', US, ['SC-15'], 'N', [
    chat('Explore caching'), BOX,
    ['assert', 'read-only: no message field, and the lib refuses with the read-only reason', (Fam) => { const a = Fam.lib.system.shellMode.availability('s08'); return (document.querySelector('.chat02-box').hidden === true && !!document.querySelector('.chat02-readonly:not([hidden])') && a.ok === false && a.kind === 'readonly' && /Read-only/.test(a.reason)) || JSON.stringify(a); }],
    chat(README), BOX, ['do', 'go offline', (Fam) => { Fam.store.set('ui.forceState', 'offline'); }], ['adv', 400],
    TYPE('!'), IS(false, 'offline: "!" does not enter Shell'), VALUE('!'),
    ['assert', 'the reason shows and Send is off', () => (/never queued offline/.test(window.__sh.hint()) && !!document.querySelector('.chat02-btn--send').disabled) || window.__sh.hint()],
    ['do', 'clear and open the + menu', () => { window.__sh.field().value = ''; window.__sh.field().dispatchEvent(new InputEvent('input', { inputType: 'deleteContentBackward', bubbles: true })); }],
    ['tap', '=Add to message'], ['assert', 'the + menu row Shell command is disabled with the reason', (Fam, a, X) => { const b = X.find('Shell command'); return (!!b && b.disabled && /never queued offline/.test(b.title)) || (b && b.title); }], ['press', 'Escape'],
    ['tap', '=Commands'], ['assert', 'the Command menu row Shell command is disabled too', (Fam, a, X) => { const b = X.find('Shell command'); return (!!b && b.disabled) || 'enabled'; }], ['press', 'Escape'],
    ['do', 'back online', (Fam) => { Fam.store.set('ui.forceState', 'auto'); }], ['adv', 400],
    chat(WAITING), BOX, TYPE('!'), IS(true, 'a card waiting: the command can be typed'), TYPE('ls'),
    ['assert', 'but Send is off with the card reason, and nothing is sent', () => (document.querySelector('.chat02-btn--send').disabled && /card is waiting/.test(window.__sh.hint()) && window.__sh.inputs('s02').length === 0) || window.__sh.hint()]]),
  C('SH-9', A, 'Owner requirement 2026-12-22: "Shell command" in the Command menu and in the + menu enters Shell without putting "!" in the box; the typed "/" of the menu is removed', US, ['SC-15', 'SC-22'], CORE, [
    chat(README), BOX, ['tap', '=Commands'], V('Shell command'), ['tap', 'Shell command'], IS(true), VALUE(''),
    ['do', 'leave', () => { document.querySelector('.chat02-shellchip').click(); }], IS(false),
    ['tap', '=Add to message'], V('Shell command'), ['tap', 'Shell command'], IS(true, 'the + menu row enters Shell'), VALUE(''),
    ['do', 'leave', () => { document.querySelector('.chat02-shellchip').click(); }],
    TYPE('/'), V('Shell command'), ['tap', 'Shell command'], IS(true, 'a typed "/" then the row enters Shell'), VALUE('', 'the typed "/" is gone')]),
  C('SH-10', A, 'Owner requirement 2026-12-22: the transcript shows a user-initiated shell row, never a tool call: $ cmd, stdout and stderr as two parts each folded after 6 lines (stderr marked), no exit status, "from phone" / "from computer" only when known', US, ['SC-15'], CORE, [
    chat(README), BOX,
    ['assert', 'the seeded commands are shell items (one item per pair) with no tool-call parts', () => {
      const li = (id) => document.querySelector('.fam-tx-item[data-key="' + id + '"]');
      const ok = (e) => !!e && e.dataset.type === 'shell' && !!e.querySelector('.fam-tx-shell') && !e.hasAttribute('data-tl') && !e.querySelector('.fam-tx-tlist, .fam-tx-steps, .fam-tx-tool');
      return (ok(li('sh:e-sh-status-in')) && ok(li('sh:e-sh-failing-in')) && !li('e-sh-status-out') && !li('e-sh-failing-out')) || 'not one shell item per pair';
    }],
    ['do', 'scroll the failing row into view', () => { document.querySelector('.fam-tx-item[data-key="sh:e-sh-failing-in"]').scrollIntoView({ block: 'center' }); }],
    ['assert', 'stdout (2 lines) and stderr (10 lines): stderr folds after 6, is labelled and tinted; no origin label; no status word', () => {
      const row = document.querySelector('.fam-tx-item[data-key="sh:e-sh-failing-in"] .fam-tx-shell'); const part = (tone) => row.querySelector('.fam-tx-shell__part[data-tone="' + tone + '"]');
      const out = part('out'); const err = part('err'); if (!out || !err) return 'missing part';
      const n = (p) => p.querySelector('.fam-tx-out').innerText.split('\n').length;
      return (n(out) === 2 && n(err) === 6 && /stderr/.test(err.innerText) && /Show all/.test(err.innerText) && !/Show all/.test(out.innerText) && !/from (phone|computer)/.test(row.innerText) && !/\bExit\b/.test(row.innerText)
        && getComputedStyle(err.querySelector('.fam-tx-out')).color !== getComputedStyle(out.querySelector('.fam-tx-out')).color) || n(out) + '/' + n(err) + ' ' + row.innerText;
    }],
    ['do', 'press Show all in the stderr part', () => { document.querySelector('.fam-tx-item[data-key="sh:e-sh-failing-in"] .fam-tx-shell__part[data-tone="err"] button').click(); }],
    ['assert', 'all 10 stderr lines show, and the button is gone', () => { const p = document.querySelector('.fam-tx-item[data-key="sh:e-sh-failing-in"] .fam-tx-shell__part[data-tone="err"]'); return (p.querySelector('.fam-tx-out').innerText.split('\n').length === 10 && !/Show all/.test(p.innerText)) || p.innerText; }],
    ['assert', 'the first row: "from phone", no stderr part, nothing folded', () => { const row = document.querySelector('.fam-tx-item[data-key="sh:e-sh-status-in"] .fam-tx-shell'); return (/from phone/.test(row.innerText) && !row.querySelector('[data-tone="err"]') && !/Show all/.test(row.innerText)) || row.innerText; }],
    ['do', 'append: origin computer with empty output, and a command with no output yet', (Fam) => {
      const rec = (id, text, extra) => Fam.store.append('transcripts.s05', Object.assign({ id, type: 'user', ts: Fam.clock.now(), text }, extra));
      rec('e-sh-c-in', '<bash-input>true</bash-input>', { origin: 'computer' }); rec('e-sh-c-out', '<bash-stdout></bash-stdout><bash-stderr></bash-stderr>');
      rec('e-sh-r-in', '<bash-input>sleep 9</bash-input>', { origin: 'phone' });
    }],
    ['assert', 'computer origin shows "from computer" and "No output"; the command without output shows "Running"', () => { const t = (id) => document.querySelector('.fam-tx-item[data-key="' + id + '"]').innerText; return (/from computer/.test(t('sh:e-sh-c-in')) && /No output/.test(t('sh:e-sh-c-in')) && /Running/.test(t('sh:e-sh-r-in'))) || t('sh:e-sh-c-in') + t('sh:e-sh-r-in'); }],
    ['assert', 'a shell record is not a prompt: no bubble, no message menu, and the one-line summary names the command', (Fam) => {
      const row = document.querySelector('.fam-tx-item[data-key="sh:e-sh-status-in"]');
      const s = Fam.lib.chat.summarize({ type: 'user', text: '<bash-input>git status</bash-input>' });
      return (!row.querySelector('.fam-tx-bubble, [aria-label="Message actions"]') && s === 'Shell: git status') || s;
    }]]),
  C('SH-11', A, 'Owner requirement 2026-12-22: OD-7 code sizes apply to Shell: the field and the transcript row sit at x-height 0.85-0.90 and pitch <= 0.80 of the text beside them; the normal field fails the same bands (negative probe)', US, ['SC-15'], ['phone', 'fold-book', 'tablet-landscape', 'phone:fs2'], [
    chat(README), BOX,
    ['do', 'install the measuring helper', () => {
      const ctx = document.createElement('canvas').getContext('2d');
      const xPx = (cs) => { ctx.font = '200px ' + cs.fontFamily; return (ctx.measureText('x').actualBoundingBoxAscent / 200) * parseFloat(cs.fontSize); };
      const pitch = (cs) => (cs.lineHeight === 'normal' ? parseFloat(cs.fontSize) * 1.2 : parseFloat(cs.lineHeight));
      const of = (el) => { const cs = getComputedStyle(el); return { x: xPx(cs), pitch: pitch(cs) }; };
      window.__od = { of, ratio: (el, ref) => { const m = of(el); return { x: m.x / ref.x, pitch: m.pitch / ref.pitch }; }, ok: (r) => r.x >= 0.85 && r.x <= 0.9 && r.pitch <= 0.8 };
    }],
    ['do', 'remember the normal field as the reference (the text the composer sits beside)', () => { window.__ref = window.__od.of(window.__sh.field()); }],
    ['assert', 'negative probe: the normal field against itself fails the bands', () => !window.__od.ok(window.__od.ratio(window.__sh.field(), window.__ref)) || 'the probe accepts equal size'],
    TYPE('!'), TYPE('ls'),
    ['assert', 'the Shell field is inside both bands against the normal field', () => { const r = window.__od.ratio(window.__sh.field(), window.__ref); return window.__od.ok(r) || JSON.stringify(r); }],
    ['do', 'measure the transcript text as the row reference', () => { window.__trx = window.__od.of(document.querySelector('.fam-tx-assistant')); }],
    ['do', 'scroll a shell row into view', () => { document.querySelector('.fam-tx-item[data-key="sh:e-sh-failing-in"]').scrollIntoView({ block: 'center' }); }],
    ['assert', 'the row command and both output parts are inside both bands against the chat text', () => {
      const row = document.querySelector('.fam-tx-item[data-key="sh:e-sh-failing-in"] .fam-tx-shell'); const bad = [];
      [['command', row.querySelector('.fam-tx-shell__text')], ['stdout', row.querySelector('.fam-tx-out')], ['stderr', row.querySelector('[data-tone="err"] .fam-tx-out')]].forEach(([n, el]) => { const r = window.__od.ratio(el, window.__trx); if (!window.__od.ok(r)) bad.push(n + ' ' + JSON.stringify(r)); });
      return bad.length === 0 || bad.join('; ');
    }]]),
];
