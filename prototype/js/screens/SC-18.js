/*
 * SC-18 Read-only: "How to continue here" sheet (owner b09-chat-screen). The composer read-only line and the read-only logic
 * live in chat-04 (Fam.lib.chat.readOnly) and are mounted by SC-15. Also registers script IS-12 (and its variants IS-12w,
 * a working session continued here, and the terminal variant IS-12b): the fake chat panel closes or the terminal detaches, and the chat switches to live.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const SHEET_TITLE = 'How to continue here';
  const GOT_IT = 'Got it';
  const SWITCH_DELAY_MS = 1500;
  const STEP_LIVE = 'This screen switches to live within a few seconds.';

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);

  function computerName(session) {
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === session.computerId);
    return computer ? Fam.text.safe(computer.name) : 'the computer';
  }

  function stepsFor(session) {
    const title = '\u201c' + Fam.text.safe(session.name || session.title) + '\u201d';
    const where = computerName(session);
    if (Fam.lib.chat.readOnly.kindOf(session) === 'terminal') {
      return ['On ' + where + ', detach or close the terminal where ' + title + ' is attached.',
        'The session keeps running in the background.', STEP_LIVE];
    }
    return ['On ' + where + ', close the chat tab of ' + title + '.',
      'With Familiar for Visual Studio Code, it keeps running in Background.', STEP_LIVE];
  }

  Fam.registerScreen('SC-18', {
    title: SHEET_TITLE, module: 'chat', kind: 'sheet', size: 'md',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'side-sheet', large: 'side-sheet' },
    render(ctx) {
      const session = sessionOf(ctx.params.sessionId);
      if (!session) { ctx.close(); return; }
      const list = h('ol', { class: 'sc18-steps' }, stepsFor(session).map((text) => h('li', { class: 'sc18-step' }, text)));
      const done = Fam.ui.button({ label: GOT_IT, variant: 'filled', onClick: () => ctx.close() });
      ctx.body.append(list, h('div', { class: 'sc18-actions' }, done));
      const watcher = Fam.lib.chat.readOnly.watch(ctx, session.id);
      watcher.onChange((kind) => { if (!kind) ctx.close(); });
    },
  });

  // ---- IS-12 (SPEC E): the session becomes writable on the phone ----------------------------------------------------

  function registerResume(id, sessionId, title, description, locked, resumed) {
    Fam.scripts.register(id, {
      title, description,
      run(api) {
        api.store.patchById('sessions', sessionId, locked);
        api.at(SWITCH_DELAY_MS, () => api.store.patchById('sessions', sessionId, resumed));
      },
    });
  }

  registerResume('IS-12', 's08', 'Session open in Visual Studio Code shown read-only',
    'Explore caching (s08) is read-only; the VS Code chat tab closes and the chat switches to live after 1.5 s.',
    { inPanel: true, kind: 'saved', state: 'panel', hasProcess: true },
    { inPanel: false, kind: 'background', state: 'done', hasProcess: true });

  registerResume('IS-12w', 's08', 'Working session in Visual Studio Code, continued here',
    'Explore caching (s08) was working in VS Code; continuing here stops it, so the composer opens pre-filled with the continue prompt (P-136).',
    { inPanel: true, kind: 'saved', state: 'panel', hasProcess: true, stoppedWhileWorking: false },
    { inPanel: false, kind: 'background', state: 'done', hasProcess: true, stoppedWhileWorking: true });

  registerResume('IS-12b', 's19', 'Session attached in a terminal shown read-only',
    'Nightly ETL watch (s19) is read-only; it detaches on the computer and the chat switches to live after 1.5 s.',
    { attachedElsewhere: true },
    { attachedElsewhere: false });
}(window.Fam = window.Fam || {}));
