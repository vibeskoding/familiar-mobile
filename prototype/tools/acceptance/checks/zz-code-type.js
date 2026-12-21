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
  C('F-CODE-T1', 'files', 'Code type: chat code block, tool-call snippet and preview, command blocks, diff, inline code chip and path chip are 0.85-0.90 of the body x-height and at most 0.80 of its line pitch (measured)', ['US-062'], ['SC-15'], PRESETS, [
    DEFINE,
    ['do', 'build the chat surfaces: a fenced code block, an approval command, a tool-call snippet and preview, a diff, an inline chip and a path chip', (Fam) => {
      const host = document.createElement('div'); host.id = 'ct-host'; host.className = 'fam-tx-assistant'; host.style.cssText = 'position:absolute;top:80px;left:0;width:320px;z-index:5;background:var(--fam-surface)';
      host.append(Fam.lib.chat.renderMarkdown('Run `npm test` first.\n\n```js\nconst a = 1;\n```'));
      const detail = document.createElement('div'); detail.className = 'fam-tx-tdetail'; detail.append(Fam.lib.chat.renderCode('{"path": "src/app.ts"}', { lang: 'json', bare: true }), Fam.lib.chat.renderCode('npm run build', { lang: 'sh', bare: true }));
      const preview = document.createElement('span'); preview.className = 'fam-tx-preview'; preview.textContent = 'rm -rf ./build'; detail.append(preview);
      const cmd = document.createElement('pre'); cmd.className = 'fam-card__code'; cmd.textContent = 'git push origin main';
      host.append(detail, cmd, Fam.lib.chat.renderDiff('--- a/x\n+++ b/x\n@@ -1 +1 @@\n-const a = 1;\n+const a = 2;', { path: 'src/x.ts' }));
      document.querySelector('.fam-app').append(host);
    }],
    ['assert', 'every chat code surface is inside both bands', (Fam) => {
      const q = (s) => document.querySelector('#ct-host ' + s);
      const body = window.__ct.body();
      const list = [['code block', q('.fam-tx-code .fam-tx-pre')], ['tool snippet', q('.fam-tx-tdetail .fam-tx-pre')], ['command block', q('.fam-tx-tdetail .fam-tx-pre:last-of-type')], ['tool preview', q('.fam-tx-preview')],
        ['card command', q('.fam-card__code')], ['diff', q('.fam-tx-diff')], ['diff line', q('.fam-tx-dtext')], ['path chip', q('.fam-tx-path')]].map(([n, el]) => [n, el, body]);
      const chip = q('.fam-tx-ic'); list.push(['inline chip', chip, chip && window.__ct.inline(chip)]);
      return window.__ct.check(list);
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
