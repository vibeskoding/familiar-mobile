(function (Fam) {
  'use strict';
  // SC-33 CSV grid editor: edit a cell in place; the delimiter, quoting and line endings of every other field are kept
  // byte for byte (only the edited fields are replaced in the original text). Read-only above the row and size caps.
  // Params: ownerId, pathB64. Keys: arrows move, Enter or F2 edits, Esc cancels the edit, Tab moves to the next cell.
  const h = Fam.h;
  const VIEWS = Object.freeze([{ id: 'table', label: 'Table', icon: 'table' }, { id: 'source', label: 'Source', icon: 'code' }]);
  const CSV_READ_LIMIT_BYTES = 8 * 1024 * 1024;
  const GENERATED_ROWS = 12000;
  const AMOUNT_MODULUS = 9000;
  const AMOUNT_STEP = 37;
  const CENTS = 100;
  const QUOTED_NAME_EVERY = 250;
  const DAYS_IN_MONTH = 28;

  // 12,000 generated invoice lines for ledger-etl (the seed node only carries a short sample and rows: 12000).
  Fam.lib.files.registerGenerator('ledger-invoices', {
    lineCount: GENERATED_ROWS + 1,
    line(i) {
      if (i === 0) return 'id,amount,customer,issued';
      const amount = (((i * AMOUNT_STEP) % AMOUNT_MODULUS) + CENTS) / CENTS;
      const customer = i % QUOTED_NAME_EVERY === 0 ? '"Acme, Inc. ' + i + '"' : 'Customer ' + i;
      return [i, amount.toFixed(2), customer, '2026-11-' + String((i % DAYS_IN_MONTH) + 1).padStart(2, '0')].join(',');
    },
  });
  Fam.data.extend('files.p-ledger', (nodes) => nodes.map((n) => (n.path === 'exports/invoices-2026-11.csv' ? Object.assign({}, n, { generator: 'ledger-invoices' }) : n)));

  const cellId = (gridId, r, c) => gridId + '-r' + r + 'c' + c;

  Fam.registerScreen('SC-33', {
    title: 'Table',
    module: 'files',
    wide: true,
    render(ctx) {
      const lib = Fam.lib.files;
      const k = lib.kit;
      const file = k.fileOf(ctx.params);
      if (!file) { ctx.body.append(k.missing()); return; }
      const root = h('div', { class: 'fv-root' });
      k.fill(root);
      ctx.body.append(root);
      ctx.setTitle(Fam.text.safe(file.name));
      ctx.setActions(k.screenActions(file, 'text/csv'));
      let disposer = null;

      function build() {
        if (disposer) disposer.dispose();
        Fam.clear(root);
        ctx.setScroller(null);
        if (k.gate(root, file, build)) return;
        disposer = k.disposer();
        mountGrid(ctx, root, file, disposer);
      }
      build();
      ctx.onDispose(() => { if (disposer) disposer.dispose(); });
    },
  });

  function mountGrid(ctx, root, file, disposer) {
    const lib = Fam.lib.files;
    const k = lib.kit;
    const gridId = Fam.id('fv-grid');
    const edits = new Map();
    const active = { r: 0, c: 0 };
    let editing = null;
    let savedCount = 0;
    let model = null;

    const load = (text) => { model = k.csvModel(text, 'auto', true); model.text = text; };
    load(lib.source(file).text(CSV_READ_LIMIT_BYTES).text);
    if (model.parsed.rows.length === 0) { root.append(Fam.ui.emptyState({ icon: 'table', title: 'Empty file', text: 'There are no rows to edit.' })); return; }
    const caps = lib.fileOps.capsOf(file, { family: 'csv', rowCount: model.rowCount, readOnly: Boolean(file.readOnly) });
    const rowOf = (r) => model.parsed.rows[r + model.dataStart];
    const keyOf = (r, c) => (r + model.dataStart) + ':' + c;
    const original = (r, c) => (rowOf(r)[c] === undefined ? '' : rowOf(r)[c]);
    const valueOf = (r, c) => (edits.has(keyOf(r, c)) ? edits.get(keyOf(r, c)) : original(r, c));
    const exists = (r, c) => c < rowOf(r).length;
    // The same one-line status as the CSV preview (stats, read-only note) at the bottom; another read-only reason follows it.
    const status = k.statusLine();
    const paintStatus = () => {
      const parts = k.csvStatus(model, false);
      if (!caps.editable && !caps.tooManyRows) {
        if (parts.indexOf('Read-only') < 0) parts.push('Read-only');
        parts.push(caps.reason.replace(/^Read-only: /, '').replace(/\.$/, ''));
      }
      status.set(parts);
    };

    function buildText() {
      const changes = Array.from(edits, ([key, value]) => {
        const [row, col] = key.split(':').map(Number);
        const span = model.parsed.spans[row][col];
        const wasQuoted = /^"/.test(model.text.slice(span[0], span[1]));
        return { span, raw: k.encodeCell(value, model.delimiter, wasQuoted) };
      });
      return k.applyEdits(model.text, changes);
    }
    function currentText() {
      savedCount = edits.size;
      return buildText();
    }

    let sourceHandle = null;
    const sourceHost = h('div', { class: 'fv-ed-source-host' });
    sourceHost.hidden = true;
    function showView(id) {
      const source = id === 'source';
      grid.hidden = source;
      status.hidden = source;
      sourceHost.hidden = !source;
      if (sourceHandle && sourceHandle.cleanup) sourceHandle.cleanup();
      sourceHandle = null;
      Fam.clear(sourceHost);
      if (source) {
        const current = Object.assign({}, file, { content: buildText(), generator: undefined });
        sourceHandle = lib.registry.renderSource(ctx, sourceHost, current, { view: 'source', layout: ctx.layout.get(), detection: lib.registry.detect(current) });
      }
      ctx.setScroller(source ? sourceHost : grid);
      edit.refreshActions();
    }
    const switcher = k.viewSwitch(ctx, { label: 'View', value: 'table', items: VIEWS, onChange: showView });
    ctx.onDispose(() => { if (sourceHandle && sourceHandle.cleanup) sourceHandle.cleanup(); });
    const edit = k.editSession(ctx, file, {
      leading: switcher.actions,
      text: currentText,
      changeNote: () => 'Saved. Only ' + k.count(savedCount, 'cell') + ' changed; delimiter, quoting and line endings kept.',
      committed(text) { load(text); edits.clear(); grid.repaint(); paintStatus(); },
      details: () => [['Format', k.csvFormatLabel(model)], ['Columns', k.num(model.columns)], ['Rows', k.num(model.rowCount)], ['Editing', caps.editable ? 'Cells can be edited' : caps.reason]],
    });

    function cellNode(r, c) {
      const isActive = active.r === r && active.c === c;
      const has = exists(r, c);
      const node = h('div', {
        id: cellId(gridId, r, c), role: 'gridcell', aria: { selected: String(isActive), colindex: c + 2, readonly: String(!caps.editable || !has) },
        class: ['fv-vt-cell', 'fv-gc', isActive ? 'is-active' : '', edits.has(keyOf(r, c)) ? 'is-edited' : '', has ? '' : 'is-missing'],
        on: { click: () => setActive(r, c), dblclick: () => startEdit(r, c) },
      });
      if (editing && editing.r === r && editing.c === c) node.append(inputNode(r, c));
      else node.textContent = Fam.text.safe(valueOf(r, c));
      return node;
    }
    function inputNode(r, c) {
      const input = h('input', {
        class: 'fv-cell-input', value: valueOf(r, c), aria: { label: model.labels[c] + ', row ' + (r + 1) }, autocomplete: 'off', spellcheck: 'false',
        on: {
          keydown: (e) => {
            if (e.key === 'Enter') { e.preventDefault(); commit(input.value); move(1, 0); } else if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); cancel(); } else if (e.key === 'Tab') { e.preventDefault(); commit(input.value); step(e.shiftKey ? -1 : 1); }
          },
          blur: () => commit(input.value),
        },
      });
      return input;
    }
    function commit(value) {
      if (!editing) return;
      const { r, c } = editing;
      editing = null;
      if (value === original(r, c)) edits.delete(keyOf(r, c)); else edits.set(keyOf(r, c), value);
      edit.setDirty(edits.size > 0);
      grid.repaint();
      grid.focus();
    }
    function cancel() { editing = null; grid.repaint(); grid.focus(); }
    function startEdit(r, c) {
      if (!caps.editable) { ctx.announce(caps.reason, 'polite'); return; }
      if (!exists(r, c)) return;
      setActive(r, c);
      editing = { r, c };
      grid.repaint();
      const input = grid.querySelector('.fv-cell-input');
      if (input) { input.focus(); input.select(); }
    }
    function setActive(r, c) {
      active.r = Math.min(Math.max(0, r), model.rowCount - 1);
      active.c = Math.min(Math.max(0, c), model.columns - 1);
      grid.setAttribute('aria-activedescendant', cellId(gridId, active.r, active.c));
      grid.ensureRowVisible(active.r);
      const el = document.getElementById(cellId(gridId, active.r, active.c));
      if (el) el.scrollIntoView({ block: 'nearest', inline: 'nearest' });
    }
    const move = (dr, dc) => setActive(active.r + dr, active.c + dc);
    function step(dir) {
      const flat = active.r * model.columns + active.c + dir;
      const total = model.rowCount * model.columns;
      if (flat >= 0 && flat < total) setActive(Math.floor(flat / model.columns), flat % model.columns);
    }
    function keyDown(e) {
      if (editing) return;
      const page = grid.pageRows();
      const table = { ArrowUp: [-1, 0], ArrowDown: [1, 0], ArrowLeft: [0, -1], ArrowRight: [0, 1], PageUp: [-page, 0], PageDown: [page, 0] }[e.key];
      if (table) { e.preventDefault(); move(table[0], table[1]); return; }
      if (e.key === 'Home') { e.preventDefault(); setActive(e.ctrlKey ? 0 : active.r, 0); } else if (e.key === 'End') { e.preventDefault(); setActive(e.ctrlKey ? model.rowCount - 1 : active.r, model.columns - 1); } else if (e.key === 'Enter' || e.key === 'F2') { e.preventDefault(); startEdit(active.r, active.c); } else if (e.key === 'Tab') {
        const before = active.r * model.columns + active.c;
        step(e.shiftKey ? -1 : 1);
        if (active.r * model.columns + active.c !== before) e.preventDefault();
      }
    }

    const grid = k.virtualTable({
      role: 'grid', label: 'Cells of ' + file.name, columns: model.labels, rowCount: model.rowCount, disposer, cellNode,
      ...k.fitColumns(model.labels, model.parsed.rows.slice(model.dataStart)),
    });
    grid.addEventListener('keydown', keyDown);
    grid.setAttribute('aria-activedescendant', cellId(gridId, 0, 0));
    root.append(grid, sourceHost, status);
    paintStatus();
    grid.title = 'Enter edits a cell, Esc cancels, Tab moves to the next cell';
    ctx.setScroller(grid);
    ctx.onLayout(() => edit.refreshActions());
  }
}(window.Fam = window.Fam || {}));
