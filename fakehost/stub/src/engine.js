'use strict';
// Plays one turn of a scenario: writes the transcript, fires hooks, opens dialogs and reports the session state. It owns no
// process, socket or timer of its own; the worker (worker.js) gives it everything through `deps`, so tests can drive it directly.
const { buildPayload } = require('./payloads');
const { writeSubagent } = require('./subagents');
const { MODEL } = require('./transcript');

/** The tools after which a terminal shows what changed. */
const EDIT_TOOLS = new Set(['Edit', 'MultiEdit', 'NotebookEdit', 'Write']);
const DENIED_TEXT = "The user doesn't want to proceed with this tool use. The tool use was rejected.";
const PLAN_APPROVED_TEXT = 'User has approved your plan. You can now start coding.';
const NOTIFICATION_DELAY_MS = 6000;
const COMPACT_DURATION_MS = 1000;
// From 95 % of a context of 200,000 tokens on, the program compacts before the next turn; this is what is then left.
const COMPACT_AT_TOKENS = 190000;
const COMPACTED_TOKENS = 30000;
const WAITING_FOR = Object.freeze({ permission: 'permission prompt', question: 'input needed', plan: 'permission prompt' });
const PERMISSION_SOURCE = Object.freeze({ terminal: 'user_temporary', hook: 'hook', auto: 'config' });

/**
 * deps = { session, transcript(), source, fire, dialogs, setState, emit, sleep, recordReceived, timeScale, abortSignal }
 *   transcript()           the current transcript writer (it changes after `/cd`)
 *   fire(event, payload, {toolName}) -> {decision}
 *   setState(state, waitingFor?)
 *   emit(text)             a line for attached terminals and `claude logs`
 *   sleep(ms)              scaled, rejects when the session stops
 *   mode()                 the permission mode the person chose on the terminal, if any
 *   abortSignal            aborted when the session stops; its `reason` is thrown, so no step, hook or `Stop` starts after that
 */
