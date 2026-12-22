(function (Fam) {
  'use strict';
  // SC-64 Permission mode (addendum V): a compact centred picker (Fam.ui.pickerBody). One line per mode: icon, label, muted
  // one-line effect, a check on the current mode. The list is the session's own permissionModes; the rules live in
  // Fam.lib.chat.composer.modes: Edit automatically, Auto and Bypass need one confirm naming the effect (no biometric);
  // default and plan switch at once. Params: sessionId.
  Fam.registerScreen('SC-64', {
    title: 'Permission mode',
    module: 'chat',
    kind: 'sheet',
    headless: true,
    picker: true,
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'sm',
    render(ctx, el) {
      el.removeAttribute('aria-labelledby');
      el.setAttribute('aria-label', 'Permission mode');
      const { sessionId } = ctx.params;
      const lib = Fam.lib.chat.composer;

      const itemsOf = () => lib.modes.list(sessionId).map((m) => ({
        id: m.id, label: m.label, icon: lib.modeIcon(m.id), hint: m.text, checked: m.id === lib.modes.currentId(sessionId),
      }));

      const body = Fam.ui.pickerBody({
        title: 'Mode', icon: 'shield', items: itemsOf(),
        onPick: async (item) => {
          if (await lib.modes.request(sessionId, item.id)) ctx.close({ modeId: item.id });
          else body.setItems(itemsOf());
        },
      });
      ctx.body.append(body.el);
    },
  });
}(window.Fam = window.Fam || {}));
