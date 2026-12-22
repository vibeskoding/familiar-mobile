(function (Fam) {
  'use strict';
  // SC-63 HTML editor with preview: source editor plus a static preview (scripts off, network off, JavaScript is never
  // run). Two views only, Preview | Source (a sub-bar switch, an app bar icon toggle below 400 dp); never side by side.
  // The preview refreshes 500 ms after the last keystroke, on the simulated clock. Params: ownerId, pathB64.
  const h = Fam.h;
  const PREVIEW_DEBOUNCE_MS = 500;
  const VIEWS = Object.freeze([{ id: 'preview', label: 'Preview', icon: 'eye' }, { id: 'source', label: 'Source', icon: 'code' }]);
  const READ_LIMIT_BYTES = 2 * 1024 * 1024;

  Fam.registerScreen('SC-63', {
    title: 'HTML',
    module: 'files',
    wide: true,
    render(ctx) {
      const lib = Fam.lib.files;
      const k = lib.kit;
      const file = k.fileOf(ctx.params);
      if (!file) { ctx.body.append(k.missing()); return; }
      const root = h('div', { class: 'fv-root' });
      ctx.body.append(root);
      ctx.setTitle(Fam.text.safe(file.name));
      ctx.setActions(k.screenActions(file, 'text/html'));
      let pending = null;
      const build = () => {
        if (pending) pending.cancel();
        Fam.clear(root);
        ctx.setScroller(null);
        if (!k.gate(root, file, build)) mountEditor(ctx, root, file, (handle) => { pending = handle; });
      };
      build();
      ctx.onDispose(() => { if (pending) pending.cancel(); });
    },
  });

  function mountEditor(ctx, root, file, track) {
    const lib = Fam.lib.files;
    const k = lib.kit;
    const initial = lib.source(file).text(READ_LIMIT_BYTES).text;
    const caps = lib.fileOps.capsOf(file, { family: 'html', readOnly: Boolean(file.readOnly) });
    let saved = initial;
    const input = h('textarea', {
      class: 'fv-ed-input', spellcheck: 'false', autocapitalize: 'off', wrap: 'off', readonly: !caps.editable, aria: { label: 'HTML source of ' + Fam.text.safe(file.name) },
      on: { input: () => onType() },
    });
    input.value = initial;
    const preview = k.previewFrame('Preview of ' + Fam.text.safe(file.name));
    let blocked = 0;
    let pending = null;
    const refresh = () => { blocked = preview.update(input.value); };
    // The only vertical scroller is the visible editor or preview (the preview scrolls inside its frame).
    const pinScroller = () => ctx.setScroller(shell.dataset.tab === 'source' ? input : preview.el);
    const switcher = k.viewSwitch(ctx, {
      label: 'View', value: 'source', items: VIEWS,
      onChange: (id) => { shell.dataset.tab = id; edit.refreshActions(); pinScroller(); },
    });
    const edit = k.editSession(ctx, file, {
      text: () => input.value, editable: caps.editable,
      changeNote: () => 'Saved',
      committed(text) { saved = text; },
      leading: switcher.actions,
      details: () => [['Preview', k.previewStatus(blocked)], ['Size', Fam.format.bytes(new TextEncoder().encode(input.value).length)]],
    });
    function onType() {
      edit.setDirty(input.value !== saved);
      if (pending) pending.cancel();
      pending = ctx.after(PREVIEW_DEBOUNCE_MS, refresh);
      track(pending);
    }

    const shell = h('div', { class: 'fv-ed', dataset: { tab: 'source' } },
      caps.editable ? null : h('p', { class: 'fv-meta' }, Fam.icon('lock'), h('span', null, caps.reason)),
      h('div', { class: 'fv-ed-panes' },
        h('div', { class: 'fv-ed-pane fv-ed-source' }, input),
        h('div', { class: 'fv-ed-pane fv-ed-preview' }, preview.el)));
    root.append(shell);
    refresh();
    pinScroller();
    ctx.onLayout(() => edit.refreshActions());
  }
}(window.Fam = window.Fam || {}));
