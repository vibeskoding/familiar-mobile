'use strict';
// Generates js/lib/system-14.js (the code colour themes: data only) from the npm package tm-themes (MIT; each theme keeps the licence of its own repository).
//   node tools/gen-code-themes.js <dir of the unpacked npm package tm-themes> [--check] [--report]
// A theme is reduced to the roles the prototype paints (--fam-code-*): background, text, keyword, control, string, number, comment, function, type,
// variable, tag, attribute and the diff tints. Each role takes the colour of the theme's own TextMate rule for the matching scope (most specific rule wins).
// A role colour below MIN_CONTRAST against the background is moved along its lightness (hue and saturation kept) to the least change that reaches it;
// the original is kept in `adjusted` so nothing is hidden. Only themes with an MIT, BSD or Apache-2.0 licence in the package table are accepted.
const fs = require('fs');
const path = require('path');

const OUT = path.resolve(__dirname, '..', 'js', 'lib', 'system-14.js');
const MIN_CONTRAST = 4.5;
const TARGET_CONTRAST = 4.8; // a little above the gate, so a tinted diff line still passes
const DIFF_LINE_ALPHA = 0.1;
const DIFF_WORD_ALPHA = 0.2;
const TINT_DARK_CEILING = 0.4;
const TINT_LIGHT_FLOOR = 0.6;
const SURFACE_PASSES = 4;
const HOVER_ALPHA = 0.1;
const ALLOWED_LICENCE = /^(MIT|BSD-[23]-Clause|Apache-2\.0)$/;

// family -> display name and its variants (package theme id, label inside the family). The first variant of each mode is what "follow app light and dark" uses.
const FAMILIES = [
  { id: 'vscode', name: 'VS Code', variants: [['light-plus', 'Light+'], ['dark-plus', 'Dark+']] },
  { id: 'github', name: 'GitHub', variants: [['github-light', 'Light'], ['github-light-high-contrast', 'Light high contrast'], ['github-dark', 'Dark'], ['github-dark-dimmed', 'Dark dimmed'], ['github-dark-high-contrast', 'Dark high contrast']] },
  { id: 'one', name: 'One (Atom)', variants: [['one-light', 'One Light'], ['one-dark-pro', 'One Dark']] },
  { id: 'dracula', name: 'Dracula', variants: [['dracula', 'Dracula'], ['dracula-soft', 'Dracula Soft']] },
  { id: 'monokai', name: 'Monokai', variants: [['monokai', 'Monokai']] },
  { id: 'solarized', name: 'Solarized', variants: [['solarized-light', 'Light'], ['solarized-dark', 'Dark']] },
  { id: 'nord', name: 'Nord', variants: [['nord', 'Nord']] },
  { id: 'tokyo-night', name: 'Tokyo Night', variants: [['tokyo-night', 'Tokyo Night']] },
  { id: 'catppuccin', name: 'Catppuccin', variants: [['catppuccin-latte', 'Latte'], ['catppuccin-mocha', 'Mocha'], ['catppuccin-macchiato', 'Macchiato'], ['catppuccin-frappe', 'Frapp\u00e9']] },
  { id: 'gruvbox', name: 'Gruvbox', variants: [['gruvbox-light-medium', 'Light'], ['gruvbox-dark-medium', 'Dark']] },
  { id: 'material', name: 'Material', variants: [['material-theme-lighter', 'Lighter'], ['material-theme', 'Default'], ['material-theme-darker', 'Darker'], ['material-theme-ocean', 'Ocean'], ['material-theme-palenight', 'Palenight']] },
  { id: 'night-owl', name: 'Night Owl', variants: [['night-owl-light', 'Night Owl Light'], ['night-owl', 'Night Owl']] },
  { id: 'ayu', name: 'Ayu', variants: [['ayu-light', 'Light'], ['ayu-dark', 'Dark'], ['ayu-mirage', 'Mirage']] },
  { id: 'rose-pine', name: 'Ros\u00e9 Pine', variants: [['rose-pine-dawn', 'Dawn'], ['rose-pine', 'Ros\u00e9 Pine'], ['rose-pine-moon', 'Moon']] },
  { id: 'everforest', name: 'Everforest', variants: [['everforest-light', 'Light'], ['everforest-dark', 'Dark']] },
  { id: 'vitesse', name: 'Vitesse', variants: [['vitesse-light', 'Light'], ['vitesse-dark', 'Dark'], ['vitesse-black', 'Black']] },
];

