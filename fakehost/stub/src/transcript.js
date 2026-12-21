'use strict';
// Writes a session transcript (JSONL) in the shape the real CLI 2.1.348 wrote in SPK-12:
//  - `user`, `assistant` and `system` rows chained by `parentUuid`, each with uuid, timestamp, cwd, sessionId and version;
//  - one assistant message may span several rows that share `message.id` (a thinking row, then a tool_use row);
//  - a tool result is a `user` row with `toolUseResult` and, once a permission was decided, `permissionDecision`;
//  - non-chat rows (`custom-title`, `last-prompt`) sit between them.
// Shapes marked [UNVERIFIED] are not observed yet (SPK-43 covers compaction); the SPK-12 contract schema does not constrain them.
const fs = require('fs');
const path = require('path');
const { encodeProjectDir } = require('../../../conformance/reference/model');

const DIR_MODE = 0o700;
const FILE_MODE = 0o600;
const TAIL_BYTES = 64 * 1024;
const MODEL = 'claude-haiku-5-5';

/** `<configDir>/projects/<encoded cwd>/<sessionId>.jsonl`. */
const transcriptPath = (configDir, cwd, sessionId) => path.join(configDir, 'projects', encodeProjectDir(cwd), `${sessionId}.jsonl`);

/** The `uuid` of the last chat row of an existing transcript (read from its last 64 KiB), or null. O(TAIL_BYTES). */
function lastUuidOf(file) {
  if (!fs.existsSync(file)) return null;
  const fd = fs.openSync(file, 'r');
  try {
    const { size } = fs.fstatSync(fd);
    const length = Math.min(size, TAIL_BYTES);
    const buffer = Buffer.alloc(length);
    fs.readSync(fd, buffer, 0, length, size - length);
    const lines = buffer.toString('utf8').split('\n').filter(Boolean).reverse();
    for (const line of lines) {
      try {
        const row = JSON.parse(line);
        if (row.uuid) return row.uuid;
      } catch {
        // The first line of the tail may be cut in the middle.
      }
    }
    return null;
  } finally {
    fs.closeSync(fd);
  }
}

function createTranscript({ file, sessionId, cwd, version, source }) {
  fs.mkdirSync(path.dirname(file), { recursive: true, mode: DIR_MODE });
  let parentUuid = lastUuidOf(file);

  function append(row) {
    const full = {
      parentUuid, isSidechain: false, ...row, uuid: source.uuid(), timestamp: new Date(source.now()).toISOString(), cwd, sessionId, version,
    };
    fs.appendFileSync(file, `${JSON.stringify(full)}\n`, { mode: FILE_MODE });
    parentUuid = full.uuid;
    return full;
  }

  /** A raw row that is not part of the chain (titles, last prompt): no uuid, no parent. */
  function appendMeta(row) {
    fs.appendFileSync(file, `${JSON.stringify({ ...row, sessionId })}\n`, { mode: FILE_MODE });
  }

  return {
    file,
    user: (text, promptId) => append({ type: 'user', promptId, message: { role: 'user', content: text }, origin: { kind: 'human' } }),
    /** One assistant message of `blocks`; every block becomes a row, all sharing one `message.id`. */
    assistant(blocks, stopReason = 'end_turn') {
      const id = source.token('msg_');
      return blocks.map((block) => append({
        type: 'assistant',
        message: {
          model: MODEL, id, type: 'message', role: 'assistant', content: [block], stop_reason: stopReason, stop_sequence: null, usage: { input_tokens: 2, output_tokens: 3 },
        },
      }));
    },
    toolUse(name, input) {
      const id = source.token('toolu_');
      const [row] = this.assistant([{ type: 'tool_use', id, name, input, caller: { type: 'direct' } }], 'tool_use');
      return { id, rowUuid: row.uuid };
    },
    toolResult(toolUseId, content, { isError = false, toolUseResult, permissionDecision, sourceUuid } = {}) {
      return append({
        type: 'user',
        message: { role: 'user', content: [{ tool_use_id: toolUseId, type: 'tool_result', content, is_error: isError }] },
        toolUseResult,
        permissionDecision,
        sourceToolAssistantUUID: sourceUuid,
      });
    },
    system: (subtype, fields = {}) => append({ type: 'system', subtype, ...fields }),
    /** The row pair of a compaction: a boundary marker and the summary the model continues from. [UNVERIFIED shape, SPK-43] */
    compact({ trigger, preTokens, summary }) {
      append({ type: 'system', subtype: 'compact_boundary', content: 'Conversation compacted', compactMetadata: { trigger, preTokens } });
      return append({ type: 'user', isCompactSummary: true, message: { role: 'user', content: summary } });
    },
    title: (name) => appendMeta({ type: 'custom-title', customTitle: name }),
    lastPrompt: (text) => appendMeta({ type: 'last-prompt', lastPrompt: text, leafUuid: parentUuid }),
    /** Moves the file to another cwd: rows are rewritten with the new cwd (the `/cd` local command). Returns the new file. */
    moveTo(configDir, newCwd) {
      const target = transcriptPath(configDir, newCwd, sessionId);
      fs.mkdirSync(path.dirname(target), { recursive: true, mode: DIR_MODE });
      const rewritten = fs.readFileSync(file, 'utf8').split('\n').filter(Boolean).map((line) => {
        const row = JSON.parse(line);
        return JSON.stringify(row.cwd ? { ...row, cwd: newCwd } : row);
      });
      fs.writeFileSync(target, `${rewritten.join('\n')}\n`, { mode: FILE_MODE });
      fs.unlinkSync(file);
      return target;
    },
  };
}

module.exports = { createTranscript, transcriptPath, lastUuidOf, MODEL };
