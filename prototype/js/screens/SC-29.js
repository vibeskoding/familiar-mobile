(function (Fam) {
  'use strict';
  // SC-29 File browser = the Explorer: one inline tree with git colours, git line and file menu.
  // Rooted at the session's folder (support slot) or the project's folder; behaviour is in files-11/12/16.
  Fam.registerScreen('SC-29', {
    title: 'Files',
    module: 'files',
    slot: 'detail',
    wide: true,
    parent: 'SC-11',
    render(ctx) {
      const ownerId = ctx.params.ownerId;
      Fam.lib.files.mountExplorer(ctx, ctx.body, { ownerId, stateKey: 'SC-29.' + ownerId, initialPath: ctx.params.path });
    },
  });
}(window.Fam = window.Fam || {}));
