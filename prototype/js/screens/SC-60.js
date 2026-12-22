(function (Fam) {
  'use strict';
  // SC-60 Recent output: mirrors familiar-vscode's `familiar.logs`. A read-only view of the last 200 output lines of a
  // background job (fake), ANSI stripped, with Copy and Open in Terminal.
  const h = Fam.h;
  const SCREEN = 'SC-60';
  const LOAD_MS = 600;
  const LINE_COUNT = 200;
  const STALE_AGE_MS = 3 * Fam.MS.minute;

  const findSession = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id || s.sessionId === id) || null;
  const findComputer = (id) => (Fam.store.get('computers') || []).find((c) => c.id === id) || null;

  // 'loading' | 'missing' | 'error' | 'empty' | 'offline' | 'stale' | 'content'
  function modeOf(input) {
    const { session, computer, forced, loaded } = input;
    if (forced === 'loading' || !loaded) return 'loading';
    if (forced === 'error') return 'error';
    if (!session) return 'missing';
    if (forced === 'empty' || !session.jobId) return 'empty';
    if (forced === 'offline' || forced === 'reconnecting' || (computer && computer.status !== 'connected')) return 'offline';
    return forced === 'stale' ? 'stale' : 'content';
  }

  // Clipboard API where allowed, otherwise the selection fallback. Resolves true when the text was copied.
  function copyText(text) {
    const fallback = () => {
      const area = h('textarea', { 'aria-hidden': 'true', readonly: true, style: 'position:fixed;opacity:0' });
      area.value = text;
      document.body.append(area);
      area.select();
      const ok = document.execCommand('copy');
      area.remove();
      return ok;
    };
    if (!navigator.clipboard || !navigator.clipboard.writeText) return Promise.resolve(fallback());
    return navigator.clipboard.writeText(text).then(() => true, () => fallback());
  }

  Fam.registerScreen(SCREEN, {
    title: 'Recent output',
    module: 'chat',
    kind: 'pane',
    slot: 'support',
    parent: 'SC-15',
    wide: true,
    render(ctx, el) {
      const sessionId = ctx.params.sessionId;
      const state = { loaded: false, loadedAt: 0, lines: [], text: '', mode: null };
      let loadHandle = null;
      let currentLog = null;

      const inputs = () => {
        const session = findSession(sessionId);
        return { session, computer: session ? findComputer(session.computerId) : null, forced: ctx.store.get('ui.forceState'), loaded: state.loaded };
      };

      // ---- data: generated once per load; offline shows the cached copy as of the session's last activity
      function fill() {
        const { session, computer, forced } = inputs();
        const cached = forced === 'offline' || forced === 'reconnecting' || Boolean(computer && computer.status !== 'connected');
        const end = cached && session ? session.lastActivity : Fam.clock.now() - (forced === 'stale' ? STALE_AGE_MS : 0);
        state.loadedAt = end;
        state.lines = Fam.lib.chat.pty.jobOutput(sessionId, LINE_COUNT, end).map((line) => Fam.text.safe(Fam.lib.chat.term.stripAnsi(line)));
        state.text = state.lines.join('\n');
      }

      function load() {
        state.loaded = false;
        if (loadHandle) loadHandle.cancel();
        loadHandle = ctx.after(LOAD_MS, () => { fill(); state.loaded = true; apply(); });
        apply();
      }

      // ---- actions
      function copy() {
        copyText(state.text).then((ok) => {
          const text = ok ? 'Copied ' + Fam.format.count(state.lines.length, 'line') : 'Could not copy';
          if (Fam.ui.toast) Fam.ui.toast({ text, tone: ok ? undefined : 'error' });
          ctx.announce(text, 'polite');
        });
      }

      const openTerminal = () => Fam.router.setSupport('SC-16', { sessionId });

      // ---- views
      function logView() {
        return h('pre', { class: 'sc60-log', tabindex: '0', role: 'region', 'aria-label': 'Recent output, last ' + state.lines.length + ' lines' }, state.text);
      }

      function stampBanner(mode, computer) {
        if (mode === 'offline') {
          const name = computer ? computer.name : 'The computer';
          return Fam.ui.banner({ tone: 'warning', title: 'Offline', text: 'Showing saved output from ' + Fam.format.age(state.loadedAt) + '. Opening the terminal needs a connection to ' + name + '.' });
        }
        if (mode === 'stale') {
          return h('p', { class: 'sc60-stamp is-stale', role: 'status' }, 'Updated ' + Fam.format.age(state.loadedAt));
        }
        return null;
      }

      function panelFor(mode) {
        if (mode === 'loading') return h('p', { class: 'sc60-note', role: 'status' }, 'Loading output…');
        if (mode === 'missing') return Fam.ui.emptyState({ icon: 'output', title: 'No output', text: 'This session no longer exists.', actions: [{ label: 'Go to Inbox', onClick: () => Fam.router.switchDest('inbox') }] });
        if (mode === 'error') {
          return Fam.ui.emptyState({
            icon: 'error', title: 'Could not read the output', text: 'The computer did not return the output. Try again, or look at it in the terminal.',
            actions: [{ label: 'Retry', variant: 'filled', onClick: load }, { label: 'Open in Terminal', onClick: openTerminal }],
          });
        }
        return Fam.ui.emptyState({ icon: 'output', title: 'No output yet', text: 'Output appears here once the job has printed something.' });
      }

      function buildActions(mode, session) {
        Fam.clear(ctx.dock);
        if (mode !== 'content' && mode !== 'stale' && mode !== 'offline') return;
        ctx.dock.append(h('div', { class: 'sc60-actions' },
          Fam.ui.button({ label: 'Copy', icon: 'copy', variant: 'tonal', onClick: copy }),
          Fam.ui.button({ label: 'Open in Terminal', icon: 'terminal', variant: 'filled', disabled: mode === 'offline' || !session, onClick: openTerminal })));
      }

      // The newest line is at the bottom. A hidden pane has no layout, so it is scrolled again when it is shown.
      function scrollToLatest() {
        if (currentLog) currentLog.scrollTop = currentLog.scrollHeight;
      }

      function enter(mode) {
        state.mode = mode;
        currentLog = null;
        el.dataset.state = mode;
        const { session, computer } = inputs();
        Fam.clear(ctx.body);
        const root = h('div', { class: 'sc60' });
        ctx.body.append(root);
        if (mode === 'content' || mode === 'stale' || mode === 'offline') {
          const stamp = stampBanner(mode, computer);
          if (stamp) root.append(stamp);
          currentLog = logView();
          root.append(currentLog);
          scrollToLatest();
        } else {
          const panel = panelFor(mode);
          root.append(panel);
        }
        buildActions(mode, session);
      }

      function describe(mode, session) {
        const stamp = state.loaded && (mode === 'content' || mode === 'stale' || mode === 'offline') ? 'Updated ' + Fam.format.time(state.loadedAt) : '';
        const roomy = Fam.layout.get().width >= Fam.config.breakpoints.medium;
        ctx.setSubtitle(roomy ? [session ? Fam.text.safe(session.title) : '', stamp].filter(Boolean).join(' · ') : '');
      }

      function apply() {
        const mode = modeOf(inputs());
        describe(mode, inputs().session);
        if (mode !== state.mode) enter(mode);
      }

      ctx.setActions([{ icon: 'refresh', label: 'Refresh', onClick: load }]);
      ctx.subscribe('ui.forceState', () => { state.mode = null; if (state.loaded) fill(); apply(); });
      ctx.subscribe('sessions', apply);
      ctx.subscribe('computers', () => { if (state.loaded) fill(); state.mode = null; apply(); });
      ctx.onVisibility((visible) => { if (visible) scrollToLatest(); });
      ctx.onLayout(apply);
      load();
    },
  });
}(window.Fam = window.Fam || {}));
