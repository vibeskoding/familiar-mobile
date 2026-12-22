/*
 * chat-16 (owner b24-workflows): Fam.lib.chat.workflows, the fake workflow runs of the user's `claude` on a computer (a script with
 * named phases; each phase runs several agents; the run ends with a returned result), behind SC-98 "Workflow run". Runs live in the
 * store at `workflows.<sessionId>` (array, seeded below with Fam.data.extend, so a store reset restores them).
 *
 * A run: {id, sessionId, name, description, status 'running'|'done'|'failed'|'stopped', startedAt, endedAt|null, result|null,
 *   plan?: {outcome, result}, phases: [{id, title, agents: [agent]}]}.
 * An agent: {id, runId, label, title (= label), agentType, status 'queued'|'running'|'finished'|'failed'|'stopped', action, tokens,
 *   startedAt|null, endedAt|null, error?, tools[], toolCount, plan?: {startMs, endMs, outcome, tokensEnd, actions[]}}.
 * A running run is a timeline: `plan` offsets (ms from the run start) decide each agent's state at a given time, so every read is
 * a pure projection of (stored run, Fam.clock.now()) and a tick only has to commit it. Stopping drops the plans.
 *
 * API: list(sessionId) newest first, get(runId), agent(sessionId, agentId), summary(run), headline(run), labels(run), agentsDoneText, tokensText, phaseInfo(run, phase),
 *   stop(runId) -> boolean, watch(scope) (ticks the running runs once a second while the scope lives, ends when none runs),
 *   entryIdOf(run) (the transcript entry that shows the run), runningCount(sessionId), formatDuration(ms), formatTokens(n).
 * list() and get() return the run projected to now plus derived fields: phase {index, total}, agents {running, done}, tokens,
 * elapsedMs. Complexity: every call is O(a) for the a agents of the runs touched (a <= 12 per run, <= 3 runs per session).
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  const chat = (Fam.lib.chat = Fam.lib.chat || {});

  const STORE = 'workflows';
  const TICK_MS = 1000;
  const SEC = 1000;
  const BASE = Fam.data.base;
  const ENDED = new Set(['finished', 'failed', 'stopped']);

  // ---- formatting: the core formatters (Fam.format.tokens / duration) ----------------------------------------------------
  const formatDuration = (ms) => Fam.format.duration(ms);
  const formatTokens = (n) => Fam.format.tokens(n);

  // The one wording of these facts, shared by SC-98, the transcript group (b06) and the Agents panel (b09).
  const agentsDoneText = (done, total) => done + ' of ' + total + ' agents done';
  const tokensText = (n) => formatTokens(n) + ' tokens';
  const phaseText = (run, index) => run.phases[index - 1].title + ' (' + index + ' of ' + run.phases.length + ')';

  // ---- seed ---------------------------------------------------------------------------------------------------------------
  const tool = (n, name, input, output, durationMs) => ({ id: 'wt' + n, type: 'tool', tool: name, input, output, status: 'ok', durationMs });
  const TOOLS = Object.freeze({
    review: [tool(1, 'Read', { path: 'src/auth/session.ts' }, '88 lines', 95), tool(2, 'Grep', { pattern: 'retry', path: 'src' }, '5 matches', 280), tool(3, 'Read', { path: 'src/login.test.ts' }, '42 lines', 110)],
    verify: [tool(4, 'Read', { path: 'src/auth/session.ts' }, '88 lines', 90), tool(5, 'Bash', { command: 'npx vitest run src/auth' }, '4 passed', 6400)],
    lint: [tool(6, 'Bash', { command: 'npx eslint . --fix' }, '0 problems', 8200), tool(7, 'Read', { path: 'eslint.config.js' }, '40 lines', 70)],
    scan: [tool(8, 'Grep', { pattern: 'from "\\.\\./', path: 'src' }, '31 matches', 310)],
    rewrite: [tool(9, 'Edit', { path: 'src/index.ts', oldText: "from '../lib'", newText: "from '@/lib'" }, '+1 -1', 150), tool(10, 'Bash', { command: 'npx tsc --noEmit' }, null, 0)],
  });

  // A seed agent; fields default to a finished one, `o` overrides them.
  function seedAgent(runId, kind, label, o) {
    const tools = TOOLS[kind];
    return Object.assign({
      id: runId + '-' + label.replace(':', '-'), runId, label, title: label, agentType: kind === 'review' || kind === 'verify' ? 'reviewer' : 'general-purpose',
      status: 'finished', action: null, tokens: 0, startedAt: null, endedAt: null, error: null, tools, toolCount: tools.length,
    }, o);
  }

  function seedRuns() {
    const range = (runId, kind, label, startAt, endAt, tokens, status, error) =>
      seedAgent(runId, kind, label, { status, tokens, startedAt: startAt, endedAt: endAt, error: error || null });
    const planned = (runId, kind, label, runStart, plan) => seedAgent(runId, kind, label, { status: 'queued', plan, startedAt: runStart + plan.startMs, endedAt: null });

    const s01Id = 'wf-s01-review-changes';
    const s01Start = BASE - 220 * SEC;
    const review = [
      range(s01Id, 'review', 'review:bugs', s01Start, s01Start + 118 * SEC, 118200, 'finished'),
      range(s01Id, 'review', 'review:perf', s01Start, s01Start + 131 * SEC, 84600, 'finished'),
      range(s01Id, 'review', 'review:security', s01Start, s01Start + 95 * SEC, 66100, 'failed', 'The scanner timed out after 90 s'),
      planned(s01Id, 'review', 'review:tests', s01Start, { startMs: 0, endMs: 330 * SEC, outcome: 'finished', tokensEnd: 112000, actions: ['Reading the test files', 'Running vitest on the changed files', 'Checking coverage of the retry path'] }),
    ];
    const verify = [
      planned(s01Id, 'verify', 'verify:bugs', s01Start, { startMs: 118 * SEC, endMs: 420 * SEC, outcome: 'finished', tokensEnd: 78000, actions: ['Reproducing finding 1 of 3', 'Reproducing finding 2 of 3', 'Reproducing finding 3 of 3'] }),
      planned(s01Id, 'verify', 'verify:perf', s01Start, { startMs: 420 * SEC, endMs: 520 * SEC, outcome: 'finished', tokensEnd: 41000, actions: ['Timing the session lookup', 'Comparing before and after'] }),
    ];
    const reviewChanges = {
      id: s01Id, sessionId: 's01', name: 'review-changes', description: 'Review changed files across dimensions, verify each finding', status: 'running',
      startedAt: s01Start, endedAt: null, result: null,
      plan: { outcome: 'done', result: 'Reviewed 7 changed files.\n- bugs: 2 confirmed (src/auth/session.ts:41, src/login.test.ts:18), 1 rejected\n- perf: 1 confirmed (src/auth/session.ts:77, repeated lookup)\n- security: not covered, the scanner timed out\n- tests: 1 gap (the retry path has no test)\nVerified 3 of 4 findings.' },
      phases: [{ id: 'review', title: 'Review', agents: review }, { id: 'verify', title: 'Verify', agents: verify }],
    };

    const lintId = 'wf-s14-lint-sweep';
    const lintStart = BASE - 150 * SEC;
    const lintTokens = [38400, 29100, 12800, 9600, 31200];
    const lintSweep = {
      id: lintId, sessionId: 's14', name: 'lint-sweep', description: 'Lint every package in parallel and fix what is safe', status: 'done',
      startedAt: lintStart, endedAt: lintStart + 98 * SEC,
      result: 'Lint sweep finished: 5 of 5 targets checked.\n- src: 3 warnings fixed\n- tests: no problems\n- config: 1 warning fixed\n- docs: no problems\n- types: no problems\n12 files changed, 0 problems left.',
      phases: [{ id: 'lint', title: 'Lint', agents: ['src', 'tests', 'config', 'docs', 'types'].map((t, i) => range(lintId, 'lint', 'lint:' + t, lintStart, lintStart + (40 + i * 11) * SEC, lintTokens[i], 'finished')) }],
    };

    const migId = 'wf-s14-migrate-imports';
    const migStart = BASE - 130 * SEC;
    const migrateImports = {
      id: migId, sessionId: 's14', name: 'migrate-imports', description: 'Rewrite relative imports to the new path aliases', status: 'stopped',
      startedAt: migStart, endedAt: migStart + 60 * SEC, result: null,
      phases: [
        { id: 'scan', title: 'Scan', agents: ['src', 'tests', 'docs'].map((t, i) => range(migId, 'scan', 'scan:' + t, migStart, migStart + (14 + i * 5) * SEC, [21400, 16900, 8300][i], 'finished')) },
        { id: 'rewrite', title: 'Rewrite', agents: [
          range(migId, 'rewrite', 'rewrite:src', migStart + 24 * SEC, migStart + 60 * SEC, 33800, 'stopped'),
          range(migId, 'rewrite', 'rewrite:tests', migStart + 24 * SEC, migStart + 60 * SEC, 14100, 'stopped'),
          range(migId, 'rewrite', 'rewrite:docs', null, migStart + 60 * SEC, 0, 'stopped'),
        ] },
      ],
    };
    return { s01: [reviewChanges], s14: [lintSweep, migrateImports] };
  }

  Fam.data.extend(STORE, seedRuns());

  // ---- projection (pure) --------------------------------------------------------------------------------------------------
  function projectAgent(a, run, now) {
    const p = a.plan;
    if (!p) return a;
    const t = now - run.startedAt;
    const startedAt = run.startedAt + p.startMs;
    if (t < p.startMs) return Object.assign({}, a, { status: 'queued', tokens: 0, action: null, startedAt, endedAt: null });
    if (t >= p.endMs) return Object.assign({}, a, { status: p.outcome, tokens: p.tokensEnd, action: null, startedAt, endedAt: run.startedAt + p.endMs, error: p.error || null });
    const fraction = (t - p.startMs) / (p.endMs - p.startMs);
    const action = p.actions[Math.min(p.actions.length - 1, Math.floor(fraction * p.actions.length))];
    return Object.assign({}, a, { status: 'running', tokens: Math.round(p.tokensEnd * fraction), action, startedAt, endedAt: null });
  }

  const agentsOf = (run) => run.phases.reduce((all, ph) => all.concat(ph.agents), []);

  // The run at time `now`: agents follow their plans; once every agent has ended the run ends with its planned outcome and result.
  function project(run, now) {
    if (run.status !== 'running') return run;
    const phases = run.phases.map((ph) => Object.assign({}, ph, { agents: ph.agents.map((a) => projectAgent(a, run, now)) }));
    const next = Object.assign({}, run, { phases });
    const agents = agentsOf(next);
    if (agents.length && agents.every((a) => ENDED.has(a.status))) {
      const plan = run.plan || { outcome: 'done', result: null };
      next.status = plan.outcome;
      next.endedAt = Math.max.apply(null, agents.map((a) => a.endedAt || run.startedAt));
      next.result = plan.result;
    }
    return next;
  }

  // ---- derived views (pure) -----------------------------------------------------------------------------------------------
  // A phase is 'queued' (nothing started), 'running', 'failed' (ended with a failed agent), 'stopped' or 'done'.
  function phaseInfo(run, phase) {
    const count = (status) => phase.agents.filter((a) => a.status === status).length;
    const running = count('running');
    const failed = count('failed');
    const stopped = count('stopped');
    const queued = count('queued');
    const ended = phase.agents.length - running - queued;
    const live = run.status === 'running';
    let state = 'done';
    if (running || (live && ended && queued)) state = 'running';
    else if (queued && !ended) state = stopped ? 'stopped' : 'queued';
    else if (stopped) state = 'stopped';
    else if (failed) state = 'failed';
    const starts = phase.agents.map((a) => a.startedAt).filter((v) => v !== null);
    const ends = phase.agents.map((a) => a.endedAt).filter((v) => v !== null);
    const open = running > 0 || (live && queued > 0 && ended > 0);
    const first = Math.min.apply(null, starts);
    const last = open ? Fam.clock.now() : Math.max.apply(null, ends.concat(starts));
    return { state, total: phase.agents.length, running, queued, failed, stopped, done: ended - stopped, elapsedMs: starts.length ? Math.max(0, last - first) : 0 };
  }

  function summary(run) {
    const agents = agentsOf(run);
    const started = run.phases.reduce((last, ph, i) => (ph.agents.some((a) => a.status !== 'queued') ? i + 1 : last), 1);
    return {
      phaseIndex: run.status === 'done' ? run.phases.length : started,
      phaseCount: run.phases.length,
      agentsRunning: agents.filter((a) => a.status === 'running').length,
      agentsDone: agents.filter((a) => a.status === 'finished' || a.status === 'failed').length,
      agentsTotal: agents.length,
      agentsStarted: agents.filter((a) => a.status !== 'queued').length,
      elapsedMs: Math.max(0, (run.endedAt === null ? Fam.clock.now() : run.endedAt) - run.startedAt),
      tokens: agents.reduce((sum, a) => sum + a.tokens, 0),
      status: run.status,
    };
  }

  // Title and muted meta of the transcript group header (the meta is what follows the first " · ").
  function headline(run) {
    const s = summary(run);
    const where = phaseText(run, s.phaseIndex);
    const elapsed = formatDuration(s.elapsedMs);
    const plural = (n, noun) => Fam.format.count(n, noun);
    switch (run.status) {
      case 'running': return { state: 'running', title: 'Running workflow ' + run.name, meta: where + ' \u00b7 ' + plural(s.agentsStarted, 'agent') };
      case 'done': return { state: 'done', title: 'Ran workflow ' + run.name, meta: plural(s.phaseCount, 'phase') + ' \u00b7 ' + plural(s.agentsTotal, 'agent') + ' \u00b7 ' + elapsed };
      case 'stopped': return { state: 'stopped', title: 'Stopped workflow ' + run.name, meta: where + ' \u00b7 ' + elapsed };
      default: return { state: 'failed', title: 'Workflow ' + run.name + ' failed', meta: where + ' \u00b7 ' + elapsed };
    }
  }

  // Ready-made strings for a run row: {phase: "Verify (2 of 2)", agents: "3 of 6 agents done", tokens: "371k tokens", elapsed: "3m 41s", status}.
  function labels(run) {
    const s = summary(run);
    return { phase: phaseText(run, s.phaseIndex), agents: agentsDoneText(s.agentsDone, s.agentsTotal), tokens: tokensText(s.tokens), elapsed: formatDuration(s.elapsedMs), status: run.status };
  }

  function decorate(run) {
    const s = summary(run);
    return Object.assign({}, run, { phase: { index: s.phaseIndex, total: s.phaseCount }, agents: { running: s.agentsRunning, done: s.agentsDone }, tokens: s.tokens, elapsedMs: s.elapsedMs });
  }

  // ---- reads --------------------------------------------------------------------------------------------------------------
  const allSessions = () => Object.entries(Fam.store.get(STORE) || {});

  function list(sessionId) {
    const now = Fam.clock.now();
    return (Fam.store.get(STORE + '.' + sessionId) || []).map((r) => decorate(project(r, now))).sort((a, b) => b.startedAt - a.startedAt);
  }

  function get(runId) {
    const now = Fam.clock.now();
    for (const [, runs] of allSessions()) {
      const run = runs.find((r) => r.id === runId);
      if (run) return decorate(project(run, now));
    }
    return null;
  }

  function agent(sessionId, agentId) {
    for (const run of list(sessionId)) {
      const found = agentsOf(run).find((a) => a.id === agentId);
      if (found) return found;
    }
    return null;
  }

  const runningCount = (sessionId) => list(sessionId).filter((r) => r.status === 'running').length;

  function entryIdOf(run) {
    const entry = (Fam.store.get('transcripts.' + run.sessionId) || []).find((e) => e.type === 'workflow' && e.runId === run.id);
    return entry ? entry.id : null;
  }

  // ---- writes -------------------------------------------------------------------------------------------------------------
  function writeRun(run) {
    const path = STORE + '.' + run.sessionId;
    const stored = Fam.store.get(path) || [];
    Fam.store.set(path, stored.map((r) => (r.id === run.id ? run : r)));
  }

  // Marks the running (and queued) agents Stopped and ends the run. Returns false when the run is not running.
  function stop(runId) {
    const live = get(runId);
    if (!live || live.status !== 'running') return false;
    const now = Fam.clock.now();
    const phases = live.phases.map((ph) => Object.assign({}, ph, {
      agents: ph.agents.map((a) => {
        if (a.status !== 'running' && a.status !== 'queued') return a;
        const copy = Object.assign({}, a, { status: 'stopped', action: null, endedAt: now });
        delete copy.plan;
        return copy;
      }),
    }));
    const stored = Fam.store.get(STORE + '.' + live.sessionId).find((r) => r.id === runId);
    const next = Object.assign({}, stored, { status: 'stopped', endedAt: now, result: null, phases });
    delete next.plan;
    writeRun(next);
    settle();
    return true;
  }

  // ---- ticker: commits the projection of every running run once a second while someone watches --------------------------
  let watchers = 0;
  let timer = null;

  const anyRunning = () => allSessions().some(([, runs]) => runs.some((r) => r.status === 'running'));

  function stopTicker() { if (timer) { timer.cancel(); timer = null; } }
  function settle() { if (!watchers || !anyRunning()) stopTicker(); }

  function tick() {
    const now = Fam.clock.now();
    allSessions().forEach(([sessionId, runs]) => {
      const next = runs.map((r) => (r.status === 'running' ? project(r, now) : r));
      if (next.some((r, i) => r !== runs[i] && JSON.stringify(r) !== JSON.stringify(runs[i]))) Fam.store.set(STORE + '.' + sessionId, next);
    });
    settle();
  }

  // Keeps running runs advancing while `scope` (a screen ctx or scope with onDispose) lives. Safe to call more than once.
  function watch(scope) {
    watchers += 1;
    tick();
    if (watchers && !timer && anyRunning()) timer = Fam.clock.every(TICK_MS, tick);
    scope.onDispose(() => { watchers = Math.max(0, watchers - 1); settle(); });
  }

  Fam.bus.on('clock:reset', () => { timer = null; });

  chat.workflows = Object.freeze({ list, get, agent, summary, headline, labels, agentsDoneText, tokensText, phaseInfo, stop, watch, entryIdOf, runningCount, formatDuration, formatTokens, TICK_MS });
}(window.Fam = window.Fam || {}));
