'use strict';
// Acceptance engine: declarative click-path steps, driven in one Chromium via Playwright from file://.
// A check is {id, us[], sc[], area, title, presets, steps[]}; a step is [op, a, b, opts?]. Each step renders to a
// human sentence (used for ACCEPTANCE.md) and runs against the live prototype (used by acceptance.js).

const PRESET_SETS = {
  P: ['phone'],
  N: ['phone', 'tablet-landscape'],
  CORE: ['phone', 'fold-book', 'tablet-landscape', 'fold-tabletop'],
  ALL: ['phone', 'phone-land', 'fold-folded', 'fold-book', 'fold-tabletop', 'tablet-portrait', 'tablet-landscape', 'desktop', 'split', 'phone:dark', 'phone:fs2', 'tablet-landscape:dark'],
};
const PRESET_NAMES = { phone: 'Phone compact 360x800', 'phone-land': 'Phone landscape 800x360', 'fold-folded': 'Foldable folded', 'fold-book': 'Foldable book 840x900', 'fold-tabletop': 'Foldable tabletop 840x800', 'tablet-portrait': 'Tablet portrait 800x1280', 'tablet-landscape': 'Tablet landscape 1280x800', desktop: 'Desktop 1024x700', split: 'Split-screen 640x800' };

function expandPresets(spec) {
  if (Array.isArray(spec)) return spec;
  return PRESET_SETS[spec || 'P'] || [spec];
}

// ---- human rendering of steps ----
const q = (s) => '"' + String(s).replace(/^=/, '') + '"';
const HUMAN = {
  go: (a) => 'Open route ' + a + ' (deep link, same as a notification or shortcut)',
  tap: (a) => 'Tap ' + q(a),
  tapunless: (a, b) => 'Tap ' + q(a) + ' only if ' + q(b) + ' is not visible within 1 s (fallback until SC-43 opens SC-73 by itself)',
  tripleclick: (a) => 'Triple-click (select the paragraph) ' + q(a),
  tapif: (a) => 'Tap ' + q(a) + ' if it is shown within 1 s (optional confirmation)',
  hold: (a) => 'Press and hold (touch long-press, 0.7 s) ' + q(a),
  longpress: (a) => 'Long-press (right-click) ' + q(a),
  type: (a, b) => 'Type ' + q(b) + ' into field ' + q(a),
  press: (a) => 'Press key ' + a,
  see: (a) => 'Expect visible: ' + q(a),
  notsee: (a) => 'Expect NOT visible: ' + q(a),
  adv: (a) => 'Advance the simulated clock ' + a + ' ms',
  script: (a) => 'Panel > Interaction scripts > run ' + a,
  panel: (a) => 'Panel button ' + q(a),
  toggle: (a, b) => 'Panel toggle ' + q(a) + ' = ' + b,
  select: (a, b) => 'Panel select ' + q(a) + ' = ' + q(b),
  preset: (a) => 'Switch layout preset to ' + (PRESET_NAMES[a] || a),
  theme: (a) => 'Switch theme to ' + a,
  font: (a) => 'Switch font scale to ' + a,
  layout: (a) => 'Expect layout ' + JSON.stringify(a),
  focus: (a) => 'Expect keyboard focus on ' + q(a),
  assert: (a) => 'Assert: ' + a,
  do: (a) => 'Do: ' + a,
  input: (a) => 'With the real mouse, touch or keyboard, at real speed: ' + a,
  newuser: () => 'Panel > Start as new user',
  scrollto: (a) => 'Scroll the transcript or list until visible: ' + q(a),
  drag: (a, b) => 'Drag ' + q(a) + ' onto ' + q(b),
  count: (a, b) => 'Expect ' + b + ' visible matches of ' + q(a),
  stored: (a, b) => 'Expect store ' + a + ' = ' + JSON.stringify(b),
};
function human(step) { const [op, a, b] = step; return (HUMAN[op] || (() => op))(a, b); }

