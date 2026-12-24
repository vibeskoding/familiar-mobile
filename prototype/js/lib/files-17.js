/*
 * files-17: what a bare slash command does on the phone (parity batch C, US-226, DEC-192). Exposes Fam.lib.chat.commands. The slot is in the
 * files module because every chat slot is taken (LIB-CLAIMS.md).
 * The table is familiar-vscode's own (src/core/command-routes.js, MIT, ours): a command whose CLI screen only the terminal can show opens the
 * phone's own control or a read-only view; one that has a meaning in the terminal only says why first. A command that is not in the table, or
 * one given an argument, is sent as it is and the CLI answers: none is refused.
 *
 *   commands.list() -> [{name, source, text, opensModel?, interactive?}]   the session's commands (in the app: read from the computer)
 *   commands.kindOf(name) -> 'here' | 'terminal' | ''        what the "/" list says at the right of a row
 *   commands.bare(text) -> name | ''                         "/config" and nothing else, when the table knows it
 *   commands.why(name) -> string                             why a command stays in the terminal
 *   commands.target(name, sessionId) -> {screen, params} | {support, params} | {push, params} | null       where it opens
 *   commands.open(name, sessionId, openScreen)               opens it; openScreen(screen, params) opens a sheet and gives its result
 * Complexity: every function is O(1) in the table.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const MENU = 'SC-22';
  const VIEW = 'SC-107';

  const LIST = Object.freeze([
    { name: '/compact', source: 'builtin', text: 'Summarise earlier messages to free up space' },
    { name: '/model', source: 'builtin', text: 'Choose the model for this session', opensModel: true },
    { name: '/cost', source: 'builtin', text: 'Show usage for this session' },
    { name: '/review', source: 'builtin', text: 'Review the changes in the working folder' },
    { name: '/rewind', source: 'builtin', text: 'Go back to an earlier message' },
    { name: '/autocompact', source: 'builtin', text: 'Set how full the context may get' },
    { name: '/permissions', source: 'builtin', text: 'Show the permission rules' },
    { name: '/mcp', source: 'builtin', text: 'Show the MCP servers' },
    { name: '/hooks', source: 'builtin', text: 'Show the hooks' },
    { name: '/config', source: 'builtin', text: 'Show the settings files' },
    { name: '/memory', source: 'builtin', text: 'Show the memory files' },
    { name: '/context', source: 'builtin', text: 'Show how full the context is' },
    { name: '/theme', source: 'builtin', text: 'Choose the colours of the terminal' },
    { name: '/cd', source: 'builtin', text: 'Change the working folder', interactive: true },
    { name: '/lint-fix', source: 'project', text: 'Run the linter and fix what it can' },
    { name: '/release-notes', source: 'skill', text: 'Draft release notes from recent commits' },
  ]);

  // Command (and alias) to the phone's own view.
  const HERE = Object.freeze({
    rewind: 'rewind', checkpoint: 'rewind', undo: 'rewind',
    model: 'model', effort: 'model', autocompact: 'view', fast: 'fast', focus: 'focus',
    resume: 'history', continue: 'history',
    agents: 'agents', tasks: 'tasks', bashes: 'tasks',
    context: 'context', diff: 'changes', export: 'export', 'add-dir': 'addDir',
    usage: 'usage', cost: 'usage', stats: 'usage', status: 'status', help: 'help',
    permissions: 'permissions', 'allowed-tools': 'permissions', memory: 'memory', mcp: 'mcp', hooks: 'hooks', config: 'view', settings: 'view',
    copy: 'view',
  });

  const WHY = Object.freeze({
    account: 'Signing in, plans and privacy choices happen in the CLI itself.',
    install: 'This installs or connects something outside this chat, so the CLI does it.',
    display: 'This changes how the terminal looks or takes input, so it only has a meaning there.',
    screen: 'The CLI has its own screen for this and the app has no view of it.',
  });
  const TERMINAL_GROUPS = Object.freeze({
    account: ['login', 'logout', 'upgrade', 'passes', 'usage-credits', 'privacy-settings', 'rate-limit-options'],
    install: ['ide', 'install-github-app', 'install-slack-app', 'terminal-setup', 'chrome', 'desktop', 'app', 'mobile', 'ios', 'android', 'web-setup', 'setup-bedrock', 'setup-vertex'],
    display: ['theme', 'color', 'tui', 'scroll-speed', 'vim', 'voice', 'keybindings'],
    screen: ['plugin', 'plugins', 'skills', 'sandbox', 'goal', 'workflows', 'artifacts', 'access', 'changelog', 'release-notes', 'powerup', 'remote-env', 'teleport', 'tp', 'import', 'feedback', 'bug', 'radio', 'tags', 'project', 'buddy'],
  });
  const TERMINAL = new Map(Object.entries(TERMINAL_GROUPS).flatMap(([why, names]) => names.map((name) => [name, why])));
  const VIEWS = new Map(Object.entries(HERE));
  // A command of the project or a skill wins over a built-in one of the same name: it is sent.
  const OWN = new Set(LIST.filter((c) => c.source !== 'builtin').map((c) => c.name.slice(1)));

  // A session that has not started has none of these yet; the view says so.
  const NEEDS_SESSION = new Set(['agents', 'tasks', 'changes', 'export', 'addDir']);
  const BARE = /^\/([a-z][a-z0-9-]*)$/;

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const nameOf = (command) => String(command).replace(/^\//, '');

  function kindOf(command) {
    const name = nameOf(command);
    if (OWN.has(name)) return '';
    if (VIEWS.has(name)) return 'here';
    return TERMINAL.has(name) ? 'terminal' : '';
  }

  function bare(text) {
    const match = BARE.exec(String(text).trim());
    return match && kindOf(match[1]) ? match[1] : '';
  }

  const why = (command) => WHY[TERMINAL.get(nameOf(command))] || '';

  const TARGETS = Object.freeze({
    rewind: () => ({ screen: MENU, params: { view: 'rewind' } }),
    help: () => ({ screen: MENU, params: { query: '/' } }),
    fast: () => ({ screen: MENU, params: { query: 'Fast mode' } }),
    focus: () => ({ screen: MENU, params: { query: 'Focus view' } }),
    model: () => ({ screen: 'SC-23', params: {} }),
    history: () => ({ screen: 'SC-104', params: {} }),
    agents: () => ({ screen: 'SC-85', params: {} }),
    tasks: () => ({ screen: 'SC-85', params: { section: 'tasks' } }),
    context: () => ({ screen: 'SC-88', params: {} }),
    changes: () => ({ support: 'SC-62', params: {} }),
    export: () => ({ screen: 'SC-87', params: {} }),
    addDir: (session) => ({ push: 'SC-12', params: { mode: 'add', computerId: session.computerId, path: session.cwd } }),
    usage: () => ({ screen: 'SC-96', params: {} }),
    status: () => ({ screen: 'SC-97', params: {} }),
    permissions: () => ({ screen: 'SC-94', params: {} }),
    memory: () => ({ screen: 'SC-92', params: { group: 'memory' } }),
    mcp: () => ({ screen: 'SC-89', params: {} }),
    hooks: () => ({ screen: 'SC-91', params: {} }),
  });

  function target(command, sessionId) {
    const name = nameOf(command);
    const session = sessionOf(sessionId);
    if (!session || !kindOf(name)) return null;
    const view = VIEWS.get(name);
    const notYet = NEEDS_SESSION.has(view) && Boolean(session.starting || session.startFailed);
    if (!view || view === 'view' || notYet) return { screen: VIEW, params: { sessionId, command: name, notYet } };
    const found = TARGETS[view](session);
    return Object.assign({}, found, { params: Object.assign({ sessionId }, found.params) });
  }

  async function open(command, sessionId, openScreen) {
    const found = target(command, sessionId);
    if (!found) return undefined;
    if (found.support) { Fam.router.setSupport(found.support, found.params); return undefined; }
    if (found.push) { Fam.router.push(found.push, found.params); return undefined; }
    return openScreen(found.screen, found.params);
  }

  Fam.lib.chat.commands = Object.freeze({ list: () => LIST, kindOf, bare, why, target, open });
}(window.Fam = window.Fam || {}));
