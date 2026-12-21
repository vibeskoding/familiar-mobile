'use strict';
// Owner rule 2026-12-22 (familiar-vscode OD-7): code text looks smaller than body text on every code surface. Measured on the real fonts, not on font-size values:
// the glyph box of "x" (canvas measureText actualBoundingBoxAscent) in the code font at its size against the same in the body font at its size must be 0.85-0.90,
// and the code line pitch (computed line-height) at most 0.80 of the body line pitch. Block surfaces are compared with the chat body text (.fam-tx-assistant); inline
// chips with the text around them. Step functions run in the page, so the helper is defined once with `do` and kept on window.
const { C, FILE } = require('../c.js');

const PRESETS = ['phone', 'fold-book', 'tablet-landscape', 'phone:fs2'];
const DEFINE = ['do', 'define the measuring helper (x-height ratio and line-pitch ratio of a code element against its body reference)', () => {
  const ctx = document.createElement('canvas').getContext('2d');
  const xPx = (cs) => { ctx.font = '200px ' + cs.fontFamily; return (ctx.measureText('x').actualBoundingBoxAscent / 200) * parseFloat(cs.fontSize); };
  const pitch = (el, cs) => (cs.lineHeight === 'normal' ? parseFloat(cs.fontSize) * 1.2 : parseFloat(cs.lineHeight));
  window.__ct = {
    body() { const p = document.createElement('div'); p.className = 'fam-tx-assistant'; p.style.cssText = 'position:absolute;visibility:hidden'; p.textContent = 'x'; document.querySelector('.fam-app').append(p); const cs = getComputedStyle(p); const r = { x: xPx(cs), pitch: pitch(p, cs) }; p.remove(); return r; },
    measure(el, ref) { const cs = getComputedStyle(el); const r = ref || window.__ct.body(); return { x: Math.round((xPx(cs) / r.x) * 1000) / 1000, pitch: Math.round((pitch(el, cs) / r.pitch) * 1000) / 1000 }; },
    inline(el) { const cs = getComputedStyle(el.parentElement); return { x: xPx(cs), pitch: pitch(el.parentElement, cs) }; },
    ok: (m) => m.x >= 0.85 && m.x <= 0.9 && m.pitch <= 0.8,
    check(list) { const bad = list.filter(([, el, ref]) => !el || !window.__ct.ok(window.__ct.measure(el, ref))).map(([n, el, ref]) => n + ' ' + (el ? JSON.stringify(window.__ct.measure(el, ref)) : 'missing')); return bad.length === 0 || bad.join('; '); },
  };
}];

