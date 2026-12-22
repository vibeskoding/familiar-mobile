(function (Fam) {
  'use strict';
  // SC-43 App lock (kind 'overlay', covers every pane). Opened by Fam.lock.lock(); closed only by Fam.lock.unlock().
  // SC-73 opens on its own when this cover appears; Unlock retries it and "Use device PIN" opens it on the PIN pad.
  // Enter without a focused button does the same as the PIN fallback (a hardware keyboard has no fingerprint sensor).
  // Esc, the scrim and the back action never unlock. Whether the app locks after background is lock.js (and
  // Fam.lib.system.lockPolicy); the grace never applies to approvals, which always call confirmBiometric.

  const MARK_SIZE = 48;
  const UNLOCK_CONTEXT = 'Unlock Familiar';
  const TEXT = Object.freeze({
    title: 'Familiar is locked',
    text: 'Unlock to continue where you left off.',
    unlock: 'Unlock',
    usePin: 'Use device PIN',
    failed: 'Could not unlock. Try again.',
    lockedOut: 'Too many attempts. Use device PIN.',
  });
  const STATUS_OF = Object.freeze({ failure: TEXT.failed, lockout: TEXT.lockedOut });
  // Shell layers that stay usable while locked: the overlay layer (this cover and the biometric prompt), toasts,
  // the system layer (notification shade), the live regions and the measuring helper.
  const KEEP_CLASSES = Object.freeze(['fam-overlays', 'fam-toasts', 'fam-system', 'fam-sr-only', 'fam-measure', 'fam-snackbar-host']);

  // Everything else is hidden while locked: not painted, not focusable, not in the accessibility tree and not in the
  // text of the page, with layout, scroll and drafts untouched. Returns the restore function.
  function hideBehind() {
    const app = Fam.shell.appEl();
    const behind = app ? Array.from(app.children).filter((node) => !KEEP_CLASSES.some((name) => node.classList.contains(name))) : [];
    const before = behind.map((node) => node.style.visibility);
    behind.forEach((node) => { node.style.visibility = 'hidden'; });
    return () => behind.forEach((node, i) => { node.style.visibility = before[i]; });
  }

  // Right of a separating vertical hinge, or the upper half in tabletop posture.
  function applyLayout(root, layout) {
    const hinge = layout.hinge;
    const vertical = hinge && hinge.orientation === 'vertical';
    const horizontal = hinge && hinge.orientation === 'horizontal';
    root.dataset.posture = layout.posture;
    root.style.setProperty('--sc43-left', vertical ? (hinge.x + hinge.w) + 'px' : '0px');
    root.style.setProperty('--sc43-height', horizontal && layout.posture === 'tabletop' ? hinge.y + 'px' : '100%');
  }

  function createView(onUnlock, onPin) {
    const titleId = Fam.id('sc43-title');
    const status = Fam.h('p', { class: 'sc43-status', role: 'status' });
    const unlock = Fam.ui.button({ label: TEXT.unlock, variant: 'filled', icon: 'unlock', autofocus: true, onClick: onUnlock });
    const pin = Fam.ui.button({ label: TEXT.usePin, variant: 'text', icon: 'key', onClick: onPin });
    const root = Fam.h('div', { class: 'sc43' },
      Fam.h('span', { class: 'sc43-mark' }, Fam.appMark(MARK_SIZE)),
      Fam.h('h2', { class: 'sc43-title', id: titleId }, TEXT.title),
      Fam.h('p', { class: 'sc43-text' }, TEXT.text),
      Fam.h('div', { class: 'sc43-actions' }, unlock, pin),
      status);
    return { root, titleId, status, pin, buttons: [unlock, pin] };
  }

  Fam.registerScreen('SC-43', {
    title: TEXT.title,
    module: 'system',
    kind: 'overlay',
    dismissible: false,
    render(ctx, el) {
      let busy = false;

      async function authenticate(method) {
        if (busy) return;
        busy = true;
        view.root.dataset.prompt = 'open';
        view.buttons.forEach((b) => { b.disabled = true; });
        view.pin.hidden = true; // one PIN entry at a time: the sheet has its own "Use PIN"
        view.status.textContent = '';
        const res = await Fam.lib.system.confirmBiometric({ subtitle: UNLOCK_CONTEXT, method });
        busy = false;
        delete view.root.dataset.prompt;
        view.pin.hidden = false;
        view.buttons.forEach((b) => { b.disabled = false; });
        if (res.ok) { Fam.lock.unlock(); return; }
        view.status.textContent = STATUS_OF[res.outcome] || '';
        if (view.status.textContent) ctx.announce(view.status.textContent, 'assertive');
      }

      const view = createView(() => authenticate('biometric'), () => authenticate('credential'));
      el.setAttribute('aria-labelledby', view.titleId);
      ctx.body.append(view.root);

      el.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') e.stopPropagation(); // the shell would close the top overlay: never unlock this way
        else if (e.key === 'Enter' && !(e.target instanceof HTMLButtonElement)) authenticate('credential');
      });
      ctx.onLayout((layout) => applyLayout(view.root, layout));
      ctx.onDispose(hideBehind());
      // Like Android lock screens, the prompt opens by itself; Unlock and PIN stay for a retry after Cancel.
      // Deferred a microtask so the shell finishes mounting this overlay first.
      Promise.resolve().then(() => { if (el.isConnected) authenticate('biometric'); });
    },
  });
}(window.Fam = window.Fam || {}));
