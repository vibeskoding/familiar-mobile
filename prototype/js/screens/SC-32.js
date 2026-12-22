(function (Fam) {
  'use strict';
  // SC-32 Text editor: line numbers, light highlight (a transparent textarea over a highlighted mirror), find and replace,
  // undo and redo, soft wrap, explicit Save (no autosave) behind the SC-35 conflict guard, draft recovery, read-only states.
  // Esc, or Back, while dirty asks through SC-34. Expanded and wider panes show a live Markdown preview next to the text.
  // Params: ownerId, pathB64, readonly? ('1').
  const h = Fam.h;
  const lib = () => Fam.lib.files;
  const editing = () => Fam.lib.files.editing;
  const ops = () => Fam.lib.files.fileOps;

  const DRAFTS_PATH = 'ui.SC-32.drafts'; // {[computerId:path]: {text, at}}: survives a simulated app kill
  const READ_LIMIT_BYTES = 1024 * 1024;
  const MAX_HIGHLIGHT_LINES = 5000;
  const SPLIT_MIN_WIDTH = 640; // dp of editor area needed for the Markdown preview
  const EMPTY_LINE = '\u200b';
  const ENCODING = 'UTF-8';
  const NO_TEXT_REASON = 'This file cannot be edited as text.';
  const LOSSY_REASON = 'Saving would change bytes this editor cannot show.';
  const MIXED_EOL_REASON = 'Saving would change line endings this editor cannot show.';
  const GUTTER_PADDING_CH = 1; // the viewer's line-number column is the digits of the line count plus one character
  const GUTTER_CHARS = 5; // approximate gutter width in characters, for scrolling a match into view
  const BOM = '\ufeff';
  const READ_ONLY_PREFIX = /^Read-only: /;

  const wasKey = (e, key) => (e.ctrlKey || e.metaKey) && e.key.toLowerCase() === key;

  function mountEditor(ctx, el, root, file) {
    const k = lib().kit;
    const prefs = k.prefs('editor', file, { wrap: false });
    const draftKey = file.computerId + ':' + file.path;
    const source = lib().source(file);
    const raw = source.text(READ_LIMIT_BYTES);
    const hasBom = source.hasBom;
    const lineEnding = editing().detectEol(raw.text);
    const initial = editing().normalise(raw.text);
    const detection = lib().registry.detect(file);
    const caps = ops().capsOf(file, { family: detection.family, readOnly: ctx.params.readonly === '1' });
    const readReason = (caps.reason || (!caps.target ? NO_TEXT_REASON : '') || (!source.isValidUtf8 ? LOSSY_REASON : '')
      || (lineEnding.label === 'Mixed' ? MIXED_EOL_REASON : '') || (raw.truncated ? 'Only the first part of this file is loaded.' : '')).replace(READ_ONLY_PREFIX, '');
    const editable = !readReason;
    const tokenizer = initial.split('\n').length > MAX_HIGHLIGHT_LINES ? lib().tokenizers.get('plain') : lib().tokenizerFor(detection, initial);
    let history = editing().createHistory({ text: initial, start: 0, end: 0 });
    let typingRun = false;
    let lines = [];
    let lineStates = [tokenizer.init()]; // lineStates[i] = tokenizer state before line i
    let saved = initial;
    let note = 'Saved';
    let openedAt = file.mtime;
    let matches = [];

    const input = h('textarea', {
      class: 'sc32-input', spellcheck: 'false', autocapitalize: 'off', autocomplete: 'off', wrap: 'off', readonly: !editable,
      aria: { label: 'Text of ' + Fam.text.safe(file.name), readonly: String(!editable) },
      on: { input: (e) => onType(e), scroll: () => syncScroll() },
    });
    const mirror = h('pre', { class: 'sc32-hl', 'aria-hidden': 'true' });
    const editor = h('div', { class: 'sc32-ed' }, mirror, input);
    const preview = h('div', { class: 'files-md sc32-preview', hidden: true, aria: { label: 'Markdown preview' } });
    const panes = h('div', { class: 'sc32-panes', dataset: { split: 'false' } }, editor, preview);
    const notices = h('div', { class: 'sc32-notices' });
    const findStatus = h('span', { class: 'sc32-find__status', role: 'status' });
    const findInput = h('input', { class: 'fam-input', type: 'search', placeholder: 'Find', autocomplete: 'off', aria: { label: 'Find' }, on: { input: () => refreshMatches(true) } });
    const replaceInput = h('input', { class: 'fam-input', type: 'text', placeholder: 'Replace with', autocomplete: 'off', aria: { label: 'Replace with' } });
    const caseButton = Fam.ui.iconButton({ icon: 'case-sensitive', label: 'Match case', toggled: false, onClick: () => { caseButton.classList.toggle('is-toggled'); caseButton.setAttribute('aria-pressed', String(isCaseOn())); refreshMatches(true); } });
    const replaceRow = h('div', { class: 'sc32-find__row', hidden: true }, replaceInput,
      Fam.ui.iconButton({ icon: 'replace', label: 'Replace', disabled: !editable, onClick: () => replaceCurrent() }),
      Fam.ui.iconButton({ icon: 'check-all', label: 'Replace all', disabled: !editable, onClick: () => replaceEverywhere() }));
    const findBar = h('div', { class: 'sc32-find', role: 'search', hidden: true },
      h('div', { class: 'sc32-find__row' }, findInput, caseButton,
        Fam.ui.iconButton({ icon: 'arrow-up', label: 'Previous match', onClick: () => step(-1) }),
        Fam.ui.iconButton({ icon: 'arrow-down', label: 'Next match', onClick: () => step(1) }),
        findStatus, Fam.ui.iconButton({ icon: 'close', label: 'Close find', onClick: () => closeFind() })),
      replaceRow);
    let canSave = false;
    const encodingLabel = lineEnding.label + ' \u00b7 ' + ENCODING + (hasBom ? ' with BOM' : '');
    const sizeNotice = h('p', { class: 'sc32-size', role: 'status', hidden: true });
    root.append(notices, sizeNotice, findBar, panes);
    // One quiet status line at the bottom (read-only reason, change on the computer); no toolbar: Undo and Save are app bar icons.
    ctx.dock.hidden = true;
    // A change made on the computer after the file was opened: a passive note until Save opens the conflict dialog (IS-08).
    const remoteNote = h('p', { class: 'sc32-ro', role: 'status', hidden: true }, Fam.icon('info', { size: 16 }), 'Changed on the computer');
    ctx.dock.append(remoteNote);
    if (!editable) ctx.dock.append(h('p', { class: 'sc32-ro' }, Fam.icon('lock', { size: 16, label: 'Read-only' }), ops().readOnlyText(readReason)));
    if (raw.truncated) notices.append(Fam.ui.banner({ tone: 'info', text: 'Showing the first ' + Fam.format.bytes(READ_LIMIT_BYTES) + ' of ' + Fam.format.bytes(raw.totalBytes) + '.' }));
    const isCaseOn = () => caseButton.classList.contains('is-toggled');

    // ---- text and mirror ---------------------------------------------------------------------------------------------
    const lineNode = (text, n, state) => {
      const out = tokenizer.line(text, state);
      return { node: h('div', { class: 'sc32-line', dataset: { n } }, out.nodes.length ? out.nodes : EMPTY_LINE), state: out.state };
    };
    // Repaints only the lines that changed: the common head always; the common tail too when the tokenizer keeps no state
    // between lines. `full` rebuilds everything (used to clear find marks). O(changed lines) DOM, O(n) comparison.
    function paintMirror(text, full) {
      const next = text.split('\n');
      if (next.length > 1 && next[next.length - 1] === '') next.pop(); // like the viewer: no number for the line after the last newline
      root.style.setProperty('--sc32-digits', String(String(next.length).length + GUTTER_PADDING_CH));
      if (full) { lines = []; lineStates = [tokenizer.init()]; mirror.replaceChildren(); }
      let head = 0;
      while (head < lines.length && head < next.length && lines[head] === next[head]) head += 1;
      let tail = 0;
      if (tokenizer.stateless) {
        while (tail < lines.length - head && tail < next.length - head && lines[lines.length - 1 - tail] === next[next.length - 1 - tail]) tail += 1;
      }
      const oldCount = lines.length - head - tail;
      let state = head === 0 ? tokenizer.init() : lineStates[head];
      const fresh = [];
      const freshStates = [];
      for (let i = head; i < next.length - tail; i += 1) {
        const made = lineNode(next[i], i + 1, state);
        fresh.push(made.node);
        state = made.state;
        freshStates.push(state);
      }
      const anchor = mirror.children[head + oldCount] || null;
      for (let i = 0; i < oldCount; i += 1) mirror.children[head].remove();
      fresh.forEach((node) => mirror.insertBefore(node, anchor));
      if (next.length !== lines.length) for (let i = next.length - tail; i < next.length; i += 1) mirror.children[i].dataset.n = i + 1;
      lineStates.splice(head + 1, oldCount, ...freshStates);
      lines = next;
    }
    function paintPreview(text) { if (!preview.hidden) preview.replaceChildren(...lib().markdown.render(text)); }
    function syncScroll() { mirror.scrollTop = input.scrollTop; mirror.scrollLeft = input.scrollLeft; }
    const isDirty = () => input.value !== saved;

    function refresh() {
      const text = input.value;
      paintMirror(text, false);
      paintPreview(text);
      edit.setDirty(isDirty());
      const tooBig = isDirty() && editing().restoreEol(text, lineEnding.eol).length > ops().TEXT_EDIT_CAP_BYTES;
      sizeNotice.hidden = !tooBig;
      sizeNotice.textContent = tooBig ? 'Too large to save here: limit ' + Fam.format.bytes(ops().TEXT_EDIT_CAP_BYTES) + '.' : '';
      canSave = editable && isDirty() && !tooBig;
      syncActionState();
      if (!findBar.hidden) refreshMatches(false);
      syncScroll();
    }
    // Keeps the draft in step with the buffer: written while dirty, removed when the text equals the saved text.
    function afterEdit() {
      if (isDirty()) ctx.store.update(DRAFTS_PATH, (all) => Object.assign({}, all, { [draftKey]: { text: input.value, at: Fam.clock.now() } }));
      else clearDraft();
      refresh();
    }
    function clearDraft() {
      ctx.store.update(DRAFTS_PATH, (all) => { const next = Object.assign({}, all); delete next[draftKey]; return next; });
    }
    // A run of typed non-space characters is one undo step; whitespace, delete, paste and cut start a new one.
    function onType(e) {
      const typed = Boolean(e && e.inputType === 'insertText' && e.data && /\S/.test(e.data));
      history.push({ text: input.value, start: input.selectionStart, end: input.selectionEnd }, typed && typingRun);
      typingRun = typed;
      afterEdit();
    }
    // Replaces the whole buffer (restore, reload, undo): the new state goes on the undo stack when `record` is true.
    function setText(text, sel, record) {
      input.value = text;
      input.setSelectionRange(sel ? sel.start : text.length, sel ? sel.end : text.length);
      if (record) history.push({ text, start: input.selectionStart, end: input.selectionEnd });
      typingRun = false;
      afterEdit();
    }
    function travel(move) { const s = move(); setText(s.text, s, false); }

    function setWrap(on) {
      prefs.set({ wrap: on });
      root.classList.toggle('is-wrap', on);
      input.wrap = on ? 'soft' : 'off';
      renderActions();
    }

    // ---- find and replace --------------------------------------------------------------------------------------------
    function refreshMatches(jump) {
      matches = editing().findAll(input.value, findInput.value, isCaseOn());
      findStatus.textContent = !findInput.value ? '' : matches.length ? Fam.format.count(matches.length, 'match') : 'No matches';
      paintMirror(input.value, true);
      editing().linesOfIndexes(input.value, matches).forEach((n) => lib().markText(mirror.children[n], findInput.value));
      if (jump && matches.length) step(0);
    }
    function showMatch(at) {
      const start = matches[at];
      input.setSelectionRange(start, start + findInput.value.length);
      const lineEl = mirror.children[editing().lineOfIndex(input.value, start)];
      if (lineEl) {
        input.scrollTop = Math.max(0, lineEl.offsetTop - input.clientHeight / 2);
        const column = start - input.value.lastIndexOf('\n', start - 1) - 1;
        const charWidth = lineEl.scrollWidth / (lineEl.textContent.length + GUTTER_CHARS);
        input.scrollLeft = root.classList.contains('is-wrap') ? 0 : Math.max(0, (column + GUTTER_CHARS) * charWidth - input.clientWidth / 2);
      }
      findStatus.textContent = (at + 1) + ' of ' + matches.length;
    }
    // dir 1 = next after the caret, -1 = previous before it, 0 = first at or after the caret; wraps around.
    function step(dir) {
      if (!matches.length) return;
      const caret = dir < 0 ? input.selectionStart : input.selectionEnd;
      let at = dir < 0 ? matches.map((m) => m < caret).lastIndexOf(true) : matches.findIndex((m) => m >= (dir === 0 ? input.selectionStart : caret));
      if (at < 0) at = dir < 0 ? matches.length - 1 : 0;
      showMatch(at);
    }
    function replaceCurrent() {
      const selected = input.value.slice(input.selectionStart, input.selectionEnd);
      if (selected && editing().findAll(selected, findInput.value, isCaseOn()).length) {
        input.setRangeText(replaceInput.value, input.selectionStart, input.selectionEnd, 'end');
        onType();
      }
      step(1);
    }
    function replaceEverywhere() {
      const out = editing().replaceAll(input.value, findInput.value, replaceInput.value, isCaseOn());
      if (!out.count) return;
      setText(out.text, null, true);
      findStatus.textContent = 'Replaced ' + Fam.format.count(out.count, 'match');
      ctx.announce('Replaced ' + Fam.format.count(out.count, 'match'), 'polite');
    }
    function openFind(withReplace) {
      findBar.hidden = false;
      replaceRow.hidden = !(withReplace && editable);
      findInput.focus();
      findInput.select();
      refreshMatches(false);
    }
    function closeFind() { findBar.hidden = true; matches = []; paintMirror(input.value, true); input.focus(); }

    // ---- save, conflict guard, leaving ---------------------------------------------------------------------------------
    const edit = k.editSession(ctx, file, {
      text: () => (hasBom ? BOM : '') + editing().restoreEol(input.value, lineEnding.eol),
      changeNote: () => note,
      committed(text) { saved = editing().normalise(text.replace(BOM, '')); openedAt = Fam.clock.now(); clearDraft(); },
    });
    // Reload: the buffer becomes the computer's version; nothing is written (the file already holds that text).
    function loadRemote(remote) {
      saved = editing().normalise(remote.text);
      openedAt = remote.mtime;
      input.value = saved;
      history = editing().createHistory({ text: saved, start: 0, end: 0 });
      typingRun = false;
      clearDraft();
      refresh();
      Fam.ui.toast({ text: "Reloaded the computer's version" });
    }
    async function guardedSave() {
      if (!canSave) return edit.save();
      if (lib().isOffline(file.computerId)) { Fam.ui.toast({ text: 'Needs a connection to save.' }); return false; }
      const remote = ops().remoteChangeOf(file.computerId, file.path);
      if (!remote || remote.mtime <= openedAt) { note = 'Saved'; return edit.save(); }
      const res = await Fam.ui.open('SC-35', { ownerId: file.ownerId, pathB64: Fam.b64.encode(file.path), mine: input.value, baseMtime: openedAt }).closed;
      if (!res) return false;
      if (res.action === 'overwrite') { note = "Saved (overwrote the computer's version)"; return edit.save(); }
      if (res.action === 'reload') { loadRemote(remote); return true; }
      return false;
    }
    async function confirmLeave() {
      if (!isDirty()) return true;
      const choice = await Fam.ui.open('SC-34', { name: file.name }).closed;
      if (choice === 'save') return guardedSave();
      if (choice === 'discard') { clearDraft(); return true; }
      return false;
    }
    ctx.guardBack(confirmLeave);
    function showDetails() {
      const lines = [Fam.text.safe(file.relPath), 'Detected: ' + detection.label, Fam.format.bytes(file.size), encodingLabel].concat(editable ? [] : [ops().readOnlyText(readReason)]);
      Fam.ui.dialog({ title: 'Details', body: h('div', null, lines.map((line) => h('p', { class: 'fam-dialog__text' }, line))), actions: [{ label: 'Close', variant: 'text', autofocus: true }] });
    }
    // Undo and Save are the app bar icons (the shell shows two); everything else is in the menu.
    function renderActions() {
      const wrapOn = prefs.get().wrap;
      ctx.setActions([
        { icon: 'discard', label: 'Undo', onClick: () => { if (editable && history.canUndo()) travel(history.undo); } },
        { icon: 'save', label: 'Save', onClick: () => guardedSave() },
        { icon: 'redo', label: 'Redo', onClick: () => { if (editable && history.canRedo()) travel(history.redo); } },
        { icon: 'search', label: 'Find and replace', onClick: () => openFind(false) },
        { icon: 'word-wrap', label: wrapOn ? 'Turn off soft wrap' : 'Soft wrap', onClick: () => setWrap(!wrapOn) },
        { icon: 'info', label: 'Details', onClick: showDetails },
      ].concat(k.screenActions(file, 'text/plain')));
      syncActionState();
    }
    // The shell draws plain icon buttons: Save is enabled only when the buffer is dirty and may be saved, Undo when there is a step.
    function syncActionState() {
      const state = { Save: canSave, Undo: editable && history.canUndo() };
      Object.keys(state).forEach((name) => {
        const button = ctx.appbar.querySelector('button[aria-label="' + name + '"]');
        if (button) button.disabled = !state[name];
      });
    }
    renderActions();

    // ---- draft recovery --------------------------------------------------------------------------------------------------
    const draft = (ctx.store.get(DRAFTS_PATH) || {})[draftKey];
    if (draft && draft.text !== initial && editable) {
      const banner = h('div', { class: 'sc32-draft', role: 'status' },
        Fam.icon('history', { size: 16 }),
        h('span', { class: 'sc32-draft__text' }, 'Restore unsaved changes from ' + Fam.format.time(draft.at) + '?'),
        Fam.ui.button({ label: 'Restore', variant: 'text', onClick: () => { banner.remove(); setText(draft.text, null, true); } }),
        Fam.ui.button({ label: 'Discard', variant: 'text', onClick: () => { banner.remove(); clearDraft(); } }));
      notices.append(banner);
    }

    function syncRemoteNote() {
      const remote = ops().remoteChangeOf(file.computerId, file.path);
      remoteNote.hidden = !(remote && remote.mtime > openedAt);
      ctx.dock.hidden = remoteNote.hidden && editable;
    }
    ctx.subscribe(ops().REMOTE_PATH, syncRemoteNote);
    syncRemoteNote();

    // ---- wiring ------------------------------------------------------------------------------------------------------------
    input.value = initial;
    setWrap(prefs.get().wrap);
    paintMirror(initial);
    // Save, Find and Replace work whenever the editor is the visible screen, wherever the focus is.
    const shortcuts = { s: () => guardedSave(), f: () => openFind(false), h: () => openFind(true) };
    ctx.listen(document, 'keydown', (e) => {
      const run = (e.ctrlKey || e.metaKey) && shortcuts[e.key.toLowerCase()];
      if (!run || !ctx.isVisible() || Fam.ui.topOverlay()) return;
      e.preventDefault();
      run();
    });
    ctx.listen(el, 'keydown', (e) => {
      if (editable && e.target === input && wasKey(e, 'z')) { e.preventDefault(); travel(e.shiftKey ? history.redo : history.undo); } else if (editable && e.target === input && wasKey(e, 'y')) { e.preventDefault(); travel(history.redo); } else if (e.key === 'Escape' && !Fam.ui.topOverlay()) {
        e.stopPropagation();
        if (!findBar.hidden && findBar.contains(document.activeElement)) closeFind(); else Fam.router.back();
      }
    });
    const showPreview = detection.family === 'markdown';
    const observer = new ResizeObserver(() => {
      const split = showPreview && panes.clientWidth >= SPLIT_MIN_WIDTH;
      if (preview.hidden === !split) return;
      preview.hidden = !split;
      panes.dataset.split = String(split);
      paintPreview(input.value);
    });
    observer.observe(panes);
    ctx.onDispose(() => observer.disconnect());
    refresh();
  }

  Fam.registerScreen('SC-32', {
    title: (params) => Fam.text.safe(Fam.path.basename(params && params.pathB64 ? Fam.b64.decode(params.pathB64) : '') || 'Text editor'),
    module: 'files',
    wide: true,
    render(ctx, el) {
      const k = Fam.lib.files.kit;
      const file = k.fileOf(ctx.params);
      if (!file) { ctx.body.append(k.missing()); return; }
      const root = h('div', { class: 'sc32' });
      ctx.body.append(root);
      const build = () => {
        Fam.clear(root);
        if (!k.gate(root, file, build)) mountEditor(ctx, el, root, file);
      };
      build();
    },
  });

  // IS-08k: the app is killed while a file is open and changed; the draft comes back when the file is opened again.
  Fam.scripts.register('IS-08k', {
    title: 'Kill the app while editing',
    description: 'Closes the text editor without asking, as if the app was killed. Open the file again to see "Restore unsaved changes".',
    run(api) {
      api.at(0, () => {
        const top = api.router.current().top;
        if (!top || top.screen !== 'SC-32') { api.say('Open a file in the text editor and change it first.'); return; }
        api.router.reset();
        api.say('App killed. Open the file again to restore your draft.');
      });
    },
  });
}(window.Fam = window.Fam || {}));
