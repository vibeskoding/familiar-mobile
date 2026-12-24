'use strict';
// Reference implementation of the corpus function `transcriptView`: which items a chat view draws for the records of one
// session transcript. Plain JavaScript, no dependency. Provenance: familiar-vscode (MIT), branch release/2.0.0,
// src/core/transcript-index.js (classify), transcript-items.js, message-images.js, notice.js and queued-command.js, restated
// per record. The corpus (FORMAT.md, "Transcript view") is the authority; this file only has to agree with it.
// Complexity: every step is one pass, so a call is O(total characters of the records) time and O(output) space.

const { shellRecord } = require('./shellRecord');

/** The first block of an assistant record to what is drawn for it. */
const BLOCKS = new Map([
  ['text', 'text'],
  ['thinking', 'thinking'],
  ['redacted_thinking', 'thinking'],
  ['tool_use', 'tool'],
  ['server_tool_use', 'tool'],
  ['mcp_tool_use', 'tool'],
]);
/** The outer tag of a system-injected user record to the variant of the compact line it is drawn as. */
const NOTICES = new Map([
  ['task-notification', 'task'],
  ['local-command-stdout', 'output'],
  ['local-command-stderr', 'output'],
  ['command-name', 'command'],
  ['command-message', 'command'],
]);
/** Blocks cut out of a prompt: they are written for the model. */
const HIDDEN_OPENER = /<(system-reminder|local-command-caveat|ide_opened_file|ide_selection)>/g;
const OUTER_TAG = /^\s*<([a-z][a-z_-]{0,40})>/;
const INTERRUPT_MARKER = /^\[Request interrupted by user(?: for tool use)?\]$/;

const TOKEN = /\[Image #(\d+)\]/g;
const IMAGE_FILE = /\.(?:png|jpe?g|gif|webp)$/i;
const MENTION_LINE = /^@(?:"([^"\n]+)"|(\S+))$/;
/** A file Familiar wrote for a pasted or dropped attachment, by the shape of its path. */
const OWN_FILE = /[\\/]attachments[\\/](?:paste-[0-9a-f]{16}\.[a-z]+|drop-[0-9a-f]{16}[\\/][^\\/]+)$/;
const ABSOLUTE = /^(?:\/|~[\\/]|[A-Za-z]:[\\/]|\\\\)/;
const LINE_SUFFIX = /#L?\d+(?:-\d+)?$/;
const PATH_LIKE = /[\\/]|\.[A-Za-z0-9]+$/;
const WRAPPER_LINE = /^<\/?pasted_content\b[^>]*>$/;
const PASTE_TAG_LINE = /^[ \t]*<\/?pasted_content id="[0-9A-Za-z]{1,16}">[ \t]*$/gm;
const LEADING_BLANK_LINE = /[ \t]*\r?\n/y;

const isObject = (value) => value !== null && typeof value === 'object' && !Array.isArray(value);
const isContent = (value) => typeof value === 'string' || Array.isArray(value);
const isBlock = (block, type) => isObject(block) && block.type === type;
const isTextBlock = (block) => isBlock(block, 'text') && typeof block.text === 'string';

/** `text` without its complete hidden blocks. An opener without a closer stays; the closer of one tag is looked for once. */
function stripHidden(text) {
  if (!text.includes('<')) return text;
  const unclosed = new Set();
  const opener = new RegExp(HIDDEN_OPENER.source, 'g');
  let out = '';
  let copied = 0;
  for (let m = opener.exec(text); m; m = opener.exec(text)) {
    const tag = m[1];
    if (unclosed.has(tag)) continue;
    const close = `</${tag}>`;
    const end = text.indexOf(close, opener.lastIndex);
    if (end < 0) {
      unclosed.add(tag);
      continue;
    }
    out += text.slice(copied, m.index);
    copied = end + close.length;
    opener.lastIndex = copied;
  }
  if (!copied) return text;
  return `${out}${text.slice(copied)}`.replace(/\n{3,}/g, '\n\n').trim();
}

/** The text a prompt's content holds, hidden blocks cut, and the number of its image blocks. */
function contentText(content) {
  if (typeof content === 'string') return { text: stripHidden(content), images: 0 };
  const texts = content.filter(isTextBlock).map((b) => stripHidden(b.text)).filter(Boolean);
  return { text: texts.join('\n\n'), images: content.filter((b) => isBlock(b, 'image')).length };
}

