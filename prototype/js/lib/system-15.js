/*
 * system-15: code colour themes (owner: frontend, owner feedback 2026-12-22). The data is Fam.codeThemes (system-14, generated from tm-themes).
 *   Fam.lib.system.codeTheme.families()          -> [{id, name, variants: [variant], modes: ['light','dark']}]
 *   Fam.lib.system.codeTheme.variant(id)         -> variant {id, family, name, mode, bg, text, keyword, ..., adjusted?}
 *   Fam.lib.system.codeTheme.state()             -> {family, follow, variant}   (settings.codeTheme, settings.codeThemeFollow, settings.codeThemeVariant)
 *   Fam.lib.system.codeTheme.resolve(state?, mode?) -> the variant painted now: follow = the family's variant for the app mode (light or dark), else the fixed one
 *   Fam.lib.system.codeTheme.setFamily(id) / setVariant(id) / setFollow(bool)
 *   Fam.lib.system.codeTheme.label()             -> "GitHub" / "Dracula (fixed)"  (Settings value, viewer menu hint)
 *   Fam.lib.system.codeTheme.styleFor(variant)   -> inline style text of the --fam-code-* custom properties (the picker preview scopes them to itself)
 *   Fam.lib.system.codeTheme.contrast(a, b)      -> WCAG contrast ratio of two #rrggbb colours
 *   Fam.lib.system.codeTheme.type.calibrate()    -> sets --fam-code-em from the measured x-heights (boot); type.TYPE holds the 0.85-0.90 / 0.80 limits
 *   Fam.lib.system.codeTheme.apply()             -> writes <style id="fam-code-theme">; the default look (VS Code Light+/Dark+ for the app mode) writes nothing
 *                                                   and <style id="fam-reply-colours">: the 16 terminal colours, readable on the code background in use,
 *                                                   and for another theme the inline-code colour, readable on the app's surfaces (DEC-169)
 *   Fam.lib.system.codeTheme.replyColours(variant, app) -> {--name: colour}   app = {surface, fg} of the app mode, or null for the default look
 * Pairing: the first variant of each mode in a family's list is the one "follow app light and dark" uses; a family with one mode keeps it in both app modes.
 * Complexity: resolve and apply are O(variants of one family); apply runs on a setting or app theme change only.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const data = Fam.codeThemes;
  const STYLE_ID = 'fam-code-theme';
  const DEFAULT_FAMILY = 'vscode';
  const DEFAULT_VARIANT = 'dark-plus';
  const DEFAULT_LOOK = Object.freeze({ light: 'light-plus', dark: 'dark-plus' });
  const PATH = Object.freeze({ family: 'settings.codeTheme', follow: 'settings.codeThemeFollow', variant: 'settings.codeThemeVariant' });
  const VARS = Object.freeze({
    bg: '--fam-code-bg', text: '--fam-code-punct', keyword: '--fam-code-keyword', control: '--fam-code-control', string: '--fam-code-string', number: '--fam-code-number',
    comment: '--fam-code-comment', function: '--fam-code-function', type: '--fam-code-type', variable: '--fam-code-variable', tag: '--fam-code-tag', attribute: '--fam-code-attribute',
    diffAdd: '--fam-code-diff-add', diffRemove: '--fam-code-diff-remove', diffAddWord: '--fam-code-diff-add-word', diffRemoveWord: '--fam-code-diff-remove-word',
  });
  const REPLY_STYLE_ID = 'fam-reply-colours';
  const AA = 4.5;
  const MIX_STEPS = 10;
  // Terminal colours per mode, before the contrast step (our own values).
  const ANSI = Object.freeze({
    light: { black: '#333333', red: '#b3261e', green: '#0a6b3d', yellow: '#7a5200', blue: '#0451a5', magenta: '#a0178c', cyan: '#00687a', white: '#5a5a5a',
      'bright-black': '#5f5f5f', 'bright-red': '#c4281c', 'bright-green': '#0b7a45', 'bright-yellow': '#855b00', 'bright-blue': '#0b62c9', 'bright-magenta': '#b52aa0', 'bright-cyan': '#00768a', 'bright-white': '#3b3b3b' },
    dark: { black: '#9d9d9d', red: '#f48771', green: '#4ec98a', yellow: '#e2c08d', blue: '#6cb6ff', magenta: '#d99ee8', cyan: '#5fd7d7', white: '#cccccc',
      'bright-black': '#a8a8a8', 'bright-red': '#ff9f8c', 'bright-green': '#6fdea2', 'bright-yellow': '#f0d9a0', 'bright-blue': '#8cc8ff', 'bright-magenta': '#e8b5f5', 'bright-cyan': '#7ee8e8', 'bright-white': '#e8e8e8' },
  });
  const HOVER_VAR = '--fam-code-hover'; // a row hover, a hunk header: the text colour at 10 % over the code background
  const MUTED_VAR = '--fam-code-muted'; // line numbers and labels that sit on the code background: the comment colour, already at the 4.5:1 gate
  const SAMPLE_CODE = 'async function login(user: User) {\n  // retry once when slow\n  return api.post("/login", { id: user.id, tries: 2 });\n}';
  const SAMPLE_DIFF = '--- a/src/login.ts\n+++ b/src/login.ts\n@@ -1,2 +1,2 @@\n-const wait = 200;\n+const wait = 500;';

  const families = data.families.map((f) => Object.freeze({
    id: f.id, name: f.name, variants: f.variants.map((id) => data.variants[id]),
    modes: Array.from(new Set(f.variants.map((id) => data.variants[id].mode))),
  }));
  const familyById = new Map(families.map((f) => [f.id, f]));

  const get = (path) => Fam.store.get(path);
  const appMode = () => {
    const t = Fam.layout && Fam.layout.get && Fam.layout.get().theme;
    return t === 'dark' || t === 'light' ? t : (document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light');
  };

  function state() {
    const family = familyById.has(get(PATH.family)) ? get(PATH.family) : DEFAULT_FAMILY;
    const variant = data.variants[get(PATH.variant)] ? get(PATH.variant) : DEFAULT_VARIANT;
    return { family, follow: get(PATH.follow) !== false, variant };
  }

  function resolve(st, mode) {
    const s = st || state();
    const m = mode || appMode();
    if (!s.follow) return data.variants[s.variant];
    const fam = familyById.get(s.family);
    return fam.variants.find((v) => v.mode === m) || fam.variants[0];
  }

  const isDefaultLook = (variant, mode) => variant.id === DEFAULT_LOOK[mode];

  function declarations(variant) {
    const decl = Object.keys(VARS).map((role) => VARS[role] + ':' + variant[role]);
    decl.push(MUTED_VAR + ':' + variant.comment, HOVER_VAR + ':color-mix(in srgb,' + variant.text + ' 10%,' + variant.bg + ')');
    return decl.join(';');
  }

  const channels = (hex) => [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));
  const toHex = (rgb) => '#' + rgb.map((v) => Math.round(v).toString(16).padStart(2, '0')).join('');
  const mix = (a, b, share) => { const to = channels(b); return toHex(channels(a).map((v, i) => v + (to[i] - v) * share)); };

  /** `colour` moved toward `toward` only as far as it must to reach 4.5:1 on `bg`. */
  function readable(colour, bg, toward) {
    for (let step = 0; step <= MIX_STEPS; step += 1) {
      const mixed = mix(colour, toward, step / MIX_STEPS);
      if (contrast(mixed, bg) >= AA) return mixed;
    }
    return toward;
  }

  function replyColours(variant, app) {
    const palette = ANSI[variant.mode];
    const out = {};
    Object.keys(palette).forEach((name) => { out['--fam-ansi-' + name] = readable(palette[name], variant.bg.slice(0, 7), variant.text.slice(0, 7)); });
    if (app) out['--fam-ic-fg'] = readable(variant.string.slice(0, 7), app.surface, app.fg);
    return out;
  }

  // The app's own surface and text colour, read from the tokens (the darkest surface inline code sits on).
  function appColours() {
    const host = document.querySelector('.fam-app') || document.documentElement;
    const style = getComputedStyle(host);
    return { surface: style.getPropertyValue('--fam-surface-2').trim(), fg: style.getPropertyValue('--fam-fg').trim() };
  }

  function writeStyle(id, css) {
    let el = document.getElementById(id);
    if (!css) { if (el) el.remove(); return; }
    if (!el) { el = document.createElement('style'); el.id = id; document.head.append(el); }
    el.textContent = css;
  }

  // Higher specificity than the [data-theme] blocks of tokens.css, so the picked theme wins in both app modes.
  const rule = (decl) => ':root[data-theme],.fam-app[data-theme]{' + decl + '}';

  let lastKey = null;
  function apply() {
    const mode = appMode();
    const variant = resolve(state(), mode);
    const key = variant.id + '|' + mode;
    if (key === lastKey) return;
    lastKey = key;
    const standard = isDefaultLook(variant, mode);
    writeStyle(STYLE_ID, standard ? '' : rule(declarations(variant)));
    const colours = replyColours(variant, standard ? null : appColours());
    writeStyle(REPLY_STYLE_ID, rule(Object.entries(colours).map(([name, value]) => name + ':' + value).join(';')));
  }

  function setFamily(id) {
    if (!familyById.has(id)) return false;
    Fam.store.set(PATH.family, id);
    Fam.store.set(PATH.follow, true);
    apply();
    return true;
  }

  function setVariant(id) {
    const v = data.variants[id];
    if (!v) return false;
    Fam.store.set(PATH.variant, id);
    Fam.store.set(PATH.family, v.family);
    Fam.store.set(PATH.follow, false);
    apply();
    return true;
  }

  function setFollow(on) {
    const cur = resolve();
    if (on) Fam.store.set(PATH.family, cur.family);
    else Fam.store.set(PATH.variant, cur.id);
    Fam.store.set(PATH.follow, Boolean(on));
    apply();
  }

  function label() {
    const s = state();
    const cur = resolve(s);
    return s.follow ? familyById.get(s.family).name : cur.name + ' (fixed)';
  }

  // WCAG 2.x contrast ratio of two opaque #rrggbb colours.
  function luminance(hex) {
    const channel = (i) => { const v = parseInt(hex.slice(1 + i * 2, 3 + i * 2), 16) / 255; return v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4; };
    return 0.2126 * channel(0) + 0.7152 * channel(1) + 0.0722 * channel(2);
  }
  function contrast(a, b) {
    const la = luminance(a);
    const lb = luminance(b);
    return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
  }

  // ---- code type size (owner rule 2026-12-22): code x-height is 0.85-0.90 of the body x-height, line pitch at most 0.80 of the body's ----------------
  // Font-size values alone do not give that: the x-height per em differs between the UI font and the monospace font and between platforms. So the
  // glyph box of "x" is measured in both real fonts (canvas) and --fam-code-em is set so that code x-height = 0.875 of body x-height. Line pitch follows in CSS
  // (--fam-code-lh = 1.5 * 0.78 / em). O(1): two canvas measurements, run at boot.
  const TYPE = Object.freeze({ targetX: 0.875, xMin: 0.85, xMax: 0.9, pitchMax: 0.8, emMin: 0.6, emMax: 1 });
  let canvas2d = null;
  function xHeightPerPx(family) {
    if (!canvas2d) canvas2d = document.createElement('canvas').getContext('2d');
    const probePx = 200;
    canvas2d.font = probePx + 'px ' + family;
    return canvas2d.measureText('x').actualBoundingBoxAscent / probePx;
  }
  function fontFamilies() {
    const host = document.querySelector('.fam-app') || document.body;
    const body = document.createElement('div');
    body.className = 'fam-tx-assistant';
    const mono = document.createElement('span');
    mono.style.fontFamily = 'var(--fam-font-mono)';
    body.append(mono);
    body.style.cssText = 'position:absolute;visibility:hidden;pointer-events:none';
    host.append(body);
    const out = { ui: getComputedStyle(body).fontFamily, mono: getComputedStyle(mono).fontFamily };
    body.remove();
    return out;
  }
  function calibrateType() {
    const f = fontFamilies();
    const ui = xHeightPerPx(f.ui);
    const mono = xHeightPerPx(f.mono);
    if (!ui || !mono) return null;
    const em = Math.min(TYPE.emMax, Math.max(TYPE.emMin, TYPE.targetX * ui / mono));
    document.documentElement.style.setProperty('--fam-code-em', em.toFixed(4));
    return { em, uiX: ui, monoX: mono };
  }

  const bootApply = () => {
    calibrateType();
    ['family', 'follow', 'variant'].forEach((k) => Fam.store.subscribe(PATH[k], () => { lastKey = null; apply(); }));
    Fam.layout.subscribe(apply);
    Fam.bus.on('app:reset', () => { lastKey = null; apply(); });
    apply();
  };
  Fam.onBootHooks = Fam.onBootHooks || [];
  Fam.onBootHooks.push(bootApply);

  Fam.lib.system.codeTheme = {
    PATH, SAMPLE_CODE, SAMPLE_DIFF, MIN_CONTRAST: data.source.minContrast,
    families: () => families, family: (id) => familyById.get(id) || null, variant: (id) => data.variants[id] || null, state, resolve, setFamily, setVariant, setFollow, label, apply,
    styleFor: declarations, replyColours, contrast, type: { TYPE, calibrate: calibrateType, xHeightPerPx },
  };
}(window.Fam = window.Fam || {}));
