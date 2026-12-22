(function (Fam) {
  'use strict';
  // SC-34 Unsaved changes: "Save changes to <name>?" with Save, Discard and Keep editing (initial focus).
  // Fam.ui.open('SC-34', {name}).closed -> 'save' | 'discard' | undefined (Esc, scrim or Close: keep editing).
  Fam.registerScreen('SC-34', {
    title: (params) => 'Save changes to ' + Fam.text.safe((params && params.name) || 'this file') + '?',
    module: 'files',
    kind: 'sheet',
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'sm',
    render(ctx) {
      // The title says it all: no body text. Save is the filled button; the safe default, Keep editing, has the focus.
      const discard = Fam.ui.button({ label: 'Discard', variant: 'text', onClick: () => ctx.close('discard') });
      discard.classList.add('sc34-discard'); // a danger-coloured text button: Save is the only filled one
      ctx.dock.append(Fam.h('div', { class: 'sc34-actions' },
        Fam.ui.button({ label: 'Keep editing', variant: 'text', autofocus: true, onClick: () => ctx.close() }),
        discard,
        Fam.ui.button({ label: 'Save', variant: 'filled', onClick: () => ctx.close('save') })));
    },
  });
}(window.Fam = window.Fam || {}));
