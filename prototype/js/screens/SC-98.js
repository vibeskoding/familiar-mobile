/*
 * SC-98 Workflow run (owner b24-workflows, addendum Z). A centred popup modal like the pickers (520 px, phone width - 32 px, 8 px
 * corners, one scroller): header (name, one-line description, status line), the phases as a vertical stepper with the current phase
 * expanded into one-line agent rows (status icon, label, action or result, tokens, › opens that agent in SC-85), a collapsible
 * Result block, and the actions Stop workflow (one confirmation), Open transcript and Copy result.
 * Params: sessionId, runId, from? ('SC-85' shows a back button that returns to the Agents panel).
 * While open it keeps the running run ticking (Fam.lib.chat.workflows.watch). A tick patches texts in place; the DOM is rebuilt only
 * when a status changes (focus and scroll position are kept). Complexity per refresh: O(a) for the a agents of the run.
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  const DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const TITLE_ICON = 'merge';
  const ICON_SIZE = 16;
  const GLYPH_SIZE = 14;
  const SEP = ' \u00b7 ';
  const RUN_STATUS = Object.freeze({
    running: { icon: 'loading~spin', label: 'Running' }, done: { icon: 'pass-filled', label: 'Done' },
    failed: { icon: 'error', label: 'Failed' }, stopped: { icon: 'stop-circle', label: 'Stopped' },
  });
  const PHASE_STATE = Object.freeze({
    running: 'loading~spin', done: 'pass-filled', failed: 'error', stopped: 'stop-circle', queued: 'circle',
  });
  const AGENT_STATE = Object.freeze({
    running: { icon: 'loading~spin', label: 'Running' }, finished: { icon: 'check', label: 'Done' }, failed: { icon: 'error', label: 'Failed' },
    stopped: { icon: 'stop-circle', label: 'Stopped' }, queued: { icon: 'clockface', label: 'Queued' },
  });
  const wf = () => Fam.lib.chat.workflows;

  const glyph = (cls, status, icon, label) => h('span', { class: cls, dataset: { status } }, Fam.icon(icon, { size: GLYPH_SIZE, label }));

  // What an agent row says after its label: the current action, "Done", the error, "Queued" or "Stopped".
  function agentText(a) {
    if (a.status === 'running') return a.action || 'Working';
    if (a.status === 'failed') return a.error || 'Failed';
    return AGENT_STATE[a.status].label;
  }

  const tokensText = (a) => (a.tokens > 0 ? wf().formatTokens(a.tokens) : '');

  function phaseMeta(run, phase) {
    const info = wf().phaseInfo(run, phase);
    if (info.state === 'queued') return 'Waiting to start';
    const parts = [wf().agentsDoneText(info.done, info.total)];
    if (info.failed) parts.push(info.failed + ' failed');
    if (info.stopped) parts.push(info.stopped + ' stopped');
    if (info.elapsedMs) parts.push(wf().formatDuration(info.elapsedMs));
    return parts.join(SEP);
  }

  function statusText(run) {
    const s = wf().summary(run);
    return [RUN_STATUS[run.status].label, wf().formatDuration(s.elapsedMs), wf().tokensText(s.tokens)].join(SEP);
  }

  // The structural signature: a change rebuilds the DOM; anything else (elapsed, tokens, actions) is patched in place.
  const signature = (run) => run.status + '|' + run.phases.map((ph) => ph.agents.map((a) => a.status).join(',')).join(';');

  function render(ctx, el) {
    const { sessionId, from } = ctx.params;
    const lib = wf();
    // Without a runId the session's running run (else its newest) is shown.
    const runId = ctx.params.runId || (lib.list(sessionId).sort((a, b) => Number(b.status === 'running') - Number(a.status === 'running'))[0] || {}).id;
    el.removeAttribute('aria-labelledby');
    el.setAttribute('aria-label', 'Workflow run');
    const refs = new Map();
    const expanded = new Set();
    let resultOpen = true;
    let lastSig = null;
    let lastCurrent = null;
    let lastStatus = null;

    const root = h('div', { class: 'fam-picker sc98' });
    const headHost = h('div', { class: 'sc98-head' });
    const scroller = h('div', { class: 'fam-picker__list sc98-scroll' });
    root.append(headHost, scroller);
    ctx.body.append(root);

    const sessionIdOf = (run) => run.sessionId || sessionId;

    function back() {
      ctx.close();
      Fam.ui.open('SC-85', { sessionId: sessionIdOf(lib.get(runId) || { sessionId }) });
    }

    function openAgent(run, agent) {
      ctx.close();
      Fam.ui.open('SC-85', { sessionId: sessionIdOf(run), agentId: agent.id });
    }

    function openTranscript(run) {
      const entryId = lib.entryIdOf(run);
      ctx.close();
      if (!entryId) return;
      const id = sessionIdOf(run);
      if (Fam.router.current().hash.indexOf('/session/' + id + '/chat') < 0) Fam.router.go('#/session/' + id + '/chat');
      Fam.bus.emit('chat:scrollto', { sessionId: id, entryId });
    }

    function copyResult(run) {
      Fam.lib.system.onboarding.copyText(Fam.text.prose(run.result)).then((ok) => {
        Fam.ui.toast(ok ? { text: 'Copied' } : { text: 'Could not copy. Select the text and copy it by hand.', tone: 'error' });
        if (ok) ctx.announce('Copied', 'polite');
      });
    }

    function confirmStop(run) {
      const running = lib.summary(run).agentsRunning;
      Fam.ui.confirm({
        title: 'Stop workflow ' + run.name + '?',
        text: (running ? Fam.format.count(running, 'running agent') + ' will stop, ' : 'Agents that have not started will not start, ') + 'and the run ends as Stopped. Finished work is kept.',
        confirmLabel: 'Stop workflow', tone: 'danger',
      }).then((yes) => {
        if (!yes || !lib.stop(run.id)) return;
        ctx.announce('Workflow ' + run.name + ' stopped', 'assertive');
      });
    }

    // ---- pieces ---------------------------------------------------------------------------------------------------------
    function headOf(run) {
      const status = h('div', { class: 'sc98-status', dataset: { status: run.status } },
        h('span', { class: 'sc98-status__icon' }, Fam.icon(RUN_STATUS[run.status].icon, { size: GLYPH_SIZE })),
        h('span', { class: 'sc98-status__text' }, statusText(run)));
      refs.set('status', status.querySelector('.sc98-status__text'));
      return [
        h('div', { class: 'sc98-title' },
          from === 'SC-85' ? Fam.ui.iconButton({ icon: 'chevron-left', label: 'Back to Agents', onClick: back }) : null,
          Fam.icon(TITLE_ICON, { size: ICON_SIZE }), h('span', { class: 'sc98-title__name' }, Fam.text.safe(run.name))),
        h('p', { class: 'sc98-desc' }, Fam.text.safe(run.description || '')),
        status,
      ];
    }

    function sectionHead(icon, text, toggle) {
      const inner = [Fam.icon(icon, { size: ICON_SIZE }), h('span', { class: 'sc98-sec__text' }, text)];
      if (!toggle) return h('div', { class: 'sc98-sec' }, inner);
      return h('button', { type: 'button', class: 'sc98-sec sc98-sec--toggle', aria: { expanded: String(toggle.open) }, dataset: { key: toggle.key }, on: { click: toggle.onClick } },
        inner, h('span', { class: 'sc98-chev' }, Fam.icon(toggle.open ? 'chevron-down' : 'chevron-right', { size: ICON_SIZE })));
    }

    function agentRow(run, a) {
      const action = h('span', { class: 'sc98-agent__action', title: agentText(a) }, agentText(a));
      const tokens = h('span', { class: 'sc98-agent__tokens' }, tokensText(a));
      refs.set('agent:' + a.id, { action, tokens });
      return h('li', { class: 'sc98-agent', dataset: { status: a.status } },
        h('button', { type: 'button', class: 'sc98-agent__btn', dataset: { key: 'agent:' + a.id }, on: { click: () => openAgent(run, a) } },
          glyph('sc98-glyph', a.status, AGENT_STATE[a.status].icon), h('span', { class: 'sc98-agent__label' }, Fam.text.safe(a.label)), action, tokens,
          h('span', { class: 'sc98-chev' }, Fam.icon('chevron-right', { size: ICON_SIZE }))));
    }

    function phaseItem(run, phase) {
      const info = lib.phaseInfo(run, phase);
      const open = expanded.has(phase.id);
      const meta = h('span', { class: 'sc98-step__meta' }, phaseMeta(run, phase));
      refs.set('phase:' + phase.id, { meta, phase });
      const listId = Fam.id('sc98-phase');
      const head = h('button', {
        type: 'button', class: 'sc98-step__btn', aria: { expanded: String(open), controls: listId }, dataset: { key: 'phase:' + phase.id },
        on: { click: () => { if (expanded.has(phase.id)) expanded.delete(phase.id); else expanded.add(phase.id); rebuild(true); } },
      }, glyph('sc98-glyph sc98-glyph--phase', info.state, PHASE_STATE[info.state], info.state),
      h('span', { class: 'sc98-step__title' }, Fam.text.safe(phase.title)), meta,
      h('span', { class: 'sc98-chev' }, Fam.icon(open ? 'chevron-down' : 'chevron-right', { size: ICON_SIZE })));
      const agents = open ? h('ul', { class: 'sc98-agents', id: listId, role: 'list', 'aria-label': phase.title + ' agents' }, phase.agents.map((a) => agentRow(run, a))) : null;
      return h('li', { class: 'sc98-step', dataset: { state: info.state } }, head, agents);
    }

    function resultSection(run) {
      const toggle = { open: resultOpen, key: 'result', onClick: () => { resultOpen = !resultOpen; rebuild(true); } };
      return h('section', { class: 'sc98-block', 'aria-label': 'Result' }, sectionHead('output', 'Result', toggle),
        resultOpen ? h('pre', { class: 'sc98-result', tabindex: '0', 'aria-label': 'Result text' }, Fam.text.prose(run.result)) : null);
    }

    function actionsSection(run) {
      const items = [];
      if (run.status === 'running') items.push({ id: 'stop', label: 'Stop workflow', icon: 'debug-stop', danger: true, onClick: () => confirmStop(run) });
      items.push({ id: 'transcript', label: 'Open transcript', icon: 'comment-discussion', disabled: !lib.entryIdOf(run), hint: lib.entryIdOf(run) ? undefined : 'Not in this session', onClick: () => openTranscript(run) });
      items.push({ id: 'copy', label: 'Copy result', icon: 'copy', disabled: !run.result, hint: run.result ? undefined : 'No result yet', onClick: () => copyResult(run) });
      const menu = Fam.ui.menuList(items, { label: 'Workflow actions', inlineHints: true });
      return h('section', { class: 'sc98-block', 'aria-label': 'Actions' }, sectionHead('tools', 'Actions'), menu.el);
    }

    // ---- draw -----------------------------------------------------------------------------------------------------------
    function currentPhase(run) { return run.phases[lib.summary(run).phaseIndex - 1]; }

    function rebuild(keepFocus) {
      const run = lib.get(runId);
      if (!run) return;
      const focusKey = keepFocus !== false && root.contains(document.activeElement) ? document.activeElement.dataset.key : null;
      const top = scroller.scrollTop;
      refs.clear();
      const current = currentPhase(run);
      if (current && current.id !== lastCurrent) { expanded.add(current.id); lastCurrent = current.id; }
      Fam.clear(headHost);
      headHost.append(...headOf(run));
      Fam.clear(scroller);
      scroller.append(
        h('section', { class: 'sc98-block', 'aria-label': 'Phases' }, sectionHead('list-ordered', 'Phases'), h('ol', { class: 'sc98-steps', role: 'list' }, run.phases.map((ph) => phaseItem(run, ph)))),
        ...(run.result ? [resultSection(run)] : []),
        actionsSection(run));
      const firstStep = scroller.querySelector('.sc98-step__btn');
      if (firstStep) firstStep.dataset.autofocus = '';
      lastSig = signature(run);
      scroller.scrollTop = top;
      const target = focusKey && root.querySelector('[data-key="' + CSS.escape(focusKey) + '"]');
      if (target) target.focus({ preventScroll: true });
    }

    function patch(run) {
      refs.get('status').textContent = statusText(run);
      run.phases.forEach((ph) => {
        const phaseRef = refs.get('phase:' + ph.id);
        if (phaseRef) phaseRef.meta.textContent = phaseMeta(run, ph);
        ph.agents.forEach((a) => {
          const row = refs.get('agent:' + a.id);
          if (!row) return;
          row.action.textContent = agentText(a);
          row.action.title = agentText(a);
          row.tokens.textContent = tokensText(a);
        });
      });
    }

    function refresh() {
      const run = lib.get(runId);
      if (!run) return;
      if (signature(run) !== lastSig) {
        const finished = lastStatus === 'running' && run.status !== 'running';
        rebuild();
        if (finished) ctx.announce('Workflow ' + run.name + ': ' + RUN_STATUS[run.status].label, 'polite');
      } else patch(run);
      lastStatus = run.status;
    }

    // Up and Down walk the phase, agent and result buttons; the action list keeps its own handler.
    ctx.listen(root, 'keydown', (event) => {
      if ((event.key !== 'ArrowDown' && event.key !== 'ArrowUp') || event.target.closest('.fam-menu')) return;
      const stops = Array.from(scroller.querySelectorAll('[data-key]'));
      const at = stops.indexOf(event.target);
      if (at < 0) return;
      event.preventDefault();
      stops[Math.max(0, Math.min(stops.length - 1, at + (event.key === 'ArrowDown' ? 1 : -1)))].focus();
    });

    if (!lib.get(runId)) {
      scroller.append(h('div', { class: 'fam-picker__status', role: 'status' }, Fam.icon('info', { size: ICON_SIZE }), h('span', null, 'This workflow run is no longer available')));
      return;
    }
    lib.watch(ctx);
    ctx.subscribe('workflows.' + sessionIdOf(lib.get(runId)), refresh);
    rebuild(false);
    lastStatus = lib.get(runId).status;
  }

  Fam.registerScreen('SC-98', {
    title: 'Workflow run', module: 'chat', kind: 'sheet', headless: true, picker: true, presentation: DIALOG, size: 'pmd', render,
  });
}(window.Fam = window.Fam || {}));
