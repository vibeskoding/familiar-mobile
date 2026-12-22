'use strict';
// Reference implementation of the corpus function `shellRecord`, plain JavaScript, no dependency.
//
// What it reads: the `message.content` of a `type: "user"` transcript record written by the CLI's `!` shell mode (CLI 2.1.348,
// observed by familiar-vscode in its panel-e4 spike). The CLI writes two records for one command: the input as
// `<bash-input> echo hi</bash-input>` (the CLI strips only the `!` and keeps the rest verbatim, so `!echo hi` gives
// `<bash-input>echo hi</bash-input>`), then the result as `<bash-stdout>hi</bash-stdout><bash-stderr></bash-stderr>`. Both output
// tags are always present, even when empty, and there is no exit status. The corpus (FORMAT.md, "Shell records") is the
// authority; this file only has to agree with it.

const INPUT_OPEN = '<bash-input>';
const INPUT_CLOSE = '</bash-input>';
const STDOUT_OPEN = '<bash-stdout>';
const STDOUT_CLOSE = '</bash-stdout>';
const STDERR_OPEN = '<bash-stderr>';
const STDERR_CLOSE = '</bash-stderr>';

const containsAny = (text, tags) => tags.some((tag) => text.includes(tag));

/** The command of an input record: the exact text between the two tags (the CLI strips only the `!`). */
function inputOf(content) {
  if (!content.startsWith(INPUT_OPEN) || !content.endsWith(INPUT_CLOSE) || content.length < INPUT_OPEN.length + INPUT_CLOSE.length) return null;
  const inner = content.slice(INPUT_OPEN.length, content.length - INPUT_CLOSE.length);
  if (containsAny(inner, [INPUT_OPEN, INPUT_CLOSE])) return null;
  return { kind: 'input', command: inner };
}

/** The streams of an output record: stdout first, then stderr, both tags present, each text free of the four output tags. */
function outputOf(content) {
  if (!content.startsWith(STDOUT_OPEN) || !content.endsWith(STDERR_CLOSE)) return null;
  const stdoutEnd = content.indexOf(STDOUT_CLOSE, STDOUT_OPEN.length);
  if (stdoutEnd < 0) return null;
  const stderrStart = stdoutEnd + STDOUT_CLOSE.length + STDERR_OPEN.length;
  const stderrEnd = content.length - STDERR_CLOSE.length;
  if (!content.startsWith(STDERR_OPEN, stdoutEnd + STDOUT_CLOSE.length) || stderrStart > stderrEnd) return null;
  const stdout = content.slice(STDOUT_OPEN.length, stdoutEnd);
  const stderr = content.slice(stderrStart, stderrEnd);
  const tags = [STDOUT_OPEN, STDOUT_CLOSE, STDERR_OPEN, STDERR_CLOSE];
  if (containsAny(stdout, tags) || containsAny(stderr, tags)) return null;
  return { kind: 'output', stdout, stderr };
}

/**
 * Classifies a user record's `message.content` (any JSON value): `{kind: 'input', command}`, `{kind: 'output', stdout, stderr}`,
 * or null for plain user text. Only a string that is exactly one shell record counts: text before or after the tags, a missing
 * or repeated tag, nesting, another order and a non-string content (blocks) are all plain text. Text is kept verbatim (escapes,
 * bidi controls, entities, spaces); nothing is trimmed or decoded. Time and space O(n) for n = content length.
 */
function shellRecord(content) {
  if (typeof content !== 'string') return null;
  return inputOf(content) || outputOf(content);
}

module.exports = { shellRecord };
