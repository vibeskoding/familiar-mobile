'use strict';
// Reference implementation of the functions in conformance/cases/, in plain JavaScript with no dependency.
//
// Provenance: ported from familiar-vscode (MIT, copyright Vibeskoding), src/core/model.js, src/core/text.js and src/core/ids.js
// at commit 7e25a67. The corpus is the authority, not this file: the node runner can run the same cases against the real
// familiar-vscode functions (adapter `vsc`), and the Kotlin port runs them in commonTest. Strings are UTF-16 here and in
// Kotlin, so a case that depends on code units (astral characters) means the same thing in both.

const SESSION_ID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const ATTACH_ID = /claude attach ([0-9a-f]{6,64})\b/;
// C0/C1 controls, soft hyphen, Arabic letter mark, zero-width space, LRM and RLM, bidi embeddings, overrides and isolates, word
// joiner and invisible operators, byte order mark, tag characters. U+200C and U+200D stay (emoji sequences, Persian, Indic).
const INVISIBLE = /[\u0000-\u001f\u007f-\u009f\u00ad\u061c\u200b\u200e\u200f\u202a-\u202e\u2060-\u2064\u2066-\u2069\ufeff\u{e0000}-\u{e007f}]/gu;
const END_STATE = new Map([['done', 'done'], ['failed', 'stopped'], ['waiting', 'waiting'], ['interrupted', 'interrupted']]);

/** Claude Code's project folder name for a working directory: every UTF-16 code unit outside A-Za-z0-9 becomes `-`. */
function encodeProjectDir(dir) {
  return String(dir).replace(/[^A-Za-z0-9]/g, '-');
}

/** The cwd among `cwds` whose encoding is `dirName` (case-insensitively when `fold` is exactly `true`), else undefined. O(cwds). */
function cwdForProjectDir(dirName, cwds, fold = false) {
  const key = (n) => (fold === true ? n.toLowerCase() : n);
  const want = key(dirName);
  return cwds.find((c) => key(encodeProjectDir(c)) === want);
}

const MAX_JSON_DEPTH = 256; // FORMAT.md: 256 nested arrays or objects parse, the 257th makes the text invalid

/**
 * Deepest nesting of `[` and `{` in the text itself, outside strings (a bracket inside a string never counts). Counted on the
 * text, not on the parsed value, because a duplicate key can hide a deep value from the parsed result. One pass, O(n) time, O(1)
 * space. On text that is not JSON the number means nothing, and the caller's parse rejects it anyway.
 */
function textDepth(text) {
  let depth = 0;
  let deepest = 0;
  let inString = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (inString) {
      if (c === '\\') i++;
      else if (c === '"') inString = false;
    } else if (c === '"') {
      inString = true;
    } else if (c === '[' || c === '{') {
      deepest = Math.max(deepest, ++depth);
    } else if (c === ']' || c === '}') {
      depth--;
    }
  }
  return deepest;
}

/** The object entries of `claude agents --json` output; anything but a JSON array is an error. */
function parseAgents(stdout) {
  let data;
  try {
    if (textDepth(stdout) > MAX_JSON_DEPTH) throw new RangeError('nesting too deep');
    data = JSON.parse(stdout);
  } catch {
    throw new Error('claude agents --json did not return valid JSON');
  }
  if (!Array.isArray(data)) throw new Error('claude agents --json did not return an array');
  return data.filter((s) => s && typeof s === 'object' && !Array.isArray(s));
}

/** One clean line: whitespace collapsed, controls and bidi overrides removed. No length cap and no refusal of a leading `-`. */
function cleanName(name) {
  return String(name === undefined || name === null ? '' : name).replace(/\s+/g, ' ').replace(INVISIBLE, '').replace(/ {2,}/g, ' ').trim();
}

/** True for a canonical session UUID (any case). */
const isSessionId = (s) => typeof s === 'string' && SESSION_ID.test(s);

