/*
 * SC-85 Agents (owner b09-chat-screen, addendum Y): a centred popup modal like the pickers (520 dp wide, phone width minus 32,
 * at most 80 % high, one scroller). The content is the shared Agents panel of chat-10. Params: sessionId, agentId? (opens that
 * agent's drill-down), section? ('workflows' or 'tasks' scrolls to that section).
 */
(function (Fam) {
  'use strict';
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });

  function render(ctx, el) {
    el.removeAttribute('aria-labelledby');
    el.setAttribute('aria-label', 'Agents');
    const { sessionId, agentId, section } = ctx.params;
    Fam.lib.chat.activity.mount(ctx, ctx.body, { sessionId, agentId, section });
  }

  Fam.registerScreen('SC-85', {
    title: 'Agents', module: 'chat', kind: 'sheet', headless: true, picker: true, size: 'pmd', presentation: DIALOG, render,
  });
}(window.Fam = window.Fam || {}));
