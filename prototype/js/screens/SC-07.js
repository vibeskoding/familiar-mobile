(function (Fam) {
  'use strict';
  /*
   * SC-07 Computer check (owner b20-onboard-b; first draft by b03-inbox). Prerequisites checklist (US-011, US-012,
   * US-015), script IS-07 steps 4 to 6. In the setup wizard it is step 5 (Check-up); params.done shows step 7 (Done). Rows tick one by one; each shows a status icon, the status word, a detail line
   * and its fix actions. Row results are derived from the computer record in the store, so a login-shell retry, a new
   * path or the hook install (SC-08) update them live.
   * Store: ui.SC-07.<computerId> = {resolved: rows finished, retrying: row id | null, ranAt: simulated ms}.
   * Params: {computerId}; the last computer when absent (onboarding/check route).
   * Time O(rows) per evaluation, space O(rows).
   */
  const h = Fam.h;
  const UI_PATH = 'ui.SC-07';
  const FORCE_PATH = 'ui.forceState';
  const CHECK_STEP_MS = 400;
  const LOGIN_SHELL_MS = 800;
  const RESULT_FRESH_MS = 60000;
  const TESTED_MAJOR = 2;
  const TESTED_MINOR_FLOOR = 4;
  const TESTED_MINOR_LAST = 5;
  const FREE_DISK_GIB = 38;
  const MIN_DISK_GIB = 1;
  const FOUND_VERSION = '2.4.1';
  const FOUND_PATH = '~/.local/bin/claude';
  const DETECTED_OS = 'Linux (Ubuntu 26.04)';
  const ICON_SIZE = 20;
  const OFFLINE_FORCES = Object.freeze(['offline', 'reconnecting']);
  const CLAUDE_PATH_PATTERN = /^(\/|~\/)(\S*\/)?claude$/;
  const LINUX_PATTERN = /^Linux/;

  const STATE_VIEW = Object.freeze({
    pass: { icon: 'check', word: 'Passed' },
    fail: { icon: 'error', word: 'Needs attention' },
    warn: { icon: 'warning', word: 'Note' },
    skipped: { icon: 'circle-slash', word: 'Skipped' },
    running: { icon: 'loading~spin', word: 'Checking' },
    pending: { icon: 'circle', word: 'Waiting' },
    notrun: { icon: 'circle', word: 'Not run' },
  });
  const FIX_LABEL = Object.freeze({
    retry: 'Retry',
    loginShell: 'Retry with login shell',
    setPath: 'Set path',
    installGuide: 'Install guide',
    setupKey: 'Set up access',
    updateHook: 'Update',
  });
  const COPY = Object.freeze({
    offlineTitle: 'Connect first',
    connect: 'Connect',
    emptyTitle: 'No computer to check',
    emptyText: 'Add a computer first, then Familiar can check it.',
    addComputer: 'Add a computer',
    passedText: 'Your computer passed every check.',
    goInbox: 'Go to Inbox',
    attention: (n) => n + (n === 1 ? ' check needs attention' : ' checks need attention'),
    pathLabel: 'Path of the claude command',
    pathHelper: 'For example ~/.local/bin/claude',
    pathSave: 'Save path',
    pathCancel: 'Cancel',
    pathInvalid: 'Not an executable file. Enter the full path, for example ~/.local/bin/claude.',
    guideTitle: 'Install guide',
    guideText: 'Install the claude command on this computer, sign in once in a terminal there, then run the check again. Familiar never signs in for you.',
    guideClose: 'Close',
    loginShellText: 'Checking with a login shell…',
    checksLabel: 'Checks',
  });

  // ---- Pure checks (no DOM) -------------------------------------------------------------------------------------
  function parseVersion(text) {
    const m = /^(\d+)\.(\d+)\.(\d+)/.exec(String(text || ''));
    return m ? { major: Number(m[1]), minor: Number(m[2]) } : null;
  }

  function versionResult(computer) {
    const v = parseVersion(computer.claudeVersion);
    const name = computer.claudeVersion;
    if (!v) return { state: 'warn', text: 'Version unknown. Terminal always works.' };
    if (v.major < TESTED_MAJOR || (v.major === TESTED_MAJOR && v.minor < TESTED_MINOR_FLOOR)) {
      return { state: 'warn', text: 'Version ' + name + ' is older than the tested versions. Chat and cards are off; Terminal works.' };
    }
    if (v.major > TESTED_MAJOR || v.minor > TESTED_MINOR_LAST) {
      return { state: 'warn', text: 'Version ' + name + ' is newer than tested (' + TESTED_MAJOR + '.' + TESTED_MINOR_LAST + '.x). Chat may miss details; Terminal always works.' };
    }
    return { state: 'pass', title: 'Version ' + name + ' is tested', text: 'Version ' + name + ' is tested.' };
  }

  function hookResult(computer) {
    const results = {
      installed: { state: 'pass', text: 'Installed (version ' + computer.hookVersion + ').' },
      outdated: { state: 'warn', text: 'Update available (installed version ' + computer.hookVersion + ').', fixes: ['updateHook'] },
      declined: { state: 'fail', text: 'Declined: cards appear in the Terminal only.' },
    };
    return results[computer.hook] || { state: 'fail', text: 'Not installed. Cards and alerts need it.' };
  }

  function claudeResult(computer) {
    if (computer.claudePath || computer.claudeVersion) {
      return { state: 'pass', text: 'Found at ' + (computer.claudePath || 'a folder on the PATH') + '.' };
    }
    return { state: 'fail', text: 'Not found on the PATH of a non-interactive shell.', fixes: ['loginShell', 'setPath', 'installGuide'] };
  }

  function reachableResult(computer, forceError) {
    if (computer.status === 'connected' && !forceError) {
      const address = (computer.addresses || [])[0] || {};
      return { state: 'pass', text: 'sshd answers at ' + address.host + ':' + address.port + (computer.routeInUse ? ' (' + computer.routeInUse + ').' : '.') };
    }
    return { state: 'fail', text: 'sshd did not answer.', fixes: ['retry'] };
  }

  function signInResult(computer) {
    if (computer.keyAccepted === false || computer.status === 'authFailed') {
      return { state: 'fail', text: 'The computer did not accept this phone\'s key.', fixes: ['setupKey'] };
    }
    return { state: 'pass', text: 'Signed in with this phone\'s key.' };
  }

  function osResult(computer) {
    const os = computer.os || DETECTED_OS;
    const disk = FREE_DISK_GIB >= MIN_DISK_GIB ? FREE_DISK_GIB + ' GiB free in the home folder' : 'less than ' + MIN_DISK_GIB + ' GiB free';
    if (!LINUX_PATTERN.test(os)) return { state: 'warn', text: os + ': detailed checks arrive in a later version. Terminal and chat may still work.' };
    return { state: FREE_DISK_GIB >= MIN_DISK_GIB ? 'pass' : 'fail', text: os + ' · ' + disk + '.' };
  }

  const ROWS = Object.freeze([
    { id: 'reachable', title: 'Reachable', needs: null, check: (c, env) => reachableResult(c, env.forceError) },
    { id: 'signin', title: 'Signed in with this phone\'s key', needs: 'reachable', check: signInResult },
    { id: 'shell', title: 'Shell found', needs: 'signin', check: () => ({ state: 'pass', text: 'A login shell is available.' }) },
    { id: 'claude', title: '`claude` command found', needs: 'shell', check: claudeResult },
    { id: 'version', title: 'Version is tested', needs: 'claude', check: versionResult },
    { id: 'sessions', title: 'Session list works', needs: 'claude', check: () => ({ state: 'pass', text: 'The session list answers.' }) },
    { id: 'hook', title: 'Cards and alerts installed', needs: 'shell', check: hookResult },
    { id: 'os', title: 'Operating system', needs: 'reachable', check: osResult },
  ]);
  const CLAUDE_INDEX = ROWS.findIndex((r) => r.id === 'claude');

  // Results for every row in order. A row whose prerequisite failed or was skipped is skipped.
  function evaluateAll(computer, env) {
    const byId = new Map();
    return ROWS.map((row) => {
      const gate = row.needs ? byId.get(row.needs) : null;
      const blocked = gate && (gate.state === 'fail' || gate.state === 'skipped');
      const result = blocked
        ? { state: 'skipped', text: 'Skipped: "' + ROWS.find((r) => r.id === row.needs).title.replace(/`/g, '') + '" did not pass.' }
        : row.check(computer, env);
      const full = { id: row.id, title: row.title, fixes: [], ...result };
      byId.set(row.id, full);
      return full;
    });
  }

  // Maps results to what is shown now: finished rows as evaluated, the next one running, the rest waiting.
  function displayRows(results, progress, loading) {
    return results.map((r, i) => {
      if (loading) return { ...r, state: 'running', text: '', fixes: [] };
      if (progress.retrying === r.id) return { ...r, state: 'running', text: COPY.loginShellText, fixes: [] };
      if (i < progress.resolved) return r;
      return { ...r, state: i === progress.resolved ? 'running' : 'pending', text: '', fixes: [] };
    });
  }

  function failureCount(rows) { return rows.filter((r) => r.state === 'fail').length; }

  // Splits "`claude` command" into text and <code> nodes.
  function richTitle(title) {
    return title.split('`').map((part, i) => (i % 2 ? h('code', { class: 'sc07-code' }, part) : part));
  }

  // ---- DOM ------------------------------------------------------------------------------------------------------
  // One line per row; the detail line shows only when something needs a look. `popped` marks a row that just passed.
  function buildRow(row, onFix, popped) {
    const view = STATE_VIEW[row.state];
    const showText = row.text && row.state !== 'pass';
    const fixes = row.fixes.map((fixId) => {
      const b = Fam.ui.button({ label: FIX_LABEL[fixId], variant: 'tonal', onClick: () => onFix(fixId) });
      b.dataset.key = row.id + ':' + fixId;
      return b;
    });
    return h('li', { class: ['sc07-row', popped ? 'is-popped' : ''], dataset: { state: row.state, row: row.id } },
      h('span', { class: 'sc07-row__icon' }, Fam.icon(view.icon, { size: ICON_SIZE })),
      h('div', { class: 'sc07-row__main' },
        h('div', { class: 'sc07-row__head' }, h('p', { class: 'sc07-row__title' }, richTitle(row.title)), h('span', { class: 'sc07-row__word' }, view.word)),
        showText ? h('p', { class: 'sc07-row__text' }, row.text) : null,
        fixes.length ? h('div', { class: 'sc07-row__fixes' }, fixes) : null));
  }

  // ---- Wizard copy (at most two short sentences per step; the rest sits behind "Why?") ---------------------------
  const WIZ = Object.freeze({
    lead: (name) => 'I check that ' + name + ' is ready for Familiar.',
    why: 'Chat needs the claude command, a tested version and a working session list. Cards and alerts need one small setting on the computer, which you approve in the next step.',
    guideRunning: 'Taking a quick look at your computer\u2026',
    guideFail: 'Almost there. A few things need a look.',
    guidePass: 'Everything looks good.',
    checking: 'Checking\u2026',
    setUp: 'Set up',
    runAgain: 'Run check again',
    cont: 'Continue',
    doneGuide: 'You are all set!',
    doneLead: (name) => name + ' is ready. You can start your first session.',
    doneWhy: 'You can change any of this later in Computers.',
    readyHeading: 'Ready',
    ready: {
      computer: (name) => name + ' is connected',
      key: 'This phone\'s key is accepted',
      claude: (c) => 'The claude command ' + (c.claudeVersion ? c.claudeVersion + ' ' : '') + 'works',
      hook: { installed: 'Cards and alerts are on', outdated: 'Cards and alerts are on (update available)', declined: 'Cards and alerts are off: cards appear in the Terminal only' },
      hookOff: 'Cards and alerts are off',
    },
  });
  const READY_ICON = 'check';

  function renderEmpty(ctx) {
    ctx.body.append(Fam.ui.emptyState({ icon: 'checklist', title: COPY.emptyTitle, text: COPY.emptyText }));
  }

  const isOnboarding = () => Fam.store.get('app.onboarded') !== true;
  const lastComputer = () => { const all = Fam.store.get('computers') || []; return all[all.length - 1]; };

  // Step 7: what is ready, and the way into the Inbox.
  function renderDone(ctx, el, computer) {
    const w = Fam.lib.system.wizard.mount(ctx, el, {
      step: 'done', guide: WIZ.doneGuide, lead: WIZ.doneLead(Fam.text.safe(computer.name)), why: WIZ.doneWhy,
      primary: { label: COPY.goInbox, onClick: () => { Fam.store.patch('app', { onboarded: true }); Fam.router.switchDest('inbox'); } },
    });
    const items = [
      WIZ.ready.computer(Fam.text.safe(computer.name)), WIZ.ready.key, WIZ.ready.claude(computer),
      (WIZ.ready.hook[computer.hook] || WIZ.ready.hookOff) + (computer.hook === 'installed' && computer.hookBackup ? '. Backup: ' + computer.hookBackup : ''),
    ];
    w.task.append(h('ul', { class: 'sc07-ready', 'aria-label': WIZ.readyHeading }, items.map((t) => h('li', { class: 'sc07-ready__item' }, Fam.icon(READY_ICON, { size: ICON_SIZE }), h('span', null, t)))));
    w.complete();
    w.celebrate();
  }

  function render(ctx, el) {
    const computers = () => Fam.store.get('computers') || [];
    const computerId = ctx.params.computerId || (lastComputer() || {}).id;
    const onboarding = isOnboarding();
    const wizardOpts = { step: onboarding ? 'check' : null, title: 'Computer check' };
    if (!computerId || Fam.store.get(FORCE_PATH) === 'empty') {
      Fam.lib.system.wizard.mount(ctx, el, { ...wizardOpts, primary: { label: COPY.addComputer, onClick: () => Fam.router.push('SC-02') } });
      renderEmpty(ctx);
      return;
    }
    const computerNow = () => computers().find((c) => c.id === computerId);
    if (ctx.params.done === '1' && computerNow()) { renderDone(ctx, el, computerNow()); return; }
    const uiPath = UI_PATH + '.' + computerId;
    const progressNow = () => Fam.store.get(uiPath) || { resolved: 0, retrying: null, ranAt: 0 };
    const setProgress = (patch) => Fam.store.set(uiPath, { ...progressNow(), ...patch });
    const name = () => (computerNow() ? Fam.text.safe(computerNow().name) : '');

    const w = Fam.lib.system.wizard.mount(ctx, el, {
      ...wizardOpts, guide: WIZ.guideRunning, lead: WIZ.lead(name()), why: WIZ.why,
      primary: { label: WIZ.checking, disabled: true },
    });
    const list = h('ul', { class: 'sc07-rows', 'aria-label': COPY.checksLabel });
    const summary = h('div', { class: 'sc07-summary', role: 'status' });
    w.task.append(summary, list);

    let timer = null;
    let editing = false;
    let completed = false;
    let lastStates = new Map();

    const isOffline = () => {
      const c = computerNow();
      return !c || c.status !== 'connected' || OFFLINE_FORCES.includes(Fam.store.get(FORCE_PATH));
    };
    const isComplete = () => progressNow().resolved >= ROWS.length;
    const stopTimer = () => { if (timer) { timer.cancel(); timer = null; } };

    function currentRows() {
      const env = { forceError: Fam.store.get(FORCE_PATH) === 'error' };
      const loading = Fam.store.get(FORCE_PATH) === 'loading';
      return displayRows(evaluateAll(computerNow(), env), progressNow(), loading);
    }

    // Moves focus to the first row that needs a fix, else to the primary action; never while an overlay is open.
    function focusInitial() {
      if (!ctx.isVisible() || Fam.ui.topOverlay()) return;
      const target = list.querySelector('[data-state="fail"] button') || ctx.dock.querySelector('.fam-btn--filled:not(:disabled)');
      if (target) target.focus();
    }

    const connectNow = () => Fam.lib.system.connect(computerId);
    function goDone() { Fam.router.replace('SC-07', { computerId, done: '1' }); }
    function goInbox() { Fam.store.patch('app', { onboarded: true }); Fam.router.switchDest('inbox'); }

    function openHook(mode) {
      Fam.ui.open('SC-08', { computerId, mode }).closed.then((result) => { if (result && result.done && isOnboarding()) goDone(); });
    }

    function finish() {
      const failed = failureCount(currentRows());
      ctx.announce(failed ? COPY.attention(failed) : COPY.passedText, 'polite');
      focusInitial();
    }

    function step() {
      timer = ctx.after(CHECK_STEP_MS, () => {
        timer = null;
        setProgress({ resolved: progressNow().resolved + 1 });
        if (isComplete()) finish(); else step();
      });
    }

    function startRun() {
      if (isOffline()) return;
      stopTimer();
      editing = false;
      completed = false;
      setProgress({ resolved: 0, retrying: null, ranAt: Fam.clock.now() });
      step();
    }

    // ---- Fix actions ----
    function loginShellRetry() {
      stopTimer();
      setProgress({ retrying: 'claude', resolved: CLAUDE_INDEX });
      timer = ctx.after(LOGIN_SHELL_MS, () => {
        timer = null;
        Fam.store.patchById('computers', computerId, { claudePath: FOUND_PATH, claudeVersion: FOUND_VERSION });
        setProgress({ retrying: null, resolved: CLAUDE_INDEX + 1 });
        step();
      });
    }

    function pathEditor() {
      const field = Fam.ui.textField({
        label: COPY.pathLabel, value: '', mono: true, helper: COPY.pathHelper,
        onSubmit: () => save(),
      });
      function save() {
        const path = field.value().trim();
        if (!CLAUDE_PATH_PATTERN.test(path)) { field.setError(COPY.pathInvalid); return; }
        editing = false;
        Fam.store.patchById('computers', computerId, { claudePath: path, claudeVersion: computerNow().claudeVersion || FOUND_VERSION });
      }
      return h('div', { class: 'sc07-path' }, field.el, h('div', { class: 'sc07-row__fixes' },
        Fam.ui.button({ label: COPY.pathSave, variant: 'filled', onClick: save }),
        Fam.ui.button({ label: COPY.pathCancel, variant: 'text', onClick: () => { editing = false; draw(); } })));
    }

    const FIXES = {
      retry: startRun,
      loginShell: loginShellRetry,
      setPath: () => { editing = true; draw(); },
      installGuide: () => Fam.ui.dialog({ title: COPY.guideTitle, text: COPY.guideText, actions: [{ label: COPY.guideClose, variant: 'filled', autofocus: true }] }),
      setupKey: () => Fam.router.push('SC-04', { computerId }),
      updateHook: () => openHook('install'),
    };

    // The one pinned primary action for the current state, and at most one secondary.
    function paintActions(rows, offline) {
      const running = !isComplete() || Fam.store.get(FORCE_PATH) === 'loading';
      const failed = rows.filter((r) => r.state === 'fail');
      const onlyHook = failed.length > 0 && failed.every((r) => r.id === 'hook');
      let primary;
      if (offline) primary = { label: COPY.connect, disabled: false, onClick: connectNow };
      else if (running) primary = { label: WIZ.checking, disabled: true, onClick: () => {} };
      else if (onlyHook) primary = { label: WIZ.setUp, disabled: false, onClick: () => openHook('install') };
      else if (failed.length) primary = { label: WIZ.runAgain, disabled: false, onClick: startRun };
      else primary = onboarding ? { label: WIZ.cont, disabled: false, onClick: goDone } : { label: COPY.goInbox, disabled: false, onClick: goInbox };
      w.setPrimary(primary);
      w.setSecondary(!offline && !running && !failed.length ? { label: WIZ.runAgain, onClick: startRun } : null);
      if (offline) w.setGuide(COPY.offlineTitle);
      else if (running) w.setGuide(WIZ.guideRunning);
      else if (failed.length) w.setGuide(WIZ.guideFail);
      else w.setGuide(WIZ.guidePass);
      if (!offline && !running && !failed.length && !completed) { completed = true; w.complete(); }
    }

    function drawSummary(rows, offline) {
      Fam.clear(summary);
      if (offline) {
        summary.append(Fam.ui.banner({ tone: 'warning', title: COPY.offlineTitle }));
        return;
      }
      if (!isComplete() || Fam.store.get(FORCE_PATH) === 'loading') return;
      const failed = failureCount(rows);
      if (failed) summary.append(h('p', { class: 'sc07-summary__text' }, COPY.attention(failed)));
    }

    function draw() {
      const active = document.activeElement;
      const focusKey = active && list.contains(active) ? active.dataset.key : null;
      const offline = isOffline();
      const rows = offline
        ? evaluateAll(computerNow() || {}, {}).map((r) => ({ ...r, state: 'notrun', text: '', fixes: [] }))
        : currentRows();
      Fam.clear(list);
      rows.forEach((row) => {
        const popped = row.state === 'pass' && lastStates.get(row.id) !== undefined && lastStates.get(row.id) !== 'pass';
        const li = buildRow(row, (fixId) => FIXES[fixId](), popped);
        if (editing && row.id === 'claude') li.querySelector('.sc07-row__main').append(pathEditor());
        list.append(li);
      });
      lastStates = new Map(rows.map((r) => [r.id, r.state]));
      drawSummary(rows, offline);
      paintActions(rows, offline);
      if (focusKey) { const again = list.querySelector('[data-key="' + focusKey + '"]'); if (again) again.focus(); }
    }

    ctx.subscribe('computers', draw);
    ctx.subscribe(uiPath, draw);
    ctx.subscribe(FORCE_PATH, draw);

    const stale = Fam.clock.now() - progressNow().ranAt > RESULT_FRESH_MS;
    if (!isOffline() && (!isComplete() || stale)) startRun();
    else draw();
  }

  Fam.registerScreen('SC-07', {
    title: 'Computer check', module: 'system', kind: 'pane', dest: 'computers', slot: 'detail', nav: false, chrome: false, render,
  });
}(window.Fam = window.Fam || {}));
