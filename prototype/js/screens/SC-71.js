(function (Fam) {
  'use strict';
  // SC-71 Follow symlink: confirm before leaving the project through a symbolic link. Closes with 'open' or 'cancel'.
  const RESULT_OPEN = 'open';
  const RESULT_CANCEL = 'cancel';

  Fam.registerScreen('SC-71', {
    title: 'Open outside the project?',
    module: 'files',
    kind: 'sheet',
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'sm',
    render(ctx) {
      const files = Fam.lib.files;
      const entry = files.stat(ctx.params.computerId, ctx.params.path);
      const target = entry && entry.targetPath ? files.displayPath(ctx.params.computerId, entry.targetPath) : null;
      if (target) ctx.body.append(Fam.h('p', { class: 'sc71-target' }, '→ ' + Fam.text.safe(target)));
      ctx.dock.append(
        Fam.ui.button({ label: 'Cancel', variant: 'text', autofocus: true, onClick: () => ctx.close(RESULT_CANCEL) }),
        Fam.ui.button({ label: 'Open read-only', variant: 'filled', onClick: () => ctx.close(RESULT_OPEN) }),
      );
    },
  });
}(window.Fam = window.Fam || {}));