function createEngine(deps) {
  const { session, source, dialogs } = deps;
  let lastPromptId;
  let heldTokens = 0;
  const transcriptFile = () => deps.transcript().file;
  /** Throws the abort reason once the session is stopping. */
  const checkAborted = () => deps.abortSignal.throwIfAborted();

  async function fireEvent(turn, event, fields, toolName) {
    return deps.fire(event, buildPayload(event, session, transcriptFile(), turn, fields), { toolName });
  }

  function say(turn, text, tokens) {
    deps.transcript().assistant([{ type: 'text', text }], 'end_turn', tokens);
    heldTokens = tokens ?? heldTokens;
    turn.lastText = text;
    deps.emit(text);
  }

  /** An allow decision is usable when it carries what the tool needs: a question needs answers, a plan needs an input. */
  const ALLOW_COMPLETE = {
    permission: () => true,
    question: (d) => Boolean(d.updatedInput && d.updatedInput.answers),
    plan: (d) => d.updatedInput !== undefined,
  };
  const usable = (kind, d) => Boolean(d) && (d.behavior === 'deny' || ALLOW_COMPLETE[kind](d));

  /** Hooks first (PreToolUse, then PermissionRequest), then the terminal dialog. Resolves `{behavior, source, ...}`. */
  async function decide(turn, { kind, tool, input, toolUseId, needsPermission }) {
    checkAborted();
    const pre = await fireEvent(turn, 'PreToolUse', { toolName: tool, toolInput: input, toolUseId }, tool);
    checkAborted(); // a stop kills the running hook and `fire` returns with no decision: that is not a reason to go on to a dialog
    if (usable(kind, pre.decision)) return { ...pre.decision, source: 'hook' };
    if (!needsPermission) return { behavior: 'allow', source: 'auto' };
    const request = await fireEvent(turn, 'PermissionRequest', { toolName: tool, toolInput: input }, tool);
    checkAborted();
    if (usable(kind, request.decision)) return { ...request.decision, source: 'hook' };
    const reply = await askTerminal(turn, { kind, tool, input });
    checkAborted(); // a dialog cancelled by the stop resolves as a deny: that is not an answer, and nothing may be written for it
    return reply;
  }

  async function askTerminal(turn, spec) {
    const notify = setTimeout(() => {
      fireEvent(turn, 'Notification', {}).catch(() => {});
    }, NOTIFICATION_DELAY_MS * deps.timeScale);
    try {
      deps.setState('blocked', WAITING_FOR[spec.kind]);
      return await dialogs.open(spec);
    } finally {
      clearTimeout(notify);
      deps.setState('working');
    }
  }

  const permissionDecision = (d) => ({
    decision: d.behavior === 'allow' ? 'accept' : 'reject',
    source: PERMISSION_SOURCE[d.source] || 'config',
    grantScope: 'once',
    reasonCode: 'unknown',
  });

  async function runTool(turn, { kind, tool, input, needsPermission, success }) {
    const t0 = source.now();
    const { id, rowUuid } = deps.transcript().toolUse(tool, input);
    const isAsked = needsPermission && !(kind === 'permission' && turn.permissionMode === 'bypassPermissions');
    const decision = await decide(turn, { kind, tool, input, toolUseId: id, needsPermission: isAsked });
    const pd = permissionDecision(decision);
    if (decision.behavior === 'deny') {
      const text = decision.message ? `${DENIED_TEXT} ${decision.message}` : DENIED_TEXT;
      deps.transcript().toolResult(id, text, { isError: true, toolUseResult: text, permissionDecision: pd, sourceUuid: rowUuid });
      return;
    }
    const effective = decision.updatedInput || input;
    const done = success(effective, decision);
    if (EDIT_TOOLS.has(tool)) deps.changed?.(effective);
    deps.transcript().toolResult(id, done.content, { toolUseResult: done.toolUseResult, permissionDecision: pd, sourceUuid: rowUuid });
    await fireEvent(turn, 'PostToolUse', {
      toolName: tool, toolInput: effective, toolResponse: done.toolUseResult, toolUseId: id, durationMs: source.now() - t0,
    }, tool);
  }

  const answersText = (answers) => `Your questions have been answered: ${Object.entries(answers).map(([q, a]) => `"${q}"="${a}"`).join(', ')}. You can now continue with these answers in mind.`;

  const OPS = {
    say: async (turn, step) => say(turn, step.text.replaceAll('{{prompt}}', turn.prompt), step.tokens),
    async agent(turn, step) {
      const transcript = deps.transcript();
      const agentId = source.token('a').replace(/[^A-Za-z0-9]/g, '0');
      const input = { description: step.description, prompt: step.prompt, subagent_type: step.agentType };
      const { id, rowUuid } = transcript.toolUse('Agent', input);
      transcript.toolResult(id, `Async agent launched successfully. agentId: ${agentId}`, {
        toolUseResult: { isAsync: true, status: 'async_launched', agentId, description: step.description, prompt: step.prompt }, sourceUuid: rowUuid,
      });
      writeSubagent({
        ...step, transcriptFile: transcript.file, source, model: MODEL, sessionId: session.sessionId, cwd: session.cwd, agentId, callId: id,
      });
    },
    async background(turn, step) {
      const transcript = deps.transcript();
      const { id, rowUuid } = transcript.toolUse('Bash', { command: step.command, description: step.description, run_in_background: true });
      const backgroundTaskId = source.token('b').replace(/[^A-Za-z0-9]/g, '0').slice(0, 9);
      transcript.toolResult(id, `Command running in background with ID: ${backgroundTaskId}`, {
        toolUseResult: { stdout: '', stderr: '', interrupted: false, backgroundTaskId }, sourceUuid: rowUuid,
      });
    },
    sleep: (turn, step) => deps.sleep(step.ms),
    async numbered(turn, step) {
      for (let n = 1; n <= step.count; n += 1) {
        say(turn, step.text.replaceAll('{{n}}', String(n)).replaceAll('{{prompt}}', turn.prompt));
        if (n < step.count) await deps.sleep(step.everyMs);
      }
    },
    tool: (turn, step) => runTool(turn, {
      kind: 'permission',
      tool: step.name,
      input: step.input,
      needsPermission: step.permission === 'ask',
      success: () => ({ content: step.result, toolUseResult: { stdout: step.result, stderr: '', interrupted: false, isImage: false, noOutputExpected: step.result === '' } }),
    }),
    ask: (turn, step) => runTool(turn, {
      kind: 'question',
      tool: 'AskUserQuestion',
      input: { questions: step.questions },
      needsPermission: true,
      success: (input, decision) => {
        const answers = (decision.updatedInput && decision.updatedInput.answers) || decision.answers || {};
        return { content: answersText(answers), toolUseResult: { questions: input.questions, answers, annotations: {} } };
      },
    }),
    plan: (turn, step) => runTool(turn, {
      kind: 'plan',
      tool: 'ExitPlanMode',
      input: { plan: step.plan },
      needsPermission: true,
      success: (input) => ({ content: PLAN_APPROVED_TEXT, toolUseResult: { plan: input.plan, isAgent: false } }),
    }),
    async compact(turn, step) {
      deps.transcript().compact({
        trigger: step.trigger, preTokens: step.preTokens, postTokens: step.postTokens, durationMs: step.durationMs ?? COMPACT_DURATION_MS, summary: step.summary,
      });
      deps.emit('Conversation compacted');
    },
  };

  /** Compacts a context that is nearly full, before the turn that would not fit. */
  function makeRoom() {
    if (heldTokens < COMPACT_AT_TOKENS) return;
    deps.transcript().compact({
      trigger: 'auto', preTokens: heldTokens, postTokens: COMPACTED_TOKENS, durationMs: COMPACT_DURATION_MS, summary: 'The project was read and discussed.',
    });
    heldTokens = COMPACTED_TOKENS;
    deps.emit('Conversation compacted');
  }

  /** Plays `scenario` for `prompt`. Rejects if the session stops meanwhile. */
  async function runTurn(scenario, prompt) {
    const turn = { prompt, promptId: source.uuid(), permissionMode: deps.mode?.() ?? scenario.permissionMode, lastText: '' };
    lastPromptId = turn.promptId;
    const startedAt = source.now();
    deps.setState('working');
    makeRoom();
    deps.transcript().user(prompt, turn.promptId);
    deps.transcript().lastPrompt(prompt);
    deps.recordReceived(prompt);
    deps.emit(`> ${prompt}`);
    for (const step of scenario.steps) {
      checkAborted();
      await OPS[step.op](turn, step);
    }
    checkAborted();
    await fireEvent(turn, 'Stop', { lastAssistantMessage: turn.lastText });
    deps.transcript().system('turn_duration', { durationMs: source.now() - startedAt, isMeta: false });
    deps.setState('done');
  }

  return { runTurn, lastPromptId: () => lastPromptId };
}

module.exports = { createEngine, DENIED_TEXT, WAITING_FOR };
