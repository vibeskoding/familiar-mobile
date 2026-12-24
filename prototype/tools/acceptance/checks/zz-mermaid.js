'use strict';
// Owner item 2026-12-22: ```mermaid blocks in chat and in the Markdown viewer (files-18 in the system-10 box, SC-100). Step functions run in the page.
const { C, V, FILE } = require('../c.js');
const A = 'files';

module.exports = [
  C('F-062-M1', A, 'Mermaid in the Markdown viewer: a valid diagram is drawn as a preview with a Preview | Source switch and Copy; Source shows the highlighted source; nothing is fetched from the network', ['US-062'], ['SC-31'], 'N', [
    FILE('docs/architecture.md'), ['see', 'Architecture'],
    ['assert', 'the block shows the preview (an SVG with two nodes A and B), Preview is the selected switch, the box is focusable with a name', () => {
      const m = document.querySelector('.fam-pv--mermaid'); if (!m || m.dataset.state !== 'preview') return 'state: ' + (m && m.dataset.state);
      const box = m.querySelector('.fam-pv__box'); const svg = box && box.querySelector('svg');
      const labels = svg ? Array.from(svg.querySelectorAll('text')).map((t) => t.textContent.trim()).sort().join(',') : '';
      const sel = m.querySelector('.fam-segmented__item.is-selected');
      return (labels === 'A,B' && sel && sel.textContent === 'Preview' && box.tabIndex === 0 && /^Diagram/.test(box.getAttribute('aria-label')) && m.dataset.mode === 'preview') || [labels, sel && sel.textContent].join('|');
    }],
    ['assert', 'the renderer came from the app folder: every resource the page loaded is a file: URL', () => {
      const bad = performance.getEntriesByType('resource').map((r) => r.name).filter((n) => !n.startsWith('file:') && !n.startsWith('data:'));
      return (typeof window.mermaid === 'object' && bad.length === 0) || 'non-file resources: ' + bad.join(', ');
    }],
    ['tap', 'Diagram source'], ['see', 'graph LR'],
    ['assert', 'Source mode hides the preview and shows the code block; the switch moved', () => { const m = document.querySelector('.fam-pv--mermaid'); return (m.dataset.mode === 'source' && m.querySelector('.fam-pv__preview').hidden && !m.querySelector('.fam-pv__source').hidden) || 'mode ' + m.dataset.mode; }],
    ['do', 'stub the clipboard and press Copy', () => { window.__copied = null; Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: (t) => { window.__copied = t; return Promise.resolve(); } } }); document.querySelector('.fam-pv__copy').click(); }],
    ['assert', 'Copy put the diagram source, not the picture, on the clipboard', () => window.__copied === 'graph LR; A-->B;' || 'copied: ' + JSON.stringify(window.__copied)]]),
  C('F-062-M2', A, 'Mermaid in chat: an invalid diagram shows Source with a one-line inline error (no preview), a valid one draws, a block of another language is untouched', ['US-062'], ['SC-15', 'SC-31'], 'P', [
    ['do', 'render two fenced blocks through the chat Markdown renderer', (Fam) => {
      const host = document.createElement('div'); host.id = 'mmd-host'; host.style.cssText = 'position:fixed;top:60px;left:0;width:340px;z-index:5;background:var(--fam-surface)';
      host.append(Fam.lib.chat.renderMarkdown('```mermaid\ngraph LR\n  A -->\n```\n\n```mermaid\nflowchart TD\n  X[Start] --> Y[End]\n```\n\n```js\nconst a = 1;\n```'));
      document.querySelector('.fam-app').append(host);
    }],
    ['assert', 'the invalid block is in the error state, Source is selected, the error is one line starting "Diagram error:", the preview is hidden', () => {
      const m = document.querySelectorAll('#mmd-host .fam-pv--mermaid')[0]; if (!m || m.dataset.state !== 'error') return 'state: ' + (m && m.dataset.state);
      const err = m.querySelector('.fam-pv__error'); const sel = m.querySelector('.fam-segmented__item.is-selected');
      return (!err.hidden && /^Diagram error: /.test(err.textContent) && !err.textContent.includes('\n') && err.textContent.length <= 160 && sel.textContent === 'Source' && m.querySelector('.fam-pv__preview').hidden && !m.querySelector('.fam-pv__source').hidden) || err.textContent;
    }],
    ['assert', 'the valid block draws with X and Y, the js block is a plain code block (negative)', () => {
      const all = document.querySelectorAll('#mmd-host .fam-pv--mermaid'); const ok = all[1]; if (all.length !== 2) return 'mermaid blocks: ' + all.length;
      if (ok.dataset.state !== 'preview') return 'state: ' + ok.dataset.state;
      const labels = Array.from(ok.querySelectorAll('svg text')).map((t) => t.textContent.trim()).sort().join(',');
      const js = document.querySelector('#mmd-host > .fam-tx-code:not(.fam-tx-code-bare)');
      return ((labels === 'End,Start' || labels === 'Start,End') && !!js && !js.closest('.fam-pv--mermaid')) || labels + ' js:' + !!js;
    }]]),
  C('F-062-M3', A, 'Mermaid asks before a long drawing: more than 200 nodes, or a source that took more than 500 ms before, shows "Show preview" and draws nothing until it is pressed; 200 nodes is not gated', ['US-062'], ['SC-31'], 'P', [
    ['do', 'mount a 250-node, a 200-node and a known-slow block', (Fam) => {
      const chain = (n) => 'graph LR\n' + Array.from({ length: n - 1 }, (_, i) => '  N' + i + ' --> N' + (i + 1)).join('\n');
      const host = document.createElement('div'); host.id = 'mmd-gate'; host.style.cssText = 'position:fixed;top:60px;left:0;width:340px;z-index:5;background:var(--fam-surface)';
      const slow = 'graph LR\n  S1 --> S2';
      Fam.lib.files.mermaid.markSlow(slow);
      host.append(Fam.lib.files.mermaid.block(chain(250)), Fam.lib.files.mermaid.block(chain(200)), Fam.lib.files.mermaid.block(slow));
      document.querySelector('.fam-app').append(host);
    }],
    ['assert', '250 nodes and the slow source are gated with a Show preview button and no svg; the 200-node block is not gated (boundary)', () => {
      const [big, edge, slow] = Array.from(document.querySelectorAll('#mmd-gate .fam-pv--mermaid'));
      const gated = (m) => m.dataset.state === 'gated' && !!m.querySelector('.fam-pv__gate button') && !m.querySelector('.fam-pv__box svg') && /Show preview/.test(m.querySelector('.fam-pv__gate').textContent);
      if (!gated(big)) return 'big: ' + big.dataset.state;
      if (!gated(slow)) return 'slow: ' + slow.dataset.state;
      return (edge.dataset.state !== 'gated' && edge.dataset.state !== 'error') || 'the 200-node block was gated: ' + edge.dataset.state;
    }],
    ['do', 'press Show preview on the slow block', () => { const slow = Array.from(document.querySelectorAll('#mmd-gate .fam-pv--mermaid'))[2]; slow.querySelector('.fam-pv__gate button').click(); }],
    ['assert', 'the slow block now draws', () => { const slow = Array.from(document.querySelectorAll('#mmd-gate .fam-pv--mermaid'))[2]; return (slow.dataset.state === 'preview' && !!slow.querySelector('.fam-pv__box svg')) || slow.dataset.state; }]]),
  C('F-062-M4', A, 'Mermaid zoom and pan stay inside the box: plain wheel is left to the page, Ctrl+wheel and keys zoom, Enter opens the full-screen viewer with zoom, fit and Close; dark mode redraws', ['US-062'], ['SC-31', 'SC-100'], 'N', [
    FILE('docs/architecture.md'), ['see', 'Architecture'],
    ['assert', 'a plain wheel is not captured (page scroll keeps working); Ctrl+wheel is captured and zooms in; 0 fits again', () => {
      const m = document.querySelector('.fam-pv--mermaid[data-state="preview"]'); if (!m) return 'no preview';
      const box = m.querySelector('.fam-pv__box');
      const plain = new WheelEvent('wheel', { deltaY: 100, cancelable: true, bubbles: true }); box.dispatchEvent(plain);
      const ctrl = new WheelEvent('wheel', { deltaY: -400, ctrlKey: true, cancelable: true, bubbles: true }); box.dispatchEvent(ctrl);
      const zoomed = Number(box.dataset.zoom);
      box.dispatchEvent(new KeyboardEvent('keydown', { key: '0', bubbles: true }));
      return (!plain.defaultPrevented && ctrl.defaultPrevented && zoomed > 1 && Number(box.dataset.zoom) === 1) || [plain.defaultPrevented, ctrl.defaultPrevented, zoomed, box.dataset.zoom].join(' ');
    }],
    ['assert', 'the zoom is capped at 8x and never goes below fit', () => {
      const box = document.querySelector('.fam-pv__box');
      for (let i = 0; i < 30; i += 1) box.dispatchEvent(new KeyboardEvent('keydown', { key: '+', bubbles: true }));
      const top = Number(box.dataset.zoom);
      for (let i = 0; i < 60; i += 1) box.dispatchEvent(new KeyboardEvent('keydown', { key: '-', bubbles: true }));
      return (top === 8 && Number(box.dataset.zoom) === 1) || top + ' ' + box.dataset.zoom;
    }],
    ['do', 'press Enter on the preview', () => { document.querySelector('.fam-pv__box').dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true })); }],
    V('Fit to screen'), V('Zoom in'), ['tap', 'Zoom in'],
    ['assert', 'the full-screen viewer drew the diagram and zoomed in one step; the bar has zoom out, zoom in, fit and Close only', () => {
      const root = document.querySelector('[data-screen="SC-100"]'); const box = root && root.querySelector('.sc100-box');
      if (!box || !box.querySelector('svg')) return 'no diagram in the viewer';
      const names = Array.from(root.querySelectorAll('.sc100-bar button')).map((b) => b.getAttribute('aria-label'));
      return (Number(box.dataset.zoom) > 1 && JSON.stringify(names) === JSON.stringify(['Zoom out', 'Zoom in', 'Fit to screen', 'Close'])) || names.join('|') + ' ' + box.dataset.zoom;
    }],
    ['tap', 'Close'], ['assert', 'the viewer is gone', () => !document.querySelector('[data-screen="SC-100"]') || 'still open'],
    ['do', 'note the light fill of a node, then switch the app to dark', (Fam) => { window.__lightFill = getComputedStyle(document.querySelector('.fam-pv--mermaid .fam-pv__box svg g.node rect')).fill; Fam.store.set('settings.theme', 'dark'); }],
    ['assert', 'the preview was drawn again for dark: the node boxes are no longer the light fill', (Fam) => {
      const svg = document.querySelector('.fam-pv--mermaid .fam-pv__box svg'); if (!svg) return 'no svg';
      const fill = getComputedStyle(svg.querySelector('g.node rect')).fill;
      return fill !== window.__lightFill || 'still ' + fill;
    }]]),
];
