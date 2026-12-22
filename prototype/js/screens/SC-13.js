(function (Fam) {
  'use strict';
  /*
   * SC-13 Trust this folder (owner b20-onboard-b). Explains the folder-trust question and hands the answer to the
   * Terminal (SC-16, trust scenario). The question is always answered by the user in the Terminal; this sheet never
   * accepts it. Params: {computerId, path, sessionId?, returnTo?}. Resolves {trusted: boolean} through
   * Fam.ui.open(...).closed once the Terminal reports the answer (bus chat:terminal:dialog-answered, kind trust);
   * Cancel resolves {trusted:false}; dismissing (Esc, scrim) resolves undefined, which callers treat as not trusted.
   * While the Terminal is open the sheet is hidden (data-away; an overlay has no scrim), and shown again if the Terminal closes
   * without an answer, so the Terminal is never covered by a modal.
   */
  const h = Fam.h;
  const FORCE_PATH = 'ui.forceState';
  const OFFLINE_FORCES = Object.freeze(['offline', 'reconnecting']);
  const TERMINAL = 'SC-16';
  const SAMPLE_PATH = '~/labs/kite-cli';
  const ANSWER_EVENT = 'chat:terminal:dialog-answered';
  const COPY = Object.freeze({
    title: 'Trust this folder',
    guide: 'This folder is new to your computer.',
    lead: (path) => ['The computer asks whether you trust ', h('code', { class: 'sc13-path', title: path }, path), '. Answer it in the Terminal; you come back to the chat after.'],
    why: 'The Terminal is where your computer asks this question. Familiar never answers it for you.',
    openTerminal: 'Open Terminal',
    connect: 'Connect',
    waiting: 'Waiting for your answer in the Terminal.',
  });

  function render(ctx, el) {
    const { computerId, sessionId } = ctx.params;
    const path = ctx.params.path || SAMPLE_PATH;
    const computer = () => (Fam.store.get('computers') || []).find((c) => c.id === computerId);
    const isOffline = () => {
      const c = computer();
      return Boolean(computerId) && (!c || c.status !== 'connected' || OFFLINE_FORCES.includes(Fam.store.get(FORCE_PATH)));
    };
    let away = false;

    ctx.setTitle(COPY.title);
    const w = Fam.lib.system.wizard.mount(ctx, el, {
      step: null, title: COPY.title, tone: 'calm', guide: COPY.guide, lead: COPY.lead(Fam.text.safe(path)), why: COPY.why,
      primary: { label: COPY.openTerminal, onClick: () => openTerminal() },
    });
    function paint() {
      w.setPrimary(isOffline()
        ? { label: COPY.connect, disabled: false, onClick: () => Fam.lib.system.connect(computerId) }
        : { label: COPY.openTerminal, disabled: false, onClick: () => openTerminal() });
    }

    function setAway(value) {
      away = value;
      el.dataset.away = String(value);
    }

    const terminalOpen = () => Fam.router.current().stack.some((e) => e.slot === 'support' && e.screen === TERMINAL);

    function openTerminal() {
      Fam.router.setSupport(TERMINAL, { sessionId: sessionId || '', scenario: 'trust', path });
      setAway(true);
      ctx.announce(COPY.waiting, 'polite');
    }

    ctx.subscribe('computers', paint);
    ctx.subscribe(FORCE_PATH, paint);
    ctx.on(ANSWER_EVENT, (e) => {
      if (!away || !e || e.kind !== 'trust') return;
      ctx.close({ trusted: e.accepted === true });
    });
    ctx.on('route:change', () => { if (away && !terminalOpen()) setAway(false); });
    paint();
  }

  Fam.registerScreen('SC-13', {
    title: 'Trust this folder', module: 'chat', kind: 'overlay', size: 'md',
    presentation: { compact: 'fullscreen', medium: 'fullscreen', expanded: 'fullscreen', large: 'fullscreen' }, render,
  });
}(window.Fam = window.Fam || {}));
