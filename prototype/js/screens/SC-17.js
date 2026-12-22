(function (Fam) {
  'use strict';
  // SC-17 Session: Files. The SC-29 explorer rooted at the session's working folder; it follows that folder when the
  // session moves and notes when it differs from the current project. No tab or pill: the session app bar toggle
  // opens it (support pane from 840 dp, full screen below, Back returns to the chat).
  // The shared session header (chat-05 sessionHeader) owns the title, subtitle, actions, the 40 dp pane header and
  // Ctrl+Shift+E. Without it (chat lib missing) a small fallback header and key binding keep the screen usable.
  const MODE_PANE = 'pane';
  const MODE_FULL = 'full';
  const TOGGLE_KEY = 'e';

  function fallbackChrome(ctx, el, sessionId) {
    ctx.onLayout(() => { el.dataset.mode = Fam.layout.isAtLeast('expanded') ? MODE_PANE : MODE_FULL; });
    const title = ctx.appbar.querySelector('.fam-appbar__title');
    if (title) title.prepend(Fam.icon('files'), ' ');
    ctx.listen(document, 'keydown', (e) => {
      if (e.defaultPrevented || !e.ctrlKey || !e.shiftKey || e.key.toLowerCase() !== TOGGLE_KEY) return;
      if (!ctx.isVisible() || Fam.ui.topOverlay()) return;
      e.preventDefault();
      Fam.lib.files.toggleSessionFiles(sessionId);
    });
  }

  Fam.registerScreen('SC-17', {
    title: 'Files',
    module: 'files',
    slot: 'support',
    parent: 'SC-15',
    render(ctx, el) {
      const sessionId = ctx.params.sessionId;
      const chat = Fam.lib.chat;
      const shared = Boolean(chat && chat.sessionHeader);
      if (shared) chat.sessionHeader(ctx, { sessionId, active: 'files' });
      else fallbackChrome(ctx, el, sessionId);
      Fam.lib.files.mountExplorer(ctx, ctx.body, { ownerId: sessionId, stateKey: 'SC-17.' + sessionId, followCwd: true, showCwdNote: true, ownChrome: !shared });
    },
  });
}(window.Fam = window.Fam || {}));
