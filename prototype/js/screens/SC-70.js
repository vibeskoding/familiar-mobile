(function (Fam) {
  'use strict';
  // SC-70 Archive contents: a listing of zip, tar and gz entries (path, size, packed size, encrypted marker). Nothing is
  // extracted. The summary is the status line under the table; the rest is under Details. Params: ownerId, pathB64.
  const h = Fam.h;
  const COMPACT_BELOW_DP = 600; // under this width Packed and Notes give way to a status icon before the name

  Fam.registerScreen('SC-70', {
    title: 'Archive',
    module: 'files',
    render(ctx) {
      const k = Fam.lib.files.kit;
      const file = k.fileOf(ctx.params);
      if (!file) { ctx.body.append(k.missing()); return; }
      ctx.setTitle(Fam.text.safe(file.name));
      const content = h('div', { class: 'fv-root fv-fill' });
      ctx.body.append(content);
      const isCompact = () => ctx.layout.get().width < COMPACT_BELOW_DP;
      let compactNow = isCompact();
      let disposer = null;
      const build = () => {
        if (disposer) disposer.dispose();
        Fam.clear(content);
        ctx.setScroller(null);
        ctx.setActions(k.screenActions(file, 'application/octet-stream'));
        if (k.gate(content, file, build)) return;
        disposer = k.disposer();
        const view = k.archiveView(file, disposer, { compact: compactNow });
        ctx.setActions(k.screenActions(file, 'application/octet-stream', view.details));
        if (!view.table) { content.append(view.empty); return; }
        content.append(view.table, k.statusLine([view.summary]));
        ctx.setScroller(view.table);
      };
      build();
      ctx.onLayout(() => { if (isCompact() !== compactNow) { compactNow = isCompact(); build(); } });
      ctx.onDispose(() => { if (disposer) disposer.dispose(); });
    },
  });
}(window.Fam = window.Fam || {}));
