(function (Fam) {
  'use strict';
  // SC-37 Computers: list with status chips, "+" to add (SC-02), row menu, selection into SC-38 at expanded widths.
  const h = Fam.h;
  const ui = Fam.ui;
  const RETRY_LOADING_MS = 1000;
  const RETRYING_PATH = 'ui.SC-37.retrying';
  const DOT_PX = 8;
  const FOCUS_ROW = '.fam-row__press';
  const sys = () => Fam.lib.system;

  const sessionsOf = (computerId) => (Fam.store.get('sessions') || []).filter((s) => s.computerId === computerId);

  // {text: '19 sessions', needs: 3}: the "needs you" count is shown apart, at the end of the row.
  function countsOf(computerId) {
    const sessions = sessionsOf(computerId);
    const needs = sessions.filter((s) => Fam.model.stateOf(s) === 'waiting').length;
    return { text: sessions.length ? Fam.format.count(sessions.length, 'session') : 'No sessions', needs };
  }

  // The state word leads line 2 for anything that is not plain connected ("Unreachable · travel.home.arpa · 1 session").
  function stateLine(computer, info, counts) {
    const word = info.status === 'connected' ? sys().routeLabel(info.route) : info.label;
    const stamp = info.status !== 'connected' && info.updatedAt !== undefined ? 'saved ' + Fam.format.time(info.updatedAt) : '';
    return [word, Fam.text.safe((computer.addresses[0] || {}).host || ''), counts.text, stamp].filter(Boolean).join(' · ');
  }

  function selectedComputerId() {
    const entry = Fam.router.current().stack.filter((e) => e.screen === 'SC-38').pop();
    return entry ? entry.params.computerId : null;
  }

  function removeAction(computerId) {
    Fam.ui.open('SC-74', { computerId }).closed.then((result) => {
      if (result && result.removed && selectedComputerId() === computerId) Fam.router.switchDest('computers');
    });
  }

  function rowMenu(computer, info) {
    const connected = info.status === 'connected';
    return [
      { label: 'Edit', icon: 'edit', onClick: () => Fam.router.push('SC-02', { computerId: computer.id }) },
      { label: 'Run check', icon: 'checklist', disabled: !connected, onClick: () => Fam.router.push('SC-07', { computerId: computer.id }) },
      connected
        ? { label: 'Disconnect', icon: 'debug-disconnect', onClick: () => sys().disconnect(computer.id) }
        : { label: 'Connect', icon: 'plug', onClick: () => sys().connect(computer.id) },
      { separator: true },
      { label: 'Remove', icon: 'trash', danger: true, onClick: () => removeAction(computer.id) },
    ];
  }

  function avatar(computer) {
    return h('span', { class: 'sc37-avatar', 'aria-hidden': 'true', dataset: { accent: computer.accent || '' }, text: computer.monogram || Array.from(computer.name)[0] || '?' });
  }

  function computerRow(computer, selectedId) {
    const info = sys().connectionInfo(computer);
    const counts = countsOf(computer.id);
    const li = ui.listRow({
      leading: avatar(computer),
      title: h('span', { class: 'sc37-name' }, h('span', { class: 'sc37-dot', dataset: { tone: info.tone } }, Fam.icon('circle-filled', { size: DOT_PX })), info.name),
      meta: counts.needs ? h('span', { class: 'sc37-needs', text: String(counts.needs), 'aria-hidden': 'true' }) : null,
      subtitle: stateLine(computer, info, counts),
      selected: computer.id === selectedId,
      ariaLabel: info.name + ', ' + info.spoken + ', ' + counts.text + (counts.needs ? ', ' + counts.needs + ' needs you' : ''),
      onClick: () => Fam.router.show('SC-38', { computerId: computer.id }),
      menu: rowMenu(computer, info),
    });
    li.dataset.computerId = computer.id;
    return li;
  }

  function computerList(label, computers, selectedId) {
    return ui.list({ ariaLabel: label, items: computers.map((c) => computerRow(c, selectedId)) });
  }

  // Connected computers first; the state word on each row says why the others are down.
  function listContent(computers, selectedId) {
    const connected = (c) => (sys().connectionInfo(c).status === 'connected' ? 0 : 1);
    const sorted = computers.slice().sort((x, y) => connected(x) - connected(y));
    return [computerList('Computers', sorted, selectedId)];
  }

  function addComputer() {
    Fam.router.push('SC-02', {});
  }

  function emptyView() {
    return ui.emptyState({
      icon: 'server', title: 'No computers yet', text: 'Add a computer to start prompting from your phone.',
      actions: [{ label: 'Add your first computer', variant: 'filled', onClick: addComputer }],
    });
  }

  function errorView(computers, onRetry) {
    const first = computers[0];
    const text = (first ? Fam.text.safe(first.name) : 'Your computers') + ' did not answer. Is it awake and is your VPN on?';
    return ui.emptyState({ icon: 'error', title: 'Could not load computers', text, actions: [{ label: 'Retry', variant: 'filled', onClick: onRetry }] });
  }

  // Which view the list shows: the Force state selector wins, then the transient "retrying", then the data.
  function viewOf(computers) {
    const force = Fam.store.get('ui.forceState') || 'auto';
    if (Fam.store.get(RETRYING_PATH) || force === 'loading') return 'loading';
    if (force === 'error') return 'error';
    if (force === 'empty' || !computers.length) return 'empty';
    return 'content';
  }

  function focusedComputerId(container) {
    const row = document.activeElement && document.activeElement.closest('[data-computer-id]');
    return row && container.contains(row) ? row.dataset.computerId : null;
  }

  Fam.registerScreen('SC-37', {
    title: 'Computers',
    module: 'system',
    slot: 'list',
    dest: 'computers',
    render(ctx) {
      const content = h('div', { class: 'sc37-content' });
      ctx.body.append(sys().connectionBanner(ctx, {}), content);
      ctx.setActions([{ icon: 'add', label: 'Add computer', onClick: addComputer }, {
        icon: 'kebab-vertical', label: 'More',
        menu: [
          { label: 'Settings', icon: 'settings-gear', onClick: () => Fam.router.push('SC-39', {}) },
          { label: 'Setup guide', icon: 'book', onClick: () => Fam.router.go('#/onboarding/welcome') },
          { label: 'Keyboard shortcuts', icon: 'list-unordered', onClick: () => Fam.ui.open('SC-67') },
        ],
      }]);

      function retry() {
        Fam.store.set(RETRYING_PATH, true);
        ctx.after(RETRY_LOADING_MS, () => Fam.store.set(RETRYING_PATH, false));
      }

      function render() {
        const computers = Fam.store.get('computers') || [];
        const keep = focusedComputerId(content);
        const view = viewOf(computers);
        const views = {
          loading: () => [ui.skeleton({ rows: 3, avatar: true })],
          error: () => [errorView(computers, retry)],
          empty: () => [emptyView()],
          content: () => listContent(computers, selectedComputerId()),
        };
        content.replaceChildren(...views[view]());
        if (keep) {
          const row = content.querySelector('[data-computer-id="' + keep + '"] ' + FOCUS_ROW);
          if (row) row.focus({ preventScroll: true });
        }
      }

      render();
      ctx.select((state) => ({
        computers: state.computers, sessions: state.sessions, force: (state.ui || {}).forceState,
        retrying: ((state.ui || {})['SC-37'] || {}).retrying,
      }), render);
      ctx.on('route:change', render);
      ctx.on('clock:minute', render);
    },
  });
}(window.Fam = window.Fam || {}));
