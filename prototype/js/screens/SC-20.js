(function (Fam) {
  'use strict';
  // SC-20 Move to folder: refused, working, confirm, progress, result (IS-13). Single session or a batch; same session id after.
  const h = Fam.h;
  const lib = () => Fam.lib.sessions;
  const actions = () => Fam.lib.sessions.actions;

  const STOP_MS = 800;
  const LISTED_AFTER_MS = 3000;
  const LISTED_AFTER_CD_MS = LISTED_AFTER_MS - STOP_MS;
  const NOT_LISTED_MS = 20000;
  const TICK_MS = 1000;
  const MS_PER_SECOND = 1000;
  const TITLE_MAX_CHARS = 60;

  const plural = (n, one, many) => (n === 1 ? one : many);

  // Why a session cannot move now, or '' when it can. Order: where it is open, what it is doing, where it already is.
  function refusalOf(s, targetPath, computer) {
    if (!lib().isReachable(computer)) return { kind: 'refused', text: 'Needs a connection to ' + (computer ? computer.name : 'the computer') + '.' };
    if (Fam.model.stateOf(s) === 'panel') return { kind: 'refused', text: 'It is open in Visual Studio Code. Close it there first.' };
    if (s.attachedElsewhere) return { kind: 'refused', text: 'It is attached in a terminal on the computer. Detach it there first.' };
    if (Fam.model.stateOf(s) === 'working') return { kind: 'working', text: 'It is working. Move it when it is idle.' };
    if (s.cwd === targetPath) return { kind: 'refused', text: 'It is already in this folder.' };
    return null;
  }

  Fam.registerScreen('SC-20', {
    title: 'Change directory',
    module: 'sessions',
    kind: 'sheet',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog' },
    size: 'md',
    render(ctx) {
      const { targetPath, computerId } = ctx.params;
      const computer = lib().computerById(computerId);
      const wanted = String(ctx.params.sessionIds || '').split(',').filter(Boolean);
      const sessions = (Fam.store.get('sessions') || []).filter((s) => wanted.includes(lib().keyOf(s)));
      const checks = sessions.map((s) => ({ session: s, refusal: refusalOf(s, targetPath, computer) }));
      const movable = checks.filter((c) => !c.refusal).map((c) => c.session);
      const skipped = checks.length - movable.length;
      const batch = sessions.length > 1;
      const target = targetPath ? lib().shortPath(targetPath, computerId) : '';
      const host = h('div', { class: 'sc20' });
      ctx.body.append(host);
      let alive = true;
      ctx.onDispose(() => { alive = false; });

      const titleOf = (s) => '"' + Fam.text.truncate(Fam.text.safe(lib().labelOf(s)), TITLE_MAX_CHARS) + '"';
      const button = (label, variant, onClick, focus, icon) => {
        const el = Fam.ui.button({ label, variant, onClick, icon });
        if (focus) el.dataset.autofocus = '';
        return el;
      };
      const closeButton = () => button('Close', 'text', close, true, 'close');
      // Off by default: the move keeps no access to the folder the session leaves (familiar-vscode move.addPreviousFolder).
      let keepPreviousAccess = false;
      const keepAccessRow = Fam.ui.checkboxRow({ label: 'Keep access to the previous folder', checked: false, onChange: (value) => { keepPreviousAccess = value; } });
      const show = (title, lines, buttons, extra) => {
        ctx.setTitle(title);
        host.replaceChildren(
          ...lines.map((text) => h('p', { class: 'sc20-text' }, text)),
          ...(extra ? [extra] : []),
          h('div', { class: 'sc20-actions' }, ...buttons));
        Fam.a11y.focusFirst(host);
      };
      const close = () => ctx.close({ moved: 0, skipped });

      // ---- the move itself: global simulated timers, so it finishes even when the sheet is closed ------------------
      const isRunning = () => movable.some((s) => lib().hasProcess(s));

      function runMove() {
        const timesOut = ctx.params.simulate === 'timeout' || Boolean(Fam.store.get('ui.moveTimesOut'));
        let sentAt = Fam.clock.now();
        let ticker = null;
        const elapsedText = () => 'Moving… waiting for the computer to list it in the new folder · ' + Math.floor((Fam.clock.now() - sentAt) / MS_PER_SECOND) + ' s';
        const paintMoving = () => { if (alive) show('Moving…', [elapsedText()], []); };
        const finish = (fn) => { ticker.cancel(); fn(); };
        const startMoving = () => {
          sentAt = Fam.clock.now();
          paintMoving();
          ticker = Fam.clock.every(TICK_MS, paintMoving);
          Fam.clock.after(timesOut ? NOT_LISTED_MS : LISTED_AFTER_CD_MS, () => finish(timesOut ? notListed : listed));
        };

        if (isRunning()) {
          if (alive) show('Moving…', ['Stopping…'], []);
          movable.filter((s) => lib().hasProcess(s)).forEach((s) => actions().stop(lib().keyOf(s)));
          Fam.clock.after(STOP_MS, startMoving);
        } else startMoving();
      }

      function listed() {
        movable.forEach((s) => actions().moveSession(lib().keyOf(s), targetPath, { keepPreviousAccess }));
        const text = batch
          ? 'Moved ' + movable.length + (skipped ? ' · skipped ' + skipped : '')
          : 'Moved to ' + target + ' · same session';
        Fam.ui.toast({ text });
        if (alive) ctx.close({ moved: movable.length, skipped });
      }

      function notListed() {
        if (!alive) { Fam.ui.toast({ text: 'Not moved: not listed in the new folder after 20 s' }); return; }
        const first = movable[0];
        show('Not moved', ['Not listed in the new folder after 20 s.'], [
          button('Retry', 'filled', runMove, true),
          button('Open Terminal', 'tonal', () => { ctx.close({ moved: 0, skipped }); Fam.router.push('SC-16', { sessionId: lib().keyOf(first) }); }),
        ]);
      }

      // ---- trust, then progress ------------------------------------------------------------------------------------
      function askTrust() {
        show('The new folder needs trust', ['The computer asks whether you trust ' + target + '. Answer it in the Terminal; you come back here after.'], [
          button('Open Terminal', 'filled', openTrust, true),
          button('Cancel', 'text', close),
        ]);
      }

      function openTrust() {
        Fam.ui.open('SC-13', { computerId, path: targetPath, returnTo: 'move' }).closed.then((result) => {
          if (!alive) return;
          if (result && result.trusted) { lib().trustFolder(computerId, targetPath); runMove(); } else askTrust();
        });
      }

      function confirmMove() {
        if (lib().folderNeedsTrust(computerId, targetPath)) { askTrust(); return; }
        runMove();
      }

      // ---- first view ---------------------------------------------------------------------------------------------
      function firstView() {
        if (!sessions.length || !targetPath) { show('Nothing to move', ['Choose a session and a folder first.'], [closeButton()]); return; }
        if (!movable.length) {
          const reasons = checks.map((c) => titleOf(c.session) + ': ' + c.refusal.text);
          show(batch ? 'Cannot move these sessions' : 'Cannot move ' + titleOf(sessions[0]), batch ? reasons : [checks[0].refusal.text], [closeButton()]);
          return;
        }
        const folders = new Set(movable.map((s) => s.cwd)).size;
        const lines = [];
        if (batch) {
          const waiting = skipped ? ' ' + skipped + ' ' + plural(skipped, 'is', 'are') + ' not movable now and will be skipped.' : '';
          lines.push('Move ' + movable.length + ' ' + plural(movable.length, 'session', 'sessions') + ' from ' + folders + ' ' + plural(folders, 'folder', 'folders') + ' to ' + target + '?' + waiting);
        } else lines.push('From ' + lib().shortPath(movable[0].cwd, computerId) + ' to ' + target + '.');
        lines.push(isRunning()
          ? 'It is running. It will be stopped first, then moved. The session id stays the same.'
          : 'The conversation moves with it. The session id stays the same.');
        show(batch ? 'Move ' + movable.length + ' sessions?' : 'Move ' + titleOf(movable[0]) + '?', lines, [
          button('Cancel', 'text', close, true),
          button('Move', 'filled', confirmMove),
        ], keepAccessRow.el);
      }

      firstView();
    },
  });

  // IS-13: s15 (outside, done with process) -> Move to folder… -> picker in move mode -> confirm -> stopping -> moving -> moved.
  const SCRIPT_TARGET = '/home/dev/work/atlas-web';
  const SCRIPT_PARAMS = { mode: 'move', computerId: 'c-studio', sessionIds: 's15' };
  const SCRIPT_OPEN_DELAY_MS = 1500;

  function registerMoveScript(id, title, description, simulate) {
    Fam.scripts.register(id, {
      title,
      description,
      run(api) {
        api.say('Move "CLI flags review" to ~/work/atlas-web: tap Move to start.');
        api.at(0, () => api.router.push('SC-12', SCRIPT_PARAMS, { dest: 'projects' }));
        api.at(SCRIPT_OPEN_DELAY_MS, () => api.ui.open('SC-20', Object.assign({ sessionIds: 's15', targetPath: SCRIPT_TARGET, computerId: 'c-studio' }, simulate ? { simulate } : {})));
      },
    });
  }
  registerMoveScript('IS-13', 'Move a session to another folder', 'The picker, then confirm, stopping, moving and listed (3 s).');
  registerMoveScript('IS-13-timeout', 'Move times out', 'Same move, but the computer never lists it: "Not moved" after 20 s with Retry.', 'timeout');
}(window.Fam = window.Fam || {}));
