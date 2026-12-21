'use strict';
// Generates js/core/file-icons-data.js from the Material Icon Theme package (MIT, see NOTICE.md section 1b).
//   node tools/gen-file-icons.js <dir of the unpacked npm package material-icon-theme> [--check]
// The package's own association tables (dist/material-icons.json) decide which icon a file extension, file name or folder name gets;
// this script only picks WHICH names the prototype supports and copies the SVG of every icon those names resolve to. Nothing is
// drawn or edited by hand. --check regenerates in memory and fails when the committed file differs (used by tools/format-check.js).
const fs = require('fs');
const path = require('path');

const SOURCE = { package: 'material-icon-theme', version: '5.41.0', tag: 'v5.41.0', commit: 'fc676cab6b20f7db908c22bebc518a51349bf8e0' };
const OUT = path.resolve(__dirname, '..', 'js', 'core', 'file-icons-data.js');

// Icons of AI vendors and spark shapes are never vendored (project rule: no spark or asterisk glyphs, no vendor marks).
const PRESENTATION_ATTRS = ['fill', 'fill-rule', 'clip-rule', 'fill-opacity', 'stroke', 'stroke-linejoin', 'stroke-miterlimit', 'stroke-width', 'stroke-linecap'];
const BLOCKED_ICON = /claude|anthropic|gemini|copilot|openai|sparkle|star/i;

const EXTENSIONS = [
  'js', 'mjs', 'cjs', 'jsx', 'ts', 'mts', 'cts', 'tsx', 'd.ts', 'test.ts', 'spec.ts', 'test.tsx', 'spec.tsx', 'test.js', 'spec.js', 'test.jsx', 'spec.jsx',
  'json', 'jsonc', 'json5', 'html', 'htm', 'css', 'scss', 'sass', 'less', 'md', 'mdx', 'markdown', 'txt', 'rst', 'py', 'pyi', 'ipynb', 'rb', 'go', 'rs', 'java',
  'kt', 'kts', 'swift', 'c', 'h', 'cpp', 'cc', 'hpp', 'cs', 'php', 'sh', 'bash', 'zsh', 'fish', 'ps1', 'bat', 'cmd', 'sql', 'graphql', 'gql', 'proto', 'yml',
  'yaml', 'toml', 'xml', 'xsl', 'svg', 'csv', 'tsv', 'xls', 'xlsx', 'doc', 'docx', 'ppt', 'pptx', 'pdf', 'png', 'jpg', 'jpeg', 'gif', 'webp', 'ico', 'bmp',
  'tif', 'tiff', 'heic', 'heif', 'avif', 'mp3', 'wav', 'ogg', 'flac', 'm4a', 'mp4', 'mov', 'mkv', 'avi', 'webm', 'zip', 'gz', 'tar', 'tgz', '7z', 'rar', 'bz2',
  'xz', 'jar', 'apk', 'aab', 'log', 'lock', 'env', 'ini', 'cfg', 'conf', 'properties', 'tf', 'hcl', 'vue', 'svelte', 'astro', 'lua', 'dart', 'r', 'scala', 'ex',
  'exs', 'erl', 'hs', 'clj', 'zig', 'wasm', 'woff', 'woff2', 'ttf', 'otf', 'eot', 'sqlite', 'sqlite3', 'db', 'diff', 'patch', 'key', 'pem', 'crt', 'cer', 'pub',
  'gradle', 'xcodeproj', 'dockerfile', 'tex', 'bib', 'rtf', 'epub', 'obj', 'stl', 'psd', 'ai', 'sketch', 'fig', 'http', 'rest', 'nix', 'vim', 'org', 'srt', 'vtt',
];
const FILE_NAMES = [
  'package.json', 'package-lock.json', 'yarn.lock', 'pnpm-lock.yaml', 'bun.lockb', 'tsconfig.json', 'jsconfig.json', '.gitignore', '.gitattributes', '.gitmodules',
  '.gitkeep', '.env', '.env.local', '.env.example', 'dockerfile', 'docker-compose.yml', 'docker-compose.yaml', '.dockerignore', 'readme.md', 'readme', 'license',
  'license.md', 'changelog.md', 'contributing.md', 'code_of_conduct.md', 'security.md', 'makefile', 'cmakelists.txt', '.eslintrc', '.eslintrc.json', '.eslintrc.js',
  'eslint.config.js', 'eslint.config.mjs', '.prettierrc', '.prettierignore', 'prettier.config.js', '.editorconfig', '.babelrc', 'babel.config.js', 'vite.config.ts',
  'vite.config.js', 'webpack.config.js', 'rollup.config.js', 'jest.config.js', 'jest.config.ts', 'vitest.config.ts', 'tailwind.config.js', 'tailwind.config.ts',
  'next.config.js', 'next.config.mjs', '.npmrc', '.nvmrc', 'requirements.txt', 'pyproject.toml', 'cargo.toml', 'cargo.lock', 'go.mod', 'go.sum', 'gemfile',
  'gemfile.lock', 'build.gradle', 'build.gradle.kts', 'settings.gradle', 'settings.gradle.kts', 'pom.xml', '.gitlab-ci.yml', 'jenkinsfile', 'procfile', 'vercel.json',
  'netlify.toml', 'firebase.json', 'composer.json', 'deno.json', 'robots.txt', 'favicon.ico', 'index.html', 'values.yaml', 'chart.yaml', 'main.go', 'manifest.json',
  'androidmanifest.xml', 'gradle.properties', 'gradlew', 'gradlew.bat', 'codeowners', 'authors', 'notice', 'notice.md', 'todo.md', 'justfile', 'taskfile.yml',
];
const FOLDER_NAMES = [
  'src', 'source', 'docs', 'doc', 'documentation', 'test', 'tests', '__tests__', 'spec', 'specs', 'node_modules', '.git', '.github', '.vscode', '.idea', 'assets',
  'images', 'img', 'icons', 'static', 'public', 'dist', 'build', 'out', 'bin', 'config', 'configs', '.config', 'scripts', 'lib', 'libs', 'vendor', 'components',
  'pages', 'views', 'utils', 'helpers', 'hooks', 'services', 'api', 'models', 'controllers', 'routes', 'middleware', 'types', 'styles', 'css', 'fonts', 'data',
  'db', 'database', 'logs', 'log', 'tmp', 'temp', 'packages', 'tools', 'examples', 'migrations', 'android', 'ios', 'docker', 'media', 'patches', 'notebooks',
  'exports', 'shared', 'private', 'plugins', 'themes', 'locales', 'i18n', 'fixtures', 'mocks', 'cache', '.cache', 'coverage', 'backup', 'archive', 'cli',
  'core', 'server', 'client', 'web', 'app', 'mobile', 'desktop', 'infra', 'terraform', 'k8s', 'kubernetes', 'helm', 'ci', '.circleci', '.husky', '.gitlab',
  'secrets', 'keys', 'certs', 'resources', 'templates', 'layouts', 'store', 'state', 'redux', 'sql', 'queries', 'scripts', 'workflows', 'tasks', 'jobs',
];

