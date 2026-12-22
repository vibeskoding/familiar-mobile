(function (Fam) {
  'use strict';
  /*
   * SC-09 Sessions (owner b03-inbox; R1 redesign: one blended list, no Inbox/Background/Archived tabs). The pane IS
   * the sidebar: it mounts b01's Fam.lib.sessions.sidebar once (the component follows the shell's data-sidebar-mode)
   * and owns what surrounds the list: the connection banner (system-03), the stale-feed strip, the catch-up and alerts-off banners, pull to refresh, the loading, empty and error
   * panels, and the main-area hero (sessions-11). Pure logic: Fam.lib.sessions.inboxView (sessions-04).
   */
  const h = Fam.h;
  const FORCE_PATH = 'ui.forceState';
  const REFRESH_MS = 1200;
  const SKELETON_ROWS = 5;
  const ALERTS_DISMISSED_PATH = 'ui.SC-09.alertsDismissedAt';
  const ALLOWED_PATH = 'app.notificationsAllowed';
  const HOME_VARIANT = 'home';
  const PANEL_VIEWS = ['loading', 'error', 'empty'];

  // Offline and reconnecting are told by the connection banner (system-03); the strip is only for a lagging feed.
  const STATUS_TEXT = Object.freeze({
    stale: { icon: 'history', text: 'May be out of date', refresh: true },
  });
  const COPY = Object.freeze({
    emptyTitle: 'No sessions yet',
    emptyText: 'Start a session on one of your computers and it shows up here.',
    emptyAction: 'Start a session',
    alertsOff: 'Alerts are off',
    alertsOffDetail: 'You will not be told when a session needs you.',
    turnOn: 'Turn on',
    errorTitle: 'Could not load your sessions',
    errorText: 'The computer did not answer in time. Check that it is on and on the same network, then try again.',
    errorAction: 'Retry',
    refreshFailed: 'Could not refresh. Check the connection and try again.',
    refreshed: 'Sessions updated',
  });

  const sessionsLib = () => Fam.lib.sessions;
  const view = () => sessionsLib().inboxView;

  // ---- Data -----------------------------------------------------------------------------------------------------
  // Oldest update time among connected computers whose feed lags (IS-04, system-03 connectionInfo), else null.
  function oldestStaleUpdate(computers) {
    const infos = computers
      .filter((c) => c.status === 'connected')
      .map((c) => Fam.lib.system.connectionInfo(c.id))
      .filter((info) => info.stale);
    return infos.length ? Math.min(...infos.map((info) => info.updatedAt)) : null;
  }

  function derive() {
    const V = view();
    const get = (path) => Fam.store.get(path);
    const computers = get('computers') || [];
    const now = Fam.clock.now();
    const staleSince = oldestStaleUpdate(computers);
    const viewState = V.resolveViewState({
      force: get(FORCE_PATH) || 'auto', computers, sessionCount: (get('sessions') || []).length, staleSince,
    });
    const feedTs = V.feedTimestamp({ feedUpdatedAt: get('feed.updatedAt'), computers, now });
    const ts = viewState !== 'stale' ? feedTs : (staleSince === null ? V.staleDemoTs(now) : staleSince);
    return { viewState, readOnly: V.isReadOnly(viewState), stamp: V.feedStamp({ viewState, ts, now }) };
  }

  // New session on the first connected computer: into its current (or first) project; on a computer without any
  // project (fresh onboarding) the folder picker at its home folder, which continues into SC-14.
  function startSession() {
    const computer = (Fam.store.get('computers') || []).find((c) => c.status === 'connected');
    if (!computer) { Fam.router.show('SC-10'); return; }
    const first = (Fam.store.get('projects') || []).find((p) => p.computerId === computer.id);
    const projectId = computer.currentProjectId || (first && first.id);
    if (projectId) Fam.router.go(Fam.router.link('SC-14', { projectId }));
    else Fam.router.push('SC-12', { computerId: computer.id, mode: 'pick' });
  }

  function openReview(session) {
    const target = view().reviewTargetOf(session, Fam.store.get('cards') || []);
    Fam.router.go(Fam.router.link(target.screen, target.params));
  }

  // ---- Small views ----------------------------------------------------------------------------------------------
  function buildStatus() {
    const el = h('div', { class: 'sc09-status', hidden: true });
    function update(derived, onRefresh) {
      const spec = STATUS_TEXT[derived.viewState];
      el.hidden = !spec;
      Fam.clear(el);
      if (!spec) return;
      el.dataset.tone = derived.stamp.stale ? 'stale' : 'info';
      el.append(Fam.icon(spec.icon, { size: 16 }), h('p', { class: 'sc09-status__text' }, spec.text + ' · ' + derived.stamp.text));
      if (spec.refresh) el.append(Fam.ui.iconButton({ icon: 'refresh', label: 'Refresh', size: 16, onClick: onRefresh }));
    }
    return { el, update };
  }

  function panelFor(kind, handlers) {
    const builders = {
      loading: () => Fam.ui.skeleton({ rows: SKELETON_ROWS, avatar: true }),
      error: () => Fam.ui.emptyState({ icon: 'error', title: COPY.errorTitle, text: COPY.errorText,
        actions: [{ label: COPY.errorAction, variant: 'filled', onClick: handlers.refresh }] }),
      empty: () => Fam.ui.emptyState({ icon: 'inbox', title: COPY.emptyTitle, text: COPY.emptyText,
        actions: [{ label: COPY.emptyAction, variant: 'filled', onClick: startSession }] }),
    };
    return builders[kind]();
  }

  // ---- The screen -----------------------------------------------------------------------------------------------
  function render(ctx, el) {
    const sessionsApi = sessionsLib();
    const states = { view: 'content' };
    let derived = derive();
    let refreshTimer = null;
    let panelKind = null;
    let skeletonTimer = null;
    let alertsTimer = null;

    // ---- Refresh (simulated) ----
    function refresh() {
      if (refreshTimer) return;
      ptr.setRefreshing(true);
      ctx.announce('Refreshing', 'polite');
      refreshTimer = ctx.after(REFRESH_MS, () => {
        refreshTimer = null;
        ptr.setRefreshing(false);
        if (derive().readOnly || derived.viewState === 'error') {
          Fam.ui.toast({ text: COPY.refreshFailed, tone: 'error' });
          return;
        }
        Fam.store.set('feed.updatedAt', Fam.clock.now());
        ctx.announce(COPY.refreshed, 'polite');
      });
    }

    // ---- Chrome ----
    const status = buildStatus();
    const banners = Fam.lib.system.bannerStack({ clock: ctx });
    const panelHost = h('div', { class: 'sc09-panel', hidden: true });
    const host = h('div', { class: 'sc09-host' });
    ctx.body.append(panelHost, host);

    // ---- Sidebar: one instance; it follows the shell's data-sidebar-mode itself, its state lives in ui.sessions ----
    const sidebar = sessionsApi.sidebar.mount(ctx, host, {
      variant: HOME_VARIANT,
      onRefresh: refresh,
      states,
      onNewSession: startSession,
      onReview: openReview,
      onMenu: (session, rowEl) => sessionsApi.actions.openSessionMenu(session, { anchor: rowEl, section: 'inbox' }),
      rowOptions: (session) => (Fam.model.stateOf(session) === 'waiting'
        ? { ask: view().askFor(session, Fam.store.get('cards') || []) } : {}),
      onComputers: () => Fam.router.show('SC-37'),
      onSettings: () => Fam.router.show('SC-39'),
      onClose: () => Fam.shell.sidebar.closeDrawer(),
    });
    const ptr = sessionsApi.pullToRefresh(ctx, sidebar.scroller, {
      indicatorClass: 'sc09-ptr', isEnabled: () => el.dataset.sidebarMode === HOME_VARIANT, onRefresh: refresh,
    });
    ctx.setScroller(sidebar.scroller);
    sidebar.noticeHost.append(ptr.indicator, Fam.lib.system.connectionBanner(ctx, {}), status.el, banners.el);

    // ---- Panels (loading, empty, error replace the list) ----
    // The loading skeleton appears only after Fam.config.skeletonDelayMs (nothing before, CAC-STATES).
    function renderPanel(kind) {
      if (kind === panelKind) return;
      panelKind = kind;
      if (skeletonTimer) { skeletonTimer.cancel(); skeletonTimer = null; }
      Fam.clear(panelHost);
      panelHost.hidden = kind === null;
      host.hidden = kind !== null;
      if (kind === 'loading') {
        skeletonTimer = ctx.after(Fam.config.skeletonDelayMs, () => { skeletonTimer = null; panelHost.append(panelFor(kind, { refresh })); });
      } else if (kind !== null) {
        panelHost.append(panelFor(kind, { refresh }));
      }
    }

    // ---- Banners: Fam.lib.system.bannerStack shows one, the rest sit behind a "+N" chip ----
    function alertsOffSpec() {
      return {
        key: 'alerts-off',
        tone: 'warning',
        title: COPY.alertsOff,
        text: COPY.alertsOffDetail,
        actions: [{ label: COPY.turnOn, onClick: () => Fam.ui.open('SC-42') }],
        dismissible: true,
        onDismiss: () => Fam.store.set(ALERTS_DISMISSED_PATH, Fam.clock.now()),
      };
    }

    // The dismissed alerts banner comes back after ALERTS_HIDDEN_AFTER_DISMISS_MS of simulated time.
    function scheduleAlertsReturn(dismissedAt) {
      if (alertsTimer) alertsTimer.cancel();
      const remaining = Number.isFinite(dismissedAt) ? dismissedAt + view().ALERTS_HIDDEN_AFTER_DISMISS_MS - Fam.clock.now() : 0;
      alertsTimer = remaining > 0 ? ctx.after(remaining, syncBanners) : null;
    }

    function syncBanners() {
      const catchUp = sessionsApi.catchUp;
      const latest = catchUp.latestSummary(Fam.store.get(catchUp.SUMMARIES_PATH));
      const alertsOff = view().alertsBannerVisible({
        allowed: Fam.store.get(ALLOWED_PATH), dismissedAt: Fam.store.get(ALERTS_DISMISSED_PATH), now: Fam.clock.now(),
      });
      scheduleAlertsReturn(Fam.store.get(ALERTS_DISMISSED_PATH));
      banners.set([latest ? catchUp.bannerSpec(latest) : null, alertsOff ? alertsOffSpec() : null].filter(Boolean));
    }

    // ---- Update loop ----
    function update() {
      derived = derive();
      states.view = derived.viewState;
      status.update(derived, refresh);
      renderPanel(PANEL_VIEWS.includes(derived.viewState) ? derived.viewState : null);
    }

    ['sessions', 'computers', 'feed', FORCE_PATH].forEach((path) => ctx.subscribe(path, update));
    [sessionsApi.catchUp.SUMMARIES_PATH, ALLOWED_PATH, ALERTS_DISMISSED_PATH].forEach((path) => ctx.subscribe(path, syncBanners));

    // The hero lives in the main pane, so it is mounted into the shell's host and removed with this screen.
    const hero = sessionsApi.hero(ctx);
    Fam.shell.mainEmptyHost().append(hero);
    ctx.onDispose(() => hero.remove());

    update();
    syncBanners();
  }

  Fam.registerScreen('SC-09', {
    title: 'Sessions', module: 'sessions', kind: 'pane', dest: 'inbox', slot: 'list', chrome: false, render,
  });
}(window.Fam = window.Fam || {}));
