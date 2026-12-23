(function (Fam) {
  'use strict';
  // Settings, cache, usage, release and diagnostics models behind SC-39, SC-65 and SC-80 (owner: b16-settings).
  // Screens call these at render time. Exposes Fam.lib.system.{settings, cache, usage, release, diagnostics}.
  Fam.lib = Fam.lib || {};
  const sys = Fam.lib.system = Fam.lib.system || {};

  const MIB = 1048576;
  const DAYS_PER_WEEK = 7;
  const ARCHIVE_DAYS = Object.freeze({ min: 0, max: 365 });
  const LOCK_GRACE_MINUTES = Object.freeze([1, 5, 15]);
  const NOTIFICATION_CHANNELS = Object.freeze(['needs-you', 'finished', 'failed', 'connection', 'foreground', 'update']);

  // ---- settings: store path -> default; the store holds the value once it is changed ----
  const SETTING_DEFAULTS = Object.freeze({
    'app.appLock': true,
    'app.lockAfterMin': 1,
    'app.backgroundPolicy': 'whileRunning',
    'app.enterSends': true,
    'app.streamReplies': true,
    'app.lockScreenDetails': false,
    'app.protectScreens': false,
    'app.language': 'en',
    'settings.theme': 'system',
    'settings.sortBy': 'nameAsc',
    'settings.groupBy': 'folder',
    'settings.archiveAfterDays': 14,
    'settings.answerInChat': true,
    'settings.problemReports': true,
    'settings.askBeforeMoveRunning': true,
    'settings.clearCopiedPaths': true,
    'settings.digestAnswerSends': true,
    'settings.updateCheck': true,
    'settings.updateWifiOnly': true,
    'settings.updatePreReleases': false,
    'settings.updateAskBeforeInstall': false,
    'settings.channels.needs-you': true,
    'settings.channels.finished': true,
    'settings.channels.failed': true,
    'settings.channels.connection': true,
    'settings.channels.foreground': true,
    'settings.channels.update': true,
  });

  const settings = {
    DEFAULTS: SETTING_DEFAULTS,
    ARCHIVE_DAYS,
    LOCK_GRACE_MINUTES,
    NOTIFICATION_CHANNELS,
    channelPath: (channel) => 'settings.channels.' + channel,
    get(path) {
      const value = Fam.store.get(path);
      return value === undefined ? SETTING_DEFAULTS[path] : value;
    },
    set(path, value) {
      Fam.store.set(path, value);
      Fam.bus.emit('system:setting:changed', { path, value });
    },
    // Whole days 0..365 from text; null when the text is not a whole number in range. O(len).
    parseArchiveDays(text) {
      const trimmed = String(text).trim();
      if (!/^\d{1,3}$/.test(trimmed)) return null;
      const days = Number(trimmed);
      return days >= ARCHIVE_DAYS.min && days <= ARCHIVE_DAYS.max ? days : null;
    },
  };

  // ---- cache sizes per computer (SC-39 Storage, SC-80) ----
  const CACHE_DEFAULTS = Object.freeze({
    'c-studio': Object.freeze({ listsBytes: Math.round(0.7 * MIB), previewBytes: Math.round(11.0 * MIB) }),
    'c-build': Object.freeze({ listsBytes: Math.round(0.4 * MIB), previewBytes: Math.round(5.9 * MIB) }),
    'c-travel': Object.freeze({ listsBytes: Math.round(0.1 * MIB), previewBytes: Math.round(1.5 * MIB) }),
  });
  const ALL_COMPUTERS = 'all';

  const cache = {
    ALL_COMPUTERS,
    // Computer ids that hold cached data, in a stable order.
    computerIds() { return Object.keys(cache.byComputer()); },
    byComputer() {
      const stored = Fam.store.get('cache.byComputer');
      return stored === undefined ? CACHE_DEFAULTS : stored;
    },
    // Sizes for one computer, or the sum over all when computerId is omitted or 'all'. O(computers).
    sizes(computerId) {
      const all = cache.byComputer();
      const ids = computerId && computerId !== ALL_COMPUTERS ? [computerId] : Object.keys(all);
      const sum = ids.reduce((acc, id) => {
        const entry = all[id] || { listsBytes: 0, previewBytes: 0 };
        return { lists: acc.lists + entry.listsBytes, previews: acc.previews + entry.previewBytes };
      }, { lists: 0, previews: 0 });
      return { lists: sum.lists, previews: sum.previews, total: sum.lists + sum.previews };
    },
    // Computers, keys and settings are not touched (US-082.1). Returns the bytes freed.
    clear(computerId) {
      const freed = cache.sizes(computerId).total;
      const all = cache.byComputer();
      const cleared = Object.keys(all).reduce((out, id) => {
        const keep = computerId && computerId !== ALL_COMPUTERS && id !== computerId;
        out[id] = keep ? all[id] : { listsBytes: 0, previewBytes: 0 };
        return out;
      }, {});
      Fam.store.set('cache', { byComputer: cleared });
      Fam.bus.emit('system:cache:cleared', { freedBytes: freed, computerId: computerId || ALL_COMPUTERS });
      return freed;
    },
  };

  // ---- on-device usage counters (US-080); nothing leaves the phone ----
  const USAGE_DEFAULTS = Object.freeze({
    daysUsedThisWeek: 5,
    sessionsOpened: 42,
    promptsSent: 17,
    approvalsInCard: 8,
    approvalsInTerminal: 1,
    terminalFallbacks: 3,
    reconnectP50Sec: 4,
    crashFreeDays: 30,
    dataByComputer: Object.freeze({
      'c-studio': Math.round(24.5 * MIB),
      'c-build': Math.round(10.1 * MIB),
      'c-travel': Math.round(3.6 * MIB),
    }),
  });

  function zeroed(value) {
    if (typeof value === 'number') return 0;
    return Object.keys(value).reduce((out, key) => { out[key] = 0; return out; }, {});
  }

  const usage = {
    DAYS_PER_WEEK,
    get() {
      return Object.assign({}, USAGE_DEFAULTS, Fam.store.get('usage'));
    },
    totalApprovals(u) { return u.approvalsInCard + u.approvalsInTerminal; },
    totalBytes(u) { return Object.keys(u.dataByComputer).reduce((sum, id) => sum + u.dataByComputer[id], 0); },
    reset() {
      const next = Object.keys(USAGE_DEFAULTS).reduce((out, key) => {
        out[key] = zeroed(USAGE_DEFAULTS[key]);
        return out;
      }, {});
      Fam.store.set('usage', next);
      Fam.bus.emit('system:usage:reset', {});
    },
  };

  // ---- releases the fake update server offers (newest first) ----
  const release = (function buildRelease() {
    const SECURITY_OFFER = Object.freeze({ version: '0.4.2-security', sizeBytes: Math.round(6.9 * MIB), preRelease: false, security: true });
    const OFFERS = Object.freeze([
      Object.freeze({ version: '0.4.2-rc.1', sizeBytes: Math.round(7.1 * MIB), preRelease: true }),
      Object.freeze({ version: '0.4.1', sizeBytes: Math.round(6.8 * MIB), preRelease: false }),
    ]);
    return {
      current: '0.4.0',
      build: '4012',
      SECURITY_OFFER,
      // The newest offer allowed by the settings, or null. A security release (panel toggle) outranks everything and
      // cannot be skipped (US-077); pre-releases only when asked for (US-073.8). O(offers).
      check(prefs) {
        if (prefs.security) return SECURITY_OFFER;
        return OFFERS.find((o) => prefs.preReleases || !o.preRelease) || null;
      },
    };
  }());

  // ---- diagnostics: redacted log lines (US-081) ----
  const LOG_LINES_SHOWN = 200;
  const LOG_STEP_MS = 37000;
  const TOKEN_PLACEHOLDER = '<token>';
  const FAKE_TOKEN = ['ghp', 'x'.repeat(36)].join('_');
  const FAKE_UUID = (n) => '3f2a9c1e-7b4d-4e0a-9a1c-' + String(n).padStart(12, '0');
  const FAKE_HOST = 'studio.home.arpa';
  const FAKE_RUN = 'q7Zr1Lm9Xs4Vb2Nc6Hy8Je0Ga3U';

  const LOG_TEMPLATES = Object.freeze([
    (i) => ['INFO', 'ssh: connected to ' + FAKE_HOST + ' route=lan ip=192.0.2.' + (i % 250)],
    (i) => ['INFO', 'hook: event needs_input session=' + FAKE_UUID(i)],
    () => ['DEBUG', 'sync: reconcile ok sessions=24 ms=48'],
    () => ['WARN', 'ssh: keepalive missed host=' + FAKE_HOST + ' attempt=1'],
    () => ['INFO', 'ssh: reconnected host=' + FAKE_HOST + ' after 4 s'],
    () => ['DEBUG', 'card: pending approval tool_input="rm -rf build/" decision=none'],
    (i) => ['INFO', 'cache: evicted ' + (i % 5 + 1) + ' entries'],
    () => ['DEBUG', 'chat: send prompt="Please refactor the settings page" bytes=34'],
    () => ['ERROR', 'auth: rejected credential ' + FAKE_TOKEN],
    () => ['DEBUG', 'hook: nonce ' + FAKE_RUN + ' accepted'],
  ]);

  const FIELD_RULE = /\b(prompt|tool_input|text|content)=("[^"]*"|\S+)/g;
  const UUID_RULE = /\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b/gi;
  const TOKEN_RULE = /\bgh[pousr]_[A-Za-z0-9_]+|\bgithub_pat_[A-Za-z0-9_]+|[A-Za-z0-9_-]{24,}/g;
  const IPV4_RULE = /\b\d{1,3}(?:\.\d{1,3}){3}\b/g;
  const LOCAL_HOST_RULE = /\b[a-z0-9-]+(?:\.[a-z0-9-]+)*\.(?:arpa|local|lan|internal|test)\b/gi;

  function escapeRegExp(text) { return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'); }

  // Host name -> "computer-N" alias for the computers on this phone (QA-30).
  function hostAliases(computers) {
    const aliases = {};
    (computers || []).forEach((computer, index) => {
      (computer.addresses || []).forEach((address) => { aliases[address.host] = 'computer-' + (index + 1); });
    });
    return aliases;
  }

  // Returns {text, hidden}: the line with every sensitive value replaced and the number of replacements. O(rules x len).
  function redactLine(line, aliases) {
    let hidden = 0;
    let text = line;
    const swap = (pattern, replacement) => {
      text = text.replace(pattern, (...match) => {
        hidden += 1;
        return typeof replacement === 'function' ? replacement(...match) : replacement;
      });
    };
    swap(FIELD_RULE, (all, key) => key + '=<redacted>');
    // Token shapes of the shared redactor, short ones included, as familiar-vscode's source preview masks them.
    Fam.famivsReport.redaction.CLASSES.filter((each) => each.shape).forEach((each) => each.rules({}).forEach(([pattern]) => swap(pattern, TOKEN_PLACEHOLDER)));
    Object.keys(aliases || {}).forEach((host) => swap(new RegExp(escapeRegExp(host), 'gi'), aliases[host]));
    swap(UUID_RULE, '<id>');
    swap(TOKEN_RULE, TOKEN_PLACEHOLDER);
    swap(IPV4_RULE, '<ip>');
    swap(LOCAL_HOST_RULE, 'computer');
    return { text, hidden };
  }

  const diagnostics = {
    LOG_LINES_SHOWN,
    hostAliases,
    redactLine,
    // The last 200 log lines, newest last, redacted. Deterministic for a given clock time. O(lines).
    buildLog(nowMs, computers) {
      const aliases = hostAliases(computers);
      let hidden = 0;
      const lines = [];
      for (let i = 0; i < LOG_LINES_SHOWN; i += 1) {
        const ts = nowMs - (LOG_LINES_SHOWN - i) * LOG_STEP_MS;
        const [level, message] = LOG_TEMPLATES[i % LOG_TEMPLATES.length](i);
        const redacted = redactLine(message, aliases);
        hidden += redacted.hidden;
        lines.push({ ts, level, text: redacted.text });
      }
      return { lines, hidden };
    },
    fileName(nowMs) { return 'familiar-diagnostics-' + Fam.format.date(nowMs) + '.zip'; },
  };

  // ---- simulated Android settings page with one switch (SC-41 install permission, SC-42 notifications) ----
  // Marked as a system surface: it looks different from the app on purpose. Returns {el, set(checked)}.
  function systemPage(o) {
    const id = Fam.id('syspage');
    const input = Fam.h('input', {
      id, type: 'checkbox', role: 'switch', class: 'fam-check', checked: Boolean(o.checked),
      on: { change: () => o.onChange(input.checked) },
    });
    const el = Fam.h('section', { class: 'fam-syspage', aria: { label: o.title } },
      Fam.h('p', { class: 'fam-syspage__crumb' }, 'Android settings'),
      Fam.h('h3', { class: 'fam-syspage__title' }, o.title),
      Fam.h('label', { class: 'fam-syspage__row', for: id },
        Fam.h('span', { class: 'fam-syspage__text' },
          Fam.h('span', { class: 'fam-syspage__label' }, o.label),
          o.text ? Fam.h('span', { class: 'fam-syspage__help' }, o.text) : null),
        input),
      Fam.ui.button({ label: 'Back to Familiar', icon: 'arrow-left', variant: 'text', onClick: o.onBack }));
    return { el, set: (checked) => { input.checked = checked; } };
  }

  // ---- leading row icons (owner request, redesign-brief section 22) ----
  // Semantic row key -> codicon. Names not vendored yet fall back to the closest vendored icon.
  const ROW_ICONS = Object.freeze({
    appearance: 'paintcan', codeTheme: 'code', sessions: 'comment-discussion', background: 'plug', notifications: 'bell', privacy: 'shield',
    keyboard: 'keyboard', updates: 'cloud-download', storage: 'database', language: 'globe', about: 'info',
    diagnostics: 'pulse', licences: 'law', connectionHealth: 'radio-tower', computers: 'vm', appLock: 'lock',
    clearCopied: 'clippy', enterSends: 'newline', streamReplies: 'output', sort: 'sort-precedence', groupBy: 'list-tree', archive: 'archive',
    move: 'move', lockScreen: 'eye', lockDelay: 'clockface', protectScreens: 'shield', version: 'info',
    wifi: 'broadcast', preRelease: 'beaker', askInstall: 'question', cache: 'database', usage: 'graph', data: 'cloud',
    calendar: 'calendar', send: 'send', approvals: 'checklist', terminal: 'terminal', reconnect: 'sync', healthy: 'check',
    links: 'link', exportContents: 'export', connects: 'globe', stored: 'database', redaction: 'shield',
    themeSystem: 'device-mobile', themeLight: 'lightbulb', themeDark: 'color-mode', report: 'bug', problemReports: 'bug',
    policyWhileRunning: 'plug', policyAlways: 'broadcast', policyAppOpen: 'window',
    'channel:needs-you': 'bell', 'channel:finished': 'check', 'channel:failed': 'error',
    'channel:connection': 'debug-disconnect', 'channel:foreground': 'plug', 'channel:update': 'cloud-download',
  });
  const ICON_FALLBACK = Object.freeze({ paintcan: 'color-mode', clippy: 'copy', newline: 'arrow-small-down' });
  const ROW_ICON_SIZE = 16;

  function rowIconName(key) {
    const name = ROW_ICONS[key];
    return Fam.icons.has(name) ? name : ICON_FALLBACK[name] || name;
  }

  const rowIcon = (key) => Fam.icon(rowIconName(key), { size: ROW_ICON_SIZE });

  // Wraps a row node in an aligned two-column row: icon column, then the control. Returns the wrapper.
  function iconRow(key, node) {
    return Fam.h('div', { class: 'fam-iconrow' }, Fam.h('span', { class: 'fam-iconrow__icon' }, rowIcon(key)), Fam.h('div', { class: 'fam-iconrow__body' }, node));
  }

  // Opens the SC-42 explainer the first time a session is started or opened (US-056.1); asked once.
  function askNotificationsOnce() {
    const unanswered = Fam.store.get('app.notificationsAllowed') === undefined || Fam.store.get('app.notificationsAllowed') === null;
    if (!unanswered || Fam.store.get('app.notificationsAsked') === true) return null;
    Fam.store.set('app.notificationsAsked', true);
    return Fam.ui.open('SC-42');
  }

  sys.askNotificationsOnce = askNotificationsOnce;
  sys.rowIcon = rowIcon;
  sys.iconRow = iconRow;
  sys.rowIconName = rowIconName;
  sys.systemPage = systemPage;
  sys.settings = settings;
  sys.cache = cache;
  sys.usage = usage;
  sys.release = release;
  sys.diagnostics = diagnostics;
}(window.Fam = window.Fam || {}));
