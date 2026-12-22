(function (Fam) {
  'use strict';
  // SC-100 Diagram viewer: a ```mermaid diagram full screen (opened by a tap or Enter on the preview of a block in chat or in the Markdown viewer).
  // The diagram is drawn again from its source for the app's light or dark look, fitted to the screen, with pinch, Ctrl or Cmd + wheel, drag and the
  // + - 0 keys inside its own box only; the bar has zoom out, zoom in, fit and Close. Not a route; Fam.ui.open('SC-100', {source, title?}).
  const h = Fam.h;
  const SAMPLE = 'graph LR\n  A[Phone] --> B[SSH]\n  B --> C[Computer]';
  const ICON_PX = 20;

  Fam.registerScreen('SC-100', {
    title: 'Diagram',
    module: 'files',
    kind: 'overlay',
    render(ctx, el) {
      const source = String(ctx.params.source || SAMPLE);
      const lib = Fam.lib.files.mermaid;
      const title = h('h2', { class: 'sc100-title' }, Fam.text.safe(ctx.params.title || 'Diagram'));
      const stage = h('div', { class: 'sc100-stage' });
      const status = h('p', { class: 'sc100-status', role: 'status' }, 'Drawing diagram\u2026');
      stage.append(status);
      let zoom = null;
      const bar = h('header', { class: 'sc100-bar' }, title,
        Fam.ui.iconButton({ icon: 'zoom-out', label: 'Zoom out', size: ICON_PX, onClick: () => zoom && zoom.zoomBy(1 / 1.25) }),
        Fam.ui.iconButton({ icon: 'zoom-in', label: 'Zoom in', size: ICON_PX, onClick: () => zoom && zoom.zoomBy(1.25) }),
        Fam.ui.iconButton({ icon: 'screen-full', label: 'Fit to screen', size: ICON_PX, onClick: () => zoom && zoom.reset() }),
        Fam.ui.iconButton({ icon: 'close', label: 'Close', size: ICON_PX, onClick: () => ctx.close() }));
      ctx.body.append(bar, stage);

      let drawnMode = null;
      function draw() {
        const mode = Fam.layout.get().theme;
        drawnMode = mode;
        lib.render(source).then((out) => {
          if (!el.isConnected) return;
          const content = h('div', { class: 'sc100-content' }, out.svg);
          const box = h('div', { class: 'sc100-box', tabindex: '0', role: 'img', aria: { label: 'Diagram. Plus and minus zoom, zero fits, arrow keys pan when zoomed.' } }, content);
          Fam.clear(stage).append(box);
          zoom = lib.attachPanZoom(box, content, out, {});
          box.focus({ preventScroll: true });
        }, (error) => { status.textContent = 'Diagram error: ' + Fam.text.truncate(String(error && error.message || error).split('\n')[0], 140); });
      }
      draw();
      ctx.subscribe('settings.theme', () => { if (drawnMode !== Fam.layout.get().theme) draw(); });
    },
  });
}(window.Fam = window.Fam || {}));
