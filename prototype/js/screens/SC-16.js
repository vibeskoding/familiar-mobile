(function (Fam) {
  'use strict';
  // SC-16 Session: Terminal. A fake terminal: ANSI colours, alternate screen, extra keys, bracketed paste, a resize
  // that recomputes columns and rows after a 150 ms debounce, and an outcome when a dialog is answered here.
  // The emulator is Fam.lib.chat.term (chat-06), the fake programs are Fam.lib.chat.pty (chat-07).
  const h = Fam.h;
  const SCREEN = 'SC-16';

  const RESIZE_DEBOUNCE_MS = 150;
  const SIZE_BADGE_MS = 1000;
  const ATTACH_MS = 800;
  const STATUS_MS = 3000;
  const OUTCOME_RETURN_MS = 1500;
  const PROBE_COLS = 100;
  const PROBE_ROWS = 10;
  const MIN_COLS = 20;
  const MAX_COLS = 200;
  const MIN_ROWS = 4;
  const MAX_ROWS = 80;
  const FIT_EPSILON = 1e-6;
  const ZOOM_STEP = 0.125;
  const ZOOM_MIN = -2;
  const ZOOM_MAX = 4;
  const MAX_HELD_WRITES = 1000;
  const FAKE_CLIPBOARD = 'ls -la\necho "hello from the clipboard"\npwd';
  const PASSWORD_PROMPT = /password[^:\n]*:\s*$/i;
  const STORE_PATH = 'ui.' + SCREEN;

  const DEFAULT_FG = 'default-fg';
  const DEFAULT_BG = 'default-bg';

  const NAMED_KEYS = {
    Enter: 'enter', Backspace: 'backspace', Escape: 'esc', ArrowUp: 'up', ArrowDown: 'down', ArrowLeft: 'left',
    ArrowRight: 'right', Home: 'home', End: 'end', PageUp: 'pgup', PageDown: 'pgdn', Delete: 'delete',
  };

  // The key row keeps the keys used all the time and always fits one row without scrolling (8 cells at 360 dp, no icons). The rest
  // lives in the app bar's more menu (MENU_KEYS), so the terminal view shows at most the Back, Terminal and Files icons plus one overflow.
  const EXTRA_KEYS = [
    { id: 'esc', label: 'Esc', name: 'Escape' },
    { id: 'tab', label: 'Tab', name: 'Tab' },
    { id: 'shift-tab', label: '\u21E7Tab', name: 'Shift Tab' },
    { id: 'ctrl', label: 'Ctrl', name: 'Control, applies to the next key', sticky: true },
    { id: 'up', label: '\u2191', name: 'Up arrow' },
    { id: 'down', label: '\u2193', name: 'Down arrow' },
    { id: 'left', label: '\u2190', name: 'Left arrow' },
    { id: 'right', label: '\u2192', name: 'Right arrow' },
  ];
  const MENU_KEYS = [
    { id: 'paste', label: 'Paste', icon: 'paste', paste: true },
    { id: 'pgup', label: 'Page up', icon: 'page-up' },
    { id: 'pgdn', label: 'Page down', icon: 'page-down' },
    { id: 'zoom-in', label: 'Larger text', icon: 'zoom-in', shortcut: 'Ctrl+=', zoom: 1 },
    { id: 'zoom-out', label: 'Smaller text', icon: 'zoom-out', shortcut: 'Ctrl+-', zoom: -1 },
  ];

  const lib = () => Fam.lib.chat;
  const clamp = (v, lo, hi) => Math.max(lo, Math.min(hi, v));
  const plural = (n, noun) => n + ' ' + noun + (n === 1 ? '' : 's');

  // ---- store lookups ---------------------------------------------------------------------------------------------
  const findSession = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id || s.sessionId === id) || null;
  const findComputer = (id) => (Fam.store.get('computers') || []).find((c) => c.id === id) || null;

  function findCard(session, cardId) {
    const cards = Fam.store.get('cards') || [];
    if (cardId) return cards.find((c) => c.id === cardId) || null;
    if (!session) return null;
    return cards.find((c) => (c.sessionId === session.id || c.sessionId === session.sessionId) && c.kind === 'needsTerminal' && c.status === 'pending') || null;
  }

  // ---- mode: which panel the screen shows --------------------------------------------------------------------------
  // 'loading' | 'error' | 'missing' | 'offline' | 'reconnecting' | 'content'. Agent view and a trust prompt for a
  // folder with no session yet (SC-14) are standalone: they belong to a computer, not to a session.
  function modeOf(input) {
    const { session, computer, started, attached, forced, standalone } = input;
    const subject = session || (standalone ? computer : null);
    if (forced === 'loading') return 'loading';
    if (forced === 'error') return subject ? 'error' : 'missing';
    if (!subject) return 'missing';
    if (forced === 'offline') return 'offline';
    if (forced === 'reconnecting') return 'reconnecting';
    if (computer && computer.status === 'reconnecting') return 'reconnecting';
    if (computer && computer.status !== 'connected') return 'offline';
    if (session && !Fam.model.hasProcess(session) && !started) return 'error';
    return attached ? 'content' : 'loading';
  }

  // ---- text rendering: terminal style -> classes -------------------------------------------------------------------
  const styleCache = new WeakMap();

  function colourClass(kind, value) {
    if (typeof value === 'number') return 't-' + kind + '-' + value;
    return null;
  }

  // Resolves inverse by swapping foreground and background (null means the terminal default).
  function styleView(s) {
    let cached = styleCache.get(s);
    if (cached) return cached;
    const fg = s.inverse ? (s.bg === null ? DEFAULT_BG : s.bg) : s.fg;
    const bg = s.inverse ? (s.fg === null ? DEFAULT_FG : s.fg) : s.bg;
    const classes = [
      fg === DEFAULT_BG ? 't-fg-bg' : colourClass('fg', fg),
      bg === DEFAULT_FG ? 't-bg-fg' : colourClass('bg', bg),
      s.bold ? 't-bold' : '', s.dim ? 't-dim' : '', s.italic ? 't-italic' : '', s.underline ? 't-underline' : '', s.strike ? 't-strike' : '',
    ].filter(Boolean).join(' ');
    const inline = [typeof fg === 'string' && fg.indexOf('rgb') === 0 ? 'color:' + fg : '', typeof bg === 'string' && bg.indexOf('rgb') === 0 ? 'background:' + bg : ''].filter(Boolean).join(';');
    cached = { classes, inline };
    styleCache.set(s, cached);
    return cached;
  }

  function runNode(text, s, extraClass) {
    const v = styleView(s);
    return h('span', { class: [v.classes, extraClass].filter(Boolean).join(' ') || null, style: v.inline || null }, text);
  }

  // Children of one rendered line; the cursor cell (when cursorX >= 0) is split out of its run.
  function lineChildren(row, cursorX) {
    const runs = lib().term.rowRuns(row);
    const out = [];
    runs.forEach((run) => {
      const chars = Array.from(run.text);
      const local = cursorX - run.x;
      if (cursorX < 0 || local < 0 || local >= chars.length) { out.push(runNode(run.text, run.s)); return; }
      if (local > 0) out.push(runNode(chars.slice(0, local).join(''), run.s));
      out.push(runNode(chars[local], run.s, 'sc16-cursor'));
      if (local + 1 < chars.length) out.push(runNode(chars.slice(local + 1).join(''), run.s));
    });
    return out;
  }

  // ---- grid: DOM view of the emulator (scrollback appended incrementally, screen rows patched by revision) ---------
  function createGrid(term) {
    const back = h('div', { class: 'sc16-back' });
    const screen = h('div', { class: 'sc16-screen' });
    const scroller = h('div', { class: 'sc16-scroll' }, back, screen);
    let backNodes = [];
    let backFirst = 0;
    let screenNodes = [];

    const newLine = (row, cursorX) => h('div', { class: 'sc16-line' }, lineChildren(row, cursorX));

    function syncScrollback() {
      const sb = term.scrollback();
      const total = sb.start + sb.rows.length;
      while (backNodes.length && backFirst < sb.start) { backNodes.shift().remove(); backFirst += 1; }
      if (!backNodes.length || backFirst + backNodes.length > total) {
        backNodes.forEach((n) => n.remove());
        backNodes = [];
        backFirst = sb.start;
      }
      for (let abs = backFirst + backNodes.length; abs < total; abs += 1) {
        const node = newLine(sb.rows[abs - sb.start], -1);
        back.append(node);
        backNodes.push(node);
      }
      back.hidden = term.altScreen;
    }

    function syncScreen() {
      const lines = term.screen();
      if (screenNodes.length !== lines.length) {
        Fam.clear(screen);
        screenNodes = lines.map(() => ({ el: h('div', { class: 'sc16-line' }), row: null, rev: -1, cx: -2 }));
        screen.append(...screenNodes.map((n) => n.el));
      }
      const cursor = term.cursor();
      lines.forEach((row, y) => {
        const node = screenNodes[y];
        const cx = term.cursorVisible && cursor.y === y ? cursor.x : -1;
        if (node.row === row && node.rev === row.rev && node.cx === cx) return;
        node.el.replaceChildren(...lineChildren(row, cx));
        node.row = row; node.rev = row.rev; node.cx = cx;
      });
    }

    const atBottom = () => scroller.scrollHeight - scroller.scrollTop - scroller.clientHeight <= 1;
    const toBottom = () => { scroller.scrollTop = scroller.scrollHeight; };

    return {
      el: scroller,
      sync() {
        const stick = atBottom();
        syncScrollback();
        syncScreen();
        if (stick) toBottom();
      },
      toBottom,
    };
  }

  // ---- input: keyboard events -> bytes --------------------------------------------------------------------------------
  // Returns the bytes for a keydown, or null when the key is left to the browser (text input, paste, shortcuts).
  function bytesForKey(e, term, ctrlSticky) {
    const pty = lib().pty;
    if (e.metaKey || (e.ctrlKey && e.shiftKey)) return null;
    const named = NAMED_KEYS[e.key] || (e.key === 'Tab' ? (e.shiftKey ? 'shift-tab' : 'tab') : null);
    if (named) return pty.encodeKey(named, term.appCursor);
    if (e.key.length !== 1) return null;
    if (e.ctrlKey || e.altKey) return pty.encodeChar(e.key, { ctrl: e.ctrlKey, alt: e.altKey && !e.ctrlKey });
    return ctrlSticky ? pty.encodeChar(e.key, { ctrl: true }) : null;
  }

  Fam.registerScreen(SCREEN, {
    title: 'Terminal',
    module: 'chat',
    kind: 'pane',
    slot: 'support',
    parent: 'SC-15',
    supportShare: 0.5,
    wide: true,
    render(ctx, el) {
      const { term: Term, pty: Pty } = lib();
      const sessionId = ctx.params.sessionId;
      const agentView = ctx.params.mode === 'agent-view';
      const standalone = agentView || ctx.params.scenario === 'trust';
      const state = { attached: false, ctrlSticky: false, held: [], dirty: false, fitCount: 0, mode: null };
      let term = null;
      let pty = null;
      let grid = null;
      let fitHandle = null;
      let badgeHandle = null;
      let statusHandle = null;
      let passwordActive = false;
      let transientStatus = '';
      let disposed = false;
      let hardwareKeyboard = false;

      // ---- structure
      const hintId = Fam.id('sc16-hint');
      const input = h('textarea', {
        class: 'sc16-input', rows: 1, autocapitalize: 'off', autocomplete: 'off', autocorrect: 'off', spellcheck: 'false',
        'aria-label': 'Terminal input', 'aria-describedby': hintId,
      });
      input.dataset.autofocus = '';
      const hint = h('p', { id: hintId, class: 'fam-sr-only' }, 'Every key goes to the session. Press Control Shift M to leave the terminal.');
      const badge = h('div', { class: 'sc16-badge', 'aria-hidden': 'true', hidden: true });
      const overlay = h('div', { class: 'sc16-overlay', role: 'status', hidden: true }, Fam.icon('loading~spin', { size: 20 }), h('span', null, 'Reconnecting… output paused'));
      const probe = h('div', { class: 'sc16-probe', 'aria-hidden': 'true' }, Array.from({ length: PROBE_ROWS }, () => '0'.repeat(PROBE_COLS)).join('\n'));
      const termWrap = h('div', { class: 'sc16-term', role: 'group', 'aria-label': 'Terminal output', hidden: true }, probe, badge, overlay, input, hint);
      const status = h('p', { class: 'sc16-status', role: 'status', hidden: true });
      const outcome = h('div', { class: 'sc16-outcome' });
      const panel = h('div', { class: 'sc16-panel', hidden: true });
      const topBar = h('div', { class: 'sc16-top' });
      const keys = h('div', { class: 'sc16-keys', role: 'toolbar', 'aria-label': 'Terminal keys' });
      el.dataset.state = 'loading';
      ctx.body.append(topBar, outcome, panel, termWrap, status);
      ctx.dock.append(keys);

      if (ctx.params.auto === '1') {
        topBar.append(Fam.ui.chip({ label: 'Back to chat', icon: 'comment-discussion', onClick: () => Fam.router.closeSupport() }));
      }

      // ---- status line (password mode and transient messages)
      const showingTerm = () => state.mode === 'content' || state.mode === 'reconnecting';

      function renderStatus() {
        const text = passwordActive ? 'Password mode: input hidden, not saved' : transientStatus;
        status.textContent = text;
        status.hidden = !text || !showingTerm();
      }

      function flash(text) {
        transientStatus = text;
        renderStatus();
        ctx.announce(text, 'polite');
        if (statusHandle) statusHandle.cancel();
        statusHandle = ctx.after(STATUS_MS, () => { transientStatus = ''; renderStatus(); });
      }

      function checkPassword() {
        const cursor = term.cursor();
        const line = term.altScreen ? '' : Term.rowText(term.screen()[cursor.y].slice(0, cursor.x + 1));
        const now = PASSWORD_PROMPT.test(line);
        if (now === passwordActive) return;
        passwordActive = now;
        renderStatus();
        if (now) ctx.announce('Password mode: input hidden, not saved', 'assertive');
      }

      // ---- output path: pty -> emulator -> DOM
      const live = () => state.mode === 'content';

      function flushRender() {
        state.dirty = false;
        if (!grid) return;
        grid.sync();
        checkPassword();
      }

      function emit(text) {
        if (state.mode === 'reconnecting') {
          state.held.push(text);
          if (state.held.length > MAX_HELD_WRITES) state.held.shift();
          return;
        }
        term.write(text);
        if (!state.dirty) { state.dirty = true; queueMicrotask(() => { if (!disposed) flushRender(); }); }
      }

      function releaseHeld() {
        const held = state.held;
        state.held = [];
        held.forEach((text) => term.write(text));
        if (held.length) flushRender();
      }

      // ---- fit: columns and rows from the pane size, debounced
      function measure() {
        const glyphW = probe.offsetWidth / PROBE_COLS;
        const lineH = probe.offsetHeight / PROBE_ROWS;
        const scroller = grid.el;
        if (!glyphW || !lineH || !scroller.clientWidth || !scroller.clientHeight) return null;
        return {
          cols: clamp(Math.floor(scroller.clientWidth / glyphW + FIT_EPSILON), MIN_COLS, MAX_COLS),
          rows: clamp(Math.floor(scroller.clientHeight / lineH + FIT_EPSILON), MIN_ROWS, MAX_ROWS),
        };
      }

      function showBadge(size) {
        badge.textContent = size.cols + ' × ' + size.rows;
        badge.hidden = false;
        if (badgeHandle) badgeHandle.cancel();
        badgeHandle = ctx.after(SIZE_BADGE_MS, () => { badge.hidden = true; });
      }

      function applyFit() {
        fitHandle = null;
        if (!term || termWrap.hidden) return;
        const size = measure();
        if (!size || (size.cols === term.cols && size.rows === term.rows)) return;
        term.resize(size.cols, size.rows);
        pty.resize(size.cols, size.rows);
        flushRender();
        if (state.fitCount > 0) showBadge(size);
        state.fitCount += 1;
      }

      // With the simulated clock paused no timer can fire, so the fit is applied at once.
      function scheduleFit() {
        if (!term) return;
        if (fitHandle) fitHandle.cancel();
        if (!Fam.clock.isPlaying()) { applyFit(); return; }
        fitHandle = ctx.after(RESIZE_DEBOUNCE_MS, applyFit);
      }

      // ---- the terminal and its program
      function onDialog(result) {
        const session = findSession(sessionId);
        const card = findCard(session, ctx.params.cardId);
        if (card) {
          Fam.store.patchById('cards', card.id, { status: 'answeredHere', answeredVia: 'terminal', answer: result.label, accepted: result.accepted, answeredAt: Fam.clock.now() });
        }
        Fam.bus.emit('chat:terminal:dialog-answered', {
          sessionId, kind: result.kind, choice: result.accepted ? 'yes' : 'no', label: result.label, index: result.index,
          accepted: result.accepted, cardId: card ? card.id : null,
        });
        showOutcome(result);
      }

      function showOutcome(result) {
        const isTrust = result.kind === 'trust';
        const text = isTrust
          ? (result.accepted ? 'Folder trusted. Going back to the chat.' : 'Folder not trusted. Nothing was started.')
          : 'You chose "' + result.label + '" in this terminal. The session continues.';
        Fam.clear(outcome);
        outcome.append(Fam.ui.banner({
          tone: result.accepted ? 'success' : 'info', title: 'Dialog answered here', text,
          actions: isTrust ? [] : [{ label: 'Back to chat', onClick: () => Fam.router.closeSupport() }],
        }));
        ctx.announce('Dialog answered here. ' + text, 'assertive');
        if (!isTrust) return;
        if (Fam.ui.toast) Fam.ui.toast({ text: result.accepted ? 'Folder trusted' : 'Folder not trusted' });
        ctx.after(OUTCOME_RETURN_MS, () => Fam.router.closeSupport());
      }

      function agentViewItems(computer) {
        const wordOf = (s) => Fam.model.stateLabelOf(s);
        return (Fam.store.get('sessions') || [])
          .filter((s) => computer && s.computerId === computer.id && s.kind === 'background' && !s.archivedAt)
          .map((s) => ({ id: s.id, title: Fam.text.safe(s.title), state: wordOf(s), activity: s.activity || '' }));
      }

      function scenarioOf(session) {
        if (agentView) return 'agent-view';
        if (ctx.params.scenario) return ctx.params.scenario;
        return findCard(session, ctx.params.cardId) ? 'dialog' : 'agent';
      }

      // The computer of the session, or for agent view the requested one (else the first connected one).
      function computerOf(session) {
        if (session) return findComputer(session.computerId);
        if (!standalone) return null;
        return findComputer(ctx.params.computerId) || (Fam.store.get('computers') || []).find((c) => c.status === 'connected') || null;
      }

      function createTerminal() {
        const session = findSession(sessionId);
        term = Term.create({ cols: Term.DEFAULT_COLS, rows: Term.DEFAULT_ROWS });
        grid = createGrid(term);
        termWrap.prepend(grid.el);
        pty = Pty.create({
          scenario: scenarioOf(session), session, computer: computerOf(session),
          card: findCard(session, ctx.params.cardId), path: ctx.params.path, cols: term.cols, rows: term.rows,
          agents: agentView ? agentViewItems(computerOf(session)) : [], onAttach: (id) => Fam.router.replace(SCREEN, { sessionId: id }),
          write: emit, after: (ms, fn) => ctx.after(ms, fn), onDialog,
        });
        observeSize();
        applyFit();
        pty.start();
        flushRender();
      }

      function observeSize() {
        const observer = new ResizeObserver(scheduleFit);
        observer.observe(grid.el);
        ctx.onDispose(() => observer.disconnect());
      }

      // ---- sending keys and paste to the program
      function send(bytes) {
        if (!live() || !bytes) return;
        grid.toBottom();
        pty.input(bytes);
      }

      function sendText(text) {
        if (state.ctrlSticky && text.length === 1) { send(Pty.encodeChar(text, { ctrl: true })); setCtrl(false); return; }
        send(text);
      }

      function pasteText(text) {
        if (!live()) return;
        const clean = Pty.sanitizePaste(text);
        if (!clean) return;
        const bracketed = term.bracketedPaste;
        send(Pty.encodePaste(clean, bracketed));
        const lines = plural(clean.split('\n').length, 'line');
        flash('Pasted ' + lines + (bracketed ? ' as one block (bracketed paste)' : ' line by line (bracketed paste is off)'));
      }

      function setCtrl(on) {
        state.ctrlSticky = on;
        const btn = keys.querySelector('[data-key="ctrl"]');
        if (btn) btn.setAttribute('aria-pressed', String(on));
      }

      function pressExtraKey(def) {
        if (def.paste) { pasteText(FAKE_CLIPBOARD); return; }
        if (def.zoom) { setZoom(zoomStep() + def.zoom); return; }
        if (def.sticky) { setCtrl(!state.ctrlSticky); return; }
        send(Pty.encodeKey(def.id, term.appCursor));
      }

      // ---- font size (Ctrl+= and Ctrl+-)
      const zoomStep = () => ctx.store.get(STORE_PATH + '.zoom') || 0;
      function setZoom(step) {
        const next = clamp(step, ZOOM_MIN, ZOOM_MAX);
        ctx.store.update(STORE_PATH, (cur) => Object.assign({}, cur, { zoom: next }));
      }

      function applyZoom(step) {
        el.style.setProperty('--sc16-zoom', String(1 + step * ZOOM_STEP));
        scheduleFit();
      }

      // ---- keyboard on the hidden input
      // Ctrl+` and the app bar toggle: back to the chat (or just back when there is no session).
      function closeToChat() {
        if (sessionId && lib().toggleView) lib().toggleView(sessionId, 'terminal');
        else if (sessionId) Fam.router.closeSupport();
        else Fam.router.back();
      }

      function leaveTerminal() {
        const first = keys.querySelector('button') || ctx.appbar.querySelector('button');
        if (first) first.focus();
      }

      function onKeyDown(e) {
        if (e.isComposing || !live()) return;
        if (e.ctrlKey && !e.shiftKey && e.key === '`') { e.preventDefault(); closeToChat(); return; }
        if (e.ctrlKey && e.shiftKey && e.key.toLowerCase() === 'm') { e.preventDefault(); leaveTerminal(); return; }
        if (e.ctrlKey && !e.shiftKey && (e.key === '=' || e.key === '+')) { e.preventDefault(); setZoom(zoomStep() + 1); return; }
        if (e.ctrlKey && !e.shiftKey && e.key === '-') { e.preventDefault(); setZoom(zoomStep() - 1); return; }
        if (e.ctrlKey && e.key.toLowerCase() === 'v') return; // the paste event carries the text
        if (e.ctrlKey && e.key.toLowerCase() === 'c' && String(window.getSelection())) return; // copy a selection
        const bytes = bytesForKey(e, term, state.ctrlSticky);
        if (bytes === null) return;
        e.preventDefault();
        if (state.ctrlSticky) setCtrl(false);
        send(bytes);
      }

      function onInput() {
        const text = input.value;
        input.value = '';
        if (text && !input.dataset.composing) sendText(text);
      }

      ctx.listen(input, 'keydown', onKeyDown);
      ctx.listen(input, 'input', (e) => { if (!e.isComposing) onInput(); });
      ctx.listen(input, 'compositionstart', () => { input.dataset.composing = '1'; });
      ctx.listen(input, 'compositionend', () => { delete input.dataset.composing; onInput(); });
      ctx.listen(input, 'paste', (e) => {
        e.preventDefault();
        pasteText(e.clipboardData ? e.clipboardData.getData('text') : '');
      });
      ctx.listen(termWrap, 'pointerup', () => {
        if (live() && !String(window.getSelection())) input.focus({ preventScroll: true });
      });

      // ---- extra keys
      EXTRA_KEYS.forEach((def) => {
        const btn = h('button', { type: 'button', class: 'fam-btn fam-btn--tonal sc16-key', 'aria-label': def.name, on: { click: () => pressExtraKey(def) } }, h('span', { class: 'fam-btn__label' }, def.label));
        btn.dataset.key = def.id;
        if (def.sticky) btn.setAttribute('aria-pressed', 'false');
        keys.append(btn);
      });
      // Keeps focus (and the soft keyboard) where it is when a key is tapped.
      ctx.listen(keys, 'pointerdown', (e) => e.preventDefault());

      // The keys moved out of the row, as items of the app bar's more menu (chat-05 puts them above its own items).
      const menuItems = () => MENU_KEYS.map((def) => ({
        label: def.label, icon: def.icon, shortcut: def.shortcut, disabled: !live(),
        onClick: () => { pressExtraKey(def); if (live()) focusTerminal(); },
      }));

      // ---- panels (loading, error, offline) and the live mode
      function panelFor(mode, session, computer) {
        if (mode === 'loading') return h('p', { class: 'sc16-note', role: 'status' }, 'Attaching to session…');
        if (mode === 'missing') {
          return Fam.ui.emptyState({ icon: 'debug-disconnect', title: 'Could not attach', text: 'This session no longer exists.', actions: [{ label: 'Go to Inbox', onClick: () => Fam.router.switchDest('inbox') }] });
        }
        if (mode === 'error') {
          return Fam.ui.emptyState({
            icon: 'debug-disconnect', title: 'Could not attach', text: 'The session is not running.',
            actions: [{ label: 'Start it', variant: 'filled', onClick: startIt }],
          });
        }
        const name = computer ? computer.name : 'The computer';
        const connect = () => Fam.bus.emit('system:connection:retry', { computerId: computer ? computer.id : null });
        return h('div', { class: 'sc16-note sc16-offline' }, h('p', null, name + ' is offline. No saved output.'), Fam.ui.button({ label: 'Connect', icon: Fam.icons.forAction('Connect') || 'plug', variant: 'text', onClick: connect }));
      }

      function startIt() {
        ctx.store.update('ui.' + SCREEN + '.started', (cur) => Object.assign({}, cur, { [sessionId]: true }));
        state.attached = false;
        ctx.after(ATTACH_MS, () => { state.attached = true; apply(); });
        apply();
      }

      function inputsOf() {
        const session = findSession(sessionId);
        const started = (ctx.store.get('ui.' + SCREEN + '.started') || {})[sessionId];
        return { session, computer: computerOf(session), started, attached: state.attached, forced: ctx.store.get('ui.forceState'), standalone };
      }

      function enterMode(mode) {
        const previous = state.mode;
        state.mode = mode;
        el.dataset.state = mode;
        const showTerm = showingTerm();
        termWrap.hidden = !showTerm;
        overlay.hidden = mode !== 'reconnecting';
        renderStatus();
        keys.hidden = mode !== 'content' || hardwareKeyboard;
        panel.hidden = showTerm;
        if (!showTerm) {
          const { session, computer } = inputsOf();
          Fam.clear(panel);
          panel.append(panelFor(mode, session, computer));
        }
        if (showTerm && !term) createTerminal();
        if (previous === 'reconnecting' && mode === 'content') releaseHeld();
        if (mode === 'content' && ctx.isVisible()) focusTerminal();
        if (mode === 'content') scheduleFit();
      }

      function focusTerminal() {
        const active = document.activeElement;
        if (!active || active === document.body || el.contains(active)) input.focus({ preventScroll: true });
      }

      // With a session the shared session header (chat-05) owns title, subtitle, toggles and the compact pane look.
      // Without one (agent view, or a trust prompt before the session exists) a plain header names the computer.
      function describeBar() {
        const { session, computer } = inputsOf();
        if (session && lib().sessionHeader) {
          if (!state.sharedBar) { state.sharedBar = true; lib().sessionHeader(ctx, { sessionId: session.id, active: 'terminal', menuItems, menuLabel: 'Terminal options' }); }
          return;
        }
        ctx.setTitle('Terminal');
        ctx.setSubtitle([agentView ? 'Agent view' : '', computer ? Fam.text.safe(computer.name) : ''].filter(Boolean).join(' · '));
        ctx.setActions([]);
      }

      function apply() {
        describeBar();
        const mode = modeOf(inputsOf());
        if (mode !== state.mode) enterMode(mode);
      }

      // ---- wiring
      ctx.subscribe(STORE_PATH + '.zoom', (v) => applyZoom(v || 0), { immediate: true });
      ctx.subscribe('ui.hardwareKeyboard', (on) => { hardwareKeyboard = Boolean(on); keys.hidden = state.mode !== 'content' || hardwareKeyboard; }, { immediate: true });
      ctx.subscribe('ui.forceState', apply);
      ctx.subscribe('sessions', apply);
      ctx.subscribe('computers', apply);
      ctx.onLayout(() => scheduleFit());
      ctx.onVisibility((visible) => { if (visible) { scheduleFit(); if (live()) focusTerminal(); } });
      ctx.onDispose(() => { disposed = true; if (pty) pty.dispose(); });

      ctx.after(ATTACH_MS, () => { state.attached = true; apply(); });
      apply();
    },
  });
}(window.Fam = window.Fam || {}));