/** What a mention line names, else ''. */
function mentioned(line) {
  const m = MENTION_LINE.exec(line.trim());
  return m ? m[1] || m[2] : '';
}

/** `image` or `file` when a trailing mention line of `name` is an attached file, else ''. */
function attachedKind(name) {
  if (IMAGE_FILE.test(name)) return 'image';
  return OWN_FILE.test(name) || (ABSOLUTE.test(name) && !LINE_SUFFIX.test(name)) ? 'file' : '';
}

/** The token of a later message of a joined record, counted on from the pictures before it. An inexact number is left as written. */
const raised = (line, before) => line.replace(TOKEN, (token, n) => {
  const number = before + Number(n);
  return Number.isSafeInteger(number) ? `[Image #${number}]` : token;
});

/** The mention lines of Familiar's own files taken out wherever they stand (the CLI may join several queued messages into one record). */
function ungroup(lines, found) {
  const out = [];
  let before = 0;
  let inRun = false;
  for (const line of lines) {
    const name = mentioned(line);
    if (OWN_FILE.test(name)) {
      found[attachedKind(name)].push(name);
      inRun = true;
      continue;
    }
    if (inRun) {
      before = found.image.length;
      inRun = false;
    }
    out.push(before ? raised(line, before) : line);
  }
  return out;
}

/** The lines from `start` to `end` without the attached files of the trailing run of mention lines; a relative mention stays. */
function takeTrailing(lines, start, end) {
  const found = { image: [], file: [] };
  const kept = [];
  let at = end;
  for (; at > start; at -= 1) {
    const name = mentioned(lines[at - 1]);
    const kind = name && attachedKind(name);
    if (kind) found[kind].push(name);
    else if (PATH_LIKE.test(name)) kept.push(lines[at - 1]);
    else break;
  }
  return { lines: [...lines.slice(start, at), ...kept.reverse()], image: found.image.reverse(), file: found.file.reverse() };
}

/** The bounds of `lines` without blank lines and without one paste-wrapper line at each end. */
function boundsOf(lines) {
  let start = 0;
  let end = lines.length;
  const blank = (i) => lines[i].trim() === '';
  const trim = () => {
    while (start < end && blank(start)) start += 1;
    while (end > start && blank(end - 1)) end -= 1;
  };
  trim();
  if (start < end && WRAPPER_LINE.test(lines[start].trim())) start += 1;
  if (end > start && WRAPPER_LINE.test(lines[end - 1].trim())) end -= 1;
  trim();
  return { start, end };
}

/** `{ text, imagePaths, files }` of a prompt: its `@path` lines of attached files taken out and named. */
function splitMentions(text) {
  const lines = text.split('\n');
  const { start, end } = boundsOf(lines);
  const trailing = takeTrailing(lines, start, end);
  const found = { image: [], file: [] };
  const rest = ungroup(trailing.lines, found).join('\n');
  return {
    text: rest.trim() ? rest.replace(/^(?:[ \t]*\n)+/, '').trimEnd() : '',
    imagePaths: [...found.image, ...trailing.image],
    files: [...found.file, ...trailing.file],
  };
}

/** `text` without blank lines at its two ends. A scan, not a `$`-anchored pattern, which is quadratic on a long run of blank lines. */
function trimBlankLines(text) {
  let start = 0;
  for (LEADING_BLANK_LINE.lastIndex = 0; LEADING_BLANK_LINE.test(text);) start = LEADING_BLANK_LINE.lastIndex;
  let end = text.length;
  for (;;) {
    let at = end;
    while (at > start && (text[at - 1] === ' ' || text[at - 1] === '\t')) at -= 1;
    if (at <= start || text[at - 1] !== '\n') break;
    at -= 1;
    if (at > start && text[at - 1] === '\r') at -= 1;
    end = at;
  }
  return text.slice(start, end);
}

/** The bubble's text: the two lines the CLI puts around a long paste are not shown, wherever they stand. */
const viewText = (text) => trimBlankLines(text.replace(PASTE_TAG_LINE, ''));

/** A block of a prompt that is neither text nor picture: the reader has no way to show it. */
const isUnreadableBlock = (block) => !isTextBlock(block) && !isBlock(block, 'image');

