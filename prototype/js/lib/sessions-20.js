/*
 * sessions-20: the problem report (SPEC SC-81), in the format shared with Familiar for Visual Studio Code
 * (docs/report-format.md there): a closed catalogue, a local log of codes, the fingerprint, the fixed issue layout and the
 * prefilled link. Nothing here sends anything.
 *
 *   problemReport.enabled()                      the setting "Problem reports" (default on)
 *   problemReport.draft(), .editDraft(partial), .clearDraft()   the typed words {note, hide}: kept in memory only, never stored
 *   problemReport.record(code, {state, error})   logs a catalogued problem; anything else is refused -> boolean
 *   problemReport.action(code)                   remembers a catalogued step -> boolean
 *   problemReport.problems()                     the log, newest first, read field by field
 *   problemReport.render(form) -> {title, sections, hidden}   form: {problem, feature, note, hide, files, environment, names}
 *   problemReport.bodyOf(report), .linkOf(report) -> {url, clipboard}, .diagnosticsFile(report, problems), .reportFile(report)
 *   problemReport.environment(), .names()        what this phone knows: versions, and the names a note must not carry
 *   problemReport.entryButton(code)              the "Report" button of an error row, hidden by CSS while reports are off
 *
 * The log holds codes, counts and times only: no string of a chat, a path, a file, a session or a computer can reach it.
 * Time: record O(entries), render O(patterns x length), names O(store, capped chat). Space O(length).
 */
