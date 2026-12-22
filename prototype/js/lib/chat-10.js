/*
 * chat-10: the Agents panel (owner b09-chat-screen, addendum Y). Exposes Fam.lib.chat.activity; call at RENDER time.
 * One panel, one scroller: header ("Agents" + "14 agents, 3 running"), then Workflows, the tree (the main session row and the
 * subagents under a thin rule, newest first, finished ones beyond 10 fold into "N earlier agents"), and Background tasks.
 * A row drills down inside the same panel (header gets a back button): an agent shows status, type, Prompt, "Tool calls (N of M)",
 * "Open transcript" (a read-only transcript of that agent, chat-01 renderers) and "Stop agent" (one confirmation); a shell task
 * shows its Output (live tail on the simulated clock) and "Stop". Data comes from Fam.lib.chat.agents (chat-17).
 *
 *   activity.mount(ctx, container, {sessionId, agentId?, section?, embedded?}) -> {destroy()}
 *       agentId opens that agent's drill-down; section 'workflows' scrolls to the Workflows section. `embedded` drops the
 *       panel's own scroller (SC-15 tabletop dock, where the dock half scrolls).
 *   activity.counts(sessionId) -> {total, running}      same as Fam.lib.chat.agents.counts
 * Drill-down state lives in the store (ui.SC-85.view.<sessionId>), so a repaint or a resize keeps the place.
 * Complexity: one O(transcript + agents) list per repaint; rows are rebuilt (tens).
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};
  const agentsApi = () => Fam.lib.chat.agents;
  const overlays = () => Fam.lib.chat.overlays;

  const TICK_MS = 1000;
  const TAIL_MS = 2000;
  const FOLD_AFTER = 10;
  const TOOLS_SHOWN = 5;
  const OUTPUT_TAIL_LINES = 12;
  const PROMPT_PREVIEW_LINES = 12;
  const STATUS_WORD = { running: 'Running', finished: 'Done', stopped: 'Stopped', failed: 'Failed', queued: 'Queued', unknown: 'No result' };
  const TASK_WORD = { running: 'Running', finished: 'Done', stopped: 'Stopped' };
  // An agent state as a status of the session matrix (DEC-165): the word beside it says which of "Stopped" and "Failed" it is.
  const ICON_STATUS = { running: 'running', finished: 'done', stopped: 'killed', failed: 'killed', queued: 'idle', unknown: 'archived' };
  const RUN_DOT = { running: 'running', done: 'finished', failed: 'failed', stopped: 'stopped' };

  const viewPath = (id) => 'ui.SC-85.view.' + id;
  const earlierPath = (id) => 'ui.SC-85.earlier.' + id;
  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);

  // Tool-call and agent-run durations are precise below 10 s ("2.1s"); the session and turn clocks use the plain format.
  const durationText = (ms) => (ms === null || ms === undefined ? '' : Fam.format.duration(ms, { precise: true }));
  const tokensText = (n) => Fam.format.tokens(n || 0) + ' tokens';

  // An agent runs where its session is: the dot takes the session's place and fork, and the full name of a status icon.
  function dot(sessionId, status) {
    const session = sessionOf(sessionId);
    const folders = session ? Fam.model.workspaceFolders(session.computerId) : [];
    const spec = { status: ICON_STATUS[status] || 'done', location: Fam.model.locationOf(session, folders), fork: Fam.model.isForked(session) };
    const mark = Fam.ui.statusMark(spec, Fam.model.describeIcon(spec, STATUS_WORD[status] || status));
    mark.classList.add('chat10-dot');
    return mark;
  }

  // Elapsed text; a running one carries data-live (the start time) so the ticker keeps it current.
  function elapsedNode(entry, sinceKey) {
    const ms = agentsApi().elapsed(entry);
    const node = h('span', { class: 'chat10-time' }, durationText(ms));
    if (entry.status === 'running') node.dataset[sinceKey || 'live'] = String(entry.startedAt);
    return node;
  }

  const toolRow = (sessionId, tool) => h('li', { class: 'chat10-tool', dataset: { status: tool.status } },
    dot(sessionId, tool.status === 'running' ? 'running' : tool.status === 'ok' ? 'finished' : 'failed'),
    h('span', { class: 'chat10-tool__line' }, overlays().toolLine(tool)), h('span', { class: 'chat10-time' }, durationText(tool.durationMs)));

  // ---- List view ------------------------------------------------------------------------------------------------------

  function headerLine(sessionId) {
    const { total, running } = agentsApi().counts(sessionId);
    return Fam.format.count(total, 'agent') + (running ? ', ' + running + ' running' : '');
  }

  function mainRow(sessionId) {
    const session = sessionOf(sessionId);
    const ctxApi = Fam.lib.chat.context;
    const used = ctxApi ? ctxApi.get(sessionId).used : 0;
    const meta = [(session && session.model) || 'Model A', used ? (ctxApi.format(used) + ' tokens in context') : null].filter(Boolean).join(' \u00b7 ');
    return h('div', { class: 'chat10-main' }, session ? Fam.ui.stateBullet(session) : null,
      h('span', { class: 'chat10-row__text' }, h('span', { class: 'chat10-row__title' }, 'Main session'), h('span', { class: 'chat10-row__meta' }, meta)));
  }

  function agentRow(sessionId, agent, open) {
    const second = agent.status === 'running' ? (agent.action || STATUS_WORD.running) : STATUS_WORD[agent.status];
    return h('li', { class: 'chat10-item' }, h('button', { type: 'button', class: 'chat10-row', dataset: { agent: agent.id, status: agent.status }, on: { click: () => open({ agent: agent.id }) } },
      dot(sessionId, agent.status),
      h('span', { class: 'chat10-row__text' },
        h('span', { class: 'chat10-row__line' }, h('span', { class: 'chat10-row__title' }, Fam.text.safe(agent.title)), elapsedNode(agent)),
        h('span', { class: 'chat10-row__line chat10-row__meta' }, h('span', { class: 'chat10-row__action' }, Fam.text.safe(second)), h('span', null, tokensText(agent.tokens)))),
      Fam.icon('chevron-right', { size: 14 })));
  }

  function taskRow(sessionId, task, open) {
    return h('li', { class: 'chat10-item' }, h('button', { type: 'button', class: 'chat10-row', dataset: { task: task.id, status: task.status }, on: { click: () => open({ task: task.id }) } },
      dot(sessionId, task.status === 'running' ? 'running' : task.status === 'stopped' ? 'stopped' : 'finished'),
      h('span', { class: 'chat10-row__text' },
        h('span', { class: 'chat10-row__line' }, h('span', { class: 'chat10-row__title chat10-mono' }, Fam.text.safe(task.command)), elapsedNode(task)),
        h('span', { class: 'chat10-row__line chat10-row__meta' }, h('span', null, TASK_WORD[task.status] + ' \u00b7 shell'))),
      Fam.icon('chevron-right', { size: 14 })));
  }

  const section = (icon, title, children) => h('section', { class: 'chat10-section' },
    h('h3', { class: 'chat10-section__title' }, Fam.icon(icon, { size: 14 }), h('span', null, title)), children);

  // The row strings come from the workflows lib (SC-98 and the transcript use the same ones): "Verify (2 of 2)", "3 of 6 agents done".
  function workflowRow(run, sessionId) {
    const labels = Fam.lib.chat.workflows.labels(run);
    const live = run.status === 'running';
    const timeNode = h('span', { class: 'chat10-time' }, labels.elapsed);
    if (live) timeNode.dataset.live = String(run.startedAt);
    return h('li', { class: 'chat10-item' }, h('button', { type: 'button', class: 'chat10-row', dataset: { run: run.id }, on: { click: () => Fam.ui.open('SC-98', { sessionId, runId: run.id, from: 'SC-85' }) } },
      dot(sessionId, RUN_DOT[run.status] || 'finished'),
      h('span', { class: 'chat10-row__text' },
        h('span', { class: 'chat10-row__line' }, h('span', { class: 'chat10-row__title' }, Fam.text.safe(run.name)), timeNode),
        h('span', { class: 'chat10-row__line chat10-row__meta' },
          h('span', { class: 'chat10-row__action' }, [labels.phase, labels.agents].filter(Boolean).join(' \u00b7 ')), h('span', null, labels.tokens))),
      Fam.icon('chevron-right', { size: 14 })));
  }

  function listContent(sessionId, open) {
    const api = agentsApi();
    const all = api.view(sessionId);
    const running = all.filter((a) => a.status === 'running');
    const ended = all.filter((a) => a.status !== 'running');
    const showAll = Boolean(Fam.store.get(earlierPath(sessionId)));
    const shown = showAll ? ended : ended.slice(0, FOLD_AFTER);
    const folded = ended.length - shown.length;
    const wf = Fam.lib.chat.workflows;
    const runs = wf && wf.list ? wf.list(sessionId) : [];
    const nodes = [];
    if (runs.length) nodes.push(h('div', { class: 'chat10-anchor', dataset: { section: 'workflows' } }, section('merge', 'Workflows', h('ul', { class: 'chat10-list' }, runs.map((r) => workflowRow(r, sessionId))))));
    const tree = running.concat(shown).map((a) => agentRow(sessionId, a, open));
    if (folded > 0 || showAll && ended.length > FOLD_AFTER) {
      tree.push(h('li', { class: 'chat10-item' }, h('button', { type: 'button', class: 'chat10-fold', aria: { expanded: String(showAll) }, on: { click: () => Fam.store.set(earlierPath(sessionId), !showAll) } },
        Fam.icon(showAll ? 'chevron-up' : 'chevron-down', { size: 14 }), h('span', null, showAll ? 'Show fewer' : folded + (folded === 1 ? ' earlier agent' : ' earlier agents')))));
    }
    nodes.push(mainRow(sessionId), h('ul', { class: 'chat10-tree' }, tree));
    const tasks = api.tasks(sessionId);
    if (tasks.length) nodes.push(section('terminal', 'Background tasks', h('ul', { class: 'chat10-list' }, tasks.map((t) => taskRow(sessionId, t, open)))));
    if (!all.length && !tasks.length && !runs.length) nodes.push(h('p', { class: 'chat10-empty' }, 'No agents in this session yet.'));
    return nodes;
  }

  // ---- Drill-down views -----------------------------------------------------------------------------------------------

  const button = (label, variant, onClick) => Fam.ui.button({ label, variant, onClick });

  async function confirmStop(title, text, label) {
    return Fam.ui.confirm({ title, text, confirmLabel: label, cancelLabel: 'Cancel', tone: 'danger' });
  }

  // An agent of this session's registry, or one of a workflow run (read only here: SC-98 owns its controls).
  function resolveAgent(sessionId, agentId) {
    const own = agentsApi().view(sessionId).find((a) => a.id === agentId);
    if (own) return own;
    const wf = Fam.lib.chat.workflows;
    const external = wf && wf.agent ? wf.agent(sessionId, agentId) : null;
    return external ? Object.assign({ model: null, background: false, prompt: '', summary: '' }, external, { external: true, tools: external.tools || [] }) : null;
  }

  function agentContent(sessionId, agentId, api) {
    const agent = resolveAgent(sessionId, agentId);
    if (!agent) return [h('p', { class: 'chat10-empty' }, 'This agent is no longer listed.')];
    const shown = Boolean(Fam.store.get('ui.SC-85.tools.' + agentId));
    const tools = shown ? agent.tools : agent.tools.slice(-TOOLS_SHOWN);
    const promptOpen = Boolean(Fam.store.get('ui.SC-85.prompt.' + agentId));
    const status = h('p', { class: 'chat10-status' }, dot(sessionId, agent.status), h('span', null, STATUS_WORD[agent.status] + ' \u00b7 '), elapsedNode(agent),
      h('span', null, ' \u00b7 ' + tokensText(agent.tokens)));
    const meta = [agent.type, agent.model, agent.background ? 'background' : null].filter(Boolean).join(' \u00b7 ');
    const prompt = !agent.prompt ? null : h('div', { class: 'chat10-prompt' },
      h('button', { type: 'button', class: 'chat10-disclosure', aria: { expanded: String(promptOpen) }, on: { click: () => Fam.store.set('ui.SC-85.prompt.' + agentId, !promptOpen) } },
        Fam.icon(promptOpen ? 'chevron-down' : 'chevron-right', { size: 14 }), h('span', null, 'Prompt')),
      promptOpen ? h('pre', { class: 'chat10-pre' }, Fam.text.safe(agent.prompt).split('\n').slice(0, PROMPT_PREVIEW_LINES).join('\n')) : null);
    const toolsNode = h('div', { class: 'chat10-tools' },
      h('h4', { class: 'chat10-subtitle' }, 'Tool calls (' + tools.length + ' of ' + agent.tools.length + ')'),
      h('ul', { class: 'chat10-list' }, tools.map((tool) => toolRow(sessionId, tool))),
      !shown && agent.tools.length > tools.length ? h('button', { type: 'button', class: 'chat10-disclosure', on: { click: () => Fam.store.set('ui.SC-85.tools.' + agentId, true) } }, h('span', null, 'Show all')) : null);
    const actions = h('div', { class: 'chat10-actions' },
      button('Open transcript', 'tonal', () => api.open({ agent: agentId, transcript: true })),
      agent.status === 'running' && !agent.external ? button('Stop agent', 'danger', async () => {
        if (await confirmStop('Stop this agent?', 'It stops now and is marked Stopped. The work it already did stays.', 'Stop agent')) {
          agentsApi().stop(sessionId, agentId);
          Fam.a11y.announce('Agent stopped', 'polite');
        }
      }) : null);
    return [h('h3', { class: 'chat10-agent-title' }, Fam.text.safe(agent.title)), status, h('p', { class: 'chat10-meta' }, meta), prompt, toolsNode, actions];
  }

  // The agent's own conversation, read only: its prompt, its tool calls and its result, drawn by the chat-01 renderers.
  function transcriptContent(ctx, sessionId, agentId, scroller, cleanups) {
    const agent = resolveAgent(sessionId, agentId);
    if (!agent) return [h('p', { class: 'chat10-empty' }, 'This agent is no longer listed.')];
    const view = Fam.lib.chat.createTranscript({ sessionId, scroller, handlers: {}, state: Fam.lib.chat.storeExpandState(Fam.store, 'ui.SC-85.expanded.' + agentId) });
    const entries = [{ id: 'p', type: 'user', text: agent.prompt, ts: agent.startedAt, send: 'sent' }]
      .concat(agent.tools.map((t, i) => Object.assign({}, t, { id: 'x' + i, type: 'tool' })))
      .concat(agent.summary || agent.status !== 'running' ? [{ id: 'r', type: 'assistant', text: agent.summary || STATUS_WORD[agent.status] + '.', ts: agent.endedAt || agent.startedAt }] : []);
    view.sync(entries);
    cleanups.push(() => view.destroy());
    return [h('h3', { class: 'chat10-agent-title' }, 'Transcript \u00b7 ' + Fam.text.safe(agent.title)), h('p', { class: 'chat10-meta' }, 'Read only'), view.el];
  }

  function taskContent(sessionId, taskId) {
    const task = agentsApi().tasks(sessionId).find((t) => t.id === taskId);
    if (!task) return [h('p', { class: 'chat10-empty' }, 'This task is no longer listed.')];
    const status = h('p', { class: 'chat10-status' }, dot(sessionId, task.status === 'running' ? 'running' : task.status === 'stopped' ? 'stopped' : 'finished'),
      h('span', null, TASK_WORD[task.status] + ' \u00b7 shell \u00b7 '), elapsedNode(task));
    return [h('h3', { class: 'chat10-agent-title chat10-mono' }, Fam.text.safe(task.command)), status,
      h('h4', { class: 'chat10-subtitle' }, 'Output'), h('pre', { class: 'chat10-pre chat10-output' }, Fam.text.safe(task.output.slice(-OUTPUT_TAIL_LINES).join('\n'))),
      h('div', { class: 'chat10-actions' }, task.status === 'running' ? button('Stop', 'danger', async () => {
        if (await confirmStop('Stop this task?', 'The shell command is ended and marked Stopped.', 'Stop')) agentsApi().stopTask(sessionId, taskId);
      }) : null)];
  }

  // ---- Mount ----------------------------------------------------------------------------------------------------------

  function mount(ctx, container, opts) {
    const sessionId = opts.sessionId;
    const back = Fam.ui.iconButton({ icon: 'arrow-left', label: 'Back to agents', onClick: () => api.open(null) });
    const title = h('span', { class: 'chat10-head__title' });
    const count = h('span', { class: 'chat10-head__count' });
    const head = h('div', { class: 'chat10-head' }, back, Fam.icon('hubot', { size: 16 }), title, count);
    const scroll = h('div', { class: ['chat10-scroll', opts.embedded ? 'is-embedded' : ''], tabindex: '-1', dataset: opts.embedded ? {} : { autofocus: '' } });
    const root = h('div', { class: 'chat10' }, head, scroll);
    container.append(root);
    const offs = [];
    const cleanups = [];
    let ticker = null;
    let tail = null;

    const api = { open(view) { Fam.store.set(viewPath(sessionId), view); } };
    if (opts.agentId) api.open({ agent: opts.agentId });

    function tick() {
      root.querySelectorAll('[data-live]').forEach((n) => { n.textContent = durationText(Fam.clock.now() - Number(n.dataset.live)); });
    }

    function paint() {
      const view = Fam.store.get(viewPath(sessionId));
      const focused = root.contains(document.activeElement) ? (document.activeElement.dataset.agent || document.activeElement.dataset.task) : null;
      const keepTop = scroll.scrollTop;
      cleanups.splice(0).forEach((fn) => fn());
      Fam.clear(scroll);
      back.hidden = !view;
      let body;
      if (view && view.agent && view.transcript) { title.textContent = 'Transcript'; count.textContent = ''; body = transcriptContent(ctx, sessionId, view.agent, scroll, cleanups); }
      else if (view && view.agent) { title.textContent = 'Agent'; count.textContent = ''; body = agentContent(sessionId, view.agent, api); }
      else if (view && view.task) { title.textContent = 'Background task'; count.textContent = ''; body = taskContent(sessionId, view.task); }
      else { title.textContent = 'Agents'; count.textContent = headerLine(sessionId); body = listContent(sessionId, api.open); }
      scroll.append(...body);
      scroll.scrollTop = keepTop;
      const live = scroll.querySelector('[data-live]');
      if (live && !ticker) ticker = ctx.every(TICK_MS, tick);
      if (!live && ticker) { ticker.cancel(); ticker = null; }
      const runningTask = view && view.task && (agentsApi().tasks(sessionId).find((t) => t.id === view.task) || {}).status === 'running';
      if (runningTask && !tail) tail = ctx.every(TAIL_MS, () => agentsApi().appendTaskOutput(sessionId, view.task, '[' + Fam.format.time(Fam.clock.now()) + '] still running'));
      if (!runningTask && tail) { tail.cancel(); tail = null; }
      const again = focused && root.querySelector('[data-agent="' + CSS.escape(focused) + '"], [data-task="' + CSS.escape(focused) + '"]');
      if (again) again.focus({ preventScroll: true });
      if (opts.section === 'workflows') { const anchor = scroll.querySelector('[data-section="workflows"]'); if (anchor) anchor.scrollIntoView({ block: 'start' }); }
    }

    ['transcripts.' + sessionId, 'agents.' + sessionId, 'workflows.' + sessionId, 'ui.SC-85', 'sessions', 'computers'].forEach((path) => offs.push(ctx.subscribe(path, paint)));
    paint();
    return {
      destroy() {
        offs.forEach((off) => off());
        cleanups.splice(0).forEach((fn) => fn());
        if (ticker) ticker.cancel();
        if (tail) tail.cancel();
        root.remove();
      },
    };
  }

  Fam.lib.chat.activity = { mount, counts: (sessionId) => agentsApi().counts(sessionId) };
}(window.Fam = window.Fam || {}));
