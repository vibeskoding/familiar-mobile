(function (Fam) {
  'use strict';
  const SVG_NS = 'http://www.w3.org/2000/svg';
  const VIEWBOX = '0 -960 960 960'; // Material Symbols grid; every icon keeps its own box in Fam.iconBox
  const DEFAULT_SIZE = 16;
  // Sparkle-like glyphs are not vendored (trademark rule): old names resolve to a neutral icon.
  const ALIASES = { 'circle-outline': 'circle', wand: 'tools', 'star-empty': 'pin', 'star-full': 'pinned' };
  // UI icons are Google Material Symbols (Outlined, weight 400). Callers keep using codicon names; Fam.CODICON_TO_MATERIAL maps them
  // (icons-data.js). State shapes stay: filled dot (circle-fill), ring (circle), spinner (progress_activity).
  const materialOf = (name) => { const key = ALIASES[name] || name; return Fam.CODICON_TO_MATERIAL[key] || (Fam.iconData[key] ? key : null); };
  const warned = new Set();

  // One central map: the same action has the same icon everywhere (redesign Addendum Q). Matching is on the lower-case label or id
  // without a trailing ellipsis; the first matching pattern wins. Closest-codicon choices: file-add -> new-file (no file-add codicon).
  const ACTION_ICONS = [
    [/^(open in terminal|terminal|open terminal)$/, 'terminal'], [/^(open|view file)$/, 'go-to-file'], [/^(rename|edit|keep editing)$/, 'edit'], [/^(discard( changes)?)$/, 'trash'], [/^overwrite$/, 'replace'], [/^open read-only$/, 'eye'],
    [/^(unarchive|restore archived)( .*)?$/, 'inbox'], [/^archive( .*)?$/, 'archive'], [/^(stop|end)( .*)?$/, 'debug-stop'], [/^kill( .*)?$/, 'circle-slash'],
    [/^(delete( .*)?|remove( computer)?|remove permanently( .*)?)$/, 'trash'], [/^remove from background( all)?$/, 'close'], [/^(restore( .*)?|undo)$/, 'discard'],
    [/^move( .*)?$/, 'move'], [/^copy( .*)?$/, 'copy'], [/^(details|info|about)$/, 'info'],
    [/^sort$/, 'list-ordered'], [/^groups?$/, 'group-by-ref-type'], [/^(group|group by)( .*)?$/, 'list-tree'], [/^(background only|background)$/, 'layers'],
    [/^(refresh|retry|retry now|reload|try again)$/, 'refresh'], [/^computers?$/, 'vm'], [/^(settings|open settings)$/, 'settings-gear'], [/^(mention|mention @|add mention)$/, 'mention'],
    [/^(command|commands|command \/|add command)$/, 'symbol-namespace'], [/^(attach file|add file|file)$/, 'new-file'], [/^(attach photo|photo|add photo)$/, 'file-media'],
    [/^files?$/, 'files'], [/^(changes|git changes)$/, 'git-compare'], [/^(recent output|output)$/, 'output'], [/^(approval history|history)$/, 'history'],
    [/^(session actions|more|more actions|options|actions)$/, 'ellipsis'], [/^(new session|new|add|add to message)$/, 'add'], [/^(save a copy|save as copy|save to phone|save as|export)$/, 'save-as'],
    [/^save$/, 'save'], [/^(share|send to)$/, 'share'], [/^(show all|expand|show more)$/, 'unfold'], [/^(why\?|help|why)$/, 'question'], [/^connect$/, 'plug'],
    [/^disconnect$/, 'debug-disconnect'], [/^(lock now|lock|app lock)$/, 'lock'], [/^search$/, 'search'], [/^(filter|view)$/, 'filter'], [/^(close|cancel|dismiss|not now|done|got it|skip)$/, 'close'],
    [/^(allow|allow once|approve)$/, 'check'], [/^(deny|reject)$/, 'circle-slash'], [/^model$/, 'memory'], [/^effort$/, 'speed'], [/^(plan|plan mode)$/, 'checklist'],
    [/^(theme|appearance)$/, 'color-mode'], [/^(notifications?|alerts?)$/, 'bell'], [/^keyboard$/, 'keyboard'], [/^shortcuts$/, 'keyboard-tab'], [/^(storage|cache)$/, 'database'],
    [/^(language)$/, 'globe'], [/^(updates?|update)$/, 'cloud-download'], [/^(privacy and security|security)$/, 'shield'], [/^(sessions?)$/, 'list-flat'],
    [/^system default$/, 'device-mobile'], [/^light$/, 'lightbulb'], [/^dark$/, 'color-mode'], [/^ask before edits$/, 'shield'], [/^edit automatically$/, 'edit'],
    [/^auto$/, 'rocket'], [/^bypass permissions$/, 'unlock'], [/^(low|medium|high|extra high)$/, 'speed'], [/^(opus|sonnet|haiku) .*$/, 'memory'],
    [/^(background connection)$/, 'plug'], [/^(diagnostics|usage)$/, 'pulse'], [/^(regenerate|copy key)$/, 'refresh'],
  ];
  const actionCache = new Map();

  Fam.icons = {
    // Icon name for an action id or label, or null when the map has none (callers must then pass an icon themselves).
    forAction(idOrLabel) {
      const key = String(idOrLabel || '').toLowerCase().replace(/[\u2026.]+$/, '').replace(/\s+/g, ' ').trim();
      if (actionCache.has(key)) return actionCache.get(key);
      const hit = ACTION_ICONS.find((row) => row[0].test(key));
      const name = hit && materialOf(hit[1]) ? hit[1] : null;
      actionCache.set(key, name);
      return name;
    },
    names() { return Object.keys(Fam.iconData).concat(Object.keys(ALIASES)).sort(); },
    has(name) { const key = materialOf(name); return Boolean(key && Fam.iconData[key]); },
  };

  // Markup comes from the vendored, static codicon subset (js/core/icons-data.js), never from user data.
  Fam.icon = function icon(name, opts) {
    const o = opts || {};
    const spin = /~spin$/.test(name) || Boolean(o.spin);
    const base = name.replace(/~spin$/, '');
    const key = materialOf(base);
    const markup = key && Fam.iconData[key];
    if (!markup && !warned.has(base)) { warned.add(base); console.error('Fam.icon: unknown icon "' + base + '"'); }
    const svg = document.createElementNS(SVG_NS, 'svg');
    const size = o.size || DEFAULT_SIZE;
    svg.setAttribute('viewBox', (Fam.iconBox && Fam.iconBox[key]) || VIEWBOX);
    svg.setAttribute('width', size);
    svg.setAttribute('height', size);
    svg.setAttribute('fill', 'currentColor');
    if (markup) svg.innerHTML = markup;
    const wrap = Fam.h('span', { class: ['fam-icon', spin ? 'fam-spin' : ''], dataset: { icon: base } }, svg);
    if (o.label) { wrap.setAttribute('role', 'img'); wrap.setAttribute('aria-label', o.label); } else { wrap.setAttribute('aria-hidden', 'true'); }
    return wrap;
  };

  // File and folder icons: Material Icon Theme (MIT), a vendored subset (file-icons-data.js). Fam.icons.file(name, {folder, open, size})
  // returns a span.fam-icon with the coloured svg; unknown names fall back to the default file or folder.
  const FOLDER_KEYS = { src: 'src', source: 'src', docs: 'docs', doc: 'docs', documentation: 'docs', assets: 'images', images: 'images', img: 'images', icons: 'images', static: 'images', media: 'images',
    config: 'config', '.config': 'config', configs: 'config', conf: 'config', test: 'test', tests: 'test', __tests__: 'test', spec: 'test', specs: 'test', node_modules: 'node',
    '.git': 'git', '.github': 'github', '.vscode': 'vscode' };
  const FILE_NAMES = { dockerfile: 'docker', 'docker-compose.yml': 'docker', 'docker-compose.yaml': 'docker', '.gitignore': 'git', '.gitattributes': 'git', '.gitmodules': 'git',
    'package.json': 'nodejs', 'package-lock.json': 'lock', 'yarn.lock': 'lock', 'readme.md': 'readme', '.env': 'tune' };
  const FILE_EXT = { md: 'markdown', mdx: 'markdown', html: 'html', htm: 'html', css: 'css', scss: 'css', js: 'javascript', mjs: 'javascript', cjs: 'javascript', ts: 'typescript', jsx: 'react',
    tsx: 'react', json: 'json', jsonc: 'json', yml: 'yaml', yaml: 'yaml', toml: 'toml', xml: 'xml', csv: 'table', tsv: 'table', xlsx: 'table', svg: 'svg', png: 'image', jpg: 'image',
    jpeg: 'image', gif: 'image', webp: 'image', ico: 'image', heic: 'image', tiff: 'image', pdf: 'pdf', zip: 'zip', gz: 'zip', tar: 'zip', tgz: 'zip', '7z': 'zip', lock: 'lock', env: 'tune',
    git: 'git', py: 'python', sh: 'console', bash: 'console', zsh: 'console', log: 'log', mp3: 'audio', ogg: 'audio', wav: 'audio', mp4: 'video', mov: 'video', sqlite: 'database', db: 'database',
    woff: 'font', woff2: 'font', ttf: 'font', txt: 'document', ini: 'settings', conf: 'settings' };

  function fileIconKey(name, o) {
    const n = String(name || '').toLowerCase();
    if (o.folder) {
      const base = FOLDER_KEYS[n] ? 'folder-' + FOLDER_KEYS[n] : 'folder';
      const key = o.open ? base + '-open' : base;
      return Fam.fileIconData[key] ? key : (o.open ? 'folder-open' : 'folder');
    }
    if (FILE_NAMES[n]) return FILE_NAMES[n];
    if (/^\.env(\.|$)/.test(n)) return 'tune';
    const ext = n.indexOf('.') >= 0 ? n.slice(n.lastIndexOf('.') + 1) : '';
    return FILE_EXT[ext] || 'file';
  }

  Fam.icons.file = function file(name, opts) {
    const o = opts || {};
    const entry = Fam.fileIconData[fileIconKey(name, o)] || Fam.fileIconData.file;
    const svg = document.createElementNS(SVG_NS, 'svg');
    const size = o.size || DEFAULT_SIZE;
    svg.setAttribute('viewBox', entry.box);
    svg.setAttribute('width', size);
    svg.setAttribute('height', size);
    svg.innerHTML = entry.markup;
    return Fam.h('span', { class: 'fam-icon fam-fileicon', 'aria-hidden': 'true' }, svg);
  };

  // The familiar-vscode activity icon (media/activity.svg at 0.1.7, MIT, our own asset: round cat), drawn with currentColor.
  const MARK_PATH = 'M12 6.6Q14.2 6.6 15.6 7.1L19.3 3.2Q20.6 1.9 21 3.7L21.6 8.6C23 10.6 23.3 13.6 22.7 16.2C21.8 20.6 17.6 22.8 12 22.8C6.4 22.8 2.2 20.6 1.3 16.2C0.7 13.6 1 10.6 2.4 8.6L3 3.7Q3.4 1.9 4.7 3.2L8.4 7.1Q9.8 6.6 12 6.6Z M5.2 14.8A2.5 3 0 1 0 10.2 14.8A2.5 3 0 1 0 5.2 14.8Z M7.75 13.5A0.85 0.85 0 1 0 9.45 13.5A0.85 0.85 0 1 0 7.75 13.5Z M13.8 14.8A2.5 3 0 1 0 18.8 14.8A2.5 3 0 1 0 13.8 14.8Z M16.35 13.5A0.85 0.85 0 1 0 18.05 13.5A0.85 0.85 0 1 0 16.35 13.5Z';
  Fam.appMark = function appMark(size) {
    const svg = document.createElementNS(SVG_NS, 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('width', size || 20);
    svg.setAttribute('height', size || 20);
    svg.setAttribute('fill', 'currentColor');
    svg.setAttribute('aria-hidden', 'true');
    const path = document.createElementNS(SVG_NS, 'path');
    path.setAttribute('d', MARK_PATH);
    path.setAttribute('fill-rule', 'evenodd');
    svg.append(path);
    return Fam.h('span', { class: 'fam-icon fam-appmark' }, svg);
  };
}(window.Fam = window.Fam || {}));
