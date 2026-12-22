(function (Fam) {
  'use strict';
  // SC-100 Diagram viewer: a diagram, picture, table or formula of a reply full screen (a tap, Enter or the full screen button of its box in
  // chat, or of a Mermaid block in the Markdown viewer). It is drawn again from its source for the app's light or dark look: a picture is
  // fitted to the screen, with pinch, Ctrl or Cmd + wheel, drag and the + - 0 keys inside its own box; a table or formula scrolls. The bar
  // has zoom out, zoom in, fit and Close (Close only when there is nothing to zoom). Not a route; Fam.ui.open('SC-100', {source, format?, title?}).
  const h = Fam.h;
  const SAMPLE = 'graph LR\n  A[Phone] --> B[SSH]\n  B --> C[Computer]';
  const ICON_PX = 20;
  const ERROR_MAX_CHARS = 140;

  Fam.registerScreen('SC-100', {
    title: 'Diagram',
    module: 'files',
    kind: 'overlay',
    render(ctx, el) {
      const source = String(ctx.params.source || SAMPLE);
      const kind = ctx.params.format || 'mermaid';
      const reply = Fam.lib.system.reply;
      const format = reply.FORMATS[kind];
      const noun = format.noun.charAt(0).toUpperCase() + format.noun.slice(1);
      const title = h('h2', { class: 'sc100-title' }, Fam.text.safe(ctx.params.title || noun));
      const stage = h('div', { class: 'sc100-stage' });
      const status = h('p', { class: 'sc100-status', role: 'status' }, 'Drawing ' + format.noun + '…');
      stage.append(status);
      let zoom = null;
      const zoomButtons = format.zoom ? [
        Fam.ui.iconButton({ icon: 'zoom-out', label: 'Zoom out', size: ICON_PX, onClick: () => zoom && zoom.zoomBy(1 / 1.25) }),
        Fam.ui.iconButton({ icon: 'zoom-in', label: 'Zoom in', size: ICON_PX, onClick: () => zoom && zoom.zoomBy(1.25) }),
        Fam.ui.iconButton({ icon: 'screen-full', label: 'Fit to screen', size: ICON_PX, onClick: () => zoom && zoom.reset() }),
      ] : [];
      const bar = h('header', { class: 'sc100-bar' }, title, zoomButtons, Fam.ui.iconButton({ icon: 'close', label: 'Close', size: ICON_PX, onClick: () => ctx.close() }));
      ctx.body.append(bar, stage);

      function place(out) {
        if (!format.zoom) { Fam.clear(stage).append(h('div', { class: 'sc100-scroll', tabindex: '0', role: 'group', aria: { label: noun } }, out.node)); return; }
        const content = h('div', { class: 'sc100-content' }, out.node);
        const box = h('div', { class: 'sc100-box', tabindex: '0', role: 'img', aria: { label: noun + '. Plus and minus zoom, zero fits, arrow keys pan when zoomed.' } }, content);
        Fam.clear(stage).append(box);
        zoom = Fam.lib.files.mermaid.attachPanZoom(box, content, out, {});
        box.focus({ preventScroll: true });
      }

      let drawnMode = null;
      function draw() {
        drawnMode = Fam.layout.get().theme;
        reply.draw(kind, source, { key: 'sc100' }).then((out) => { if (el.isConnected) place(out); }, (error) => {
          status.textContent = format.error + ': ' + Fam.text.truncate(String((error && error.message) || error).split('\n')[0], ERROR_MAX_CHARS);
          Fam.clear(stage).append(status);
        });
      }
      draw();
      ctx.subscribe('settings.theme', () => { if (drawnMode !== Fam.layout.get().theme) draw(); });
    },
  });
}(window.Fam = window.Fam || {}));
