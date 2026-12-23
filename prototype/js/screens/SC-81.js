(function (Fam) {
  'use strict';
  // SC-81 Report a problem (sheet, M3; the log behind it is M1). The user reviews a redacted preview and submits on
  // GitHub with their own account: nothing is sent from the app. Opening the page is simulated ("Would open the browser");
  // the link it would open is kept in ui.SC-81.opened. Catalogue, layout and link: sessions-20; redaction: sessions-19.
  const h = Fam.h;
  const report = () => Fam.lib.system.problemReport;
  const redaction = () => Fam.lib.system.redaction;

  const PATH = 'ui.SC-81';
  const NONE = 'none';
  const PREVIEW_DELAY_MS = 150;
  const TWO_PANES_MIN_WIDTH_DP = 840;
  const NOTE_ROWS = 3;
  const TEXT = Object.freeze({
    title: 'Report a problem',
    public: 'Issues are public. Anyone can read what you submit.',
    nothingSent: 'Nothing is sent from the app. You review and submit on GitHub with your own account.',
    empty: 'No problem recorded yet. You can still describe one.',
    problem: 'Problem',
    none: 'None of these',
    noneHelp: 'Describe it yourself',
    feature: 'Feature',
    note: 'What happened? (optional)',
    noteHelp: 'Hidden values are removed from your note too. The note is never cut.',
    preview: 'Preview',
    previewLabel: 'Report text as it will be sent',
    hideField: 'Text to hide',
    hide: 'Hide',
    unhide: 'Show the last hidden text again',
    attachments: 'Attachments',
    saveCopy: 'Save a copy',
    blackOut: 'Black out',
    remove: 'Remove',
    add: 'Add a screenshot',
    imageWarning: 'Screenshots are not hidden automatically. Black out anything private.',
    check: 'Check before attaching',
    blocked: 'Screenshots of Familiar are blocked while Protect all screens is on.',
    privacy: 'Open privacy settings',
    badImage: 'That file is not a picture Familiar can read.',
    confirm: 'I checked the preview and the images',
    confirmHelp: 'Needed before the issue page can open. Any change clears it.',
    copy: 'Copy report',
    open: 'Open issue page',
    opening: 'Opening…',
    save: 'Save report',
    offline: 'You are offline. Save the report and open the issue page when you are back online.',
    noBrowser: 'No browser found. Copy the link instead.',
    copyLink: 'Copy link',
    copied: 'Copied',
    copyFailed: 'Could not copy. Save the report instead.',
    wouldOpen: 'Would open the browser',
    tooLong: 'The report is too long for a link. It is on your clipboard: paste it where the page asks.',
    afterTitle: 'On the issue page',
    after: ['Attach familiar-diagnostics.md and your screenshots.', 'Review the text.', 'Submit.'],
    typedOnPage: 'Text you add on the GitHub page is not hidden automatically.',
    saveDiagnostics: 'Save diagnostics again',
    close: 'Close',
  });

  // The typed words stay in memory (problemReport.draft); the store holds choices and the blacked-out pictures only.
  const readDraft = () => Object.assign({ pick: null, feature: 'other', files: [], diagnostics: false, shots: 0 }, Fam.store.get(PATH), report().draft());
  const patchDraft = (partial) => Fam.store.patch(PATH, partial);

  // The problem asked for by an error row, else the newest one; a saved choice stays while its entry is in the log.
  function firstPick(problems, draft, code) {
    if (code) {
      const asked = problems.find((p) => p.code === code);
      return asked ? asked.key : NONE;
    }
    if (draft.pick === NONE || problems.some((p) => p.key === draft.pick)) return draft.pick;
    return problems.length ? problems[0].key : NONE;
  }

  const bytesOf = (text) => new TextEncoder().encode(text).length;
  const saveFile = (fileName, sizeBytes, mime) => Fam.ui.open('SC-79', { mode: 'save', fileName, sizeBytes, mime }).closed.then((result) => {
    if (!result || !result.saved) return false;
    Fam.ui.toast({ text: 'Saved ' + result.fileName + '.', tone: 'success' });
    return true;
  });
  const copyText = (text) => Fam.lib.system.onboarding.copyText(text);
  const toastCopied = (ok) => Fam.ui.toast(ok ? { text: TEXT.copied, tone: 'success' } : { text: TEXT.copyFailed, tone: 'error' });
  const heading = (text) => h('h3', { class: 'sc81-heading' }, text);

  const entryOf = (problems, key) => problems.find((p) => p.key === key) || null;

  // The recorded problems as radios, newest first, then "None of these" with the feature list.
  function problemChoice(onChange) {
    const listHost = h('div', { class: 'sc81-problems' });
    const feature = Fam.ui.select({
      label: TEXT.feature, showLabel: true, value: readDraft().feature,
      options: report().features().map((f) => ({ value: f.id, label: f.label, icon: 'list-selection' })),
      onChange: (value) => { patchDraft({ feature: value }); onChange(); },
    });
    function paint(problems) {
      const pick = readDraft().pick;
      feature.el.hidden = pick !== NONE;
      if (!problems.length) {
        listHost.replaceChildren(h('p', { class: 'sc81-empty' }, TEXT.empty));
        return;
      }
      const options = problems.map((p) => ({
        value: p.key, label: p.cause + ' → ' + p.effect, icon: p.severity === 'warning' ? 'warning' : 'error',
        text: Fam.format.dateTime(p.lastSeen) + ' · ' + Fam.format.count(p.count, 'time'),
      })).concat([{ value: NONE, label: TEXT.none, text: TEXT.noneHelp, icon: 'edit' }]);
      const group = Fam.ui.radioGroup({
        label: TEXT.problem, options, value: pick,
        onChange: (value) => { patchDraft({ pick: value }); feature.el.hidden = value !== NONE; onChange(); },
      });
      listHost.replaceChildren(heading(TEXT.problem), group.el);
    }
    return { nodes: [listHost, feature.el], paint };
  }

  // The title and body as they will be sent, hidden values as chips, and the way to hide more.
  function previewPanel(onChange) {
    const summaryText = h('span');
    const count = h('p', { class: 'sc81-count', role: 'status' });
    const title = h('p', { class: 'sc81-title' });
    const body = h('pre', { class: 'sc81-body', tabindex: '0', aria: { label: TEXT.previewLabel } });
    const field = Fam.ui.textField({ label: TEXT.hideField, showLabel: true });
    const unhide = Fam.ui.button({ label: TEXT.unhide, variant: 'text', onClick: () => { report().editDraft({ hide: readDraft().hide.slice(0, -1) }); onChange(); } });

    function takeSelection() {
      const selection = window.getSelection();
      const text = selection && body.contains(selection.anchorNode) && body.contains(selection.focusNode) ? selection.toString().trim() : '';
      if (text) field.set(text);
    }
    function hide() {
      const text = field.value().trim();
      if (!text) return;
      report().editDraft({ hide: readDraft().hide.concat([text]) });
      field.set('');
      onChange();
    }
    body.addEventListener('pointerup', takeSelection);
    body.addEventListener('keyup', takeSelection);

    const el = h('details', { class: 'sc81-preview' },
      h('summary', { class: 'sc81-summary' }, summaryText, Fam.icon('chevron-down', { size: 12 })),
      h('div', { class: 'sc81-preview__content' },
        count, title, body,
        h('div', { class: 'sc81-hide' }, field.el, Fam.ui.button({ label: TEXT.hide, icon: 'eye-closed', variant: 'tonal', onClick: hide })),
        unhide));

    function paint(current) {
      const summary = redaction().summary(current.report.hidden);
      summaryText.textContent = TEXT.preview + ' · ' + summary;
      if (count.textContent !== summary) count.textContent = summary;
      title.textContent = 'Title: ' + current.report.title;
      body.replaceChildren(...redaction().segments(current.body).map((part) => (part.chip ? h('mark', { class: 'sc81-chip' }, part.text) : part.text)));
      unhide.hidden = readDraft().hide.length === 0;
    }
    return { el, paint };
  }

  const fileButton = (label, name, onClick) => {
    const button = Fam.ui.button({ label, variant: 'text', onClick });
    button.setAttribute('aria-label', label + ' ' + name);
    button.dataset.noAutoIcon = '';
    return button;
  };

  function fileRow(name, hint, actions) {
    return h('li', { class: 'sc81-file' },
      Fam.icon(hint ? 'file-media' : 'file', { size: 16 }),
      h('span', { class: 'sc81-file__name' }, h('span', null, name), hint ? h('span', { class: 'sc81-file__hint' }, hint) : null),
      h('span', { class: 'sc81-file__actions' }, actions));
  }

  // The diagnostics file and the pictures. o: {diagnosticsText() -> the file's text as it stands, onChange(), onPrivacy()}.
  function attachments(o) {
    const list = h('ul', { class: 'sc81-files' });
    const error = h('p', { class: 'sc81-error', role: 'alert', hidden: true }, TEXT.badImage);

    function saveDiagnostics() {
      const text = o.diagnosticsText();
      return saveFile(report().DIAGNOSTICS_FILE, bytesOf(text), 'text/markdown').then((saved) => {
        if (saved) { patchDraft({ diagnostics: true }); o.onChange(); }
      });
    }
    const changed = () => { paint(); o.onChange(); };

    // Every picture passes the editor, so only its re-encoded copy (no metadata) is ever listed.
    function edit(blob, name) {
      error.hidden = true;
      return Fam.lib.files.blackout.open(blob).then((png) => {
        if (!png) return;
        const draft = readDraft();
        const known = draft.files.find((f) => f.name === name);
        const files = known
          ? draft.files.map((f) => (f.name === name ? { name, blob: png, revision: f.revision + 1 } : f))
          : draft.files.concat([{ name: 'screenshot-' + (draft.shots + 1) + '.png', blob: png, revision: 1 }]);
        patchDraft({ files, shots: known ? draft.shots : draft.shots + 1 });
        changed();
      }, () => { error.hidden = false; });
    }

    const chooser = h('input', {
      type: 'file', accept: 'image/*', class: 'sc81-chooser', hidden: true,
      on: { change: () => { const file = chooser.files[0]; chooser.value = ''; if (file) edit(file, null); } },
    });
    const add = Fam.ui.button({ label: TEXT.add, icon: 'add', variant: 'tonal', onClick: () => chooser.click() });

    const screenshotRow = (file) => fileRow(file.name, TEXT.check, [
      fileButton(TEXT.blackOut, file.name, () => edit(file.blob, file.name)),
      fileButton(TEXT.saveCopy, file.name, () => saveFile(file.name, file.blob.size, 'image/png')),
      fileButton(TEXT.remove, file.name, () => {
        patchDraft({ files: readDraft().files.filter((f) => f.name !== file.name) });
        changed();
        add.focus();
      }),
    ]);

    function paint() {
      const diagnostics = report().DIAGNOSTICS_FILE;
      list.replaceChildren(
        fileRow(diagnostics, null, fileButton(TEXT.saveCopy, diagnostics, saveDiagnostics)),
        ...readDraft().files.map(screenshotRow));
    }

    const blocked = Fam.store.get('app.protectScreens') === true
      ? h('p', { class: 'sc81-note' }, TEXT.blocked + ' ', Fam.ui.button({ label: TEXT.privacy, variant: 'text', onClick: o.onPrivacy }))
      : null;
    const el = h('section', { class: 'sc81-attach', aria: { label: TEXT.attachments } },
      heading(TEXT.attachments), list, add, chooser, error, h('p', { class: 'sc81-note' }, TEXT.imageWarning), blocked);
    return { el, paint };
  }

  // A wrapping notice (the one-line banner would cut these instructions off).
  function notices() {
    const el = h('div', { class: 'sc81-notices' });
    function show(spec) {
      el.replaceChildren();
      if (!spec) return;
      el.append(h('div', { class: 'sc81-notice', role: spec.tone === 'error' ? 'alert' : 'status', dataset: { tone: spec.tone } },
        Fam.icon(spec.tone, { size: 16 }), h('p', null, spec.text), spec.action || null));
    }
    return { el, show };
  }

  // What is left to do on GitHub, shown once the page was opened, in place of the form. o: {link, diagnostics, files, onClose}.
  function afterCard(o) {
    const diagnostics = Fam.ui.button({
      label: TEXT.saveDiagnostics, icon: 'save', variant: 'tonal',
      onClick: () => saveFile(report().DIAGNOSTICS_FILE, bytesOf(o.diagnostics), 'text/markdown'),
    });
    const copies = [diagnostics].concat(o.files.map((file) => fileButton(TEXT.saveCopy, file.name, () => saveFile(file.name, file.blob.size, 'image/png'))));
    return h('section', { class: 'sc81-after', tabindex: '-1', aria: { label: TEXT.afterTitle } },
      heading(TEXT.afterTitle),
      o.link.clipboard ? h('p', null, TEXT.tooLong) : null,
      h('ol', null, TEXT.after.map((step) => h('li', null, step))),
      h('p', { class: 'sc81-typed' }, TEXT.typedOnPage),
      h('div', { class: 'sc81-after__actions' }, copies, Fam.ui.button({ label: TEXT.close, variant: 'text', onClick: o.onClose })));
  }

  // The report of the draft as it stands, and a signature that changes with anything the user confirmed.
  function buildReport(problems, names) {
    const draft = readDraft();
    const built = report().render({
      problem: entryOf(problems, draft.pick), feature: draft.feature, note: draft.note, hide: draft.hide,
      environment: report().environment(), names,
      files: (draft.diagnostics ? [report().DIAGNOSTICS_FILE] : []).concat(draft.files.map((f) => f.name)),
    });
    const body = report().bodyOf(built);
    return { report: built, body, signature: JSON.stringify([built.title, body, draft.files.map((f) => f.name + ':' + f.revision)]) };
  }

  const problemsNow = () => (Fam.store.get('ui.forceState') === 'empty' ? [] : report().problems());

  // The preview, the confirmation and the footer: what may be sent, and the ways to send it.
  function createSender(ctx, o) {
    const forced = () => Fam.store.get('ui.forceState');
    let current = null;
    let confirmedFor = null;
    let timer = null;

    const preview = previewPanel(refresh);
    const confirm = Fam.ui.checkboxRow({
      label: TEXT.confirm, text: TEXT.confirmHelp, icon: 'check',
      onChange: (on) => { flush(); confirmedFor = on ? current.signature : null; confirm.set(on); syncActions(); },
    });
    const copy = Fam.ui.button({ label: TEXT.copy, icon: 'copy', variant: 'text', onClick: copyReport });
    const save = Fam.ui.button({ label: TEXT.save, icon: 'save', variant: 'filled', onClick: saveReport });
    const open = Fam.ui.button({ label: TEXT.open, icon: 'link-external', variant: 'filled', onClick: openIssue });

    function unconfirm() { confirmedFor = null; confirm.set(false); }
    function cancelTimer() { if (timer !== null) { window.clearTimeout(timer); timer = null; } }
    function refresh() {
      cancelTimer();
      if (o.isSent()) return;
      current = o.build();
      preview.paint(current);
      if (confirmedFor !== current.signature) unconfirm();
      syncActions();
    }
    // Typing repaints after a pause; the confirmation goes at once.
    function schedule() {
      cancelTimer();
      unconfirm();
      syncActions();
      timer = window.setTimeout(() => { timer = null; refresh(); }, PREVIEW_DELAY_MS);
    }
    function flush() { if (timer !== null || !current) refresh(); }
    const latest = () => { flush(); return current; };

    function syncActions() {
      const offline = forced() === 'offline';
      const opening = forced() === 'loading';
      open.disabled = opening || !current || confirmedFor !== current.signature;
      open.classList.toggle('fam-btn--tonal', offline);
      open.classList.toggle('fam-btn--filled', !offline);
      open.querySelector('.fam-btn__label').textContent = opening ? TEXT.opening : TEXT.open;
      save.hidden = !offline;
    }

    function copyReport() { copyText(report().reportFile(latest().report)).then(toastCopied); }
    function saveReport() {
      const text = report().reportFile(latest().report);
      saveFile(report().REPORT_FILE, bytesOf(text), 'text/markdown');
    }

    // Only the previewed and confirmed report opens: a pending edit repaints first and clears the confirmation.
    function openIssue() {
      const shown = latest();
      if (confirmedFor !== shown.signature) return;
      const link = report().linkOf(shown.report);
      if (forced() === 'error') {
        const copyLink = Fam.ui.button({ label: TEXT.copyLink, icon: 'copy', variant: 'text', onClick: () => copyText(link.url).then(toastCopied) });
        o.notice.show({ tone: 'error', text: TEXT.noBrowser, action: copyLink });
        return;
      }
      if (!link.clipboard) { o.onOpened(link); return; }
      copyText(link.clipboard).then((ok) => {
        if (ok) o.onOpened(link); else o.notice.show({ tone: 'error', text: TEXT.copyFailed });
      });
    }

    ctx.onDispose(cancelTimer);
    return { preview: preview.el, confirm: confirm.el, actions: [copy, save, open], refresh, schedule, latest };
  }

  function render(ctx) {
    const code = ctx.params.code;
    const names = report().names();
    const asked = code && report().CATALOGUE[code];
    let problems = problemsNow();
    const pick = firstPick(problems, readDraft(), code);
    patchDraft({ pick, feature: asked && pick === NONE ? asked[0] : readDraft().feature, opened: null });

    const notice = notices();
    let sent = false;
    const sender = createSender(ctx, {
      notice,
      build: () => buildReport(problems, names),
      isSent: () => sent,
      onOpened: showSent,
    });
    const choice = problemChoice(sender.refresh);
    const attached = attachments({
      diagnosticsText: () => report().diagnosticsFile(sender.latest().report, problems),
      onChange: sender.refresh,
      onPrivacy: () => { ctx.close(); Fam.router.push('SC-39', { section: 'privacy' }); },
    });
    const note = Fam.ui.textField({
      label: TEXT.note, showLabel: true, multiline: true, rows: NOTE_ROWS, value: readDraft().note, helper: TEXT.noteHelp,
      onInput: (value) => { report().editDraft({ note: value }); sender.schedule(); },
    });

    const syncOffline = () => notice.show(Fam.store.get('ui.forceState') === 'offline' ? { tone: 'warning', text: TEXT.offline } : null);
    const relist = () => {
      if (sent) return;
      problems = problemsNow();
      patchDraft({ pick: firstPick(problems, readDraft()) });
      choice.paint(problems);
      sender.refresh();
    };

    ctx.body.append(h('div', { class: 'sc81' },
      h('div', { class: 'sc81-intro' },
        h('p', { class: 'sc81-public' }, Fam.icon('globe', { size: 16 }), h('span', null, TEXT.public)),
        h('p', { class: 'sc81-note' }, TEXT.nothingSent),
        notice.el),
      h('div', { class: 'sc81-what' }, choice.nodes, note.el),
      sender.preview,
      h('div', { class: 'sc81-rest' }, attached.el, sender.confirm)));
    ctx.dock.append(...sender.actions);

    // The page is open: the typed words are forgotten and the form gives way to what is left to do.
    function showSent(link) {
      const last = sender.latest();
      const card = afterCard({
        link, diagnostics: report().diagnosticsFile(last.report, problems), files: readDraft().files, onClose: () => ctx.close(),
      });
      sent = true;
      report().clearDraft();
      Fam.store.set(PATH, { opened: link });
      ctx.body.replaceChildren(card);
      ctx.dock.replaceChildren();
      ctx.body.parentElement.dataset.panes = '1';
      card.focus();
      Fam.ui.toast({ text: TEXT.wouldOpen });
      ctx.announce(link.clipboard ? TEXT.tooLong : TEXT.wouldOpen, 'polite');
    }

    ctx.onLayout((layout) => {
      if (sent) return;
      const two = layout.width >= TWO_PANES_MIN_WIDTH_DP && layout.posture === 'flat';
      ctx.body.parentElement.dataset.panes = two ? '2' : '1';
      if (two) sender.preview.open = true;
      sender.refresh();
    });
    ctx.subscribe('ui.forceState', () => { syncOffline(); relist(); });
    ctx.subscribe(report().RING_PATH, () => { if (report().enabled()) relist(); });
    ctx.subscribe(report().SETTING_PATH, () => { if (!report().enabled()) ctx.close(); });

    choice.paint(problems);
    attached.paint();
    syncOffline();
    sender.refresh();
  }

  const SCRIPT_SESSION = 's01';
  const SCRIPT_ENTRY = 'is26-user';
  const SCRIPT_FAIL_AT_MS = 400;

  // IS-26: a message is not delivered; the bubble offers Retry and Report, and the problem is in the log.
  Fam.scripts.register('IS-26', {
    title: 'A send fails',
    description: 'A message of "Fix flaky login test" is not delivered; the row offers Report.',
    run(api) {
      const path = 'transcripts.' + SCRIPT_SESSION;
      api.store.update(path, (entries) => (entries || []).filter((e) => e.id !== SCRIPT_ENTRY));
      Fam.lib.chat.turns.append(SCRIPT_SESSION, { id: SCRIPT_ENTRY, type: 'user', text: 'Run the login tests again', send: 'sending' });
      report().action('composer.send');
      api.at(SCRIPT_FAIL_AT_MS, () => {
        api.store.patchById(path, SCRIPT_ENTRY, { send: 'failed' });
        report().record('send.failed', { state: 'working' });
      });
    },
  });

  Fam.registerScreen('SC-81', {
    title: TEXT.title,
    module: 'system',
    kind: 'sheet',
    size: 'md',
    render(ctx) {
      // Off is silent: there is no entry point, and a direct open closes itself.
      if (!report().enabled()) { Promise.resolve().then(() => ctx.close()); return; }
      render(ctx);
    },
  });
}(window.Fam = window.Fam || {}));
