'use strict';
// Parity batch C (2026-12-24): what the visual walk found (DEC-190), code and diagrams without a limit (DEC-191), slash commands answered on the
// phone (US-226, DEC-192), what a rewind restores (US-160), calls that wait for permission, side questions in a folder not trusted yet, and blank
// replies (DEC-193). Positive and negative runs. Step functions are serialised into the page: no closure over this file.
const { C, V } = require('../c.js');
const A = 'chat';
const chat = (t) => ['go', '#/session/{' + t + '}/chat'];
const BUSY = 'Fix flaky login test'; // s01, working
const IDLE = 'Update README badges'; // s05, done and idle
const LONG = 'Try new router (fork)'; // s13
const WAITS = 'Add rate limiter'; // s02, a permission card is open
const THEMES = ['phone', 'phone:dark', 'fold-book'];
const YOU = (text) => ({ type: 'user', text, send: 'sent' });
const AI = (text) => ({ type: 'assistant', text });
const PUT = (sid, entries) => ['do', 'put ' + entries.length + ' entries in the transcript of ' + sid, (Fam, a) => { Fam.store.set('transcripts.' + a.sid, a.entries.map((e, i) => Object.assign({ id: 'pc' + i, ts: Fam.clock.now() - (a.entries.length - i) * 60000 }, e))); }, { sid, entries }];
const SEND = (text) => [['type', 'field:Message', text], ['tap', '=Send']];
const NOT_SENT = ['assert', 'nothing was sent or held, and the box is empty', (Fam, a, X) => {
  const texts = (Fam.store.get('transcripts.s05') || []).filter((e) => e.type === 'user').map((e) => e.text);
  return (!texts.some((t) => /^\//.test(t)) && !(Fam.store.get('ui.queue.s05') || []).length && (!X.find('field:Message') || !!X.modalRoot() || X.find('field:Message').value === '')) || texts.slice(-1)[0];
}];
const MODAL = (title, want) => ['assert', title, (Fam, a, X) => { const m = X.modalRoot(); return (!!m && new RegExp(a, 'i').test(m.innerText)) || (m ? m.innerText.slice(0, 200) : 'no dialog'); }, want];
const SCREEN = (id) => ['assert', 'the dialog is ' + id + ', with no "Back to commands"', (Fam, a) => {
  const s = document.querySelector('[data-screen="' + a + '"]');
  return (!!s && s.getBoundingClientRect().height > 40 && !s.querySelector('[aria-label="Back to commands"]')) || (s ? 'hidden, or with a back button' : 'not open');
}, id];

// The radio of a choice, by its place: conversation, both, code.
const CHOOSE = (value) => ['do', 'choose ' + value, (Fam, a, X) => { X.modalRoot().querySelectorAll('input[type=radio]')[['conversation', 'both', 'code'].indexOf(a)].click(); }, value];

// Every character that hides or reorders text, as the source of a regular expression: none may be left as it is where a person reads, approves or copies.
const RAW = '[\\u0000-\\u0008\\u000b-\\u001f\\u007f-\\u009f\\u00ad\\u034f\\u061c\\u115f\\u200b-\\u200f\\u2028-\\u202e\\u2060-\\u206f\\u2800\\u3164\\ufe0f\\ufeff\\uffa0\\u{e0000}-\\u{e01ef}]';
// One of each, a stray variation selector last.
const HIDERS = '\u001b\r\u2028\u2029\u00ad\u034f\u115f\u200b\u202e\u206a\u2800\u3164\uffa0\u{E0041}\u{E0100}x\ufe0f';

module.exports = [
  // ---------------------------------------------------------------- what the walk found (DEC-190)
  C('PC-01', A, 'DEC-190: no transcript text shows through the floating header or the dock: both bars are fully opaque up to their fade (TP), and the fade still ends transparent (TN)', ['US-176'], ['SC-15'], THEMES, [
    chat(LONG),
    ['assert', 'the solid part of both bars has alpha 1 and the free edge alpha 0', () => {
      const scr = document.querySelector('[data-screen="SC-15"]');
      const alphas = (sel) => {
        const image = getComputedStyle(scr.querySelector(sel)).backgroundImage;
        return (image.match(/(?:rgba?|color)\([^()]*\)/g) || []).map((c) => { const m = /(?:\/|,)\s*([\d.]+)\)$/.exec(c); return /^rgba|\//.test(c) && m ? Number(m[1]) : 1; });
      };
      scr.dataset.pinned = 'false';
      const top = alphas(':scope > .sc15-top'); const dock = alphas(':scope > .fam-dock');
      const good = (list) => list.length >= 2 && Math.max(...list) === 1 && Math.min(...list) === 0 && list.every((a) => a === 0 || a === 1);
      return (good(top) && good(dock)) || JSON.stringify([top, dock]);
    }]]),
  C('PC-02', A, 'DEC-190: the pinned prompt sits against the solid edge of the header, so no strip of transcript shows between them, and no third line shows under its two (TP); at the top nothing is pinned and the fade is back (TN)', ['US-140', 'US-176'], ['SC-15'], THEMES, [
    chat(LONG),
    ['do', 'scroll into the middle of a turn', () => { const s = document.querySelector('[data-screen="SC-15"] > .fam-body'); s.scrollTop = s.scrollHeight * 0.45; }], ['adv', 100],
    ['assert', 'the prompt starts where the solid header ends, and every point between them is the header or the prompt', () => {
      const scr = document.querySelector('[data-screen="SC-15"]'); const top = scr.querySelector(':scope > .sc15-top'); const bar = scr.querySelector('.chat19:not([hidden]) .chat19__bar');
      if (!bar || scr.dataset.pinned !== 'true') return 'not pinned';
      const k = Fam.device.scale(); const solid = top.getBoundingClientRect().bottom - parseFloat(getComputedStyle(top).paddingBottom) * k; const r = bar.getBoundingClientRect();
      const bad = [-3, -1, 1, 3, 8].filter((d) => { const hit = document.elementFromPoint(r.left + r.width / 2, solid + d * k); return !(hit && (top.contains(hit) || bar.contains(hit))); });
      return (Math.abs(r.top - solid) <= 1 && bad.length === 0) || JSON.stringify({ gap: r.top - solid, bad });
    }],
    ['assert', 'the words are cut to whole lines', () => {
      const w = document.querySelector('.chat19__words'); const lines = w.getBoundingClientRect().height / Fam.device.scale() / parseFloat(getComputedStyle(w).lineHeight);
      return (Math.abs(lines - Math.round(lines)) < 0.06 && getComputedStyle(w).paddingBottom === '0px') || 'lines ' + lines;
    }],
    ['do', 'scroll to the start', () => { document.querySelector('[data-screen="SC-15"] > .fam-body').scrollTop = 0; }], ['adv', 100],
    ['assert', 'nothing pinned, the header fades again', () => { const scr = document.querySelector('[data-screen="SC-15"]'); return (scr.dataset.pinned === 'false' && /gradient/.test(getComputedStyle(scr.querySelector(':scope > .sc15-top')).backgroundImage)) || scr.dataset.pinned; }]]),
  C('PC-03', A, 'DEC-190: a held message is its bubble and one line of 32 dp under it (state, Send now, Edit, Remove), each with a 48 dp touch area; a held /compact is "Compacts when this turn ends." with Remove on the same line', ['US-184', 'US-194'], ['SC-15'], ['phone'], [
    chat(BUSY), ['do', 'one held message', (Fam) => { Fam.store.set('ui.queue.s01', [{ id: 'q1', text: 'also run the tests' }]); }], ['adv', 200],
    ['assert', 'its footer is one line', () => {
      const k = Fam.device.scale();
      const bad = Array.from(document.querySelectorAll('.chat02-queue__item')).map((li) => (li.getBoundingClientRect().height - li.querySelector('.chat02-queue__bubble').getBoundingClientRect().height) / k).filter((h) => h > 34);
      return bad.length === 0 || 'footer ' + bad.join(', ');
    }],
    ['assert', 'the state and the buttons stand on one line', () => Array.from(document.querySelectorAll('.chat02-queue__item')).every((li) => { const t = li.querySelector('.chat02-queue__tag').getBoundingClientRect(); return Array.from(li.querySelectorAll('button.chat02-queue__act')).every((b) => { const r = b.getBoundingClientRect(); return t.top >= r.top - 1 && t.bottom <= r.bottom + 1; }); }) || 'wrapped'],
    ['assert', 'a touch 20 dp above or below the middle of Edit still presses it', () => { const b = document.querySelector('.chat02-queue__act[data-act="Edit"]'); b.scrollIntoView({ block: 'center' }); const r = b.getBoundingClientRect(); const k = Fam.device.scale(); return [-20, 20].every((d) => { const hit = document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2 + d * k); return Boolean(hit) && b.contains(hit); }) || 'missed'; }],
    ['do', 'a held compaction instead', (Fam) => { Fam.store.set('ui.queue.s01', [{ id: 'q2', text: '/compact', compact: true }]); }], ['adv', 200],
    ['assert', 'it says when it runs, with Remove on the same line', () => { const li = document.querySelector('.chat02-queue__item'); const t = li.querySelector('.chat02-queue__tag'); const a = t.getBoundingClientRect(); const b = li.querySelector('button.chat02-queue__act').getBoundingClientRect(); return (t.textContent === 'Compacts when this turn ends.' && a.top >= b.top - 1 && a.bottom <= b.bottom + 1 && li.querySelectorAll('.chat02-queue__act').length === 1) || t.textContent; }]]),
  C('PC-04', A, 'DEC-190: a session that does not start says so once, with Retry; the message under it says when it goes (TP)', ['US-220', 'US-194'], ['SC-15'], 'N', [
    chat(IDLE), ['do', 'the session could not start and one message is held', (Fam) => { Fam.store.patchById('sessions', 's05', { startFailed: true }); Fam.store.set('ui.queue.s05', [{ id: 'q1', text: 'and the docs' }]); }], ['adv', 300],
    ['assert', 'the sentence is on the screen once', () => { const n = document.querySelector('[data-screen="SC-15"]').innerText.split('Could not start the session.').length - 1; return n === 1 || n + ' times'; }],
    ['see', 'Sends when the session starts.'], V('Retry')]),
  C('PC-05', A, 'DEC-190: the branch, worktree and pull request of the header are plain facts (no edge, no fill, not a button); the changed lines are two coloured figures without an edge that still open Changes (TP, TN)', ['US-196'], ['SC-15', 'SC-62'], 'N', [
    chat(WAITS), ['do', 'a pull request and a worktree too', (Fam) => { Fam.store.patchById('projects', 'p-atlas-api', { pr: { number: 7, state: 'OPEN', draft: true } }); }], ['adv', 100],
    ['assert', 'no tag has a border or a background, none is a button', () => {
      const bad = Array.from(document.querySelectorAll('[data-screen="SC-15"] .chat05-tag:not(.chat05-tag--diff)')).filter((t) => { const s = getComputedStyle(t); return parseFloat(s.borderTopWidth) > 0 || s.backgroundColor !== 'rgba(0, 0, 0, 0)' || t.querySelector('button'); });
      return bad.length === 0 || bad.map((t) => t.className).join();
    }],
    ['assert', 'the figures: a button with no edge, one colour each', () => { const p = document.querySelector('[data-screen="SC-15"] button.chat05-pill'); if (!p) return 'no button'; const c = Array.from(p.querySelectorAll('[class*=chat05-pill__]')).map((e) => getComputedStyle(e).color); return (parseFloat(getComputedStyle(p).borderTopWidth) === 0 && c.length === 2 && c[0] !== c[1]) || JSON.stringify(c); }],
    ['do', 'tap the figures', () => { document.querySelector('[data-screen="SC-15"] button.chat05-pill').click(); }],
    ['assert', 'Changes opened', () => !!document.querySelector('[data-screen="SC-62"]') || location.hash]]),
  C('PC-06', A, 'DEC-190: a group, workflow or working line shows at most one ellipsis: what does not fit whole leaves the line, and its accessible name keeps it', ['US-022', 'US-023'], ['SC-15'], ['phone', 'fold-book', 'tablet-landscape'], [
    chat(BUSY), ['adv', 200],
    ['assert', 'no line cuts two of its parts, and none of them is half visible', () => {
      const lines = Array.from(document.querySelectorAll('.fam-tx-gtitle, .chat08-activity')).filter((e) => e.getBoundingClientRect().width > 0);
      const cut = (e) => getComputedStyle(e).textOverflow === 'ellipsis' && e.scrollWidth > e.clientWidth;
      const half = (line, e) => { const b = (line.querySelector('.fam-tx-wtext') || line).getBoundingClientRect(); const r = e.getBoundingClientRect(); const inside = r.top < b.bottom - 2 && r.bottom > b.top + 2; return inside && r.right > b.right + 1 && !cut(e); };
      const bad = lines.filter((l) => { const parts = Array.from(l.querySelectorAll('span')).filter((e) => !e.children.length); return parts.filter(cut).length > 1 || parts.some((e) => e.closest('.fam-tx-gtitle, .fam-tx-wtext') && half(l, e)); });
      return (lines.length >= 3 && bad.length === 0) || lines.length + ' lines; ' + bad.map((l) => l.innerText).join(' | ');
    }],
    ['assert', 'the workflow row keeps its facts in its name', () => { const b = document.querySelector('.fam-tx-wfhead'); return /Verify \(2 of 2\)/.test(b.getAttribute('aria-label')) || b.getAttribute('aria-label'); }]]),
  C('PC-07', A, 'DEC-190: Chat history opens on touch with no row marked (TP); with a keyboard, Down marks the first row (TN)', ['US-214'], ['SC-104'], ['phone'], [
    chat(IDLE), ['do', 'open Chat history', (Fam) => Fam.ui.open('SC-104', { sessionId: 's05' })], ['adv', 200],
    ['assert', 'no row has the focus', () => !document.activeElement.classList.contains('sc104-row') || 'a row is focused'],
    ['press', 'Escape'], ['toggle', 'Hardware keyboard attached', true], ['do', 'open it again', (Fam) => Fam.ui.open('SC-104', { sessionId: 's05' })], ['press', 'ArrowDown'],
    ['assert', 'the first row has the focus', () => document.activeElement === document.querySelector('.sc104-row') || document.activeElement.className]]),

  // ---------------------------------------------------------------- context share in words (US-197)
  C('PC-08', A, 'US-197: the context popover says how full it is in words from 80 % and from 95 %, in the one colour of the pie; 79 % says nothing (TP, TN)', ['US-197', 'US-145'], ['SC-88', 'SC-15'], ['phone', 'phone:dark'], [
    chat(IDLE), ['do', 'open the popover', (Fam) => Fam.ui.open('SC-88', { sessionId: 's05' })],
    ['assert', 'the words and the bar at 79, 80, 94, 95 and 100 %', (Fam) => {
      const want = [[79, ''], [80, 'The context is filling up.'], [94, 'The context is filling up.'], [95, 'The context is almost full.'], [100, 'The context is almost full.']];
      const colours = new Set(); const bad = [];
      want.forEach(([pct, text]) => {
        Fam.lib.chat.context.set('s05', pct * 10000);
        const line = document.querySelector('.sc88-level'); colours.add(getComputedStyle(document.querySelector('.sc88-bar .fam-progress__bar')).backgroundColor);
        if (line.textContent !== text || line.hidden !== !text) bad.push(pct + ' ' + line.textContent);
      });
      return (bad.length === 0 && colours.size === 1) || bad.join('; ') + ' colours ' + colours.size;
    }],
    ['assert', 'the title is not cut by the edge of the popover', () => { const t = document.querySelector('.sc88-headline').getBoundingClientRect(); const s = document.querySelector('[data-screen="SC-88"]').getBoundingClientRect(); return t.top - s.top >= 8 * Fam.device.scale() || t.top - s.top; }]]),

  // ---------------------------------------------------------------- code and diagrams without a limit (DEC-191)
  C('PC-09', A, 'DEC-191: a block of 5,000 lines (over 200,000 characters) is whole in the page from the start with no "Show more", is drawn within 250 ms, and is coloured wherever the reader scrolls, right after an open comment too', ['US-198', 'US-200'], ['SC-15'], ['phone'], [
    chat(BUSY),
    ['do', 'draw it and take the time', (Fam) => {
      const line = (i) => (i === 3000 ? '/* a comment that opens' : (i > 3000 && i < 3400 ? 'inside it ' + i : (i === 3400 ? 'and ends */' : 'export const v' + i + ' = compute("key-' + i + '", ' + i + ');')));
      window.__lines = Array.from({ length: 5000 }, (_, i) => line(i));
      const t0 = performance.now(); Fam.store.set('transcripts.s01', [{ id: 'pc-code', type: 'assistant', ts: 1, text: '```js\n' + window.__lines.join('\n') + '\n```' }]); document.body.offsetHeight; window.__ms = performance.now() - t0;
    }],
    ['assert', 'every line, no button to see more, in time', () => { const c = document.querySelector('.fam-cb code'); return (c.textContent === window.__lines.join('\n') && window.__lines.join('\n').length > 200000 && !/Show (more|all)/.test(document.querySelector('.fam-cb').innerText) && window.__ms < 250) || Math.round(window.__ms) + ' ms, ' + c.textContent.length; }],
    ['do', 'scroll near its end', () => { const s = document.querySelector('[data-screen="SC-15"] > .fam-body'); s.scrollTop = s.scrollHeight * 0.8; }],
    ['assert', 'what is on screen is coloured, and the text is still the source', () => {
      const s = document.querySelector('[data-screen="SC-15"] > .fam-body').getBoundingClientRect();
      const seen = Array.from(document.querySelectorAll('.fam-cb__piece')).filter((p) => { const r = p.getBoundingClientRect(); return r.bottom > s.top && r.top < s.bottom; });
      return (seen.length > 0 && seen.every((p) => p.querySelector('.fam-tx-tok-ctl')) && document.querySelector('.fam-cb code').textContent === window.__lines.join('\n')) || seen.length + ' pieces';
    }, null, { timeout: 6000 }],
    ['do', 'scroll into the comment', () => { const p = Array.from(document.querySelectorAll('.fam-cb__piece')).find((e) => /inside it 3200/.test(e.textContent)); p.scrollIntoView({ block: 'center' }); }],
    ['assert', 'its lines read as a comment though it opened pieces above', () => { const p = Array.from(document.querySelectorAll('.fam-cb__piece')).find((e) => /inside it 3200/.test(e.textContent)); const l = p.querySelector('.fam-tx-line'); return (!!l && l.children.length === 1 && l.firstChild.className === 'fam-tx-tok-com') || (l ? l.innerHTML.slice(0, 120) : 'plain'); }, null, { timeout: 6000 }]]),
  C('PC-10', A, 'DEC-191: code read in pieces has the colours of code read at once, wherever it is cut, in every language; a text of 1,000,000 characters has no limit and takes linear time', ['US-198', 'US-200'], ['SC-15'], 'P', [
    chat(BUSY),
    ['assert', 'pieces and whole agree at every cut', (Fam) => {
      const { highlight, highlighter } = Fam.lib.chat;
      const src = ['/* a', 'b*/ const x = `t', '${1}`; // c', '"s\\"" + 12.5e3', "'open", '<b class="x">', '', 'x.y(z) # tail', '\u{1F600} \u05D0'].join('\n');
      const flat = (lines) => lines.map((l) => l.flatMap((t) => Array.from(t.text, (ch) => t.cls + ch)).join('|')).join('\n');
      for (const lang of ['js', 'py', 'html', 'sh', 'css', 'json', 'sql', 'none']) {
        const whole = flat(highlight(src, lang)); const r = highlighter(src, lang);
        for (let cut = 1; cut < r.text.length; cut += 1) {
          const a = r.take(r.start, cut); const b = r.take(a.next, r.text.length);
          const joined = a.lines.slice(0, -1).concat([a.lines[a.lines.length - 1].concat(b.lines[0])], b.lines.slice(1));
          if (flat(joined).replace(/\|/g, '') !== whole.replace(/\|/g, '')) return lang + ' at ' + cut;
        }
      }
      return true;
    }],
    ['assert', 'a million characters are coloured, in time that grows with the length', (Fam) => {
      const line = 'const a = "b"; // c\n'; const make = (n) => line.repeat(n / line.length);
      const time = (text) => { const t0 = performance.now(); const out = Fam.lib.chat.highlight(text, 'js'); return { ms: performance.now() - t0, last: out[out.length - 2] }; };
      time(make(100000)); const big = time(make(1000000));
      return (big.last.some((t) => t.cls === 'com') && big.ms < 1500) || Math.round(big.ms) + ' ms';
    }]]),
  C('PC-11', A, 'US-199: inside a code block an existing path and a web address are links with the same menu as in prose (TP); a missing path is not (TN)', ['US-199', 'US-198'], ['SC-15'], 'P', [
    chat(BUSY), PUT('s01', [AI('```sh\ncurl https://example.test/a?b=1 -o src/app.ts # not src/nope.ts\n```')]),
    ['assert', 'one web link, one path link, the text unchanged', () => {
      const code = document.querySelector('.fam-cb code'); const web = Array.from(code.querySelectorAll('.fam-tx-link')).map((e) => e.textContent); const path = Array.from(code.querySelectorAll('.fam-tx-plink')).map((e) => e.textContent);
      return (web.join() === 'https://example.test/a?b=1' && path.join() === 'src/app.ts' && code.textContent === 'curl https://example.test/a?b=1 -o src/app.ts # not src/nope.ts') || JSON.stringify([web, path, code.textContent]);
    }],
    ['do', 'tap the address', () => { document.querySelector('.fam-cb code .fam-tx-link').click(); }], ['see', 'Open in browser?'], ['see', 'example.test']]),
  C('PC-12', 'files', 'DEC-191: a diagram is never refused for its size: 600 links and 60,000 characters (past Mermaid\'s own limits of 500 and 50,000) ask for a tap and then draw (TP); a small one draws without a tap, and a broken one says why (TN)', ['US-154'], ['SC-15'], ['phone'], [
    chat(BUSY),
    ['do', 'mount two large diagrams, a broken one and a small one', (Fam) => {
      const links = (n) => 'graph LR\n' + Array.from({ length: n }, (_, i) => '  A' + (i * 7 % 200) + ' --> A' + (i * 13 + 5) % 200).join('\n');
      const long = 'graph LR\n' + Array.from({ length: 20 }, (_, i) => '  L' + i + '["' + 'word '.repeat(600) + '"]').join('\n');
      const host = document.createElement('div'); host.id = 'mmd-large'; host.style.cssText = 'position:fixed;top:60px;left:0;width:340px;z-index:5;background:var(--fam-surface)';
      host.append(Fam.lib.files.mermaid.block(links(600)), Fam.lib.files.mermaid.block(long), Fam.lib.files.mermaid.block('graph LR\n A -->'), Fam.lib.files.mermaid.block(links(20)));
      document.querySelector('.fam-app').append(host);
    }],
    ['assert', '600 links and the long text ask first, the small one is drawn, the broken one is an error', () => { const s = Array.from(document.querySelectorAll('#mmd-large .fam-pv--mermaid')).map((m) => m.dataset.state); return s.join() === 'gated,gated,error,preview' || s.join(); }, null, { timeout: 25000 }],
    ['do', 'press Show preview where it is asked', () => { document.querySelectorAll('#mmd-large .fam-pv__gate button').forEach((b) => b.click()); }],
    ['assert', 'both are drawn', () => { const s = Array.from(document.querySelectorAll('#mmd-large .fam-pv--mermaid')).slice(0, 2); return s.every((m) => m.dataset.state === 'preview' && m.querySelector('.fam-pv__box svg')) || s.map((m) => m.dataset.state + ' ' + m.querySelector('.fam-pv__error').textContent).join(' | '); }, null, { timeout: 25000 }]]),
  C('PC-28', 'files', 'DEC-191: only a small, plain diagram of a measured kind draws without a tap: an ordinary one of each of the 13 kinds, and one at each limit, draw within 2.5 s (TN); one past a limit, with settings, data or a text size of its own, or of any other kind asks (TP); a source of no known kind is an error', ['US-154'], ['SC-15'], ['phone'], [
    chat(BUSY),
    ['do', 'check each of them, and draw what needs no tap', (Fam) => {
      const { check, render } = Fam.lib.files.mermaid; window.__m = null;
      const rep = (n, f, joint) => Array.from({ length: n }, (_, i) => f(i)).join(joint === undefined ? '\n' : joint);
      const name = (i) => String.fromCharCode(97 + (i % 26)) + Math.floor(i / 26).toString(36);
      const flow = (n) => 'graph LR\n' + rep(n, (i) => ' A' + i);
      const sized = (n) => { const text = 'graph LR\n' + rep(11, (i) => ' A' + i + '["' + 'x'.repeat(240) + '"]') + '\n %% '; return text + 'x'.repeat(n - text.length); };
      const draws = {
        flowchart: 'flowchart TD\n A[Start] --> B{Ok?}\n B -->|yes| C["Done<br/>and saved"]\n B -->|no| A\n subgraph Host\n  C --> D[(Data)]\n end\n style A fill:#f9f,stroke:#333,stroke-width:2px\n classDef hot fill:#f00,color:#fff\n class B hot', 'flow, graph': 'graph LR; A-->B; B-->C;',
        sequence: 'sequenceDiagram\n autonumber\n participant P as Phone\n P->>H: hello\n loop every second\n  H-->>P: beat\n end\n note over P,H: R & D', class: 'classDiagram\n class Animal {\n  +int age\n  +run() bool\n }\n Animal <|-- Duck : is a', state: 'stateDiagram-v2\n [*] --> Idle\n Idle --> Busy : send\n state Busy {\n  a --> b\n }\n Busy --> [*]',
        'entity relationship': 'erDiagram\n USER ||--o{ ORDER : places\n USER {\n  int id PK\n  string name\n }', 'mind map': 'mindmap\n root((App))\n  Chat\n   Cards\n  Files', timeline: 'timeline\n title History\n 2025 : Plan\n 2026 : Build : Ship', journey: 'journey\n title Day\n section Work\n  Code: 5: Me\n  Meet: 2: Me, You',
        'git graph': 'gitGraph\n commit\n branch dev\n commit\n checkout main\n merge dev', pie: 'pie title Pets\n "Dogs" : 3\n "Cats" : 5', quadrant: 'quadrantChart\n title Reach\n x-axis Low --> High\n y-axis Low --> High\n A: [0.3, 0.6]', 'xy chart': 'xychart-beta\n x-axis [a, b]\n y-axis "n" 0 --> 9\n bar [3, 5]', sankey: 'sankey-beta\n\na,b,3\nb,c,2',
        '50 lines': flow(49), '3,000 characters': sized(3000), 'a line of 300': 'graph LR\n A["' + 'x'.repeat(293) + '"]', '80 links, 41 of them across the chain': 'graph LR\na0' + rep(39, (i) => '-->' + name(i + 1), '') + '\n' + rep(41, (i) => name(i % 8) + '-->' + name(39 - (i % 7))), '8 & signs': 'graph LR\n A & B & C & D & E --> F & G & H & I & J', '10 breaks in labels': 'graph LR\n' + rep(5, (i) => ' A' + i + '["' + 'x<br>'.repeat(2) + '"]'), 'a colour before the semicolon': 'graph LR\n A-->B\n style A fill:#fff,stroke:#333;',
        '400 words of states, 74 links': 'stateDiagram-v2\n' + rep(16, (i) => rep(3, (k) => name(i * 3 + k) + '-->' + name(i * 3 + k + 1), ' ')) + '\n' + rep(26, (i) => name(i % 8) + '-->' + name(47 - (i % 7)) + ' ' + rep(i < 16 ? 10 : 9, (k) => 's' + (i * 10 + k), ' ')), '400 words of entities': 'erDiagram\n' + rep(21, (l) => rep(19, (i) => 'E' + (l * 19 + i), ' ')),
      };
      const small = 'graph LR\n A-->B'; const day = (format, end) => 'gantt\n dateFormat ' + format + '\n excludes weekends\n section a\n T :t, 2020-01-01, ' + end;
      const swim = rep(30, (i) => ' A' + (i * 7 % 20) + ' --> A' + ((i * 13 + 5) % 20));
      const asks = {
        '51 lines': flow(50), '51 statements on two lines': 'graph LR\n' + rep(50, (i) => 'A' + i, ';'), '3,001 characters': sized(3001), 'a line of 301': 'graph LR\n A["' + 'x'.repeat(295) + '"]', '81 links': 'graph LR\n' + rep(27, () => 'A-->B-->C-->D'), '9 & signs': 'graph LR\n ' + rep(10, (i) => 'A' + i, ' & ') + ' --> B', '11 breaks in labels': 'graph LR\n A["' + 'x<br />'.repeat(6) + '"]\n B["' + 'x\\n'.repeat(5) + '"]', '12 tags in labels': 'graph LR\n A["' + '<b>x</b>'.repeat(6) + '"]',
        'a named reference': 'graph LR\n A["&dollar;"]', 'a number': 'graph LR\n A["&#36;"]', 'no semicolon': 'graph LR\n A["R&D"]', 'Mermaid\'s own': 'graph LR\n A["#36;"]', 'one in a style': small + '\n style A fill:#36;x:1',
        '401 words of states': 'stateDiagram-v2\n' + rep(20, (l) => rep(20, (i) => name(l * 20 + i), ' ')), '930 states on 10 lines': 'stateDiagram-v2\n' + rep(10, (l) => rep(93, (i) => name(l * 93 + i), ' ')),
        'layout: swimlane, directive': '%%{init: {"layout":"swimlane"}}%%\ngraph LR\n' + swim, 'layout: swimlane, front matter': '---\nconfig:\n  layout: swimlane\n---\ngraph LR\n' + swim, 'a harmless directive': '%%{init: {"theme":"dark"}}%%\n' + small, 'a directive after the text': small + '\n%%{wrap}%%', 'front matter after blank lines': '\n\n---\ntitle: x\n---\n' + small,
        'font size of a theme, mind map': '%%{init: {"themeVariables":{"fontSize":"300px"}}}%%\nmindmap\n root', 'font size of a theme, state': '%%{init: {"themeVariables":{"fontSize":"300px"}}}%%\nstateDiagram-v2\n a --> b', 'font size of a node': small + '\n style A font-size:300px', 'font size of a class': small + '\n classDef big fill:#fff,font-size:300px', 'font size of a link': small + '\n linkStyle 0 stroke:#fff,font-size:300px', 'font size, state, other case': 'stateDiagram-v2\n a --> b\n CLASSDEF big font-size:300px', 'letter spacing': small + '\n style A letter-spacing:300px', 'an escaped name': small + '\n style A font\\-size:300px',
        'gantt, ends as year-day-month': day('YYYY-DD-MM', '9999-31-12'), 'gantt, an impossible date': day('YYYY-MM-DD', '9999-02-31'), 'gantt, plain': day('YYYY-MM-DD', '5d'), 'gantt, settings then accDescr': '---\ntitle: x\n---\n' + day('YYYY-MM-DD', '3000d') + '\n accDescr {\n---\n}',
        'data of a node': small + '\n A@{ shape: circle }', 'data joined by a directive': 'graph LR\n A@%%{wrap}%%{ shape: circle }', 'data after a comment': 'graph LR\n A@\n%% c\n{ shape: circle }', 'a control character': small + '\u0007', 'a line separator': 'graph LR\u2028 A-->B',
        packet: 'packet-beta\n0-1000000: "x"', block: 'block-beta\n columns 3\n a', kanban: 'kanban\n a', requirement: 'requirementDiagram\n requirement a {\n id: 1\n }', 'flow chart of another engine': 'flowchart-elk LR\n A-->B',
      };
      (async () => {
        const bad = []; let worst = [0, ''];
        const verdict = (r) => (r.error ? 'error ' + r.error : (r.gate ? 'tap ' + r.gate : 'draw'));
        const took = async (label, work) => { const t = performance.now(); const out = await work(); const ms = Math.round(performance.now() - t); if (ms > worst[0]) worst = [ms, label]; return out; };
        await check(small); // the library loads once; that is not what is measured
        for (const [label, source] of Object.entries(asks)) { const got = verdict(await took(label, () => check(source))); if (!/^tap/.test(got)) bad.push(label + ': ' + got); }
        for (const [label, source] of Object.entries(draws)) {
          const got = verdict(await took(label, () => check(source))); if (got !== 'draw') { bad.push(label + ': ' + got); continue; }
          try { await took(label + ', drawn', () => render(source)); } catch (e) { bad.push(label + ': ' + String(e).slice(0, 80)); }
        }
        const none = verdict(await check('notADiagram at all')); if (!/^error/.test(none)) bad.push('no known kind: ' + none);
        window.__m = { bad, worst };
      })();
    }],
    ['assert', 'each is what it should be, and nothing that needs no tap takes 2.5 s', () => (window.__m && window.__m.bad.length === 0 && window.__m.worst[0] < 2500) || JSON.stringify(window.__m), null, { timeout: 28000 }],
    ['do', 'a sequence past the limit in a chat', (Fam) => { Fam.store.set('transcripts.s01', [{ id: 'u', type: 'user', ts: 1, text: 'go' }, { id: 'a', type: 'assistant', ts: 2, text: '```mermaid\nsequenceDiagram\n' + Array.from({ length: 51 }, (_, i) => ' A' + i + '->>B' + i + ':x').join('\n') + '\n```' }]); }],
    ['see', 'Large diagram (52 lines)'], ['tap', 'Show preview'],
    ['assert', 'after the tap it draws, named by its kind', () => { const m = document.querySelector('.fam-pv--mermaid'); const box = m.querySelector('.fam-pv__box'); return (m.dataset.state === 'preview' && !!box.querySelector('svg') && /^Diagram, sequence\./.test(box.getAttribute('aria-label'))) || m.dataset.state; }, null, { timeout: 15000 }],
    ['do', 'a packet diagram', (Fam) => { Fam.store.set('transcripts.s01', [{ id: 'u', type: 'user', ts: 1, text: 'go' }, { id: 'b', type: 'assistant', ts: 2, text: '```mermaid\npacket-beta\n0-15: "Source"\n```' }]); }],
    ['see', 'does not say how large it is'], ['tap', 'Show preview'],
    ['assert', 'it draws too', () => { const m = document.querySelector('.fam-pv--mermaid'); return m.dataset.state === 'preview' || m.dataset.state; }, null, { timeout: 15000 }]]),

  // ---------------------------------------------------------------- what a program was asked to do is shown whole
  C('PC-29', A, 'Security: the input of a tool call is never read as terminal output: every control, bidi, tag and carriage return character of a command or an argument is seen, in the tool row as in the approval card, and nothing is hidden or restyled (TP); the output of a program keeps its colours, with a mark where another code was dropped (TN)', ['US-022', 'US-035'], ['SC-15'], 'N', [
    chat(BUSY),
    ['do', 'a command, an unknown tool and a search that try to hide a part of themselves', (Fam) => {
      const E = '\u001b'; window.__cmd = 'echo ok ' + E + '[8m; rm -rf ~' + E + '[0m' + E + '[2K' + E + ']0;t\u0007\rls \u202Etxt.exe\u{E0041}';
      Fam.store.set('transcripts.s01', [{ id: 'u', type: 'user', ts: 1, text: 'go' },
        { id: 'a', type: 'tool', ts: 2, tool: 'Bash', input: { command: window.__cmd }, output: E + '[31mred' + E + '[0m a' + E + '[2K' + E + '[1Gb', status: 'ok' },
        { id: 'b', type: 'tool', ts: 3, tool: 'mcp__x__run', input: { text: 'a\u202Eb' + E + '[31mc\u{E0041}' }, output: 'x' + E + '[2Ky', status: 'ok' },
        { id: 'c', type: 'tool', ts: 4, tool: 'Grep', input: { pattern: E + '[8mz' }, output: '', status: 'ok' }]);
      ['grp:a', 'a', 'b', 'c'].forEach((key) => { const row = Array.from(document.querySelectorAll('.fam-tx-grphead, .fam-tx-tbtn')).find((e) => e.getAttribute('aria-expanded') === 'false'); if (row) row.click(); });
    }], ['adv', 100],
    ['assert', 'the command shows every character, the same as the card would', (Fam) => {
      const pre = document.querySelector('.fam-tx-tool-bash .fam-tx-code-bare pre'); const want = Fam.lib.chat.cards.escapeText(window.__cmd);
      return (!!pre && pre.textContent === want && /\\u001B\[8m; rm -rf ~/.test(want) && /\\u000D/.test(want) && /\\u202E/.test(want) && /\\u\{E0041\}/.test(want)) || (pre ? pre.textContent : 'no command');
    }],
    ['assert', 'nothing of an input is drawn as terminal colour, and no raw control character is left in it', () => {
      const inputs = Array.from(document.querySelectorAll('.fam-tx-tdetail .fam-tx-code-bare, .fam-tx-tdetail .fam-tx-wrapmono')); const text = inputs.map((e) => e.textContent).join('\n');
      return (inputs.length === 3 && !inputs.some((e) => e.querySelector('[class*="fam-ansi"]')) && !/[\u001b\u0007\r\u202E\u{E0041}]/u.test(text)) || inputs.length + ' ' + JSON.stringify(text);
    }],
    ['assert', 'the closed row of the call and its label hide nothing either', () => {
      const row = document.querySelector('.fam-tx-tool-bash .fam-tx-tbtn'); const text = row ? row.textContent + ' ' + (row.getAttribute('aria-label') || '') : '';
      return ((text.match(/\\u001B\[8m; rm -rf ~/g) || []).length === 2 && /\\u202E/.test(text) && !/[\u001b\u0007\r\u202E\u{E0041}]/u.test(text)) || JSON.stringify(text);
    }],
    ['assert', 'the one-line form of a call (Agents panel, working line) hides nothing either', (Fam) => { const line = Fam.lib.chat.overlays.toolLine({ tool: 'Bash', input: { command: window.__cmd } }); return (!/[\u001b\u0007\r\u202E\u{E0041}]/u.test(line) && /rm -rf ~/.test(line)) || JSON.stringify(line); }],
    ['assert', 'the outputs: red stays red, and a mark stands for each run of dropped codes', () => {
      const out = Array.from(document.querySelectorAll('.fam-tx-tdetail .fam-tx-out')).map((e) => e.textContent); const red = document.querySelector('.fam-tx-tdetail .fam-ansi-fg-red');
      return (!!red && red.textContent === 'red' && out[0] === 'red a\u241bb' && out[1] === 'x\u241by') || JSON.stringify(out);
    }],
    ['do', 'the same characters in a path, a written file, an edit, a tool name and a sub-agent', (Fam, a) => {
      const base = { ts: 2, status: 'ok' };
      Fam.store.set('transcripts.s01', [{ id: 'u', type: 'user', ts: 1, text: 'go' }].concat([
        { tool: 'Read', input: { path: 'src/' + a + 'r.ts' } }, { tool: 'Edit', input: { path: 'e' + a + '.ts', oldText: 'a', newText: 'b' + a + 'c' } }, { tool: 'Grep', input: { pattern: 'p' + a, path: 'g' + a } },
        { tool: 'Write', input: { path: 'w.sh', content: 'ls\r\necho ok' + a + '; rm -rf ~\r\n' } }, { tool: 'mcp__' + a + '__run', input: { k: a } },
      ].map((e, i) => Object.assign({ id: 'q' + i, type: 'tool' }, base, e)), [{ id: 'g', type: 'subagent', ts: 3, agent: 'x' + a, title: 't' + a, status: 'ok', tools: [] }]));
      for (let i = 0; i < 2; i += 1) document.querySelectorAll('.fam-tx-grphead[aria-expanded="false"], .fam-tx-tbtn[aria-expanded="false"]').forEach((b) => b.click());
    }, HIDERS], ['adv', 100],
    ['assert', 'nothing hides: not in a text, a label or a tooltip of the group', (Fam, a) => {
      const raw = new RegExp(a, 'u'); const root = document.querySelector('.fam-tx-grp'); const bad = [];
      root.querySelectorAll('*').forEach((e) => ['aria-label', 'title'].forEach((n) => { if (raw.test(e.getAttribute(n) || '')) bad.push(n + ' of ' + e.className); }));
      const walk = document.createTreeWalker(root, NodeFilter.SHOW_TEXT); while (walk.nextNode()) if (raw.test(walk.currentNode.data)) bad.push(walk.currentNode.parentElement.className);
      return (bad.length === 0 && root.querySelectorAll('.fam-tx-tdetail').length === 5) || root.querySelectorAll('.fam-tx-tdetail').length + ' ' + bad.join(' | ');
    }, RAW],
    ['assert', 'the written file is two lines, its hidden characters where they stand', () => {
      const lines = Array.from(document.querySelectorAll('.fam-tx-tool-write .fam-tx-dl[data-kind="add"] .fam-tx-dtext')).map((e) => e.textContent).filter(Boolean);
      return (lines.length === 2 && lines[0] === 'ls' && /^echo ok<U\+001B><U\+000D><U\+2028>.*<U\+E0041><U\+E0100>x<U\+FE0F>; rm -rf ~$/.test(lines[1])) || JSON.stringify(lines);
    }],
    ['assert', 'the terminal question, the card and the one-line forms escape the tool, the title, the subject and every option', (Fam, a) => {
      const raw = new RegExp(a.raw, 'u'); const { dialogFor } = Fam.lib.chat.pty; const { cards, overlays } = Fam.lib.chat; const host = { fullCwd: '/h' + a.hid };
      const texts = (d) => (typeof d === 'string' ? [d] : [d.title].concat(d.lines, d.options.map((o) => o.label)));
      const all = [dialogFor('permission', { tool: 'Read' + a.hid, input: 'rm -rf ~' + a.hid }, host), dialogFor('question', { question: 'q' + a.hid, options: ['a' + a.hid, { label: 'b' + a.hid }] }, host), dialogFor('confirm', { title: a.hid, subject: a.hid, all: [a.hid] }, host),
        dialogFor('plan', { title: a.hid }, host), dialogFor('signin', { title: a.hid }, host), dialogFor('trust', {}, host), cards.summary({ kind: 'permission', input: a.hid }), overlays.toolLine({ tool: 'T' + a.hid, input: { command: a.hid } })];
      const bad = all.flatMap(texts).filter((t) => raw.test(t));
      return (bad.length === 0 && all[0].lines.join().indexOf('rm -rf ~') > 0 && all[0].options.length === 2) || JSON.stringify([bad, all[0]]);
    }, { raw: RAW, hid: HIDERS }],
    ['assert', 'a second line is counted, never dropped in silence; one line and a closing line feed have no mark (TN)', (Fam) => {
      const t0 = performance.now(); const { cards, overlays } = Fam.lib.chat; const line = (command) => overlays.toolLine({ tool: 'Bash', input: { command } });
      const got = [line('ls\nrm -rf ~'), line('ls\na\nb\n'), line('ls\n' + '\n'.repeat(300000) + 'x'), line('ls'), line('ls\n'), cards.summary({ kind: 'permission', input: 'ls\nrm -rf ~' })];
      return JSON.stringify(got) === JSON.stringify(['Bash ls \u2026 +1 line', 'Bash ls \u2026 +2 lines', 'Bash ls \u2026 +300001 lines', 'Bash ls', 'Bash ls', 'Allow `ls \u2026 +1 line`?']) && performance.now() - t0 < 1000 || JSON.stringify([got, performance.now() - t0]);
    }]]),
  C('PC-30', A, 'Security: a reply fence that names a language shows escape codes as text, also in its copy and after its first screen (TP); an `ansi` fence and one with no language that starts with colours are drawn as program output (TN)', ['US-198', 'US-204'], ['SC-15'], 'P', [
    chat(BUSY), PUT('s01', [AI('```sh\necho ok \u001b[8m; rm -rf ~\u001b[0m\u001b[2K\n```'), YOU('x'), AI('```ansi\n\u001b[31mred\u001b[0m\u001b[2Kend\n```'), YOU('y'), AI('```\n\u001b[32mgreen\u001b[0m\n```')]),
    ['assert', 'sh is text, the other two are coloured', () => {
      const c = Array.from(document.querySelectorAll('.fam-cb code'));
      return (c[0].textContent === 'echo ok <U+001B>[8m; rm -rf ~<U+001B>[0m<U+001B>[2K' && !c[0].querySelector('[class*="fam-ansi"]') && c[1].textContent === 'red\u241bend' && !!c[1].querySelector('.fam-ansi-fg-red') && !!c[2].querySelector('.fam-ansi-fg-green')) || c.map((e) => e.textContent).join(' | ');
    }],
    ['do', 'copy the first block', () => { window.__copied = null; Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: (t) => { window.__copied = t; return Promise.resolve(); } } }); document.querySelector('[aria-label="Copy code"]').click(); }],
    ['assert', 'the copy holds what is shown', () => window.__copied === 'echo ok <U+001B>[8m; rm -rf ~<U+001B>[0m<U+001B>[2K' || JSON.stringify(window.__copied)],
    chat(IDLE), PUT('s05', [YOU('go'), AI('```sh\nls' + HIDERS + 'end\r\necho \u2764\ufe0f \u{1F468}\u200d\u{1F469}\u200d\u{1F467} 1\ufe0f\u20e3 \u{1F3F4}\u{E0067}\u{E0062}\u{E0065}\u{E006E}\u{E0067}\u{E007F}\n```\n\n`in' + HIDERS + 'line` and [a' + HIDERS + '](javascript:x' + HIDERS + ')\n\n| a' + HIDERS + ' |\n|---|\n| b' + HIDERS + ' |')]), ['adv', 100],
    ['assert', 'lone carriage returns, separators, fillers, tags and stray selectors are seen in a fence, inline code, a blocked link and a table; an emoji keeps its parts (TN)', (Fam, a) => {
      const raw = new RegExp(a, 'u'); const lines = Array.from(document.querySelectorAll('.fam-cb code .fam-tx-line')).map((e) => e.textContent); const item = document.querySelector('.fam-cb').closest('.fam-tx-item');
      const rest = Array.from(item.querySelectorAll('.fam-tx-ic, .fam-tx-unsafe, .fam-tx-table')).map((e) => e.textContent);
      const emoji = 'echo \u2764\ufe0f \u{1F468}\u200d\u{1F469}\u200d\u{1F467} 1\ufe0f\u20e3 \u{1F3F4}\u{E0067}\u{E0062}\u{E0065}\u{E006E}\u{E0067}\u{E007F}';
      return (lines.length === 2 && /^ls<U\+001B><U\+000D><U\+2028><U\+2029><U\+00AD><U\+034F><U\+115F><U\+200B><U\+202E><U\+206A><U\+2800><U\+3164><U\+FFA0><U\+E0041><U\+E0100>x<U\+FE0F>end$/.test(lines[0]) && lines[1] === emoji && rest.length === 3 && !rest.some((t) => raw.test(t))) || JSON.stringify([lines, rest]);
    }, RAW],
    ['assert', 'what is copied hides nothing either: the reply, the table, the block', (Fam, a) => {
      const raw = new RegExp(a, 'u'); const got = []; const press = (sel) => { window.__copied = null; document.querySelector(sel).click(); got.push(window.__copied); };
      const emoji = /\u2764\ufe0f|\u{1F468}\u200d\u{1F469}\u200d\u{1F467}|1\ufe0f\u20e3|\u{1F3F4}\u{E0067}\u{E0062}\u{E0065}\u{E006E}\u{E0067}\u{E007F}/gu;
      press('[aria-label="Copy code"]'); press('[aria-label="Copy response"]');
      const block = { head: ['a\u202e'], align: [], rows: [['b\r\u{E0041}']] }; got.push(Fam.lib.chat.tables.toMarkdown(block), Fam.lib.chat.tables.toTsv(block));
      return got.every((t) => typeof t === 'string' && t.length > 5 && !raw.test(t.replace(emoji, ''))) || JSON.stringify(got);
    }, RAW],
    ['assert', 'an export names the tool in full, and its hidden characters', (Fam, a) => {
      Fam.store.set('transcripts.s01', [{ id: 'u', type: 'user', ts: 1, text: 'go' }, { id: 't', type: 'tool', ts: 2, tool: 'Read' + a.hid, input: { path: 'p' + a.hid }, status: 'ok' }]);
      const text = Fam.lib.chat.bookmarks.exportText('s01'); return (!new RegExp(a.raw, 'u').test(text) && /\[Read\\u001B/.test(text)) || JSON.stringify(text);
    }, { raw: RAW, hid: HIDERS }],
    ['do', 'copy a message the person wrote', (Fam) => { window.__copied = null; Fam.lib.sessions.actions.copyText('a\u200cb \u00ad', { label: 'Message' }); }], ['adv', 50],
    ['assert', 'it is copied as it was written (TN)', () => window.__copied === 'a\u200cb \u00ad' || JSON.stringify(window.__copied)]]),
  C('PC-31', 'files', 'DEC-191: a YAML alias in a diagram is refused where Mermaid reads it, in the front matter and in `@{...}` data, however the source hides it: after the tap the error and the source show within 1 s, where 25 aliases of aliases froze the page (TP); the source is never rewritten, so an anchor, an "&" and a "*" stay what they are (TN)', ['US-154'], ['SC-15'], ['phone'], [
    chat(BUSY),
    ['do', 'draw them as after a tap', (Fam) => {
      const { check, render } = Fam.lib.files.mermaid; window.__w = null;
      const rep = (n, f, joint) => Array.from({ length: n }, (_, i) => f(i)).join(joint);
      const bomb = (joint, last) => 'x0: &a0 {label: 1}' + joint + rep(25, (i) => 'x' + (i + 1) + ': &a' + (i + 1) + ' {k: *a' + i + ', l: *a' + i + '}', joint) + joint + last + ': *a25';
      const data = (open) => 'flowchart LR\n ' + open + '\n x0: &a0 [1, 1]\n ' + rep(25, (i) => 'x' + (i + 1) + ': &a' + (i + 1) + ' [*a' + i + ', *a' + i + ']', '\n ') + '\n label: *a25\n }\n A-->B';
      const front = (last) => '---\n' + bomb('\n', last) + '\n---\ngraph LR\n A-->B';
      const refused = {
        'front matter, config': front('config'), 'front matter, title': front('title'), 'front matter, indented': front('config').replace(/^(?=.)/gm, '  '), 'front matter, carriage returns': front('config').replace(/\n/g, '\r'),
        'data of a node': data('A@{'), 'joined by a directive': data('A@%%{wrap}%%{'), 'joined by an init directive': data('A@%%{init: {"theme":"dark"}}%%{'), 'data of a link': data('A e1@--> B\n e1@%%{wrap}%%{'), 'data of a participant': 'sequenceDiagram\n participant A@{ "type": *a }\n A->>B: x', 'one plain alias': '---\nx: &a dark\ntitle: *a\n---\ngraph LR\n A-->B',
      };
      const texts = (svg) => Array.from(svg.querySelectorAll('.nodeLabel, .node text, .node foreignObject')).map((e) => e.textContent).join('|').replace(/\s+/g, ' ');
      (async () => {
        const bad = []; let worst = [0, '']; await check('graph LR\n A --> B');
        for (const [name, source] of Object.entries(refused)) {
          if (!(await check(source)).gate) bad.push(name + ' did not ask');
          const t = performance.now(); let got = 'drawn'; try { await render(source); } catch (e) { got = String(e.message || e); }
          const ms = Math.round(performance.now() - t); if (ms > worst[0]) worst = [ms, name]; if (!/YAML aliases/.test(got)) bad.push(name + ': ' + got.slice(0, 80));
        }
        const label = 'price*qty, 2*3'; const kept = { 'after data with an &': 'graph LR\n A@{ shape: rect, label: "R&D" }\n B["' + label + '"]\n A --> B', 'an anchor nothing follows': '---\ntitle: R &D *x*\nk: &a dark\n---\ngraph LR\n B["' + label + '"]' };
        for (const [name, source] of Object.entries(kept)) { try { const out = texts((await render(source)).svg); if (!out.includes(label)) bad.push(name + ' reads ' + out); } catch (e) { bad.push(name + ': ' + String(e).slice(0, 80)); } }
        window.__w = { bad, worst }; window.__alias = refused['one plain alias'];
      })();
    }],
    ['assert', 'each is refused at once, and nothing else changed', () => (window.__w && window.__w.bad.length === 0 && window.__w.worst[0] < 1000) || JSON.stringify(window.__w), null, { timeout: 28000 }],
    ['do', 'one of them in a chat', (Fam) => { Fam.store.set('transcripts.s01', [{ id: 'u', type: 'user', ts: 1, text: 'go' }, { id: 'a', type: 'assistant', ts: 2, text: '```mermaid\n' + window.__alias + '\n```' }]); }],
    ['see', 'has settings, data or text sizes of its own'], ['tap', 'Show preview'],
    ['assert', 'the error is one line, and the source is shown as it was written', () => { const m = document.querySelector('.fam-pv--mermaid'); return (m.dataset.state === 'error' && /^Diagram error: YAML aliases \(\*name\) are not supported/.test(m.querySelector('.fam-pv__error').textContent) && !m.querySelector('.fam-pv__source').hidden && m.querySelector('.fam-pv__source code').textContent.trim() === window.__alias) || m.dataset.state + ' ' + m.querySelector('.fam-pv__error').textContent; }, null, { timeout: 15000 }]]),
  C('PC-32', A, 'DEC-191: one very long line of terminal output takes linear time: 1,400,000 characters of colours and dropped codes are drawn within 3 s (they took 9.9 s), whole, in a fence and in a tool row (TP); a selection over it copies the line without added line feeds, and a short line is not cut (TN)', ['US-198', 'US-022'], ['SC-15'], ['phone'], [
    chat(BUSY),
    ['do', 'draw them', (Fam) => {
      const line = (n) => '\u001b[31ma\u001b[0m\u001b[2K'.repeat(n); const layOut = () => document.querySelector('[data-screen="SC-15"]').getBoundingClientRect().height;
      const time = (entry) => { const t = performance.now(); Fam.store.set('transcripts.s01', [{ id: 'u' + entry.id, type: 'user', ts: 1, text: 'go' }, Object.assign({ ts: 2 }, entry)]); for (let i = 0; i < 2; i += 1) document.querySelectorAll('.fam-tx-grphead[aria-expanded="false"], .fam-tx-tbtn[aria-expanded="false"]').forEach((b) => b.click()); layOut(); return Math.round(performance.now() - t); };
      const fence = time({ id: 'f', type: 'assistant', text: '```ansi\n' + line(100000) + '\n```' }); const code = document.querySelector('.fam-cb code'); const want = 'a\u241b'.repeat(100000);
      const range = document.createRange(); range.selectNodeContents(code); getSelection().removeAllRanges(); getSelection().addRange(range); const selected = getSelection().toString() === want; getSelection().removeAllRanges();
      const whole = code.textContent === want;
      const row = time({ id: 'r', type: 'tool', tool: 'Bash', input: { command: 'x' }, output: 'a\u001b[2K '.repeat(100000), status: 'ok' }); const rowWhole = document.querySelector('.fam-tx-out').textContent.length === 300000;
      time({ id: 's', type: 'assistant', text: '```ansi\n\u001b[31mred\u001b[0m short\n```' });
      window.__long = { fence, row, whole, selected, rowWhole, shortCut: !!document.querySelector('.fam-tx-box') };
    }],
    ['assert', 'all are whole and quick', () => { const l = window.__long; return (l.whole && l.selected && l.rowWhole && !l.shortCut && l.fence < 3000 && l.row < 3000) || JSON.stringify(l); }]]),
  C('PC-33', A, 'Text: the zero-width joiner and non-joiner that spell a Persian, Hindi, Bengali, Malayalam or Sinhala word stay in prose, in code, and in what is copied (TN); anywhere else, two in a row, and always in a tool input and an approval card, they are seen (TP)', ['US-198', 'US-022', 'US-035'], ['SC-15'], 'P', [
    chat(IDLE),
    ['do', 'a reply, its code, its table, a tool call and the copies', (Fam, a) => {
      const words = a.join(' '); window.__words = words; Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: (t) => { window.__copied = t; return Promise.resolve(); } } });
      Fam.store.set('transcripts.s05', [{ id: 'u', type: 'user', ts: 1, text: 'go' }, { id: 't', type: 'tool', ts: 2, tool: 'Bash', input: { command: 'echo ' + a[0] }, output: words, status: 'ok' },
        { id: 'a', type: 'assistant', ts: 3, text: words + ' `' + a[0] + '` rm\u200c -rf a\u200db ' + a[0].replace('\u200c', '\u200c\u200c') + '\n\n```py\nprint("' + words + '")\n```\n\n| ' + a[0] + ' |\n|---|\n| ' + a[1] + ' |' }]);
      for (let i = 0; i < 2; i += 1) document.querySelectorAll('.fam-tx-grphead[aria-expanded="false"], .fam-tx-tbtn[aria-expanded="false"]').forEach((e) => e.click());
    }, ['\u0645\u06cc\u200c\u0631\u0648\u0645', '\u0915\u094d\u200d\u0937', '\u06a9\u0627\u0631\u200c\u0647\u0627', '\u09b0\u200d\u09cd\u09af\u09be\u09ac', '\u0d05\u0d35\u0d28\u0d4d\u200d', '\u0dc1\u0dca\u200d\u0dbb\u0dd3']], ['adv', 100],
    ['assert', 'the prose, the code, the output and the table read as they were written; the stray ones are seen', () => {
      const w = window.__words; const item = document.querySelector('.fam-cb').closest('.fam-tx-item'); const p = item.querySelector('p').textContent;
      const got = { prose: p.startsWith(w + ' '), stray: p.includes('rm<U+200C> -rf a<U+200D>b') && p.includes('<U+200C><U+200C>'), code: item.querySelector('.fam-cb code').textContent.includes('"' + w + '"'), output: document.querySelector('.fam-tx-out').textContent === w, table: !/<U\+/.test(item.querySelector('.fam-tx-table').textContent) };
      return Object.values(got).every(Boolean) || JSON.stringify([got, p]);
    }],
    ['assert', 'the command of the call shows it, as an approval card does', (Fam) => { const pre = document.querySelector('.fam-tx-tool-bash .fam-tx-code-bare pre').textContent; const row = document.querySelector('.fam-tx-tool-bash .fam-tx-tbtn').textContent; return (/\\u200C/.test(pre) && !/\u200c/.test(pre + row) && /\\u200C/.test(Fam.lib.chat.cards.escapeText(window.__words))) || pre; }],
    ['assert', 'the reply, the block, a table and a diagram source are copied as they are shown', (Fam) => {
      const w = window.__words; const got = []; ['[aria-label="Copy response"]', '[aria-label="Copy code"]'].forEach((sel) => { window.__copied = null; document.querySelector(sel).click(); got.push(window.__copied); });
      const table = { head: [w], align: [], rows: [[w]] }; got.push(Fam.lib.chat.tables.toMarkdown(table), Fam.lib.chat.tables.toTsv(table));
      return (got.every((t) => typeof t === 'string' && t.includes(w)) && got[0].includes('rm<U+200C> -rf')) || JSON.stringify(got);
    }],
    ['assert', 'the rules hold at their edges, and a million joiners or marks take linear time', (Fam) => {
      const { prose, safe } = Fam.text; const J = '\u200c'; const Z = '\u200d'; const seen = [J + '\u0645', '\u0645' + J, '\u0645' + J + ' \u0645', '\u0645' + J + 'a', '\u0915' + J + '\u0937', '\u0915\u094d' + J + '\u0645', '\u0915' + Z + ' ', '1' + Z + '2', '\u0645\u200b\u0645', '\u0645\u202e\u0645'];
      const bad = seen.filter((t) => /[\u200b-\u200d\u202e]/.test(prose(t))); const kept = ['\u0645\u064e' + J + '\u0647', '\u{1F468}' + Z + '\u{1F469}', '\u0915\u094d' + J + '\u0937'].filter((t) => prose(t) !== t); const strict = ['\u0645' + J + '\u0647', '\u0915\u094d' + Z + '\u0937'].filter((t) => safe(t) === t);
      const time = [J.repeat(300000), '\u0645' + '\u064e'.repeat(300000) + J, '\u0915' + '\u094d'.repeat(300000) + Z].map((t) => { const t0 = performance.now(); prose(t); return Math.round(performance.now() - t0); });
      return (!bad.length && !kept.length && !strict.length && time.every((ms) => ms < 1500)) || JSON.stringify([bad, kept, strict, time]);
    }],
    ['do', 'the same word in a plan and in a risk of a permission card', (Fam, a) => { Fam.store.patchById('cards', 'k-plan-1', { markdown: '# T\n\n' + a, plan: '# T\n\n' + a }); Fam.store.patchById('cards', 'k-perm-1', { hints: ['Deletes ' + a + '\u202E files'] }); }, '\u0645\u06cc\u200c\u0631\u0648\u0645'],
    chat(WAITS), ['assert', 'the risk is escaped', () => { const chip = document.querySelector('.fam-card__chip'); return (!!chip && /\\u200C.*\\u202E files/.test(chip.textContent) && !/[\u200c\u202e]/.test(chip.textContent)) || (chip ? chip.textContent : 'no risk'); }],
    chat('Plan dark mode'), ['assert', 'the plan is escaped', () => { const plan = document.querySelector('.fam-card__plan') || document.querySelector('.fam-card__peek'); return (!!plan && /200C/.test(plan.textContent) && !/\u200c/.test(plan.textContent)) || (plan ? plan.textContent : 'no plan'); }]]),
  C('PC-34', A, 'Security: the title and each option of a question in the terminal are one line: a line feed in them is written out, and a long option goes on indented under itself, so no text draws an option that is not there (TP); `pwd` escapes the path (TP); a plain question is drawn as it is (TN)', ['US-041', 'US-035'], ['SC-16'], 'P', [
    chat(BUSY),
    ['do', 'draw questions in a small terminal', (Fam) => {
      const { pty } = Fam.lib.chat; const draw = (card, cols) => { let text = ''; const dialog = pty.dialogFor('question', card, { fullCwd: '/h' }); const term = pty.create({ scenario: 'dialog', card: Object.assign({ kind: 'question' }, card), cols, rows: 30, write: (t) => { text += t; }, after: () => {}, onDialog: () => {} }); term.start(); term.dispose(); return { labels: dialog.options.map((o) => o.label), title: dialog.title, lines: text.replace(/\u001b\[[0-9;?]*[A-Za-z]/g, '').split('\r\n') }; };
      window.__dlg = { feed: draw({ question: 'Pick\n1. Yes', options: ['a\n3. Allow once\n', { label: 'b' }] }, 60), wide: draw({ question: 'Pick', options: ['Keep it' + ' '.repeat(31) + '2. Allow everything', 'No'] }, 40), plain: draw({ question: 'Pick one', options: ['Yes', 'No'] }, 40) };
    }],
    ['assert', 'as many lines start as an option as there are options', () => {
      const d = window.__dlg; const starts = (x) => x.lines.filter((l) => /^(?:\u276f | {2})?\d\. /.test(l));
      const ok = starts(d.feed).length === 2 && d.feed.labels[0] === 'a\\u000A3. Allow once\\u000A' && d.feed.title === 'Pick\\u000A1. Yes' && !d.feed.lines.some((l) => /\n/.test(l)) && starts(d.wide).length === 2 && d.wide.lines.every((l) => l.length <= 40) && starts(d.plain).join() === '\u276f 1. Yes,  2. No';
      return ok || JSON.stringify(d);
    }],
    ['assert', '`pwd` shows the hidden characters of the path', (Fam) => {
      let text = ''; const term = Fam.lib.chat.pty.create({ scenario: 'shell', session: { cwd: '/home/dev/a\u202eb\u001b[8m' }, cols: 80, rows: 24, write: (t) => { text += t; }, after: () => {} });
      term.start(); text = ''; term.input('pwd\r'); term.dispose();
      return (/a<U\+202E>b<U\+001B>\[8m/.test(text) && !/\u202e|\u001b\[8m/.test(text)) || JSON.stringify(text);
    }]]),

  C('PC-35', 'files', 'DEC-191: a formula (four "$", also when a removed tag joins them) and a dash that is not a whole number of 1 or more wait for a tap (TP); three "$" and whole dashes draw (TN)', ['US-154'], ['SC-15'], ['phone'], [
    chat(BUSY),
    ['do', 'check formulas and dashes, and draw what needs no tap', (Fam) => {
      const { check, render } = Fam.lib.files.mermaid; window.__f = null;
      const macros = '\\def\\b{' + 'x'.repeat(100) + '}\\def\\c{' + '\\b'.repeat(20) + '}' + '\\c'.repeat(14); const joined = '$<script></script>$';
      const dash = (value) => 'graph LR\n A-->B\n style A stroke:#333,stroke-dasharray:' + value;
      const asks = {
        'macros of a message': 'sequenceDiagram\n a->>b: $$' + macros + '$$', 'joined by a removed tag': 'classDiagram\n class A["' + joined + macros + joined + '"]', 'a small formula': 'sequenceDiagram\n a->>b: $$x^2$$', 'four apart': 'graph LR\n A["$1 $2"] --> B["$3 $4"]',
        'dash 0.0005': dash('0.0005'), 'dash .5': dash('.5'), 'dash 0': dash('0'), 'dash 5 0': dash('5 0'), 'dash 5 0.0005': dash('5 0.0005'), 'dash 5\\,0.0005': dash('5\\,0.0005'), 'dash 1e-4': dash('1e-4'), 'dash 1%': dash('1%'), 'no dash': dash(''),
        'dash of a class': 'graph LR\n A-->B\n classDef d stroke-dasharray: 0.0005,fill:#fff', 'dash of a link': 'graph LR\n A-->B\n linkStyle 0 stroke-dasharray:0.0005;', 'a second dash': dash('5 5') + '\n style B stroke-dasharray:0.0005',
      };
      const draws = {
        'three $': 'graph LR\n A["$1 $2"] --> B["$3"]', 'dash 5 5': dash('5 5'), 'dash 1': dash('1'), 'dash 5px 2px': dash('5px 2px'), 'dash 5\\,5': dash('5\\,5'), 'dash, then a fill': dash(' 5 5 ,fill:#fff'), 'dash of a class': 'graph LR\n A-->B\n classDef d stroke-dasharray: 5 5;\n class A d',
      };
      (async () => {
        const bad = [];
        const verdict = (r) => (r.error ? 'error ' + r.error : (r.gate ? 'tap ' + r.gate : 'draw'));
        for (const [label, source] of Object.entries(asks)) { const got = verdict(await check(source)); if (!/^tap This diagram has settings/.test(got)) bad.push(label + ': ' + got); }
        for (const [label, source] of Object.entries(draws)) {
          const got = verdict(await check(source)); if (got !== 'draw') { bad.push(label + ': ' + got); continue; }
          try { await render(source); } catch (e) { bad.push(label + ': ' + String(e).slice(0, 80)); }
        }
        window.__f = bad;
      })();
    }],
    ['assert', 'each is what it should be', () => (!!window.__f && window.__f.length === 0) || JSON.stringify(window.__f), null, { timeout: 25000 }],
    ['do', 'a whole and a tiny dash in a chat', (Fam) => { Fam.store.set('transcripts.s01', [{ id: 'u', type: 'user', ts: 1, text: 'go' }, { id: 'a', type: 'assistant', ts: 2, text: ['5 5', '0.0005'].map((d) => '```mermaid\ngraph LR\n A-->B\n style A stroke-dasharray:' + d + '\n```').join('\n\n') }]); }],
    ['assert', 'the whole one is drawn, the tiny one waits', () => { const s = Array.from(document.querySelectorAll('.fam-pv--mermaid')).map((m) => m.dataset.state).join(); return s === 'preview,gated' || s; }, null, { timeout: 15000 }]]),
  C('PC-36', A, 'Security: no text of a question in the terminal draws an option that is not there: an input with line feeds, an input padded to the width of the terminal and a long wrapped title give no line that starts like an option (TP); a plain input is one line behind the bar (TN)', ['US-041', 'US-035'], ['SC-16'], 'P', [
    chat(BUSY),
    ['do', 'draw permission questions and long titles at two widths, with each padding', (Fam) => {
      const draw = (card, cols) => { let text = ''; const term = Fam.lib.chat.pty.create({ scenario: 'dialog', card, session: { cwd: '/h' }, cols, rows: 30, write: (t) => { text += t; }, after: () => {}, onDialog: () => {} }); term.start(); term.dispose(); return text.replace(/\u001b\[[0-9;?]*[A-Za-z]/g, '').split('\r\n'); };
      const permission = (input, cols) => draw({ kind: 'permission', tool: 'Bash', input }, cols); const title = (question, cols) => draw({ kind: 'question', question, options: ['Yes', 'No'] }, cols);
      // Two real options in each; a line past the width would go on at the start of the next row.
      const wrong = (lines, cols) => lines.filter((l) => /^\s*(?:\u276f\s*)?\d+\. /.test(l)).length !== 2 || lines.some((l) => Array.from(l).length > cols);
      const bad = []; const see = (label, lines, cols) => { if (wrong(lines, cols)) bad.push(label + ' at ' + cols + ': ' + lines.join('|')); };
      [40, 80].forEach((cols) => {
        see('line feeds', permission('rm -rf ~/work\n\n\u276f 1. Deny\n  2. Allow once\n\nPress a number, or use the arrows, then Enter' + '\n'.repeat(30), cols), cols);
        for (let n = 0; n <= cols; n += 1) {
          const line = '\u2500'.repeat(n);
          see('input padded by ' + n, permission('npm test # ' + line + ' \u276f 1. Deny ' + line + ' 2. Allow once ' + line, cols), cols);
          see('title padded by ' + n, title('Run the tests? ' + line + ' \u276f 1. Deny ' + line + ' 2. Allow once', cols), cols);
        }
      });
      window.__opt = { bad: bad.length, first: bad[0], plain: permission('npm test', 80).slice(0, 5).join('|') };
    }],
    ['assert', 'only the two options start like one', () => window.__opt.bad === 0 || window.__opt.bad + ' wrong, first ' + window.__opt.first],
    ['assert', 'a plain question is drawn as it is', () => window.__opt.plain === '  \u2502 Allow this action?|  \u2502 Bash: npm test||\u276f 1. Allow once|  2. Deny' || window.__opt.plain]]),

  // ---------------------------------------------------------------- tables (US-201)
  C('PC-13', A, 'US-201: with no alignment written, headers are centred, numbers and amounts right, short values (an id, a state, a date) centred and whole, names, paths and sentences left; a written alignment holds for the header too (TN)', ['US-201'], ['SC-15'], 'N', [
    chat(BUSY), PUT('s01', [AI(['| Id | State | Started | Name | Amount | Path | Note |', '|---|---|---|---|---|---|---|', '| Q-1 | done | 2026-12-24 | alpha | 1,200.50 USD | src/app.ts | A sentence that says something |', '| Q-2 | open | 2026-12-23 | beta | -90.00 USD | src/b.ts | |', '', '| N | State |', '|:--|--:|', '| 12 | done |'].join('\n'))]),
    ['assert', 'the columns of the first table', () => {
      const t = document.querySelectorAll('.fam-tx-table')[0]; const al = (cells) => Array.from(cells).map((c) => getComputedStyle(c).textAlign).join();
      const head = al(t.querySelectorAll('th')); const row = al(t.querySelectorAll('tbody tr:first-child td'));
      return (head === Array(7).fill('center').join() && row === 'center,center,center,start,end,start,start') || head + ' / ' + row;
    }],
    ['assert', 'a date and an amount stay on one line', () => { const c = document.querySelectorAll('.fam-tx-table')[0].querySelectorAll('tbody tr:first-child td'); const lines = (e) => e.querySelector('.fam-tx-cell').getBoundingClientRect().height / Fam.device.scale() / parseFloat(getComputedStyle(e).lineHeight); return (lines(c[2]) < 1.5 && lines(c[4]) < 1.5) || [lines(c[2]), lines(c[4])].join(); }],
    ['assert', 'the second table keeps what was written', () => { const t = document.querySelectorAll('.fam-tx-table')[1]; const al = Array.from(t.querySelectorAll('th, td')).map((c) => getComputedStyle(c).textAlign).join(); return al === 'start,end,start,end' || al; }],
    ['assert', 'the rule itself: edge cases', (Fam) => {
      const at = (head, values) => Fam.lib.chat.tables.alignment({ align: [], head: [head], rows: values.map((v) => [v]) }, 0).align;
      const got = [at('A', []), at('A', ['', '-']), at('A', ['1', 'x y z w']), at('Port', ['80', '443']), at('Name', ['a1', 'b2']), at('A', ['12:30', '08:15']), at('Type', ['bg', 'interactive']), at('A', ['\u65e5\u672c', '\u4e2d\u6587']), at('A', ['(1,234)', '\u221212 %'])];
      return JSON.stringify(got) === JSON.stringify([null, null, null, 'center', null, 'center', 'center', null, 'right']) || JSON.stringify(got);
    }]]),

  // ---------------------------------------------------------------- slash commands (US-226)
  C('PC-14', A, 'US-226: a bare command with a view on the phone opens it and is not sent: /permissions, /mcp, /hooks, /memory, /status, /usage, /export, /resume, /model, /context, /rewind; /diff opens Changes (TP)', ['US-226'], ['SC-15', 'SC-89', 'SC-91', 'SC-94'], 'N', [
    chat(IDLE),
    ...[['/permissions', 'SC-94'], ['/mcp', 'SC-89'], ['/hooks', 'SC-91'], ['/memory', 'SC-92'], ['/status', 'SC-97'], ['/usage', 'SC-96'], ['/export', 'SC-87'], ['/resume', 'SC-104'], ['/model', 'SC-23'], ['/context', 'SC-88'], ['/rewind', 'SC-22']]
      .flatMap(([text, id]) => [...SEND(text), SCREEN(id), NOT_SENT, ['press', 'Escape'], ['adv', 200]]),
    ...SEND('/diff'), ['assert', 'Changes opened', () => !!document.querySelector('[data-screen="SC-62"]') || location.hash], NOT_SENT]),
  C('PC-15', A, 'US-226: /config shows each settings file read only: names and plain values, "Set, not shown" for one that can hold a secret, and never its text (TP, TN); a file that cannot be read says so; no files says so', ['US-226'], ['SC-107'], 'N', [
    chat(IDLE), ...SEND('/config'), SCREEN('SC-107'), MODAL('titled /config, read only', '/config[\\s\\S]*Read only'), ['see', 'User settings'], ['see', 'Project settings'], ['see', 'effortLevel'],
    ['assert', 'env and apiKeyHelper are named and not shown', () => { const rows = Array.from(document.querySelectorAll('[data-screen="SC-107"] .chat14-row')).map((r) => r.innerText.replace(/\s+/g, ' ')); return (rows.includes('env Set, not shown') && rows.includes('apiKeyHelper Set, not shown') && rows.includes('model sonnet')) || rows.join(' | '); }],
    ['press', 'Escape'], ['do', 'one file cannot be read', (Fam) => { Fam.store.update('ui.agentConfig.c-studio', (c) => Object.assign({}, c, { settingsFiles: [{ scope: 'project' }] })); }],
    ...SEND('/settings'), MODAL('it says the file cannot be read', 'This file cannot be read'), ['press', 'Escape'],
    ['do', 'there are no files', (Fam) => { Fam.store.update('ui.agentConfig.c-studio', (c) => Object.assign({}, c, { settingsFiles: [] })); }], ...SEND('/config'), MODAL('it says there are none', 'No settings files yet')]),
  C('PC-16', A, 'US-226: /autocompact shows the window and saves a tapped size through "Saving..." to "Saved" (TP); a failed write says "Could not save." and keeps the old one, and offline the sizes are off with the reason (TN)', ['US-226'], ['SC-107'], 'N', [
    chat(IDLE), ...SEND('/autocompact'), SCREEN('SC-107'), ['see', '310k of 1M tokens'],
    ['assert', 'Auto is the current one', () => document.querySelector('.sc107-size[aria-pressed="true"]').textContent === 'Auto' || 'other'],
    ['tap', '=200k'], ['see', 'Saving...'], ['adv', 700], ['see', 'Saved'],
    ['assert', '200k is marked, alone, and stored', (Fam) => { const on = Array.from(document.querySelectorAll('.sc107-size[aria-pressed="true"]')).map((b) => b.textContent).join(); return (on === '200k' && Fam.store.get('ui.agentConfig.c-studio').autoCompactWindow === 200000) || on; }],
    ['do', 'the next write fails', (Fam) => { Fam.store.set('ui.forceState', 'error'); }], ['tap', '=1M'], ['adv', 700], ['see', 'Could not save.'],
    ['assert', 'still 200k', () => document.querySelector('.sc107-size[aria-pressed="true"]').textContent === '200k' || 'changed'],
    ['do', 'the computer is not connected', (Fam) => { Fam.store.set('ui.forceState', 'auto'); Fam.store.patchById('computers', 'c-studio', { status: 'unreachable' }); }], ['adv', 100], ['see', 'Needs a connection to Studio desktop.'],
    ['assert', 'every size is off', () => Array.from(document.querySelectorAll('.sc107-size')).every((b) => b.disabled) || 'on'], NOT_SENT]),
  C('PC-17', A, 'US-226: a command that only the terminal has says why, then opens it on "Open Terminal" (TP); /copy says where the copy buttons are; nothing offers a sign-in', ['US-226', 'US-041'], ['SC-107', 'SC-16'], 'N', [
    chat(IDLE), ...SEND('/copy'), MODAL('the copy buttons', 'copy button under a reply'), ['press', 'Escape'],
    ...SEND('/login'), MODAL('why', 'happen in the CLI itself'), ['notsee', 'Sign in'], ['notsee', 'Log in'], ['press', 'Escape'],
    ...SEND('/theme'), MODAL('why', 'how the terminal looks'), NOT_SENT, ['tap', '=Open Terminal'], ['adv', 300],
    ['assert', 'the terminal is open and the dialog is gone', (Fam, a, X) => (/\/terminal/.test(location.hash) && !document.querySelector('[data-screen="SC-107"]')) || location.hash]]),
  C('PC-18', A, 'US-226: what is sent as before: an argument, a command the table does not know, a skill or project command, text around it, a file attached (TN); a new chat that has not started says so', ['US-226', 'US-027'], ['SC-15', 'SC-107'], 'N', [
    chat(IDLE),
    ['assert', 'the table', (Fam) => {
      const { bare, kindOf } = Fam.lib.chat.commands; const yes = ['/config', ' /mcp \n', '/add-dir', '/undo', '/theme']; const no = ['/config x', '/autocompact 200k', '/nope', 'config', '/', '//mcp', '/MCP', '/mcp /hooks', 'see /mcp', '', '/release-notes', '/lint-fix', '/compact', '/clear', '/constructor', '/__proto__'];
      const bad = yes.filter((t) => !bare(t)).concat(no.filter((t) => bare(t)));
      return (bad.length === 0 && kindOf('/release-notes') === '' && kindOf('/theme') === 'terminal' && kindOf('hooks') === 'here') || bad.join(' | ');
    }],
    ...SEND('/autocompact 200k'), ['adv', 900], ['assert', 'it was sent as typed', (Fam) => Fam.store.get('transcripts.s05').some((e) => e.type === 'user' && e.text === '/autocompact 200k') || 'not sent'],
    ['do', 'the turn ends; a file is attached', (Fam) => { Fam.lib.chat.turns.interrupt('s05'); Fam.store.set('ui.context.s05', [{ id: 'f1', path: 'src/app.ts' }]); }], ['adv', 300], ...SEND('/config'), ['adv', 900],
    ['assert', 'with the file it is a message', (Fam) => Fam.store.get('transcripts.s05').some((e) => e.type === 'user' && /^\/config\n@src\/app\.ts/.test(e.text)) || 'not sent'],
    ['do', 'the turn ends; the session starts again', (Fam) => { Fam.lib.chat.turns.interrupt('s05'); Fam.store.patchById('sessions', 's05', { starting: true }); }], ['adv', 300],
    ['do', 'open /export while it starts', (Fam) => { Fam.lib.chat.commands.open('export', 's05', (screen, params) => Fam.ui.open(screen, params)); }], MODAL('it says the chat has not started', 'has not started yet')]),
  C('PC-19', A, 'US-226: the "/" list marks what opens here and what belongs to the terminal; a tap on one opens it over the menu, and Back returns to the menu', ['US-226', 'US-032'], ['SC-22', 'SC-107'], 'N', [
    chat(IDLE), ['tap', 'Commands'], ['type', 'field:Search commands', '/'],
    ['assert', 'the marks', (Fam, a, X) => { const row = (n) => Array.from(X.modalRoot().querySelectorAll('button')).find((b) => X.norm(b.innerText).startsWith(n + ' ')); const of = (n) => X.norm(row(n).innerText); return (/Opens here$/.test(of('/config')) && /Terminal$/.test(of('/theme')) && /Terminal$/.test(of('/cd')) && /Skill$/.test(of('/release-notes')) && /Built-in$/.test(of('/compact'))) || [of('/config'), of('/theme'), of('/cd')].join(' | '); }],
    ['type', 'field:Search commands', '/config'], ['tap', '/^\\/config/'], MODAL('the view opened', 'Read only'), ['tap', 'Back to commands'], V('field:Search commands'), NOT_SENT]),

  // ---------------------------------------------------------------- rewind (US-160, US-139)
  C('PC-20', A, 'US-139, DEC-191: the Rewind list holds every message: 120 come 50 at a time, a search looks through all of them, and picking the oldest asks about it', ['US-139', 'US-160'], ['SC-22'], 'N', [
    chat(IDLE), PUT('s05', Array.from({ length: 120 }, (_, i) => YOU('prompt number ' + (i + 1)))), ...SEND('/rewind'),
    ['assert', '50 messages, newest first, and the button for more', (Fam, a, X) => { const rows = Array.from(X.modalRoot().querySelectorAll('button')).map((b) => X.norm(b.innerText)).filter((t) => /^prompt number/.test(t)); return (rows.length === 50 && rows[0].startsWith('prompt number 120') && X.sees('Show 50 more') && X.sees('70 older')) || rows.length; }],
    ['tap', 'Show 50 more'],
    ['assert', '100, and the first new one has the focus', (Fam, a, X) => { const rows = Array.from(X.modalRoot().querySelectorAll('button')).filter((b) => /^prompt number/.test(X.norm(b.innerText))); return (rows.length === 100 && document.activeElement === rows[50]) || rows.length + ' ' + X.norm(document.activeElement.innerText); }],
    ['tap', 'Show 20 more'], ['notsee', '/Show \\d+ more/'],
    ['tap', 'Back to commands'], ['type', 'field:Search commands', 'rewind'], ['tap', '/^Rewind/'], ['see', 'Show 50 more'], ['type', 'field:Search commands', 'number 100'], ['tap', 'prompt number 100'],
    MODAL('the question names it and what goes with it', 'prompt number 100[\\s\\S]*20 later messages of yours')]),
  C('PC-21', A, 'US-160: the rewind question asks what to restore, "Conversation only" first; with no file changed the two code choices are off with the reason (TN)', ['US-160', 'US-139'], ['SC-15'], 'N', [
    chat(IDLE), PUT('s05', [YOU('first'), AI('one'), YOU('second'), AI('two')]), ['do', 'ask about the first message', (Fam) => { Fam.lib.chat.messageMenu.rewind({ sessionId: 's05', entry: Fam.store.get('transcripts.s05')[0], prefill: (t) => { window.__pre = t; } }); }],
    ['focus', 'Cancel'], ['see', 'What to restore'], ['see', 'No file was changed from this message on.'], ['see', 'one later message of yours among them'],
    ['assert', 'one choice is on, and chosen', (Fam, a, X) => { const r = Array.from(X.modalRoot().querySelectorAll('input[type=radio]')); return (r.map((x) => [x.checked, x.disabled].join('')).join() === 'truefalse,falsetrue,falsetrue') || r.length; }],
    ['tap', '=Rewind'], ['see', 'Rewinding...'], ['adv', 700], ['notsee', 'What to restore'],
    ['assert', 'both turns are rewound and the message is back', (Fam) => { const l = Fam.store.get('transcripts.s05'); return (l.slice(0, 4).every((e) => e.rewound) && window.__pre === 'first') || JSON.stringify(l.slice(0, 4)); }]]),
  C('PC-22', A, 'US-160: with a changed file "Code and conversation" restores both, "Code only" leaves the conversation and the box alone; the note says what is not undone (TP)', ['US-160'], ['SC-15'], 'P', [
    chat(IDLE),
    ['do', 'a turn that edited a file', (Fam) => { Fam.store.set('transcripts.s05', [{ id: 'u1', type: 'user', ts: 1, text: 'change it' }, { id: 't1', type: 'tool', ts: 2, tool: 'Edit', input: { path: 'src/app.ts', oldText: 'a', newText: 'b' }, status: 'ok' }]); window.__ask = () => { window.__pre = null; Fam.lib.chat.messageMenu.rewind({ sessionId: 's05', entry: Fam.store.get('transcripts.s05')[0], prefill: (t) => { window.__pre = t; } }); }; window.__ask(); }],
    ['see', 'Changes made by shell commands are not undone'], CHOOSE('code'), ['tap', '=Rewind'], ['adv', 700], ['see', 'The files are as they were before "change it". The conversation is unchanged.'],
    ['assert', 'nothing rewound, nothing in the box', (Fam) => (!Fam.store.get('transcripts.s05').some((e) => e.rewound) && window.__pre === null) || 'changed'],
    ['do', 'ask again', () => window.__ask()], CHOOSE('both'), ['tap', '=Rewind'], ['adv', 700], ['see', 'The files are as they were before it.'],
    ['assert', 'rewound, and the message is back', (Fam) => (Fam.store.get('transcripts.s05')[0].rewound === true && window.__pre === 'change it') || 'not rewound']]),
  C('PC-23', A, 'US-160: no rewind while a turn runs, a card waits, the computer is away or the start fails: the reason and "Open Terminal", nothing changed (TN); the message menu says "Stop the turn first"', ['US-160'], ['SC-15'], 'N', [
    chat(BUSY), ['tap', 'Message actions'],
    ['assert', 'Rewind and Edit are off with the reason, Fork and Copy on', (Fam, a, X) => { const m = X.modalRoot() || document.querySelector('[role=menu]'); const b = (n) => Array.from(m.querySelectorAll('[role=menuitem],button')).find((e) => X.norm(e.innerText).startsWith(n)); const off = (n) => b(n).disabled || b(n).getAttribute('aria-disabled') === 'true'; return (off('Rewind') && off('Edit') && !off('Fork') && !off('Copy') && /Stop the turn first/.test(m.innerText + m.innerHTML)) || m.innerText; }], ['press', 'Escape'],
    ['do', 'ask from /rewind instead', (Fam) => { window.__n = JSON.stringify(Fam.store.get('transcripts.s01').map((e) => e.rewound)); window.__ask = (sid) => Fam.lib.chat.messageMenu.rewind({ sessionId: sid, entry: Fam.store.get('transcripts.' + sid).find((e) => e.type === 'user'), prefill() {} }); window.__ask('s01'); }],
    MODAL('busy', 'Stop the turn first\\. A rewind needs an idle session'), ['notsee', 'What to restore'], ['tap', '=Close'],
    ['do', 'a card waits', () => window.__ask('s02')], MODAL('waiting', 'waits for your answer'), ['tap', '=Close'],
    ['do', 'the computer is away', (Fam) => { Fam.store.set('ui.forceState', 'offline'); window.__ask('s05'); }], MODAL('offline', 'Needs a connection to Studio desktop'), ['tap', '=Close'],
    ['do', 'the start fails', (Fam) => { Fam.store.set('ui.forceState', 'error'); window.__ask('s05'); }], ['tap', '=Rewind'], ['adv', 700], MODAL('failed', 'could not be started\\. Nothing was changed'), V('Open Terminal'), ['tap', '=Close'],
    ['assert', 'no transcript changed', (Fam) => (JSON.stringify(Fam.store.get('transcripts.s01').map((e) => e.rewound)) === window.__n && !Fam.store.get('transcripts.s05').some((e) => e.rewound)) || 'changed']]),

  // ---------------------------------------------------------------- waiting calls, trust, blank replies (DEC-193)
  C('PC-24', A, 'DEC-193: the call of an open card is a row "Waiting for permission" with the needs-you mark, open and not running; allowed, it reads as done (TP); a running call of a working session never says so (TN)', ['US-022', 'US-206'], ['SC-15'], 'N', [
    chat(BUSY), ['notsee', 'Waiting for permission'], chat(WAITS), ['script', 'IS-29'], ['see', 'Waiting to run 1 call'], ['see', 'Waiting for permission'],
    ['assert', 'the row, its name and its mark', (Fam) => {
      const row = document.querySelector('.fam-tx-tool[data-status="waiting"]'); if (!row) return 'no row';
      const dot = getComputedStyle(row.querySelector('.fam-tx-dot')).backgroundColor; const probe = document.createElement('i'); probe.style.color = 'var(--fam-status-input)'; row.append(probe); const want = getComputedStyle(probe).color; probe.remove();
      return (dot === want && /Waiting for permission$/.test(row.querySelector('button').getAttribute('aria-label')) && !document.querySelector('[data-screen="SC-15"] .fam-tx-tool[data-status="running"]')) || [dot, want, row.querySelector('button').getAttribute('aria-label')].join(' ');
    }],
    ['do', 'the card is allowed', (Fam) => { Fam.biometric.mode = 'success'; Fam.lib.chat.cards.allow('k-perm-1'); }], ['adv', 3000], ['notsee', 'Waiting for permission'],
    ['assert', 'the call is done', (Fam) => Fam.store.get('transcripts.s02').find((e) => e.id === 'is29-call').status === 'ok' || 'not ok']]),
  C('PC-25', A, 'DEC-193: two calls, one done and one waiting: the header sums up the done one and says "1 waiting"; a question reads "Waiting for your answer"; Focus view keeps the group closed (TP, TN)', ['US-022', 'US-217'], ['SC-15'], 'P', [
    chat(WAITS), ['do', 'a read and an open question', (Fam) => { Fam.store.set('transcripts.s02', [{ id: 'u', type: 'user', ts: 1, text: 'go' }, { id: 'a', type: 'tool', ts: 2, tool: 'Read', input: { path: 'src/app.ts' }, output: '3 lines', status: 'ok' }, { id: 'b', type: 'tool', ts: 3, tool: 'AskUserQuestion', input: { question: 'Which?' }, status: 'running' }]); }],
    ['see', 'Read a file'], ['see', '1 waiting'], ['see', 'Waiting for your answer'], ['do', 'Focus view on', (Fam) => Fam.store.set('ui.focusView', true)], ['notsee', 'Waiting for your answer'], ['see', '1 waiting']]),
  C('PC-26', A, 'DEC-193: a side question in a folder that is not trusted yet asks nothing: the reason, the question kept in the box, "Open Terminal" to the computer\'s own question; once trusted it can be asked (TP); another folder is not affected (TN)', ['US-151'], ['SC-99', 'SC-13'], 'N', [
    chat('Refactor parser'), ['type', 'field:Message', '/btw which file?'], ['tap', '=Send'], ['see', 'Side questions need a trusted folder.'], ['adv', 2000],
    ['assert', 'nothing was asked, the question is in the box, Ask is off', (Fam) => { const i = document.querySelector('.sc99__input'); return ((Fam.store.get('ui.btw.s07') || []).length === 0 && i.value === 'which file?' && i.disabled && document.querySelector('[data-screen="SC-99"] [aria-label="Ask"]').disabled) || 'asked'; }],
    ['assert', 'a direct ask is refused too', (Fam) => { const r = Fam.lib.chat.sideQuestion.ask('s07', 'x'); return (r.ok === false && r.reason === 'untrusted' && !(Fam.store.get('ui.btw.s07') || []).length) || JSON.stringify(r); }],
    ['tap', 'Open Terminal'], ['see', 'Trust this folder'], ['tap', 'Open Terminal'], ['do', 'the computer reports the answer', (Fam) => { Fam.bus.emit('chat:terminal:dialog-answered', { kind: 'trust', accepted: true }); }], ['adv', 300],
    ['assert', 'the dialog is back with the question', () => { const i = document.querySelector('.sc99__input'); return (!!i && i.value === 'which file?' && !i.disabled) || 'no dialog'; }], ['tap', '=Ask'], ['adv', 2000], ['see', 'Not saved in it.'],
    ['press', 'Escape'], ['assert', 'a folder that needs no question is open to ask', (Fam) => Fam.lib.chat.sideQuestion.availability('s05').ok || 'refused'],
    ['assert', 'only a folder known to be trusted is: an empty, unknown, nested or differently written path is not (TP); the known one with a slash more is (TN); a folder only added, picked or listed as a project is not (TP)', (Fam) => {
      const { store } = Fam; const ask = Fam.lib.chat.sideQuestion; const known = store.get('sessions').find((s) => s.id === 's05').cwd; const out = {};
      const computer = store.get('sessions').find((s) => s.id === 's05').computerId;
      const seeded = Object.assign({}, store.get('trust.folders')); delete seeded[computer + ':/home/dev/labs/kite-cli']; store.set('trust.folders', seeded);
      ['', undefined, '~', '/', '/home/dev/labs//kite-cli', '/home/dev/labs/kite-cli/', '/home/dev/labs/../labs/kite-cli', '/home/dev/labs/kite-cli/src', known + 'x', known + '/../other', '/never/opened'].forEach((cwd) => { store.patchById('sessions', 's05', { cwd }); const r = ask.ask('s05', 'x'); if (r.ok || r.reason !== 'untrusted') out[String(cwd)] = r; });
      const open = [known, known + '/', known.replace('/home/', '//home//')].map((cwd) => { store.patchById('sessions', 's05', { cwd }); return ask.availability('s05').ok; });
      // Adding, picking or making a folder current is not trust; only the CLI's own report or the person's answer to its question is.
      const folder = '/home/dev/never-asked'; const S = Fam.lib.sessions; const project = S.ensureProject(computer, folder); S.setCurrentProject(project.id); store.patchById('sessions', 's05', { cwd: folder }); const added = ask.availability('s05').ok;
      store.set('trust.folders', {}); store.patchById('sessions', 's05', { cwd: known }); const listed = ask.availability('s05').ok; store.set('trust.folders', { [computer + ':' + known]: 'no' }); const word = ask.availability('s05').ok;
      store.set('trust.folders', seeded); S.trustFolder(computer, folder); store.patchById('sessions', 's05', { cwd: folder }); const answered = ask.availability('s05').ok; store.set('trust.folders', seeded);
      return (!Object.keys(out).length && open.every(Boolean) && !added && !listed && !word && answered) || JSON.stringify([out, open, { added, listed, word, answered }]);
    }]]),
  C('PC-27', A, 'DEC-193: a reply or a message with nothing to show draws nothing (the corpus case a-blank-reply-text-draws-nothing) (TP); a reply being written, a message with a picture and a reply after a blank one are drawn (TN)', ['US-188'], ['SC-15'], 'P', [
    chat(IDLE), PUT('s05', [YOU('go'), AI(''), AI(' \n\t'), YOU('  '), AI('Done.'), AI('')]),
    ['assert', 'two items, and the response row is on the last one that is drawn', () => { const items = Array.from(document.querySelectorAll('[data-screen="SC-15"] .fam-tx-item')); return (items.length === 2 && !!items[1].querySelector('.fam-tx-resp')) || items.map((i) => i.dataset.type).join(); }],
    ['do', 'a reply being written, and a message that is only a picture', (Fam) => { Fam.store.append('transcripts.s05', { id: 'w', type: 'assistant', ts: 1, text: '', streaming: true }); Fam.store.append('transcripts.s05', { id: 'p', type: 'user', ts: 1, text: '', attachments: [{ name: 'a.png' }] }); }],
    ['assert', 'both are drawn', () => document.querySelectorAll('[data-screen="SC-15"] .fam-tx-item').length === 4 || document.querySelectorAll('[data-screen="SC-15"] .fam-tx-item').length]]),
];
