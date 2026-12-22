'use strict';
const { C, F, V, FILE, FILES } = require('../c.js');
const A = 'files';
// Redesign R1 (brief section 23): the preview header is gone; the meta line lives in the app bar menu "More actions" > Details.
const DETAILS = [['tap', 'More actions'], ['tap', 'Details']];
const CLOSE = ['press', 'Escape'];
// The menu of a view that has one (preview, editor, grid): open it, tap an item.
const MORE = (item) => [['tap', 'More actions'], ['tap', item]];
// Every fixture file of SPEC F.8 that has a viewer, with the type the preview header must report.
// [path, type text, own]: own = the file opens on its own screen (image SC-69, archive SC-70, hex SC-36), whose Details has no "Detected:" line.
const FAMILIES = [
  ['README.md', 'Markdown'], ['src/app.ts', 'TypeScript'], ['index.html', 'HTML'], ['data/users.csv', 'CSV'], ['data/metrics.tsv', 'CSV'], ['package.json', 'JSON'],
  ['config/broken.json', 'JSON'], ['config/feed.xml', 'XML'], ['config/app.yaml', 'YAML'], ['config/tool.toml', 'TOML'], ['assets/logo.png', 'PNG', 1], ['assets/icon.svg', 'SVG'],
  ['assets/favicon.ico', 'ICO', 1], ['assets/scan.tiff', 'TIFF', 1], ['docs/spec.pdf', 'PDF'], ['docs/budget.xlsx', 'OOXML'], ['media/demo.mp4', 'MP4'], ['media/chime.ogg', 'Ogg'],
  ['dist/release.tar.gz', 'tar', 1], ['dist/bundle.zip', 'zip', 1], ['notebooks/explore.ipynb', 'Notebook'], ['patches/fix-login.diff', 'patch'], ['logs/build.log', 'log'],
  ['logs/huge.log', 'Text'], ['data/app.sqlite', 'SQLite'], ['fonts/Display.woff2', 'Font'], ['bin/blob.bin', 'ELF executable', 1],
];