// role -> scopes to look up, first one with a rule wins.
const ROLE_SCOPES = {
  keyword: ['storage.type', 'keyword', 'storage'],
  control: ['keyword.control', 'keyword'],
  string: ['string', 'string.quoted'],
  number: ['constant.numeric', 'constant'],
  comment: ['comment'],
  function: ['entity.name.function', 'support.function', 'meta.function-call'],
  type: ['entity.name.type', 'entity.name.class', 'support.class', 'support.type'],
  variable: ['variable', 'variable.other', 'variable.other.readwrite'],
  tag: ['entity.name.tag', 'meta.tag'],
  attribute: ['entity.other.attribute-name'],
};
const ROLES = Object.keys(ROLE_SCOPES);

// ---- colour maths (WCAG 2.x) ---------------------------------------------------------------------------------------------
const hexToRgb = (hex) => {
  let h = String(hex).trim().replace('#', '');
  if (h.length === 3 || h.length === 4) h = h.split('').map((c) => c + c).join('');
  if (!/^[0-9a-f]{6}([0-9a-f]{2})?$/i.test(h)) return null;
  return { r: parseInt(h.slice(0, 2), 16), g: parseInt(h.slice(2, 4), 16), b: parseInt(h.slice(4, 6), 16), a: h.length === 8 ? parseInt(h.slice(6, 8), 16) / 255 : 1 };
};
const toHex = (c) => '#' + [c.r, c.g, c.b].map((v) => Math.round(Math.max(0, Math.min(255, v))).toString(16).padStart(2, '0')).join('');
const over = (fg, bg) => ({ r: fg.r * fg.a + bg.r * (1 - fg.a), g: fg.g * fg.a + bg.g * (1 - fg.a), b: fg.b * fg.a + bg.b * (1 - fg.a), a: 1 });
const lin = (v) => { const s = v / 255; return s <= 0.03928 ? s / 12.92 : ((s + 0.055) / 1.055) ** 2.4; };
const luminance = (c) => 0.2126 * lin(c.r) + 0.7152 * lin(c.g) + 0.0722 * lin(c.b);
const contrast = (a, b) => { const la = luminance(a); const lb = luminance(b); return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05); };
function rgbToHsl({ r, g, b }) {
  const rn = r / 255; const gn = g / 255; const bn = b / 255;
  const max = Math.max(rn, gn, bn); const min = Math.min(rn, gn, bn); const l = (max + min) / 2; const d = max - min;
  if (!d) return { h: 0, s: 0, l };
  const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
  let hue = max === rn ? (gn - bn) / d + (gn < bn ? 6 : 0) : max === gn ? (bn - rn) / d + 2 : (rn - gn) / d + 4;
  hue /= 6;
  return { h: hue, s, l };
}
function hslToRgb({ h, s, l }) {
  const f = (p, q, t) => { let tt = t; if (tt < 0) tt += 1; if (tt > 1) tt -= 1; if (tt < 1 / 6) return p + (q - p) * 6 * tt; if (tt < 1 / 2) return q; if (tt < 2 / 3) return p + (q - p) * (2 / 3 - tt) * 6; return p; };
  if (!s) return { r: l * 255, g: l * 255, b: l * 255, a: 1 };
  const q = l < 0.5 ? l * (1 + s) : l + s - l * s; const p = 2 * l - q;
  return { r: f(p, q, h + 1 / 3) * 255, g: f(p, q, h) * 255, b: f(p, q, h - 1 / 3) * 255, a: 1 };
}
// The least lightness change (hue and saturation kept) that reaches `target` against `bg`; 15 bisection steps are far below one colour step.
function reach(color, bg, target) {
  if (contrast(color, bg) >= target) return color;
  const hsl = rgbToHsl(color);
  const towardLight = luminance(bg) < 0.5;
  let lo = hsl.l; let hi = towardLight ? 1 : 0;
  if (contrast(hslToRgb({ h: hsl.h, s: hsl.s, l: hi }), bg) < target) return towardLight ? { r: 255, g: 255, b: 255, a: 1 } : { r: 0, g: 0, b: 0, a: 1 };
  for (let i = 0; i < 15; i += 1) {
    const mid = (lo + hi) / 2;
    if (contrast(hslToRgb({ h: hsl.h, s: hsl.s, l: mid }), bg) >= target) hi = mid; else lo = mid;
  }
  return hslToRgb({ h: hsl.h, s: hsl.s, l: hi });
}

