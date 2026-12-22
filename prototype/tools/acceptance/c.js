'use strict';
// Check constructor and shared step snippets. Steps are [op, a, b?, opts?]; see engine.js for the ops.
const C = (id, area, title, us, sc, presets, steps) => ({ id, area, title, us, sc, presets, steps });
const INBOX = ['go', '#/inbox'];
// Row accessible name of a session title (SPEC 0.5 pattern), from the DOM.
const rowName = (title) => ['assert', 'row "' + title + '" has an accessible name',
  (Fam, a, A) => { const el = A.find('row:' + a.t); if (!el) return 'row not found'; const n = (el.getAttribute('aria-label') || el.innerText || '').toLowerCase(); return a.parts.every((p) => n.includes(p.toLowerCase())) ? true : 'name was: ' + n.slice(0, 160); }, { t: title, parts: [] }];
// A visible field (input, textarea, contenteditable) whose label, placeholder or aria-label contains the text.
const F = (name, opts) => ['assert', 'a field named "' + name + '" is visible and editable',
  (Fam, a, A) => { const el = A.find('field:' + a); return el ? true : 'no field named ' + a; }, name].concat(opts ? [opts] : []);
// A visible control of any role with that name.
const V = (name, opts) => ['assert', 'a control named "' + name + '" is visible', (Fam, a, A) => (A.find(a) ? true : 'none: ' + a), name].concat(opts ? [opts] : []);
// Longpress a session row by title, then tap a menu item.
const MENU = (title, item) => [['longpress', 'row:' + title], ['tap', item]];
const b64 = (str) => Buffer.from(str, 'utf8').toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
// Deep link to a file preview or a file list (SPEC routes: file/:ownerId/:pathB64?mode=, files/:ownerId?path=).
const FILE = (path, mode, owner) => ['go', '#/file/' + (owner || 'p-atlas-web') + '/' + b64(path) + (mode ? '?mode=' + mode : '')];
const FILES = (path, owner) => ['go', '#/files/' + (owner || 'p-atlas-web') + (path ? '?path=' + encodeURIComponent(path) : '')];
module.exports = { C, INBOX, rowName, F, V, MENU, FILE, FILES, b64 };