module.exports = [
  C('F-059-1', A, 'Explorer (brief N): one tree, everything shown, ignored dimmed, git line; no sort or hidden toggles', ['US-059'], ['SC-29'], 'CORE', [
    FILES(), ['see', 'src'], ['see', 'README.md'], ['see', 'package.json'], ['see', '.gitignore'], ['see', '.claude'], V('node_modules, folder, ignored by git'), V('notes.txt, file, untracked'), V('package.json, file, modified'),
    ['see', 'plan/v1*'], ['see', '12 changes'], ['notsee', 'Hidden files'], ['notsee', 'Hide ignored'], ['notsee', 'Sort'], ['notsee', 'Modified']]),
  C('F-141-1', A, 'Explorer git status: names carry the status in the accessible name, folders with changes say so, the git line shows branch, sync and the change count', ['US-141'], ['SC-29', 'SC-62'], 'N', [
    FILES(), V('Branch plan/v1, uncommitted changes'), ['see', 'plan/v1*'], ['see', '↑1 ↓0'], ['see', '12 changes'],
    V('package.json, file, modified'), V('notes.txt, file, untracked'), V('assets, folder, contains changes'), V('node_modules, folder, ignored by git'),
    ['assert', 'an unchanged folder carries no change marker (TN)', (Fam, a, X) => { const e = X.find(a); return (!!e && !/contains changes/.test(e.getAttribute('aria-label') || '')) || (e ? 'marked: ' + e.getAttribute('aria-label') : 'no row'); }, '.claude, folder'],
    ['tap', '/^Branch plan\\/v1/'], ['see', 'Upstream'], ['see', 'Last commit'], ['press', 'Escape'], ['tap', '12 changes'], ['adv', 400], ['see', 'login.test.ts']]),
  C('F-141-2', A, 'Explorer git status: a folder that is not a repository shows no git line (TN)', ['US-141'], ['SC-29'], 'N', [
    FILES('', 'p-work'), ['see', 'README.md'], ['notsee', 'changes'], ['notsee', 'No changes'], ['assert', 'no branch control', (Fam, a, X) => !X.find('/^Branch /') || 'a branch control is shown']]),
  C('F-059-2', A, 'Explorer: folders expand and collapse inline (no drill-down pages)', ['US-059'], ['SC-29'], 'P', [
    FILES(), ['tap', 'src'], ['see', 'auth'], ['tap', 'auth'], ['see', 'session.ts'], ['tap', 'src'], ['notsee', 'session.ts'], ['tap', 'src'], ['see', 'app.ts']]),
  C('F-059-3', A, 'Session Files tab follows the session folder', ['US-059'], ['SC-17'], 'N', [
    ['go', '#/session/{Docs sweep}/files'], ['see', 'architecture.md']]),
  C('F-059-4', A, 'Files states: no permission, offline', ['US-059'], ['SC-29'], 'P', [
    FILES('private'), ['see', 'No permission to read this folder'], FILES('src'), ['select', 'Force state', 'offline'], ['see', '/not connected/i'], V('Retry')]),
  C('F-060-1', A, 'Every fixture family opens by content; More actions > Details reports the detected type', ['US-060'], ['SC-31'], 'P',
    FAMILIES.flatMap(([p, t, own]) => [FILE(p)].concat(DETAILS, own ? [] : [['see', 'Detected:']], [['see', t], CLOSE]))),
  C('F-061-1', A, 'Text and code: line numbers, wrap toggle in the menu, Ctrl+F opens find', ['US-061'], ['SC-31'], 'N', [
    FILE('src/app.ts'), ['see', '/^1\\s/m'], ['press', 'Control+f'], F('Find'), ['press', 'Escape'], ['tap', 'More actions'], ['tap', 'Wrap lines'],
    ['assert', 'the viewer wraps lines', () => !!document.querySelector('#fam-app .files-lines--wrap') || 'no files-lines--wrap']]),
  C('F-062-1', A, 'Markdown: Preview | Source (icon toggle below 400 dp); Source shows the fence, Preview draws the Mermaid block with its own Preview | Source switch', ['US-062'], ['SC-31'], 'N', [
    FILE('README.md'), ['tap', '=Show Source', null, { when: 'compact' }], ['tap', '=Source', null, { when: '!compact' }], ['see', 'mermaid'],
    ['tap', '=Show Preview', null, { when: 'compact' }], ['tap', '=Preview', null, { when: '!compact' }],
    ['assert', 'the Mermaid block is back, drawn or drawing, with its own switch (Diagram preview, Diagram source)', () => !!window.__acc.find('Diagram preview') && !!window.__acc.find('Diagram source') || 'no diagram block']]),
  C('F-063-1', A, 'Image viewer: fit to screen, dimensions and format', ['US-063'], ['SC-69'], 'N', [
    FILE('assets/logo.png'), ['see', '512'], ['see', 'PNG']]),
  C('F-064-1', A, 'Unknown binary: magic bytes, hex rows, Save to phone, detected type in Details', ['US-064'], ['SC-36'], 'N', [
    FILE('bin/blob.bin'), ['see', '7F 45 4C 46'], ['tap', 'More actions'], V('Save to phone'), ['tap', 'Details'], ['see', 'ELF executable']]),
  C('F-064-2', A, 'Hex view row width: 8 bytes compact, 16 when wide (never more)', ['US-064'], ['SC-36'], 'CORE', [
    FILE('bin/blob.bin'), ['assert', 'bytes per hex row matches the size class', (Fam) => {
      const want = { compact: 8, medium: 16, expanded: 16, large: 16 }[Fam.layout.get().sizeClass];
      const row = Array.from(document.querySelectorAll('#fam-app .fv-hex .fv-vt-row')).find((e) => /^[0-9A-F]{4,8}/i.test(e.innerText.trim()));
      if (!row) return 'no hex row';
      const n = (row.innerText.match(/\b[0-9A-F]{2}\b/g) || []).length;
      return n === want || 'bytes per row ' + n + ' want ' + want; }]]),
  C('F-065-1', A, 'Huge file: first 1 MiB with Load more; read error shows Retry', ['US-065'], ['SC-31'], 'P', [
    FILE('logs/huge.log'), ['see', 'Showing the first 1 MiB of 48 MiB'], V('Load more'), FILE('README.md'), ['select', 'Force state', 'error'], ['see', 'Retry']]),
  C('F-066-1', A, 'Protected files: marked in the tree, nothing shown in the preview', ['US-066'], ['SC-31', 'SC-29'], 'N', [
    FILES(), V('.env, protected file'), FILE('.env'), ['see', 'Protected file. Familiar does not open secrets or sign-in files.'], ['notsee', 'TOKEN=']]),
  C('F-067-1', A, 'Symlink outside the project: confirm, then its files open read-only (no Edit)', ['US-067'], ['SC-71', 'SC-29'], 'N', [
    FILES(), ['tap', 'shared'], ['see', 'Open outside the project?'], ['see', '~/work/atlas-api/shared'], ['focus', 'Cancel'], ['tap', 'Open read-only'], ['tap', 'index.ts'],
    ['assert', 'no Edit control on a read-only file', (Fam, a, A) => (A.find('=Edit') ? 'Edit is offered' : true)], ['see', '/read-only|outside the project/i']]),
  C('F-068-1', A, 'Save a copy to the phone through the simulated picker (More actions)', ['US-068'], ['SC-79', 'SC-31'], 'N', [
    FILE('README.md'), ['tap', 'More actions'], ['tap', 'Save a copy'], ['see', 'Save to phone'], ['tap', '=Save'], ['see', 'Saved']]),
  C('F-069-1', A, 'Quick open: Ctrl+P (or the search icon), fuzzy search, Enter opens the file', ['US-069'], ['SC-30'], 'N', [
    FILES(), ['press', 'Control+p'], V('Search files'), ['type', 'Search files', 'lgtst'], ['see', 'login.test.ts'], ['press', 'Enter'], ['notsee', 'Search files'],
    ['assert', 'login.test.ts opened in the preview', () => /\/file\//.test(location.hash) || 'route was ' + location.hash]]),
  C('F-070-1', A, 'Archive contents: entries, encrypted marker, no extraction', ['US-070'], ['SC-70'], 'N', [
    FILE('dist/bundle.zip'), ['see', 'Encrypted entry', { when: '!compact' }],
    ['assert', 'compact: the encrypted marker is an icon named "Encrypted entry" (files-05, no Notes column below 600 dp)', () => !!document.querySelector('#fam-app [role=img][aria-label="Encrypted entry"]') || 'no marker icon', { when: 'compact' }], ['notsee', '=Extract'], FILE('dist/release.tar.gz'), ['see', '14']]),
  C('F-083-1', A, 'Text editor: dirty marker, explicit Save, EOL badge in Details, no autosave', ['US-083'], ['SC-32'], 'N', [
    FILE('src/app.ts', 'edit')].concat(DETAILS, [['see', 'LF · UTF-8'], CLOSE, ['tap', 'Text of app.ts'], ['press', 'End'], ['press', 'x'], ['see', '•'], ['adv', 60000], ['see', '•'], ['tap', '=Save'], ['adv', 800], ['see', 'Saved'], ['notsee', '•']])),
  C('F-083-2', A, 'Editing warns when a session is working in the project', ['US-083'], ['SC-31', 'SC-32'], 'P', [
    FILE('src/app.ts'), ['tap', 'Edit'], ['see', 'A session is working in this project and may change this file.']]),
  C('F-084-1', A, 'Unsaved changes dialog: Save, Discard, Keep editing is focused', ['US-084'], ['SC-34'], 'N', [
    FILE('src/app.ts', 'edit'), ['tap', 'Text of app.ts'], ['press', 'x'], ['press', 'Escape'], ['see', 'Save changes to app.ts?'], ['focus', 'Keep editing'], V('Save'), V('Discard')]),
  C('F-085-1', A, 'Save conflict: agent edits the file while it is open', ['US-085'], ['SC-35'], 'N', [
    FILE('src/app.ts', 'edit'), ['tap', 'Text of app.ts'], ['press', 'x'], ['script', 'IS-08'], ['adv', 11000], ['tap', '=Save'], ['see', 'changed on Studio desktop'],
    V('Overwrite'), V('Reload'), ['tap', 'More actions'], V('Show differences'), V('Save as copy')]),
  C('F-086-1', A, 'Read-only when unsafe: over the edit cap', ['US-086'], ['SC-32'], 'P', [FILE('logs/huge.log', 'edit'), ['see', 'Too large to edit here']]),
  C('F-087-1', A, 'HTML preview is static: scripts off, network off, no way to run scripts (SPEC DEC-13)', ['US-087'], ['SC-31'], 'N', [
    FILE('index.html'), ['see', 'Scripts off'], ['see', 'Network off'], ['notsee', 'Run scripts']]),
  C('F-088-1', A, 'HTML editor: Source | Preview, preview refreshes 500 ms after typing stops', ['US-088'], ['SC-63'], 'N', [
    FILE('index.html', 'html'), V('Preview'), ['tap', 'HTML source of index.html'], ['press', 'x'], ['adv', 600], ['tap', 'Preview'],
    ['assert', 'the static preview frame is shown', () => !!document.querySelector('#fam-app iframe') || 'no preview iframe']]),
  C('F-089-1', A, 'CSV table: frozen header, delimiter and quoting shown, Edit cells offered', ['US-089'], ['SC-31', 'SC-33'], 'N', [
    FILE('data/users.csv'), ['see', 'comma · quoted · CRLF'], ['see', 'city'], V('Edit')]),
  C('F-090-1', A, 'CSV edit keeps delimiter, quoting and line endings; one cell changed', ['US-090'], ['SC-33'], 'N', [
    FILE('data/users.csv', 'grid'), ['tap', 'Lyon'], ['press', 'Enter'], ['press', 'Control+a'], ['press', 'Backspace'], ['press', 'Enter'], ['tap', '=Save'], ['adv', 600], ['see', 'Saved. Only 1 cell changed']]),
  C('F-090-2', A, 'CSV above 10,000 rows is read-only with the reason', ['US-090'], ['SC-33'], 'P', [FILE('exports/invoices-2026-11.csv', null, 'p-ledger'), ['see', 'files above 10,000 rows cannot be edited']]),
  C('F-091-1', A, 'JSON valid and invalid with the line; XML validated', ['US-091'], ['SC-31'], 'P', [
    FILE('package.json'), ['tap', '=More actions'], ['tap', 'Details'], ['see', 'JSON, valid'], ['notsee', 'unexpected'], ['press', 'Escape'], FILE('config/broken.json'), ['see', '/Line [34]: unexpected ","/'], FILE('config/feed.xml'), ['see', 'XML']]),
  C('F-092-1', A, 'Changes list: status letters, counts, binary change, read-only', ['US-092'], ['SC-62'], 'N', [
    ['go', '#/session/{Fix flaky login test}/changes'], ['see', 'login.test.ts'], ['see', '+12'], ['see', 'retry.ts'], ['see', 'old-auth.ts'], ['see', 'notes.txt'],
    ['tap', 'logo.png'], ['see', 'Binary file changed (24 KiB'], ['notsee', 'Commit'], ['notsee', 'Stage']]),
  C('F-092-2', A, 'Changes state: not a git repository', ['US-092'], ['SC-62'], 'P', [['go', '#/session/{Workspace-wide lint}/changes'], ['see', 'Not a git repository']]),
  C('F-114-1', A, 'PDF viewer: page 1 of 3 with navigation', ['US-114'], ['SC-31'], 'P', [FILE('docs/spec.pdf'), ['see', 'Page 1 of 3'], ['tap', 'Next page'], ['see', 'Page 2 of 3']]),
  C('F-115-1', A, 'Audio and video: play, pause, time (simulated)', ['US-115'], ['SC-31'], 'P', [
    FILE('media/chime.ogg'), ['tap', 'Play'], ['adv', 1000], ['see', '0:01'], ['tap', 'Pause'], FILE('media/demo.mp4'), ['see', '0:42']]),
  C('F-116-1', A, 'Notebook is detected as a notebook (simulated viewer, SPEC row: no decoders)', ['US-116'], ['SC-31'], 'P', [FILE('notebooks/explore.ipynb')].concat(DETAILS, [['see', 'Detected: Notebook']])),
  C('F-117-1', A, 'Image zoom up to 8x (Zoom in steps 1.5x; capped at 8x, then Zoom in is disabled)', ['US-117'], ['SC-69'], 'P', [
    FILE('assets/logo.png'), ['tap', 'Zoom in'], ['tap', 'Zoom in'], ['tap', 'Zoom in'], ['tap', 'Zoom in'], ['tap', 'Zoom in'],
    ['assert', 'zoom after 5 steps is 1.5^5 = 7.6x', (Fam) => { const z = Object.values(Fam.store.get('ui.files.image') || {}).map((v) => v.zoom); return z.some((x) => Math.abs(x - 7.59) < 0.05) || 'zoom values: ' + z.join(','); }],
    ['tap', 'Zoom in'], ['assert', 'zoom is capped at 8x', (Fam) => { const z = Object.values(Fam.store.get('ui.files.image') || {}).map((v) => v.zoom); return z.some((x) => x === 8) || 'zoom values: ' + z.join(','); }]]),
  C('F-HEIF-1', A, 'HEIF: unsupported message, supported when the panel toggle is on', ['US-063'], ['SC-31'], 'P', [
    FILE('assets/photo.heic'), ['see', 'This phone cannot show HEIF images'], ['toggle', 'Device supports HEIF', true], FILE('assets/photo.heic'), ['notsee', 'This phone cannot show HEIF images']]),
  C('F-125-1', A, 'List and detail on list screens at wide sizes (Computers, Settings); Projects is a sidebar group, not a screen (brief R1)', ['US-125'], ['SC-10', 'SC-37', 'SC-39'], 'N', [
    ['go', '#/computers'], ['see', 'Studio desktop'], ['go', '#/settings'], ['see', 'Appearance'], ['see', 'Updates', { when: 'listdetail' }]]),
];
