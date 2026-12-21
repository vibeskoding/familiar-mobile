/*
 * SC-93 Output style (owner b21-agentcfg). Addendum V picker: a compact centred popup (Fam.ui.pickerBody), one line per style
 * (icon, label, muted one-line description, a check on the current style). Choosing writes claude's project-local setting, so it applies to this project's sessions, and closes.
 * Styles come from chat-14 (Default, Explanatory, Learning and one custom). Params: sessionId.
 */
(function (Fam) {
  'use strict';
  const ac = Fam.lib.chat.agentConfig;
  const TITLE_ICON = 'color-mode'; // the Command menu row's icon

  Fam.registerScreen('SC-93', {
    title: 'Output style',
    module: 'chat',
    kind: 'sheet',
    headless: true,
    picker: true,
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'sm',
    render(ctx, el) {
      el.removeAttribute('aria-labelledby');
      el.setAttribute('aria-label', 'Output style');
      const { sessionId } = ctx.params;
      const items = () => ac.OUTPUT_STYLES.map((s) => ({ id: s.id, label: s.label, icon: s.icon, hint: s.text, checked: s.id === ac.outputStyleOf(sessionId) }));
      const body = Fam.ui.pickerBody({
        title: 'Output style, this project (local)', icon: TITLE_ICON, items: items(),
        onPick: (item) => {
          if (item.id !== ac.outputStyleOf(sessionId)) {
            ac.actions.setOutputStyle(sessionId, item.id);
            ctx.announce('Output style set to ' + item.label, 'polite');
          }
          ctx.close({ styleId: item.id });
        },
      });
      const back = ac.backButton(ctx);
      if (back) body.el.querySelector('.fam-picker__title').prepend(back);
      ctx.body.append(body.el);
      ac.skipInitialFocusOnTouch(ctx.body);
    },
  });
}(window.Fam = window.Fam || {}));