/** What a prompt's text and pictures draw, or undefined when there is nothing to show. */
function bubbleOf(record, content) {
  const read = contentText(content);
  const split = splitMentions(read.text);
  const images = read.images + split.imagePaths.length;
  if (!images && INTERRUPT_MARKER.test(split.text.trim())) return { kind: 'interrupted', record };
  const text = viewText(split.text);
  const shows = text.trim() || images || split.files.length;
  return shows ? { kind: 'user', record, text, images, imagePaths: split.imagePaths, files: split.files } : undefined;
}

/** The items of a prompt (`content`: a string or blocks): its bubble, then one row when it also holds a block that cannot be shown. */
function promptItems(record, content) {
  const bubble = bubbleOf(record, content);
  const unread = Array.isArray(content) && content.some(isUnreadableBlock);
  return [...(bubble ? [bubble] : []), ...(unread ? [{ kind: 'unsupported', record }] : [])];
}

/** The outer tag of a user record: of its string, or of its first block when that is text. */
function outerTag(content) {
  const first = typeof content === 'string' ? { type: 'text', text: content } : content[0];
  const m = isTextBlock(first) ? OUTER_TAG.exec(first.text) : null;
  return m ? m[1] : '';
}

function userItems(record, line) {
  if (line.isMeta === true || line.isCompactSummary === true) return [];
  const content = isObject(line.message) ? line.message.content : undefined;
  if (!isContent(content)) return [{ kind: 'unsupported', record }];
  if (typeof content === 'string' && content.startsWith('<bash-')) {
    const shell = shellRecord(content);
    return shell ? [{ kind: 'shell', record, stream: shell.kind }] : promptItems(record, content);
  }
  // A tool result belongs to the row of its call.
  if (Array.isArray(content) && content.some((b) => isBlock(b, 'tool_result'))) return [];
  const variant = NOTICES.get(outerTag(content));
  return variant ? [{ kind: 'notice', record, variant }] : promptItems(record, content);
}

/** A text reply, or undefined when its text is blank: like a blank prompt, it draws nothing. */
const replyOf = (record, text) => (text.trim() ? { kind: 'assistant', record, block: 'text', text } : undefined);

function assistantItem(record, line) {
  if (line.isApiErrorMessage === true) return { kind: 'error', record };
  const content = isObject(line.message) ? line.message.content : undefined;
  if (typeof content === 'string') return replyOf(record, content);
  if (!Array.isArray(content)) return { kind: 'unsupported', record };
  if (content.length === 0) return undefined;
  const first = content[0];
  const block = isObject(first) ? BLOCKS.get(first.type) : undefined;
  if (!block) return { kind: 'unsupported', record };
  if (block !== 'text') return { kind: 'assistant', record, block };
  if (!isTextBlock(first)) return { kind: 'unsupported', record };
  return replyOf(record, content.filter((b) => isBlock(b, 'text')).map((b) => (typeof b.text === 'string' ? b.text : '')).join('\n\n'));
}

/** A message a person sent while a turn ran: the CLI records it as an attachment, not as a user record. */
function midTurnItems(record, line) {
  const attachment = line.attachment;
  if (!isObject(attachment) || attachment.type !== 'queued_command' || attachment.commandMode !== 'prompt') return [];
  if (isObject(attachment.origin) && attachment.origin.kind !== 'human') return [];
  return isContent(attachment.prompt) ? promptItems(record, attachment.prompt) : [{ kind: 'unsupported', record }];
}

const compactionItems = (record, line) => (line.subtype === 'compact_boundary' ? [{ kind: 'compaction', record }] : []);

/** The record types that can be drawn; every other type is the CLI writing about itself. */
const DRAWN = new Map([
  ['user', userItems],
  ['assistant', (record, line) => [assistantItem(record, line)].filter(Boolean)],
  ['system', compactionItems],
  ['attachment', midTurnItems],
]);

/** The items to draw for `records` (parsed transcript lines in order); `record` of an item is the index of its line. */
function transcriptView(records) {
  const items = [];
  (Array.isArray(records) ? records : []).forEach((line, record) => {
    if (!isObject(line) || line.isSidechain === true) return;
    const read = DRAWN.get(line.type);
    if (read) items.push(...read(record, line));
  });
  return items;
}

module.exports = { transcriptView };
