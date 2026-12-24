/*
 * SC-22 Command menu (owner b20-cmdmenu). Addendum T1 and V: a compact popup modal (Fam.ui.pickerBody) opened by the composer's "/"
 * button, by typing "/" at the start of the box and by Ctrl/Cmd+K. Sections: Context, Session, Model, Customize, Settings, Account,
 * Support. The filter also searches the session's slash commands, shown as a "Commands" section while filtering.
 *
 * Params: sessionId, anchor, view ('rewind': the message list first), query (a filter typed already): a slash command opens it so (files-17).
 *
 * Contract with the composer (chat-02 openPicker): ctx.close({command, opensTerminal, opensModel}) for a slash command (the composer
 * puts it in the box); ctx.close({shell: true}) for "Shell command" (the composer enters Shell state); every other row does its work here and closes with {handled: true} (or keeps the menu open: switches, slider).
 * A row that opens another screen (params.from = 'SC-22') hides this menu while that screen is open, then closes with {handled: true};
 * a screen that closes with {back: true} (its back button) shows this menu again instead.
 * Complexity: building the items is O(rows); each keystroke filters in O(rows) (core pickerBody) and re-adds the commands in O(commands).
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const SOURCES = { builtin: 'Built-in', project: 'Project', skill: 'Skill' };
  const COMMAND_ICON = 'symbol-namespace';
  const TERMINAL_ICON = 'terminal';
  const AGENT_ICON = 'hubot';
  // Model and effort glyphs shared with SC-23 (vx-chat #3).
  const MODEL_ICON = 'memory';
  const EFFORT_ICON = 'speed';
  const TERMINAL_LABEL = 'Terminal';
  const FILTER_PLACEHOLDER = 'Search commands\u2026';
  const FALLBACK_FAMILIAR_VERSION = '0.1.0';
  const FALLBACK_CLI_VERSION = '2.5.3';
  const REWIND_PAGE = 50;
  const REWIND_LINE_CHARS = 80;
  const KIND_WORD = { here: 'Opens here', terminal: TERMINAL_LABEL };

  const lib = () => Fam.lib.chat;
  const agentConfig = () => lib().agentConfig || {};
  const percentOf = (c) => (c && c.limit ? Math.round((c.used / c.limit) * 100) : null);

  function contextHint(sessionId) {
    const context = lib().context;
    const pct = percentOf(context && context.get ? context.get(sessionId) : null);
    return pct === null ? 'Summarise earlier messages' : pct + ' % of context used';
  }

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id) || null;
  const prefsPath = (id) => 'ui.agentPrefs.' + id;
  const prefsOf = (id) => Fam.store.get(prefsPath(id)) || {};
  const isBusy = (id) => Boolean(lib().turns && lib().turns.isBusy && lib().turns.isBusy(id));

  // A command with a view here opens it; one that belongs to the terminal says why first (SC-107); the others go into the box (files-17).
  function commandItems(env) {
    const commands = lib().commands;
    return [{ section: 'Commands', icon: COMMAND_ICON }].concat(commands.list().map((c) => {
      const kind = c.opensModel ? '' : commands.kindOf(c.name);
      return {
        label: c.name,
        icon: c.interactive || kind === 'terminal' ? TERMINAL_ICON : (c.opensModel ? MODEL_ICON : COMMAND_ICON),
        hint: c.text,
        value: c.interactive ? TERMINAL_LABEL : KIND_WORD[kind] || SOURCES[c.source],
        onClick: () => (kind ? env.openCommand(c.name) : env.ctx.close({ command: c.name, opensTerminal: Boolean(c.interactive), opensModel: Boolean(c.opensModel) })),
      };
    }));
  }

  // "/btw <question>" typed in the filter: one row on top that asks a side question (SC-99) instead of filtering (owner feedback 2026-12-22).
  const SIDE_QUERY = /^\/?btw(?:\s+([\s\S]*))?$/i;
  const SIDE_QUESTION_ICON = 'comment';
  const SIDE_QUESTION_CHARS = 60;

  function sideQuestionRow(env, query) {
    const m = SIDE_QUERY.exec(query.trim());
    if (!m) return [];
    const question = (m[1] || '').trim();
    return [{
      label: question ? 'Ask: ' + Fam.text.truncate(Fam.text.safe(question), SIDE_QUESTION_CHARS) : 'Side question', icon: SIDE_QUESTION_ICON,
      hint: question ? 'Not added to the conversation' : '/btw', keywords: query, onClick: () => env.openOver('SC-99', { question }),
    }];
  }

  /** The Commands section for a query: nothing without a query; the matches only (core filtering runs on the result). */
  const withCommands = (env, base, query) => (query.trim() ? sideQuestionRow(env, query).concat(base, commandItems(env)) : base);

  // Every message of the conversation, newest first, a page at a time; a search looks through all of them. O(entries).
  function rewindItems(env, state, more) {
    const entries = (Fam.store.get('transcripts.' + env.sessionId) || []).filter((e) => e.type === 'user' && !e.rewound && !Fam.lib.system.shellMode.isRecord(e)).reverse();
    const shown = state.query ? entries : entries.slice(0, state.limit);
    const rest = entries.length - shown.length;
    const rows = shown.map((e) => ({
      label: Fam.text.truncate(lib().bookmarks.firstLine(e.text) || 'Message', REWIND_LINE_CHARS),
      icon: 'history',
      value: Fam.format.time(e.ts),
      onClick: () => env.rewind(e),
    }));
    const empty = rows.length ? [] : [{ label: 'No message to go back to yet', icon: 'info', disabled: true }];
    return [{ label: 'Back to commands', icon: 'arrow-left', onClick: () => env.showMenu() }, { section: 'Go back to a message', icon: 'history' }].concat(rows, empty,
      rest > 0 ? [{ label: 'Show ' + Math.min(rest, REWIND_PAGE) + ' more', icon: 'chevron-down', value: rest + ' older', onClick: more }] : []);
  }

  // ---- the env: every action a row can do, kept apart from the item table ---------------------------------------------------

  function createEnv(ctx) {
    const sessionId = ctx.params.sessionId;
    const anchor = ctx.params.anchor;
    const composer = () => lib().composer;
    const toast = (text) => Fam.ui.toast({ text });
    const env = { ctx, sessionId, toast };

    env.done = () => ctx.close({ handled: true });

    // Opens another screen over this menu (this menu hides meanwhile), then closes; resolves to the screen's result.
    env.openOver = async function openOver(screenId, params) {
      if (!Fam.screens.has(screenId)) { toast('This view is not available yet'); return undefined; }
      const rec = ctx.entry.overlay;
      rec.sheet.style.display = 'none';
      rec.scrim.hidden = true;
      const result = await Fam.ui.open(screenId, Object.assign({ sessionId, anchor, from: 'SC-22' }, params)).closed;
      if (result && result.back) { rec.sheet.style.display = ''; rec.scrim.hidden = false; env.refocus(); return undefined; }
      env.done();
      return result;
    };

    env.attach = async () => {
      const result = await env.openOver('SC-72', {});
      if (result && result.path) Fam.store.append('ui.context.' + sessionId, { id: Fam.id('cmd-ctx'), path: result.path });
    };
    env.mention = async () => {
      const result = await env.openOver('SC-21', {});
      if (result && result.path) Fam.bus.emit('chat:composer:insert', { sessionId, text: '@' + result.path + ' ' });
    };
    env.go = (fn) => { env.done(); fn(); };
    env.terminal = () => env.go(() => Fam.router.setSupport('SC-16', { sessionId }));
    env.settings = () => env.go(() => Fam.router.go(Fam.routes.link('SC-39', {})));
    env.docs = () => { env.done(); toast('Opens familiar docs in the browser'); };

    // The question (what goes, what is restored) and the refusals are the dialog's, the same as under a message.
    env.rewind = (entry) => {
      env.done();
      lib().messageMenu.rewind({ sessionId, entry, prefill: (text) => Fam.bus.emit('chat:composer:insert', { sessionId, text }) });
    };

    env.openCommand = (name) => {
      const { screen, params } = lib().commands.target(name, sessionId) || {};
      if (screen === 'SC-22') env.showParams(params);
      else if (screen) env.openOver(screen, params);
      else env.go(() => lib().commands.open(name, sessionId));
    };

    env.compact = () => {
      const turns = lib().turns;
      env.done();
      const result = turns.requestCompact(sessionId);
      if (!result.ok || result.queued) toast(result.ok ? turns.compactLaterText(sessionId) : result.reason);
    };

    env.clear = async () => {
      const rec = ctx.entry.overlay;
      rec.sheet.style.display = 'none';
      rec.scrim.hidden = true;
      const ok = await Fam.ui.confirm({
        title: 'Clear and start fresh?', text: 'The agent forgets this conversation. The transcript stays here in the history.',
        confirmLabel: 'Clear', tone: 'danger',
      });
      env.done();
      if (ok) lib().turns.send(sessionId, '/clear', { offline: false });
    };

    env.setPref = (key, value) => Fam.store.patch(prefsPath(sessionId), { [key]: value });
    env.setFocusView = (value) => Fam.store.set('ui.focusView', value);

    env.setEffort = (name) => {
      if (composer().setEffort(sessionId, name)) ctx.announce('Effort ' + composer().effortText(sessionId), 'polite');
    };
    return env;
  }

  // ---- the item table -----------------------------------------------------------------------------------------------------------

  function effortRow(env) {
    const efforts = Fam.store.get('efforts') || [];
    if (!efforts.length) return [];
    const current = () => lib().composer.effortOf(env.sessionId);
    const label = () => 'Effort \u00B7 ' + lib().composer.effortText(env.sessionId);
    // The row says that a chosen level is being applied or waits, until the CLI took it.
    const refresh = () => {
      const input = env.ctx.body.querySelector('.fam-menu__slider');
      if (!input) return;
      input.setAttribute('aria-valuetext', lib().composer.effortText(env.sessionId));
      input.closest('li').querySelector('.fam-menu__rowlabel').textContent = label();
    };
    if (!env.followsEffort) { env.followsEffort = true; env.ctx.subscribe('ui.composer.' + env.sessionId, refresh); }
    return [{
      type: 'slider', icon: EFFORT_ICON, label: label(), min: 0, max: efforts.length - 1, step: 1,
      value: Math.max(0, efforts.indexOf(current())),
      onChange: (index) => env.setEffort(efforts[index]),
    }];
  }

  function switchRow(env, spec) {
    return { type: 'switch', icon: spec.icon, label: spec.label, hint: spec.hint, checked: spec.get(), onChange: spec.set };
  }

  function agentsHint(sessionId) {
    const activity = lib().activity;
    const running = activity && activity.counts ? activity.counts(sessionId).running : ((sessionOf(sessionId) || {}).agentsRunning || 0);
    return running ? running + ' running' : 'None running';
  }

  /** The session's workflow runs (chat-16 `workflows.list`); empty while that lib is absent. */
  function workflowRuns(sessionId) {
    const workflows = lib().workflows;
    return workflows && workflows.list ? workflows.list(sessionId) || [] : [];
  }

  function workflowsHint(runs) {
    const running = runs.filter((run) => run.status === 'running').length;
    return running ? running + ' running' : 'None';
  }

  /** One run opens its own screen (SC-98); none or several open the Agents panel at its Workflows section (SC-85). */
  function openWorkflowRuns(env) {
    const runs = workflowRuns(env.sessionId);
    if (runs.length === 1) env.openOver('SC-98', { runId: runs[0].id });
    else env.openOver('SC-85', { section: 'workflows' });
  }

  // Owner requirement 2026-12-22 (via familiar-vscode): "Shell command" enters the composer's Shell state; disabled where Send is refused.
  function shellRow(env) {
    const shell = Fam.lib.system.shellMode;
    const avail = shell.availability(env.sessionId);
    const blocked = !avail.ok && avail.kind !== 'card';
    return {
      label: 'Shell command', icon: TERMINAL_ICON, keywords: 'shell bash run command bang exclamation', disabled: blocked,
      hint: blocked ? avail.reason : '! runs a command on ' + shell.computerName(env.sessionId), onClick: () => env.ctx.close({ shell: true }),
    };
  }

  // Owner request 2026-12-22 (via familiar-vscode, DEC-153): the digest is always reachable here, also while the composer chip is hidden (the sheet then shows its empty state).
  function decisionsRow(env) {
    const info = Fam.lib.system.digest.chip(env.sessionId);
    return { label: 'Decisions', icon: 'checklist', keywords: 'digest questions decided waiting', hint: info.waiting ? info.waiting + ' waiting' : (info.decided ? info.decided + ' decided' : 'None'), next: true, onClick: () => env.openOver('SC-102', {}) };
  }

  function sessionItems(env) {
    const busy = isBusy(env.sessionId);
    const compactHint = busy ? lib().turns.compactLaterText(env.sessionId) : contextHint(env.sessionId);
    return [
      { section: 'Session', icon: 'comment-discussion' },
      { label: 'Rewind', icon: 'history', hint: 'Code and conversation', next: true, onClick: () => env.showRewind() },
      { label: 'Bookmarks', icon: 'bookmark', hint: 'Saved responses', next: true, onClick: () => env.openOver('SC-86', {}) },
      { label: 'Export session', icon: 'export', hint: 'Copy or save as text', next: true, onClick: () => env.openOver('SC-87', {}) },
      { label: 'Side question', icon: SIDE_QUESTION_ICON, hint: '/btw, not added to the conversation', keywords: 'btw ask quick', next: true, onClick: () => env.openOver('SC-99', {}) },
      decisionsRow(env),
      shellRow(env),
      { label: 'Agents', icon: AGENT_ICON, hint: agentsHint(env.sessionId), keywords: 'subagents background tasks', next: true, onClick: () => env.openOver('SC-85', {}) },
      { label: 'Workflow runs', icon: 'merge', hint: workflowsHint(workflowRuns(env.sessionId)), keywords: 'workflow multi-agent', next: true, onClick: () => openWorkflowRuns(env) },
      { label: 'Compact conversation', icon: 'fold', hint: compactHint, onClick: env.compact },
      { label: 'Clear and start fresh', icon: 'clear-all', hint: 'Starts a new context', disabled: busy, onClick: env.clear },
    ];
  }

  function modelItems(env) {
    const pref = (key) => () => Boolean(prefsOf(env.sessionId)[key]);
    return [
      { section: 'Model', icon: MODEL_ICON },
      { label: 'Model', icon: MODEL_ICON, value: lib().composer.modelOf(env.sessionId), onClick: () => env.openOver('SC-23', {}) },
    ].concat(effortRow(env), [
      switchRow(env, { icon: 'flame', label: 'Fast mode', hint: 'Faster replies, higher usage', get: pref('fast'), set: (v) => env.setPref('fast', v) }),
      switchRow(env, { icon: 'arrow-swap', label: 'Fall back when flagged', hint: 'Retry on another model if a message is flagged', get: pref('fallback'), set: (v) => env.setPref('fallback', v) }),
    ]);
  }

  function customizeItems(env) {
    const open = (screen, extra) => () => env.openOver(screen, extra || {});
    const summary = agentConfig().summary ? agentConfig().summary(env.sessionId) : {};
    const row = (label, icon, onClick, hint) => ({ label, icon, hint, next: true, onClick });
    return [
      { section: 'Customize', icon: 'tools' },
      row('MCP servers', 'server', open('SC-89'), summary.mcp),
      row('Plugins', 'plug', open('SC-90'), summary.plugins),
      row('Slash commands', COMMAND_ICON, () => env.showCommands(), lib().commands.list().length + ' commands'),
      row('Hooks', 'link', open('SC-91'), /^\d+$/.test(summary.hooks || '') ? summary.hooks + ' configured' : summary.hooks),
      row('Instructions', 'book', open('SC-92', { group: 'instructions' }), 'CLAUDE.md files'),
      row('Memory', 'database', open('SC-92', { group: 'memory' })),
      row('Output style', 'color-mode', open('SC-93'), summary.outputStyle),
      row('Permission rules', 'shield', open('SC-94')),
      row('Sandbox', 'lock', open('SC-95'), summary.sandbox),
      { label: 'Open in Terminal', icon: TERMINAL_ICON, hint: 'Switch to the terminal view', onClick: env.terminal },
    ];
  }

  function accountNote(env) {
    const open = Fam.ui.button({ label: 'Open Terminal', variant: 'text', onClick: env.terminal });
    open.classList.add('sc22-note__action');
    return { type: 'custom', node: h('div', { class: 'sc22-note' }, Fam.icon('info', { size: 16 }), h('p', { class: 'sc22-note__text' }, 'Sign-in is managed by claude on the computer ', h('span', { class: 'sc22-note__tail' }, '\u00B7 ', open))) };
  }

  /** "Familiar x · claude y": y is the session's own computer's claude version (agentConfig.cliVersion); the constant is only a fallback. */
  function versionLine(sessionId) {
    const config = agentConfig();
    const cli = config.cliVersion ? config.cliVersion(sessionId) : (config.CLAUDE_CLI_VERSION || FALLBACK_CLI_VERSION);
    return 'Familiar ' + (config.FAMILIAR_VERSION || FALLBACK_FAMILIAR_VERSION) + ' \u00B7 claude ' + cli;
  }

  function buildItems(env) {
    const summary = agentConfig().summary ? agentConfig().summary(env.sessionId) : {};
    return [
      { section: 'Context', icon: 'layers' },
      { label: 'Attach file', icon: 'attach', hint: 'From this phone', next: true, onClick: env.attach },
      { label: 'Mention a file', icon: 'mention', hint: 'From this project', next: true, onClick: env.mention },
    ].concat(sessionItems(env), modelItems(env), customizeItems(env), [
      { section: 'Settings', icon: 'gear' },
      { label: 'App settings', icon: 'settings-gear', next: true, onClick: env.settings },
      switchRow(env, { icon: 'eye', label: 'Focus view', hint: 'Collapse tool calls', get: () => Fam.store.get('ui.focusView') === true, set: env.setFocusView }),
      { section: 'Account', icon: 'account' },
      { label: 'Usage', icon: 'graph', hint: summary.usage || 'Tokens used on this computer', next: true, onClick: () => env.openOver('SC-96', {}) },
      accountNote(env),
      { section: 'Support', icon: 'question' },
      { label: 'Status', icon: 'pulse', hint: 'Versions and model', next: true, onClick: () => env.openOver('SC-97', {}) },
      { label: 'Help docs', icon: 'question', hint: 'Opens in the browser', onClick: env.docs },
    ], Fam.lib.system.problemReport.enabled() ? [{ label: 'Report a problem', icon: 'bug', next: true, onClick: () => env.openOver('SC-81', {}) }] : []);
  }

  Fam.registerScreen('SC-22', {
    title: 'Commands',
    module: 'chat',
    kind: 'sheet',
    headless: true,
    picker: true,
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'pmd',
    render(ctx, el) {
      el.removeAttribute('aria-labelledby');
      el.setAttribute('aria-label', 'Command menu');
      const env = createEnv(ctx);
      let base = buildItems(env);
      const state = { view: 'menu', limit: REWIND_PAGE, query: '' };
      const footer = h('span', { class: 'sc22-version' }, versionLine(env.sessionId));
      const picker = Fam.ui.pickerBody({ items: base, filter: true, placeholder: FILTER_PLACEHOLDER, footer });
      ctx.body.append(picker.el);
      const field = picker.el.querySelector('.fam-picker__filter');

      function show() {
        state.query = field.value.trim();
        picker.setItems(state.view === 'rewind' ? rewindItems(env, state, showOlder) : withCommands(env, base, field.value));
      }
      function showOlder() {
        const first = state.limit;
        state.limit += REWIND_PAGE;
        show();
        const rows = picker.el.querySelectorAll('.fam-picker__list button');
        if (rows[first + 1]) rows[first + 1].focus(); // the first message that was added ("Back to commands" is row 0)
      }
      env.showMenu = () => { state.view = 'menu'; field.value = ''; base = buildItems(env); show(); };
      env.showRewind = () => { state.view = 'rewind'; state.limit = REWIND_PAGE; field.value = ''; show(); };
      env.showFiltered = (query) => { state.view = 'menu'; field.value = query; show(); field.focus(); };
      env.showCommands = () => env.showFiltered('/');
      env.showParams = (params) => (params.view === 'rewind' ? env.showRewind() : env.showFiltered(params.query));
      env.refocus = () => { if (Fam.device.pointerFine() || Fam.shell.keyboardActive()) field.focus({ preventScroll: true }); };
      ctx.listen(field, 'input', show);
      if (ctx.params.view || ctx.params.query) env.showParams(ctx.params);
      else show();
    },
  });
}(window.Fam = window.Fam || {}));