const pkgDir = process.argv[2] && !process.argv[2].startsWith('--') ? path.resolve(process.argv[2]) : null;
if (!pkgDir) { console.error('usage: node tools/gen-file-icons.js <material-icon-theme package dir> [--check]'); process.exit(2); }
const j = JSON.parse(fs.readFileSync(path.join(pkgDir, 'dist', 'material-icons.json'), 'utf8'));
const pkg = JSON.parse(fs.readFileSync(path.join(pkgDir, 'package.json'), 'utf8'));
if (pkg.version !== SOURCE.version || pkg.license !== 'MIT') { console.error('expected material-icon-theme ' + SOURCE.version + ' (MIT), got ' + pkg.version + ' (' + pkg.license + ')'); process.exit(2); }

const light = j.light || {};
const used = new Set();
const missing = [];
const blocked = [];
const pick = (kind, key, table, lightTable) => {
  const icon = table[key];
  if (!icon) { missing.push(kind + ' ' + key); return null; }
  if (BLOCKED_ICON.test(icon)) { blocked.push(kind + ' ' + key + ' -> ' + icon); return null; }
  used.add(icon);
  if (lightTable && lightTable[key]) used.add(lightTable[key]);
  return icon;
};

const map = { ext: {}, names: {}, folders: {}, light: {} };
EXTENSIONS.forEach((k) => { const i = pick('ext', k, j.fileExtensions, light.fileExtensions); if (i) map.ext[k] = i; if (i && light.fileExtensions && light.fileExtensions[k]) map.light[i] = light.fileExtensions[k]; });
FILE_NAMES.forEach((k) => { const i = pick('name', k, j.fileNames, light.fileNames); if (i) map.names[k] = i; if (i && light.fileNames && light.fileNames[k]) map.light[i] = light.fileNames[k]; });
FOLDER_NAMES.forEach((k) => {
  const closed = pick('folder', k, j.folderNames, light.folderNames);
  const open = pick('folder-open', k, j.folderNamesExpanded, light.folderNamesExpanded);
  if (closed && open) {
    map.folders[k] = [closed, open];
    if (light.folderNames && light.folderNames[k]) map.light[closed] = light.folderNames[k];
    if (light.folderNamesExpanded && light.folderNamesExpanded[k]) map.light[open] = light.folderNamesExpanded[k];
  }
});
const defaults = { file: j.file, folder: j.folder, folderOpen: j.folderExpanded, root: j.rootFolder, rootOpen: j.rootFolderExpanded };
Object.values(defaults).forEach((i) => used.add(i));
// Drop mappings whose icon was blocked after the fact and unused folder pairs.
const icons = {};
const idRefs = /url\(#([^)]+)\)/g;
Array.from(used).sort().forEach((name) => {
  const file = path.join(pkgDir, 'icons', name + '.svg');
  const svg = fs.readFileSync(file, 'utf8');
  const root = svg.match(/<svg([^>]*)>/)[1];
  const box = (root.match(/viewBox="([^"]+)"/) || [])[1] || '0 0 16 16';
  // Presentation attributes of the root element are kept: most icons say fill="none" there and rely on it (a bare path would draw black).
  const attrs = {};
  PRESENTATION_ATTRS.forEach((a) => { const m = root.match(new RegExp('\\s' + a + '="([^"]*)"')); if (m) attrs[a] = m[1]; });
  let markup = svg.match(/<svg[^>]*>([\s\S]*)<\/svg>/)[1].trim();
  // Several icons are inlined in one page: ids that gradients and clip paths use are made unique per icon, other ids are dropped.
  const refs = new Set();
  markup.replace(idRefs, (m, id) => { refs.add(id); return m; });
  refs.forEach((id) => { markup = markup.split('#' + id + ')').join('#fi-' + name + '-' + id + ')').split('id="' + id + '"').join('id="fi-' + name + '-' + id + '"'); });
  markup = markup.replace(/\s+id="(?!fi-)[^"]*"/g, '');
  icons[name] = Object.keys(attrs).length ? { box, attrs, markup } : { box, markup };
});

const header = "(function (Fam) {\n  'use strict';\n"
  + '  // Generated by tools/gen-file-icons.js from ' + SOURCE.package + ' ' + SOURCE.version + ' (MIT, commit ' + SOURCE.commit + ', see NOTICE.md 1b). Do not edit.\n'
  + '  // icons: name -> {box, attrs?, markup} (the package SVGs, untouched; attrs = presentation attributes of the root element). ext: extension (also compound: "test.ts") -> icon. names: lower-case file name -> icon.\n'
  + '  // folders: lower-case folder name -> [closed icon, open icon]. light: icon -> its light-theme variant (shown when data-theme is light).\n'
  + '  // defaults: file, folder, folderOpen, root, rootOpen.\n';
const body = '  Fam.fileIconData = Object.freeze({\n    source: ' + JSON.stringify(SOURCE) + ',\n    defaults: ' + JSON.stringify(defaults) + ',\n    ext: ' + JSON.stringify(map.ext)
  + ',\n    names: ' + JSON.stringify(map.names) + ',\n    folders: ' + JSON.stringify(map.folders) + ',\n    light: ' + JSON.stringify(map.light) + ',\n    icons: ' + JSON.stringify(icons) + ',\n  });\n}(window.Fam = window.Fam || {}));\n';
const text = header + body;

if (process.argv.includes('--check')) {
  const current = fs.existsSync(OUT) ? fs.readFileSync(OUT, 'utf8') : '';
  if (current !== text) { console.error('file-icons-data.js is not what the generator produces'); process.exit(1); }
  console.log('file-icons-data.js matches the generator');
} else {
  fs.writeFileSync(OUT, text);
  console.log('icons', Object.keys(icons).length, 'ext', Object.keys(map.ext).length, 'names', Object.keys(map.names).length, 'folders', Object.keys(map.folders).length, 'light', Object.keys(map.light).length, 'bytes', text.length);
  console.log('not in the package (skipped):', missing.join(', '));
  console.log('blocked (vendor marks / spark shapes):', blocked.join(', '));
}
