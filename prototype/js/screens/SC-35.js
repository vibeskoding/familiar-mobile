(function (Fam) {
  'use strict';
  // SC-35 Save conflict (script IS-08). The file changed on the computer after the user opened it; neither version is lost.
  // Opened by the editors on Save: Fam.ui.open('SC-35', {ownerId, pathB64, mine, baseMtime}).closed resolves
  //   {action:'overwrite'} | {action:'reload'} | {action:'copy', name, path} | undefined (keep editing: Esc, scrim, Close).
  // The editor writes the file for 'overwrite' and replaces its buffer for 'reload'; 'copy' is written here (see saveCopy).
  // The change made on the computer comes from fileOps.remoteChangeOf(); the IS-08 script below creates it.
  const h = Fam.h;
  const files = () => Fam.lib.files;
  const ops = () => Fam.lib.files.fileOps;
  const diff = () => Fam.lib.files.diff;

  const SCRIPT_PROJECT_ID = 'p-atlas-web';
  const SCRIPT_FILE = 'src/app.ts';
  const SCRIPT_LINE = 40;
  const SCRIPT_AUTHOR = 'the session "Fix flaky login test"';
  const SCRIPT_LINE_TEXT = '  // Retry once when the first request times out (edited by a session)';
  const WIDE_CLASSES = ['expanded', 'large'];
  const DIFF_PATCH_NAME = '.diff';

  const mark = { del: '\u2212', add: '+', eq: '' };

  // Rows of the side-by-side table: a run of deleted lines is paired with the run of added lines that follows it.
  function splitRows(hunk) {
    const rows = [];
    let i = 0;
    while (i < hunk.length) {
      if (hunk[i].type === 'eq') { rows.push({ left: hunk[i], right: hunk[i], type: 'eq' }); i += 1; continue; }
      const dels = [];
      const adds = [];
      while (i < hunk.length && hunk[i].type === 'del') { dels.push(hunk[i]); i += 1; }
      while (i < hunk.length && hunk[i].type === 'add') { adds.push(hunk[i]); i += 1; }
      for (let k = 0; k < Math.max(dels.length, adds.length); k += 1) rows.push({ left: dels[k] || null, right: adds[k] || null, type: 'change' });
    }
    return rows;
  }

  const sideCells = (op, kind) => [
    h('td', { class: 'sc35-ln' }, op ? String(kind === 'left' ? op.a : op.b) : ''),
    h('td', { class: ['sc35-code', op && op.type !== 'eq' ? 'is-' + op.type : ''] }, op ? [h('span', { class: 'sc35-mark', 'aria-hidden': 'true' }, mark[op.type]), op.text] : ''),
  ];

  function sideBySide(ops) {
    const body = h('tbody');
    diff().hunks(ops).forEach((hunk, n) => {
      if (n > 0) body.append(h('tr', { class: 'sc35-gap' }, h('td', { colspan: '4' }, '\u22EF')));
      splitRows(hunk).forEach((r) => body.append(h('tr', null, sideCells(r.left, 'left'), sideCells(r.right, 'right'))));
    });
    return h('table', { class: 'sc35-table' },
      h('thead', null, h('tr', null,
        h('th', { scope: 'col', colspan: '2' }, 'Theirs (on the computer)'), h('th', { scope: 'col', colspan: '2' }, 'Yours'))),
      body);
  }

  function renderDiff(ctx, host, record, theirs, mine) {
    Fam.clear(host);
    const ops = diff().lines(theirs, mine);
    if (!ops) { host.append(Fam.ui.banner({ tone: 'info', text: 'These versions are too large to compare line by line.' })); return; }
    if (WIDE_CLASSES.indexOf(ctx.layout.get().sizeClass) >= 0) { host.append(sideBySide(ops)); return; }
    const patch = { path: record.name + DIFF_PATCH_NAME, name: record.name + DIFF_PATCH_NAME, size: 0, mtime: Fam.clock.now(), content: diff().unified(ops, { a: record.name + ' (theirs)', b: record.name + ' (yours)' }) };
    const reg = files().registry;
    reg.mount(ctx, host, patch, { chrome: false, layout: ctx.layout.get(), forceViewer: reg.get('diff') ? 'diff' : undefined });
  }

  const clearRemote = (ctx, record) => ctx.store.update(ops().REMOTE_PATH, (list) => (list || []).filter((c) => c.computerId !== record.computerId || c.path !== record.path));

  Fam.registerScreen('SC-35', {
    title: 'Save conflict',
    module: 'files',
    kind: 'sheet',
    presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'lg',
    render(ctx) {
      const p = ctx.params;
      const record = p.ownerId && p.pathB64 ? ops().recordOf(p.ownerId, Fam.b64.decode(p.pathB64)) : null;
      const remote = record ? ops().remoteChangeOf(record.computerId, record.path) : null;
      if (!remote) {
        ctx.body.append(Fam.ui.emptyState({ icon: 'check', title: 'Nothing to resolve', text: 'The file has not changed on the computer.', actions: [{ label: 'Keep editing', onClick: () => ctx.close() }] }));
        return;
      }
      const mine = String(p.mine || '');
      const computer = (ctx.store.get('computers') || []).find((c) => c.id === record.computerId);
      const diffHost = h('div', { class: 'sc35-diff', hidden: true });
      const more = Fam.ui.iconButton({ icon: 'kebab-vertical', label: 'More actions', onClick: () => openMore() });
      more.dataset.autofocus = '';

      function toggleDiff() {
        const open = diffHost.hidden;
        diffHost.hidden = !open;
        if (open) renderDiff(ctx, diffHost, record, remote.text, mine);
      }

      function openMore() {
        Fam.ui.menu({
          anchor: more, title: 'More actions',
          items: [
            { label: diffHost.hidden ? 'Show differences' : 'Hide differences', icon: 'diff', onClick: toggleDiff },
            { label: 'Save as copy', icon: 'save-as', onClick: saveAsCopy },
          ],
        });
      }

      function saveAsCopy() {
        const copy = ops().saveCopy(record, mine);
        if (!copy) { Fam.ui.toast({ text: 'Could not save a copy. The computer is not reachable.', tone: 'error' }); return; }
        Fam.ui.toast({ text: 'Saved a copy as ' + Fam.text.safe(copy.name) });
        ctx.close({ action: 'copy', name: copy.name, path: copy.path });
      }

      function resolveWith(action) {
        clearRemote(ctx, record);
        ctx.close({ action });
      }

      ctx.body.append(h('div', { class: 'sc35' },
        h('p', { class: 'sc35-lead' },
          Fam.text.safe(record.name) + ' changed on ' + Fam.text.safe(computer ? computer.name : 'the computer') + ' since you opened it, by '
          + Fam.text.safe(remote.by) + '. Your edits are safe.'),
        diffHost));
      ctx.dock.append(h('div', { class: 'sc35-actions' },
        Fam.ui.button({ label: 'Reload', variant: 'text', onClick: () => resolveWith('reload') }),
        Fam.ui.button({ label: 'Overwrite', variant: 'danger', onClick: () => resolveWith('overwrite') }),
        more));
      // Reload and Overwrite say what they do to the user's text, for screen readers too.
      ctx.dock.querySelectorAll('.fam-btn')[0].setAttribute('aria-label', 'Reload (lose my changes)');
      ctx.dock.querySelectorAll('.fam-btn')[1].setAttribute('aria-label', "Overwrite the computer's version");
      ctx.onLayout(() => { if (!diffHost.hidden) renderDiff(ctx, diffHost, record, remote.text, mine); });
    },
  });

  // IS-08: a session changes line 40 of src/app.ts on the computer while the user edits it.
  Fam.scripts.register('IS-08', {
    title: 'Agent edits app.ts',
    description: 'A session changes line 40 of src/app.ts on the computer. If you are editing that file, your next Save opens the save conflict.',
    run(api) {
      api.at(0, () => {
        const project = (api.store.get('projects') || []).find((x) => x.id === SCRIPT_PROJECT_ID);
        const record = project ? ops().recordOf(SCRIPT_PROJECT_ID, Fam.path.join(project.path, SCRIPT_FILE)) : null;
        if (!record) { api.say('src/app.ts is not reachable, so nothing changed.'); return; }
        const lines = diff().splitLines(files().source(record).text().text);
        const changed = Math.min(SCRIPT_LINE, Math.max(1, lines.length - 1));
        lines[changed - 1] = SCRIPT_LINE_TEXT;
        const text = lines.join('\n') + '\n';
        const change = { computerId: record.computerId, path: record.path, text, mtime: api.clock.now(), by: SCRIPT_AUTHOR };
        api.store.update('files.' + project.id, (nodes) => (nodes || []).map((n) => (n.path === record.relPath ? Object.assign({}, n, { content: text, mtime: api.clock.now() }) : n)));
        api.store.update(ops().REMOTE_PATH, (list) => (list || []).filter((c) => c.path !== record.path).concat([change]));
        api.say('src/app.ts changed on the computer (line ' + changed + ', by a session).');
      });
    },
  });
}(window.Fam = window.Fam || {}));
