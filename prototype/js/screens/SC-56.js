(function (Fam) {
  'use strict';
  const h = Fam.h;
  const STOP_WAIT_MS = 800;
  const MOVE_TO_TRASH_MS = 1000;
  const MAX_NAMED_BUSY = 3;
  const TITLE = 'Delete permanently';
  const NOTE = 'Your shared prompt history is not edited. Nothing is erased: you can restore it from Restore deleted session.';
  const RESTORE_HINT = 'Restore from Inbox › Restore deleted session.';
  const GONE = 'These sessions are no longer available.';

  const A = () => Fam.lib.sessions.actions;
  const S = () => Fam.lib.sessions;
  const find = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const titleOf = (s) => Fam.text.safe(S().labelOf(s));
  const say = (text, tone) => Fam.lib.system.snackbar.show({ text, tone });
  const lowerFirst = (text) => text.charAt(0).toLowerCase() + text.slice(1);

  // Held messages of the sessions about to go: they are never sent.
  const queuedOf = (sessions) => sessions.reduce((total, s) => total + (Fam.store.get('ui.queue.' + s.id) || []).filter((q) => !q.compact).length, 0);
  const queuedText = (count) => (count ? count + ' queued ' + (count === 1 ? 'message' : 'messages') + ' will be discarded.' : '');

  function planList(session) {
    return h('ul', { class: 'sc56-plan', 'aria-label': 'Moves to the trash: ' + titleOf(session) },
      A().deletionPlan(session.id).map((item) => h('li', { class: 'sc56-item' },
        Fam.icon('check', { size: 16 }),
        h('span', { class: 'sc56-item__text' }, h('span', null, item.label), h('code', { class: 'sc56-path' }, Fam.text.safe(item.path))))));
  }

  // Group mode keeps each session's plan collapsed.
  function groupPlans(sessions) {
    return h('div', { class: 'sc56-groups' }, sessions.map((s) => h('details', { class: 'sc56-group' },
      h('summary', { class: 'sc56-group__summary' }, titleOf(s) + ' · ' + Fam.format.count(A().deletionPlan(s.id).length, 'item')),
      planList(s))));
  }

  const busyName = (s) => titleOf(s) + (s.activity ? ' (' + lowerFirst(Fam.text.safe(s.activity)) + ')' : '');

  function busyList(busy) {
    const shown = busy.slice(0, MAX_NAMED_BUSY).map(busyName);
    const rest = busy.length - shown.length;
    return shown.join(', ') + (rest > 0 ? ' and ' + rest + ' more' : '');
  }

  /** "open in Visual Studio Code, attached in a terminal": the distinct reasons sessions are skipped. */
  const holdReasons = (held) => Array.from(new Set(held.map((s) => A().deleteHold(s.id)))).join(', ');

  function stopNote(stopping, single) {
    if (single) return stopping[0].activity ? 'Stopping ends what it is doing: ' + lowerFirst(Fam.text.safe(stopping[0].activity)) + '.' : 'Stopping ends its background process.';
    return stopping.length + (stopping.length === 1 ? ' is' : ' are') + ' stopped first: ' + busyList(stopping) + '.';
  }

  Fam.registerScreen('SC-56', {
    title: TITLE,
    module: 'sessions',
    kind: 'sheet',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'md',
    render(ctx) {
      const ids = String(ctx.params.sessionIds || '').split(',').filter(Boolean);

      // A status with nothing to decide is a snackbar, not a sheet.
      function notice(text, tone) {
        say(text, tone);
        Promise.resolve().then(() => ctx.close(false));
      }

      // The queue may be sent or grow while the question is open.
      let queueLine = null;
      let asked = [];
      function syncQueueLine() {
        if (!queueLine) return;
        queueLine.textContent = queuedText(queuedOf(asked));
        queueLine.hidden = !queueLine.textContent;
      }

      function reset() {
        queueLine = null;
        Fam.clear(ctx.body);
        Fam.clear(ctx.dock);
      }

      function showError(reason) {
        reset();
        ctx.body.append(h('div', { class: 'sc56-body' }, Fam.ui.banner({ tone: 'error', title: 'Not deleted', text: reason })));
        ctx.dock.append(h('div', { class: 'sc56-actions' }, Fam.ui.button({ label: 'Retry', variant: 'filled', autofocus: true, onClick: () => refresh() })));
      }

      function showProgress(label) {
        reset();
        ctx.body.append(h('div', { class: 'sc56-body' }, Fam.ui.progress({ label })));
        ctx.announce(label, 'polite');
      }

      function resultText(done, held) {
        const skipped = held.length ? ' · skipped ' + held.length + ' (' + holdReasons(held) + ')' : '';
        return (done === 1 && !held.length ? 'Deleted' : 'Deleted ' + done + skipped) + '. ' + RESTORE_HINT;
      }

      function finish(deletable, held) {
        const results = deletable.map((s) => A().deletePermanently(s.id));
        const failed = results.find((r) => !r.ok);
        if (failed) { showError(failed.reason); return; }
        say(resultText(deletable.length, held), 'success');
        ctx.close(true);
      }

      // Nothing is deleted unless every session is still stopped, still free, and its plan did not grow.
      function problemsOf(deletable, planSizes) {
        return deletable.map((s) => {
          const now = find(s.id);
          if (!now) return '"' + titleOf(s) + '" is gone';
          if (A().deleteHold(s.id)) return '"' + titleOf(s) + '" is now ' + A().deleteHold(s.id);
          if (A().deleteStopsFirst(s.id)) return '"' + titleOf(s) + '" is still running';
          return A().deletionPlan(s.id).length > planSizes.get(s.id) ? 'the plan for "' + titleOf(s) + '" grew' : '';
        }).filter(Boolean);
      }

      function verifyThenDelete(deletable, held, planSizes) {
        const problems = problemsOf(deletable, planSizes);
        if (problems.length) { showError(problems.join('; ') + '. Nothing was deleted.'); return; }
        const total = deletable.reduce((n, s) => n + A().deletionPlan(s.id).length, 0);
        showProgress('Moving ' + Fam.format.count(total, 'item') + ' to the trash…');
        ctx.after(MOVE_TO_TRASH_MS, () => finish(deletable, held));
      }

      // Order: cancel a waiting Remove, stop, wait until ended, plan again, delete (P-133, P-134).
      function start(deletable, held) {
        const planSizes = new Map(deletable.map((s) => [s.id, A().deletionPlan(s.id).length]));
        deletable.forEach((s) => A().touch(s.id));
        const stopping = deletable.filter((s) => A().deleteStopsFirst(s.id));
        const failed = stopping.map((s) => A().stop(s.id)).find((r) => !r.ok);
        if (failed) { showError(failed.reason); return; }
        if (!stopping.length) { verifyThenDelete(deletable, held, planSizes); return; }
        showProgress('Stopping ' + Fam.format.count(stopping.length, 'session') + '…');
        ctx.after(STOP_WAIT_MS, () => verifyThenDelete(deletable, held, planSizes));
      }

      function buttonLabel(single, stopping) {
        if (single) return stopping ? 'Stop and Delete' : 'Delete';
        return stopping ? 'Stop and Delete all' : 'Delete all';
      }

      function showPlan(deletable, held) {
        const single = deletable.length === 1;
        const stopping = deletable.filter((s) => A().deleteStopsFirst(s.id));
        ctx.setTitle(single ? (stopping.length ? 'Stop and delete permanently?' : 'Delete permanently?') : 'Delete ' + Fam.format.count(deletable.length, 'session') + '?');
        reset();
        asked = deletable;
        const queued = h('p', { class: 'sc56-queued' });
        ctx.body.append(h('div', { class: 'sc56-body' },
          single ? h('p', { class: 'sc56-name' }, '"' + titleOf(deletable[0]) + '"') : null,
          held.length ? h('p', { class: 'sc56-skip' }, held.length + ' skipped (' + holdReasons(held) + ').') : null,
          stopping.length ? h('p', { class: 'sc56-stop' }, stopNote(stopping, single)) : null,
          queued,
          h('p', { class: 'sc56-lead' }, 'Moves to the trash on the computer, into ' + A().trashFolder() + ' with manifest.json:'),
          single ? planList(deletable[0]) : groupPlans(deletable),
          h('p', { class: 'sc56-note' }, NOTE)));
        ctx.dock.append(h('div', { class: 'sc56-actions' },
          Fam.ui.button({ label: 'Cancel', variant: 'text', autofocus: true, onClick: () => ctx.close(false) }),
          Fam.ui.button({ label: buttonLabel(single, stopping.length > 0), variant: 'danger', onClick: () => start(deletable, held) })));
        queueLine = queued;
        syncQueueLine();
      }

      function refresh() {
        const sessions = ids.map(find).filter(Boolean);
        if (!sessions.length) { notice(GONE); return; }
        const held = sessions.filter((s) => A().deleteHold(s.id));
        const deletable = sessions.filter((s) => !A().deleteHold(s.id));
        if (deletable.length) { showPlan(deletable, held); return; }
        notice(sessions.length === 1 ? A().deleteRefusal(sessions[0].id) : 'Nothing deleted · skipped ' + held.length + ' (' + holdReasons(held) + ')', 'warning');
      }

      ctx.subscribe('ui.queue', syncQueueLine);
      refresh();
    },
  });
}(window.Fam = window.Fam || {}));
