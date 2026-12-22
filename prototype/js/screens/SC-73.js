(function (Fam) {
  'use strict';
  // SC-73 Biometric prompt (system, simulated). Opened through Fam.biometric.prompt -> Fam.ui.open('SC-73', params).
  // params: {title?, subtitle?, allowCredential?, method?:'credential' to start on the PIN pad}. Closes with {ok, method?, reason?}:
  //   {ok:true, method:'biometric'} | {ok:true, method:'credential'} | {ok:false, reason:'cancelled'|'lockout'}.
  // Esc, the scrim and Cancel never approve. Failures are not results: the user may retry (3 failures lock the sensor).
  // Prototype controls: tap the fingerprint = success after 600 ms; long-press = failure. Fam.biometric.mode: 'prompt' (interactive) | 'success' | 'fail' | 'lockout'.

  const DEFAULT_TITLE = 'Confirm it\u2019s you';
  const SENSOR_MS = 600;
  const AUTO_FAIL_PACE_MS = 900;
  const MAX_FAILURES = 3;
  const PIN_LENGTH = 4;
  const LOCKOUT_CLOSE_MS = 2000;
  const GLYPH_ICON_SIZE = 48;
  const PAD_KEYS = Object.freeze(['1', '2', '3', '4', '5', '6', '7', '8', '9']);

  const TEXT = Object.freeze({
    hint: 'Touch the fingerprint sensor',
    checking: 'Checking\u2026',
    notRecognised: 'Not recognised. Try again.',
    lockedOut: 'Too many attempts. Use PIN.',
    lockedOutNoPin: 'Too many attempts. Try again later.',
    pinTitle: 'Enter your device PIN',
    pinHint: 'Any 4 digits work in this prototype.',
    confirmed: 'Confirmed',
    sensorLabel: 'Fingerprint sensor. Activate to touch it.',
    usePin: 'Use PIN',
    cancel: 'Cancel',
    useFingerprint: 'Use fingerprint',
    deleteDigit: 'Delete',
  });

  function readOptions(params) {
    const p = params || {};
    return {
      title: p.title ? Fam.text.safe(p.title) : DEFAULT_TITLE,
      subtitle: p.subtitle ? Fam.text.safe(p.subtitle) : '',
      allowCredential: p.allowCredential !== false && p.allowCredential !== 'false',
      credentialFirst: p.method === 'credential',
    };
  }

  const cancelled = () => ({ ok: false, reason: 'cancelled' });
  const lockedOut = () => ({ ok: false, reason: 'lockout' });
  const biometricOk = () => ({ ok: true, method: 'biometric' });
  const credentialOk = () => ({ ok: true, method: 'credential' });

  // ---- sensor view ------------------------------------------------------------------------------------------

  function createSensorView(flow) {
    const glyph = Fam.h('button', {
      type: 'button',
      class: 'sc73-sensor',
      aria: { label: TEXT.sensorLabel },
      on: {
        pointerdown: () => flow.pressStart(),
        pointerup: () => flow.pressEnd(),
        pointerleave: () => flow.pressAbort(),
        pointercancel: () => flow.pressAbort(),
        contextmenu: (e) => e.preventDefault(),
        click: () => flow.pressClick(),
      },
    });
    const status = Fam.h('p', { class: 'sc73-status' }); // announced through ctx.announce, not a second live region
    const el = Fam.h('div', { class: 'sc73-sensor-view' }, glyph, status);

    return {
      el,
      paint(view) {
        Fam.clear(glyph);
        glyph.append(Fam.icon(view.icon, { size: GLYPH_ICON_SIZE }));
        glyph.disabled = view.locked || view.scanning;
        glyph.dataset.scanning = view.scanning ? 'true' : 'false';
        status.textContent = view.message;
        status.dataset.tone = view.tone;
      },
    };
  }

  // ---- PIN view ---------------------------------------------------------------------------------------------

  function createPinView(flow) {
    const dots = Fam.h('div', { class: 'sc73-dots', role: 'img' });
    const keys = PAD_KEYS.map((digit) => Fam.ui.button({ label: digit, variant: 'tonal', onClick: () => flow.pinDigit(digit) }));
    keys.push(Fam.ui.button({ label: TEXT.deleteDigit, variant: 'text', onClick: () => flow.pinDelete() }));
    keys.push(Fam.ui.button({ label: '0', variant: 'tonal', onClick: () => flow.pinDigit('0') }));
    const pad = Fam.h('div', { class: 'sc73-pad' }, keys);
    const hint = Fam.h('p', { class: 'sc73-status' }, TEXT.pinHint);
    const el = Fam.h('div', { class: 'sc73-pin-view' }, Fam.h('p', { class: 'sc73-pin-title' }, TEXT.pinTitle), dots, pad, hint);

    return {
      el,
      paint(length) {
        Fam.clear(dots);
        for (let i = 0; i < PIN_LENGTH; i += 1) dots.append(Fam.h('span', { class: 'sc73-dot', dataset: { filled: i < length ? 'true' : 'false' } }));
        dots.setAttribute('aria-label', length + ' of ' + PIN_LENGTH + ' digits entered');
      },
    };
  }

  // ---- flow (state machine: sensor | pin, with scanning / locked sub-states) --------------------------------

  function createFlow(ctx, opts) {
    const state = { screen: 'sensor', failures: 0, scanning: false, locked: false, message: TEXT.hint, tone: 'neutral',
      pin: '', done: false, pressTimer: null, longPressed: false };
    const flow = {};
    const sensor = createSensorView(flow);
    const pin = createPinView(flow);
    const root = Fam.h('div', { class: 'sc73-flow' }, sensor.el, pin.el);
    const actions = Fam.h('div', { class: 'sc73-actions' });

    function settle(result) {
      if (state.done) return;
      state.done = true;
      ctx.close(result);
    }

    function paint() {
      const onSensor = state.screen === 'sensor';
      sensor.el.hidden = !onSensor;
      pin.el.hidden = onSensor;
      sensor.paint({
        icon: state.scanning ? 'loading~spin' : (state.locked ? 'lock' : 'fingerprint'),
        locked: state.locked, scanning: state.scanning, message: state.message, tone: state.tone,
      });
      pin.paint(state.pin.length);
      paintActions();
    }

    // Rebuilt only when the set of buttons changes, so a focused Cancel keeps focus while the sensor repaints.
    function paintActions() {
      const key = state.screen + ':' + state.locked;
      if (actions.dataset.key === key) return;
      actions.dataset.key = key;
      const hadFocus = actions.contains(document.activeElement);
      Fam.clear(actions);
      actions.append(Fam.ui.button({ label: TEXT.cancel, variant: 'text', autofocus: true, onClick: () => settle(cancelled()) }));
      if (state.screen === 'pin') {
        actions.append(Fam.ui.button({ label: TEXT.useFingerprint, variant: 'text', disabled: state.locked, onClick: () => flow.showSensor() }));
      } else if (opts.allowCredential) {
        actions.append(Fam.ui.button({ label: TEXT.usePin, variant: state.locked ? 'filled' : 'text', onClick: () => flow.showPin() }));
      }
      if (hadFocus) focusIn(actions);
    }

    function focusIn(container) {
      const first = container.querySelector('button:not([disabled])');
      if (first) first.focus();
    }

    function say(message, tone, politeness) {
      state.message = message;
      state.tone = tone;
      ctx.announce(message, politeness || 'polite');
    }

    function lockOut() {
      state.locked = true;
      state.scanning = false;
      if (opts.allowCredential) {
        say(TEXT.lockedOut, 'error', 'assertive');
      } else {
        say(TEXT.lockedOutNoPin, 'error', 'assertive');
        ctx.after(LOCKOUT_CLOSE_MS, () => settle(lockedOut()));
      }
    }

    flow.recordFailure = function recordFailure() {
      if (state.done || state.locked || state.scanning) return;
      state.failures += 1;
      if (state.failures >= MAX_FAILURES) lockOut();
      else say(TEXT.notRecognised, 'error', 'assertive');
      paint();
    };

    flow.touchSensor = function touchSensor() {
      if (state.done || state.locked || state.scanning) return;
      state.scanning = true;
      say(TEXT.checking, 'neutral');
      paint();
      ctx.after(SENSOR_MS, () => {
        state.scanning = false;
        say(TEXT.confirmed, 'neutral');
        paint();
        settle(biometricOk());
      });
    };

    flow.pressStart = function pressStart() {
      state.longPressed = false;
      flow.pressEnd();
      state.pressTimer = ctx.after(Fam.config.longPressMs, () => {
        state.pressTimer = null;
        state.longPressed = true;
        flow.recordFailure();
      });
    };
    flow.pressEnd = function pressEnd() {
      if (state.pressTimer) state.pressTimer.cancel();
      state.pressTimer = null;
    };
    flow.pressAbort = function pressAbort() {
      flow.pressEnd();
      state.longPressed = false;
    };
    flow.pressClick = function pressClick() {
      if (state.longPressed) { state.longPressed = false; return; }
      flow.touchSensor();
    };

    flow.showPin = function showPin() {
      state.screen = 'pin';
      state.pin = '';
      paint();
      focusIn(pin.el);
    };
    flow.showSensor = function showSensor() {
      state.screen = 'sensor';
      paint();
      focusIn(actions);
    };
    flow.pinDigit = function pinDigit(digit) {
      if (state.done || state.pin.length >= PIN_LENGTH) return;
      state.pin += digit;
      paint();
      if (state.pin.length === PIN_LENGTH) settle(credentialOk()); // any 4 digits; no waiting on the simulated clock
    };
    flow.pinDelete = function pinDelete() {
      state.pin = state.pin.slice(0, -1);
      paint();
    };

    // Esc cancels the prompt (the shell skips non-dismissible overlays, so the sheet handles it); it never approves.
    flow.onKey = function onKey(e) {
      if (e.key === 'Escape') { e.stopPropagation(); settle(cancelled()); return; }
      if (state.screen !== 'pin') return;
      if (/^[0-9]$/.test(e.key)) { e.preventDefault(); flow.pinDigit(e.key); }
      else if (e.key === 'Backspace') { e.preventDefault(); flow.pinDelete(); }
    };

    flow.startAutopilot = function startAutopilot() {
      const mode = Fam.biometric && Fam.biometric.mode;
      if (mode === 'success') flow.touchSensor();
      else if (mode === 'lockout') { lockOut(); paint(); }
      else if (mode === 'fail') {
        const pace = ctx.every(AUTO_FAIL_PACE_MS, () => {
          if (state.locked || state.done) pace.cancel(); else flow.recordFailure();
        });
      }
    };

    if (opts.credentialFirst && opts.allowCredential) { state.screen = 'pin'; }
    paint();
    return { flow, root, actions };
  }

  Fam.registerScreen('SC-73', {
    title: (params) => readOptions(params).title,
    module: 'system',
    kind: 'sheet',
    dismissible: false, // Cancel is the one way out of the system prompt (Esc also cancels)
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog' },
    size: 'sm',
    render(ctx, el) {
      const opts = readOptions(ctx.params);
      const built = createFlow(ctx, opts);
      el.addEventListener('keydown', built.flow.onKey);
      ctx.body.append(Fam.h('div', { class: 'sc73' },
        opts.subtitle ? Fam.h('p', { class: 'sc73-context' }, opts.subtitle) : null,
        built.root, built.actions));
      built.flow.startAutopilot();
    },
  });
}(window.Fam = window.Fam || {}));
