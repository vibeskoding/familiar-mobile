(function (Fam) {
  'use strict';
  const h = Fam.h;
  const NAME_MAX_CHARS = 200;
  const ALIAS_MAX_CHARS = 60;
  const SAVE_MS = 400;
  const HIDDEN_CHARS = /[\u0000-\u001F\u007F-\u009F\u061C\u200B-\u200F\u202A-\u202E\u2060-\u2064\u2066-\u2069\uFEFF]/g;
  const MODES = Object.freeze({
    session: { title: 'Rename session', label: 'Session name', busy: 'Renaming…', done: 'Renamed' },
    'group-new': { title: 'New group', label: 'Group name', busy: 'Creating…', done: 'Group created' },
    'group-rename': { title: 'Rename group', label: 'Group name', busy: 'Renaming…', done: 'Group renamed' },
    alias: { title: 'Rename alias', label: 'Alias', busy: 'Saving…', done: 'Alias saved' },
  });

  function hiddenCount(text) {
    return (String(text).match(HIDDEN_CHARS) || []).length;
  }

  Fam.registerScreen('SC-54', {
    title: (params) => (MODES[params.mode] || MODES.session).title,
    module: 'sessions',
    kind: 'sheet',
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'sm',
    render(ctx) {
      const L = Fam.lib.sessions;
      const A = L.actions;
      const mode = MODES[ctx.params.mode] ? ctx.params.mode : 'session';
      const spec = MODES[mode];
      const status = h('p', { class: 'sc54-status', role: 'status' });
      let saving = false;

      const aliasPath = ctx.params.path || '';
      const currentAlias = () => (L.currentAliases()[aliasPath] || '');
      const session = () => (ctx.store.get('sessions') || []).find((s) => s.id === ctx.params.sessionId);
      const group = () => (ctx.store.get('groups') || []).find((g) => g.id === ctx.params.groupId);

      function initialValue() {
        if (mode === 'session') return session() ? L.labelOf(session()) : '';
        if (mode === 'group-rename') return group() ? group().name : '';
        return mode === 'alias' ? currentAlias() : '';
      }

      const field = Fam.ui.textField({
        label: spec.label, value: initialValue(), onInput: () => { field.setError(''); showHidden(); }, onSubmit: save,
      });
      field.input.maxLength = mode === 'alias' ? ALIAS_MAX_CHARS : NAME_MAX_CHARS;
      field.input.dataset.autofocus = '';

      function showHidden() {
        const count = hiddenCount(field.value());
        status.textContent = count ? 'Removed ' + Fam.format.count(count, 'hidden character') + ' on save' : '';
      }

      // The cleaned name, or null with the reason shown under the field.
      function cleanValue() {
        const raw = field.value();
        if (mode === 'alias') return raw.replace(HIDDEN_CHARS, '').trim();
        if (!raw.trim()) { field.setError('Enter a name'); return null; }
        const result = A.validateName(raw);
        if (!result.ok) { field.setError(result.reason); return null; }
        return result.name;
      }

      function commit(name) {
        if (mode === 'session') return A.renameSession(ctx.params.sessionId, name);
        if (mode === 'group-new') return A.createGroup(name);
        if (mode === 'group-rename') return A.renameGroup(ctx.params.groupId, name);
        ctx.store.update('store.alias', (map) => Object.assign({}, map, { [aliasPath]: name }));
        return { ok: true };
      }

      function setBusy(busy) {
        saving = busy;
        saveButton.disabled = busy;
        status.textContent = busy ? spec.busy : '';
        if (resetButton) resetButton.disabled = busy;
      }

      function finish(name) {
        const result = commit(name);
        if (result && result.ok === false) {
          setBusy(false);
          field.setError('Not saved: ' + result.reason);
          saveButton.querySelector('.fam-btn__label').textContent = 'Retry';
          return;
        }
        Fam.ui.toast({ text: spec.done });
        ctx.announce(spec.done, 'polite');
        ctx.close(true);
      }

      function save() {
        if (saving) return;
        const name = cleanValue();
        if (name === null) return;
        setBusy(true);
        ctx.after(SAVE_MS, () => finish(name));
      }

      function resetAlias() {
        if (saving) return;
        field.set('');
        setBusy(true);
        ctx.after(SAVE_MS, () => finish(''));
      }

      const saveButton = Fam.ui.button({ label: 'Save', variant: 'filled', onClick: save });
      const resetButton = mode === 'alias' && currentAlias() ? Fam.ui.button({ label: 'Reset alias', variant: 'text', onClick: resetAlias }) : null;
      ctx.body.append(field.el, status);
      // The close button of the dialog is the only way to dismiss it besides Esc.
      ctx.dock.append(...[resetButton, saveButton].filter(Boolean));
      showHidden();
      Promise.resolve().then(() => field.input.select());
    },
  });
})(window.Fam = window.Fam || {});
