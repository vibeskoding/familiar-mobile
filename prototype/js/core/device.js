(function (Fam) {
  'use strict';
  // Device frame, presets and window state. The window (.fam-app) is exactly the preset size in dp (CSS px).
  const h = Fam.h;
  const BEZEL = 12;
  const STAGE_PADDING = 24;
  const MIN_SCALE = 0.2;
  const HINGE = Fam.config.hingeSize;

  const PRESETS = Object.freeze([
    { id: 'phone', label: 'Phone compact', w: 360, h: 800, posture: 'flat' },
    { id: 'phone-land', label: 'Phone landscape', w: 800, h: 360, posture: 'flat' },
    { id: 'fold-folded', label: 'Foldable folded', w: 360, h: 800, posture: 'flat' },
    { id: 'fold-book', label: 'Foldable unfolded (book)', w: 840, h: 900, posture: 'book' },
    { id: 'fold-tabletop', label: 'Foldable tabletop', w: 840, h: 800, posture: 'tabletop' },
    { id: 'tablet-portrait', label: 'Tablet portrait', w: 800, h: 1280, posture: 'flat' },
    { id: 'tablet-landscape', label: 'Tablet landscape', w: 1280, h: 800, posture: 'flat' },
    { id: 'desktop', label: 'Desktop window (resizable)', w: 1024, h: 700, posture: 'flat' },
    { id: 'split', label: 'Split-screen (half width)', w: 640, h: 800, posture: 'flat' },
  ]);

  const els = {};
  let state = { presetId: 'phone', w: 360, h: 800, theme: 'light', fontScale: 1, reducedMotion: false, focused: true, phoneLocked: false, keyboard: false };
  let scale = 1;
  let keyguardHandler = null;

  function hingeFor(posture, w, hgt) {
    if (posture === 'book') return { orientation: 'vertical', x: Math.round(w / 2 - HINGE / 2), y: 0, w: HINGE, h: hgt, separating: true };
    if (posture === 'tabletop') return { orientation: 'horizontal', x: 0, y: Math.round(hgt / 2 - HINGE / 2), w, h: HINGE, separating: true };
    return null;
  }

  function currentPreset() { return PRESETS.find((p) => p.id === state.presetId); }

  function effectiveTheme() {
    const pref = Fam.store.get('settings.theme');
    return pref === 'light' || pref === 'dark' ? pref : state.theme;
  }

  function pushLayout() {
    const preset = currentPreset();
    const posture = preset ? preset.posture : 'flat';
    document.documentElement.dataset.theme = effectiveTheme();
    document.documentElement.style.setProperty('--fam-font-scale', String(state.fontScale));
    document.documentElement.style.fontSize = (16 * state.fontScale) + 'px';
    document.documentElement.dataset.reducedMotion = String(state.reducedMotion);
    els.app.style.setProperty('--fam-win-w', state.w + 'px');
    const keyboardH = state.keyboard ? Fam.config.softKeyboardHeight : 0; // the window the app sees shrinks, as with adjustResize
    const winH = state.h - keyboardH;
    els.kbd.hidden = !state.keyboard;
    els.kbd.style.height = keyboardH + 'px';
    els.app.style.setProperty('--fam-win-h', winH + 'px');
    els.app.dataset.theme = effectiveTheme();
    els.app.dataset.fontScale = String(state.fontScale);
    els.app.dataset.reducedMotion = String(state.reducedMotion);
    els.app.dataset.focused = String(state.focused);
    els.device.dataset.focused = String(state.focused);
    Fam.layout.configure({
      width: state.w, height: winH, posture, hinge: hingeFor(posture, state.w, winH),
      fontScale: state.fontScale, theme: effectiveTheme(), reducedMotion: state.reducedMotion, focused: state.focused, glyph24: Fam.shell.isReady() ? Fam.shell.measureGlyphs() : 0,
    });
    fit();
    Fam.layout.configure({ glyph24: Fam.shell.measureGlyphs() });
    Fam.bus.emit('device:change', Object.assign({}, state));
  }

  function fit() {
    const stage = els.stage;
    const devW = state.w + 2 * BEZEL;
    const devH = state.h + Fam.config.statusbarHeight + 2 * BEZEL;
    const availW = Math.max(1, stage.clientWidth - 2 * STAGE_PADDING);
    const availH = Math.max(1, stage.clientHeight - 2 * STAGE_PADDING);
    scale = Math.max(MIN_SCALE, Math.min(1, availW / devW, availH / devH));
    els.device.style.transform = 'scale(' + scale + ')';
    els.wrap.style.width = Math.round(devW * scale) + 'px';
    els.wrap.style.height = Math.round(devH * scale) + 'px';
  }

  function build(stage) {
    els.stage = stage;
    els.statusbar = h('div', { class: 'fam-statusbar', role: 'status', 'aria-label': 'Device status bar' });
    els.time = h('span', { class: 'fam-statusbar__time' });
    els.icons = h('span', { class: 'fam-statusbar__icons' });
    els.statusbar.append(els.time, els.icons, h('span', { class: 'fam-statusbar__sys', 'aria-hidden': 'true' }, Fam.icon('broadcast', { size: 12 }), Fam.icon('circle-large-filled', { size: 12 })));
    els.statusbar.addEventListener('click', (e) => { if (!e.target.closest('button, a, [role="button"]')) Fam.shell.tapTop(); });
    els.app = h('div', { class: 'fam-app', id: 'fam-app' });
    const handle = h('div', { class: 'fam-resize', role: 'separator', 'aria-label': 'Resize window (desktop preset)', title: 'Drag to resize' });
    els.kbd = h('div', { class: 'fam-kbd', 'aria-hidden': 'true', hidden: true });
    els.device = h('div', { class: 'fam-device' }, els.statusbar, els.app, els.kbd, handle);
    els.wrap = h('div', { class: 'fam-device-wrap' }, els.device);
    stage.append(els.wrap);
    Fam.shell.setStatusbar(els.icons);
    new ResizeObserver(fit).observe(stage);
    bindResize(handle);
    Fam.bus.on('clock:minute', updateTime);
    Fam.bus.on('app:reset', updateTime);
    Fam.store.subscribe('settings.theme', () => { els.app.dataset.theme = effectiveTheme(); document.documentElement.dataset.theme = effectiveTheme(); Fam.layout.configure({ theme: effectiveTheme() }); });
    return els.app;
  }

  function updateTime() { els.time.textContent = Fam.format.time(Fam.clock.now()); }

  function bindResize(handle) {
    handle.addEventListener('pointerdown', (e) => {
      if (state.presetId !== 'desktop') return;
      e.preventDefault();
      handle.setPointerCapture(e.pointerId);
      const sx = e.clientX; const sy = e.clientY; const w0 = state.w; const h0 = state.h;
      const move = (ev) => Fam.device.setSize(w0 + (ev.clientX - sx) / scale, h0 + (ev.clientY - sy) / scale, true);
      const up = () => { handle.removeEventListener('pointermove', move); handle.removeEventListener('pointerup', up); };
      handle.addEventListener('pointermove', move);
      handle.addEventListener('pointerup', up);
    });
  }

  Fam.device = {
    PRESETS,
    build,
    start() { updateTime(); pushLayout(); },
    state() { return Object.assign({}, state); },
    scale() { return scale; },
    appEl() { return els.app; },
    setPreset(id) {
      const p = PRESETS.find((x) => x.id === id);
      if (!p) throw new Error('Unknown preset ' + id);
      state = Object.assign({}, state, { presetId: id, w: p.w, h: p.h });
      els.app.parentElement.dataset.preset = id;
      pushLayout();
    },
    setSize(w, hgt, keepPreset) {
      const min = Fam.config;
      state = Object.assign({}, state, {
        presetId: keepPreset ? state.presetId : 'desktop',
        w: Math.max(min.minWindowWidth, Math.round(w)), h: Math.max(min.minWindowHeight, Math.round(hgt)),
      });
      pushLayout();
    },
    set(partial) { state = Object.assign({}, state, partial); pushLayout(); },
    // The simulated on-screen keyboard: the window shrinks by Fam.config.softKeyboardHeight and the bars ride above it.
    setKeyboard(open) { state = Object.assign({}, state, { keyboard: Boolean(open) }); pushLayout(); },
    // Fine pointer: the desktop window or an attached hardware keyboard. Everything else is touch-first.
    pointerFine() { return state.presetId === 'desktop' || Fam.store.get('ui.hardwareKeyboard') === true; },
    phoneLocked() { return state.phoneLocked; },
    setPhoneLocked(v) { state = Object.assign({}, state, { phoneLocked: Boolean(v) }); Fam.bus.emit('device:change', { phoneLocked: state.phoneLocked }); },
    setKeyguardHandler(fn) { keyguardHandler = fn; },
    requestUnlock() {
      if (!state.phoneLocked) return Promise.resolve(true);
      const done = keyguardHandler ? keyguardHandler() : Promise.resolve(true);
      return done.then((ok) => { if (ok) Fam.device.setPhoneLocked(false); return Boolean(ok); });
    },
    relayout() { pushLayout(); },
  };
}(window.Fam = window.Fam || {}));
