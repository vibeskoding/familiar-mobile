'use strict';
// The files of one subagent, beside the transcript of its session: `<session>/subagents/agent-<id>.jsonl` with the rows the
// agent wrote and `agent-<id>.meta.json` with who started it. The shapes are the ones the readers of this project take
// (adapter/cli/agents): rows marked `isSidechain`, and an end that shows in the last `stop_reason`.
const fs = require('fs');
const path = require('path');

const DIR_MODE = 0o700;
const FILE_MODE = 0o600;

/** The folder of the agent files of the conversation in `transcriptFile`. */
const subagentsDir = (transcriptFile) => path.join(transcriptFile.replace(/\.jsonl$/, ''), 'subagents');

/**
 * Writes the files of one agent. `tools` is `[{name, input, result}]`. A finished agent ends with its `answer`; one that
 * still runs ends with the call of its last tool, which has no result yet. O(tools).
 */
function writeSubagent({ transcriptFile, source, model, sessionId, cwd, agentId, callId, agentType, description, prompt, tools, running, answer }) {
  const dir = subagentsDir(transcriptFile);
  fs.mkdirSync(dir, { recursive: true, mode: DIR_MODE });
  const rows = [];
  const row = (type, message) => rows.push({
    isSidechain: true, agentId, type, message, uuid: source.uuid(), timestamp: new Date(source.now()).toISOString(), cwd, sessionId,
  });
  const assistant = (block, stopReason) => row('assistant', {
    model, id: source.token('msg_'), role: 'assistant', content: [block], stop_reason: stopReason, usage: { input_tokens: 2, output_tokens: 3 },
  });
  row('user', { role: 'user', content: prompt });
  tools.forEach((tool, index) => {
    const id = source.token('toolu_');
    assistant({ type: 'tool_use', id, name: tool.name, input: tool.input }, 'tool_use');
    if (running && index === tools.length - 1) return;
    row('user', { role: 'user', content: [{ tool_use_id: id, type: 'tool_result', content: tool.result, is_error: false }] });
  });
  if (!running) assistant({ type: 'text', text: answer }, 'end_turn');
  const file = path.join(dir, `agent-${agentId}.jsonl`);
  fs.writeFileSync(file, rows.map((r) => `${JSON.stringify(r)}\n`).join(''), { mode: FILE_MODE });
  fs.writeFileSync(path.join(dir, `agent-${agentId}.meta.json`), JSON.stringify({ agentType, description, toolUseId: callId }), { mode: FILE_MODE });
  return file;
}

module.exports = { writeSubagent, subagentsDir };
