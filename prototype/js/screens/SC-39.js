(function (Fam) {
  'use strict';
  // SC-39 Settings. Compact: a category list, each category its own routed page. Expanded and up: categories and the
  // selected section side by side. Every control reads and writes the store through Fam.lib.system.settings.
  const h = Fam.h;
  const sys = () => Fam.lib.system;

  const SECTION_PATH = 'ui.SC-39.section';
  const UPDATE_PATH = 'ui.SC-39.update';
  const DEFAULT_SECTION = 'appearance';
  const UPDATE_CHECK_MS = 1200;
  const SCREENSHOT_TEST_TOAST_MS = 4000;
  const SPLIT_MIN_WIDTH_DP = 720;

  const THEME_OPTIONS = [
    { value: 'system', label: 'System default', text: 'Follows your phone.', rowKey: 'themeSystem' },
    { value: 'light', label: 'Light', rowKey: 'themeLight' },
    { value: 'dark', label: 'Dark', rowKey: 'themeDark' },
  ];
  const SORT_OPTIONS = [
    { value: 'nameAsc', label: 'Name A to Z' },
    { value: 'nameDesc', label: 'Name Z to A' },
    { value: 'timeDesc', label: 'Last active, newest first' },
    { value: 'timeAsc', label: 'Last active, oldest first' },
    { value: 'statusAsc', label: 'Status: needs you first' },
    { value: 'statusDesc', label: 'Status: rewound first' },
  ];
  const GROUP_OPTIONS = [
    { value: 'folder', label: 'Folder' },
    { value: 'custom', label: 'My own groups' },
    { value: 'none', label: 'No grouping' },
    { value: 'computer', label: 'Computer' },
  ];
  const BACKGROUND_OPTIONS = [
    { value: 'whileRunning', label: 'While sessions run, plus 10 minutes', text: 'Recommended. Uses battery only while a session works or waits for you.', rowKey: 'policyWhileRunning' },
    { value: 'always', label: 'Always', text: 'Notifications arrive at any time. Uses the most battery.', rowKey: 'policyAlways' },
    { value: 'appOpen', label: 'Only while the app is open', text: 'Uses no battery in the background. You are told about sessions when you come back.', rowKey: 'policyAppOpen' },
  ];
  const CHANNELS = [
    { id: 'needs-you', label: 'Needs you', text: 'High importance. A session waits for your answer or approval.' },
    { id: 'finished', label: 'Finished', text: 'Default importance. A session finished its work.' },
    { id: 'failed', label: 'Failed or stopped', text: 'Default importance. A session stopped or failed.' },
    { id: 'connection', label: 'Connection', text: 'Low importance. A computer disconnected or came back.' },
    { id: 'foreground', label: 'Background connection', text: 'Minimum importance. Shown while the background connection runs.' },
    { id: 'update', label: 'Updates', text: 'Low importance. A new version is available or ready.' },
  ];
  const LANGUAGE_OPTIONS = [
    { value: 'en', label: 'English' },
    { value: 'id', label: 'Bahasa Indonesia' },
  ];
  const LANGUAGE_SAMPLE = Object.freeze({
    en: [['Inbox', 'Inbox'], ['Needs you', 'Needs you'], ['Working', 'Working'], ['Settings', 'Settings'], ['Clear cached data', 'Clear cached data']],
    id: [['Inbox', 'Kotak masuk'], ['Needs you', 'Perlu jawaban Anda'], ['Working', 'Sedang bekerja'], ['Settings', 'Pengaturan'], ['Clear cached data', 'Hapus data cache']],
  });

  const iconRow = (key, node) => sys().iconRow(key, node);
  // Gives a control (an object with .el) its leading row icon; callers keep using control.el.
  function withIcon(control, key) {
    control.el = iconRow(key, control.el);
    return control;
  }
  const mount = (control) => (control instanceof Node ? control : control.el);
  const note = (text) => h('p', { class: 'sc39__note' }, text);

  function group(title, ...children) {
    const id = Fam.id('sc39-g');
    return h('section', { class: 'sc39__group', aria: { labelledby: id } }, h('h3', { class: 'sc39__group-title', id }, title), children);
  }

  function setDisabled(root, disabled) {
    root.querySelectorAll('input, select, button').forEach((control) => { control.disabled = disabled; });
    root.classList.toggle('is-disabled', disabled);
  }

  // ---- controls bound to a store path; they follow outside changes (another screen, app reset) ----
  function switchSetting(ctx, o) {
    const settings = sys().settings;
    const row = Fam.ui.switchRow({
      icon: sys().rowIconName(o.icon),
      label: o.label,
      text: o.text,
      checked: settings.get(o.path),
      onChange: (on) => { settings.set(o.path, on); if (o.onChange) o.onChange(on); },
    });
    ctx.subscribe(o.path, () => row.set(settings.get(o.path)));
    return row;
  }

  function choiceSetting(ctx, o) {
    const settings = sys().settings;
    const radios = Fam.ui.radioGroup({
      label: o.label,
      options: o.options.map((option) => Object.assign({}, option, { icon: sys().rowIconName(option.rowKey || o.icon) })),
      value: settings.get(o.path),
      onChange: (value) => settings.set(o.path, value),
    });
    const inputs = radios.el.querySelectorAll('input');
    ctx.subscribe(o.path, () => {
      const value = settings.get(o.path);
      o.options.forEach((option, i) => { inputs[i].checked = option.value === value; });
    });
    return radios;
  }

  function selectSetting(ctx, o) {
    const settings = sys().settings;
    const select = Fam.ui.select({
      label: o.label,
      options: o.options,
      value: settings.get(o.path),
      onChange: (value) => settings.set(o.path, value),
    });
    ctx.subscribe(o.path, () => select.set(settings.get(o.path)));
    return withIcon(select, o.icon);
  }

  // ---- sections ----
  // The code theme row: its value is the current theme; a tap opens the picker (SC-101). Settings > Appearance > Code theme.
  function codeThemeRow(ctx) {
    const theme = () => sys().codeTheme;
    const value = h('span', { class: 'sc39__value' }, theme().label());
    const row = Fam.ui.listRow({
      leading: sys().rowIcon('codeTheme'), title: 'Code theme', meta: value,
      trailing: Fam.icon('chevron-right', { size: 16 }), onClick: () => Fam.ui.open('SC-101'),
    });
    const sync = () => { value.textContent = theme().label(); };
    ['family', 'follow', 'variant'].forEach((k) => ctx.subscribe(theme().PATH[k], sync));
    ctx.subscribe('settings.theme', sync);
    return Fam.ui.list({ ariaLabel: 'Code theme', items: [row] });
  }

  function buildAppearance(ctx) {
    return h('div', null,
      choiceSetting(ctx, { path: 'settings.theme', label: 'Theme', options: THEME_OPTIONS, icon: 'appearance' }).el,
      group('Code', codeThemeRow(ctx)),
      note('Text size follows your phone\'s font size.'));
  }

  function archiveDaysField(ctx) {
    const settings = sys().settings;
    const path = 'settings.archiveAfterDays';
    const range = settings.ARCHIVE_DAYS;
    const field = Fam.ui.textField({
      label: 'Archive after (days)',
      type: 'number',
      value: String(settings.get(path)),
      helper: '0 = never. A session with no running process moves to Archived after this many days without activity.',
      onInput: (text) => {
        const days = settings.parseArchiveDays(text);
        if (days === null) { field.setError('Enter a whole number from ' + range.min + ' to ' + range.max + '.'); return; }
        field.setError('');
        settings.set(path, days);
      },
    });
    ctx.subscribe(path, () => {
      if (field.input !== document.activeElement) field.set(String(settings.get(path)));
    });
    return withIcon(field, 'archive');
  }

  function buildSessions(ctx) {
    return h('div', null,
      group('Lists',
        mount(selectSetting(ctx, { path: 'settings.sortBy', label: 'Sort sessions', options: SORT_OPTIONS, icon: 'sort' })),
        mount(selectSetting(ctx, { path: 'settings.groupBy', label: 'Group background sessions by', options: GROUP_OPTIONS, icon: 'groupBy' }))),
      group('Archive', mount(archiveDaysField(ctx))),
      group('Alerts',
        mount(switchSetting(ctx, { path: sys().settings.channelPath('needs-you'), icon: 'channel:needs-you', label: 'Notify when a session needs you', text: 'Same switch as the Needs you alert type in Notifications.' }))),
      group('Chat',
        mount(switchSetting(ctx, { path: 'app.streamReplies', icon: 'streamReplies', label: 'Show replies as they are written', text: 'A reply appears line by line while it is written. Off: it appears when it is finished.' }))),
      group('Decisions',
        mount(switchSetting(ctx, { path: 'settings.digestAnswerSends', icon: 'send', label: 'Answer buttons send at once', text: 'A tap on an answer sends it. Off: a tap puts it in the message box and a long press sends it. In bypass permissions mode a tap always puts it in the box.' }))),
      group('Moving',
        mount(switchSetting(ctx, { path: 'settings.askBeforeMoveRunning', icon: 'move', label: 'Ask before moving a session that is running', text: 'A working session is never moved without your answer.' }))));
  }

  function buildBackground(ctx) {
    return h('div', null,
      choiceSetting(ctx, { path: 'app.backgroundPolicy', label: 'Background connection', options: BACKGROUND_OPTIONS, icon: 'background' }).el,
      note('Sessions refresh when your computer reports a change, so there is no refresh interval to set.'),
      connectionHealth());
  }

  function permissionBanner(ctx) {
    const banner = Fam.ui.banner({
      tone: 'warning',
      title: 'Alerts are off',
      text: 'You will not be told when a session needs you.',
      actions: [{ label: 'Turn on', onClick: () => Fam.ui.open('SC-42') }],
    });
    const sync = () => { banner.hidden = Fam.store.get('app.notificationsAllowed') !== false; };
    ctx.subscribe('app.notificationsAllowed', sync, { immediate: true });
    return banner;
  }

  function needsYouWarning(ctx) {
    const settings = sys().settings;
    const path = settings.channelPath('needs-you');
    const banner = Fam.ui.banner({ tone: 'warning', title: 'Needs you is off', text: 'Approvals and questions will wait until you open the app.' });
    const sync = () => { banner.hidden = settings.get(path) !== false; };
    ctx.subscribe(path, sync, { immediate: true });
    return banner;
  }

  function buildNotifications(ctx) {
    const settings = sys().settings;
    const channelRows = CHANNELS.map((channel) => mount(switchSetting(ctx, {
      path: settings.channelPath(channel.id), label: channel.label, text: channel.text, icon: 'channel:' + channel.id,
    })));
    return h('div', null,
      permissionBanner(ctx),
      group('Alert types', needsYouWarning(ctx), channelRows),
      group('Lock screen', mount(switchSetting(ctx, {
        path: 'app.lockScreenDetails',
        icon: 'lockScreen',
        label: 'Show details on the lock screen',
        text: 'Off: the lock screen shows only that something needs you.',
        onChange: (on) => { if (Fam.notify && Fam.notify.setLockScreenDetails) Fam.notify.setLockScreenDetails(on); },
      }))));
  }

  function lockSwitch(ctx) {
    const settings = sys().settings;
    const path = 'app.appLock';
    const row = Fam.ui.switchRow({
      icon: sys().rowIconName('appLock'),
      label: 'App lock',
      text: 'Ask for your fingerprint or phone screen lock when you open Familiar.',
      checked: settings.get(path),
      onChange: (on) => {
        if (on) { settings.set(path, true); return; }
        row.set(true);
        Fam.ui.confirm({
          title: 'Turn off app lock?',
          text: 'Anyone who unlocks your phone could open Familiar and your computers.',
          confirmLabel: 'Turn off',
          cancelLabel: 'Keep on',
          tone: 'danger',
        }).then((ok) => { if (ok) settings.set(path, false); });
      },
    });
    ctx.subscribe(path, () => row.set(settings.get(path)));
    return row;
  }

  function lockGraceChoice(ctx) {
    const settings = sys().settings;
    const options = settings.LOCK_GRACE_MINUTES.map((minutes) => ({ value: minutes, label: 'Lock after ' + minutes + (minutes === 1 ? ' minute' : ' minutes') + ' in the background' }));
    const choice = choiceSetting(ctx, { path: 'app.lockAfterMin', label: 'Lock delay', options, icon: 'lockDelay' });
    ctx.subscribe('app.appLock', () => setDisabled(choice.el, !settings.get('app.appLock')), { immediate: true });
    return choice;
  }

  // Simulates the system screenshot key: approval cards and secret fields are always blocked, other screens only
  // while "Protect all screens" is on.
  function screenshotTest(ctx) {
    const settings = sys().settings;
    return Fam.ui.button({
      label: 'Try a screenshot of a chat',
      icon: 'device-mobile',
      onClick: () => {
        const blocked = settings.get('app.protectScreens');
        Fam.ui.toast({
          text: blocked ? 'Screenshot blocked. This screen is protected.' : 'Screenshot saved to your phone.',
          durationMs: SCREENSHOT_TEST_TOAST_MS,
        });
        ctx.announce(blocked ? 'Screenshot blocked' : 'Screenshot saved', 'polite');
      },
    });
  }

  function buildPrivacy(ctx) {
    return h('div', null,
      group('App lock', mount(lockSwitch(ctx)), lockGraceChoice(ctx).el),
      group('Screenshots',
        mount(switchSetting(ctx, {
          path: 'app.protectScreens',
          icon: 'protectScreens',
          label: 'Protect all screens',
          text: 'Block screenshots and hide content in recent apps. Approval cards and secret fields are always protected.',
        })),
        screenshotTest(ctx)),
      group('Clipboard', mount(switchSetting(ctx, {
        path: 'settings.clearCopiedPaths',
        icon: 'clearCopied',
        label: 'Clear copied paths and commands after 60 s',
        text: 'The clipboard is cleared a minute after you copy a path, command or file text.',
      }))),
      group('Approvals', mount(switchSetting(ctx, {
        path: 'settings.answerInChat',
        icon: 'approvals',
        label: 'Answer approvals and prompts in chat',
        text: 'On: a card answers the computer after your fingerprint. Off: a card shows what is waiting and you answer in Terminal.',
      }))),
      group('History', Fam.ui.button({
        label: 'Approval history', icon: 'checklist', variant: 'tonal',
        onClick: () => Fam.router.push('SC-61', {}),
      })),
      group('Problem reports', mount(switchSetting(ctx, {
        path: 'settings.problemReports',
        icon: 'problemReports',
        label: 'Problem reports',
        text: 'Record problems on this phone so you can report them. Nothing leaves the phone unless you send it. Off deletes the record.',
      }))));
  }

  function buildKeyboard(ctx) {
    return h('div', null,
      mount(switchSetting(ctx, {
        path: 'app.enterSends',
        icon: 'enterSends',
        label: 'Enter sends the message',
        text: 'Hardware keyboard. Off: Enter inserts a newline and Ctrl+Enter sends. The on-screen Enter always inserts a newline. Enter never answers an approval.',
      })),
      Fam.ui.button({ label: 'Keyboard shortcuts', icon: 'list-unordered', onClick: () => Fam.ui.open('SC-67') }));
  }

  // ---- updates: the manual check is a small state machine kept in the store (idle, checking, upToDate, available, error)
  function updateState() { return Fam.store.get(UPDATE_PATH) || { status: 'idle' }; }

  function finishCheck(ctx) {
    const force = Fam.store.get('ui.forceState');
    if (force === 'loading') return;
    const previous = updateState();
    if (force === 'error') {
      Fam.store.set(UPDATE_PATH, { status: 'error', checkedAt: previous.checkedAt });
      ctx.announce('Could not check for updates', 'assertive');
      return;
    }
    const offer = sys().release.check({ preReleases: sys().settings.get('settings.updatePreReleases'), security: isSecurityVariant() });
    Fam.store.set(UPDATE_PATH, { status: offer ? 'available' : 'upToDate', offer, checkedAt: Fam.clock.now() });
    if (offer && offer.security) Fam.store.patch('update', { stage: 'available', available: offer.version, securityFlagged: true });
    else if (offer && !offer.preRelease && (!sharedStage() || Fam.store.get('update.securityFlagged') === true)) Fam.store.patch('update', { stage: 'available', available: offer.version, securityFlagged: false });
    ctx.announce(offer ? 'Version ' + offer.version + ' is available' : 'You have the latest version', 'polite');
  }

  function startCheck(ctx) {
    Fam.store.set(UPDATE_PATH, { status: 'checking', checkedAt: updateState().checkedAt });
    ctx.after(UPDATE_CHECK_MS, () => finishCheck(ctx));
  }

  // The shared update model (script IS-10, SC-40) wins over the local check result while it is past "idle".
  const STAGE_TEXT = Object.freeze({
    downloading: (u) => 'Downloading' + (typeof u.percent === 'number' ? ' · ' + u.percent + ' %' : ''),
    verifying: () => 'Checking the signature',
    ready: () => 'Ready to install',
    deferred: () => 'Waiting: a card needs your answer',
    installing: () => 'Installing',
    installed: () => 'Installed',
  });

  const SECURITY_NOTE = 'Security update. It cannot be skipped.';
  const isSecurityVariant = () => Fam.store.get('ui.securityUpdate') === true;

  function sharedStage() {
    const update = Fam.store.get('update') || {};
    const known = update.stage === 'available' || Boolean(STAGE_TEXT[update.stage]);
    return known ? update : null;
  }

  // The whole banner opens the update (the action button stays for keyboard and screen readers).
  function opensUpdate(banner, open) {
    banner.classList.add('sc39__banner-link');
    banner.addEventListener('click', (e) => { if (!e.target.closest('button')) open(); });
    return banner;
  }

  function sharedStatusView() {
    const update = sharedStage();
    const open = () => Fam.ui.open('SC-40');
    const version = isSecurityVariant() ? sys().release.SECURITY_OFFER.version : update.available;
    const security = isSecurityVariant() || update.securityFlagged === true;
    if (update.stage === 'available') {
      return opensUpdate(Fam.ui.banner({
        tone: security ? 'warning' : 'info', title: 'Version ' + version + ' is available', text: security ? SECURITY_NOTE : null,
        actions: [{ label: 'View ' + version, onClick: open }],
      }), open);
    }
    return opensUpdate(Fam.ui.banner({
      tone: 'info', title: 'Version ' + version, text: STAGE_TEXT[update.stage](update),
      actions: [{ label: 'View update', onClick: open }],
    }), open);
  }

  function updateStatusView(ctx, state) {
    if (sharedStage()) return sharedStatusView();
    if (state.status === 'checking') return h('p', { class: 'sc39__checking', role: 'status' }, Fam.ui.spinner('Checking for updates'), 'Checking for updates...');
    if (state.status === 'upToDate') return Fam.ui.banner({ tone: 'success', title: 'You have the latest version', text: 'Checked ' + Fam.format.dateTime(state.checkedAt) + '.' });
    if (state.status === 'available') {
      const offer = state.offer;
      const detail = Fam.format.bytes(offer.sizeBytes) + (offer.preRelease ? ' · pre-release' : '') + (offer.security ? ' · ' + SECURITY_NOTE : '');
      const open = () => Fam.ui.open('SC-40', { version: offer.version });
      return opensUpdate(Fam.ui.banner({
        tone: 'info',
        title: 'Version ' + offer.version + ' is available',
        text: detail,
        actions: [{ label: 'View ' + offer.version, onClick: open }],
      }), open);
    }
    if (state.status === 'error') {
      return Fam.ui.banner({
        tone: 'error',
        title: 'Could not check for updates',
        text: 'The update server did not answer. Your version is unchanged.',
        actions: [{ label: 'Retry', onClick: () => startCheck(ctx) }],
      });
    }
    return note(state.checkedAt ? 'Last checked ' + Fam.format.dateTime(state.checkedAt) + '.' : 'Not checked yet.');
  }

  function buildUpdates(ctx) {
    const settings = sys().settings;
    const status = h('div', { class: 'sc39__update-status' });
    const checkButton = Fam.ui.button({ label: 'Check now', icon: 'refresh', onClick: () => startCheck(ctx) });
    const optionRows = h('div', { class: 'sc39__options' },
      mount(switchSetting(ctx, { path: 'settings.updateWifiOnly', icon: 'wifi', label: 'Download on Wi-Fi only', text: 'Off: also download on mobile data.' })),
      mount(switchSetting(ctx, { path: 'settings.updatePreReleases', icon: 'preRelease', label: 'Receive pre-releases', text: 'Try new versions early. They may be less stable. Off by default.' })),
      mount(switchSetting(ctx, { path: 'settings.updateAskBeforeInstall', icon: 'askInstall', label: 'Ask before installing', text: 'Off: Familiar installs when you are not using the app.' })));

    const renderStatus = () => {
      const state = updateState();
      status.replaceChildren(updateStatusView(ctx, state));
      checkButton.disabled = state.status === 'checking' || !settings.get('settings.updateCheck');
    };
    const renderEnabled = () => {
      const on = settings.get('settings.updateCheck');
      setDisabled(optionRows, !on);
      renderStatus();
    };

    ctx.subscribe(UPDATE_PATH, renderStatus);
    ctx.subscribe('update', renderStatus);
    ctx.subscribe('settings.updateCheck', renderEnabled);
    ctx.subscribe('settings.updatePreReleases', () => {
      const state = updateState();
      if (state.status === 'available' || state.status === 'upToDate') Fam.store.set(UPDATE_PATH, { status: 'idle', checkedAt: state.checkedAt });
    });
    renderEnabled();
    if (updateState().status === 'checking') ctx.after(UPDATE_CHECK_MS, () => finishCheck(ctx));

    return h('div', null,
      group('This version',
        iconRow('version', h('p', { class: 'sc39__version' }, 'Version ' + sys().release.current + ' (build ' + sys().release.build + ')')),
        status, checkButton,
        Fam.ui.button({ label: 'What\'s new', icon: 'versions', variant: 'text', onClick: () => Fam.ui.open('SC-40', { view: 'whatsNew' }) })),
      group('Automatic updates',
        mount(switchSetting(ctx, {
          path: 'settings.updateCheck',
          icon: 'updates',
          label: 'Check for updates',
          text: 'Once a day. The update server sees your IP address and the app version.',
        })),
        optionRows,
        note('Channel: Stable. The beta is a separate app that installs next to this one.')));
  }

  function computerName(id) {
    const found = (Fam.store.get('computers') || []).find((c) => c.id === id);
    return found ? Fam.text.safe(found.name) : id;
  }

  function buildStorage(ctx) {
    const cache = sys().cache;
    const sizes = h('dl', { class: 'sc39__sizes' });
    const perComputer = h('ul', { class: 'sc39__computers', 'aria-label': 'Cached data per computer' });
    const clearButton = Fam.ui.button({ label: 'Clear cached data', icon: 'trash', onClick: () => Fam.ui.open('SC-80') });
    const render = () => {
      const s = cache.sizes();
      sizes.replaceChildren(
        h('dt', null, 'Cached lists'), h('dd', null, Fam.format.bytes(s.lists)),
        h('dt', null, 'Preview cache'), h('dd', null, Fam.format.bytes(s.previews)));
      perComputer.replaceChildren(...cache.computerIds().map((id) => h('li', { class: 'sc39__computer' },
        iconRow('computers', h('span', null, computerName(id) + ': ' + Fam.format.bytes(cache.sizes(id).total))),
        Fam.ui.button({ label: 'Clear', variant: 'text', disabled: cache.sizes(id).total === 0, onClick: () => Fam.ui.open('SC-80', { computerId: id }) }))));
      clearButton.disabled = s.total === 0;
    };
    ctx.subscribe('cache', render, { immediate: true });
    return h('div', null, iconRow('cache', sizes), perComputer, note('Your computers, keys and settings stay when you clear cached data.'), clearButton);
  }

  // US-078.1 and US-057.5: connection health (start, end, reason, gaps) is per computer, on SC-38.
  function connectionHealth() {
    const computers = Fam.store.get('computers') || [];
    const rows = computers.map((c) => Fam.ui.listRow({
      leading: sys().rowIcon('connectionHealth'),
      title: Fam.text.safe(c.name),
      subtitle: 'Connection history and health',
      trailing: Fam.icon('chevron-right', { size: 16 }),
      onClick: () => Fam.router.push('SC-38', { computerId: c.id }),
    }));
    return group('Connection health',
      rows.length ? Fam.ui.list({ ariaLabel: 'Connection health per computer', items: rows }) : note('No computers yet.'));
  }

  function languageSample(language) {
    const rows = LANGUAGE_SAMPLE[language] || LANGUAGE_SAMPLE.en;
    return h('dl', { class: 'sc39__sample', lang: language },
      rows.map(([source, translated]) => [h('dt', { lang: 'en' }, source), h('dd', null, translated)]));
  }

  function buildLanguage(ctx) {
    const settings = sys().settings;
    const sample = h('div', { class: 'sc39__sample-host' });
    const render = () => sample.replaceChildren(languageSample(settings.get('app.language')));
    ctx.subscribe('app.language', render, { immediate: true });
    return h('div', null,
      choiceSetting(ctx, { path: 'app.language', label: 'Language', options: LANGUAGE_OPTIONS, icon: 'language' }).el,
      h('h3', { class: 'sc39__group-title' }, 'Sample'),
      sample,
      note('Product names are not translated.'));
  }

  const SECTIONS = Object.freeze([
    { id: 'appearance', title: 'Appearance', subtitle: 'Theme', build: buildAppearance },
    { id: 'sessions', title: 'Sessions', subtitle: 'Sort, group and archive', build: buildSessions },
    { id: 'background', title: 'Background connection', subtitle: 'Stay connected while sessions run', build: buildBackground },
    { id: 'notifications', title: 'Notifications', subtitle: 'Alert types and the lock screen', build: buildNotifications },
    { id: 'privacy', title: 'Privacy and security', subtitle: 'App lock, screenshots, clipboard', build: buildPrivacy },
    { id: 'keyboard', title: 'Keyboard', subtitle: 'Enter key and shortcuts', build: buildKeyboard },
    { id: 'updates', title: 'Updates', subtitle: 'Check, download and install', build: buildUpdates },
    { id: 'storage', title: 'Storage', subtitle: 'Cached data', build: buildStorage },
    { id: 'language', title: 'Language', subtitle: 'English, Bahasa Indonesia', build: buildLanguage },
    { id: 'report', title: 'Report a problem', subtitle: 'Review it, then submit on GitHub', sheet: 'SC-81' },
    { id: 'about', title: 'About', subtitle: 'Version, licences, usage, diagnostics', screen: 'SC-65' },
  ]);
  const SECTION_BY_ID = SECTIONS.reduce((map, section) => { map[section.id] = section; return map; }, {});
  const isPage = (id) => Boolean(SECTION_BY_ID[id]) && !SECTION_BY_ID[id].screen && !SECTION_BY_ID[id].sheet;

  // ---- view: category list plus section pane, switched by layout ----
  function activeSection(ctx, split) {
    const requested = ctx.params.section;
    const fromParams = isPage(requested) ? requested : null;
    if (!split) return fromParams;
    const stored = Fam.store.get(SECTION_PATH);
    return isPage(stored) ? stored : fromParams || DEFAULT_SECTION;
  }

  function navRow(ctx, section, onSelect) {
    return Fam.ui.listRow({
      leading: sys().rowIcon(section.id),
      title: section.title,
      subtitle: section.subtitle,
      trailing: Fam.icon('chevron-right', { size: 16 }),
      onClick: () => onSelect(section),
    });
  }

  function createView(ctx) {
    const rows = {};
    const panes = {};
    const nav = Fam.ui.list({ ariaLabel: 'Settings categories', items: [] });
    const navHost = h('div', { class: 'sc39__nav' }, nav);
    const paneHost = h('div', { class: 'sc39__pane' });
    const root = h('div', { class: 'sc39' }, navHost, paneHost);

    // Two panes only when this pane itself is wide enough (the sidebar and a fold can narrow it) and the posture is flat.
    const isSplit = () => ctx.layout.get().listDetail && ctx.layout.get().posture === 'flat' && root.clientWidth >= SPLIT_MIN_WIDTH_DP;

    const select = (section) => {
      if (section.sheet) { Fam.ui.open(section.sheet); return; }
      if (section.screen) { Fam.router.push(section.screen); return; }
      if (isSplit()) { Fam.store.set(SECTION_PATH, section.id); sync(); return; }
      Fam.router.push('SC-39', { section: section.id });
    };

    SECTIONS.forEach((section) => {
      rows[section.id] = navRow(ctx, section, select);
      if (section.sheet === 'SC-81') rows[section.id].dataset.reportEntry = '';
      nav.append(rows[section.id]);
    });

    function paneFor(id) {
      if (!panes[id]) {
        const section = SECTION_BY_ID[id];
        panes[id] = h('section', { class: 'sc39__section', aria: { label: section.title } }, h('h2', { class: 'sc39__title' }, section.title), section.build(ctx));
        paneHost.append(panes[id]);
      }
      return panes[id];
    }

    function sync() {
      const split = isSplit();
      const active = activeSection(ctx, split);
      root.classList.toggle('is-split', split);
      navHost.hidden = !split && active !== null;
      paneHost.hidden = active === null;
      if (active) paneFor(active);
      Object.keys(panes).forEach((id) => { panes[id].hidden = id !== active; });
      Object.keys(rows).forEach((id) => {
        const on = split && id === active;
        rows[id].classList.toggle('is-selected', on);
        if (on) rows[id].setAttribute('aria-current', 'true'); else rows[id].removeAttribute('aria-current');
      });
      ctx.setTitle(!split && active ? SECTION_BY_ID[active].title : 'Settings');
    }

    if (isPage(ctx.params.section)) Fam.store.set(SECTION_PATH, ctx.params.section);
    ctx.onLayout(sync);
    const observer = new ResizeObserver(sync);
    observer.observe(root);
    ctx.onDispose(() => observer.disconnect());
    return root;
  }

  Fam.registerScreen('SC-39', {
    title: 'Settings',
    module: 'system',
    dest: 'computers',
    wide: true,
    render(ctx) {
      // #/settings/about is the About screen, not a settings page.
      if (ctx.params.section === 'about') { Promise.resolve().then(() => Fam.router.replace('SC-65')); return; }
      ctx.body.append(createView(ctx));
    },
  });
}(window.Fam = window.Fam || {}));
