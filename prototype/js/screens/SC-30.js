(function (Fam) {
  'use strict';
  // SC-30 Quick open: a picker (centred popup, filter on top, one-line rows: file icon, name, muted folder). Recent files
  // first, then the rest by modified time; ranking comes from files-12 search(). Files ignored by git are listed after the
  // tracked ones, dimmed. Opened with Fam.ui.open('SC-30', {ownerId}); Ctrl+P is bound by the screens that offer it.
  const files = () => Fam.lib.files;
  const ops = () => Fam.lib.files.fileOps;
  const RESULT_LIMIT = 50;
  const POOL_LIMIT = 1000; // empty query: all files newest first, then recent ones are moved to the top
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const PLACEHOLDER = 'Search files';

  function ownerIdOf(params) {
    if (params.ownerId) return params.ownerId;
    const top = Fam.router.current().top;
    const p = (top && top.params) || {};
    return p.ownerId || p.sessionId || p.projectId || null;
  }

  // Empty query: recently opened files first, then the rest by modified time. O(n + r).
  function withRecentFirst(hits, recentPaths) {
    const byPath = new Map(hits.map((hit) => [hit.path, hit]));
    const recent = recentPaths.map((p) => byPath.get(p)).filter(Boolean);
    const seen = new Set(recent);
    return recent.concat(hits.filter((hit) => !seen.has(hit)));
  }

  // Everything is shown (no hiding); files ignored by git come after the tracked ones, in the same order otherwise.
  const trackedFirst = (hits) => hits.filter((hit) => !hit.ignored).concat(hits.filter((hit) => hit.ignored));

  function search(owner, query) {
    const hits = trackedFirst(files().search(owner.computerId, owner.rootPath, query, { includeIgnored: true, limit: POOL_LIMIT }));
    return (query ? hits : withRecentFirst(hits, ops().recentPaths(owner.computerId, owner.rootPath))).slice(0, RESULT_LIMIT);
  }

  // The picker filters its items by substring over label, hint and keywords; the fuzzy ranking is ours, so each item
  // carries the current query as a keyword and always passes that filter.
  function itemOf(hit, query) {
    const slash = hit.relPath.lastIndexOf('/');
    return {
      label: Fam.text.safe(hit.name), icon: hit.protected ? 'lock' : files().iconFor(hit), hint: slash > 0 ? Fam.text.safe(hit.relPath.slice(0, slash)) : '',
      keywords: query, hit,
    };
  }

  Fam.registerScreen('SC-30', {
    title: 'Quick open',
    module: 'files',
    kind: 'sheet',
    headless: true,
    picker: true,
    size: 'pmd',
    presentation: DIALOG,
    render(ctx) {
      const ownerId = ownerIdOf(ctx.params);
      const owner = ownerId ? files().ownerInfo(ownerId) : null;
      const picker = Fam.ui.pickerBody({
        filter: true, placeholder: PLACEHOLDER, items: [],
        onPick: (item) => {
          ops().recordRecent(owner.computerId, item.hit.path);
          ctx.close();
          files().openFile(ownerId, item.hit);
        },
      });
      ctx.body.append(picker.el);
      const field = picker.el.querySelector('.fam-picker__filter');

      const forced = () => ctx.store.get('ui.forceState') || 'auto';
      const computerName = () => ((ctx.store.get('computers') || []).find((c) => c.id === (owner && owner.computerId)) || {}).name || 'The computer';

      function markIgnored(hits) {
        const rows = picker.el.querySelectorAll('.fam-menu__item');
        hits.forEach((hit, i) => {
          if (!rows[i]) return;
          rows[i].classList.toggle('is-ignored', Boolean(hit.ignored));
          const glyph = rows[i].querySelector('.fam-icon');
          if (glyph && !hit.protected) glyph.replaceWith(Fam.icons.file(hit.name, { size: 16 })); // the Explorer's coloured file icon
        });
      }

      function update() {
        const query = field.value.trim();
        const mode = forced();
        if (mode === 'loading') { picker.setStatus({ kind: 'loading' }); return; }
        if (!owner || mode === 'offline' || mode === 'reconnecting' || files().isOffline(owner.computerId)) {
          picker.setStatus({ kind: 'error', text: computerName() + ' is not connected.' });
          return;
        }
        if (mode === 'error') { picker.setStatus({ kind: 'error', text: computerName() + ' did not answer.' }); return; }
        const hits = mode === 'empty' ? [] : search(owner, query);
        picker.setStatus(null);
        picker.setItems(hits.map((hit) => itemOf(hit, query)));
        markIgnored(hits);
      }

      ctx.listen(field, 'input', update);
      ctx.subscribe('ui.forceState', update);
      update();
    },
  });
}(window.Fam = window.Fam || {}));
