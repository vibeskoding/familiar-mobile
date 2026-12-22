(function (Fam) {
  'use strict';
  /*
   * SC-08 Enable cards and alerts (hook consent), script IS-06 (owner b20-onboard-b). A sheet that shows the exact
   * change to ~/.claude/settings.json as a readable diff (values under "env" masked), backs the file up, installs the
   * hook (or updates it), or removes it again. Removal restores the file by a copy made on the computer; the phone
   * never reads the backup. The hook never blocks the computer's user: it waits for the phone at most HOOK_TIMEOUT_S.
   * Params: {computerId, mode: 'install' | 'uninstall' (alias 'remove')} (install also covers "update").
   * Store effects on computers[]: hook 'installed|outdated|missing|declined', hookVersion, hookBackup.
   * Diff: LCS over the pretty-printed JSON lines, O(n*m) time and space for n, m <= a few dozen lines.
   */
  const h = Fam.h;
  const FORCE_PATH = 'ui.forceState';
  const HOOK_VERSION = 3;
  const HOOK_TIMEOUT_S = 2;
  const INSTALL_MS = 1200;
  const REMOVE_MS = 800;
  const REMOVE_MODES = Object.freeze(['uninstall', 'remove']);
  const DIFF_CONTEXT_LINES = 2;
  const DIFF_PREVIEW_LINES = 12;
  const JSON_INDENT = 2;
  const MASK = '\u2022\u2022\u2022\u2022\u2022\u2022';
  const SETTINGS_FILE = '~/.claude/settings.json';
  const BACKUP_PREFIX = 'settings.json.familiar-backup-';
  const HOOK_EVENTS = Object.freeze(['PreToolUse', 'Notification', 'Stop']);
  const OFFLINE_FORCES = Object.freeze(['offline', 'reconnecting']);
  const PRESENTATION = Object.freeze({ compact: 'fullscreen', medium: 'fullscreen', expanded: 'fullscreen', large: 'fullscreen' });

  const COPY = Object.freeze({
    guide: 'This part is about your safety. Read it, then choose.',
    titleInstall: 'Enable cards and alerts',
    titleUpdate: 'Update cards and alerts',
    titleRemove: 'Remove cards and alerts',
    bullets: [
      'Shows approval requests and questions from your computer as cards on this phone.',
      'Sends an alert when a session needs you or has finished.',
      'Never changes your permission rules and never stops you from using your computer.',
    ],
    fileLead: 'Changes this file on',
    envNote: 'Values under env are hidden here.',
    diffLabel: 'Changes to settings.json',
    showAll: (n) => 'Show all ' + n + ' lines',
    showFewer: 'Show fewer lines',
    awayText: 'If this phone is away, your computer asks as usual. It never waits for the phone longer than ' + HOOK_TIMEOUT_S + ' s.',
    install: 'Install',
    notNow: 'Not now',
    remove: 'Remove',
    cancel: 'Cancel',
    retry: 'Retry',
    installing: 'Installing\u2026',
    removing: 'Removing\u2026',
    gap: (n) => '\u22EF ' + n + ' unchanged ' + (n === 1 ? 'line' : 'lines'),
    removeLead: (name) => 'Remove cards and alerts from ' + name,
    removeText: 'Your computer restores the file by copying its own backup. This phone never reads the backup.',
    installedToast: (backup) => 'Installed. Backup: ' + backup,
    removedToast: 'Removed; settings restored from backup',
    writeError: 'Could not write settings.json: permission denied',
    connect: 'Connect',
    missing: 'This computer is not in your list any more.',
    added: 'added', removed: 'removed', same: 'unchanged',
  });

  // ---- Pure: settings, masking, diff ----------------------------------------------------------------------------
  function hookBlock(version) {
    const block = {};
    HOOK_EVENTS.forEach((event) => {
      block[event] = [{ hooks: [{ type: 'command', command: '~/.familiar/hook ' + event.toLowerCase() + ' --v' + version, timeout: HOOK_TIMEOUT_S }] }];
    });
    return block;
  }

  function baseSettings() {
    return { env: { EDITOR: 'nano', HTTP_PROXY: 'http://proxy.home.arpa:3128' }, permissions: { allow: ['Bash(npm test)'] } };
  }

  function withHook(version) { return { ...baseSettings(), hooks: hookBlock(version) }; }

  function maskEnv(settings) {
    if (!settings.env) return settings;
    const env = {};
    Object.keys(settings.env).forEach((k) => { env[k] = MASK; });
    return { ...settings, env };
  }

  function jsonLines(settings) { return JSON.stringify(maskEnv(settings), null, JSON_INDENT).split('\n'); }

  // The settings before and after the action: {before, after} as objects.
  function plan(mode, computer) {
    if (mode === 'uninstall') return { before: withHook(computer.hookVersion || HOOK_VERSION), after: baseSettings() };
    const before = computer.hook === 'outdated' ? withHook(computer.hookVersion) : baseSettings();
    return { before, after: withHook(HOOK_VERSION) };
  }

  // Line diff by longest common subsequence: [{type:'same|add|del', text}].
  function lineDiff(a, b) {
    const table = Array.from({ length: a.length + 1 }, () => new Array(b.length + 1).fill(0));
    for (let i = a.length - 1; i >= 0; i -= 1) {
      for (let j = b.length - 1; j >= 0; j -= 1) {
        table[i][j] = a[i] === b[j] ? table[i + 1][j + 1] + 1 : Math.max(table[i + 1][j], table[i][j + 1]);
      }
    }
    const out = [];
    let i = 0;
    let j = 0;
    while (i < a.length && j < b.length) {
      if (a[i] === b[j]) { out.push({ type: 'same', text: a[i] }); i += 1; j += 1; } else if (table[i + 1][j] >= table[i][j + 1]) { out.push({ type: 'del', text: a[i] }); i += 1; } else { out.push({ type: 'add', text: b[j] }); j += 1; }
    }
    for (; i < a.length; i += 1) out.push({ type: 'del', text: a[i] });
    for (; j < b.length; j += 1) out.push({ type: 'add', text: b[j] });
    return out;
  }

  // Keeps changed lines plus DIFF_CONTEXT_LINES around them; collapsed runs become {type:'gap', count}.
  function withContext(lines) {
    const keep = lines.map((l) => l.type !== 'same');
    const near = lines.map((_, i) => keep.slice(Math.max(0, i - DIFF_CONTEXT_LINES), i + DIFF_CONTEXT_LINES + 1).some(Boolean));
    const out = [];
    let skipped = 0;
    lines.forEach((l, i) => {
      if (near[i]) {
        if (skipped) { out.push({ type: 'gap', count: skipped }); skipped = 0; }
        out.push(l);
      } else { skipped += 1; }
    });
    if (skipped) out.push({ type: 'gap', count: skipped });
    return out;
  }

  function diffFor(mode, computer) {
    const p = plan(mode, computer);
    return withContext(lineDiff(jsonLines(p.before), jsonLines(p.after)));
  }

  const backupName = () => BACKUP_PREFIX + Fam.format.date(Fam.clock.now());

  // ---- DOM ------------------------------------------------------------------------------------------------------
  const MARKER = Object.freeze({ add: '+', del: '\u2212', same: ' ' });
  const LINE_WORD = Object.freeze({ add: COPY.added, del: COPY.removed, same: COPY.same });

  function diffLine(line) {
    if (line.type === 'gap') return h('div', { class: 'sc08-line sc08-line--gap' }, COPY.gap(line.count));
    return h('div', { class: 'sc08-line sc08-line--' + line.type },
      h('span', { class: 'sc08-line__mark', 'aria-hidden': 'true' }, MARKER[line.type]),
      h('span', { class: 'fam-sr-only' }, LINE_WORD[line.type] + ': '),
      h('span', { class: 'sc08-line__text' }, line.text));
  }

  // The diff never scrolls vertically (the sheet body is the only vertical scroller). Past DIFF_PREVIEW_LINES rows it
  // shows the first rows and a toggle. Long lines wrap, so the region only scrolls horizontally if a word is wider.
  function diffRegion(lines) {
    const region = h('div', { class: 'sc08-diff', role: 'region', 'aria-label': COPY.diffLabel });
    let expanded = false;
    const toggle = lines.length > DIFF_PREVIEW_LINES
      ? Fam.ui.button({ label: COPY.showAll(lines.length), variant: 'text', onClick: () => { expanded = !expanded; paint(); } })
      : null;
    if (toggle) toggle.setAttribute('aria-expanded', 'false');
    function paint() {
      region.replaceChildren(...(expanded || !toggle ? lines : lines.slice(0, DIFF_PREVIEW_LINES)).map(diffLine));
      if (!toggle) return;
      toggle.setAttribute('aria-expanded', String(expanded));
      toggle.querySelector('.fam-btn__label').textContent = expanded ? COPY.showFewer : COPY.showAll(lines.length);
    }
    paint();
    return h('div', { class: 'sc08-diffwrap' }, region, toggle);
  }

  function fileBlock(name, mode) {
    return h('div', { class: 'sc08-file' },
      h('p', { class: 'sc08-muted' }, COPY.fileLead + ' ' + name + ':'),
      h('code', { class: 'sc08-code' }, SETTINGS_FILE),
      mode === 'install' ? h('p', { class: 'sc08-muted' }, COPY.envNote) : null);
  }

  function render(ctx, el) {
    const computerId = ctx.params.computerId;
    const mode = REMOVE_MODES.includes(ctx.params.mode) ? 'uninstall' : 'install';
    const computerNow = () => (Fam.store.get('computers') || []).find((c) => c.id === computerId);
    const first = computerNow();
    const onboarding = mode === 'install' && Fam.store.get('app.onboarded') !== true;
    const titleOf = (updating) => (mode === 'uninstall' ? COPY.titleRemove : updating ? COPY.titleUpdate : COPY.titleInstall);
    const updating = Boolean(first) && mode === 'install' && first.hook === 'outdated';
    const freshInstall = Boolean(first) && mode === 'install' && first.hook !== 'outdated';
    ctx.setTitle(titleOf(updating));
    const w = Fam.lib.system.wizard.mount(ctx, el, {
      step: onboarding ? 'approvals' : null, title: titleOf(updating), tone: 'calm', guide: COPY.guide,
      why: mode === 'install' ? h('span', null, 'A backup is saved as ', h('code', { class: 'sc08-code' }, backupName()), '. ', COPY.awayText) : null,
      primary: { label: mode === 'uninstall' ? COPY.remove : COPY.install, onClick: () => act() },
      secondary: { label: mode === 'uninstall' ? COPY.cancel : COPY.notNow, autofocus: true, onClick: () => ctx.close(undefined) },
    });
    if (!first) { w.task.append(Fam.ui.banner({ tone: 'error', text: COPY.missing })); w.setPrimary({ disabled: true }); return; }

    const name = Fam.text.safe(first.name);
    let settled = false;
    let busy = false;
    const status = h('div', { class: 'sc08-status', role: 'status' });
    const secondaryAction = { label: mode === 'uninstall' ? COPY.cancel : COPY.notNow, autofocus: true, onClick: () => ctx.close(undefined) };
    const actionLabel = mode === 'uninstall' ? COPY.remove : COPY.install;

    const isOffline = () => {
      const c = computerNow();
      return !c || c.status !== 'connected' || OFFLINE_FORCES.includes(Fam.store.get(FORCE_PATH));
    };

    function paintControls() {
      const offline = isOffline();
      // Disconnected: the pinned action becomes Connect, so the sheet never offers Install it cannot do.
      w.setPrimary(offline
        ? { label: COPY.connect, disabled: busy, onClick: () => Fam.lib.system.connect(computerId) }
        : { label: actionLabel, disabled: busy, onClick: () => act() });
      Fam.clear(status);
      if (busy) status.append(Fam.icon('loading~spin', { size: 20 }), h('span', null, mode === 'uninstall' ? COPY.removing : COPY.installing));
    }

    function showError() {
      busy = false;
      w.setSecondary(secondaryAction);
      paintControls();
      status.append(Fam.ui.banner({ tone: 'error', text: COPY.writeError, actions: [{ label: COPY.retry, onClick: () => act() }] }));
    }

    function finishDone(patch, toastText) {
      settled = true;
      ctx.close({ done: true });
      Fam.store.patchById('computers', computerId, patch);
      // In the setup wizard the Done step shows the backup line itself; a toast would cover its pinned button.
      if (!onboarding) Fam.ui.toast({ text: toastText });
    }

    // Back up the settings file on the computer, then write the change (install) or copy the backup back (remove).
    function act() {
      busy = true;
      w.setSecondary(null);
      paintControls();
      const wait = mode === 'uninstall' ? REMOVE_MS : INSTALL_MS;
      ctx.after(wait, () => {
        if (Fam.store.get(FORCE_PATH) === 'error') { showError(); return; }
        if (mode === 'uninstall') finishDone({ hook: 'missing', hookVersion: null }, COPY.removedToast);
        else finishDone({ hook: 'installed', hookVersion: HOOK_VERSION, hookBackup: backupName() }, COPY.installedToast(backupName()));
      });
    }

    const lines = diffFor(mode, first);
    const bullets = h('ul', { class: 'sc08-bullets' }, COPY.bullets.map((b) => h('li', null, b)));
    const intro = mode === 'uninstall'
      ? [h('p', { class: 'sc08-lead' }, COPY.removeLead(name)), h('p', { class: 'sc08-muted' }, COPY.removeText),
        h('p', { class: 'sc08-muted' }, h('code', { class: 'sc08-code' }, first.hookBackup || backupName()))]
      : [bullets];
    w.task.append(h('div', { class: 'sc08-content' }, intro, fileBlock(name, mode), diffRegion(lines), status));
    paintControls();

    ctx.subscribe('computers', paintControls);
    ctx.subscribe(FORCE_PATH, paintControls);
    ctx.on('app:before-reset', () => { settled = true; });
    // Closing without choosing (Esc, Back, Not now) on a fresh computer records "declined".
    ctx.onDispose(() => {
      if (!settled && !busy && freshInstall && computerNow() && computerNow().hook === 'missing') {
        Fam.store.patchById('computers', computerId, { hook: 'declined' });
      }
    });
  }

  Fam.registerScreen('SC-08', {
    title: COPY.titleInstall, module: 'system', kind: 'overlay', presentation: PRESENTATION, size: 'md', render,
  });
}(window.Fam = window.Fam || {}));
