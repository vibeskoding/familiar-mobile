(function (Fam) {
  'use strict';
  // SC-14 New session: composer-first start in a project. Offline queues the start; trust and a missing `claude` are handled.
  const h = Fam.h;
  const lib = () => Fam.lib.sessions;

  const TITLE_MAX_CHARS = 60;
  const SENT_AFTER_MS = 3000;
  const PROMPT_ROWS = 2;
  const FAKE_PID = 41200;
  const PROMPT_PLACEHOLDER = 'What should it work on?';
  const DEFAULT_MODE_ID = 'default';
  const START_LATER_TEXT = 'Will start when connected';
  const MODEL_NAME = 'Opus 5.5';
  const EFFORT_NAME = 'High';
  const MODEL_LABEL = MODEL_NAME + ' · ' + EFFORT_NAME;
  const UUID_PREFIX = '0b1e5a7c-0000-4000-8000-';
  const UUID_TAIL_DIGITS = 12;
  const JOB_ID_RADIX = 16;
  const JOB_ID_DIGITS = 8;

  const contextOf = (params) => {
    const project = lib().projectById(params.projectId) || (lib().primaryContext() || {}).project || null;
    return { project, computer: project ? lib().computerById(project.computerId) : null };
  };

  // Next free short id 's25' and its fake uuid. O(S).
  function nextSessionIds() {
    const numbers = (Fam.store.get('sessions') || []).map((s) => Number((/^s(\d+)$/.exec(lib().keyOf(s)) || [0, 0])[1]));
    const n = Math.max(0, ...numbers) + 1;
    return { id: 's' + String(n).padStart(2, '0'), sessionId: UUID_PREFIX + String(n).padStart(UUID_TAIL_DIGITS, '0'), n };
  }

  // Creates the session and its first message ("Sending", then sent after SENT_AFTER_MS). Returns the short id ('s25'): routes and chat use it.
  function startSession({ project, prompt, name, modeId }) {
    const { id, sessionId, n } = nextSessionIds();
    const now = Fam.clock.now();
    const firstLine = prompt.trim().split('\n')[0];
    Fam.store.batch(() => {
      Fam.store.append('sessions', {
        id, sessionId, jobId: (n * 2654435761 % 4294967296).toString(JOB_ID_RADIX).padStart(JOB_ID_DIGITS, '0'),
        computerId: project.computerId, projectId: project.id, cwd: project.path, name: name || null,
        title: Fam.text.truncate(firstLine, TITLE_MAX_CHARS), firstPrompt: prompt.trim(), summary: '', startedAt: now, lastActivity: now,
        model: MODEL_NAME, effort: EFFORT_NAME, permissionMode: modeId || DEFAULT_MODE_ID, kind: 'background', state: 'working', hasProcess: true, pid: FAKE_PID + n,
        groupId: null, archivedAt: null, removePendingUntil: null, attachedElsewhere: false, worktree: false, waitingFor: null,
        rewoundTo: null, unread: false, activity: 'Starting',
      });
      Fam.store.set('transcripts.' + id, [{ id: id + '-e1', type: 'user', text: prompt.trim(), ts: now, send: 'sending' }]);
    });
    Fam.clock.after(SENT_AFTER_MS, () => {
      Fam.store.update('transcripts.' + id, (entries) => (entries || []).map((e) => (e.send === 'sending' ? Object.assign({}, e, { send: 'sent' }) : e)));
      Fam.store.patchById('sessions', id, { activity: 'Working' });
    });
    Fam.bus.emit('sessions:session:changed', { sessionId: id });
    return id;
  }

  // Outbox (flow 3.2): queued starts run as soon as their computer is connected again. An app-level service, set up once at boot.
  function flushOutbox(computers) {
    const queue = Fam.store.get('startOutbox') || [];
    const ready = queue.filter((job) => ((computers || []).find((c) => c.id === job.computerId) || {}).status === 'connected');
    if (!ready.length) return;
    Fam.store.set('startOutbox', queue.filter((job) => !ready.includes(job)));
    ready.forEach((job) => {
      const project = lib().projectById(job.projectId);
      if (!project) return;
      const sessionId = startSession({ project, prompt: job.prompt, name: job.name, modeId: job.modeId });
      Fam.notify.post({ channel: 'finished', title: 'Session started', text: Fam.text.truncate(job.prompt, TITLE_MAX_CHARS), onOpen: { route: Fam.router.link('SC-15', { sessionId }) } });
    });
  }
  Fam.onBoot(() => Fam.store.subscribe('computers', flushOutbox));

  Fam.registerScreen('SC-14', {
    title: 'New session',
    module: 'sessions',
    slot: 'detail',
    dest: 'projects',
    parent: 'SC-11',
    render(ctx) {
      const { project, computer } = contextOf(ctx.params);
      const root = h('div', { class: 'sc14' });
      ctx.body.append(root);
      if (!project) {
        root.append(Fam.ui.emptyState({
          icon: 'folder', title: 'Choose a project first', text: 'A session starts in a folder on one of your computers.',
          actions: [{ label: 'Choose project', variant: 'filled', onClick: () => Fam.ui.open('SC-76', {}) }],
        }));
        return;
      }

      const state = lib().screenState(ctx);
      const draftKey = 'draft-' + project.id;
      const draft = () => state.get(draftKey, { prompt: '', name: '', nameOpen: false, modeId: DEFAULT_MODE_ID });
      const patchDraft = (partial) => state.set(draftKey, Object.assign({}, draft(), partial));
      const notice = h('div', { class: 'sc14-notice' });

      ctx.setSubtitle(lib().projectLabel(project) + ' · ' + (computer ? computer.name : ''));
      const nameField = Fam.ui.textField({ label: 'Title (optional)', value: draft().name, onInput: (v) => patchDraft({ name: v }) });
      const nameHost = h('div', { class: 'sc14-name', hidden: !draft().nameOpen }, nameField.el);
      const toggleName = () => {
        const open = nameHost.hidden;
        nameHost.hidden = !open;
        patchDraft({ nameOpen: open });
        if (open) nameField.input.focus();
      };
      const changeProject = () => Fam.ui.open('SC-76', {}).closed.then((id) => { if (id) Fam.router.replace('SC-14', { projectId: id }); });
      ctx.setActions([{
        icon: 'kebab-vertical', label: 'More actions',
        menu: [{ label: 'Change project…', icon: lib().currentFolderIcon(), onClick: changeProject }, { label: 'Title…', icon: 'edit', onClick: toggleName }],
      }]);
      root.append(notice, nameHost);

      // One box, two rows: the prompt (2 rows), then the footer with the model and the send button inside the box.
      const prompt = Fam.ui.textField({
        label: 'Prompt', multiline: true, rows: PROMPT_ROWS, placeholder: PROMPT_PLACEHOLDER, value: draft().prompt,
        onInput: (v) => patchDraft({ prompt: v }),
      });
      prompt.el.querySelector('label').classList.add('fam-sr-only');
      prompt.input.dataset.autofocus = '';
      const modelButton = h('button', { type: 'button', class: 'sc14-model', 'aria-label': 'Model ' + MODEL_LABEL + '. Change', on: { click: () => Fam.ui.open('SC-23', { sessionId: '' }) } },
        h('span', null, MODEL_LABEL), Fam.icon('chevron-down', { size: 14 }));
      const startButton = Fam.ui.iconButton({ icon: 'send', label: 'Start session', onClick: () => submit() });
      const composer = () => Fam.lib.chat.composer;
      const modeButton = h('button', { type: 'button', class: 'sc14-mode', 'aria-haspopup': 'menu', on: { click: () => openModeMenu() } });
      function paintMode() {
        const mode = composer().modes.list('').find((m) => m.id === draft().modeId) || composer().modes.list('')[0];
        modeButton.replaceChildren(Fam.icon(composer().modeIcon(mode.id), { size: 16 }), h('span', { class: 'sc14-mode__label' }, mode.label), Fam.icon('chevron-down', { size: 12 }));
        modeButton.setAttribute('aria-label', 'Permission mode ' + mode.label + '. Change');
      }
      // A mode with an effect asks once, naming it, as in the chat composer.
      function openModeMenu() {
        Fam.ui.menu({
          anchor: modeButton, title: 'Permission mode',
          items: composer().modes.list('').map((m) => ({
            label: m.label, icon: composer().modeIcon(m.id), checked: m.id === draft().modeId,
            onClick: async () => {
              if (m.effect && !(await Fam.ui.confirm({ title: m.label + '?', text: m.effect, confirmLabel: 'Use ' + m.label, tone: 'danger' }))) return;
              patchDraft({ modeId: m.id });
              paintMode();
            },
          })),
        });
      }
      // Decision #59: labels show from 840 dp, as in the chat composer; below that the mode button is icon and chevron (the name stays in its accessible name).
      ctx.onLayout((layout) => { modeButton.dataset.labeled = String(layout.width >= Fam.config.breakpoints.expanded); });
      paintMode();
      ctx.dock.append(h('div', { class: 'sc14-composer' }, prompt.el, h('div', { class: 'sc14-composer__foot' }, modeButton, modelButton, startButton)));

      const note = h('p', { class: 'sc14-note' });
      root.append(note);
      const reachable = () => lib().isReachable(computer);
      const showNotice = (spec) => { Fam.clear(notice); if (spec) notice.append(Fam.ui.banner(spec)); };

      let reported = false;
      function syncNotice() {
        const failing = lib().forcedState() === 'error';
        const report = Fam.lib.system.problemReport;
        if (failing) {
          showNotice({
            tone: 'error', title: 'Could not start', text: 'The `claude` command was not found on ' + computer.name + '.',
            actions: [{ label: 'Run check', onClick: () => Fam.router.go(Fam.router.link('SC-07', { computerId: computer.id })) }],
          });
          if (!reported) report.record('start.failed');
          if (report.enabled()) notice.append(report.entryButton('start.failed'));
        } else showNotice(null);
        reported = failing;
        note.textContent = START_LATER_TEXT;
        note.hidden = reachable() || failing;
        const label = reachable() ? 'Start session' : 'Queue session';
        startButton.setAttribute('aria-label', label);
        startButton.title = label;
      }

      function queue(values) {
        Fam.store.append('startOutbox', { id: Fam.id('start-queue'), computerId: computer.id, projectId: project.id, prompt: values.prompt, name: values.name, modeId: values.modeId });
        patchDraft({ prompt: '', name: '' });
        prompt.set(''); nameField.set('');
        Fam.ui.toast({ text: 'Queued. ' + START_LATER_TEXT + ' to ' + computer.name + '.' });
        Fam.router.back();
      }

      function launch(values) {
        Fam.lib.system.problemReport.action('chat.new');
        const sessionId = startSession({ project, prompt: values.prompt, name: values.name, modeId: values.modeId });
        patchDraft({ prompt: '', name: '' });
        lib().touchRecent(project.id);
        Fam.router.back();
        Fam.router.show('SC-15', { sessionId });
        // After the navigation: Router.back() would close this explainer instead of leaving SC-14.
        Fam.lib.system.askNotificationsOnce();
      }

      function askTrust(values) {
        Fam.ui.open('SC-13', { computerId: computer.id, path: project.path, returnTo: 'new' }).closed.then((result) => {
          if (result && result.trusted) { lib().trustFolder(computer.id, project.path); launch(values); }
        });
      }

      function submit() {
        const text = prompt.value().trim();
        prompt.setError(text ? '' : 'Enter a prompt to start.');
        let name = '';
        if (nameField.value().trim()) {
          const checked = lib().actions.validateName(nameField.value());
          nameField.setError(checked.ok ? '' : checked.reason);
          if (!checked.ok) { nameHost.hidden = false; return; }
          name = checked.name;
        } else nameField.setError('');
        if (!text) { prompt.input.focus(); return; }
        const values = { prompt: text, name, modeId: draft().modeId };
        if (lib().forcedState() === 'error') { syncNotice(); return; }
        if (!reachable()) { queue(values); return; }
        if (lib().folderNeedsTrust(computer.id, project.path)) { askTrust(values); return; }
        launch(values);
      }

      prompt.input.addEventListener('keydown', (e) => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) { e.preventDefault(); submit(); } });
      ctx.select((s) => ({ computers: s.computers, force: s.ui && s.ui.forceState }), syncNotice);
      syncNotice();
    },
  });
}(window.Fam = window.Fam || {}));
