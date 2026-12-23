(function (Fam) {
  'use strict';
  // SC-106 Manage directory (familiar-vscode F-101). Params: sessionId. The directories the session may work in: its own ("Primary"),
  // those added in it (/add-dir, or kept by a move), and permissions.additionalDirectories of the computer's settings. It updates
  // live. Nothing is removed here: the CLI removes a directory in /permissions. Data: sessions-12 folders.kinds.
  const h = Fam.h;
  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);

  const section = (title, paths) => h('section', { class: 'sc106-group', aria: { label: title } },
    h('h3', { class: 'sc106-group__title' }, title),
    paths.length ? h('ul', { class: 'sc106-list' }, paths.map((path) => h('li', null, h('code', { class: 'sc106-path' }, Fam.text.safe(path)))))
      : h('p', { class: 'sc106-none' }, 'None'));

  function render(ctx) {
    const { sessionId } = ctx.params;
    const session = sessionOf(sessionId);
    if (!session) { ctx.close(); return; }
    const groups = h('div', { class: 'sc106-groups' });
    const stale = h('p', { class: 'sc106-stale', role: 'status' });
    const terminal = Fam.ui.button({ label: 'Open Terminal', variant: 'tonal', onClick: () => { ctx.close(); Fam.lib.chat.openTab(sessionId, 'terminal'); } });
    ctx.body.append(h('div', { class: 'sc106' }, stale, groups,
      h('p', { class: 'sc106-note' }, 'To remove a directory, run /permissions in the terminal.'), terminal));
    Fam.lib.chat.agentConfig.read(session.computerId);
    let drawn = '';

    function draw() {
      const live = sessionOf(sessionId);
      if (!live) { ctx.close(); return; }
      const info = Fam.lib.system.connectionInfo(live.computerId);
      stale.textContent = info.writable ? '' : 'Not connected. Shown as last read from ' + Fam.text.safe(info.name) + '.';
      stale.hidden = info.writable;
      const kinds = Fam.lib.sessions.folders.kinds(sessionId);
      const key = JSON.stringify(kinds);
      if (key === drawn) return;
      drawn = key;
      Fam.clear(groups);
      groups.append(section('Primary', kinds.primary ? [kinds.primary] : []), section('Added in this session', kinds.added), section('From settings', kinds.settings));
    }

    ['sessions', 'computers', 'ui.forceState', 'transcripts.' + sessionId, 'ui.agentConfig.' + session.computerId].forEach((path) => ctx.subscribe(path, draw));
    draw();
  }

  Fam.registerScreen('SC-106', {
    title: 'Manage directory',
    module: 'sessions',
    kind: 'sheet',
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'md',
    render,
  });
}(window.Fam = window.Fam || {}));
