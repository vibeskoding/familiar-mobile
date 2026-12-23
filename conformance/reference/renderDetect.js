'use strict';
// Reference implementation of the corpus function `renderDetect`: which renderer a fence, a file or a tool output gets. Plain
// JavaScript, no dependency. Provenance: familiar-vscode (MIT), branch release/2.0.0, src/webview/renderers/detect.js,
// detect-input.js and the detect.js of each format folder, flattened into one table in the same order. The corpus
// (FORMAT.md, "Renderer detection") is the authority; this file only has to agree with it.

/** How strong each clue is; the strongest match of any format wins, a tie goes to the earlier table row. */
const CONFIDENCE = Object.freeze({ lang: 4, mime: 3, magic: 2, name: 1 });
/** A fence language is a plain ASCII word of at most 24 characters; anything else is no language. */
const LANG = /^[A-Za-z0-9_+#.-]{1,24}$/;
/** Characters of `head` that are looked at: the clue is how a document starts, so the rest is never read. */
const HEAD_CHARS = 512;
const PLAIN = 'source';

const IMAGE_MAGIC = ['\x89PNG\r\n\x1a\n', '\xff\xd8\xff', 'GIF87a', 'GIF89a'];
const isRaster = (head) => IMAGE_MAGIC.some((magic) => head.startsWith(magic)) || (head.startsWith('RIFF') && head.slice(8, 12) === 'WEBP');
/** An XML declaration and a comment may stand before the root element. The comment may close at any later `-->`, so several comments pass. */
const isSvg = (head) => /^\s*(?:<\?xml[^>]*>\s*)?(?:<!--[^]*?-->\s*)?<svg[\s>]/i.test(head);
const isDrawio = (head) => /^\s*(?:<\?xml[^>]*>\s*)?(?:<!--[^]*?-->\s*)?<(?:mxfile|mxGraphModel)[\s/>]/.test(head);
const isExcalidraw = (head) => /^\s*\{[^]*?"type"\s*:\s*"excalidraw(?:\/clipboard)?"/.test(head);
/** An SGR colour or style sequence (ESC [ numbers m); other escapes alone do not make text ANSI. */
const isAnsi = (head) => /\x1b\[[0-9;]*m/.test(head);

/**
 * One row per renderer. `inside` names the container types (a ```xml fence, a JSON MIME type) whose content `magic` may still
 * name, as strongly as the container.
 */
const FORMATS = Object.freeze([
  { kind: 'diff', langs: ['diff', 'patch'], mimes: ['text/x-diff', 'text/x-patch'], exts: ['diff', 'patch'], magic: (head) => head.startsWith('diff --git ') },
  { kind: 'mermaid', langs: ['mermaid'], mimes: ['text/vnd.mermaid'], exts: ['mmd', 'mermaid'] },
  { kind: 'math', langs: ['math'] },
  { kind: 'drawio', langs: ['drawio'], mimes: ['application/vnd.jgraph.mxfile'], exts: ['drawio'], inside: { langs: ['xml'] }, magic: isDrawio },
  { kind: 'excalidraw', langs: ['excalidraw'], mimes: ['application/vnd.excalidraw+json'], exts: ['excalidraw'], inside: { langs: ['json'], mimes: ['application/json'] }, magic: isExcalidraw },
  { kind: 'svg', langs: ['svg'], mimes: ['image/svg+xml'], exts: ['svg'], magic: isSvg },
  { kind: 'image', mimes: ['image/png', 'image/jpeg', 'image/gif', 'image/webp'], exts: ['png', 'jpg', 'jpeg', 'gif', 'webp'], magic: isRaster },
  { kind: 'ansi', langs: ['ansi'], exts: ['ans', 'ansi'], magic: isAnsi },
  { kind: 'csv', langs: ['csv'], mimes: ['text/csv'], exts: ['csv'] },
  { kind: 'tsv', langs: ['tsv'], mimes: ['text/tab-separated-values'], exts: ['tsv'] },
  { kind: 'json', langs: ['json'], mimes: ['application/json'], exts: ['json'] },
  { kind: 'notebook', langs: ['ipynb'], mimes: ['application/x-ipynb+json'], exts: ['ipynb'] },
  { kind: 'graphviz', langs: ['dot', 'graphviz'], mimes: ['text/vnd.graphviz'], exts: ['dot', 'gv'] },
]);

const text = (value) => (typeof value === 'string' ? value : '');

/** The fence's language: the first word of its info string when it is a plain word, in lower case, else ''. */
function langOf(info) {
  const word = info.trim().split(/\s+/)[0];
  return LANG.test(word) ? word.toLowerCase() : '';
}

/** The clues of `{ lang, mime, name, head }`; a field that is not a string is absent. */
function cluesOf(input) {
  const given = input !== null && typeof input === 'object' ? input : {};
  const file = text(given.name).split(/[\\/]/).pop();
  const dot = file.lastIndexOf('.');
  return {
    lang: langOf(text(given.lang)),
    mime: text(given.mime).split(';')[0].trim().toLowerCase(),
    ext: dot > 0 ? file.slice(dot + 1).toLowerCase() : '',
    head: text(given.head).slice(0, HEAD_CHARS),
  };
}

const lists = (list, value) => (list || []).includes(value);
const sniffs = (format, head) => Boolean(format.magic && head && format.magic(head));

/** The strength of `format`'s claim on the clues, 0 for none. A named fence language decides alone, except inside a container. */
function claim(format, { lang, mime, ext, head }) {
  const { langs, mimes } = format.inside || {};
  if ((lists(langs, lang) || lists(mimes, mime)) && sniffs(format, head)) return lang ? CONFIDENCE.lang : CONFIDENCE.mime;
  if (lang) return lists(format.langs, lang) ? CONFIDENCE.lang : 0;
  if (lists(format.mimes, mime)) return CONFIDENCE.mime;
  if (sniffs(format, head)) return CONFIDENCE.magic;
  return lists(format.exts, ext) ? CONFIDENCE.name : 0;
}

/** The renderer kind of `{ lang, mime, name, head }`; `source` (the escaped text) when nothing matches. O(length of the strings). */
function renderDetect(input) {
  const clues = cluesOf(input);
  let kind = PLAIN;
  let best = 0;
  for (const format of FORMATS) {
    const found = claim(format, clues);
    if (found > best) {
      best = found;
      kind = format.kind;
    }
  }
  return kind;
}

module.exports = { renderDetect, HEAD_CHARS };
