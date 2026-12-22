(function (Fam) {
  'use strict';
  // Layout control panel and simulator controls, outside the device frame.
  const h = Fam.h;
  const FORCE_STATES = ['auto', 'empty', 'loading', 'error', 'offline', 'reconnecting', 'stale', 'partial'];
  const FONT_SCALES = [{ id: '1', label: '100 %' }, { id: '1.3', label: '130 %' }, { id: '2', label: '200 %' }];
  const OS_LEVELS = [14, 15, 16, 17];
  const BACKGROUND_SHORT_MS = 120000;
  const BACKGROUND_LONG_MS = 360000;
  let simBox = null;

  function group(title, ...children) {
    return h('fieldset', { class: 'fam-panel__group' }, h('legend', null, title), ...children);
  }
  function btn(label, onClick, extra) {
    return h('button', { type: 'button', class: ['fam-panel__btn', extra || ''], on: { click: onClick } }, label);
  }
  function toggle(label, checked, onChange) {
    const input = h('input', { type: 'checkbox', checked: Boolean(checked), on: { change: () => onChange(input.checked) } });
    return h('label', { class: 'fam-panel__check' }, input, h('span', null, label));
  }
  function selectRow(label, options, value, onChange) {
    const sel = h('select', { on: { change: () => onChange(sel.value) } }, options.map((o) => h('option', { value: o.id, selected: String(o.id) === String(value) }, o.label)));
    return h('label', { class: 'fam-panel__field' }, h('span', null, label), sel);
  }
  function uiSet(key, value) { Fam.store.set('ui.' + key, value); }

  function presetButtons() {
    const wrap = h('div', { class: 'fam-panel__grid' });
    Fam.device.PRESETS.forEach((p) => {
      const b = btn(p.label + ' ' + p.w + '\u00d7' + p.h, () => { Fam.device.setPreset(p.id); sync(); }, 'fam-panel__preset');
      b.dataset.preset = p.id;
      wrap.append(b);
    });
    return wrap;
  }

  function sizeFields() {
    const w = h('input', { type: 'number', min: Fam.config.minWindowWidth, 'aria-label': 'Window width in dp', class: 'fam-panel__num' });
    const hh = h('input', { type: 'number', min: Fam.config.minWindowHeight, 'aria-label': 'Window height in dp', class: 'fam-panel__num' });
    const apply = () => Fam.device.setSize(Number(w.value), Number(hh.value));
    const row = h('div', { class: 'fam-panel__size' }, w, h('span', null, '\u00d7'), hh, h('span', null, 'dp'), btn('Apply', apply));
    row.sync = () => { const s = Fam.device.state(); w.value = s.w; hh.value = s.h; };
    return row;
  }

  function scriptList() {
    const list = h('ul', { class: 'fam-panel__scripts' });
    const redraw = () => {
      Fam.clear(list);
      Fam.scripts.list().forEach((s) => {
        const b = btn(s.id + ' ' + s.title, () => { Fam.scripts.run(s.id); }, s.running ? 'is-running' : '');
        if (s.description) b.title = s.description;
        list.append(h('li', null, b));
      });
      if (!list.firstChild) list.append(h('li', { class: 'fam-panel__hint' }, 'No scripts registered yet.'));
    };
    ['script:register', 'script:start', 'script:stop'].forEach((e) => Fam.bus.on(e, redraw));
    redraw();
    return list;
  }

  function sync() {
    const s = Fam.device.state();
    document.querySelectorAll('.fam-panel__preset').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.preset === s.presetId)));
    if (simBox && simBox.size) simBox.size.sync();
  }

  function build(host) {
    simBox = { size: sizeFields() };
    const clockOut = h('output', { class: 'fam-panel__clock', 'aria-live': 'off' });
    const say = h('p', { class: 'fam-panel__say', role: 'status' });
    const updateClock = () => { const s = Fam.clock.stats(); clockOut.textContent = Fam.format.dateTime(s.now) + (s.paused ? ' (paused)' : ' (x' + s.speed + ')') + ' timers ' + s.pending; };
    ['clock:minute', 'clock:play', 'clock:pause', 'clock:speed', 'clock:reset', 'app:reset'].forEach((e) => Fam.bus.on(e, updateClock));
    Fam.bus.on('script:say', (e) => { say.textContent = e.id + ': ' + e.text; });
    const stateNow = Fam.device.state();
    const panel = h('aside', { class: 'fam-panel', 'aria-label': 'Layout and simulator controls' },
      h('h1', { class: 'fam-panel__title' }, 'Familiar for Mobile prototype'),
      h('p', { class: 'fam-panel__hint' }, 'Fake data. Nothing connects to a network.'),
      group('Device', presetButtons(), simBox.size),
      group('Appearance',
        selectRow('Theme', [{ id: 'light', label: 'Light' }, { id: 'dark', label: 'Dark' }], stateNow.theme, (v) => Fam.device.set({ theme: v })),
        selectRow('Font scale', FONT_SCALES, String(stateNow.fontScale), (v) => Fam.device.set({ fontScale: Number(v) })),
        toggle('Reduced motion', stateNow.reducedMotion, (v) => Fam.device.set({ reducedMotion: v })),
        toggle('Window focused', stateNow.focused, (v) => Fam.device.set({ focused: v }))),
      group('Simulator',
        h('div', { class: 'fam-panel__row' },
          btn('Pause', () => Fam.clock.pause()), btn('Play', () => { Fam.clock.setSpeed(1); Fam.clock.play(); }), btn('\u00d74', () => { Fam.clock.setSpeed(4); Fam.clock.play(); })),
        h('div', { class: 'fam-panel__row' }, btn('+1 min', () => Fam.clock.advance(60000)), btn('+1 h', () => Fam.clock.advance(3600000)), btn('Reset data', () => Fam.app.reset())),
        clockOut, say),
      group('Device state',
        h('div', { class: 'fam-panel__row' }, btn('Lock app', () => Fam.lock.lock()), btn('Unlock app', () => Fam.lock.unlock())),
        toggle('Phone locked (keyguard)', Fam.device.phoneLocked(), (v) => Fam.device.setPhoneLocked(v)),
        h('div', { class: 'fam-panel__row' }, btn('Open shade', () => Fam.notify.openShade()), btn('Close shade', () => Fam.notify.closeShade())),
        btn('Send app to background, return after 2 min', () => Fam.app.backgroundFor(BACKGROUND_SHORT_MS)),
        btn('Send app to background, return after 6 min', () => Fam.app.backgroundFor(BACKGROUND_LONG_MS)),
        selectRow('Biometric result', Fam.biometric.MODES.map((m) => ({ id: m, label: m })), Fam.biometric.mode, (v) => { Fam.biometric.mode = v; })),
      group('Conditions',
        selectRow('Force state', FORCE_STATES.map((s) => ({ id: s, label: s })), 'auto', (v) => uiSet('forceState', v)),
        toggle('Hardware keyboard attached', false, (v) => uiSet('hardwareKeyboard', v)),
        toggle('On-screen keyboard open (window shrinks)', false, (v) => Fam.device.setKeyboard(v)),
        toggle('Show Later features', false, (v) => uiSet('showLater', v)),
        toggle('Device supports HEIF', false, (v) => uiSet('deviceHeif', v)),
        toggle('Security update variant', false, (v) => uiSet('securityUpdate', v)),
        selectRow('Android OS level', OS_LEVELS.map((n) => ({ id: n, label: String(n) })), 16, (v) => uiSet('osLevel', Number(v))),
        h('div', { class: 'fam-panel__row' }, btn('Start as new user', () => Fam.app.startAsNewUser()), btn('Restore data', () => Fam.app.reset()))),
      group('Interaction scripts', scriptList()),
      group('Tools', btn('Debug overlay (Ctrl+Shift+D)', () => Fam.debug.toggle())));
    host.append(panel);
    updateClock();
    sync();
    Fam.bus.on('device:change', sync);
  }

  Fam.panel = { build, FORCE_STATES };
}(window.Fam = window.Fam || {}));
