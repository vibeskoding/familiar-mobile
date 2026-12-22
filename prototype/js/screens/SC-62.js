(function (Fam) {
  'use strict';
  // SC-62 Changes: read-only. First source (Q-1, DEC-155): the session's own Edit and Write lines from the transcript, per file, a tap shows the
  // diff of its calls; it needs no repository. Second source, only when the folder is a git repository: "Git changes", the working-tree list with status
  // letters and counts, a tap shows the diff.
  // Params: projectId, or sessionId (the project of that session). No stage, commit or push.
  const h = Fam.h;
  const files = () => Fam.lib.files;
  const diff = () => Fam.lib.files.diff;

  const SELECTED_PATH = 'ui.SC-62.selected'; // {[projectId]: path of the open file}
  const STALE_DEMO_MS = 3 * Fam.MS.minute;
  const MINUS = '\u2212';
  const CONTEXT_LINES = 3;
  const STATUS = Object.freeze({
    M: { word: 'Modified', tone: 'modified' },
    A: { word: 'Added', tone: 'added' },
    D: { word: 'Deleted', tone: 'deleted' },
    U: { word: 'Untracked', tone: 'untracked' },
    R: { word: 'Renamed', tone: 'modified' },
    C: { word: 'Copied', tone: 'added' },
  });


  const countsText = (c) => [c.additions ? '+' + c.additions : '', c.deletions ? MINUS + c.deletions : ''].filter(Boolean).join(' ');
  const countsLabel = (c) => [c.additions ? c.additions + ' added' : '', c.deletions ? c.deletions + ' removed' : ''].filter(Boolean).join(', ');

  // The fake diff of a change: unchanged lines around `deletions` removed and `additions` added lines, so the counts
  // shown in the list always match the diff. O(additions + deletions).
  function patchOf(change) {
    const stem = Fam.path.basename(change.path).split('.')[0];
    const common = Array.from({ length: CONTEXT_LINES * 2 }, (_, i) => '  ' + stem + 'Step' + (i + 1) + '();');
    const removed = Array.from({ length: change.deletions }, (_, i) => '  legacy' + (i + 1) + '();');
    const added = Array.from({ length: change.additions }, (_, i) => '  next' + (i + 1) + '();');
    const join = (middle) => common.slice(0, CONTEXT_LINES).concat(middle, common.slice(CONTEXT_LINES)).join('\n');
    return diff().unified(diff().lines(join(removed), join(added)), { a: change.path, b: change.path });
  }

  // The status letter, as in the Explorer: small, in the git colour; the word is the accessible name.
  function statusLetter(change) {
    const s = STATUS[change.status];
    return h('span', { class: ['sc62-status', 'is-' + s.tone], role: 'img', 'aria-label': s.word }, change.status);
  }

  Fam.registerScreen('SC-62', {
    title: 'Changes',
    module: 'files',
    render(ctx, el) {
      const session = Fam.lib.files.fileOps.findSession(ctx.params.sessionId);
      const projectId = ctx.params.projectId || (session && session.projectId);
      const project = (ctx.store.get('projects') || []).find((p) => p.id === projectId);
      const computer = project && (ctx.store.get('computers') || []).find((c) => c.id === project.computerId);
      const sessionHost = h('div', { class: 'sc62-session' });
      const gitHost = h('div', { class: 'sc62-gitlist' });
      const listHost = h('div', { class: 'sc62-list' }, sessionHost, gitHost);
      const detailHost = h('div', { class: 'sc62-detail' });
      ctx.body.append(h('div', { class: 'sc62' }, listHost, detailHost));
      const sessionEdits = Fam.lib.sessions.sessionEdits;
      const SESSION_KEY = 's:';
      const editsNow = () => (session ? sessionEdits.of(session.id) : { files: [], added: 0, removed: 0 });
      let handle = null;

      const selected = () => (ctx.store.get(SELECTED_PATH) || {})[projectId] || null;
      const select = (path) => ctx.store.update(SELECTED_PATH, (all) => Object.assign({}, all, { [projectId]: path }));
      const gitNow = () => (project ? files().gitInfo(project.computerId, project.path) : null);
      const changesNow = () => ((gitNow() || {}).changes || []).map((c) => ({
        path: c.relPath, status: c.status, additions: c.add || 0, deletions: c.del || 0, binary: c.binary, sizeBefore: c.sizeBefore, sizeAfter: c.sizeAfter, from: c.from,
      }));

      function stateNow() {
        const force = ctx.store.get('ui.forceState') || 'auto';
        if (!project) return 'noRepo';
        if (force === 'loading') return 'loading';
        if (force === 'offline' || force === 'reconnecting' || files().isOffline(project.computerId)) return 'offline';
        if (force === 'error') return 'gitMissing';
        if (project.git === false || !gitNow()) return 'noRepo';
        if (force === 'empty' || !changesNow().length) return 'empty';
        return force === 'stale' ? 'stale' : 'content';
      }

      function disposeDiff() { if (handle) { handle.cleanup(); handle = null; } }

      // The one-line state of the Explorer: icon, text, text buttons.
      function showLine(icon, text, actions, tooltip) {
        disposeDiff();
        Fam.clear(gitHost);
        Fam.clear(detailHost);
        gitHost.append(files().fileOps.stateLine(icon, text, actions, tooltip));
      }

      function rowOf(change) {
        const dir = change.path.includes('/') ? Fam.path.dirname(change.path) : '';
        const label = [Fam.path.basename(change.path), STATUS[change.status].word, countsLabel(change)].filter(Boolean).join(', ');
        return Fam.ui.listRow({
          leading: Fam.icons.file(Fam.path.basename(change.path), { size: 16 }),
          title: h('span', { class: ['sc62-name', 'is-' + STATUS[change.status].tone] }, Fam.text.safe(Fam.path.basename(change.path)), dir ? h('span', { class: 'sc62-dir' }, Fam.text.safe(dir)) : null),
          meta: change.binary ? 'Binary' : countsText(change), trailing: statusLetter(change), selected: selected() === change.path, ariaLabel: label, onClick: () => select(change.path),
        });
      }

      function renderDetail(change) {
        disposeDiff();
        Fam.clear(detailHost);
        if (!change) { detailHost.append(h('p', { class: 'sc62-hint' }, 'Select a file to see its changes.')); return; }
        detailHost.append(h('strong', { class: 'sc62-detail__name' }, Fam.text.safe(change.path)));
        if (change.binary) {
          detailHost.append(Fam.ui.banner({ tone: 'info', text: 'Binary file changed (' + Fam.format.bytes(change.sizeBefore) + ' \u2192 ' + Fam.format.bytes(change.sizeAfter) + ').' }));
          return;
        }
        if (change.status === 'U') {
          detailHost.append(Fam.ui.emptyState({ icon: 'new-file', title: 'Untracked file', text: 'Git does not track this file yet, so there is no diff.', actions: [{ label: 'Open file', onClick: () => openUntracked(change) }] }));
          return;
        }
        if (!change.additions && !change.deletions) {
          detailHost.append(Fam.ui.banner({ tone: 'info', text: change.from ? 'Renamed from ' + Fam.text.safe(change.from) + '. The content did not change.' : 'No line changes.' }));
          return;
        }
        const reg = files().registry;
        const patch = patchOf(change);
        const host = h('div', { class: 'sc62-diff' });
        detailHost.append(host);
        handle = reg.mount(ctx, host, { path: change.path + '.diff', name: Fam.path.basename(change.path) + '.diff', size: patch.length, mtime: Fam.clock.now(), content: patch },
          { chrome: false, layout: ctx.layout.get(), forceViewer: reg.get('diff') ? 'diff' : undefined });
      }

      function openUntracked(change) {
        const entry = files().stat(project.computerId, Fam.path.join(project.path, change.path));
        if (entry) files().openFile(projectId, entry);
        else Fam.ui.toast({ text: 'That file is not on the computer any more.' });
      }

      function renderContent(stale) {
        const changes = changesNow();
        const open = changes.find((c) => c.path === selected()) || null;
        el.dataset.open = open ? 'true' : 'false';
        Fam.clear(gitHost);
        if (stale) gitHost.append(Fam.ui.banner({ tone: 'warning', title: 'Updated ' + Fam.format.age(Fam.clock.now() - STALE_DEMO_MS), text: 'The list may be out of date.', actions: [{ label: 'Refresh', onClick: () => paint() }] }));
        gitHost.append(Fam.ui.list({ ariaLabel: 'Changed files', items: changes.map(rowOf) }));
        renderDetail(open);
        const added = changes.reduce((n, c) => n + (c.additions || 0), 0);
        const removed = changes.reduce((n, c) => n + (c.deletions || 0), 0);
        const branch = (gitNow() || {}).branch;
        gitHost.prepend(h('p', { class: 'sc62-summary' }, Fam.icon('git-branch', { size: 14 }),
          [branch ? Fam.text.safe(branch) : '', Fam.format.count(changes.length, 'changed file'), '+' + added + ' ' + MINUS + removed].filter(Boolean).join(' \u00B7 ')));
      }

      // The first source: one row per file the session edited, counted per call from the transcript.
      function sessionRow(file) {
        const dir = file.path.includes('/') ? Fam.path.dirname(file.path) : '';
        const counts = { additions: file.added, deletions: file.removed };
        return Fam.ui.listRow({
          leading: Fam.icons.file(Fam.path.basename(file.path), { size: 16 }),
          title: h('span', { class: 'sc62-name' }, Fam.text.safe(Fam.path.basename(file.path)), dir ? h('span', { class: 'sc62-dir' }, Fam.text.safe(dir)) : null),
          meta: countsText(counts), selected: selected() === SESSION_KEY + file.path,
          ariaLabel: [Fam.path.basename(file.path), countsLabel(counts)].filter(Boolean).join(', '), onClick: () => select(SESSION_KEY + file.path),
        });
      }

      function renderSession(edits) {
        Fam.clear(sessionHost);
        if (!edits.files.length) return;
        sessionHost.append(h('h3', { class: 'sc62-heading' }, 'Session edits'),
          h('p', { class: 'sc62-summary' }, Fam.icon('edit', { size: 14 }), [Fam.format.count(edits.files.length, 'edited file'), '+' + edits.added + ' ' + MINUS + edits.removed].join(' \u00B7 ')),
          Fam.ui.list({ ariaLabel: 'Files edited in this session', items: edits.files.map(sessionRow) }));
      }

      function renderSessionDetail(file) {
        disposeDiff();
        Fam.clear(detailHost);
        detailHost.append(h('strong', { class: 'sc62-detail__name' }, Fam.text.safe(file.path)));
        const patch = sessionEdits.patchOf(session.id, file.path);
        const reg = files().registry;
        const host = h('div', { class: 'sc62-diff' });
        detailHost.append(host);
        handle = reg.mount(ctx, host, { path: file.path + '.diff', name: Fam.path.basename(file.path) + '.diff', size: patch.length, mtime: Fam.clock.now(), content: patch },
          { chrome: false, layout: ctx.layout.get(), forceViewer: reg.get('diff') ? 'diff' : undefined });
        el.dataset.open = 'true';
      }

      function paint() {
        const edits = editsNow();
        renderSession(edits);
        paintGit(stateNow(), edits.files.length > 0);
        const open = (selected() || '').startsWith(SESSION_KEY) ? edits.files.find((f) => SESSION_KEY + f.path === selected()) : null;
        if (open) renderSessionDetail(open);
      }

      // The second source. With session edits shown it exists only in a git repository ("Not a git repository" is then no error, it is simply absent).
      function paintGit(state, hasEdits) {
        const name = computer ? computer.name : 'the computer';
        el.dataset.open = 'false';
        if (hasEdits && state === 'noRepo') { disposeDiff(); Fam.clear(gitHost); Fam.clear(detailHost); return; }
        if (state === 'content' || state === 'stale') { renderContent(state === 'stale'); if (hasEdits) gitHost.prepend(h('h3', { class: 'sc62-heading' }, 'Git changes')); return; }
        const lines = {
          offline: ['debug-disconnect', 'Not connected', [{ label: 'Connect', onClick: paint }], Fam.text.safe(name)],
          gitMissing: ['warning', 'git was not found on ' + Fam.text.safe(name) + '.', [{ label: 'Retry', onClick: paint }]],
          noRepo: ['repo', 'Not a git repository.'],
          empty: ['check', 'No changes.'],
        };
        if (state === 'loading') { disposeDiff(); Fam.clear(gitHost); Fam.clear(detailHost); gitHost.append(Fam.ui.skeleton({ rows: 5 })); return; }
        showLine.apply(null, lines[state]);
        if (hasEdits) gitHost.prepend(h('h3', { class: 'sc62-heading' }, 'Git changes'));
      }

      // Back (the app bar arrow) first returns from a diff to the list.
      ctx.guardBack(() => { if (el.dataset.open !== 'true') return true; select(null); return false; });
      ctx.setActions([{ icon: 'refresh', label: 'Refresh', onClick: () => { paint(); ctx.announce('Changes refreshed', 'polite'); } }]);
      ctx.subscribe(SELECTED_PATH, paint);
      ctx.subscribe('ui.forceState', paint);
      if (session) ctx.subscribe('transcripts.' + session.id, paint);
      ctx.onDispose(disposeDiff);
      paint();
    },
  });
}(window.Fam = window.Fam || {}));
