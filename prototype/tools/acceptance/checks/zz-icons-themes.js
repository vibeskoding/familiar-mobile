'use strict';
// Owner feedback 2026-12-22: terminal view icon budget, Material Icon Theme file icons everywhere, code colour themes.
// Positive and negative runs: a file with an unknown extension gets the fallback icon, a file that is not code has no Code theme item, a contrast boundary
// colour fails, the old terminal key row is gone. Step functions run in the page, so they cannot close over anything outside them.
const { C, V, FILE, FILES } = require('../c.js');

const TERMINAL_PRESETS = ['phone', 'phone-land', 'fold-book', 'fold-tabletop', 'tablet-portrait', 'tablet-landscape', 'split'];
const TERMINAL = ['go', '#/session/{Fix flaky login test}/terminal'];

module.exports = [
  // ---- 1. terminal view: icon budget --------------------------------------------------------------------------------
  C('C-041-T1', 'chat', 'Terminal view icon budget: at most three icon buttons and the one overflow, none in the key row, a key row that never scrolls', ['US-041'], ['SC-16'], TERMINAL_PRESETS, [
    TERMINAL, ['adv', 1500],
    ['do', 'define the counter: visible icon buttons of the bar (incl. the pane close), the overflow button, svg-only buttons and the size of the key row', () => {
      window.__tb = (scr) => {
        const vis = (e) => { const r = e.getBoundingClientRect(); return r.width > 0 && r.height > 0 && getComputedStyle(e).visibility !== 'hidden' && !e.closest('[hidden]'); };
        const pane = scr.closest('.fam-pane');
        const bar = Array.from(scr.querySelectorAll('.fam-appbar button')).concat(pane ? Array.from(pane.querySelectorAll(':scope > button')) : []).filter(vis);
        const more = bar.filter((b) => /^(more|terminal options)/i.test(b.getAttribute('aria-label') || ''));
        const keys = scr.querySelector('.sc16-keys');
        const keyButtons = keys ? Array.from(keys.querySelectorAll('button')).filter(vis) : [];
        return {
          icons: bar.length - more.length, overflow: more.length, keyCount: keyButtons.length, keyIcons: keyButtons.filter((b) => b.querySelector('svg')).length,
          keyHeight: keys ? keys.offsetHeight : 0, keyScrolls: keys ? keys.scrollWidth > keys.clientWidth + 1 : false, names: keyButtons.map((b) => b.getAttribute('aria-label')),
        };
      };
    }],
    ['assert', 'the bar shows at most 3 icon buttons plus exactly one overflow, and the key row is 8 text keys, 33 dp at most, without a scroll',
      () => {
        const scr = Array.from(document.querySelectorAll('[data-screen="SC-16"]')).find((e) => e.getBoundingClientRect().width > 0);
        if (!scr) return 'the terminal is not on screen';
        const m = window.__tb(scr);
        if (m.icons > 3) return 'icon buttons: ' + m.icons;
        if (m.overflow !== 1) return 'overflow buttons: ' + m.overflow;
        if (m.keyCount !== 8 || m.keyIcons !== 0) return 'keys: ' + m.keyCount + ', with an icon: ' + m.keyIcons;
        if (m.keyHeight > 33) return 'key row is ' + m.keyHeight + ' dp';
        if (m.keyScrolls) return 'the key row scrolls sideways';
        return true;
      }],
    ['assert', 'negative control: the counter flags a bar with five icon buttons and a key row with an icon', () => {
      const fake = document.createElement('div');
      fake.innerHTML = '<div class="fam-appbar">' + '<button aria-label="A"></button>'.repeat(5) + '<button aria-label="More actions"></button></div><div class="sc16-keys"><button aria-label="Z"><svg></svg></button></div>';
      document.body.append(fake);
      const m = window.__tb(fake);
      fake.remove();
      return (m.icons === 5 && m.overflow === 1 && m.keyIcons === 1) || JSON.stringify(m);
    }]]),
  C('C-041-T2', 'chat', 'Terminal view: the keys that left the row (Paste, Page up, Page down, text size) are in the more menu and still work; the old zoom icons and PgUp, PgDn, Paste keys are gone from the row', ['US-041'], ['SC-16'], ['phone', 'tablet-landscape'], [
    TERMINAL, ['adv', 1500],
    ['assert', 'the key row holds Esc, Tab, Shift Tab, Ctrl and the four arrows and nothing else', () => {
      const scr = Array.from(document.querySelectorAll('[data-screen="SC-16"]')).find((e) => e.getBoundingClientRect().width > 0);
      const names = Array.from(scr.querySelectorAll('.sc16-keys button')).map((b) => b.getAttribute('aria-label'));
      const want = ['Escape', 'Tab', 'Shift Tab', 'Control, applies to the next key', 'Up arrow', 'Down arrow', 'Left arrow', 'Right arrow'];
      return JSON.stringify(names) === JSON.stringify(want) || JSON.stringify(names);
    }],
    ['notsee', 'PgUp'], ['notsee', 'PgDn'], ['notsee', 'Smaller text'],
    ['tap', 'More actions', null, { when: '!large' }], ['tap', 'Terminal options', null, { when: 'large' }], V('Paste'), V('Page up'), V('Page down'), V('Larger text'), V('Smaller text'), ['see', 'Changes', null, { when: '!large' }], ['see', 'Details', null, { when: '!large' }],
    ['tap', 'Larger text'], ['assert', 'the text size went up one step', (Fam) => Fam.store.get('ui.SC-16.zoom') === 1 || 'zoom: ' + Fam.store.get('ui.SC-16.zoom')],
    ['tap', 'More actions', null, { when: '!large' }], ['tap', 'Terminal options', null, { when: 'large' }], ['tap', 'Smaller text'], ['tap', 'More actions', null, { when: '!large' }], ['tap', 'Terminal options', null, { when: 'large' }], ['tap', 'Smaller text'], ['assert', 'two Smaller text taps from +1 end one step below the default', (Fam) => Fam.store.get('ui.SC-16.zoom') === -1 || 'zoom: ' + Fam.store.get('ui.SC-16.zoom')]]),

  // ---- 2. file icons: Material Icon Theme everywhere ------------------------------------------------------------------
  C('F-059-I1', 'files', 'File icons are the Material Icon Theme icons of the name: extension, whole file name (case-insensitive), compound extension, folder name, open folder', ['US-059'], ['SC-29'], 'P', [
    ['assert', 'known names resolve to the theme icon (true positives)', (Fam) => {
      const f = Fam.icons.fileIconName;
      const cases = [['README.md', 'readme'], ['readme.md', 'readme'], ['package.json', 'nodejs'], ['app.ts', 'typescript'], ['login.test.ts', 'test-ts'], ['types.d.ts', 'typescript-def'], ['Dockerfile', 'docker'], ['DOCKERFILE', 'docker'],
        ['.gitignore', 'git'], ['index.html', 'html'], ['logo.png', 'image'], ['spec.pdf', 'pdf'], ['build.log', 'log'], ['data.csv', 'table'], ['main.go', 'go'], ['.env.production', 'tune'], ['notes.txt', 'document']];
      const bad = cases.filter(([n, want]) => f(n) !== want).map(([n]) => n + ' -> ' + f(n));
      const folders = [['src', 'folder-src'], ['SRC', 'folder-src'], ['node_modules', 'folder-node'], ['.github', 'folder-github'], ['tests', 'folder-test'], ['docs', 'folder-docs']];
      folders.forEach(([n, want]) => { if (f(n, { folder: true }) !== want) bad.push(n + '/ -> ' + f(n, { folder: true })); if (f(n, { folder: true, open: true }) !== want + '-open') bad.push(n + '/ open -> ' + f(n, { folder: true, open: true })); });
      return bad.length === 0 || bad.join('; ');
    }],
    ['assert', 'unknown names fall back to the default file or folder icon, and names that are only in a prototype chain are not found (true negatives)', (Fam) => {
      const f = Fam.icons.fileIconName; const d = Fam.fileIconData.defaults;
      const files = ['x.unknownext', 'mystery', 'file.', '', 'package.json.bak', 'constructor', '__proto__', 'toString', 'a.__proto__', '.hasOwnProperty'];
      const bad = files.filter((n) => f(n) !== d.file).map((n) => '"' + n + '" -> ' + f(n));
      if (f('mystery-folder', { folder: true }) !== d.folder) bad.push('unknown folder');
      if (f('mystery-folder', { folder: true, open: true }) !== d.folderOpen) bad.push('unknown open folder');
      if (f('__proto__', { folder: true }) !== d.folder || f('constructor', { folder: true }) !== d.folder) bad.push('prototype folder names');
      if (f(null) !== d.file || f(undefined) !== d.file) bad.push('null name');
      return bad.length === 0 || bad.join('; ');
    }],
    ['assert', 'every icon a lookup can return exists as vendored SVG; no vendor mark, spark or star icon is vendored; the set is large enough to be the theme, small enough to be a subset', (Fam) => {
      const d = Fam.fileIconData; const names = Object.keys(d.icons); const missing = [];
      const refs = [].concat(Object.values(d.defaults), Object.values(d.ext), Object.values(d.names), [].concat(...Object.values(d.folders)), Object.values(d.light), Object.keys(d.light));
      refs.forEach((n) => { if (!d.icons[n]) missing.push(n); });
      const forbidden = names.filter((n) => /claude|anthropic|gemini|copilot|openai|spark|star/i.test(n));
      const empty = names.filter((n) => !d.icons[n].markup || !/^-?[\d.]+ -?[\d.]+ [\d.]+ [\d.]+$/.test(d.icons[n].box));
      if (missing.length) return 'missing: ' + missing.slice(0, 5).join(', ');
      if (forbidden.length) return 'forbidden: ' + forbidden.join(', ');
      if (empty.length) return 'empty icons: ' + empty.slice(0, 5).join(', ');
      if (names.length < 200 || names.length > 400) return 'icons vendored: ' + names.length;
      return d.source.version === '5.41.0' && /^[0-9a-f]{40}$/.test(d.source.commit) || 'source record: ' + JSON.stringify(d.source);
    }],
    FILES(), ['see', 'README.md'],
    ['assert', 'every Explorer row carries the icon of its own name (folders: open when expanded); special states keep their glyph', (Fam) => {
      const rows = Array.from(document.querySelectorAll('.fam-ft__row')).filter((r) => r.getBoundingClientRect().height > 0);
      let checked = 0; const bad = [];
      rows.forEach((r) => {
        const icon = r.querySelector('[data-file-icon]'); const name = r.querySelector('.fam-ft__name').textContent;
        const folder = r.getAttribute('aria-expanded') !== null; const open = r.getAttribute('aria-expanded') === 'true';
        if (!icon) { if (!/protected|ignored|symlink|no permission/i.test(r.getAttribute('aria-label') + ' ' + r.className + ' ' + r.innerHTML.slice(0, 400)) && !r.querySelector('svg')) bad.push(name + ' has no icon'); return; }
        checked += 1;
        const want = Fam.icons.fileIconName(name, { folder, open });
        if (icon.dataset.fileIcon !== want) bad.push(name + ': ' + icon.dataset.fileIcon + ' != ' + want);
      });
      return (checked >= 10 && bad.length === 0) || (checked + ' checked; ' + bad.join('; '));
    }],
    ['assert', 'a file with an unknown extension in a project gets the fallback icon in the Explorer (negative)', (Fam) => {
      const row = document.createElement('div'); row.append(Fam.icons.file('weird.zzzz'));
      return row.querySelector('[data-file-icon]').dataset.fileIcon === Fam.fileIconData.defaults.file || 'not the fallback';
    }]]),
  C('F-059-I2', 'files', 'The same icon in every place a file appears: Explorer, quick open and recent files, mention picker, changes list, system file picker, breadcrumbs, chat path chips and diff heads', ['US-059', 'US-069'], ['SC-29', 'SC-30', 'SC-21', 'SC-62', 'SC-79', 'SC-12', 'SC-15'], 'P', [
    ['do', 'define the row scan: each [data-file-icon] in a root must be the icon of the longest seed file or folder name in the same row text', (Fam) => {
      window.__rowIcons = (root) => {
        const names = ['README.md', 'CLAUDE.md', 'app.ts', 'login.test.ts', 'session.ts', 'retry.ts', 'index.html', 'package.json', 'build.log', 'notes.txt', 'photo.jpg', 'fix-login.diff', 'logo.png', 'spec.pdf', 'ssh_config', 'users.csv', '.gitignore'];
        const out = { n: 0, bad: [] };
        Array.from(root.querySelectorAll('[data-file-icon]')).forEach((icon) => {
          const row = icon.closest('li, button, [role=treeitem], .fam-fb__crumb, .fam-tx-path') || icon.parentElement; const text = row.innerText || '';
          const name = names.filter((n) => text.includes(n)).sort((a, b) => b.length - a.length)[0];
          if (!name) return;
          out.n += 1;
          const want = Fam.icons.fileIconName(name);
          if (icon.dataset.fileIcon !== want) out.bad.push(name + ': ' + icon.dataset.fileIcon + ' != ' + want);
        });
        return out;
      };
    }],
    FILES(), ['do', 'open quick open (Ctrl+P)', (Fam) => { Fam.ui.open('SC-30', { ownerId: 'p-atlas-web' }); }], ['adv', 400],
    ['assert', 'quick open rows (recent files first) show the theme icon of each name', () => { const r = window.__rowIcons(window.__acc.modalRoot()); return (r.n >= 5 && r.bad.length === 0) || r.n + ' rows; ' + r.bad.join('; '); }],
    ['press', 'Escape'],
    ['do', 'open the mention picker', (Fam) => { Fam.ui.open('SC-21', { sessionId: 's01' }); }], ['adv', 1000],
    ['assert', 'mention picker rows show the theme icon of each name', () => { const r = window.__rowIcons(document.querySelector('.chat02-picker__row') ? document.querySelector('.chat02-picker__row').closest('ul') : document.body); return (r.n >= 3 && r.bad.length === 0) || r.n + ' rows; ' + r.bad.join('; '); }],
    ['press', 'Escape'],
    ['do', 'open the system file picker with five files', (Fam) => { Fam.ui.open('SC-79', { mode: 'open', title: 'Choose a file', files: ['a.png', 'spec.pdf', 'ssh_config', 'notes.txt', 'x.unknownext'].map((name) => ({ name, size: 100, modified: Fam.clock.now() })) }); }], ['adv', 400],
    ['assert', 'file picker rows: theme icons, and the unknown extension gets the fallback icon', (Fam) => {
      const root = document.querySelector('[data-screen="SC-79"]'); if (!root) return 'the file picker is not open'; const icons = Array.from(root.querySelectorAll('[data-file-icon]')).map((e) => e.dataset.fileIcon);
      const want = ['a.png', 'spec.pdf', 'ssh_config', 'notes.txt', 'x.unknownext'].map((n) => Fam.icons.fileIconName(n));
      return (JSON.stringify(icons) === JSON.stringify(want) && icons[4] === Fam.fileIconData.defaults.file) || JSON.stringify(icons) + ' != ' + JSON.stringify(want);
    }],
    ['press', 'Escape'],
    ['go', '#/session/{Fix flaky login test}/changes'], ['adv', 400],
    ['assert', 'changes list rows show the theme icon', () => { const r = window.__rowIcons(document.body); return (r.n >= 1 && r.bad.length === 0) || r.n + ' rows; ' + r.bad.join('; '); }],
    ['assert', 'chat: a diff head and a path chip open with the icon of the file, an image chip with the image icon', (Fam) => {
      const node = Fam.lib.chat.renderDiff('--- a/x\n+++ b/x\n@@ -1 +1 @@\n-a\n+b', { path: 'src/login.test.ts' });
      const chip = node.querySelector('.fam-tx-path [data-file-icon]');
      if (!chip || chip.dataset.fileIcon !== 'test-ts') return 'diff head icon: ' + (chip && chip.dataset.fileIcon);
      if (node.querySelector('.fam-tx-diff-head > .fam-icon:first-child [data-icon="diff"]')) return 'the generic diff glyph is still drawn next to the path';
      return true;
    }],
    ['do', 'open the folder picker', (Fam) => { Fam.router.push('SC-12', { mode: 'pick', computerId: 'c-studio' }); }], ['adv', 600],
    ['do', 'enter the first folder', () => { const row = document.querySelector('.fam-fb__row'); if (row) row.click(); }], ['adv', 600],
    ['assert', 'breadcrumbs carry folder icons from the theme', (Fam) => {
      const icons = Array.from(document.querySelectorAll('.fam-fb__crumb [data-file-icon]'));
      return (icons.length >= 2 && icons.every((e) => /^folder/.test(e.dataset.fileIcon))) || icons.length + ' crumb icons';
    }]]),
  C('F-059-I3', 'files', 'A light-theme icon variant is drawn only in the light app and the dark one only in the dark app', ['US-059'], ['SC-29'], 'P', [
    ['assert', 'toml icon: both svgs exist, the light one shows in the light app, the dark one in the dark app', (Fam) => {
      const el = Fam.icons.file('tool.toml'); document.querySelector('.fam-app').append(el);
      const shown = (cls) => getComputedStyle(el.querySelector('.' + cls)).display !== 'none';
      const app = document.querySelector('.fam-app'); const root = document.documentElement; const was = [app.dataset.theme, root.dataset.theme];
      const setTheme = (t) => { app.dataset.theme = t; root.dataset.theme = t; }; // the device sets both
      setTheme('light'); const light = [shown('fam-fileicon__light'), shown('fam-fileicon__dark')];
      setTheme('dark'); const dark = [shown('fam-fileicon__light'), shown('fam-fileicon__dark')];
      app.dataset.theme = was[0]; root.dataset.theme = was[1]; el.remove();
      return (light[0] && !light[1] && !dark[0] && dark[1]) || JSON.stringify({ light, dark });
    }]]),

  // ---- 3. code colour themes -------------------------------------------------------------------------------------------
  C('Y-078-C1', 'system', 'Code theme: Settings > Appearance > Code theme opens a picker with at least 15 theme families, a live preview and the follow-app switch; a tap applies at once', ['US-078'], ['SC-39', 'SC-101'], 'N', [
    ['go', '#/settings/appearance'], ['see', 'Code theme'], ['tap', 'Code theme'], ['adv', 400],
    ['see', 'Follow app light and dark'], ['see', 'Dracula'], ['see', 'Catppuccin'], ['see', 'Tokyo Night'], ['see', 'Gruvbox'], ['see', 'Solarized'],
    ['assert', 'at least 15 families are listed, each with a swatch, and the preview holds highlighted code and a diff', () => {
      const m = window.__acc.modalRoot();
      const families = m.querySelectorAll('[data-option-id^="f:"]').length; const swatches = m.querySelectorAll('[data-option-id^="f:"] .sc101__swatch').length;
      const tokens = m.querySelectorAll('.sc101__preview .fam-tx-tok-kw').length; const diff = m.querySelectorAll('.sc101__preview [data-kind="add"]').length;
      return (families >= 15 && swatches === families && tokens >= 1 && diff >= 1) || JSON.stringify({ families, swatches, tokens, diff });
    }],
    ['tap', 'Dracula'], ['assert', 'the family is stored and follow stays on', (Fam) => (Fam.store.get('settings.codeTheme') === 'dracula' && Fam.store.get('settings.codeThemeFollow') !== false) || 'not stored'],
    ['assert', 'the app paints the Dracula background and keyword colour in the code tokens, and the preview names the theme', (Fam) => {
      const el = document.querySelector('.fam-app'); const cs = getComputedStyle(el);
      const rgb = (hex) => { const v = parseInt(hex.slice(1), 16); return 'rgb(' + (v >> 16) + ', ' + ((v >> 8) & 255) + ', ' + (v & 255) + ')'; };
      const probe = document.createElement('i'); probe.style.cssText = 'color:var(--fam-code-keyword);background:var(--fam-code-bg)'; el.append(probe);
      const got = getComputedStyle(probe).color + '|' + getComputedStyle(probe).backgroundColor; probe.remove();
      const v = Fam.codeThemes.variants.dracula;
      return (got === rgb(v.keyword) + '|' + rgb(v.bg) && window.__acc.modalRoot().querySelector('.sc101__name').textContent === 'Dracula') || got + ' ' + cs.getPropertyValue('--fam-code-bg');
    }],
    ['tap', 'Follow app light and dark'], ['see', 'Light themes'], ['see', 'Dark themes'],
    ['assert', 'off: every variant is listed once (40), light ones first', () => { const m = window.__acc.modalRoot(); const n = m.querySelectorAll('[data-option-id^="v:"]').length; return n === 40 || 'variants listed: ' + n; }]]),
  C('Y-078-C2', 'system', 'Code theme pairing: a family paints its light variant in a light app and its dark variant in a dark app; a one-mode family and a fixed variant keep their look in both', ['US-078'], ['SC-101'], 'P', [
    ['assert', 'follow: GitHub light/dark, Catppuccin latte/mocha; Dracula (dark only) stays dark in a light app (true positives and negatives)', (Fam) => {
      const ct = Fam.lib.system.codeTheme; const out = [];
      const probe = (family, mode) => ct.resolve({ family, follow: true, variant: 'dark-plus' }, mode).id;
      [['github', 'light', 'github-light'], ['github', 'dark', 'github-dark'], ['catppuccin', 'light', 'catppuccin-latte'], ['catppuccin', 'dark', 'catppuccin-mocha'], ['dracula', 'light', 'dracula'], ['dracula', 'dark', 'dracula'],
        ['solarized', 'light', 'solarized-light'], ['solarized', 'dark', 'solarized-dark'], ['material', 'light', 'material-theme-lighter'], ['vscode', 'light', 'light-plus'], ['vscode', 'dark', 'dark-plus']]
        .forEach(([f, m, want]) => { if (probe(f, m) !== want) out.push(f + '/' + m + ' -> ' + probe(f, m)); });
      if (ct.resolve({ family: 'github', follow: false, variant: 'one-dark-pro' }, 'light').id !== 'one-dark-pro') out.push('fixed variant did not stay');
      return out.length === 0 || out.join('; ');
    }],
    ['assert', 'setFamily then switching the app theme repaints; setVariant fixes the variant; setFollow(true) goes back to the pair', (Fam) => {
      const ct = Fam.lib.system.codeTheme; const bgNow = () => { const p = document.createElement('i'); p.style.background = 'var(--fam-code-bg)'; document.querySelector('.fam-app').append(p); const c = getComputedStyle(p).backgroundColor; p.remove(); return c; };
      const rgb = (hex) => { const v = parseInt(hex.slice(1), 16); return 'rgb(' + (v >> 16) + ', ' + ((v >> 8) & 255) + ', ' + (v & 255) + ')'; };
      const out = [];
      ct.setFamily('github'); Fam.store.set('settings.theme', 'light'); if (bgNow() !== rgb(Fam.codeThemes.variants['github-light'].bg)) out.push('light app: ' + bgNow());
      Fam.store.set('settings.theme', 'dark'); if (bgNow() !== rgb(Fam.codeThemes.variants['github-dark'].bg)) out.push('dark app: ' + bgNow());
      ct.setVariant('one-light'); if (bgNow() !== rgb(Fam.codeThemes.variants['one-light'].bg)) out.push('fixed light in a dark app: ' + bgNow());
      ct.setFollow(true); if (ct.state().follow !== true || ct.resolve().mode !== 'dark') out.push('follow back on');
      return out.length === 0 || out.join('; ');
    }]]),
  C('Y-078-C3', 'system', 'Every listed code theme loads: 40 variants of 16 families apply their 11 syntax colours, background and diff tints in the light and the dark app', ['US-078'], ['SC-101'], 'P', [
    ['assert', 'each variant is complete and applies all its colours', (Fam) => {
      const ct = Fam.lib.system.codeTheme; const d = Fam.codeThemes; const app = document.querySelector('.fam-app'); const bad = [];
      const roles = { bg: '--fam-code-bg', text: '--fam-code-punct', keyword: '--fam-code-keyword', control: '--fam-code-control', string: '--fam-code-string', number: '--fam-code-number', comment: '--fam-code-comment', function: '--fam-code-function', type: '--fam-code-type', variable: '--fam-code-variable', tag: '--fam-code-tag', attribute: '--fam-code-attribute' };
      const rgb = (hex) => { const v = parseInt(hex.slice(1, 7), 16); return 'rgb(' + (v >> 16) + ', ' + ((v >> 8) & 255) + ', ' + (v & 255) + ')'; };
      const ids = Object.keys(d.variants);
      if (ids.length !== 40 || d.families.length !== 16) return 'variants ' + ids.length + ', families ' + d.families.length;
      ['light', 'dark'].forEach((mode) => {
        Fam.store.set('settings.theme', mode);
        ids.forEach((id) => {
          ct.setVariant(id); const v = d.variants[id]; const p = document.createElement('i'); app.append(p);
          const isDefault = id === (mode === 'light' ? 'light-plus' : 'dark-plus'); // the default look writes no override: tokens.css paints it
          if (isDefault) { if (document.getElementById('fam-code-theme')) bad.push(mode + ' ' + id + ' wrote an override'); } else { if (!document.getElementById('fam-code-theme')) bad.push(mode + ' ' + id + ' wrote no override'); }
          if (!isDefault) Object.keys(roles).forEach((role) => { p.style.color = 'var(' + roles[role] + ')'; if (getComputedStyle(p).color !== rgb(v[role])) bad.push(mode + ' ' + id + ' ' + role); });
          p.remove();
          if (!/^#[0-9a-f]{6}$/i.test(v.bg) || !/^#[0-9a-f]{8}$/i.test(v.diffAdd) || !/^(MIT|Apache-2\.0)$/.test(v.licence) || !v.source) bad.push(id + ' record');
        });
      });
      return bad.length === 0 || bad.length + ' problems: ' + bad.slice(0, 6).join('; ');
    }],
    ['assert', 'a name that is not a variant changes nothing (negative)', (Fam) => { const ct = Fam.lib.system.codeTheme; const before = JSON.stringify(ct.state()); return (ct.setVariant('no-such-theme') === false && ct.setFamily('no-such-family') === false && JSON.stringify(ct.state()) === before) || 'state changed'; }]]),
  C('Y-078-C4', 'system', 'Code theme contrast: every colour of every variant reaches 4.5:1 on its background; the colours that were moved are recorded with their original value; the check itself fails a 4.48:1 colour', ['US-078'], ['SC-101'], 'P', [
    ['assert', 'all 40 variants: text and the ten syntax roles at least 4.5:1 on the background, and text at least 4.5:1 on the diff tints', (Fam) => {
      const ct = Fam.lib.system.codeTheme; const bad = []; const roles = ['text', 'keyword', 'control', 'string', 'number', 'comment', 'function', 'type', 'variable', 'tag', 'attribute'];
      const over = (tint, bg) => { const a = parseInt(tint.slice(7, 9), 16) / 255; const ch = (i) => Math.round(parseInt(tint.slice(1 + i * 2, 3 + i * 2), 16) * a + parseInt(bg.slice(1 + i * 2, 3 + i * 2), 16) * (1 - a)); return '#' + [0, 1, 2].map((i) => ch(i).toString(16).padStart(2, '0')).join(''); };
      Object.values(Fam.codeThemes.variants).forEach((v) => {
        roles.forEach((r) => { const c = ct.contrast(v[r], v.bg); if (c < 4.5) bad.push(v.id + ' ' + r + ' ' + c.toFixed(2)); });
        [v.diffAdd, v.diffRemove].forEach((t) => { const line = over(t, v.bg); const c = ct.contrast(v.text, line); if (c < 4.5) bad.push(v.id + ' text on a line tint ' + c.toFixed(2)); });
        Object.keys(v.adjusted || {}).forEach((r) => { if (!/^#[0-9a-f]{6}$/i.test(v.adjusted[r]) || v.adjusted[r].toLowerCase() === v[r].toLowerCase()) bad.push(v.id + ' ' + r + ' adjusted record'); });
      });
      return bad.length === 0 || bad.length + ' below 4.5: ' + bad.slice(0, 6).join('; ');
    }],
    ['assert', 'the default look (tokens.css: VS Code Light+ and Dark+) also reaches 4.5:1 in both app modes', (Fam) => {
      const ct = Fam.lib.system.codeTheme; const app = document.querySelector('.fam-app'); const bad = []; const root = document.documentElement;
      ['light', 'dark'].forEach((mode) => {
        Fam.store.set('settings.theme', mode); ct.setFamily('vscode');
        const read = (cssVar, prop) => { const p = document.createElement('i'); p.style[prop] = 'var(' + cssVar + ')'; app.append(p); const c = getComputedStyle(p)[prop === 'color' ? 'color' : 'backgroundColor']; p.remove(); return c; };
        const hex = (c) => '#' + c.match(/\d+/g).slice(0, 3).map((n) => Number(n).toString(16).padStart(2, '0')).join('');
        const bg = hex(read('--fam-code-bg', 'background'));
        ['punct', 'keyword', 'control', 'string', 'number', 'comment', 'function', 'type', 'variable', 'tag', 'attribute'].forEach((r) => { const c = ct.contrast(hex(read('--fam-code-' + r, 'color')), bg); if (c < 4.5) bad.push(mode + ' ' + r + ' ' + c.toFixed(2)); });
      });
      return bad.length === 0 || 'default look below 4.5: ' + bad.join('; ');
    }],
    ['assert', 'negative control and boundaries: #777 on white is 4.48 and fails, #767676 is 4.54 and passes, the ratio is symmetric, black on white is 21', (Fam) => {
      const c = Fam.lib.system.codeTheme.contrast;
      const near = (a, b) => Math.abs(a - b) < 0.01;
      return (c('#777777', '#ffffff') < 4.5 && near(c('#777777', '#ffffff'), 4.48) && c('#767676', '#ffffff') >= 4.5 && c('#ffffff', '#767676') === c('#767676', '#ffffff') && near(c('#000000', '#ffffff'), 21)) || [c('#777777', '#ffffff'), c('#767676', '#ffffff'), c('#000000', '#ffffff')].join(' ');
    }]]),
  C('Y-078-C5', 'system', 'Code theme in the code viewer: it paints the viewer, diffs and chat code blocks; the viewer menu has a quick switch for coloured files and none for a spreadsheet', ['US-078', 'US-060'], ['SC-31', 'SC-101'], 'P', [
    ['assert', 'a rendered chat code block and diff take the Nord colours (keyword, background, added line)', (Fam) => {
      Fam.store.set('settings.theme', 'dark'); Fam.lib.system.codeTheme.setFamily('nord');
      const v = Fam.codeThemes.variants.nord; const rgb = (hex) => { const n = parseInt(hex.slice(1, 7), 16); return 'rgb(' + (n >> 16) + ', ' + ((n >> 8) & 255) + ', ' + (n & 255) + ')'; };
      const app = document.querySelector('.fam-app'); const code = Fam.lib.chat.renderCode('const a = 1;', { lang: 'ts', copy: false }); const diff = Fam.lib.chat.renderDiff('--- a/x\n+++ b/x\n@@ -1 +1 @@\n-a\n+b', { path: 'x.ts' });
      app.append(code, diff);
      const kw = getComputedStyle(code.querySelector('.fam-tx-tok-kw')).color; const bg = getComputedStyle(code.querySelector('.fam-tx-pre')).backgroundColor;
      const add = getComputedStyle(diff.querySelector('[data-kind="add"]')).backgroundColor;
      code.remove(); diff.remove();
      return (kw === rgb(v.keyword) && bg === rgb(v.bg) && /rgba?\(/.test(add) && add !== 'rgba(0, 0, 0, 0)') || [kw, bg, add].join(' | ');
    }],
    FILE('src/app.ts'), ['see', 'export function main'],
    ['assert', 'the viewer keyword colour is the theme keyword colour', (Fam) => {
      Fam.lib.system.codeTheme.setFamily('catppuccin'); const v = Fam.codeThemes.variants[Fam.lib.system.codeTheme.resolve().id];
      const kw = document.querySelector('.files-tok-keyword'); if (!kw) return 'no keyword token in the viewer';
      const n = parseInt(v.keyword.slice(1), 16); return getComputedStyle(kw).color === 'rgb(' + (n >> 16) + ', ' + ((n >> 8) & 255) + ', ' + (n & 255) + ')' || getComputedStyle(kw).color + ' != ' + v.keyword;
    }],
    ['tap', 'More actions'], ['see', 'Code theme'], ['tap', 'Code theme'], ['adv', 400], ['see', 'Follow app light and dark'], ['tap', 'Done'], ['adv', 300], ['notsee', 'Follow app light and dark'],
    FILE('data/users.csv'), ['adv', 400], ['tap', 'More actions'], ['see', 'Copy path'], ['notsee', 'Code theme']]),
];
