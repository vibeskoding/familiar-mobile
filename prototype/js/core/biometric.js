(function (Fam) {
  'use strict';
  // Biometric simulator API. SC-73 (system builder) draws the sheet; a built-in fallback sheet covers a placeholder.
  const MODES = ['prompt', 'success', 'fail', 'lockout'];

  function fallback(opts) {
    return new Promise((resolve) => {
      const handle = Fam.ui.sheet({
        title: opts.title || 'Confirm it is you',
        body: Fam.h('p', null, opts.subtitle || 'Touch the sensor.'),
        presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
        actions: [
          { label: 'Touch sensor', variant: 'filled', result: { ok: true, method: 'biometric' }, autofocus: true },
          { label: 'Wrong finger', variant: 'tonal', result: { ok: false, reason: 'failed' } },
          opts.allowCredential === false ? null : { label: 'Use device credential', variant: 'tonal', result: { ok: true, method: 'credential' } },
          { label: 'Cancel', variant: 'text', result: { ok: false, reason: 'cancelled' } },
        ].filter(Boolean),
      });
      handle.closed.then((r) => resolve(r || { ok: false, reason: 'cancelled' }));
    });
  }

  Fam.biometric = {
    MODES,
    mode: 'prompt',
    prompt(opts) {
      const o = opts || {};
      if (Fam.biometric.mode === 'success') return Promise.resolve({ ok: true, method: 'biometric' });
      if (Fam.biometric.mode === 'fail') return Promise.resolve({ ok: false, reason: 'failed' });
      if (Fam.biometric.mode === 'lockout') return Promise.resolve({ ok: false, reason: 'lockout' });
      const def = Fam.screens.get('SC-73');
      if (def && !def.placeholder) return Fam.ui.open('SC-73', o).closed.then((r) => r || { ok: false, reason: 'cancelled' });
      return fallback(o);
    },
  };
}(window.Fam = window.Fam || {}));
