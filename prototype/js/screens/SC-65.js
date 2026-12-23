(function (Fam) {
  'use strict';
  // SC-65 About, usage and diagnostics. Tabs: About (version, licences, what it connects to), Usage (on-device
  // counters, reset), Diagnostics (redacted log, simulated export through SC-79, Report a problem through SC-81).
  const h = Fam.h;
  const sys = () => Fam.lib.system;

  const TAB_PATH = 'ui.SC-65.tab';
  const LOG_ALL_PATH = 'ui.SC-65.logAll';
  const LOG_PREVIEW_LINES = 20;
  const DEFAULT_TAB = 'about';
  const TOAST_MS = 4000;
  const TABS = [
    { id: 'about', label: 'Info' },
    { id: 'usage', label: 'Usage' },
    { id: 'diagnostics', label: 'Diagnostics' },
  ];

  const WORKS_WITH = 'Works with Claude Code.';
  const DISCLAIMER = 'Familiar is an independent, unofficial project. It is not affiliated with, endorsed by, or sponsored by Anthropic. Claude and Claude Code are trademarks of Anthropic PBC.';
  const CONNECTS_TO = [
    'Your computers, over SSH: only the ones you add.',
    'The update server releases.vibeskoding.com (example): once a day while Check for updates is on. It sees your IP address and the app version.',
  ];
  const STORED_ON_PHONE = 'Computer profiles, SSH keys (in the Android Keystore), settings, cached lists and previews, and the usage counters below. Nothing is sent anywhere.';
  const LINKS = [
    { label: 'GitHub Sponsors', url: 'github.com/sponsors/ifundeasy' },
    { label: 'Saweria', url: 'saweria.co/ifundeasy' },
    { label: 'Familiar for Visual Studio Code', url: 'marketplace.visualstudio.com/items?itemName=vibeskoding.familiar' },
  ];
  const LICENCES = [
    { name: 'Familiar', licence: 'MIT', text: 'Copyright (c) 2026 Vibeskoding. Permission is granted, free of charge, to use, copy, modify, merge, publish, distribute, sublicense and sell copies of the software, under the conditions of the MIT licence, which must be included in all copies.' },
    { name: 'Material Symbols', licence: 'Apache-2.0', text: 'Icons: Material Symbols by Google, https://fonts.google.com/icons, licensed under the Apache License 2.0 (https://www.apache.org/licenses/LICENSE-2.0). A subset is embedded as SVG paths; no other changes.' },
    { name: 'Material Icon Theme', licence: 'MIT', text: 'File and folder icons: Material Icon Theme, Copyright (c) Material Extensions, MIT licence. A subset is embedded as SVG; colours unchanged.' },
    { name: 'VS Code colours', licence: 'MIT', text: 'Colour values taken from the colour registry of Visual Studio Code, Copyright (c) Microsoft Corporation, MIT licence.' },
  ];
  const NOTICE_PARAGRAPHS = [
    'Familiar for Mobile. Copyright (c) 2026 Vibeskoding. Released under the MIT licence.',
    'Familiar is an independent, unofficial app. It contains no code, images or other material from the makers of Claude Code, and it never uses, stores or forwards their account credentials or session tokens.',
    'Product names belong to their respective owners and are used only to describe compatibility.',
  ];
  const USAGE_EXPLANATION = 'These numbers stay on this phone. Nothing is sent anywhere.';
  const EXPORT_CONTENTS = [
    'App and computer versions',
    'Connection check results',
    'The connection health log',
    'The last 1,000 log lines, redacted',
  ];
  const REDACTION_EXPLANATION = 'Prompts, tool input, file text, tokens, identifiers and computer names are removed before anything is shown or saved.';

  const note = (text) => h('p', { class: 'sc65__note' }, text);
  function section(title, key, ...children) {
    const id = Fam.id('sc65-s');
    return h('section', { class: 'sc65__section', aria: { labelledby: id } }, h('h3', { class: 'sc65__section-title', id }, sys().rowIcon(key), title), children);
  }
  // A one-line disclosure row: the heading stays visible, the body opens on demand.
  function disclosure(title, key, ...children) {
    return h('details', { class: 'sc65__disclosure' }, h('summary', null, sys().rowIcon(key), title), h('div', { class: 'sc65__disclosure-body' }, children));
  }
  const iconRow = (key, node) => sys().iconRow(key, node);
  const forceState = () => Fam.store.get('ui.forceState');

  // ---- About ----
  function linkButton(link) {
    return Fam.ui.button({
      label: link.label, icon: 'link-external', variant: 'text',
      onClick: () => Fam.ui.toast({ text: 'Would open ' + link.url + ' in your browser.', durationMs: TOAST_MS }),
    });
  }

  // A 36 dp row: name, licence on the right, chevron; the licence text opens below.
  function licenceItem(item) {
    return h('details', { class: 'sc65__licence' },
      h('summary', null,
        sys().rowIcon('licences'),
        h('span', { class: 'sc65__licence-name' }, item.name),
        h('span', { class: 'sc65__licence-id' }, item.licence),
        h('span', { class: 'sc65__chevron' }, Fam.icon('chevron-right', { size: 16 }))),
      h('p', null, item.text));
  }

  function buildAbout(ctx) {
    const release = sys().release;
    const updates = h('p', { class: 'sc65__updates' });
    const updatesRow = iconRow('updates', updates);
    const syncUpdates = () => {
      updatesRow.hidden = sys().settings.get('settings.updateCheck') !== false;
      updates.textContent = 'Updates off';
    };
    ctx.subscribe('settings.updateCheck', syncUpdates, { immediate: true });
    return h('div', { class: 'sc65__panel' },
      iconRow('version', h('p', { class: 'sc65__version' }, 'Familiar ' + release.current + ' (' + release.build + ') · MIT')),
      updatesRow,
      h('p', { class: 'sc65__disclaimer' }, WORKS_WITH + ' ' + DISCLAIMER),
      disclosure('What Familiar connects to', 'connects', h('ul', null, CONNECTS_TO.map((text) => h('li', null, text)))),
      disclosure('Stored on this phone', 'stored', h('p', null, STORED_ON_PHONE)),
      section('Support and links', 'links', h('div', { class: 'sc65__links' }, LINKS.map(linkButton)),
        note('Links open in your browser only after you tap them.')),
      section('Open-source licences', 'licences', LICENCES.map(licenceItem),
        h('details', { class: 'sc65__licence' }, h('summary', null, sys().rowIcon('licences'), h('span', { class: 'sc65__licence-name' }, 'NOTICE'), h('span', { class: 'sc65__chevron' }, Fam.icon('chevron-right', { size: 16 }))), NOTICE_PARAGRAPHS.map((text) => h('p', null, text)))));
  }

  // ---- Usage ----
  function usageRows(u, computers) {
    const usage = sys().usage;
    const perDay = (bytes) => Fam.format.bytes(Math.round(bytes / usage.DAYS_PER_WEEK)) + ' per day';
    const computerName = (id) => {
      const found = computers.find((c) => c.id === id);
      return found ? Fam.text.safe(found.name) : id;
    };
    const rows = [
      ['Days used this week', u.daysUsedThisWeek + ' of ' + usage.DAYS_PER_WEEK, 'calendar'],
      ['Sessions opened', String(u.sessionsOpened), 'sessions'],
      ['Prompts sent', String(u.promptsSent), 'send'],
      ['Approvals', usage.totalApprovals(u) + ' (' + u.approvalsInCard + ' in cards, ' + u.approvalsInTerminal + ' in the terminal)', 'approvals'],
      ['Terminal fallbacks', String(u.terminalFallbacks), 'terminal'],
      ['Reconnect time (median)', u.reconnectP50Sec + ' s', 'reconnect'],
      ['Crash-free days', String(u.crashFreeDays), 'healthy'],
      ['Data used this week', Fam.format.bytes(usage.totalBytes(u)), 'data'],
    ];
    Object.keys(u.dataByComputer).forEach((id) => rows.push(['Data: ' + computerName(id), perDay(u.dataByComputer[id]), 'computers']));
    return rows;
  }

  function buildUsage(ctx) {
    const list = h('dl', { class: 'sc65__facts' });
    const render = () => {
      const rows = usageRows(sys().usage.get(), Fam.store.get('computers') || []);
      list.replaceChildren(...rows.map(([term, value, key]) => h('div', { class: 'sc65__fact' }, h('dt', null, sys().rowIcon(key), term), h('dd', null, value))));
    };
    ctx.subscribe('usage', render, { immediate: true });
    const reset = () => Fam.ui.confirm({
      title: 'Reset usage numbers?',
      text: 'All counters return to 0. This cannot be undone.',
      confirmLabel: 'Reset',
      cancelLabel: 'Cancel',
      tone: 'danger',
    }).then((ok) => {
      if (!ok) return;
      sys().usage.reset();
      ctx.announce('Usage numbers reset', 'polite');
      Fam.ui.toast({ text: 'Usage numbers reset.', durationMs: TOAST_MS });
    });
    return h('div', { class: 'sc65__panel' },
      note(USAGE_EXPLANATION), list,
      Fam.ui.button({ label: 'Reset', icon: 'discard', variant: 'danger', onClick: reset }));
  }

  // ---- Diagnostics ----
  function logText(lines) {
    return lines.map((line) => Fam.format.time(line.ts) + ' ' + line.level.padEnd(5) + ' ' + line.text).join('\n');
  }

  // Shows the last 20 lines; "Show all" expands in place (the pane scrolls, the log never scrolls on its own).
  function logView(log) {
    const host = h('div', { class: 'sc65__log-host' });
    const render = () => {
      const all = Fam.store.get(LOG_ALL_PATH) === true;
      const lines = all ? log.lines : log.lines.slice(-LOG_PREVIEW_LINES);
      const toggle = Fam.ui.button({
        label: all ? 'Show fewer' : 'Show all ' + log.lines.length + ' lines', variant: 'text',
        onClick: () => { Fam.store.set(LOG_ALL_PATH, !all); render(); },
      });
      host.replaceChildren(
        h('pre', { class: 'sc65__log', tabindex: '0', aria: { label: 'Diagnostic log, ' + lines.length + ' of ' + log.lines.length + ' lines' } }, logText(lines)),
        toggle);
    };
    render();
    return host;
  }

  function exportDiagnostics(ctx, log) {
    const text = log.lines.map((line) => line.text).join('\n');
    const now = Fam.clock.now();
    const fileName = sys().diagnostics.fileName(now);
    Fam.ui.open('SC-79', { mode: 'save', fileName, sizeBytes: new TextEncoder().encode(text).length, mime: 'application/zip' }).closed.then((result) => {
      if (!result || !result.saved) return;
      Fam.ui.toast({ text: 'Saved ' + result.fileName + ' to ' + result.folder + '.', durationMs: TOAST_MS });
      ctx.announce('Diagnostics saved', 'polite');
    });
  }

  function reportEntry() {
    const button = Fam.ui.button({ label: 'Report a problem', icon: 'bug', variant: 'tonal', onClick: () => Fam.ui.open('SC-81') });
    button.dataset.reportEntry = '';
    return button;
  }

  function diagnosticsContent(ctx, state, retry) {
    if (state === 'loading') return Fam.ui.skeleton({ rows: 6 });
    if (state === 'error') {
      return Fam.ui.banner({
        tone: 'error', title: 'Could not read the log',
        text: 'The log file could not be opened. Your data is unchanged.',
        actions: [{ label: 'Retry', onClick: retry }],
      });
    }
    if (state === 'empty') return Fam.ui.emptyState({ icon: 'output', title: 'No log lines yet', text: 'Lines appear here once Familiar has been used.' });
    const log = sys().diagnostics.buildLog(Fam.clock.now(), Fam.store.get('computers'));
    return h('div', null,
      iconRow('redaction', note(REDACTION_EXPLANATION)),
      iconRow('diagnostics', note(log.hidden + ' values hidden in the last ' + log.lines.length + ' lines.')),
      logView(log),
      section('The exported file holds', 'exportContents', h('ul', null, EXPORT_CONTENTS.map((text) => h('li', null, text)))),
      h('div', { class: 'sc65__actions' },
        Fam.ui.button({ label: 'Export', icon: 'export', variant: 'filled', onClick: () => exportDiagnostics(ctx, log) }),
        reportEntry()));
  }

  function buildDiagnostics(ctx) {
    const host = h('div', { class: 'sc65__panel' });
    const render = () => host.replaceChildren(diagnosticsContent(ctx, forceState(), render));
    ctx.subscribe('ui.forceState', render);
    render();
    return host;
  }

  const TAB_BUILDERS = { about: buildAbout, usage: buildUsage, diagnostics: buildDiagnostics };

  Fam.registerScreen('SC-65', {
    title: 'About',
    module: 'system',
    dest: 'computers',
    render(ctx) {
      const stored = Fam.store.get(TAB_PATH);
      const panels = {};
      const host = h('div', { class: 'sc65' });
      const show = (id) => {
        if (!panels[id]) {
          panels[id] = h('div', { class: 'sc65__tabpanel', role: 'tabpanel', aria: { label: TABS.find((t) => t.id === id).label } }, TAB_BUILDERS[id](ctx));
          host.append(panels[id]);
        }
        Object.keys(panels).forEach((key) => { panels[key].hidden = key !== id; });
      };
      const current = TAB_BUILDERS[stored] ? stored : DEFAULT_TAB;
      const tabs = Fam.ui.tabs({
        label: 'About, usage and diagnostics', items: TABS, value: current,
        onChange: (id) => { Fam.store.set(TAB_PATH, id); show(id); },
      });
      host.prepend(tabs);
      show(current);
      ctx.body.append(host);
    },
  });
}(window.Fam = window.Fam || {}));
