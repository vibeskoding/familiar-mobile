(function (Fam) {
  'use strict';
  // SC-80 Clear cached data: a confirm dialog (bottom sheet at compact width) for all computers or one
  // (params.computerId preselects it). The clearing itself lives in Fam.lib.system.cache: lists and previews go,
  // computers, keys and settings stay.
  const h = Fam.h;
  const TOAST_MS = 4000;

  function summary(sizes) {
    if (sizes.total === 0) return 'Nothing is cached right now.';
    return 'This frees ' + Fam.format.bytes(sizes.total) + ': lists ' + Fam.format.bytes(sizes.lists) + ', previews ' + Fam.format.bytes(sizes.previews) + '.';
  }

  function scopeOptions(all) {
    const computers = Fam.store.get('computers') || [];
    const named = Fam.lib.system.cache.computerIds().map((id) => {
      const found = computers.find((c) => c.id === id);
      return { value: id, label: found ? Fam.text.safe(found.name) : id };
    });
    return [{ value: all, label: 'All computers' }].concat(named);
  }

  Fam.registerScreen('SC-80', {
    title: 'Clear cached data',
    module: 'system',
    kind: 'sheet',
    size: 'sm',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog' },
    render(ctx) {
      const cache = Fam.lib.system.cache;
      const options = scopeOptions(cache.ALL_COMPUTERS);
      const requested = ctx.params.computerId;
      let scope = options.some((o) => o.value === requested) ? requested : cache.ALL_COMPUTERS;
      const summaryEl = h('p', { class: 'sc80__summary', role: 'status' });
      const clearButton = Fam.ui.button({ label: 'Clear', icon: 'trash', variant: 'filled', onClick: () => clear() });
      const render = () => {
        const sizes = cache.sizes(scope);
        summaryEl.textContent = summary(sizes);
        clearButton.disabled = sizes.total === 0;
      };
      const clear = () => {
        const freed = cache.clear(scope);
        Fam.ui.toast({ text: 'Cleared ' + Fam.format.bytes(freed) + ' of cached data.', durationMs: TOAST_MS });
        ctx.announce('Cached data cleared', 'polite');
        ctx.close(true);
      };
      const picker = Fam.ui.select({ label: 'Computer', options, value: scope, onChange: (value) => { scope = value; render(); } });
      render();
      ctx.body.append(h('div', { class: 'sc80' },
        h('p', null, 'Clears cached lists and previews. Your computers, keys and settings stay.'),
        Fam.lib.system.iconRow('computers', picker.el),
        Fam.lib.system.iconRow('storage', summaryEl)));
      ctx.dock.replaceChildren(
        Fam.ui.button({ label: 'Cancel', icon: 'close', variant: 'text', autofocus: true, onClick: () => ctx.close(false) }),
        clearButton);
    },
  });
}(window.Fam = window.Fam || {}));