// ---- in-page helpers, injected before any page script ----
const INIT_SCRIPT = `(() => {
  const A = window.__acc = {};
  const norm = (s) => String(s || '').replace(/\\s+/g, ' ').trim();
  const lower = (s) => norm(s).toLowerCase();
  A.norm = norm;
  const SEL = 'button,a[href],[role=button],[role=tab],[role=menuitem],[role=menuitemradio],[role=menuitemcheckbox],[role=option],[role=radio],[role=checkbox],[role=switch],[role=link],[role=row],[role=listitem],[role=treeitem],[role=gridcell],summary,input,select,textarea,[tabindex],[contenteditable=true],li,[data-testid]';
  const IMPLICIT = { button: 'button', a: 'link', input: 'field', textarea: 'field', select: 'field', li: 'listitem', summary: 'button' };
  const isVisible = (el) => {
    const r = el.getBoundingClientRect();
    if (r.width < 1 || r.height < 1) return false;
    const cs = getComputedStyle(el);
    if (cs.visibility === 'hidden' || cs.display === 'none' || Number(cs.opacity) === 0) return false;
    return !el.closest('[hidden],[inert],[aria-hidden="true"]');
  };
  A.isVisible = isVisible;
  const nameOf = (el) => {
    const out = [];
    const al = el.getAttribute('aria-label'); if (al) out.push(al);
    const lb = el.getAttribute('aria-labelledby');
    if (lb) out.push(lb.split(/\\s+/).map((id) => (document.getElementById(id) || {}).textContent || '').join(' '));
    if (el.labels && el.labels.length) out.push(Array.from(el.labels).map((l) => l.textContent).join(' '));
    const lab = el.closest && el.closest('label'); if (lab && !el.labels) out.push(lab.textContent);
    out.push(el.innerText || el.textContent || '');
    ['title', 'placeholder', 'value', 'data-testid', 'alt'].forEach((k) => { const v = el.getAttribute(k); if (v) out.push(v); });
    return out.map(norm).filter(Boolean);
  };
  const ROLE = (el) => (el.isContentEditable || /^(textbox|searchbox|combobox)$/.test(el.getAttribute('role') || '') ? 'field' : el.getAttribute('role') || IMPLICIT[el.tagName.toLowerCase()] || '');
  const excluded = (el) => el.closest('.fam-panel,.fam-panel-host,.fam-debug');
  A.parse = (spec) => {
    let role = null; let s = String(spec);
    const m = /^(button|tab|menuitem|option|radio|checkbox|switch|link|row|listitem|field|treeitem):(.*)$/.exec(s);
    if (m) { role = m[1]; s = m[2]; }
    if (s.startsWith('=')) return { role, mode: 'exact', v: lower(s.slice(1)) };
    if (/^\\/.*\\/[a-z]*$/.test(s)) { const i = s.lastIndexOf('/'); return { role, mode: 're', re: new RegExp(s.slice(1, i), s.slice(i + 1) || 'i') }; }
    return { role, mode: 'has', v: lower(s) };
  };
  const score = (m, names) => {
    let best = 0;
    for (const n of names) {
      const l = n.toLowerCase();
      let sc = 0;
      if (m.mode === 'exact') sc = l === m.v ? 4 : 0;
      else if (m.mode === 're') sc = m.re.test(n) ? 2 : 0;
      else sc = l === m.v ? 4 : l.startsWith(m.v) ? 3 : l.indexOf(m.v) >= 0 ? 1 : 0;
      if (sc > best) best = sc;
    }
    return best;
  };
  const lexGreater = (a, b) => { for (let i = 0; i < a.length; i += 1) { if (a[i] !== b[i]) return a[i] > b[i]; } return false; };
  A.modalRoot = () => { const ms = Array.from(document.querySelectorAll('[aria-modal="true"],dialog[open]')).filter(isVisible); return ms.length ? ms[ms.length - 1] : null; };
  A.find = (spec, opts) => {
    opts = opts || {};
    const m = A.parse(spec);
    const root = opts.panel ? document.querySelector('.fam-panel') : document.body;
    const modal = opts.panel ? null : A.modalRoot();
    const run = (scope) => {
      let best = null;
      Array.from(scope.querySelectorAll(SEL)).forEach((el, idx) => {
        if (!opts.panel && excluded(el)) return;
        if (!isVisible(el)) return;
        if (m.role && ROLE(el) !== m.role && !(m.role === 'row' && ROLE(el) === 'listitem')) return;
        const names = nameOf(el);
        const first = score(m, names.slice(0, 1)); // the accessible name outranks tooltips and placeholders
        const sc = first ? first + 2 : score(m, names);
        if (!sc) return;
        const interactive = /^(button|a|input|select|textarea|summary)$/i.test(el.tagName) || /button|tab|menuitem|option|radio|checkbox|switch|link|treeitem/.test(el.getAttribute('role') || '') ? 1 : 0;
        const len = names.reduce((a, n) => Math.min(a, n.length), 1e9);
        const key = [sc, interactive, -len, idx];
        if (!best || lexGreater(key, best.key)) best = { el, key };
      });
      return best && best.el;
    };
    return (modal && run(modal)) || run(root);
  };
  A.mark = (spec, opts) => {
    document.querySelectorAll('[data-acc-target]').forEach((e) => e.removeAttribute('data-acc-target'));
    const el = A.find(spec, opts);
    if (!el) return null;
    // A stuck sticky control (a pinned header or strip) is already in reach: centring it would move the scroller it is pinned in.
    const stuck = (n) => { for (let e = n; e && e !== document.body; e = e.parentElement) { if (getComputedStyle(e).position === 'sticky') return true; } return false; };
    const reachable = (n) => { const r = n.getBoundingClientRect(); const hit = document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2); return Boolean(hit) && (hit === n || n.contains(hit)); };
    if (!(stuck(el) && reachable(el))) el.scrollIntoView({ block: 'center', inline: 'center' });
    el.setAttribute('data-acc-target', '1');
    return A.describe(el);
  };
  A.describe = (el) => (el.tagName.toLowerCase() + (el.getAttribute('role') ? '[' + el.getAttribute('role') + ']' : '') + ' "' + (nameOf(el)[0] || '').slice(0, 40) + '"');
  A.text = () => {
    const parts = [];
    const stage = document.getElementById('fam-stage'); if (stage) parts.push(stage.innerText);
    Array.from(document.body.children).forEach((c) => { if (!c.classList.contains('fam-page') && !c.classList.contains('fam-debug') && c.id !== 'fam-stage') parts.push(c.innerText || ''); });
    return parts.join('\\n');
  };
  A.sees = (spec) => {
    const m = A.parse(spec); const t = A.text();
    if (m.mode === 're') return m.re.test(t);
    if (m.mode === 'exact') return t.split('\\n').some((l) => lower(l) === m.v);
    return lower(t).indexOf(m.v) >= 0;
  };
  A.count = (spec) => {
    const m = A.parse(spec); let n = 0;
    Array.from(document.getElementById('fam-app').querySelectorAll('*')).forEach((el) => {
      if (el.children.length > 0 && !/^(LI|BUTTON|A)$/.test(el.tagName)) return;
      if (!isVisible(el)) return;
      if (score(m, [norm(el.innerText)])) n += 1;
    });
    return n;
  };
  A.layoutIs = (want) => { const l = Fam.layout.get(); return Object.keys(want).every((k) => l[k] === want[k]) ? true : JSON.stringify(Object.fromEntries(Object.keys(want).map((k) => [k, l[k]]))); };
  A.when = (w) => {
    const l = Fam.layout.get();
    const map = { compact: l.sizeClass === 'compact', medium: l.sizeClass === 'medium', expanded: l.sizeClass === 'expanded', large: l.sizeClass === 'large', wide: l.sizeClass === 'expanded' || l.sizeClass === 'large', narrow: l.sizeClass === 'compact' || l.sizeClass === 'medium', bar: l.nav === 'bar', rail: l.nav === 'rail', book: l.posture === 'book', tabletop: l.posture === 'tabletop', ch: l.heightClass === 'compact', listdetail: l.listDetail, single: !l.listDetail };
    return w.split(',').every((c) => (c.startsWith('!') ? !map[c.slice(1)] : map[c]));
  };
  A.focusName = () => { const el = document.activeElement; return el && el !== document.body ? nameOf(el).join(' | ') : ''; };
  A.scroller = () => {
    const c = Array.from(document.querySelectorAll('#fam-app *')).filter((e) => isVisible(e) && e.scrollHeight > e.clientHeight + 40 && /auto|scroll/.test(getComputedStyle(e).overflowY));
    c.sort((a, b) => b.clientHeight * b.clientWidth - a.clientHeight * a.clientWidth);
    return c[0] || null;
  };
  A.scrollStep = (dir) => { const s = A.scroller(); if (!s) return false; const before = s.scrollTop; s.scrollTop += dir * s.clientHeight * 0.8; return s.scrollTop !== before; };
  A.sess = (title) => (Fam.store.get('sessions') || []).find((s) => s.title === title || s.name === title || s.id === title || s.sessionId === title || s.short === title);
  A.sid = (title) => { const s = A.sess(title); return s ? (s.id || s.sessionId) : null; };
  A.card = (id) => (Fam.store.get('cards') || []).find((c) => c.id === id);
})();`;

module.exports = { PRESET_SETS, PRESET_NAMES, expandPresets, human, INIT_SCRIPT };
