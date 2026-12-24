/*
 * chat-14 (owner b21-agentcfg): Fam.lib.chat.agentConfig, the fake claude configuration of a computer behind the Command menu
 * sheets (and SC-107, the view of a slash command) SC-89 MCP servers, SC-90 Plugins, SC-91 Hooks, SC-92 Instructions and memory, SC-93 Output style, SC-94 Permission
 * rules, SC-95 Sandbox, SC-96 Usage and SC-97 Status. In the real app this is read from, and written to, the `claude`
 * configuration of the computer; here it is seeded per computer and kept in the store at `ui.agentConfig.<computerId>`
 * (output style per project, the claude local setting, at `ui.outputStyle.<projectId>`). The seed is created lazily, so a store reset restores it.
 * Instruction and memory files come from the fake file system (files-12), their content from the `files.<projectId>` seed
 * extended below. Complexity: every read or write is O(n) for the n entries of one list (n <= 30); no unbounded input.
 * Exposes: cliVersion(sessionId) (the session's computer's own claude version), CLAUDE_CLI_VERSION (fallback), FAMILIAR_VERSION, contextOf, read, canWrite, summary, actions (setMcpEnabled, reconnectMcp,
 * setPluginEnabled, setOutputStyle, setSandbox, setAutoCompactWindow, refreshUsage), instructionFiles, memoryFiles, openFile,
 * openSettingsFile, and registerSheet / view (the shared sheet scaffold and row builders).
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const chat = (Fam.lib.chat = Fam.lib.chat || {});

  const CLAUDE_CLI_VERSION = '2.5.3'; // fallback only: a computer without a recorded version
  const FAMILIAR_VERSION = '0.1.0';
  const STORE_PATH = 'ui.agentConfig';
  const STYLE_PATH = 'ui.outputStyle';
  const DEFAULT_STYLE = 'default';
  const RECONNECT_MS = 1200;
  const WORDS_FROM = 'expanded'; // 840 dp: labels next to icons only from here (Addendum AB)
  const OFFLINE_STATUSES = new Set(['unreachable', 'offline', 'disconnected', 'reconnecting']);
  const KIB = 1024;
  const SCOPES = Object.freeze({ user: 'User', project: 'Project', local: 'Local' });
  const SCOPE_ICON = Object.freeze({ user: 'account', project: 'folder', local: 'file' });

  const words = (s) => s.split(' ');

  // ---- output styles (the same list on every computer; the custom one lives in ~/.claude/output-styles) -------------------
  const OUTPUT_STYLES = Object.freeze([
    { id: 'default', label: 'Default', icon: 'list-flat', text: 'Short, direct answers and working code.' },
    { id: 'explanatory', label: 'Explanatory', icon: 'lightbulb', text: 'Explains the reasoning behind each change as it works.' },
    { id: 'learning', label: 'Learning', icon: 'book', text: 'Hands small pieces of the work to you, with hints.' },
    { id: 'terse-review', label: 'Terse review', icon: 'file-text', text: 'Custom: findings only, one line each.' },
  ]);

  // ---- seeds ---------------------------------------------------------------------------------------------------------
  const mcp = (id, name, transport, status, tools, extra) => Object.assign({ id, name, transport, status, enabled: status !== 'disabled', tools: words(tools), attempts: 0 }, extra);
  const hook = (id, event, matcher, command, source, extra) => Object.assign({ id, event, matcher, command, source, enabled: true }, extra);
  const plugin = (id, name, version, source, enabled, text) => ({ id, name, version, source, enabled, text });
  const rule = (id, kind, text, scope) => ({ id, kind, text, scope });

  const FS_TOOLS = 'read_file write_file list_directory search_files move_file create_directory get_file_info';
  const GH_TOOLS = 'list_issues get_issue create_issue_comment list_pull_requests get_pull_request get_pull_request_diff search_code get_file_contents list_commits create_branch';
  const PG_TOOLS = 'query list_tables describe_table explain_query list_schemas';
  const BROWSER_TOOLS = 'navigate click type screenshot read_page console_logs network_requests';

  const SEEDS = {
    'c-studio': () => ({
      mcp: [
        mcp('m-fs', 'filesystem', 'stdio', 'connected', FS_TOOLS, { command: 'npx @modelcontextprotocol/server-filesystem ~/work' }),
        mcp('m-gh', 'github', 'http', 'connected', GH_TOOLS, { command: 'https://mcp.github.example/v1' }),
        mcp('m-pg', 'postgres-readonly', 'stdio', 'failed', PG_TOOLS, { command: 'npx pg-mcp --readonly', error: 'Connection refused: 127.0.0.1:5432', recoverAfter: 1 }),
        mcp('m-br', 'browser', 'stdio', 'disabled', BROWSER_TOOLS, { command: 'npx browser-mcp --headless' }),
      ],
      // What each project's own .mcp.json defines. The list above is the computer's and the user's; a name in both is two servers.
      projectMcp: {
        'p-atlas-web': [
          { name: 'filesystem', command: 'npx @modelcontextprotocol/server-filesystem ~/work' },
          { name: 'github', command: 'https://mcp.github.example/v1' },
          { name: 'postgres-readonly', command: 'npx pg-mcp --readonly' },
        ],
      },
      plugins: [
        plugin('pl-commit', 'commit-helper', '0.8.2', 'team-marketplace', true, 'Drafts commit messages from the staged diff.'),
        plugin('pl-sql', 'sql-tools', '2.1.0', 'team-marketplace', true, 'Schema lookups and query review.'),
        plugin('pl-notes', 'release-notes', '1.0.4', 'github.com/dev-tools/release-notes', false, 'Builds release notes from merged pull requests.'),
        plugin('pl-docs', 'docs-linter', '0.3.0', 'local: ~/work/tools/docs-linter', true, 'Checks docs for broken links and headings.'),
      ],
      hooks: [
        hook('h-guard', 'PreToolUse', 'Bash', './scripts/guard-bash.sh', 'project'),
        hook('h-fmt', 'PreToolUse', 'Edit|Write', 'npx prettier --check "$FILE"', 'project'),
        hook('h-perm', 'PermissionRequest', '*', '~/.familiar/hook permission', 'familiar'),
        hook('h-lint', 'PostToolUse', 'Edit', 'npx eslint --fix "$FILE"', 'user'),
        hook('h-note', 'Notification', '*', '~/.familiar/hook notify', 'familiar'),
        hook('h-stop', 'Stop', '*', '~/.familiar/hook stop', 'familiar'),
        hook('h-chime', 'Stop', '*', 'paplay ~/sounds/done.oga', 'user', { enabled: false }),
        hook('h-fetch', 'SessionStart', 'startup', 'git fetch --quiet', 'project'),
      ],
      rules: [
        rule('r1', 'allow', 'Bash(npm test:*)', 'project'), rule('r2', 'allow', 'Bash(git status)', 'user'), rule('r3', 'allow', 'Read(./src/**)', 'project'),
        rule('r4', 'ask', 'Bash(git push:*)', 'user'), rule('r5', 'ask', 'Bash(npm publish:*)', 'project'), rule('r6', 'ask', 'WebFetch(domain:*)', 'local'),
        rule('r7', 'deny', 'Read(./.env)', 'project'), rule('r8', 'deny', 'Bash(rm -rf:*)', 'user'), rule('r9', 'deny', 'Edit(./.github/**)', 'project'),
      ],
      sandbox: { enabled: true, writePaths: ['{project}', '/tmp', '~/.cache'], network: ['registry.npmjs.org', 'github.com', '*.atlas.internal'] },
      additionalDirectories: ['~/work/design-tokens', '~/work/shared-config'],
      usage: { tokensToday: 1284000 },
      autoCompactWindow: null,
      // What /config shows: the settings files the CLI reads, in its order. A null value is one the computer says is set and does not send.
      settingsFiles: [
        { scope: 'user', keys: [{ key: 'model', value: 'sonnet' }, { key: 'effortLevel', value: 'medium' }, { key: 'autoMemoryEnabled', value: 'true' }, { key: 'env', value: null }, { key: 'apiKeyHelper', value: null }, { key: 'permissions', value: null }] },
        { scope: 'project', keys: [{ key: 'permissions', value: null }, { key: 'hooks', value: null }, { key: 'includeCoAuthoredBy', value: 'false' }] },
        { scope: 'local', keys: [{ key: 'outputStyle', value: 'default' }] },
      ],
    }),
    'c-build': () => ({
      mcp: [mcp('m-fs', 'filesystem', 'stdio', 'connected', FS_TOOLS, { command: 'npx @modelcontextprotocol/server-filesystem /srv' }),
        mcp('m-pg', 'postgres-readonly', 'stdio', 'connected', PG_TOOLS, { command: 'npx pg-mcp --readonly' })],
      plugins: [plugin('pl-sql', 'sql-tools', '2.0.3', 'team-marketplace', true, 'Schema lookups and query review.')],
      hooks: [hook('h-perm', 'PermissionRequest', '*', '~/.familiar/hook permission', 'familiar', { note: 'Update available' }),
        hook('h-stop', 'Stop', '*', '~/.familiar/hook stop', 'familiar', { note: 'Update available' }), hook('h-etl', 'PostToolUse', 'Bash', './ci/log-command.sh', 'project')],
      rules: [rule('r1', 'allow', 'Bash(make test)', 'project'), rule('r2', 'ask', 'Bash(psql:*)', 'user'), rule('r3', 'deny', 'Read(./secrets/**)', 'project')],
      sandbox: { enabled: false, writePaths: ['{project}', '/tmp'], network: ['pypi.org', 'files.pythonhosted.org'] },
      additionalDirectories: ['/srv/fixtures'],
      usage: { tokensToday: 412000 },
      autoCompactWindow: 400000,
      settingsFiles: [{ scope: 'user', keys: [{ key: 'model', value: 'opus' }] }, { scope: 'project' }],
    }),
    'c-travel': () => ({
      mcp: [mcp('m-fs', 'filesystem', 'stdio', 'connected', FS_TOOLS, { command: 'npx @modelcontextprotocol/server-filesystem ~/sketches' })],
      plugins: [],
      hooks: [hook('h-fmt', 'PreToolUse', 'Edit|Write', 'npx prettier --check "$FILE"', 'project')],
      rules: [rule('r1', 'allow', 'Bash(npm run dev)', 'project'), rule('r2', 'deny', 'Bash(rm -rf:*)', 'user')],
      sandbox: { enabled: true, writePaths: ['{project}', '/tmp'], network: ['registry.npmjs.org'] },
      additionalDirectories: [],
      usage: { tokensToday: 96000 },
      autoCompactWindow: null,
      settingsFiles: [],
    }),
  };
  const FALLBACK_SEED = 'c-studio';

  // ---- file content (instruction and memory files) -------------------------------------------------------------------
  const CLAUDE_MD = {
    project: '# Atlas web\n\n## Commands\n- `npm test` runs the unit tests (vitest)\n- `npm run lint` must pass before a commit\n\n## Conventions\n- TypeScript strict; no default exports\n- Tests sit next to the code, `*.test.ts`\n',
    api: '# Atlas API\n\n- Handlers live in `src/`; shared types in `shared/`\n- Every route has a rate limit test\n',
    ledger: '# Ledger ETL\n\n- Python 3.12; run `make test` first\n- Never write to the `exports/` folder by hand\n',
    local: '# Local notes\n\nStaging token lives in 1Password, never in this repo.\n',
    user: '# Personal preferences\n\n- Short answers, no preamble\n- Ask before deleting files\n- Prefer small commits\n',
  };
  const MEMORY = {
    index: '- [Login flake](login-flake.md): the login test fails on a slow CI runner\n- [CI notes](ci-notes.md): runners, caches, retry policy\n',
    flake: '# Login flake\n\nThe test waits for navigation without a timeout. Seen 1 in 5 runs on CI. Fix: wait for the session cookie.\n',
    ci: '# CI notes\n\n- Runners: 4 cores, cold cache after 7 days\n- Retry policy: one retry on infrastructure errors only\n',
  };
  const SETTINGS_JSON = '{\n  "permissions": {\n    "allow": ["Bash(npm test:*)", "Read(./src/**)"],\n    "ask": ["Bash(npm publish:*)"],\n    "deny": ["Read(./.env)", "Edit(./.github/**)"]\n  }\n}\n';
  const USER_SETTINGS_JSON = '{\n  "permissions": {\n    "allow": ["Bash(git status)"],\n    "ask": ["Bash(git push:*)"],\n    "deny": ["Bash(rm -rf:*)"]\n  }\n}\n';
  const STUDIO_HOME = '/home/dev/.claude';
  const MEMORY_DIR = STUDIO_HOME + '/projects/atlas-web/memory';
  const row = (path, text) => ({ name: path.split('/').pop(), path, type: 'file', size: text.length, mtime: Fam.data.base, family: path.endsWith('.json') ? 'json' : 'markdown', detect: path.endsWith('.json') ? 'JSON (valid)' : 'Markdown', content: text });
  const USER_ROWS = [row(STUDIO_HOME + '/CLAUDE.md', CLAUDE_MD.user), row(STUDIO_HOME + '/settings.json', USER_SETTINGS_JSON)];
  Fam.data.extend('files.p-atlas-web', [row('CLAUDE.md', CLAUDE_MD.project), row('CLAUDE.local.md', CLAUDE_MD.local), row('.claude/settings.json', SETTINGS_JSON),
    row(MEMORY_DIR + '/MEMORY.md', MEMORY.index), row(MEMORY_DIR + '/login-flake.md', MEMORY.flake), row(MEMORY_DIR + '/ci-notes.md', MEMORY.ci)].concat(USER_ROWS));
  Fam.data.extend('files.p-atlas-api', [row('CLAUDE.md', CLAUDE_MD.api)].concat(USER_ROWS));
  ['p-work', 'p-kite', 'p-garden'].forEach((id) => Fam.data.extend('files.' + id, USER_ROWS));
  const CI_USER_ROW = row('/home/ci/.claude/CLAUDE.md', CLAUDE_MD.user);
  Fam.data.extend('files.p-ledger', [row('CLAUDE.md', CLAUDE_MD.ledger), CI_USER_ROW]);
  Fam.data.extend('files.p-harbor', [CI_USER_ROW]);

  // ---- context and state ---------------------------------------------------------------------------------------------
  const listOf = (path) => Fam.store.get(path) || [];

  // contextOf(sessionId) -> {session, computer, computerId, project, online}; falls back to the first computer.
  function contextOf(sessionId) {
    const session = listOf('sessions').find((s) => s.id === sessionId || s.sessionId === sessionId) || null;
    const computers = listOf('computers');
    const computer = computers.find((c) => session && c.id === session.computerId) || computers[0] || null;
    const project = session ? listOf('projects').find((p) => p.id === session.projectId) || null : null;
    const online = Boolean(computer) && !OFFLINE_STATUSES.has(computer.status);
    return { session, computer, computerId: computer ? computer.id : FALLBACK_SEED, project, online };
  }

  const pathOf = (computerId) => STORE_PATH + '.' + computerId;

  function seedFor(computerId) {
    const seed = (SEEDS[computerId] || SEEDS[FALLBACK_SEED])();
    const now = Fam.clock.now();
    seed.usage.refreshedAt = now;
    return seed;
  }

  // read(computerId) -> the computer's configuration; the seed is written on first use.
  function read(computerId) {
    let cfg = Fam.store.get(pathOf(computerId));
    if (!cfg) { cfg = seedFor(computerId); Fam.store.set(pathOf(computerId), cfg); }
    return cfg;
  }

  const mutate = (computerId, fn) => Fam.store.set(pathOf(computerId), fn(read(computerId)));
  const mapById = (list, id, fn) => list.map((x) => (x.id === id ? fn(x) : x));
  const canWrite = (computerId) => { const c = listOf('computers').find((x) => x.id === computerId); return Boolean(c) && !OFFLINE_STATUSES.has(c.status); };
  const toast = (text) => Fam.ui.toast({ text });

  // ---- actions (each changes the store; the open sheet redraws) --------------------------------------------------------
  const actions = {
    setMcpEnabled(computerId, id, enabled) {
      mutate(computerId, (c) => Object.assign({}, c, { mcp: mapById(c.mcp, id, (m) => Object.assign({}, m, { enabled, status: enabled ? (m.error && m.attempts < (m.recoverAfter || 0) ? 'failed' : 'connected') : 'disabled' })) }));
    },
    // A failed server shows "Connecting" for RECONNECT_MS, then connects once it has recovered, else fails again.
    reconnectMcp(computerId, id) {
      mutate(computerId, (c) => Object.assign({}, c, { mcp: mapById(c.mcp, id, (m) => Object.assign({}, m, { status: 'connecting' })) }));
      Fam.clock.after(RECONNECT_MS, () => {
        mutate(computerId, (c) => Object.assign({}, c, { mcp: mapById(c.mcp, id, (m) => {
          const ok = m.attempts >= (m.recoverAfter || 0);
          return Object.assign({}, m, { attempts: m.attempts + 1, status: ok ? 'connected' : 'failed', error: ok ? null : m.error });
        }) }));
      });
    },
    setPluginEnabled(computerId, id, enabled) { mutate(computerId, (c) => Object.assign({}, c, { plugins: mapById(c.plugins, id, (p) => Object.assign({}, p, { enabled })) })); },
    setAutoCompactWindow(computerId, tokens) { mutate(computerId, (c) => Object.assign({}, c, { autoCompactWindow: tokens })); },
    setSandbox(computerId, enabled) { mutate(computerId, (c) => Object.assign({}, c, { sandbox: Object.assign({}, c.sandbox, { enabled }) })); },
    refreshUsage(computerId) { mutate(computerId, (c) => Object.assign({}, c, { usage: Object.assign({}, c.usage, { refreshedAt: Fam.clock.now() }) })); },
    setOutputStyle(sessionId, styleId) {
      Fam.store.set(STYLE_PATH + '.' + styleKeyOf(sessionId), styleId);
      const composer = chat.composer;
      const style = OUTPUT_STYLES.find((s) => s.id === styleId);
      if (composer && composer.postSystemRow && style) composer.postSystemRow(sessionId, 'Output style set to ' + style.label);
    },
  };

  // claude's /output-style writes .claude/settings.local.json: one style per project, shared by its sessions.
  const styleKeyOf = (sessionId) => { const project = contextOf(sessionId).project; return project ? project.id : sessionId; };
  const outputStyleOf = (sessionId) => Fam.store.get(STYLE_PATH + '.' + styleKeyOf(sessionId)) || DEFAULT_STYLE;
  const styleById = (id) => OUTPUT_STYLES.find((s) => s.id === id) || OUTPUT_STYLES[0];

  // ---- files: instructions, memory, settings --------------------------------------------------------------------------
  const files = () => Fam.lib.files;
  const homeOf = (computer) => (computer && computer.home) || '/home/dev';
  const displayPath = (computerId, path) => files().displayPath(computerId, path);

  // Existing instruction files of the session: user, project and local CLAUDE.md. -> [{id, scope, name, path, shown, size, mtime}]
  function instructionFiles(sessionId) {
    const ctx = contextOf(sessionId);
    const candidates = [{ scope: 'user', path: homeOf(ctx.computer) + '/.claude/CLAUDE.md' }];
    if (ctx.project) candidates.push({ scope: 'project', path: ctx.project.path + '/CLAUDE.md' }, { scope: 'local', path: ctx.project.path + '/CLAUDE.local.md' });
    return candidates.map((c) => ({ c, entry: files().stat(ctx.computerId, c.path) })).filter((x) => x.entry && x.entry.kind === 'file')
      .map((x) => ({ id: x.c.scope, scope: x.c.scope, name: x.entry.name, path: x.c.path, shown: displayPath(ctx.computerId, x.c.path), size: x.entry.size, mtime: x.entry.mtime }));
  }

  // Memory files of the session's project, newest first (index file first).
  function memoryFiles(sessionId) {
    const ctx = contextOf(sessionId);
    if (!ctx.project) return [];
    const dir = homeOf(ctx.computer) + '/.claude/projects/' + Fam.path.basename(ctx.project.path) + '/memory';
    const res = files().listDir(ctx.computerId, dir);
    if (!res.ok) return [];
    return res.entries.filter((e) => e.kind === 'file').map((e) => ({ id: e.path, name: e.name, path: e.path, shown: displayPath(ctx.computerId, e.path), size: e.size, mtime: e.mtime }))
      .sort((a, b) => (a.name === 'MEMORY.md' ? -1 : b.name === 'MEMORY.md' ? 1 : b.mtime - a.mtime));
  }

  // Opens an absolute path in the file preview (SC-31) of the session's files; false when the computer has no such file.
  function openFile(sessionId, path) {
    const ctx = contextOf(sessionId);
    const entry = files().stat(ctx.computerId, path);
    if (!entry || entry.kind !== 'file') { toast('That file is not on this computer'); return false; }
    Fam.ui.closeAll();
    files().openFile(sessionId, entry);
    return true;
  }

  // The settings file the rules come from: the project's, else the user's. -> absolute path | null
  function settingsPathOf(sessionId) {
    const ctx = contextOf(sessionId);
    const options = (ctx.project ? [ctx.project.path + '/.claude/settings.json'] : []).concat(homeOf(ctx.computer) + '/.claude/settings.json');
    return options.find((p) => { const e = files().stat(ctx.computerId, p); return e && e.kind === 'file'; }) || null;
  }

  // Opens the settings file in the editor (the preview when the file cannot be edited).
  function openSettingsFile(sessionId) {
    const path = settingsPathOf(sessionId);
    if (!path) { toast('No settings file on this computer'); return false; }
    const ops = files().fileOps;
    const record = ops.recordOf(sessionId, path);
    const caps = record ? ops.capsOf(record, { family: record.family }) : null;
    if (!caps || !caps.editable) return openFile(sessionId, path);
    Fam.ui.closeAll();
    Fam.router.setSupport(caps.target, ops.paramsOf(sessionId, record));
    return true;
  }

  // The claude CLI version recorded for the session's computer in the seed (2.4.1, 2.6.0, 2.4.0); the fallback when it has none.
  function cliVersion(sessionId) {
    const computer = contextOf(sessionId).computer;
    return (computer && computer.claudeVersion) || CLAUDE_CLI_VERSION;
  }

  // ---- summaries for the Command menu rows ---------------------------------------------------------------------------
  function summary(sessionId) {
    const ctx = contextOf(sessionId);
    const cfg = read(ctx.computerId);
    const connected = cfg.mcp.filter((m) => m.status === 'connected').length;
    return {
      mcp: connected + ' of ' + cfg.mcp.length + ' connected',
      plugins: cfg.plugins.filter((p) => p.enabled).length + ' enabled',
      hooks: String(cfg.hooks.length),
      outputStyle: styleById(outputStyleOf(sessionId)).label,
      sandbox: cfg.sandbox.enabled ? 'On' : 'Off',
      usage: Fam.format.tokens(cfg.usage.tokensToday) + ' tokens today',
      status: 'claude ' + cliVersion(sessionId),
    };
  }

  // ---- shared sheet scaffold and row builders ------------------------------------------------------------------------
  const icon = (name) => Fam.icon(name, { size: 16 });

  function statusDot(tone, label) {
    return h('span', { class: ['chat14-dot', 'is-' + tone], role: 'img', 'aria-label': label, title: label });
  }

  function switchButton(o) {
    return h('button', {
      type: 'button', role: 'switch', class: 'chat14-switch', 'aria-checked': String(Boolean(o.checked)), 'aria-label': o.label, title: o.label, disabled: Boolean(o.disabled), dataset: { key: o.key },
      on: { click: () => o.onChange(!o.checked) },
    }, h('span', { class: 'chat14-switch__thumb', 'aria-hidden': 'true' }));
  }

  // A 40 dp row (32 dp with a pointer): icon, title, optional muted hint, optional trailing node. With onPress the main part is a button.
  function listRow(o) {
    const text = h('span', { class: 'chat14-row__text' }, h('span', { class: 'chat14-row__title' }, o.title), o.hint ? h('span', { class: 'chat14-row__hint' }, o.hint) : null);
    const main = o.onPress
      ? h('button', { type: 'button', class: 'chat14-row__main', 'aria-expanded': o.expanded === undefined ? null : String(o.expanded), dataset: { key: o.key }, on: { click: o.onPress } }, icon(o.icon), text)
      : h('div', { class: 'chat14-row__main' }, icon(o.icon), text);
    return h('div', { class: ['chat14-row', o.className] }, main, o.trailing ? h('span', { class: 'chat14-row__trail' }, o.trailing) : null);
  }

  function sectionOf(iconName, title, rows, count) {
    return h('section', { class: 'chat14-section' },
      h('h3', { class: 'chat14-head' }, icon(iconName), h('span', null, title), count === undefined ? null : h('span', { class: 'chat14-head__count' }, String(count))),
      h('div', { class: 'chat14-list' }, rows));
  }

  const noteLine = (iconName, text) => h('p', { class: 'chat14-note', title: text }, icon(iconName), h('span', null, text));
  const emptyLine = (iconName, text) => h('p', { class: 'chat14-empty' }, icon(iconName), h('span', null, text));
  const chipOf = (text, tone) => h('span', { class: ['chat14-chip', tone ? 'is-' + tone : ''] }, text);

  // Keeps focus (by data-key) and scroll position across a redraw. `body` is the picker's list: its only scroller.
  function redraw(body, build) {
    const active = document.activeElement;
    const key = active && body.contains(active) ? active.dataset.key : null;
    const top = body.scrollTop;
    Fam.clear(body);
    body.append(build());
    body.scrollTop = top;
    if (key) { const target = body.querySelector('[data-key="' + key + '"]'); if (target) target.focus({ preventScroll: true }); }
  }

  // Opened over the Command menu (from: 'SC-22'): the title row gets a back button; closing with {back: true} lets the menu show itself
  // again. A sheet that a typed slash command opened has no menu under it.
  const openedFromMenu = (ctx) => ctx.params.from === 'SC-22';
  const backButton = (ctx) => (openedFromMenu(ctx) ? Fam.ui.iconButton({ icon: 'chevron-left', label: 'Back to commands', size: 16, onClick: () => ctx.close({ back: true }) }) : null);

  // On touch the first control must not take the initial focus (its ring would show on open); the sheet itself does.
  function skipInitialFocusOnTouch(root) {
    if (Fam.device.pointerFine() || Fam.shell.keyboardActive()) return;
    root.querySelectorAll('button, input, select, a[href]').forEach((n) => { n.setAttribute('data-no-autofocus', ''); });
  }

  // A toolbar action: an icon-only ghost button below 840 dp (the accessible name stays), icon and words from 840 dp (§33).
  // The sheet redraws when the window crosses 840 dp (registerSheet).
  function actionButton(o) {
    const wide = Fam.layout.isAtLeast(WORDS_FROM);
    const b = wide ? Fam.ui.button({ label: o.label, icon: o.icon, variant: 'tonal', disabled: o.disabled, onClick: o.onClick })
      : Fam.ui.iconButton({ icon: o.icon, label: o.label, disabled: o.disabled, onClick: o.onClick });
    if (wide) b.setAttribute('aria-label', o.ariaLabel || o.label); else if (o.ariaLabel) { b.setAttribute('aria-label', o.ariaLabel); b.title = o.ariaLabel; }
    if (o.key) b.dataset.key = o.key;
    return b;
  }

  // The 36 dp title row of a picker modal: back (when over the menu), icon, title, optional icon actions [{icon, label, onClick}].
  function titleRow(ctx, iconName, title, actions) {
    return h('div', { class: 'fam-picker__title chat14-title' }, backButton(ctx), icon(iconName), h('span', { class: 'chat14-title__text' }, title),
      (actions || []).map((a) => Fam.ui.iconButton({ icon: a.icon, label: a.label, size: 16, onClick: a.onClick })));
  }

  /*
   * registerSheet(id, {title (text, or title(params) with `name` as the catalogue's), icon, paths?(info), actions?(env), build(env) -> Node}): registers a Customize / Account / Support screen as the
   * Addendum V picker modal (centred popup at every window size, the same as SC-22), title row with its icon and a back button over the menu.
   * env = {ctx, sessionId, ...contextOf(), cfg, write, expanded, redraw} where write = the computer accepts changes, expanded = a Set the
   * sheet keeps for open rows, redraw() = redraw now (after a change that is not in the store). The sheet redraws when the
   * computer's configuration (and any of `paths`) changes. A computer that cannot be reached shows one quiet line and read-only controls.
   */
  function registerSheet(id, def) {
    Fam.registerScreen(id, {
      title: def.name || def.title, module: 'chat', kind: 'sheet', headless: true, picker: true, size: 'pmd',
      presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
      render(ctx, el) {
        el.removeAttribute('aria-labelledby');
        const title = typeof def.title === 'function' ? def.title(ctx.params) : def.title;
        el.setAttribute('aria-label', title);
        const sessionId = ctx.params.sessionId;
        const info = contextOf(sessionId);
        const expanded = new Set();
        const list = h('div', { class: 'fam-picker__list' });
        const envOf = () => Object.assign({ ctx, sessionId, cfg: read(info.computerId), write: canWrite(info.computerId), expanded, redraw: () => draw() }, contextOf(sessionId));
        const draw = () => {
          const env = envOf();
          redraw(list, () => h('div', { class: 'chat14' },
            env.online ? null : Fam.ui.banner({ tone: 'warning', title: 'Unreachable', text: 'last known settings, read-only' }),
            def.build(env)));
        };
        ctx.subscribe(pathOf(info.computerId), draw);
        let wide = Fam.layout.isAtLeast(WORDS_FROM);
        ctx.onLayout(() => { const now = Fam.layout.isAtLeast(WORDS_FROM); if (now !== wide) { wide = now; draw(); } });
        (def.paths ? def.paths(info) : []).forEach((p) => ctx.subscribe(p, draw));
        ctx.body.append(h('div', { class: 'fam-picker' }, titleRow(ctx, def.icon, title, def.actions ? def.actions(envOf()) : []), list));
        draw();
        skipInitialFocusOnTouch(ctx.body);
      },
    });
  }

  chat.agentConfig = Object.freeze({
    CLAUDE_CLI_VERSION, FAMILIAR_VERSION, cliVersion, OUTPUT_STYLES, SCOPES, SCOPE_ICON, KIB,
    contextOf, read, canWrite, summary, actions, outputStyleOf, styleById, instructionFiles, memoryFiles, openFile, openSettingsFile, settingsPathOf,
    registerSheet, backButton, skipInitialFocusOnTouch, STYLE_PATH,
    view: Object.freeze({ actionButton, statusDot, switchButton, listRow, sectionOf, noteLine, emptyLine, chipOf, icon }),
  });
}(window.Fam = window.Fam || {}));