function requireSessionId(sessionId) {
  if (!isSessionId(sessionId)) throw new Error('Not a valid session id');
  return sessionId;
}

/**
 * The name flag as ONE argv element, `--name=<clean name>`: the CLI splits at the first `=` only, so a name that starts with `-`
 * or holds `=` reaches it intact and cannot be read as another flag. No element at all for an empty name.
 */
const nameFlag = (name) => {
  const clean = cleanName(name);
  return clean ? [`--name=${clean}`] : [];
};

/** argv that starts a background session. */
function newSessionArgs(prompt, name) {
  const args = ['--bg', ...nameFlag(name)];
  args.push('--', prompt);
  return args;
}

/** argv that continues a saved conversation as a background session under the same id. */
function moveToBackgroundArgs(s, prompt) {
  const args = ['--resume', requireSessionId(s.sessionId), '--bg'];
  const name = typeof s.name === 'string' ? s.name : undefined; // a wrong type reads as absent (FORMAT.md, "Wrong types")
  args.push(...nameFlag(name));
  if (prompt) args.push('--', prompt);
  return args;
}

/**
 * argv that renames a background session in place. A name that is empty once cleaned is an error: `/rename ` with nothing after
 * it is not a rename, and the CLI's answer to it was not observed, so no caller is allowed to send it.
 */
function renameArgs(sessionId, name) {
  const id = requireSessionId(sessionId);
  const clean = cleanName(name);
  if (!clean) throw new Error('A session name cannot be empty');
  return ['--resume', id, '--bg', '--', `/rename ${clean}`];
}

/** Short id from `claude --bg` output, else undefined. */
function attachIdFrom(text) {
  const m = ATTACH_ID.exec(String(text || ''));
  return m ? m[1] : undefined;
}

// A field of the wrong JSON type reads as absent (FORMAT.md, "Wrong types"): no truthiness, so `inPanel: 1`, `waitingFor: true`
// and `pid: "123"` mean what a typed row (the Kotlin port) means.
const isFlag = (v) => v === true;
const isText = (v) => typeof v === 'string' && v !== '';
const isProcessId = (v) => Number.isSafeInteger(v) && v > 0;

/** State key of a session row. */
function stateOf(s) {
  if (!s) return 'saved';
  if (isFlag(s.inPanel) || isFlag(s.inOtherWindow)) return 'panel';
  if (s.kind !== 'background') return isText(s.rewoundTo) ? 'rewound' : END_STATE.get(s.endState) || 'saved';
  const state = jobStateOf(s);
  // The conversation was continued in a newer session after a compaction: its stopped or done job record is superseded.
  const superseded = isFlag(s.continued) && isText(s.rewoundTo) && !isProcessId(s.pid);
  return superseded && state !== 'working' && state !== 'waiting' ? 'rewound' : state;
}

/** State of a background job record from what the agent list says about it. */
function jobStateOf(s) {
  if (s.status === 'waiting' || isText(s.waitingFor) || s.state === 'blocked') return 'waiting';
  if (s.state === 'working' || s.status === 'busy') return 'working';
  if (s.state === 'failed' || s.state === 'stopped') return 'stopped';
  if (s.state === 'done') return 'done';
  return isProcessId(s.pid) ? 'working' : 'stopped';
}

const { cacheClock } = require('./cacheClock');
const { workingClock } = require('./workingClock');
const { shellRecord } = require('./shellRecord');
const { digestParse, digestBlock, digestRows } = require('./digest');
const { renderDetect } = require('./renderDetect');
const { transcriptView } = require('./transcriptView');

module.exports = { renderDetect, transcriptView, cacheClock, workingClock, shellRecord, digestParse, digestBlock, digestRows, encodeProjectDir, cwdForProjectDir, parseAgents, cleanName, newSessionArgs, moveToBackgroundArgs, renameArgs, attachIdFrom, stateOf, isSessionId };