// ---- theme reading ---------------------------------------------------------------------------------------------------------
function rulesOf(theme) {
  const out = [];
  (theme.tokenColors || theme.settings || []).forEach((rule) => {
    const fg = rule.settings && rule.settings.foreground;
    if (!fg || !rule.scope) return;
    (Array.isArray(rule.scope) ? rule.scope : String(rule.scope).split(',')).forEach((s) => out.push({ scope: s.trim(), fg }));
  });
  return out;
}
// The colour of the most specific rule whose scope is the wanted scope or one of its parents; a later rule wins a tie.
function colourForScope(rules, wanted) {
  let best = null;
  rules.forEach((r) => { if ((wanted === r.scope || wanted.startsWith(r.scope + '.')) && (!best || r.scope.length >= best.scope.length)) best = r; });
  return best ? best.fg : null;
}
const globalSetting = (theme, key) => {
  const first = (theme.tokenColors || theme.settings || []).find((r) => !r.scope && r.settings && r.settings[key]);
  return first ? first.settings[key] : null;
};

const pkgDir = process.argv[2] && !process.argv[2].startsWith('--') ? path.resolve(process.argv[2]) : null;
if (!pkgDir) { console.error('usage: node tools/gen-code-themes.js <tm-themes package dir> [--check] [--report]'); process.exit(2); }
const pkg = JSON.parse(fs.readFileSync(path.join(pkgDir, 'package.json'), 'utf8'));
const readme = fs.readFileSync(path.join(pkgDir, 'README.md'), 'utf8');
const provenance = {};
readme.split('\n').forEach((line) => {
  const m = line.match(/^\| (.+?) \| `([^`]+)` \| \[([^\]]+)\]\(([^)]+)\) \| \[([^\]]+)\]\(/);
  if (m) provenance[m[2]] = { name: m[1], repo: m[3], url: m[4], licence: m[5] };
});

const variants = {};
const report = [];
FAMILIES.forEach((family) => family.variants.forEach(([themeId, label]) => {
  const src = provenance[themeId];
  if (!src) throw new Error('no provenance row for ' + themeId);
  if (!ALLOWED_LICENCE.test(src.licence)) throw new Error(themeId + ' has licence ' + src.licence + ': not MIT, BSD or Apache-2.0');
  const theme = JSON.parse(fs.readFileSync(path.join(pkgDir, 'themes', themeId + '.json'), 'utf8'));
  const colors = theme.colors || {};
  const bg = hexToRgb(colors['editor.background'] || globalSetting(theme, 'background'));
  const fgRaw = hexToRgb(colors['editor.foreground'] || globalSetting(theme, 'foreground'));
  if (!bg || !fgRaw) throw new Error(themeId + ': no editor background or foreground');
  const bgSolid = over(bg, { r: 255, g: 255, b: 255, a: 1 });
  const rules = rulesOf(theme);
  const mode = theme.type === 'light' ? 'light' : 'dark';
  const entry = { id: themeId, family: family.id, label, name: family.variants.length === 1 ? family.name : (label.startsWith(family.name.split(' (')[0]) ? label : family.name + ' ' + label), mode, source: src.repo, licence: src.licence, bg: toHex(bgSolid) };
  // Diff tints: the hue of the theme's own added/removed colour (gutter, git decoration, terminal green and red, then the diff editor), at the alphas the
  // prototype already uses. Lightness is capped (dark themes) or floored (light themes) so a tint never moves the background far from the theme's own.
  const tint = (keys, fallback) => {
    const k = keys.find((x) => colors[x] && hexToRgb(colors[x]));
    const hsl = rgbToHsl(hexToRgb(k ? colors[k] : fallback));
    const l = mode === 'light' ? Math.max(hsl.l, TINT_LIGHT_FLOOR) : Math.min(hsl.l, TINT_DARK_CEILING);
    return hslToRgb({ h: hsl.h, s: hsl.s, l });
  };
  const add = tint(['editorGutter.addedBackground', 'gitDecoration.addedResourceForeground', 'terminal.ansiGreen', 'diffEditor.insertedTextBackground'], mode === 'light' ? '#2da44e' : '#3fb950');
  const del = tint(['editorGutter.deletedBackground', 'gitDecoration.deletedResourceForeground', 'terminal.ansiRed', 'diffEditor.removedTextBackground'], mode === 'light' ? '#cf222e' : '#f85149');
  const alpha = (c, a) => toHex(c) + Math.round(a * 255).toString(16).padStart(2, '0');
  entry.diffAdd = alpha(add, DIFF_LINE_ALPHA); entry.diffRemove = alpha(del, DIFF_LINE_ALPHA); entry.diffAddWord = alpha(add, DIFF_WORD_ALPHA); entry.diffRemoveWord = alpha(del, DIFF_WORD_ALPHA);
  // The gate is on the editor background (the surface almost all text sits on). The 10 % line tints are checked and reported; the 20 % word tints
  // always lower contrast (VS Code Light+ itself drops to 3.3:1 there), so they are reported, not enforced.
  const lineSurfaces = [over(hexToRgb(entry.diffAdd), bgSolid), over(hexToRgb(entry.diffRemove), bgSolid)];
  const wordSurfaces = [over(hexToRgb(entry.diffAddWord), lineSurfaces[0]), over(hexToRgb(entry.diffRemoveWord), lineSurfaces[1])]; // a word tint sits on its line tint
  const worstOn = (c, surfaces) => Math.min(...surfaces.map((x) => contrast(c, x)));
  const adjusted = {};
  // Diff rows are drawn in the plain text colour, so `text` must also pass on every tint; the comment colour doubles as the muted colour of line numbers, signs and
  // hunk headers, so it must pass on the line tints and the hover tint; the other syntax roles are held to the background only.
  const put = (role, raw, surfaces) => {
    const original = over(hexToRgb(raw) || fgRaw, bgSolid);
    let c = original;
    const need = surfaces || [bgSolid];
    for (let i = 0; i < SURFACE_PASSES && worstOn(c, need) < MIN_CONTRAST; i += 1) need.forEach((x) => { c = reach(c, x, TARGET_CONTRAST); });
    if (toHex(c) !== toHex(original)) adjusted[role] = toHex(original);
    entry[role] = toHex(c);
  };
  put('text', toHex(over(fgRaw, bgSolid)), [bgSolid].concat(lineSurfaces, wordSurfaces));
  const hoverSurface = over({ ...hexToRgb(entry.text), a: HOVER_ALPHA }, bgSolid); // --fam-code-hover: the text colour at 10 % over the background
  ROLES.forEach((role) => {
    let raw = null;
    for (const scope of ROLE_SCOPES[role]) { raw = colourForScope(rules, scope); if (raw) break; }
    if (role === 'control' && !raw) raw = entry.keyword;
    put(role, raw || toHex(over(fgRaw, bgSolid)), role === 'comment' ? [bgSolid].concat(lineSurfaces, [hoverSurface]) : undefined);
  });
  if (Object.keys(adjusted).length) entry.adjusted = adjusted;
  const all = ['text'].concat(ROLES).map((r) => hexToRgb(entry[r]));
  report.push({ id: themeId, mode, adjusted: Object.keys(adjusted).length, minOnBg: Number(Math.min(...all.map((c) => contrast(c, bgSolid))).toFixed(2)),
    minOnLineTint: Number(Math.min(...all.map((c) => worstOn(c, lineSurfaces))).toFixed(2)), minOnWordTint: Number(Math.min(...all.map((c) => worstOn(c, wordSurfaces))).toFixed(2)) });
  variants[themeId] = entry;
}));

const families = FAMILIES.map((f) => ({ id: f.id, name: f.name, variants: f.variants.map((v) => v[0]) }));
const header = "(function (Fam) {\n  'use strict';\n"
  + '  // Generated by tools/gen-code-themes.js from tm-themes ' + pkg.version + ' (MIT; every theme keeps the licence of its own repository, listed per variant and in NOTICE.md section 5). Do not edit.\n'
  + '  // Fam.codeThemes: families (id, name, variants; the first of each mode is the pair default) and variants (id -> colours for the --fam-code-* roles; adjusted = roles whose\n'
  + '  // original colour was below 4.5:1 against the background and was moved to the least lightness change that reaches it; the original value is kept).\n';
const text = header + '  Fam.codeThemes = Object.freeze({\n    source: ' + JSON.stringify({ package: 'tm-themes', version: pkg.version, minContrast: MIN_CONTRAST }) + ',\n    families: ' + JSON.stringify(families) + ',\n    variants: ' + JSON.stringify(variants) + ',\n  });\n}(window.Fam = window.Fam || {}));\n';

if (process.argv.includes('--report')) console.log(JSON.stringify(report, null, 1));
if (process.argv.includes('--check')) {
  const current = fs.existsSync(OUT) ? fs.readFileSync(OUT, 'utf8') : '';
  if (current !== text) { console.error('system-14.js is not what the generator produces'); process.exit(1); }
  console.log('system-14.js matches the generator');
} else {
  fs.writeFileSync(OUT, text);
  console.log('families', families.length, 'variants', Object.keys(variants).length, 'bytes', text.length);
}
