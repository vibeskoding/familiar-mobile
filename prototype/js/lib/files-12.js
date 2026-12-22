(function (Fam) {
  'use strict';
  // files-12 (owner b13-browser): the fake filesystem behind every file screen. Listing and metadata only; file
  // CONTENT lives in the store `files{}` seed (read by the viewers). Everything is synchronous and in memory.
  // Exposes Fam.lib.files: listDir, stat, search, ownerInfo, relativePath, resolvePath, displayPath.
  const files = (Fam.lib.files = Fam.lib.files || {});

  const KIB = 1024;
  const MIB = KIB * KIB;
  const MAX_LINK_HOPS = 8;
  const DEFAULT_DIR_AGE = '30d';
  const DEFAULT_SEARCH_LIMIT = 50;
  const OFFLINE_STATUSES = new Set(['unreachable', 'offline', 'disconnected', 'reconnecting']);
  const AGE_UNIT_MS = { m: Fam.MS.minute, h: Fam.MS.hour, d: Fam.MS.day };
  const PROTECTED_NAME = /^(\.env(\..+)?|id_(rsa|ed25519|ecdsa)|\.credentials\.json|.+\.(pem|key))$/;
  const WORD_BOUNDARY = /[/._\-\s]/;
  const GIT_SEVERITY = ['C', 'D', 'M', 'A', 'R', 'U'];
  const SCORE = { match: 1, run: 3, boundary: 4, basename: 5, lengthPenalty: 0.01 };

  const kib = (n) => Math.round(n * KIB);
  const mib = (n) => Math.round(n * MIB);

  // ---- row builders (paths are relative to the space base) -------------------------------------------------------
  const file = (rel, size, age, family, detect, flags) => Object.assign({ kind: 'file', rel, size, age, family, detect }, flags);
  const dir = (rel, age, flags) => Object.assign({ kind: 'dir', rel, age: age || DEFAULT_DIR_AGE }, flags);
  const link = (rel, target, age) => ({ kind: 'symlink', rel, target, age, family: 'symlink', detect: 'Symbolic link' });
  const readme = (age) => file('README.md', kib(1.2), age, 'markdown', 'Markdown');

  // SPEC §F.8: one file per family of the plan's rendering matrix.
  const ATLAS_WEB = [
    readme('2d'),
    file('CLAUDE.md', kib(1.4), '2d', 'markdown', 'Markdown'),
    file('CLAUDE.local.md', 180, '6d', 'markdown', 'Markdown', { ignored: true }),
    file('src/app.ts', kib(4.2), '3h', 'code', 'Code (TypeScript)'),
    file('src/login.test.ts', kib(1.8), '40m', 'code', 'Code (TypeScript)'),
    file('src/auth/session.ts', kib(2.6), '55m', 'code', 'Code'),
    file('src/auth/retry.ts', kib(1.1), '30m', 'code', 'Code (TypeScript)'),
    file('index.html', kib(2.2), '4d', 'html', 'HTML'),
    file('notes.txt', 312, '1d', 'text', 'Text'),
    file('package.json', kib(1.1), '6d', 'json', 'JSON (valid)'),
    file('data/users.csv', kib(1.4), '5d', 'csv', 'CSV (comma, quoted, CRLF)'),
    file('data/metrics.tsv', kib(0.9), '5d', 'csv', 'CSV (tab)'),
    file('data/app.sqlite', kib(96), '9d', 'sqlite', 'SQLite'),
    file('config/broken.json', kib(0.2), '8d', 'json', 'JSON (invalid)'),
    file('config/feed.xml', kib(0.8), '8d', 'xml', 'XML'),
    file('config/app.yaml', kib(0.4), '8d', 'yaml', 'YAML'),
    file('config/tool.toml', kib(0.3), '8d', 'toml', 'TOML'),
    link('config/app.local.yaml', 'app.yaml', '8d'),
    file('assets/logo.png', kib(24), '12d', 'image', 'Raster image (PNG)'),
    file('assets/photo.heic', mib(1.9), '12d', 'heif', 'HEIF'),
    file('assets/icon.svg', kib(1.2), '12d', 'svg', 'SVG'),
    file('assets/favicon.ico', kib(4.3), '12d', 'ico', 'ICO'),
    file('assets/scan.tiff', mib(2.1), '12d', 'tiff', 'TIFF'),
    file('docs/spec.pdf', kib(312), '15d', 'pdf', 'PDF'),
    file('docs/architecture.md', kib(1), '15d', 'markdown', 'Markdown'),
    file('docs/budget.xlsx', kib(18), '20d', 'office', 'Office (OOXML spreadsheet)'),
    file('media/demo.mp4', mib(8.4), '25d', 'video', 'Video (MP4)'),
    file('media/chime.ogg', kib(64), '25d', 'audio', 'Audio (Ogg)'),
    file('dist/release.tar.gz', mib(2.4), '3d', 'archive', 'Archive (gzip tar)', { ignored: true }),
    file('dist/bundle.zip', mib(1.1), '3d', 'archive', 'Archive (zip)', { ignored: true }),
    file('notebooks/explore.ipynb', kib(22), '18d', 'notebook', 'Notebook'),
    file('patches/fix-login.diff', kib(1.3), '2h', 'diff', 'Diff/patch'),
    file('logs/build.log', kib(12), '1h', 'log', 'Log with ANSI'),
    file('logs/huge.log', mib(48), '1d', 'text', 'Text, large'),
    file('fonts/Display.woff2', kib(38), '30d', 'font', 'Font'),
    file('bin/blob.bin', kib(4), '30d', 'binary', 'Unknown binary'),
    file('.env', 307, '14d', 'protected', 'Protected'),
    file('.gitignore', 64, '30d', 'text', 'Text'),
    file('.claude/settings.json', 180, '20d', 'json', 'JSON (valid)'),
    file('.vscode/settings.json', 220, '20d', 'json', 'JSON (valid)'),
    file('.cache/index.json', kib(6), '1d', 'json', 'JSON (valid)', { ignored: true }),
    dir('.cache', '1d', { ignored: true }),
    file('src/legacy/old-auth.ts', 0, '1d', 'code', 'Code (TypeScript)'),
    file('node_modules/left-pad/index.js', 740, '40d', 'code', 'Code', { ignored: true }),
    dir('node_modules', '40d', { ignored: true }),
    dir('dist', '3d', { ignored: true }),
    dir('private', '60d', { denied: true }),
    link('shared', '../atlas-api/shared', '16d'),
  ];

  const ATLAS_API = [
    readme('5d'),
    file('CLAUDE.md', 900, '5d', 'markdown', 'Markdown'),
    file('package.json', kib(0.9), '7d', 'json', 'JSON (valid)'),
    file('src/server.ts', kib(3.4), '40m', 'code', 'Code (TypeScript)'),
    file('src/limiter.ts', kib(1.9), '35m', 'code', 'Code (TypeScript)'),
    file('shared/types.ts', kib(1.5), '16d', 'code', 'Code (TypeScript)'),
    file('shared/index.ts', 210, '16d', 'code', 'Code (TypeScript)'),
  ];

  const KITE_CLI = [
    readme('1d'),
    file('go.mod', 120, '20d', 'text', 'Text'),
    file('main.go', kib(2.1), '1d', 'code', 'Code (Go)'),
    file('cmd/root.go', kib(1.4), '1d', 'code', 'Code (Go)'),
  ];

  const GARDEN = [
    readme('5d'),
    file('ideas.md', kib(2.2), '5d', 'markdown', 'Markdown'),
    file('journal/2026-12.md', kib(3.8), '6d', 'markdown', 'Markdown'),
  ];

  const LEDGER_ETL = [
    readme('20m'),
    file('CLAUDE.md', 700, '8d', 'markdown', 'Markdown'),
    file('requirements.txt', 96, '30d', 'text', 'Text'),
    file('src/etl.py', kib(5.5), '20m', 'code', 'Code (Python)'),
    file('exports/invoices-2026-11.csv', mib(1.1), '20d', 'csv', 'CSV (comma), 12,000 rows'),
  ];

  const HARBOR_CONFIG = [
    readme('6d'),
    file('values.yaml', kib(2.4), '6d', 'yaml', 'YAML'),
    file('charts/harbor.yaml', kib(3.1), '6d', 'yaml', 'YAML'),
  ];

  const WORK_FOLDER = [
    readme('2d'),
    file('todo.txt', 420, '2d', 'text', 'Text'),
    dir('old-experiments', '40d'),
  ];

  const STUDIO_SKELETON = [
    dir('tmp', '1h'), dir('usr'), dir('var'), dir('opt'), dir('root', '200d', { denied: true }),
    dir('home/dev/Downloads', '5d'), dir('home/dev/.config', '12d'), dir('home/dev/.ssh', '90d', { denied: true }),
    file('home/dev/.bashrc', kib(3.7), '90d', 'text', 'Text'),
    dir('home/dev/.claude', '1h'),
    file('home/dev/.claude/CLAUDE.md', kib(0.9), '9d', 'markdown', 'Markdown'),
    file('home/dev/.claude/settings.json', 240, '9d', 'json', 'JSON (valid)'),
    dir('home/dev/.claude/projects/atlas-web/memory', '1d'),
    file('home/dev/.claude/projects/atlas-web/memory/MEMORY.md', 300, '1d', 'markdown', 'Markdown'),
    file('home/dev/.claude/projects/atlas-web/memory/login-flake.md', 520, '1d', 'markdown', 'Markdown'),
    file('home/dev/.claude/projects/atlas-web/memory/ci-notes.md', 410, '4d', 'markdown', 'Markdown'),
  ];

  const BUILD_SKELETON = [
    dir('var/log', '1h'), dir('home/ci/.cache', '2d'), dir('opt'), dir('home/ci/.claude', '30d'),
    file('home/ci/.claude/CLAUDE.md', 400, '30d', 'markdown', 'Markdown'),
  ];

  const HOMELAB = [
    file('README.md', kib(0.8), '9d', 'markdown', 'Markdown'),
    file('docker-compose.yml', kib(1.6), '9d', 'yaml', 'YAML'),
  ];

  // Onboarding computer c-new "Home server" (IS-07): home folder with one project, one notes folder, a denied ~/.ssh.
  const NEW_COMPUTER_SKELETON = [
    dir('home/dev/.ssh', '90d', { denied: true }),
    dir('home/dev/projects/notes', '3d'),
    file('home/dev/projects/notes/todo.md', 240, '3d', 'markdown', 'Markdown'),
    file('home/dev/.bashrc', kib(3.7), '90d', 'text', 'Text'),
    dir('tmp', '1h'), dir('srv'),
  ];

  // Git repositories (one per project; /home/dev/work is not a repo). Changes of atlas-web match SC-62 (SPEC §F.8).
  const change = (path, status, add, del, extra) => Object.assign({ path, status, add, del }, extra);
  const clean = (branch, subject, age) => ({ branch, upstream: 'origin/' + branch, ahead: 0, behind: 0, last: { subject, age }, changes: [] });
  const REPO_ATLAS_WEB = {
    branch: 'plan/v1', upstream: 'origin/plan/v1', ahead: 1, behind: 0,
    last: { subject: 'Retry login after a stale session', age: '2h' },
    changes: [
      change('src/login.test.ts', 'M', 12, 3), change('src/auth/session.ts', 'M', 4, 1), change('src/app.ts', 'M', 6, 2),
      change('package.json', 'M', 2, 1), change('README.md', 'M', 5, 0), change('assets/logo.png', 'M', 0, 0, { binary: true, sizeBefore: kib(24), sizeAfter: kib(26) }),
      change('src/auth/retry.ts', 'A', 38, 0), change('src/legacy/old-auth.ts', 'D', 0, 51),
      change('docs/budget.xlsx', 'R', 0, 0, { from: 'docs/budget-v0.xlsx' }),
      change('notes.txt', 'U', 0, 0), change('patches/fix-login.diff', 'U', 0, 0), change('config/app.local.yaml', 'U', 0, 0),
    ],
  };

  // Projects (SPEC §F.2) have `project: true` so that symlink targets can be judged "outside the project".
  const SPACES = {
    'c-studio': [
      { base: '/', rows: STUDIO_SKELETON },
      { base: '/home/dev/work', rows: WORK_FOLDER, project: true },
      { base: '/home/dev/work/atlas-web', rows: ATLAS_WEB, project: true, repo: REPO_ATLAS_WEB },
      { base: '/home/dev/work/atlas-api', rows: ATLAS_API, project: true, repo: clean('main', 'Add rate limiter skeleton', '1d') },
      { base: '/home/dev/labs/kite-cli', rows: KITE_CLI, project: true, repo: clean('main', 'Parse the --json flag', '2d') },
      { base: '/home/dev/notes/garden', rows: GARDEN, project: true, repo: clean('main', 'Journal for December', '5d') },
    ],
    'c-new': [
      { base: '/', rows: NEW_COMPUTER_SKELETON },
      { base: '/home/dev/projects/homelab', rows: HOMELAB, project: true, repo: clean('main', 'Add the media stack', '4d') },
    ],
    'c-build': [
      { base: '/', rows: BUILD_SKELETON },
      { base: '/srv/ledger-etl', rows: LEDGER_ETL, project: true, repo: clean('main', 'Export November invoices', '20d') },
      { base: '/home/ci/infra/harbor-config', rows: HARBOR_CONFIG, project: true, repo: clean('main', 'Pin the chart version', '6d') },
    ],
  };

  // ---- path helpers ------------------------------------------------------------------------------------------------
  function resolvePath(base, rel) {
    const parts = (String(rel).charAt(0) === '/' ? [] : String(base).split('/')).concat(String(rel).split('/'));
    const out = [];
    parts.forEach((seg) => {
      if (!seg || seg === '.') return;
      if (seg === '..') out.pop(); else out.push(seg);
    });
    return '/' + out.join('/');
  }

  const parentOf = (path) => Fam.path.dirname(path);
  const joinPath = (dirPath, name) => (dirPath === '/' ? '/' + name : dirPath + '/' + name);

  function relativePath(rootPath, path) {
    if (path === rootPath) return '';
    return path.indexOf(rootPath + '/') === 0 ? path.slice(rootPath.length + 1) : path;
  }

  // ---- index construction (once per computer, lazily) ---------------------------------------------------------------
  let baseTs = null;
  function ageToTs(age) {
    if (baseTs === null) baseTs = Date.parse(Fam.config.clockBaseIso);
    const m = /^(\d+)([mhd])$/.exec(age);
    return baseTs - Number(m[1]) * AGE_UNIT_MS[m[2]];
  }

  function ensureDir(idx, path) {
    if (idx.nodes.has(path)) return;
    idx.nodes.set(path, { name: Fam.path.basename(path), path, kind: 'dir', family: 'folder', detect: 'Folder', mtime: null });
    idx.children.set(path, new Set());
    if (path === '/') return;
    const parent = parentOf(path);
    ensureDir(idx, parent);
    idx.children.get(parent).add(path);
  }

  function addRow(idx, space, row) {
    const abs = resolvePath(space.base, row.rel);
    ensureDir(idx, parentOf(abs));
    ensureDir(idx, abs === '/' ? '/' : parentOf(abs));
    const node = idx.nodes.get(abs) || { name: Fam.path.basename(abs), path: abs };
    Object.assign(node, {
      kind: row.kind,
      size: row.kind === 'file' ? row.size : null,
      mtime: ageToTs(row.age),
      family: row.kind === 'dir' ? 'folder' : row.family,
      detect: row.kind === 'dir' ? 'Folder' : row.detect,
      ignored: Boolean(row.ignored),
      denied: Boolean(row.denied),
    });
    if (row.kind === 'symlink') { node.target = row.target; node.targetPath = resolvePath(parentOf(abs), row.target); }
    if (row.kind === 'file' && PROTECTED_NAME.test(node.name)) { node.family = 'protected'; node.detect = 'Protected'; }
    idx.nodes.set(abs, node);
    if (row.kind === 'dir' && !idx.children.has(abs)) idx.children.set(abs, new Set());
    idx.children.get(parentOf(abs)).add(abs);
  }

  // A folder without an explicit age takes the newest mtime below it (post-order, deepest paths first).
  function settleFolderTimes(idx) {
    const folders = Array.from(idx.nodes.values()).filter((n) => n.kind === 'dir' && n.mtime === null);
    folders.sort((a, b) => b.path.length - a.path.length);
    const fallback = ageToTs(DEFAULT_DIR_AGE);
    folders.forEach((folder) => {
      const times = Array.from(idx.children.get(folder.path)).map((p) => idx.nodes.get(p).mtime).filter((t) => t !== null);
      folder.mtime = times.length ? Math.max.apply(null, times) : fallback;
    });
  }

  // Marks changed nodes with their status and every ancestor folder (up to the repo root) with the worst one below it.
  function applyRepo(idx, root, repo) {
    const changes = repo.changes.map((c) => Object.assign({}, c, { abs: resolvePath(root, c.path) }));
    changes.forEach((c) => {
      const node = idx.nodes.get(c.abs);
      node.git = c.status;
      for (let p = parentOf(c.abs); Fam.path.isInside(p, [root]) && p !== parentOf(root); p = parentOf(p)) {
        const folder = idx.nodes.get(p);
        if (!folder.gitWorst || GIT_SEVERITY.indexOf(c.status) < GIT_SEVERITY.indexOf(folder.gitWorst)) folder.gitWorst = c.status;
      }
    });
    idx.repos.push({ root, repo, changes });
  }

  const indexes = new Map();
  function indexFor(computerId) {
    if (indexes.has(computerId)) return indexes.get(computerId);
    const spaces = SPACES[computerId];
    if (!spaces) return null;
    const idx = { nodes: new Map(), children: new Map(), projectRoots: [], repos: [] };
    ensureDir(idx, '/');
    spaces.forEach((space) => {
      ensureDir(idx, space.base);
      if (space.project) idx.projectRoots.push(space.base);
      space.rows.forEach((row) => addRow(idx, space, row));
      if (space.repo) applyRepo(idx, space.base, space.repo);
    });
    settleFolderTimes(idx);
    indexes.set(computerId, idx);
    return idx;
  }

  // ---- symlink resolution -------------------------------------------------------------------------------------------
  // Walks the path segment by segment, replacing every symlink by its target. `followLast` false keeps a final symlink.
  function realPath(idx, path, followLast) {
    let current = '/';
    let hops = 0;
    const segments = resolvePath('/', path).split('/').filter(Boolean);
    segments.forEach((seg, i) => {
      current = joinPath(current, seg);
      const node = idx.nodes.get(current);
      const isLast = i === segments.length - 1;
      if (node && node.kind === 'symlink' && (followLast || !isLast) && hops < MAX_LINK_HOPS) {
        hops += 1;
        current = node.targetPath;
      }
    });
    return current;
  }

  function projectRootOf(idx, path) {
    return idx.projectRoots.filter((root) => Fam.path.isInside(path, [root])).sort((a, b) => b.length - a.length)[0] || null;
  }

  function isIgnored(idx, node) {
    if (node.ignored) return true;
    const root = projectRootOf(idx, node.path);
    if (!root || node.path === root) return false;
    return isIgnored(idx, idx.nodes.get(parentOf(node.path)));
  }

  function toEntry(idx, node, virtualPath) {
    const isLink = node.kind === 'symlink';
    const targetNode = isLink ? idx.nodes.get(realPath(idx, node.targetPath, true)) : null;
    const root = projectRootOf(idx, node.path);
    return Object.freeze({
      name: node.name,
      path: virtualPath,
      kind: node.kind,
      size: node.size === undefined ? null : node.size,
      mtime: node.mtime,
      target: isLink ? node.target : null,
      targetPath: isLink ? node.targetPath : null,
      targetKind: targetNode ? targetNode.kind : null,
      outside: isLink && Boolean(root) && !Fam.path.isInside(node.targetPath, [root]),
      readable: !node.denied,
      hidden: node.name.charAt(0) === '.',
      ignored: isIgnored(idx, node),
      protected: node.family === 'protected',
      detect: node.detect,
      family: node.family,
      git: node.git || null,
      gitDot: node.kind === 'dir' ? node.gitWorst || null : null,
    });
  }

  function isOffline(computerId) {
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === computerId);
    return !SPACES[computerId] || Boolean(computer && OFFLINE_STATUSES.has(computer.status));
  }

  files.isOffline = isOffline;

  // ---- public: listing ----------------------------------------------------------------------------------------------
  // listDir: O(k) for k children. -> {ok:true, entries} | {ok:false, error:'missing'|'denied'|'offline'}
  files.listDir = function listDir(computerId, path) {
    if (isOffline(computerId)) return { ok: false, error: 'offline' };
    const idx = indexFor(computerId);
    const virtual = resolvePath('/', path);
    const real = realPath(idx, virtual, true);
    const node = idx.nodes.get(real);
    if (!node || node.kind !== 'dir') return { ok: false, error: 'missing' };
    if (node.denied) return { ok: false, error: 'denied' };
    const entries = Array.from(idx.children.get(real)).map((p) => idx.nodes.get(p))
      .map((child) => toEntry(idx, child, joinPath(virtual, child.name)));
    return { ok: true, entries };
  };

  // stat does not follow a final symlink (lstat); returns null when the path does not exist.
  files.stat = function stat(computerId, path) {
    if (isOffline(computerId)) return null;
    const idx = indexFor(computerId);
    const virtual = resolvePath('/', path);
    if (virtual === '/') return toEntry(idx, idx.nodes.get('/'), '/');
    const node = idx.nodes.get(joinPath(realPath(idx, parentOf(virtual), true), Fam.path.basename(virtual)));
    return node ? toEntry(idx, node, virtual) : null;
  };

  // ---- public: fuzzy search for quick open ----------------------------------------------------------------------------
  // Greedy subsequence match, case-insensitive. Prefers the file name, word boundaries and runs. O(|text|) per file.
  function fuzzy(query, text, offset) {
    const q = query.toLowerCase();
    const t = text.toLowerCase();
    const idxs = [];
    let score = 0;
    let from = 0;
    for (let i = 0; i < q.length; i += 1) {
      const at = t.indexOf(q.charAt(i), from);
      if (at < 0) return null;
      score += SCORE.match;
      if (idxs.length && at === idxs[idxs.length - 1] - offset + 1) score += SCORE.run;
      if (at === 0 || WORD_BOUNDARY.test(t.charAt(at - 1))) score += SCORE.boundary;
      idxs.push(at + offset);
      from = at + 1;
    }
    return { score, idxs };
  }

  function matchPath(query, rel) {
    const nameStart = rel.lastIndexOf('/') + 1;
    const inName = fuzzy(query, rel.slice(nameStart), nameStart);
    if (inName) return { score: inName.score + SCORE.basename * query.length, idxs: inName.idxs };
    return fuzzy(query, rel, 0);
  }

  // search(computerId, rootPath, query, {includeIgnored:false, limit:50}) -> [{...entry, relPath, score, matchIdx}]
  // Empty query = files by newest first. `matchIdx` are code-unit indices into `relPath`.
  files.search = function search(computerId, rootPath, query, opts) {
    const o = Object.assign({ includeIgnored: false, limit: DEFAULT_SEARCH_LIMIT }, opts);
    if (isOffline(computerId)) return [];
    const idx = indexFor(computerId);
    const needle = String(query || '').trim();
    const hits = [];
    idx.nodes.forEach((node) => {
      if (node.kind !== 'file' || !Fam.path.isInside(node.path, [rootPath])) return;
      const entry = toEntry(idx, node, node.path);
      if (entry.ignored && !o.includeIgnored) return;
      const relPath = relativePath(rootPath, node.path);
      const m = needle ? matchPath(needle, relPath) : { score: 0, idxs: [] };
      if (!m) return;
      hits.push(Object.assign({}, entry, { relPath, score: needle ? m.score - relPath.length * SCORE.lengthPenalty : 0, matchIdx: m.idxs }));
    });
    hits.sort((a, b) => b.score - a.score || b.mtime - a.mtime || (a.path < b.path ? -1 : 1));
    return hits.slice(0, o.limit);
  };

  // True when `path` is, or lies below, a symlink that points outside its project (the "Open read-only" case, SC-71).
  files.isViaOutsideLink = function isViaOutsideLink(computerId, path) {
    if (isOffline(computerId)) return false;
    const idx = indexFor(computerId);
    let current = '/';
    return resolvePath('/', path).split('/').filter(Boolean).some((seg) => {
      current = joinPath(current, seg);
      const node = idx.nodes.get(current);
      if (!node || node.kind !== 'symlink') return false;
      const root = projectRootOf(idx, node.path);
      current = node.targetPath;
      return Boolean(root) && !Fam.path.isInside(node.targetPath, [root]);
    });
  };

  // gitInfo(computerId, path) -> the repository containing `path` (or null when it is not in one):
  // {root, branch, upstream, ahead, behind, dirty, last:{subject, ts}, changes:[{path (absolute), relPath, status,
  // add, del, binary?, from?}]}. Status: M modified, A added, D deleted, U untracked, R renamed, C conflict.
  files.gitInfo = function gitInfo(computerId, path) {
    if (isOffline(computerId)) return null;
    const idx = indexFor(computerId);
    const real = realPath(idx, path, true);
    const found = idx.repos.filter((r) => Fam.path.isInside(real, [r.root])).sort((a, b) => b.root.length - a.root.length)[0];
    if (!found) return null;
    const r = found.repo;
    return Object.freeze({
      root: found.root, branch: r.branch, upstream: r.upstream, ahead: r.ahead, behind: r.behind,
      dirty: found.changes.length > 0, last: Object.freeze({ subject: r.last.subject, ts: ageToTs(r.last.age) }),
      changes: Object.freeze(found.changes.map((c) => Object.freeze(Object.assign({}, c, { path: c.abs, relPath: c.path })))),
    });
  };

  // addFile(computerId, absPath, {size, family, detect}) -> entry | null. Adds a file created at run time (for
  // example "Save as copy") so it shows in listDir and search. The parent folder must exist. O(1).
  const MIME_FALLBACK = { family: 'text', detect: 'Text' };
  files.addFile = function addFile(computerId, absPath, props) {
    if (isOffline(computerId)) return null;
    const idx = indexFor(computerId);
    const path = resolvePath('/', absPath);
    const parent = idx.nodes.get(realPath(idx, parentOf(path), true));
    if (!parent || parent.kind !== 'dir' || parent.denied) return null;
    const p = Object.assign({ size: 0 }, MIME_FALLBACK, props);
    const node = { name: Fam.path.basename(path), path, kind: 'file', size: p.size, mtime: Fam.clock.now(), family: p.family, detect: p.detect, ignored: false, denied: false };
    idx.nodes.set(path, node);
    idx.children.get(parent.path).add(path);
    return toEntry(idx, node, path);
  };

  // Routes carry the short id ('s22'); the seed also has a full uuid in `sessionId`. Accept either.
  const findSession = (sessions, ownerId) => (sessions || []).find((s) => s.id === ownerId || s.sessionId === ownerId);
  files.findSession = findSession;

  // ---- public: owners (a session or a project) ------------------------------------------------------------------------
  // ownerInfo(ownerId) -> {ownerId, kind, computerId, rootPath, cwd, label, currentProjectPath} | null
  files.ownerInfo = function ownerInfo(ownerId) {
    const session = findSession(Fam.store.get('sessions'), ownerId);
    const project = session ? null : (Fam.store.get('projects') || []).find((p) => p.id === ownerId);
    const source = session || project;
    if (!source) return null;
    const computerId = source.computerId;
    const rootPath = session ? session.cwd : project.path;
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === computerId);
    const current = computer && (Fam.store.get('projects') || []).find((p) => p.id === computer.currentProjectId);
    return {
      ownerId,
      kind: session ? 'session' : 'project',
      projectId: session ? session.projectId : project.id,
      computerId,
      rootPath,
      cwd: rootPath,
      label: (project && project.alias) || Fam.path.basename(rootPath),
      currentProjectPath: current ? current.path : null,
    };
  };

  // Home folder shown as "~" (SPEC SC-71 wording), per computer user.
  files.displayPath = function displayPath(computerId, path) {
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === computerId);
    const home = computer && (/^macOS/.test(computer.os) ? '/Users/' : '/home/') + computer.user;
    return home && Fam.path.isInside(path, [home]) ? '~' + path.slice(home.length) : path;
  };

  files.relativePath = relativePath;
  files.resolvePath = resolvePath;
  files.joinPath = joinPath;
}(window.Fam = window.Fam || {}));
