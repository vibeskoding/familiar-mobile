/*
 * chat-17: agents registry (owner b09-chat-screen). Exposes Fam.lib.chat.agents; store-only, no UI. Feeds the Agents panel
 * (SC-85, chat-10), the composer agents chip and the session list.
 *
 * Seed (store path `agents.<sessionId>` = {agents[], tasks[]}): s01 has 12 agents of its own (2 running, 1 stopped, 1 failed,
 * 8 finished) plus the 2 subagent entries of its transcript (1 done, 1 running) = 14 agents, 3 running, and one background
 * shell task; s14 has 5 running agents. sessions[].agentsRunning is seeded to match.
 *
 *   agents.list(sessionId)   -> [agent] newest first; the registry agents plus `subagent` transcript entries (IS-01 and the seed),
 *                               normalised: {id, title, type, model, background, status 'running'|'finished'|'stopped'|'failed',
 *                               startedAt, endedAt, tokens, action, prompt, tools[], summary}. Agents with a `runId` belong to a
 *                               workflow run and are left out (SC-98 shows them).
 *   agents.tasks(sessionId)  -> [task] background shell tasks {id, command, status, startedAt, endedAt, output[]}
 *   agents.live(sessionId)   -> boolean; the evidence that a "running" agent really runs (H-10): the session works and its computer is connected
 *   agents.view(sessionId)   -> list() as the user may read it: a registry agent that claims 'running' without that evidence reads 'unknown'
 *                               ("No result"), never Running; finished agents read "Done" (the panel's word). Read-only copy: the stop and
 *                               settle paths use list().
 *   agents.counts(sessionId) -> {total, running, tasks} over view(): the main agent is not counted; running only on evidence; tasks = background
 *                               shell tasks still running (stopped and finished ones are not counted); agents.sentence(sessionId) (the chip) and agents.headline(sessionId) (the panel, no "0 running") say them
 *   agents.elapsed(entry)    -> ms (running: now - startedAt)
 *   agents.stop(sessionId, agentId) / agents.stopTask(sessionId, taskId) -> boolean; mark Stopped and resync the chip count
 *   agents.settle(sessionId, status) running agents end as 'finished' (turn done) or 'stopped' (turn interrupted)
 *   agents.syncCounts(sessionId)     writes sessions[].agentsRunning from the registry
 *   agents.appendTaskOutput(sessionId, taskId, line)  live tail of a running shell task
 * Complexity: list/counts are O(transcript + agents) per call.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const MIN = 60000;
  const SEC = 1000;
  const HOUR = 3600000;
  const MAX_OUTPUT_LINES = 200;
  const TOOL_POOL = [
    ['Read', { path: 'src/auth/session.ts' }], ['Grep', { pattern: 'retry', path: 'src' }], ['Read', { path: 'src/login.test.ts' }],
    ['Bash', { command: 'git log --oneline -5' }], ['Glob', { pattern: 'src/**/*.ts' }], ['Read', { path: 'playwright.config.ts' }],
    ['Bash', { command: 'npx vitest run src/auth' }], ['Edit', { path: 'src/auth/retry.ts' }], ['Grep', { pattern: 'waitFor', path: 'tests' }],
    ['Read', { path: 'package.json' }], ['Bash', { command: 'npm run lint' }], ['Read', { path: 'src/app.ts' }],
  ];
  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const registryPath = (id) => 'agents.' + id;

  // ---- Seed ---------------------------------------------------------------------------------------------------------

  const clockBase = () => Date.parse(Fam.config.clockBaseIso);

  function toolsFor(n, startedAt, done, seedIndex) {
    return Array.from({ length: n }, (_, i) => {
      const [tool, input] = TOOL_POOL[(seedIndex + i) % TOOL_POOL.length];
      const running = !done && i === n - 1;
      return { id: 't' + seedIndex + '-' + i, type: 'tool', tool, input, status: running ? 'running' : 'ok', ts: startedAt + i * 9 * SEC, durationMs: running ? null : 120 + ((seedIndex + i) % 5) * 340 };
    });
  }

  // title, type, status, minutes ago it started, minutes it ran, tokens, tool count, action
  const S01 = [
    ['Audit test fixtures', 'Explore', 'running', 52, null, 38400, 9, 'Reading tests/fixtures/users.json'],
    ['Profile CI run 4812', 'general-purpose', 'running', 21, null, 91200, 14, 'Running npm run lint'],
    ['Map login flow', 'Explore', 'finished', 66, 7, 22100, 8],
    ['Summarise session.ts', 'general-purpose', 'finished', 61, 4, 14800, 5],
    ['Find retry helpers', 'Explore', 'finished', 58, 3, 9100, 6],
    ['Check flaky CI history', 'general-purpose', 'failed', 55, 2, 6200, 3],
    ['Review playwright config', 'Explore', 'finished', 49, 5, 17300, 7],
    ['Draft fix plan', 'Plan', 'stopped', 44, 3, 12700, 4],
    ['Run lint on auth', 'general-purpose', 'finished', 40, 6, 20900, 9],
    ['Write regression test', 'general-purpose', 'finished', 36, 11, 58800, 16],
    ['Scan logs for timeouts', 'Explore', 'finished', 33, 4, 11300, 6],
    ['Compare with main branch', 'general-purpose', 'finished', 28, 8, 31200, 10],
  ];
  const S14 = [
    ['Lint packages/ui', 'general-purpose', 'running', 31, null, 54300, 11, 'Running npx eslint packages/ui'],
    ['Lint packages/api', 'general-purpose', 'running', 31, null, 49100, 10, 'Running npx eslint packages/api'],
    ['Lint packages/web', 'general-purpose', 'running', 30, null, 61700, 12, 'Reading packages/web/.eslintrc.json'],
    ['Check import cycles', 'Explore', 'running', 24, null, 28400, 7, 'Grepping for circular imports'],
    ['Collect warnings', 'general-purpose', 'running', 12, null, 15900, 4, 'Reading eslint output'],
  ];
  const PROMPT = (title) => title + '.\n\nWork in the project folder only. Report what you found in three short lines and list the files you read.\nDo not change files unless the task says so.';

  function agentsFrom(rows, idPrefix) {
    const base = clockBase();
    return rows.map((r, i) => {
      const [title, type, status, ago, ranMin, tokens, toolCount, action] = r;
      const startedAt = base - ago * MIN;
      return {
        id: idPrefix + (i + 1), title, type, model: i % 3 === 0 ? 'Sonnet 5.5' : 'Model A', background: i % 2 === 0, status, startedAt,
        endedAt: ranMin === null ? null : startedAt + ranMin * MIN, tokens, action: action || null, prompt: PROMPT(title),
        tools: toolsFor(toolCount, startedAt, status !== 'running', i), summary: status === 'finished' ? 'Done. ' + title.toLowerCase() + ' is covered in the notes above.' : '',
      };
    });
  }

  function seedTasks() {
    const base = clockBase();
    return [{
      id: 'task-1', command: 'npm run dev -- --port 4173', status: 'running', startedAt: base - 2 * HOUR - 3 * MIN, endedAt: null,
      output: ['> atlas-web@0.4.0 dev', '> vite --port 4173', '', '  VITE v6.0.3  ready in 412 ms', '', '  Local:   http://localhost:4173/', '  press h + enter to show help'],
    }];
  }

  Fam.data.extend('agents', () => ({
    s01: { agents: agentsFrom(S01, 'a-s01-'), tasks: seedTasks() },
    s14: { agents: agentsFrom(S14, 'a-s14-'), tasks: [] },
  }));

  // Agents running per session as seeded: the registry ones plus the one running subagent of the s01 transcript.
  Fam.data.extend('sessions', (list) => (list || []).map((s) => {
    if (s.id === 's01') return Object.assign({}, s, { agentsRunning: 3 });
    if (s.id === 's14') return Object.assign({}, s, { agentsRunning: 5 });
    return s;
  }));

  // ---- Read ---------------------------------------------------------------------------------------------------------

  // H-10 (VS Code fix/agents-state, 2026-12-22): Running needs a sign of life. Here that is a working session on a connected computer.
  function live(sessionId) {
    const session = sessionOf(sessionId);
    if (!session || Fam.model.shownStateOf(session) !== 'working') return false;
    const system = Fam.lib.system;
    return !system || !system.connectionInfo || system.connectionInfo(session.computerId).writable !== false;
  }

  const STATUS_OF_ENTRY = { done: 'finished', running: 'running', stopped: 'stopped', failed: 'failed', error: 'failed', finished: 'finished' };

  function fromEntry(e) {
    const tools = e.children || e.tools || [];
    return {
      id: e.id, title: e.title || e.text || 'Agent', type: e.agentType || e.agent || 'general-purpose', model: 'Model A', background: false,
      status: STATUS_OF_ENTRY[e.status] || 'finished', startedAt: e.ts, endedAt: e.endedAt || null,
      tokens: e.tokens || (e.toolCount || tools.length) * 1800, action: null, prompt: PROMPT(e.title || e.text || 'Task'),
      tools, summary: e.summary || '', fromTranscript: true, runId: e.runId || null,
    };
  }

  function registry(sessionId) { return Fam.store.get(registryPath(sessionId)) || { agents: [], tasks: [] }; }

  function list(sessionId) {
    const own = registry(sessionId).agents;
    const ids = new Set(own.map((a) => a.id));
    const fromTranscript = (Fam.store.get('transcripts.' + sessionId) || []).filter((e) => e.type === 'subagent' && !ids.has(e.id)).map(fromEntry);
    return own.concat(fromTranscript).filter((a) => !a.runId).sort((a, b) => b.startedAt - a.startedAt);
  }

  const tasks = (sessionId) => registry(sessionId).tasks;

  function view(sessionId) {
    const evidence = live(sessionId);
    return list(sessionId).map((a) => (a.status === 'running' && !evidence ? Object.assign({}, a, { status: 'unknown', action: null }) : a));
  }

  // A background shell command outlives its turn, so it runs as long as its computer can be asked.
  function reachable(sessionId) {
    const session = sessionOf(sessionId);
    const system = Fam.lib.system;
    return Boolean(session) && (!system || !system.connectionInfo || system.connectionInfo(session.computerId).writable !== false);
  }

  function counts(sessionId) {
    const all = view(sessionId);
    const running = reachable(sessionId) ? tasks(sessionId).filter((t) => t.status === 'running').length : 0;
    return { total: all.length, running: all.filter((a) => a.status === 'running').length, tasks: running };
  }

  const tasksText = (n) => (n.tasks ? ', ' + Fam.format.count(n.tasks, 'background task') : '');

  /** The sentence of the composer chip: "14 agents, 3 running, 1 background task". */
  function sentence(sessionId) {
    const n = counts(sessionId);
    return Fam.format.count(n.total, 'agent') + ', ' + n.running + ' running' + tasksText(n);
  }

  /** The panel header: the same without "0 running". */
  function headline(sessionId) {
    const n = counts(sessionId);
    return Fam.format.count(n.total, 'agent') + (n.running ? ', ' + n.running + ' running' : '') + tasksText(n);
  }

  const elapsed = (entry) => {
    if (entry.startedAt === null || entry.startedAt === undefined) return null;
    if (entry.endedAt) return entry.endedAt - entry.startedAt;
    return entry.status === 'running' ? Fam.clock.now() - entry.startedAt : null;
  };

  // ---- Write --------------------------------------------------------------------------------------------------------

  function syncCounts(sessionId) {
    if (!sessionOf(sessionId)) return;
    const running = counts(sessionId).running;
    if (sessionOf(sessionId).agentsRunning !== running) Fam.store.patchById('sessions', sessionId, { agentsRunning: running });
  }

  function endAgent(sessionId, agent, status) {
    const now = Fam.clock.now();
    if (agent.fromTranscript) {
      const entryStatus = status === 'finished' ? 'done' : status;
      Fam.store.patchById('transcripts.' + sessionId, agent.id, { status: entryStatus, endedAt: now, durationMs: now - agent.startedAt });
      return;
    }
    const tools = agent.tools.map((t) => (t.status === 'running' ? Object.assign({}, t, { status: status === 'stopped' ? 'failed' : 'ok', durationMs: now - t.ts }) : t));
    Fam.store.patchById(registryPath(sessionId) + '.agents', agent.id, { status, endedAt: now, action: null, tools });
  }

  function stop(sessionId, agentId) {
    const agent = list(sessionId).find((a) => a.id === agentId);
    if (!agent || agent.status !== 'running') return false;
    Fam.store.batch(() => { endAgent(sessionId, agent, 'stopped'); syncCounts(sessionId); });
    return true;
  }

  function settle(sessionId, status) {
    Fam.store.batch(() => {
      list(sessionId).filter((a) => a.status === 'running').forEach((a) => endAgent(sessionId, a, status));
      syncCounts(sessionId);
    });
  }

  function stopTask(sessionId, taskId) {
    const task = tasks(sessionId).find((t) => t.id === taskId);
    if (!task || task.status !== 'running') return false;
    Fam.store.patchById(registryPath(sessionId) + '.tasks', taskId, { status: 'stopped', endedAt: Fam.clock.now() });
    return true;
  }

  function appendTaskOutput(sessionId, taskId, line) {
    const task = tasks(sessionId).find((t) => t.id === taskId);
    if (!task || task.status !== 'running') return;
    Fam.store.patchById(registryPath(sessionId) + '.tasks', taskId, { output: task.output.concat([line]).slice(-MAX_OUTPUT_LINES) });
  }

  Fam.lib.chat.agents = { list, view, live, tasks, counts, sentence, headline, elapsed, stop, stopTask, settle, syncCounts, appendTaskOutput };
}(window.Fam = window.Fam || {}));
