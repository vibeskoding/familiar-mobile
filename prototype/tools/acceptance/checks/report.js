'use strict';
// Report a problem (SC-81): entry points, states, preview and redaction, the confirmation, the link and its limit,
// attachments, the setting. The redaction rules themselves are covered by tools/report-check.js in node.
const { C, V } = require('../c.js');
const A = 'system';
const store = (desc, fn, arg) => ['assert', desc, fn, arg];
const CHAT = ['go', '#/session/{Fix flaky login test}/chat'];
const FAILED_SEND = [CHAT, ['script', 'IS-26'], ['adv', 600], ['see', 'Not sent']];
// The checkbox is covered by its row label, so it is ticked on the input itself (as for the other check rows).
const CONFIRM = ['do', 'tick "I checked the preview and the images"', () => document.querySelector('[data-screen="SC-81"] .sc81-rest input[type="checkbox"]').click()];
const SWITCH = ['do', 'toggle Problem reports', () => Array.from(document.querySelectorAll('.fam-checkrow')).find((row) => row.textContent.startsWith('Problem reports')).click()];
// Two panes keep the preview open; one column opens it on a tap.
const PREVIEW = ['tap', '/^Preview/', { when: '!wide' }];
const note = (text) => ['type', 'field:What happened?', text];
const openDisabled = (want) => store('Open issue page is ' + (want ? 'disabled' : 'enabled'), (Fam, a) => {
  const button = Array.from(document.querySelectorAll('[data-screen="SC-81"] button')).find((b) => b.textContent.includes('Open issue page'));
  return (Boolean(button) && button.disabled === a) || 'disabled=' + (button && button.disabled);
}, want);
const preview = (desc, fn, arg) => ['assert', desc, fn, arg];
const stubClipboard = ['do', 'stub the clipboard', () => {
  window.__clip = null;
  Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: (text) => { window.__clip = text; return Promise.resolve(); } } });
}];
// A picture with a marker after its image data, handed to the file chooser as a picked file.
const pick = (kind) => ['do', 'pick a ' + kind + ' file', (Fam, a) => {
  const canvas = document.createElement('canvas');
  canvas.width = 400; canvas.height = 800;
  const context = canvas.getContext('2d');
  context.fillStyle = '#3377ff'; context.fillRect(0, 0, 400, 800);
  const bytes = a === 'picture' ? Uint8Array.from(atob(canvas.toDataURL('image/png').split(',')[1]), (c) => c.charCodeAt(0)) : new Uint8Array([1, 2, 3]);
  const data = new DataTransfer();
  data.items.add(new File([bytes, 'GPS-CANARY'], 'IMG_0001.png', { type: 'image/png' }));
  const chooser = document.querySelector('[data-screen="SC-81"] input[type="file"]');
  chooser.files = data.files;
  chooser.dispatchEvent(new Event('change'));
}, kind];