(function (Fam) {
  'use strict';
  const lib = (Fam.lib.system = Fam.lib.system || {});

  const SETTING_PATH = 'settings.problemReports';
  const RING_PATH = 'problemReports.ring';
  const ACTIONS_PATH = 'problemReports.actions';
  const DRAFT_PATH = 'ui.SC-81';
  // A local log that fills by itself needs a bound (shared format): 40 entries, 7 days, one repeat a minute.
  const RING_MAX = 40;
  const RING_AGE_MS = 7 * 86400000;
  const REPEAT_MS = 60000;
  const STEPS_MAX = 8;
  // GitHub answered 302 at 6000 characters, 500 at 7000 and 414 at 8200 (measured by familiar-vscode, 2026-12-22).
  const MAX_URL_CHARS = 6000;
  const ISSUE_URL = 'https://github.com/vibeskoding/familiar-mobile/issues/new';
  const TEMPLATE = 'bug_report.yml';
  const PASTE_NOTE = 'The report is too long for a link. It is on your clipboard: replace this line by pasting it here.';
  const DIAGNOSTICS_FILE = 'familiar-diagnostics.md';
  const REPORT_FILE = 'familiar-report.md';
  const NOT_PROVIDED = 'Not provided';
  const NO_CAUSE = 'Reported by the user';
  const NO_EFFECT = 'No failure was recorded';
  const APP_VERSION = '0.4.0';
  const APP_BUILD = 40;
  const DEVICE_NAMES = Object.freeze(['Pixel Fold']);
  // Everything a screen draws chat from. The index lives in memory, so it stops at this many characters, newest first
  // (a technical bound of the phone; older lines are then not recognised when pasted).
  const CHAT_PATHS = Object.freeze(['transcripts', 'cards', 'agents', 'ui.btw']);
  const CHAT_INDEX_MAX_CHARS = 4000000;
  const PART_WORD_MIN = 5;
  const SHORT_NAME_MAX = 2;
  const SECTIONS = Object.freeze([
    ['summary', 'Summary'], ['cause', 'Cause'], ['effect', 'Effect'], ['expected', 'Expected'], ['steps', 'Steps to reproduce'],
    ['notes', 'User notes'], ['environment', 'Environment'], ['attachments', 'Attachments'],
  ]);

  // The phone's own features, before the shared "Something else".
  const MOBILE_FEATURES = Object.freeze([
    ['connection', 'Connection to a computer', 'The phone connects to the computer and stays connected.'],
    ['files', 'Files and previews', 'The file opens and shows its content.'],
    ['terminal', 'Terminal', 'The terminal shows the session and takes input.'],
    ['notifications', 'Notifications', 'A session that needs you notifies the phone.'],
    ['updates', 'App updates', 'A newer version is found and installed.'],
  ].map(([id, label, expected]) => Object.freeze({ id, label, expected })));

  let cachedFeatures = null;
  function features() {
    if (!cachedFeatures) {
      const shared = Fam.famivsReport.features.FEATURES;
      cachedFeatures = Object.freeze(shared.slice(0, -1).concat(MOBILE_FEATURES, shared.slice(-1)));
    }
    return cachedFeatures;
  }
  const featureOf = (id) => features().find((f) => f.id === id) || features()[features().length - 1];

  // code: [feature, severity, cause, effect]. Codes shared with familiar-vscode keep its words.
  const CATALOGUE = Object.freeze({
    'send.failed': ['composer', 'error', 'Send clicked', 'The message was not delivered'],
    'send.unconfirmed': ['composer', 'error', 'Send clicked', 'Delivery was not confirmed in time'],
    'start.failed': ['open', 'error', 'A new chat was started', 'The session did not start'],
    'transcript.failed': ['transcript', 'error', 'The transcript was read', 'It could not be shown'],
    'load.stuck': ['transcript', 'error', 'A session was opened', 'Still loading after 30 s'],
    'card.failed': ['approvals', 'error', 'A card was answered', 'The answer was not sent or not confirmed'],
    'sq.failed': ['side-question', 'error', 'A side question was asked', 'No answer came back'],
    'diagram.failed': ['transcript', 'warning', 'A diagram was drawn', 'It could not be drawn'],
    'connect.lost': ['connection', 'warning', 'Connected to a computer', 'The connection was lost'],
    'connect.hostKey': ['connection', 'error', 'Connect to a computer', 'The identity of the computer changed and the connection was blocked'],
    'tap.noEffect': ['other', 'warning', 'A button was tapped', 'Nothing happened'],
    'app.crash': ['other', 'error', 'Familiar was running', 'It closed unexpectedly'],
  });
  const STATES = Object.freeze({ working: 'while the session was working', waiting: 'while the session was waiting for an answer' });
  const ERRORS = Object.freeze(['timeout', 'refused', 'offline', 'closed', 'auth', 'notFound']);
  const ACTIONS = Object.freeze({
    'session.open': 'Opened a session',
    'composer.send': 'Clicked Send',
    'chat.new': 'Started a new chat',
    'card.answer': 'Answered a card',
  });

  const own = (table, key) => typeof key === 'string' && Object.prototype.hasOwnProperty.call(table, key);
  const enabled = () => Fam.store.get(SETTING_PATH) !== false;

  // An entry is kept only when every field has its closed shape.
  function valid(entry, now) {
    return Boolean(entry) && own(CATALOGUE, entry.code) && (entry.state === null || own(STATES, entry.state))
      && (entry.error === null || ERRORS.includes(entry.error)) && Number.isInteger(entry.count) && entry.count > 0
      && Number.isFinite(entry.firstSeen) && Number.isFinite(entry.lastSeen) && now - entry.lastSeen <= RING_AGE_MS
      && Array.isArray(entry.steps);
  }
  const stored = () => (Fam.store.get(RING_PATH) || []).filter((entry) => valid(entry, Fam.clock.now()));

  function record(code, detail) {
    if (!enabled() || !own(CATALOGUE, code)) return false;
    const d = detail || {};
    const state = own(STATES, d.state) ? d.state : null;
    const error = ERRORS.includes(d.error) ? d.error : null;
    const now = Fam.clock.now();
    const ring = stored();
    const steps = (Fam.store.get(ACTIONS_PATH) || []).filter((a) => own(ACTIONS, a));
    const at = ring.findIndex((e) => e.code === code && e.state === state && e.error === error);
    if (at >= 0 && now - ring[at].lastSeen < REPEAT_MS) return false;
    const entry = at >= 0
      ? Object.assign({}, ring[at], { count: ring[at].count + 1, lastSeen: now, steps })
      : { code, state, error, count: 1, firstSeen: now, lastSeen: now, steps };
    const others = ring.filter((e, i) => i !== at);
    Fam.store.set(RING_PATH, others.concat([entry]).slice(-RING_MAX));
    return true;
  }

  function action(code) {
    if (!enabled() || !own(ACTIONS, code)) return false;
    Fam.store.set(ACTIONS_PATH, (Fam.store.get(ACTIONS_PATH) || []).concat([code]).slice(-STEPS_MAX));
    return true;
  }

  function view(entry) {
    const [feature, severity, cause, effect] = CATALOGUE[entry.code];
    return Object.freeze({
      key: [entry.code, entry.state || '', entry.error || ''].join('|'),
      code: entry.code, feature, severity,
      cause: entry.state ? cause + ' ' + STATES[entry.state] : cause,
      effect: entry.error ? effect + ' (' + entry.error + ')' : effect,
      firstSeen: entry.firstSeen, lastSeen: entry.lastSeen, count: entry.count,
      steps: entry.steps.filter((a) => own(ACTIONS, a)).slice(-STEPS_MAX).map((a) => ACTIONS[a]),
    });
  }
  const problems = () => (enabled() ? stored().slice().reverse().map(view) : []);

  // ---- layout (the shared format) ------------------------------------------------------------------------------
  const cell = (value) => value.replace(/[\\|<>`*_[\]]/g, '\\$&').replace(/@/g, '@\u200B');
  const table = (head, rows) => ['| ' + head.join(' | ') + ' |', '|' + head.map(() => '---').join('|') + '|']
    .concat(rows.map((row) => '| ' + row.map(cell).join(' | ') + ' |')).join('\n');

  // A code block nothing inside it can close: the fence is longer than any run of backticks in the text.
  function fenced(text) {
    const longest = (text.match(/`+/g) || []).reduce((n, run) => Math.max(n, run.length), 2);
    const fence = '`'.repeat(longest + 1);
    return fence + 'text\n' + text + '\n' + fence;
  }

  function environmentTable(text) {
    const rows = text.split('\n').map((l) => l.trim()).filter(Boolean).map((line) => {
      const at = line.indexOf(': ');
      return at < 0 ? [line, ''] : [line.slice(0, at), line.slice(at + 2)];
    });
    return rows.length ? table(['Item', 'Value'], rows) : NOT_PROVIDED;
  }

  function fingerprint(featureId, code) {
    const known = typeof code === 'string' && /^[a-z][a-zA-Z.-]{0,60}$/.test(code) ? code : 'none';
    return '<!-- familiar-report v=1 feature=' + featureOf(featureId).id + ' code=' + known + ' -->';
  }

  const isoUtc = (ms) => new Date(ms).toISOString();

  function summaryOf(feature, problem) {
    const rows = [
      ['Feature', feature.label],
      ['Severity', problem ? problem.severity : NOT_PROVIDED],
      ['Code', problem ? problem.code : NOT_PROVIDED],
      ['First seen', problem ? isoUtc(problem.firstSeen) : NOT_PROVIDED],
      ['Count', problem ? String(problem.count) : NOT_PROVIDED],
    ];
    return fingerprint(feature.id, problem && problem.code) + '\n\n' + table(['Item', 'Value'], rows);
  }

  const clean = (text) => text.replace(/\r\n?/g, '\n').trim();

  function render(form) {
    const problem = form.problem || null;
    const feature = featureOf(problem ? problem.feature : form.feature);
    const note = lib.redaction.redact(form.note || '', { names: form.names, hide: form.hide });
    const notes = clean(note.text);
    const known = form.names && { literals: form.names.literals, short: form.names.short };
    const app = lib.redaction.redact(form.environment || '', { names: known, hide: form.hide });
    const environment = clean(app.text);
    const cause = problem ? problem.cause : NO_CAUSE;
    const effect = problem ? problem.effect : NO_EFFECT;
    const steps = problem ? problem.steps : [];
    const files = form.files || [];
    const sections = {
      summary: summaryOf(feature, problem),
      cause,
      effect,
      expected: feature.expected,
      steps: steps.length ? steps.map((s, i) => (i + 1) + '. ' + s).join('\n') : NOT_PROVIDED,
      notes: notes ? fenced(notes) : NOT_PROVIDED,
      environment: environment ? environmentTable(environment) : NOT_PROVIDED,
      attachments: files.length ? files.map((f) => '- [ ] `' + f + '` (check it, then attach it to this issue)').join('\n') : NOT_PROVIDED,
    };
    const hidden = Object.assign({}, note.hidden);
    Object.entries(app.hidden).forEach(([kind, count]) => { hidden[kind] = (hidden[kind] || 0) + count; });
    return { feature, title: '[' + feature.label + '] ' + cause + ' → ' + effect, sections, hidden };
  }

  const bodyOf = (report) => SECTIONS.map(([id, heading]) => '### ' + heading + '\n\n' + report.sections[id]).join('\n\n');
  const address = (params) => ISSUE_URL + '?' + new URLSearchParams(params);

  // The clipboard is set only when the whole report does not fit in the address. Nothing is cut.
  function linkOf(report) {
    const base = { template: TEMPLATE, title: report.title, feature: report.feature.label };
    const url = address(Object.assign({}, base, report.sections));
    if (url.length <= MAX_URL_CHARS) return { url, clipboard: undefined };
    return { url: address(Object.assign({}, base, { summary: report.sections.summary, cause: PASTE_NOTE })), clipboard: bodyOf(report) };
  }

  function diagnosticsFile(report, list) {
    const rows = list.map((p) => [p.code, p.effect, String(p.count), isoUtc(p.firstSeen)]);
    return '# Familiar diagnostics\n\n' + report.sections.environment + '\n\n## Recorded problems\n\n'
      + (rows.length ? table(['Code', 'Effect', 'Count', 'First seen (UTC)'], rows) : 'None') + '\n';
  }

  const reportFile = (report) => report.title + '\n\n' + bodyOf(report) + '\n';

  // ---- what this phone knows ------------------------------------------------------------------------------------
  function environment() {
    const layout = Fam.layout.get();
    const computers = Fam.store.get('computers') || [];
    const computer = computers.find((c) => c.status === 'connected') || computers[0];
    const config = Fam.lib.chat && Fam.lib.chat.agentConfig;
    const sizes = { compact: 'Phone', medium: 'Foldable or small tablet', expanded: 'Tablet', large: 'Large tablet or desktop window' };
    return [
      'Familiar: ' + APP_VERSION + ' (build ' + APP_BUILD + ')',
      'Android: 15 (API level 35)',
      'Device class: ' + (sizes[layout.sizeClass] || sizes.compact),
      'Theme: ' + layout.theme,
      'Computer system: ' + (computer && computer.os ? computer.os : 'unknown'),
      'Claude Code: ' + ((config && config.CLAUDE_CLI_VERSION) || 'unknown'),
    ].join('\n');
  }

  // A folder name is a literal only when it is not a plain word: hiding every "work" would leave the report unreadable.
  const distinctive = (name) => /[^\p{L}]/u.test(name);

  // Every string under a value, newest (last) first, until the budget is spent. Iterative: no depth limit to overflow.
  function stringsOf(roots, budget) {
    const texts = [];
    const stack = roots.slice();
    let left = budget;
    while (stack.length && left > 0) {
      const value = stack.pop();
      if (typeof value === 'string') {
        texts.push(value);
        left -= value.length;
      } else if (value && typeof value === 'object') {
        Object.values(value).forEach((child) => stack.push(child));
      }
    }
    return texts;
  }

  // "invoice rounding" of the title "Fix Zephyr invoice rounding" names the session too.
  function titleParts(title) {
    const words = String(title || '').split(/\s+/);
    return words.slice(1).map((word, i) => [words[i], word]).filter((pair) => pair.every((w) => w.length >= PART_WORD_MIN)).map((pair) => pair.join(' '));
  }

  function names() {
    const literals = DEVICE_NAMES.map((n) => [n, '[device]']);
    const short = [];
    const add = (value, mark) => (String(value || '').length <= SHORT_NAME_MAX ? value && short.push([value, mark]) : literals.push([value, mark]));
    (Fam.store.get('computers') || []).forEach((c) => {
      add(c.name, '[computer]');
      add(c.user, '[user]');
      (c.addresses || []).forEach((a) => add(a.host, '[host]'));
    });
    (Fam.store.get('projects') || []).forEach((p) => {
      const base = Fam.path.basename(p.path || '');
      add(p.name, '[project]');
      add(p.path, '[path]');
      if (distinctive(base)) add(base, '[project]');
    });
    (Fam.store.get('sessions') || []).forEach((s) => [s.title].concat(titleParts(s.title)).forEach((t) => add(t, '[session]')));
    const chat = lib.redaction.chatIndex(stringsOf(CHAT_PATHS.map((path) => Fam.store.get(path)).reverse(), CHAT_INDEX_MAX_CHARS));
    return { literals, short, chat };
  }

  // ---- the draft: the raw words of the user stay in memory, never in the store -----------------------------------
  const EMPTY_DRAFT = Object.freeze({ note: '', hide: Object.freeze([]) });
  let held = EMPTY_DRAFT;
  const draft = () => held;
  function editDraft(partial) { held = Object.freeze(Object.assign({}, held, partial)); }
  function clearDraft() { held = EMPTY_DRAFT; }

  // ---- off means silent: the log, the steps and the draft are deleted, and every entry point is hidden ------------
  function applySetting() {
    const off = !enabled();
    if (typeof document !== 'undefined') document.documentElement.dataset.reports = off ? 'off' : 'on';
    if (!off) return;
    clearDraft();
    [RING_PATH, ACTIONS_PATH, DRAFT_PATH].forEach((path) => { if (Fam.store.get(path) !== undefined) Fam.store.set(path, undefined); });
  }
  Fam.store.subscribe(SETTING_PATH, applySetting, { immediate: true });

  const LOSS_CODES = Object.freeze({ reconnecting: 'connect.lost', unreachable: 'connect.lost', hostKeyChanged: 'connect.hostKey' });
  if (Fam.bus) {
    // A stored "off" is applied as soon as the app has its data; a reset forgets the draft.
    Fam.bus.on('app:boot', applySetting);
    Fam.bus.on('app:reset', clearDraft);
    Fam.bus.on('system:connection:changed', (change) => { if (change.prevStatus === 'connected' && own(LOSS_CODES, change.status)) record(LOSS_CODES[change.status]); });
    Fam.bus.on('route:change', (change) => { if (change.top && change.top.screen === 'SC-15') action('session.open'); });
    Fam.bus.on('chat:card:answered', () => action('card.answer'));
  }

  function entryButton(code) {
    const button = Fam.ui.button({ label: 'Report', variant: 'text', onClick: () => Fam.ui.open('SC-81', { code }) });
    button.dataset.reportEntry = '';
    button.setAttribute('aria-label', 'Report a problem');
    return button;
  }

  lib.problemReport = Object.freeze({
    SETTING_PATH, RING_PATH, DRAFT_PATH, MAX_URL_CHARS, ISSUE_URL, PASTE_NOTE, DIAGNOSTICS_FILE, REPORT_FILE, SECTIONS,
    CATALOGUE, ACTIONS, ERRORS, features, featureOf, enabled, record, action, problems, fingerprint, render, bodyOf, linkOf,
    diagnosticsFile, reportFile, environment, names, entryButton, draft, editDraft, clearDraft,
  });
}(window.Fam = window.Fam || {}));
