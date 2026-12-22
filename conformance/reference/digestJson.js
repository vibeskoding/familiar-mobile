'use strict';
// Strict JSON reader for the digest corpus functions: RFC 8259 plus two rules the corpus adds (FORMAT.md, "Digest"):
// an object that holds the same member name twice is not accepted (the standard only says names SHOULD be unique, and a reader
// that keeps the last one lets an assistant hide a member from a reviewer who reads the first), and nesting deeper than
// MAX_JSON_DEPTH arrays and objects is not accepted. Plain JavaScript, no dependency.
// Time O(n) for n = text.length, space O(depth) for the call stack plus the value built. Never throws: `{ ok: false }` for any text
// that is not accepted.

/** The deepest nesting of arrays and objects that is read; the top-level value is level 1. Counted on the text, so a value that a rule discards still counts. */
const MAX_JSON_DEPTH = 256;

const NUMBER = /-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?/y;
const PLAIN_RUN = /[^"\\\u0000-\u001f]*/y;
const HEX4 = /[0-9a-fA-F]{4}/y;
const ESCAPES = { '"': '"', '\\': '\\', '/': '/', b: '\b', f: '\f', n: '\n', r: '\r', t: '\t' };
const REJECT = Symbol('reject');

/** `{ ok: true, value }` for text that is one accepted JSON document, else `{ ok: false }`. Objects have no prototype. */
function parseJson(text) {
  let at = 0;
  const reject = () => {
    throw REJECT;
  };
  const skipSpace = () => {
    while (at < text.length) {
      const c = text.charCodeAt(at);
      if (c !== 0x20 && c !== 0x09 && c !== 0x0a && c !== 0x0d) return;
      at += 1;
    }
  };
  const literal = (word, value) => {
    if (!text.startsWith(word, at)) reject();
    at += word.length;
    return value;
  };
  function string() {
    at += 1;
    let out = '';
    for (;;) {
      PLAIN_RUN.lastIndex = at;
      out += PLAIN_RUN.exec(text)[0];
      at = PLAIN_RUN.lastIndex;
      if (at >= text.length) reject();
      const c = text[at];
      if (c === '"') {
        at += 1;
        return out;
      }
      if (c !== '\\') reject();
      const e = text[at + 1];
      if (e === 'u') {
        HEX4.lastIndex = at + 2;
        if (!HEX4.test(text)) reject();
        out += String.fromCharCode(parseInt(text.slice(at + 2, at + 6), 16));
        at += 6;
      } else if (Object.hasOwn(ESCAPES, e)) {
        out += ESCAPES[e];
        at += 2;
      } else reject();
    }
  }
  function number() {
    NUMBER.lastIndex = at;
    const m = NUMBER.exec(text);
    if (!m) reject();
    at = NUMBER.lastIndex;
    return Number(m[0]);
  }
  function array(depth) {
    at += 1;
    const out = [];
    skipSpace();
    if (text[at] === ']') {
      at += 1;
      return out;
    }
    for (;;) {
      out.push(value(depth));
      skipSpace();
      if (text[at] === ',') at += 1;
      else if (text[at] === ']') {
        at += 1;
        return out;
      } else reject();
    }
  }
  function object(depth) {
    at += 1;
    const out = Object.create(null);
    skipSpace();
    if (text[at] === '}') {
      at += 1;
      return out;
    }
    for (;;) {
      skipSpace();
      if (text[at] !== '"') reject();
      const name = string();
      if (Object.hasOwn(out, name)) reject();
      skipSpace();
      if (text[at] !== ':') reject();
      at += 1;
      out[name] = value(depth);
      skipSpace();
      if (text[at] === ',') at += 1;
      else if (text[at] === '}') {
        at += 1;
        return out;
      } else reject();
    }
  }
  function value(depth) {
    skipSpace();
    const c = text[at];
    if (c === '[' || c === '{') {
      if (depth + 1 > MAX_JSON_DEPTH) reject();
      return c === '[' ? array(depth + 1) : object(depth + 1);
    }
    if (c === '"') return string();
    if (c === 't') return literal('true', true);
    if (c === 'f') return literal('false', false);
    if (c === 'n') return literal('null', null);
    return number();
  }
  try {
    const result = value(0);
    skipSpace();
    if (at !== text.length) reject();
    return { ok: true, value: result };
  } catch (err) {
    if (err === REJECT) return { ok: false };
    throw err;
  }
}

module.exports = { parseJson, MAX_JSON_DEPTH };
