(function (Fam) {
  'use strict';
  // SC-40 Update available / What's new, and script IS-10 (download, verify, one tap).
  // Stage lives in the store at update.stage (idle | available | downloading | verifying | ready | deferred |
  // installing | installed | failed | tampered) with update.percent, so Settings and the notification see the same state.
  const h = Fam.h;
  const ui = Fam.ui;

  const SECURITY_VERSION = '0.4.2-security';
  const DOWNLOAD_STEPS = 10;
  const PERCENT_STEP = 10;
  const PERCENT_FULL = 100;
  const DOWNLOAD_START_MS = 1000;
  const DOWNLOAD_STEP_MS = 400;
  const FAIL_AT_MS = 2600;
  const VERIFY_AT_MS = 5200;
  const READY_AT_MS = 6200;
  const RESTART_MS = 1500;
  const SHEET = { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' };
  const BUSY_STAGES = Object.freeze(['available', 'downloading', 'verifying', 'ready']);
  const SHADE_KEY = 'update';

  const TEXT = Object.freeze({
    tampered: 'Signature did not match. The update was deleted; your version is unchanged.',
    failed: 'Download failed. Retry',
    deferred: 'Waiting: a card needs your answer',
    installing: 'Sessions on your computers keep running. Notifications pause for a few seconds.',
    ready: 'Installs when you are not using the app, or now.',
    otherUpdater: 'Updates also come from a store on this phone. Choose one.',
    security: 'This is a security update and cannot be skipped.',
  });

  const update = () => Fam.store.get('update') || {};
  const stageOf = () => update().stage || 'idle';
  const setStage = (stage, extra) => Fam.store.patch('update', Object.assign({ stage }, extra));

  // The release on offer: the panel's "Security update" toggle swaps in the security variant (SPEC F.9).
  function release() {
    const u = update();
    const security = Fam.store.get('ui.securityUpdate') === true || u.securityFlagged === true;
    return {
      version: Fam.store.get('ui.securityUpdate') === true ? SECURITY_VERSION : u.available,
      current: u.current,
      sizeBytes: u.sizeBytes,
      notes: u.notes || [],
      security,
      channel: u.channel || 'stable',
      otherUpdater: u.otherUpdater === true,
    };
  }

  // Release channel rule (DEC-66): `pre` manifests are accepted only while "Receive pre-releases" is on.
  function channelAccepted(rel) {
    return rel.channel === 'stable' || (rel.channel === 'pre' && Fam.store.get('settings.updatePreReleases') === true);
  }

  const cardPending = () => (Fam.store.get('cards') || []).some((c) => c.status === 'pending');
  const clearShade = () => Fam.notify.list().filter((n) => n.key === SHADE_KEY).forEach((n) => Fam.notify.cancel(n.id));

  // ---- Flow (shared by the script and the buttons) ---------------------------------------------------------------------
  const whileStage = (stage, fn) => () => { if (stageOf() === stage) fn(); };

  // schedule(ms, fn) runs fn `ms` after the download starts. variant: 'ok' | 'tampered' | 'fails'.
  function planDownload(schedule, variant, version) {
    for (let i = 0; i <= DOWNLOAD_STEPS; i += 1) {
      schedule(i * DOWNLOAD_STEP_MS, whileStage('downloading', () => setStage('downloading', { percent: i * PERCENT_STEP })));
    }
    if (variant === 'fails') schedule(FAIL_AT_MS - DOWNLOAD_START_MS, whileStage('downloading', () => setStage('failed')));
    schedule(VERIFY_AT_MS - DOWNLOAD_START_MS, whileStage('downloading', () => setStage(variant === 'tampered' ? 'tampered' : 'verifying')));
    schedule(READY_AT_MS - DOWNLOAD_START_MS, whileStage('verifying', () => {
      setStage('ready');
      Fam.notify.post('SC-48', { version });
    }));
  }

  function startDownload(variant) {
    setStage('downloading', { percent: 0 });
    planDownload((ms, fn) => Fam.clock.after(ms, fn), variant, release().version);
  }

  function finishInstall(version) {
    clearShade();
    Fam.store.patch('update', { current: version, available: null, stage: 'installed', percent: 0 });
  }

  function beginInstall() {
    const version = release().version;
    setStage('installing');
    Fam.clock.after(RESTART_MS, whileStage('installing', () => finishInstall(version)));
  }

  // US-077 / UX R-11: never install while a card waits for an answer; continue once the last one is answered.
  function installWhenNoCard() {
    const off = Fam.store.subscribe('cards', () => {
      if (stageOf() !== 'deferred') { off(); return; }
      if (cardPending()) return;
      off();
      beginInstall();
    });
  }

  function installNow() {
    if (Fam.store.get('app.installPermission') === false) { ui.open('SC-41'); return; }
    if (cardPending()) { setStage('deferred'); installWhenNoCard(); return; }
    beginInstall();
  }

  // The flow shows its progress where the owner can follow it, unless the update sheet or its permission step is open.
  function ensureSheetOpen() {
    const top = ui.topOverlay();
    if (top && (top.screen === 'SC-40' || top.screen === 'SC-41')) return;
    ui.open('SC-40');
  }

  function registerFlow(id, title, description, variant) {
    Fam.scripts.register(id, {
      title,
      description,
      run(api) {
        const rel = release();
        if (!channelAccepted(rel)) {
          setStage('idle', { percent: 0 });
          api.say('Ignored: the ' + rel.channel + ' channel needs "Receive pre-releases" turned on.');
          return;
        }
        setStage('available', { percent: 0 });
        api.say('The check found ' + rel.version + '.');
        api.at(DOWNLOAD_START_MS, () => {
          setStage('downloading', { percent: 0 });
          ensureSheetOpen();
          // api.at counts from now, and we are already at the download start.
          planDownload((ms, fn) => api.at(ms, fn), variant, rel.version);
        });
      },
    });
  }

  registerFlow('IS-10', 'Update: one tap', 'Version 0.4.1 downloads in 10 % steps, is verified and becomes ready with one tap.', 'ok');
  registerFlow('IS-10t', 'Update: tampered download', 'The signature check fails; the update is deleted.', 'tampered');
  registerFlow('IS-10f', 'Update: download fails', 'The download fails at 3 s; Retry restarts it.', 'fails');

  // ---- Views ---------------------------------------------------------------------------------------------------------------
  const notesList = (notes) => h('ul', { class: 'sc40-notes' }, notes.map((n) => h('li', { text: n })));
  const para = (text, cls) => h('p', { class: cls || 'sc40-text', text });

  const BUTTON_ICONS = Object.freeze({ 'Download now': 'download', 'Install now': 'package', Later: 'clockface', Done: 'check', Retry: 'refresh' });

  function button(label, variant, onClick, autofocus) {
    return ui.button({ label, icon: BUTTON_ICONS[label], variant, onClick, autofocus });
  }

  function availableView(rel, api) {
    return {
      title: 'Update available',
      body: [
        rel.otherUpdater ? ui.banner({ tone: 'warning', title: TEXT.otherUpdater }) : null,
        para('Version ' + Fam.text.safe(rel.version) + ' is available · ' + Fam.format.bytes(rel.sizeBytes)),
        rel.security ? para(TEXT.security, 'sc40-note') : null,
        notesList(rel.notes),
      ],
      actions: [rel.security ? null : button('Later', 'text', api.close), button('Download now', 'filled', () => startDownload('ok'), true)],
    };
  }

  function downloadingView() {
    const percent = update().percent || 0;
    return {
      title: 'Downloading update',
      body: [ui.progress({ value: percent / PERCENT_FULL, label: 'Download progress' }), para(percent + ' %')],
      actions: [],
    };
  }

  const verifyingView = () => ({ title: 'Verifying', body: [ui.progress({ label: 'Verifying the update' }), para('Checking signature…')], actions: [] });

  function readyView(rel, api) {
    return {
      title: 'Update ready',
      body: [para(TEXT.ready)],
      actions: [rel.security ? null : button('Later', 'text', api.close), button('Install now', 'filled', installNow, true)],
    };
  }

  const deferredView = (rel, api) => ({
    title: 'Update waiting',
    body: [ui.banner({ tone: 'info', title: TEXT.deferred }), para('It installs after you answer.')],
    actions: [button('Done', 'filled', api.close, true)],
  });

  const installingView = () => ({
    title: 'Installing',
    body: [ui.progress({ label: 'Installing the update' }), para(TEXT.installing)],
    actions: [],
  });

  function installedView(rel, api) {
    return {
      title: 'What\'s new in ' + Fam.text.safe(rel.current),
      body: [notesList(rel.notes)],
      actions: [button('Done', 'filled', api.close, true)],
    };
  }

  const failedView = () => ({
    title: 'Download failed',
    body: [ui.banner({ tone: 'error', title: TEXT.failed })],
    actions: [button('Retry', 'filled', () => startDownload('ok'), true)],
  });

  function tamperedView(rel, api) {
    return {
      title: 'Update deleted',
      body: [ui.banner({ tone: 'error', title: TEXT.tampered })],
      actions: [button('Done', 'filled', () => { setStage('idle'); api.close(); }, true)],
    };
  }

  const idleView = (rel, api) => ({
    title: 'Familiar is up to date',
    body: [para('Version ' + Fam.text.safe(rel.current))],
    actions: [button('Done', 'filled', api.close, true)],
  });

  // Opened from Settings with {view: 'whatsNew'}: the release notes, whatever the update stage.
  const whatsNewView = (rel, api) => ({
    title: 'What\'s new in ' + Fam.text.safe(rel.version || rel.current),
    body: [notesList(rel.notes)],
    actions: [button('Done', 'filled', api.close, true)],
  });

  const VIEWS = Object.freeze({
    idle: idleView, available: availableView, downloading: downloadingView, verifying: verifyingView, ready: readyView,
    deferred: deferredView, installing: installingView, installed: installedView, failed: failedView, tampered: tamperedView,
  });

  const ANNOUNCE = Object.freeze({ verifying: 'Checking signature', ready: 'Update ready', failed: TEXT.failed, tampered: TEXT.tampered, deferred: TEXT.deferred });

  Fam.registerScreen('SC-40', {
    title: 'Update',
    module: 'system',
    kind: 'sheet',
    presentation: SHEET,
    size: 'md',
    render(ctx) {
      const api = { close: () => ctx.close() };
      let lastStage = null;

      function render() {
        const known = VIEWS[stageOf()] ? stageOf() : 'idle';
        // An idle flow with a newer release on the server is an available update, not "up to date".
        const rel = release();
        const pending = known === 'idle' && ctx.params.view !== 'whatsNew' && Boolean(rel.version) && rel.version !== rel.current;
        const stage = pending ? 'available' : known;
        const view = (ctx.params.view === 'whatsNew' && stage === 'idle' ? whatsNewView : VIEWS[stage])(release(), api);
        ctx.setTitle(view.title);
        ctx.body.replaceChildren(h('div', { class: 'sc40-body' }, view.body.filter(Boolean)));
        ctx.dock.replaceChildren(h('div', { class: 'sc40-actions' }, view.actions.filter(Boolean)));
        if (stage !== lastStage) {
          if (ANNOUNCE[stage]) ctx.announce(ANNOUNCE[stage], 'polite');
          Fam.a11y.focusFirst(ctx.dock);
          lastStage = stage;
        }
      }

      render();
      if (BUSY_STAGES.indexOf(stageOf()) >= 0 && Fam.store.get('app.installPermission') === false) Promise.resolve().then(() => ui.open('SC-41'));
      ctx.select((state) => ({ update: state.update, security: (state.ui || {}).securityUpdate }), render);
      ctx.onDispose(() => { if (stageOf() === 'installed') setStage('idle'); });
    },
  });
}(window.Fam = window.Fam || {}));
