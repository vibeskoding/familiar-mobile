'use strict';
// Writes a session transcript (JSONL) in the shape the real CLI 2.1.348 wrote in SPK-12:
//  - `user`, `assistant` and `system` rows chained by `parentUuid`, each with uuid, timestamp, cwd, sessionId and version;
//  - one assistant message may span several rows that share `message.id` (a thinking row, then a tool_use row);
//  - a tool result is a `user` row with `toolUseResult` and, once a permission was decided, `permissionDecision`;
//  - non-chat rows (`custom-title`, `last-prompt`) sit between them.
// Compaction rows follow SPK-43 (CLI 2.1.348). Fields the stub does not write (api-request rows, thinking text, usage details) are
// additive in the real CLI and not part of the contract schema.
const fs = require('fs');
const path = require('path');
const { encodeProjectDir } = require('../../../conformance/reference/model');

const DIR_MODE = 0o700;
const FILE_MODE = 0o600;
const TAIL_BYTES = 64 * 1024;
const MODEL = 'claude-haiku-5-5';
const CHUNK_BYTES = 64 * 1024;
const MAX_ROW_BYTES = 16 * 1024 * 1024;
const NEWLINE = 0x0a;
const COMPACT_SUMMARY_PREFIX = 'This session is being continued from a previous conversation that ran out of context. The summary below covers the earlier portion of the conversation.\n\nSummary:\n';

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

/**
 * Copies `from` to `to` row by row with `cwd` replaced, then removes `from`. Streams `chunkBytes` at a time and keeps one partial
 * line, so memory is O(chunk + longest row), never the whole file; a row over MAX_ROW_BYTES is refused. The copy goes to a
 * temporary file and is renamed into place, so a failure leaves the source whole. Moving a file onto itself is a no-op.
 */
function moveTranscript(from, to, cwd, { chunkBytes = CHUNK_BYTES, maxRowBytes = MAX_ROW_BYTES } = {}) {
  if (path.resolve(from) === path.resolve(to)) return to;
  fs.mkdirSync(path.dirname(to), { recursive: true, mode: DIR_MODE });
  const temporary = `${to}.${process.pid}.tmp`;
  const input = fs.openSync(from, 'r');
  const output = fs.openSync(temporary, 'w', FILE_MODE);
  const rewrite = (line) => {
    if (line.length === 0) return;
    const row = JSON.parse(line.toString('utf8'));
    fs.writeSync(output, `${JSON.stringify(row.cwd ? { ...row, cwd } : row)}\n`);
  };
  try {
    const buffer = Buffer.alloc(chunkBytes);
    let pending = []; // the pieces of the row that continues into the next chunk
    let pendingBytes = 0;
    for (let n = fs.readSync(input, buffer, 0, chunkBytes, null); n > 0; n = fs.readSync(input, buffer, 0, chunkBytes, null)) {
      const chunk = buffer.subarray(0, n);
      let start = 0;
      for (let end = chunk.indexOf(NEWLINE); end >= 0; end = chunk.indexOf(NEWLINE, start)) {
        rewrite(Buffer.concat([...pending, chunk.subarray(start, end)]));
        pending = [];
        pendingBytes = 0;
        start = end + 1;
      }
      if (start < n) {
        pending.push(Buffer.from(chunk.subarray(start)));
        pendingBytes += n - start;
        if (pendingBytes > maxRowBytes) throw new Error(`a transcript row is over ${maxRowBytes} bytes`);
      }
    }
    rewrite(Buffer.concat(pending));
  } catch (err) {
    fs.closeSync(input);
    fs.closeSync(output);
    fs.unlinkSync(temporary);
    throw err;
  }
  fs.closeSync(input);
  fs.closeSync(output);
  fs.renameSync(temporary, to);
  fs.unlinkSync(from);
  return to;
}

/**
 * A transcript that is no longer this job's: it keeps the file name but writes nothing. After `/cd` the session's transcript lives
 * in the new folder's project storage and belongs to the job started there. Assumption (FH-002): the public documentation says
 * `/cd` relocates the session to the new directory's project storage; it does not say what the job in the old folder does, and
 * the stub does not let it write into a file it no longer owns.
 */
function createDetachedTranscript(file, source) {
  const none = () => undefined;
  return {
    file, detached: true, user: none, assistant: () => [], toolUse: () => ({ id: source.token('toolu_'), rowUuid: null }), toolResult: none, system: none, compact: none, title: none, lastPrompt: none,
    moveTo: () => file,
    tip: () => null,
    rewindTo: none,
  };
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
    /** The uuid the next row hangs on. */
    tip: () => parentUuid,
    /** After a rewind the next row hangs on an earlier one; the rows in between stay in the file. */
    rewindTo: (uuid) => {
      parentUuid = uuid;
    },
    user: (text, promptId) => append({ type: 'user', promptId, message: { role: 'user', content: text }, origin: { kind: 'human' } }),
    /** One assistant message of `blocks`; every block becomes a row, all sharing one `message.id`. */
    assistant(blocks, stopReason = 'end_turn', inputTokens = 2) {
      const id = source.token('msg_');
      return blocks.map((block) => append({
        type: 'assistant',
        message: {
          model: MODEL, id, type: 'message', role: 'assistant', content: [block], stop_reason: stopReason, stop_sequence: null, usage: { input_tokens: inputTokens, output_tokens: 3 },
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
    /**
     * The row pair of a compaction, as the real CLI 2.1.348 wrote it (SPK-43): a boundary row with no parent that names the row it
     * follows in `logicalParentUuid`, then the summary the model continues from, visible in the transcript only.
     */
    compact({ trigger, preTokens, postTokens, durationMs, summary }) {
      const logicalParentUuid = parentUuid;
      const boundary = append({
        type: 'system',
        subtype: 'compact_boundary',
        content: 'Conversation compacted',
        level: 'info',
        parentUuid: null,
        logicalParentUuid,
        compactMetadata: { trigger, preTokens, postTokens, cumulativeDroppedTokens: preTokens - postTokens, durationMs },
      });
      return append({
        type: 'user', isVisibleInTranscriptOnly: true, isCompactSummary: true, parentUuid: boundary.uuid, message: { role: 'user', content: `${COMPACT_SUMMARY_PREFIX}${summary}` },
      });
    },
    title: (name) => appendMeta({ type: 'custom-title', customTitle: name }),
    lastPrompt: (text) => appendMeta({ type: 'last-prompt', lastPrompt: text, leafUuid: parentUuid }),
    /** Moves the file to another cwd (the `/cd` local command), rewriting the `cwd` of every row. Returns the new file. */
    moveTo: (configDir, newCwd, options) => moveTranscript(file, transcriptPath(configDir, newCwd, sessionId), newCwd, options),
  };
}

module.exports = { createTranscript, createDetachedTranscript, moveTranscript, transcriptPath, lastUuidOf, MODEL, MAX_ROW_BYTES };