module.exports = [
  C('RP-1', A, 'Settings entry, nothing recorded: public notice, optional note, confirmation before the page opens', ['US-108', 'US-211'], ['SC-81', 'SC-39'], 'N', [
    ['go', '#/settings'], ['tap', 'Report a problem'],
    ['see', 'Issues are public. Anyone can read what you submit.'], ['see', 'Nothing is sent from the app.'], ['see', 'No problem recorded yet. You can still describe one.'],
    openDisabled(true), CONFIRM, openDisabled(false), ['tap', 'Open issue page'], ['see', 'Would open the browser'], ['see', 'On the issue page'], ['see', 'Text you add on the GitHub page is not hidden automatically.'],
    store('the link is the fixed repository page with the fixed layout', (Fam) => {
      const url = new URL(Fam.store.get('ui.SC-81').opened.url);
      return (url.origin + url.pathname === 'https://github.com/vibeskoding/familiar-mobile/issues/new' && url.searchParams.get('title') === '[Something else] Reported by the user → No failure was recorded'
        && url.searchParams.get('notes') === 'Not provided' && !url.href.includes('null')) || url.href;
    })]),
  C('RP-2', A, 'A failed send: Report on the row preselects it; values are hidden as chips and the rest stays', ['US-108', 'US-210', 'US-212'], ['SC-81', 'SC-15'], 'N', [
    ...FAILED_SEND, ['tap', 'Report a problem'], ['see', 'Send clicked while the session was working → The message was not delivered'],
    note('Send failed twice on Studio desktop, version 2.5.3 at 12:04:59. ssh dev@studio.home.arpa /home/dev/work/atlas-web token=abc123'),
    PREVIEW,
    preview('secrets, names, host and path are chips; version, time and words stay', () => {
      const body = document.querySelector('.sc81-body').textContent;
      const gone = ['studio.home.arpa', '/home/dev', 'abc123', 'Studio desktop'].filter((v) => body.includes(v));
      const kept = ['Send failed twice', 'version 2.5.3 at 12:04:59', 'code=send.failed', '1. Opened a session', '2. Clicked Send'].filter((v) => !body.includes(v));
      const chips = Array.from(document.querySelectorAll('.sc81-chip')).map((c) => c.textContent);
      return (!gone.length && !kept.length && chips.includes('[computer]') && chips.includes('[path]') && chips.includes('[redacted]')) || JSON.stringify({ gone, kept, chips });
    }),
    ['see', '/items hidden: /'],
    ['type', 'field:Text to hide', 'twice'], ['tap', '=Hide'],
    preview('a text the user names is hidden too', () => { const body = document.querySelector('.sc81-body').textContent; return (!body.includes('twice') && body.includes('[hidden]')) || body; }),
    ['tap', 'Show the last hidden text again'], preview('and comes back on request', () => document.querySelector('.sc81-body').textContent.includes('twice') || 'still hidden')]),
  C('RP-3', A, 'Any change takes the confirmation back', ['US-212'], ['SC-81'], 'P', [
    ...FAILED_SEND, ['tap', 'Report a problem'], CONFIRM, openDisabled(false), note('it stalled'), openDisabled(true), CONFIRM, openDisabled(false),
    ['do', 'choose None of these (radio covered by its row label)', () => Array.from(document.querySelectorAll('[data-screen="SC-81"] .fam-checkrow')).find((row) => row.textContent.startsWith('None of these')).click()], openDisabled(true), ['see', 'Feature'], CONFIRM, openDisabled(false),
    PREVIEW, ['type', 'field:Text to hide', 'stalled'], ['tap', '=Hide'], openDisabled(true)]),
  C('RP-4', A, 'A long note is never cut: the whole report goes to the clipboard and the link asks to paste it', ['US-108'], ['SC-81'], 'P', [
    stubClipboard, ['go', '#/settings'], ['tap', 'Report a problem'], note('漢字 and words that go on. '.repeat(600) + 'THE-LAST-WORDS'), CONFIRM, ['tap', 'Open issue page'],
    ['see', 'The report is too long for a link.'],
    store('clipboard holds the whole report; the link holds only the summary and the paste request', (Fam) => {
      const link = Fam.store.get('ui.SC-81').opened;
      const params = new URL(link.url).searchParams;
      return (link.url.length <= 6000 && window.__clip.includes('THE-LAST-WORDS') && window.__clip === link.clipboard && params.get('notes') === null
        && params.get('cause').includes('replace this line by pasting it here')) || JSON.stringify({ n: link.url.length, clip: String(window.__clip).length });
    })]),
  C('RP-5', A, 'Problem reports off: record deleted, nothing recorded, no entry anywhere; on starts empty', ['US-211'], ['SC-39', 'SC-22', 'SC-65', 'SC-15'], 'P', [
    ...FAILED_SEND, V('Report a problem'), store('one problem recorded', (Fam) => Fam.lib.system.problemReport.problems().length === 1 || 'none'),
    ['go', '#/settings/privacy'], SWITCH,
    store('the record is deleted and stays deleted', (Fam) => (Fam.store.get('problemReports.ring') === undefined && Fam.lib.system.problemReport.record('send.failed') === false) || 'kept'),
    ['notsee', 'Report a problem'],
    CHAT, ['see', 'Not sent'], ['notsee', '=Report'], ['tap', '=Commands'], ['notsee', 'Report a problem'], ['press', 'Escape'],
    ['go', '#/settings'], ['notsee', 'Report a problem'], ['tap', 'About'], ['tap', 'tab:Diagnostics'], ['see', 'Export'], ['notsee', 'Report a problem'],
    ['go', '#/settings/privacy'], SWITCH, store('on again with an empty record', (Fam) => Fam.lib.system.problemReport.problems().length === 0 || 'not empty'),
    ['go', '#/settings'], ['see', 'Report a problem']]),
  C('RP-6', A, 'A screenshot goes through the blackout editor, is re-encoded and is listed as not hidden automatically', ['US-213'], ['SC-81'], 'P', [
    ['go', '#/settings'], ['tap', 'Report a problem'], ['see', 'Screenshots are not hidden automatically. Black out anything private.'],
    pick('picture'), ['see', 'Black out'], ['tap', '=Cancel'], ['notsee', 'screenshot-1.png'],
    pick('picture'), ['press', 'Enter'], ['press', 'Shift+ArrowRight'], ['tap', 'Done'], ['see', 'screenshot-1.png'], ['see', 'Check before attaching'],
    ['do', 'read the attached picture', () => {
      const file = window.Fam.store.get('ui.SC-81').files[0];
      window.__shot = null;
      file.blob.arrayBuffer().then((buffer) => createImageBitmap(file.blob).then((bitmap) => {
        const canvas = document.createElement('canvas');
        canvas.width = bitmap.width; canvas.height = bitmap.height;
        const context = canvas.getContext('2d', { willReadFrequently: true });
        context.drawImage(bitmap, 0, 0);
        window.__shot = {
          type: file.blob.type, marker: new TextDecoder('latin1').decode(buffer).includes('GPS-CANARY'),
          boxed: Array.from(context.getImageData(200, 400, 1, 1).data).join(), outside: Array.from(context.getImageData(5, 5, 1, 1).data).join(),
        };
      }));
    }],
    store('PNG without the metadata marker, the box burned into the pixels', () => (Boolean(window.__shot) && window.__shot.type === 'image/png' && !window.__shot.marker
      && window.__shot.boxed === '0,0,0,255' && window.__shot.outside === '51,119,255,255') || JSON.stringify(window.__shot)),
    CONFIRM, openDisabled(false), ['tap', 'Remove screenshot-1.png'], ['notsee', 'screenshot-1.png'], openDisabled(true),
    pick('broken'), ['see', 'That file is not a picture Familiar can read.']]),
  C('RP-7', A, 'Offline saves the report; no browser offers the link', ['US-108'], ['SC-81', 'SC-79'], 'P', [
    stubClipboard, ['do', 'go offline', (Fam) => Fam.store.set('ui.forceState', 'offline')], ['go', '#/settings'], ['tap', 'Report a problem'],
    ['see', 'You are offline. Save the report and open the issue page when you are back online.'], ['tap', 'Save report'], ['see', 'Save to phone'], store('the picker names the report file', () => Array.from(document.querySelectorAll('input')).some((i) => i.value === 'familiar-report.md') || 'no file name'), ['press', 'Escape'],
    ['do', 'the browser is missing', (Fam) => Fam.store.set('ui.forceState', 'error')], CONFIRM, ['tap', 'Open issue page'], ['see', 'No browser found. Copy the link instead.'], ['tap', 'Copy link'],
    store('the copied link is the issue page', () => String(window.__clip).startsWith('https://github.com/vibeskoding/familiar-mobile/issues/new?') || String(window.__clip).slice(0, 60))]),
  C('RP-8', A, 'Start, transcript and card failures and a lost connection are recorded and offer Report', ['US-210'], ['SC-14', 'SC-15', 'SC-81'], 'P', [
    ['do', 'force the error state', (Fam) => Fam.store.set('ui.forceState', 'error')], ['go', '#/project/p-atlas-web/new'], ['see', 'Could not start'], ['tap', 'Report a problem'],
    ['see', 'A new chat was started → The session did not start'], ['press', 'Escape'],
    CHAT, ['see', 'Could not read this session'], ['tap', 'Report a problem'], ['see', 'The transcript was read → It could not be shown'], ['press', 'Escape'],
    ['do', 'back to normal', (Fam) => Fam.store.set('ui.forceState', 'auto')],
    ['do', 'lose the connection to the studio computer', (Fam) => Fam.lib.system.setConnection('c-studio', { status: 'reconnecting', attempt: 1 })],
    store('the log holds codes only, newest first', (Fam) => {
      const codes = Fam.lib.system.problemReport.problems().map((p) => p.code).join();
      return codes === 'connect.lost,transcript.failed,start.failed' || codes;
    })]),
  C('RP-9', A, 'A prompt never reaches the record or the report; a pasted chat line is hidden', ['US-210', 'US-212'], ['SC-81', 'SC-15'], 'P', [
    CHAT, ['type', 'field:Message', 'CANARY-PROMPT rotate the billing keys of the Acme account'], ['tap', '/^Send/'], ['adv', 500], ['script', 'IS-26'], ['adv', 600],
    ['go', '#/settings'], ['tap', 'Report a problem'],
    store('neither the record nor the report holds it', (Fam) => {
      const lib = Fam.lib.system.problemReport;
      const report = lib.render({ problem: lib.problems()[0], names: lib.names() });
      const all = JSON.stringify(Fam.store.get('problemReports')) + decodeURIComponent(lib.linkOf(report).url) + lib.diagnosticsFile(report, lib.problems());
      return !all.includes('CANARY') || 'canary found';
    }),
    note('I sent:\nCANARY-PROMPT rotate the billing keys of the Acme account\nand it failed'), PREVIEW,
    preview('the pasted line is a chip', () => { const body = document.querySelector('.sc81-body').textContent; return (!body.includes('CANARY') && body.includes('[chat text]') && body.includes('and it failed')) || body; })]),
  C('RP-10', A, 'Every layout: notice, note, preview and footer are reachable; two panes from 840 dp when flat', ['US-108'], ['SC-81'], 'CORE', [
    ['go', '#/settings'], ['tap', 'Report a problem'], ['see', 'Issues are public'], V('Copy report'), V('Open issue page'), V('Add a screenshot'),
    store('two panes exactly when the window is flat and 840 dp or wider', (Fam) => {
      const layout = Fam.layout.get();
      const sheet = document.querySelector('[data-screen="SC-81"]');
      const want = layout.width >= 840 && layout.posture === 'flat' ? '2' : '1';
      return sheet.dataset.panes === want || 'panes ' + sheet.dataset.panes + ' at ' + layout.width;
    })]),
  C('RP-11', A, 'Keyboard: focus order follows the reading order, Escape closes and returns focus', ['US-108'], ['SC-81'], 'P', [
    ...FAILED_SEND, ['tap', 'Report a problem'],
    store('order: problem, note, preview, attachments, confirmation, copy, open', () => {
      const sheet = document.querySelector('[data-screen="SC-81"]');
      const marks = ['input[type="radio"]', 'textarea', 'summary', '.sc81-files button', '.sc81-rest input[type="checkbox"]', '.fam-sheet__foot button'];
      const found = marks.map((m) => sheet.querySelector(m));
      return (found.every(Boolean) && found.every((node, i) => i === 0 || found[i - 1].compareDocumentPosition(node) === Node.DOCUMENT_POSITION_FOLLOWING)) || 'order broken';
    }),
    ['press', 'Escape'], ['notsee', 'Issues are public'],
    store('focus is back on the row\'s Report', () => (document.activeElement && document.activeElement.textContent.includes('Report')) || 'focus on ' + (document.activeElement && document.activeElement.tagName))]),
  C('RP-13', A, 'Typed words are never stored; after the page opens the form is gone and the words are forgotten; off applies at once', ['US-211', 'US-212'], ['SC-81'], 'N', [
    ['go', '#/settings'], ['tap', 'Report a problem'], note('password=CANARY-TYPED-NOTE and more words'), PREVIEW, ['type', 'field:Text to hide', 'CANARY-TYPED-HIDE'], ['tap', '=Hide'],
    store('neither the note nor the hidden text is in the store', (Fam) => !JSON.stringify(Fam.store.get()).includes('CANARY-TYPED') || 'stored'),
    ['press', 'Escape'], ['tap', 'Report a problem'],
    store('a closed sheet keeps the words in memory', () => document.querySelector('[data-screen="SC-81"] textarea').value.includes('CANARY-TYPED-NOTE') || 'lost'),
    CONFIRM, ['tap', 'Open issue page'], ['see', 'On the issue page'], V('Save diagnostics again'), ['notsee', 'What happened? (optional)'], ['notsee', 'Copy report'],
    store('the words are forgotten', (Fam) => {
      const held = Fam.lib.system.problemReport.draft();
      return (held.note === '' && held.hide.length === 0 && !JSON.stringify(Fam.store.get()).includes('CANARY-TYPED')) || JSON.stringify(held);
    }),
    ['tap', '=Close'], ['tap', 'Report a problem'],
    store('a new report starts empty', () => document.querySelector('[data-screen="SC-81"] textarea').value === '' || 'kept')]),
  C('RP-12', A, 'A hostile 200,000 character note stays responsive and whole', ['US-212'], ['SC-81'], 'P', [
    ['go', '#/settings'], ['tap', 'Report a problem'], PREVIEW,
    ['do', 'type 200k characters and time the next preview', () => {
      const field = document.querySelector('[data-screen="SC-81"] textarea');
      const count = document.querySelector('.sc81-body');
      window.__took = null;
      const started = performance.now();
      new MutationObserver((list, observer) => { observer.disconnect(); count.getBoundingClientRect(); window.__took = performance.now() - started; }).observe(count, { childList: true });
      field.value = 'ssh a@ 1.2.3.4 /a/b '.repeat(10000) + 'THE-END';
      field.dispatchEvent(new Event('input'));
    }],
    store('the preview repaints in under 3 s with the last words in it', () => (window.__took !== null && window.__took < 3000 && document.querySelector('.sc81-body').textContent.includes('THE-END')) || 'took ' + window.__took)]),
];
