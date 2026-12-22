(function (Fam) {
  'use strict';
  const h = Fam.h;
  const MAX_LISTED_WORKING = 3;

  const S = () => Fam.lib.sessions;
  const sessionsOf = (ids) => ids.map((id) => (Fam.store.get('sessions') || []).find((s) => s.id === id)).filter(Boolean);
  const titleOf = (s) => Fam.text.safe(S().labelOf(s));
  const quoted = (s) => '"' + titleOf(s) + '"';
  const isWorking = (s) => Fam.model.stateOf(s) === 'working';
  const lowerFirst = (text) => text.charAt(0).toLowerCase() + text.slice(1);

  /** "atlas-api" when all sessions share one project, else "3 folders". */
  function placeOf(sessions) {
    const names = new Set(sessions.map((s) => {
      const project = S().projectOf(s);
      return project ? project.alias || Fam.path.basename(project.path) : Fam.path.basename(s.cwd || '');
    }));
    return names.size === 1 ? Fam.text.safe(Array.from(names)[0]) : Fam.format.count(names.size, 'folder');
  }

  function workingList(working) {
    const shown = working.slice(0, MAX_LISTED_WORKING).map((s) => titleOf(s) + (s.activity ? ' (' + lowerFirst(Fam.text.safe(s.activity)) + ')' : ''));
    const rest = working.length - shown.length;
    return shown.join(', ') + (rest > 0 ? ' and ' + rest + ' more' : '');
  }

  function killAllText(sessions) {
    const working = sessions.filter(isWorking);
    if (!working.length) return 'Their processes end now; the conversations are kept.';
    return working.length + ' of them ' + (working.length === 1 ? 'is' : 'are') + ' working: ' + workingList(working) + '.';
  }

  /** Dialog copy per mode (SPEC SC-58). */
  function copyFor(mode, sessions) {
    if (mode === 'kill-all') {
      return { title: 'Kill ' + Fam.format.count(sessions.length, 'session') + ' in ' + placeOf(sessions) + '?', text: killAllText(sessions), confirm: 'Kill ' + Fam.format.count(sessions.length, 'session') };
    }
    if (mode === 'end') {
      return { title: 'End ' + quoted(sessions[0]) + '?', text: 'The session stops. Interrupt only stops the current turn.', confirm: 'End session' };
    }
    return { title: 'Kill ' + quoted(sessions[0]) + '?', text: 'Its process ends now; the conversation is kept.', confirm: 'Kill' };
  }

  Fam.registerScreen('SC-58', {
    title: (params) => (params && params.mode === 'end' ? 'End session' : 'Kill'),
    module: 'sessions',
    kind: 'sheet',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'sm',
    render(ctx) {
      const ids = String(ctx.params.sessionIds || '').split(',').filter(Boolean);
      const sessions = sessionsOf(ids);
      if (!sessions.length) {
        // Nothing to decide: a snackbar, not a sheet.
        Fam.lib.system.snackbar.show({ text: 'These sessions are no longer available.', tone: 'warning' });
        Promise.resolve().then(() => ctx.close(false));
        return;
      }
      const copy = copyFor(ctx.params.mode, sessions);
      ctx.setTitle(copy.title);
      ctx.body.append(h('p', { class: 'sc58-text' }, copy.text));
      // Cancel first and focused: the destructive button is never the default (SC-58).
      ctx.dock.append(
        h('div', { class: 'sc58-actions' },
          Fam.ui.button({ label: 'Cancel', variant: 'text', autofocus: true, onClick: () => ctx.close(false) }),
          Fam.ui.button({ label: copy.confirm, variant: 'danger', onClick: () => ctx.close(true) })));
    },
  });
}(window.Fam = window.Fam || {}));
