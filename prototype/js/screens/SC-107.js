/*
 * SC-107 Command view (parity batch C, US-226, DEC-192). What a slash command shows on the phone when no other screen has it: /autocompact (the
 * window the CLI compacts at, and the sizes it takes), /config (the settings files, read only), /copy (where the copy buttons are), a command
 * that runs only in the terminal (why, then "Open Terminal"), and one asked before the session has started. Params: sessionId, command (without
 * the slash), notYet. Reads only, except a size the user taps: it runs `/autocompact <size>` in the session. A value that can hold a secret is
 * named and never shown (the computer leaves it out). Data: chat-14 (agentConfig), files-17 (commands).
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ac = Fam.lib.chat.agentConfig;
  const { view } = ac;
  const SAVE_MS = 600;
  const SAVE_PATH = 'ui.autoCompactSave.';
  // The sizes the CLI's own /autocompact takes, in tokens; null is its automatic choice.
  const WINDOWS = Object.freeze([['Auto', null], ['100k', 100000], ['200k', 200000], ['400k', 400000], ['600k', 600000], ['800k', 800000], ['1M', 1000000]]);
  const STATUS = Object.freeze({ saving: 'Saving...', saved: 'Saved', failed: 'Could not save.' });
  const COPY = Object.freeze({
    notYet: 'This chat has not started yet. Use it again once it has.',
    copy: 'Use the copy button under a reply, or on a code block.',
    autocompact: 'A size you pick here runs /autocompact, which saves it in your user settings on the computer. A variable or a managed setting can override it.',
    config: 'Read only. Values that could hold a secret are not shown.',
    none: 'No settings files yet.',
    hidden: 'Set, not shown',
    unreadable: 'This file cannot be read',
    readOnly: 'This session is read-only here.',
  });
  const SCOPE_TITLE = Object.freeze({ user: 'User settings', project: 'Project settings', local: 'Local settings' });

  const note = (text) => h('p', { class: 'sc107-note' }, text);
  const status = (computerId) => Fam.store.get(SAVE_PATH + computerId) || '';
  const windowWord = (tokens) => (tokens ? Fam.lib.chat.context.format(tokens) : 'Auto');

  function terminalButton(env) {
    const button = Fam.ui.button({ label: 'Open Terminal', variant: 'tonal', onClick: () => {
      env.ctx.close({ handled: true });
      Fam.lib.chat.openTab(env.sessionId, 'terminal');
      env.ctx.announce('/' + env.ctx.params.command + ' opens in Terminal.', 'polite');
    } });
    button.classList.add('sc107-action');
    return button;
  }

  /** Why a size cannot be picked now, or ''. */
  function blocked(env) {
    if (!env.write) return 'Needs a connection to ' + Fam.text.safe(env.computer.name) + '.';
    return env.session && Fam.lib.chat.readOnly.kindOf(env.session) ? COPY.readOnly : '';
  }

  function saveWindow(env, tokens) {
    const { computerId } = env;
    if (status(computerId) === 'saving' || blocked(env)) return;
    Fam.store.set(SAVE_PATH + computerId, 'saving');
    Fam.clock.after(SAVE_MS, () => {
      const ok = Fam.store.get('ui.forceState') !== 'error' && ac.canWrite(computerId);
      if (ok) ac.actions.setAutoCompactWindow(computerId, tokens);
      Fam.store.set(SAVE_PATH + computerId, ok ? 'saved' : 'failed');
    });
  }

  function autocompact(env) {
    const context = Fam.lib.chat.context;
    const usage = context.get(env.sessionId);
    const current = env.cfg.autoCompactWindow || null;
    const reason = blocked(env);
    const state = status(env.computerId);
    const sizes = h('div', { class: 'sc107-sizes', role: 'group', aria: { label: 'Window' } }, WINDOWS.map(([label, tokens]) => h('button', {
      type: 'button', class: 'sc107-size', dataset: { key: 'size-' + label }, disabled: Boolean(reason), 'aria-pressed': String(tokens === current),
      on: { click: () => { if (tokens !== current) saveWindow(env, tokens); } },
    }, label)));
    return [
      view.sectionOf('fold', 'Compacts by itself at', [
        view.listRow({ icon: 'memory', title: 'Window', trailing: h('span', { class: 'chat14-value' }, windowWord(current)) }),
        view.listRow({ icon: 'dashboard', title: 'Context used', trailing: h('span', { class: 'chat14-value' }, context.format(usage.used) + ' of ' + context.format(usage.limit) + ' tokens') }),
      ]),
      sizes,
      h('p', { class: 'sc107-status', role: 'status', dataset: { state } }, STATUS[state] || ''),
      note(reason || COPY.autocompact),
    ];
  }

  function config(env) {
    const files = env.cfg.settingsFiles;
    const rowsOf = (file) => (file.keys
      ? file.keys.map(({ key, value }) => view.listRow({ icon: 'settings-gear', title: h('code', { class: 'chat14-cmd' }, Fam.text.safe(key)), trailing: h('span', { class: 'chat14-value' }, value === null ? COPY.hidden : Fam.text.safe(value)) }))
      : view.emptyLine('error', COPY.unreadable));
    const edit = files.length ? Fam.ui.button({ label: 'Edit in settings file', variant: 'tonal', onClick: () => ac.openSettingsFile(env.sessionId) }) : null;
    if (edit) edit.classList.add('sc107-action');
    return [note(files.length ? COPY.config : COPY.none)].concat(files.map((file) => view.sectionOf(ac.SCOPE_ICON[file.scope], SCOPE_TITLE[file.scope], rowsOf(file))), edit || []);
  }

  const BUILD = Object.freeze({ autocompact, config, settings: config, copy: () => [note(COPY.copy)] });

  ac.registerSheet('SC-107', {
    title: (params) => '/' + params.command, name: 'Command', icon: 'symbol-namespace',
    paths: (info) => [SAVE_PATH + info.computerId, 'computers', 'sessions', 'ui.forceState'],
    build(env) {
      const { command, notYet } = env.ctx.params;
      if (notYet) return h('div', { class: 'sc107' }, note(COPY.notYet));
      const build = Object.hasOwn(BUILD, command) ? BUILD[command] : null;
      return h('div', { class: 'sc107' }, build ? build(env) : [note(Fam.lib.chat.commands.why(command)), terminalButton(env)]);
    },
  });
}(window.Fam = window.Fam || {}));
