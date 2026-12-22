(function (Fam) {
  'use strict';
  // SC-101 Code theme: a picker popup (centred, 8 px corners) for the syntax colours of the code viewer, diffs and chat code blocks. A live preview (code and a
  // diff, drawn by the same renderers as the app) sits on top and follows the highlighted row (hover, focus or arrow keys), else the current theme.
  // "Follow app light and dark" (default on) lists one row per theme family and paints its light variant in a light app and its dark variant in a dark one;
  // off, every variant is listed and the picked one is fixed. A tap applies at once and keeps the picker open; Done, Esc or a tap outside closes it.
  // Opened from Settings > Appearance > Code theme and from the code viewer's more menu.
  const h = Fam.h;
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const SWATCH_ROLES = Object.freeze(['keyword', 'string', 'function', 'number']);
  const MODE_LABEL = Object.freeze({ light: 'Light', dark: 'Dark' });
  const MODE_ICON = Object.freeze({ light: 'lightbulb', dark: 'color-mode' }); // the same icons as Settings > Appearance > Theme
  const FAMILY_ICON = 'code';
  const FOLLOW_ICON = 'sync';
  const ct = () => Fam.lib.system.codeTheme;

  const modesText = (family) => (family.modes.length === 2 ? 'Light \u00b7 Dark' : MODE_LABEL[family.modes[0]] + ' only') + (family.variants.length > 2 ? ' \u00b7 ' + family.variants.length + ' styles' : '');

  function swatch(variant) {
    return h('span', { class: 'sc101__swatch', style: '--sc101-bg:' + variant.bg, 'aria-hidden': 'true' }, SWATCH_ROLES.map((role) => h('i', { style: 'background:' + variant[role] })));
  }

  Fam.registerScreen('SC-101', {
    title: 'Code theme',
    module: 'system',
    kind: 'sheet',
    headless: true,
    picker: true,
    size: 'pmd',
    presentation: DIALOG,
    render(ctx, el) {
      el.removeAttribute('aria-labelledby');
      el.setAttribute('aria-label', 'Code theme');
      const lib = Fam.lib.chat;

      // ---- preview: built once; only its custom properties change
      const name = h('span', { class: 'sc101__name' });
      const mode = h('span', { class: 'sc101__mode' });
      const note = h('div', { class: 'sc101__note', hidden: true });
      const code = lib.renderCode(ct().SAMPLE_CODE, { lang: 'ts', copy: false, bare: true });
      const diff = lib.renderDiff(ct().SAMPLE_DIFF, { hidePath: true, allowSplit: false });
      const preview = h('div', { class: 'sc101__preview', role: 'group', 'aria-label': 'Preview' }, h('div', { class: 'sc101__head' }, name, mode), code, diff, note);

      function show(variant) {
        preview.setAttribute('style', ct().styleFor(variant));
        name.textContent = variant.name;
        mode.textContent = MODE_LABEL[variant.mode];
        const adjusted = Object.keys(variant.adjusted || {}).length;
        note.hidden = !adjusted;
        note.textContent = adjusted ? adjusted + ' colour' + (adjusted === 1 ? '' : 's') + ' lightened or darkened to reach ' + ct().MIN_CONTRAST + ':1 contrast.' : '';
      }

      // ---- list
      const variantRow = (v, checked) => ({ optionId: 'v:' + v.id, icon: MODE_ICON[v.mode], label: v.name, hint: MODE_LABEL[v.mode], value: swatch(v), checked, onClick: () => pick(() => ct().setVariant(v.id), 'v:' + v.id, v.name) });
      const familyRow = (f, st) => {
        const shown = ct().resolve({ family: f.id, follow: true, variant: st.variant });
        return { optionId: 'f:' + f.id, icon: FAMILY_ICON, label: f.name, hint: modesText(f), value: swatch(shown), checked: st.follow && st.family === f.id, onClick: () => pick(() => ct().setFamily(f.id), 'f:' + f.id, f.name) };
      };

      function itemsOf() {
        const st = ct().state();
        const follow = { type: 'switch', icon: FOLLOW_ICON, label: 'Follow app light and dark', checked: st.follow, onChange: (on) => { ct().setFollow(on); refresh(null); announce(); } };
        if (st.follow) return [follow, { section: 'Themes' }].concat(ct().families().map((f) => familyRow(f, st)));
        const modeRows = (m) => ct().families().flatMap((f) => f.variants.filter((v) => v.mode === m)).map((v) => variantRow(v, v.id === st.variant));
        return [follow, { section: 'Light themes' }].concat(modeRows('light'), [{ section: 'Dark themes' }], modeRows('dark'));
      }

      const picker = Fam.ui.pickerBody({
        title: 'Code theme', icon: 'code', filter: true, placeholder: 'Find a theme', items: itemsOf(),
        footer: Fam.ui.button({ label: 'Done', icon: 'check', variant: 'text', onClick: () => ctx.close() }),
      });
      const wrap = h('div', { class: 'sc101' }, preview, picker.el);
      ctx.body.append(wrap);

      const announce = () => ctx.announce('Code theme: ' + ct().label(), 'polite');

      function refresh(focusId) {
        picker.setItems(itemsOf());
        show(ct().resolve());
        if (focusId) { const row = wrap.querySelector('[data-option-id="' + focusId + '"]'); if (row) row.focus(); }
      }

      function pick(apply, id, label) {
        apply();
        refresh(id);
        ctx.announce('Code theme: ' + label, 'polite');
      }

      // ---- preview follows the highlighted row
      function previewOf(id) {
        if (!id) return ct().resolve();
        const [kind, key] = [id.slice(0, 1), id.slice(2)];
        if (kind === 'v') return ct().variant(key);
        return ct().resolve({ family: key, follow: true, variant: ct().state().variant });
      }
      const rowId = (e) => { const row = e.target.closest && e.target.closest('[data-option-id]'); return row ? row.dataset.optionId : null; };
      ctx.listen(wrap, 'pointerover', (e) => { const id = rowId(e); if (id) show(previewOf(id)); });
      ctx.listen(wrap, 'focusin', (e) => { const id = rowId(e); if (id) show(previewOf(id)); });
      ctx.listen(wrap, 'pointerleave', () => show(ct().resolve()));
      ctx.listen(wrap, 'focusout', (e) => { if (!wrap.contains(e.relatedTarget)) show(ct().resolve()); });

      show(ct().resolve());
      ctx.subscribe('settings.theme', () => show(ct().resolve()));
    },
  });
}(window.Fam = window.Fam || {}));
