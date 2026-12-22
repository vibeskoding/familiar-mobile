'use strict';
// Hook payloads (the JSON a hook command reads on stdin), with the fields observed on CLI 2.1.348 in SPK-12.
// The contract schema in conformance/schema/claude-contract.json is the shared definition; the stub's tests validate against it.
const { MODEL } = require('./transcript');

const CONTEXT_WINDOW_TOKENS = 1_000_000;
const EFFORT_LEVEL = 'medium';
const NOTIFICATION_TEXT = 'Claude needs your permission';

/** The fields every hook event carries. `turn` adds the ones that exist only inside a prompt turn. */
function common(session, transcriptFile, event, turn) {
  const base = { session_id: session.sessionId, transcript_path: transcriptFile, cwd: session.cwd, hook_event_name: event };
  if (!turn) return base;
  return {
    ...base,
    prompt_id: turn.promptId,
    permission_mode: turn.permissionMode,
    effort: { level: EFFORT_LEVEL },
    model: MODEL,
    context_window: { context_window_size: CONTEXT_WINDOW_TOKENS },
  };
}

/** Builders by event name; each takes `(session, transcriptFile, turn, fields)`. */
const BUILDERS = {
  SessionStart: (s, f, t, { source }) => ({ ...common(s, f, 'SessionStart'), source, model: MODEL }),
  // The real SessionEnd and Notification payloads carry the prompt id and nothing else of the turn context (SPK-12 fixtures).
  SessionEnd: (s, f, t, { reason, promptId }) => ({ ...common(s, f, 'SessionEnd'), ...(promptId ? { prompt_id: promptId } : {}), reason }),
  PreToolUse: (s, f, t, { toolName, toolInput, toolUseId }) => ({ ...common(s, f, 'PreToolUse', t), tool_name: toolName, tool_input: toolInput, tool_use_id: toolUseId }),
  PermissionRequest: (s, f, t, { toolName, toolInput }) => ({
    ...common(s, f, 'PermissionRequest', t),
    tool_name: toolName,
    tool_input: toolInput,
    permission_suggestions: [{ type: 'setMode', mode: 'acceptEdits', destination: 'session' }],
  }),
  PostToolUse: (s, f, t, {
    toolName, toolInput, toolResponse, toolUseId, durationMs,
  }) => ({
    ...common(s, f, 'PostToolUse', t), tool_name: toolName, tool_input: toolInput, tool_response: toolResponse, tool_use_id: toolUseId, duration_ms: durationMs,
  }),
  Stop: (s, f, t, { lastAssistantMessage }) => ({
    ...common(s, f, 'Stop', t), stop_hook_active: false, last_assistant_message: lastAssistantMessage, background_tasks: [], session_crons: [],
  }),
  Notification: (s, f, t) => ({ ...common(s, f, 'Notification'), prompt_id: t.promptId, message: NOTIFICATION_TEXT, notification_type: 'permission_prompt' }),
};

/** The payload of `event`; an event without a builder is a programming error. */
function buildPayload(event, session, transcriptFile, turn, fields = {}) {
  const build = BUILDERS[event];
  if (!build) throw new Error(`no payload builder for hook event ${event}`);
  return build(session, transcriptFile, turn, fields);
}

module.exports = { buildPayload, EVENTS: Object.keys(BUILDERS) };
