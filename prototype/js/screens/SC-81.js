(function (Fam) {
  'use strict';
  // SC-81 Report a bug (sheet, M3). Prepares an issue for the user to review; nothing is sent from the app.
  // Compact (redesign M1): placeholders are the labels, the body is a 36 dp field that grows to 40 % of the view, the
  // report block hides behind "Details (N lines)", and the footer is one row: [Copy] [Share]. Share is the simulated
  // "Open issue page" (toast "Would open the browser"); Copy puts the redacted report on the clipboard.
  // The draft (title and body) lives in the store under ui.SC-81, so it survives a close, a resize and a fold.

  const STORE_PATH = 'ui.SC-81';
  const BODY_MAX_CHARS = 6000; // proposal P-15
  const BODY_MAX_VIEW_SHARE = 0.4;
  const COUNTER_SHOWN_SHARE = 0.8; // the counter appears from 80 % of the cap
  const APP_VERSION = '0.4.0';
  const DEFAULT_TITLE = 'Familiar ' + APP_VERSION + ': ';
  const DEVICE_CLASS = Object.freeze({
    compact: 'Phone', medium: 'Foldable or small tablet', expanded: 'Tablet', large: 'Large tablet or desktop window',
  });

  const TEXT = Object.freeze({
    title: 'Report a bug',
    note: 'Opens the issue page in your browser; nothing is sent from the app.',
    titlePlaceholder: 'Title',
    bodyPlaceholder: 'What happened?',
    titleRequired: 'Add a short title.',
    diagnostics: 'Diagnostics: last 200 log lines, redacted. No prompt text, tool input or tokens.',
    details: (n) => 'Details (' + n + ' lines)',
    overLimit: (extra) => 'Over the limit by ' + extra.toLocaleString('en-US') + '. The extra text is cut. Attach the exported diagnostics file instead.',
    counter: (n) => n.toLocaleString('en-US') + ' of ' + BODY_MAX_CHARS.toLocaleString('en-US'),
    copy: 'Copy',
    share: 'Share',
    shareName: 'Share (opens the issue page)',
    opened: 'Would open the browser',
    copied: 'Copied',
    copyFailed: 'Could not copy',
  });

  const chars = (text) => Array.from(text);

  function environmentLines(layout) {
    return [
      'Familiar ' + APP_VERSION + ' (build 40)',
      'Android 15 (API level 35)',
      'Device class: ' + (DEVICE_CLASS[layout.sizeClass] || DEVICE_CLASS.compact),
      'Computer: Ubuntu 24.04, Claude Code 2.5.3',
    ];
  }

  function readDraft() {
    const saved = Fam.store.get(STORE_PATH) || {};
    return { title: typeof saved.title === 'string' ? saved.title : DEFAULT_TITLE, body: typeof saved.body === 'string' ? saved.body : '' };
  }

  // The text a user would paste into the issue: title, body cut to the cap, then the report block.
  function reportText(title, body, layout) {
    return [title.trim(), chars(body).slice(0, BODY_MAX_CHARS).join(''), '---'].concat(environmentLines(layout), [TEXT.diagnostics]).join('\n');
  }

  function growTo(textarea, maxPx) {
    textarea.style.height = 'auto';
    textarea.style.height = Math.min(textarea.scrollHeight, maxPx) + 'px';
  }

  Fam.registerScreen('SC-81', {
    title: TEXT.title,
    module: 'system',
    kind: 'sheet',
    size: 'md',
    render(ctx) {
      const draft = readDraft();
      let overLimit = false;

      const environment = Fam.h('pre', { class: 'sc81-env', tabindex: '0' });
      const counter = Fam.h('p', { class: 'sc81-counter' });
      const detailLines = environmentLines(Fam.layout.get()).length + 1;
      const titleField = Fam.ui.textField({
        label: TEXT.titlePlaceholder, value: draft.title,
        onInput: (value) => { Fam.store.patch(STORE_PATH, { title: value }); if (value.trim()) titleField.setError(''); },
      });
      const bodyField = Fam.ui.textField({
        label: TEXT.bodyPlaceholder, value: draft.body, multiline: true, rows: 1,
        onInput: (value) => { Fam.store.patch(STORE_PATH, { body: value }); paintCounter(value); fitBody(); },
      });
      bodyField.input.classList.add('sc81-body');

      function fitBody() { growTo(bodyField.input, Fam.layout.get().height * BODY_MAX_VIEW_SHARE); }

      function paintCounter(value) {
        const length = chars(value).length;
        const over = length > BODY_MAX_CHARS;
        counter.textContent = TEXT.counter(length);
        counter.hidden = length < BODY_MAX_CHARS * COUNTER_SHOWN_SHARE;
        counter.dataset.over = over ? 'true' : 'false';
        bodyField.setError(over ? TEXT.overLimit(length - BODY_MAX_CHARS) : '');
        if (over && !overLimit) ctx.announce(TEXT.overLimit(length - BODY_MAX_CHARS), 'polite');
        overLimit = over;
      }

      function share() {
        if (!titleField.value().trim()) { titleField.setError(TEXT.titleRequired); titleField.input.focus(); return; }
        Fam.ui.toast({ text: TEXT.opened });
      }

      function copy() {
        const text = reportText(titleField.value(), bodyField.value(), Fam.layout.get());
        const write = navigator.clipboard && navigator.clipboard.writeText ? navigator.clipboard.writeText(text) : Promise.reject(new Error('no clipboard'));
        write.then(() => Fam.ui.toast({ text: TEXT.copied, tone: 'success' }), () => Fam.ui.toast({ text: TEXT.copyFailed, tone: 'error' }));
      }

      ctx.onLayout((layout) => { environment.textContent = environmentLines(layout).join('\n'); fitBody(); });
      paintCounter(draft.body);

      const shareButton = Fam.ui.button({ label: TEXT.share, variant: 'filled', onClick: share });
      shareButton.setAttribute('aria-label', TEXT.shareName);

      ctx.body.append(Fam.h('div', { class: 'sc81' },
        Fam.h('p', { class: 'sc81-note' }, TEXT.note),
        titleField.el,
        bodyField.el,
        counter,
        Fam.h('details', { class: 'sc81-details' },
          Fam.h('summary', { class: 'sc81-summary' }, TEXT.details(detailLines), Fam.icon('chevron-down', { size: 12 })),
          environment,
          Fam.h('p', { class: 'sc81-diagnostics' }, TEXT.diagnostics))));
      ctx.dock.append(Fam.ui.button({ label: TEXT.copy, variant: 'text', onClick: copy }), shareButton);
      fitBody();
    },
  });
}(window.Fam = window.Fam || {}));