module.exports = [
  C('F-CODE-T1', 'files', 'Code type in the real transcript: code block, tool input, tool preview, command block, approval command, diff, inline chip and path chip against the chat text beside them (0.85-0.90 x-height, pitch at most 0.80), measured', ['US-062'], ['SC-15'], PRESETS, [
    DEFINE,
    ['go', '#/session/{Fix flaky login test}/chat'], ['adv', 1200], ['see', 'The login test fails'],
    ['do', 'append real elements to the live transcript list: a chat paragraph with an inline chip, a fenced block, a tool detail with input, command and preview, an approval command and a diff', (Fam) => {
      const list = Array.from(document.querySelectorAll('.fam-tx-list')).find((l) => l.getBoundingClientRect().width > 0);
      const li = document.createElement('li'); li.id = 'ct-host'; li.className = 'fam-tx-item';
      const text = document.createElement('p'); text.className = 'fam-tx-p'; text.id = 'ct-ref'; text.innerHTML = 'Run <code class="fam-tx-ic">npm test</code> first.';
      const detail = document.createElement('div'); detail.className = 'fam-tx-tdetail'; detail.append(Fam.lib.chat.renderCode('{"path": "src/app.ts"}', { lang: 'json', bare: true }), Fam.lib.chat.renderCode('npm run build', { lang: 'sh', bare: true }));
      const preview = document.createElement('span'); preview.className = 'fam-tx-preview'; preview.textContent = 'rm -rf ./build'; detail.append(preview);
      const field = document.createElement('div'); field.className = 'fam-tx-field'; field.innerHTML = '<button class="fam-tx-path" type="button"><span class="fam-tx-path__text">src/app.ts</span></button>'; detail.append(field);
      const cmd = document.createElement('pre'); cmd.className = 'fam-card__code'; cmd.textContent = 'git push origin main';
      li.append(text, Fam.lib.chat.renderMarkdown('```js\nconst a = 1;\n```'), Fam.lib.chat.renderMarkdown('| name | cmd |\n|---|---|\n| test | `npm test` |'), detail, cmd, Fam.lib.chat.renderDiff('--- a/x\n+++ b/x\n@@ -1 +1 @@\n-const a = 1;\n+const a = 2;', { path: 'src/x.ts' }));
      list.append(li);
    }],
    ['assert', 'the reference is the transcript text (15 px chat text), and every code surface is inside both bands against it', () => {
      const q = (s) => document.querySelector('#ct-host ' + s);
      const refEl = document.getElementById('ct-ref'); if (!refEl.closest('.fam-tx-list')) return 'the reference is not in the transcript';
      const ref = window.__ct.inline(refEl.firstElementChild);
      const list = [['code block', q('.fam-tx-code .fam-tx-pre')], ['tool input', q('.fam-tx-tdetail .fam-tx-pre')], ['command block', q('.fam-tx-tdetail .fam-tx-pre:last-of-type')], ['tool preview', q('.fam-tx-preview')],
        ['card command', q('.fam-card__code')], ['diff', q('.fam-tx-diff')], ['diff line', q('.fam-tx-dtext')], ['inline chip', q('.fam-tx-p .fam-tx-ic')]].map(([n, el]) => [n, el, ref]);
      // Chips are sized from the text they sit in: a path chip in a tool field and in a diff head, and code inside a table cell, against their own parent.
      const beside = [['tool path chip', q('.fam-tx-field .fam-tx-path')], ['diff path chip', q('.fam-tx-diff-head .fam-tx-path')], ['table cell code', q('.fam-tx-table td .fam-tx-ic')]].map(([n, el]) => [n, el, el && window.__ct.inline(el)]);
      return window.__ct.check(list.concat(beside));
    }]]),
  C('F-CODE-T2', 'files', 'Code type: the code viewer, a JSON tree, a Markdown viewer code block and inline code chip, and the editor follow the same bands', ['US-060', 'US-062'], ['SC-31', 'SC-32'], PRESETS, [
    DEFINE, FILE('src/app.ts'), ['see', 'export function main'],
    ['assert', 'the code viewer (and its line numbers) is inside both bands', () => { const el = document.querySelector('.files-lines'); return window.__ct.check([['code viewer', el]]); }],
    FILE('package.json', 'tree'), ['adv', 600],
    ['assert', 'the JSON tree is inside both bands', () => window.__ct.check([['json tree', document.querySelector('.files-tree')]])],
    FILE('README.md'), ['see', 'Atlas web'],
    ['assert', 'the Markdown code block is inside both bands, with the viewer body text as the pitch reference; an inline chip is inside both bands against its paragraph', () => {
      const pre = document.querySelector('.files-md__pre'); const md = document.querySelector('.files-md');
      const p = document.createElement('p'); p.innerHTML = 'Use <code class="files-md__code-inline">npm test</code> now.'; md.append(p); const chip = p.querySelector('code');
      const mdBody = window.__ct.inline(chip);
      const out = window.__ct.check([['markdown code', pre, mdBody], ['markdown inline', chip, mdBody]]); p.remove(); return out;
    }],
    FILE('src/app.ts', 'edit'), ['adv', 600],
    ['assert', 'the editor text is inside both bands', () => { const el = document.querySelector('[data-screen="SC-32"] textarea'); return window.__ct.check([['editor', el]]); }]]),
  C('F-CODE-T3', 'files', 'Code type negative probe: a monospace block at the body size or at 0.6 em fails the bands; 0.84 and 0.91 fail, 0.86 and 0.89 pass (boundaries); a line pitch of 0.81 fails', ['US-062'], ['SC-15'], 'P', [
    DEFINE,
    ['assert', 'the probe rejects what it should and accepts what it should', (Fam) => {
      const host = document.querySelector('.fam-app'); const body = window.__ct.body(); const out = [];
      const probe = (css) => { const el = document.createElement('pre'); el.style.cssText = 'position:absolute;visibility:hidden;margin:0;font-family:var(--fam-font-mono);' + css; el.textContent = 'x'; host.append(el); const m = window.__ct.measure(el, body); el.remove(); return m; };
      const bodyPx = parseFloat(getComputedStyle(document.documentElement).fontSize);
      const monoPx = (ratio) => (100 * ratio) / probe('font-size:100px;line-height:1').x;
      const equal = probe('font-size:' + bodyPx + 'px;line-height:1.5');
      if (window.__ct.ok(equal)) out.push('equal size accepted ' + JSON.stringify(equal));
      if (window.__ct.ok(probe('font-size:' + bodyPx * 0.6 + 'px;line-height:1'))) out.push('0.6 em accepted');
      [[0.84, false], [0.91, false], [0.86, true], [0.89, true]].forEach(([r, want]) => { const m = probe('font-size:' + monoPx(r) + 'px;line-height:1'); if (window.__ct.ok(m) !== want) out.push('x ' + r + ' -> ' + JSON.stringify(m)); });
      const fs = monoPx(0.875);
      if (window.__ct.ok(probe('font-size:' + fs + 'px;line-height:' + body.pitch * 0.81 + 'px'))) out.push('pitch 0.81 accepted');
      if (!window.__ct.ok(probe('font-size:' + fs + 'px;line-height:' + body.pitch * 0.79 + 'px'))) out.push('pitch 0.79 rejected: ' + JSON.stringify(probe('font-size:' + fs + 'px;line-height:' + body.pitch * 0.79 + 'px')));
      return out.length === 0 || out.join('; ');
    }]]),
];
