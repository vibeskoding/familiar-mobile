(function (Fam) {
  'use strict';
  // SC-23 Model and effort, a compact picker modal opened from the model chip in the composer footer: one-line model rows (check on the
  // current one), then one effort row (a stepped slider). Lists only the CLI-reported models and efforts of the seed (`models`, `efforts`).
  // A model tap applies at once, updates the chip, adds a system row and closes; an effort step keeps the modal open and reads
  // "High, applying…" until the CLI took it (composer.setEffort).
  const h = Fam.h;
  const MODEL_ICON = 'memory';
  const EFFORT_ICON = 'speed';
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const VERTICAL_STEP = Object.freeze({ ArrowDown: 1, ArrowUp: -1 });

  Fam.registerScreen('SC-23', {
    title: 'Model and effort',
    module: 'chat',
    kind: 'sheet',
    headless: true,
    picker: true,
    presentation: DIALOG,
    size: 'sm',
    render(ctx, el) {
      const { sessionId } = ctx.params;
      const lib = Fam.lib.chat.composer;
      const models = (Fam.store.get('models') || []).map((m) => m.label);
      const efforts = Fam.store.get('efforts') || [];
      el.removeAttribute('aria-labelledby');
      el.setAttribute('aria-label', 'Model and effort');

      function chooseModel(value) {
        if (value === lib.modelOf(sessionId)) return;
        lib.setComposerMeta(sessionId, { model: value });
        lib.postSystemRow(sessionId, 'Model set to ' + value);
        ctx.announce('Model set to ' + value, 'polite');
      }

      // The effort row: a native range over the efforts, the name of the step beside it. The value is committed on change, not while dragging.
      function effortRow() {
        const index = Math.max(0, efforts.indexOf(lib.effortOf(sessionId)));
        const name = h('span', { class: 'sc23-effort__name' });
        const range = h('input', { type: 'range', class: 'sc23-effort__range', min: 0, max: Math.max(0, efforts.length - 1), step: 1, value: index, 'aria-label': 'Effort' });
        // The level under the thumb; the chosen one says that it is being applied or waits, until the CLI took it.
        const sync = () => {
          const level = efforts[Number(range.value)] || '';
          name.textContent = level === lib.effortOf(sessionId) ? lib.effortText(sessionId) : level;
          range.setAttribute('aria-valuetext', name.textContent);
        };
        sync();
        ctx.subscribe('ui.composer.' + sessionId, sync);
        range.addEventListener('input', sync);
        range.addEventListener('change', () => { if (lib.setEffort(sessionId, efforts[Number(range.value)])) ctx.announce('Effort ' + lib.effortText(sessionId), 'polite'); });
        return { range, node: h('div', { class: 'sc23-effort' }, Fam.icon(EFFORT_ICON, { size: 16 }), h('span', { class: 'sc23-effort__label' }, 'Effort'), range, name) };
      }

      const effort = effortRow();
      const items = models.map((name) => ({
        label: name, icon: MODEL_ICON, checked: name === lib.modelOf(sessionId), onClick: () => chooseModel(name),
      })).concat(efforts.length ? [{ separator: true }, { type: 'custom', node: effort.node }] : []);
      const body = Fam.ui.pickerBody({ title: 'Model and effort', icon: MODEL_ICON, items, onPick: () => ctx.close() });
      ctx.body.append(body.el);

      // Up and Down walk the model rows and then the effort slider (the list's own handler only knows buttons); Left and Right stay with the slider.
      ctx.listen(ctx.body, 'keydown', (event) => {
        const inRange = event.target === effort.range;
        if (!(event.key in VERTICAL_STEP)) { if (inRange) event.stopPropagation(); return; }
        const stops = Array.from(ctx.body.querySelectorAll('.fam-menu__item:not([disabled])')).concat(efforts.length ? [effort.range] : []);
        const at = stops.indexOf(event.target);
        if (at < 0) return;
        event.preventDefault();
        event.stopPropagation();
        stops[(at + VERTICAL_STEP[event.key] + stops.length) % stops.length].focus();
      }, true);
      const current = ctx.body.querySelector('[aria-checked="true"]');
      if (current) current.focus(); else body.focusFirst();
    },
  });
}(window.Fam = window.Fam || {}));
