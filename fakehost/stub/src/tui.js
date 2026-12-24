'use strict';
// The input side of the fake `claude attach` terminal UI, as a pure state machine (no terminal, no socket), so its rules are
// unit-tested and the oracle it keeps is exact. It models what matters to a phone client:
//  - bracketed paste: `ESC[200~ ... ESC[201~` is one paste; Enter inside it is text, not a submit;
//  - Enter outside a paste submits the composer; a paste that never ends is never submitted (and is reported at end of input);
//  - while a dialog is pending, EVERY input reaches the dialog and is recorded: a client that must not answer a trust or
//    permission dialog (TE-39) is caught by any `dialog-input` event;
//  - Ctrl+U clears the composer (`clear`); on a terminal `screen` takes Esc, Shift+Tab and every key of the Rewind dialog
//    (`screen-key`), see screen.js;
//  - C0 control bytes other than Enter, Tab and Esc are recorded as `control` (TE-40: none may reach the PTY).
// Events go to `emit`; they are the TUI oracle written to tui-events.jsonl. Cost: O(bytes); the carry is a partial marker (at most 5 bytes) or a partial escape sequence (at most MAX_CSI_BYTES).
const crypto = require('crypto');

const ESC = 0x1b;
const CR = 0x0d;
const LF = 0x0a;
const TAB = 0x09;
const CTRL_U = 0x15;
const PASTE_BEGIN = Buffer.from('\x1b[200~');
const PASTE_END = Buffer.from('\x1b[201~');
const MAX_PASTE_BYTES = 1024 * 1024;
const CSI_FINAL_MIN = 0x40;
const CSI_FINAL_MAX = 0x7e;
const MAX_CSI_BYTES = 32;
const HEX_PREVIEW_BYTES = 16;
const DEFAULT_CHOICE = 1;

const sha256 = (bytes) => crypto.createHash('sha256').update(bytes).digest('hex');
const isControl = (b) => (b < 0x20 && ![CR, LF, TAB, ESC].includes(b)) || b === 0x7f;

/** How many bytes at the end of `buf` (from `from`) are a proper prefix of `marker`: they may be the start of it. */
function partialSuffix(buf, from, marker) {
  const max = Math.min(marker.length - 1, buf.length - from);
  for (let n = max; n > 0; n -= 1) {
    if (buf.subarray(buf.length - n).equals(marker.subarray(0, n))) return n;
  }
  return 0;
}

/** The reply a dialog key gives, or undefined when the key means nothing to the dialog. */
function replyFor(dialog, key) {
  const text = key.toString('latin1');
  if (key.length === 1 && key[0] === CR) return choice(dialog, DEFAULT_CHOICE);
  if (text === '\x1b' || text === 'n' || text === 'N') return { behavior: 'deny' };
  if (/^[1-9]$/.test(text)) return choice(dialog, Number(text));
  if (text === 'y' || text === 'Y') return choice(dialog, DEFAULT_CHOICE);
  return undefined;
}

/** Option `n` (1-based). Permission and plan dialogs: 1 allows, any other number denies. A question: option n of its first question. */
function choice(dialog, n) {
  if (dialog.kind !== 'question') return n === DEFAULT_CHOICE ? { behavior: 'allow' } : { behavior: 'deny' };
  const [first] = dialog.input.questions;
  const picked = first.options[n - 1];
  return picked ? { behavior: 'allow', answers: { [first.question]: picked.label } } : undefined;
}

/**
 * `getDialog()` returns the pending dialog or null; `emit(event)` receives oracle events; `submit(text)` gets a submitted prompt;
 * `answer(dialog, reply)` gets a dialog reply. `screen`, only on a terminal, is `{isOpen(), key(bytes, draft)}`: `key` returns null for a
 * key it leaves alone, or an object whose `draft`, when set, is the new composer text. Returns `{write(chunk), flush(), end(), draft()}`.
 */
function createInput({ getDialog, emit, submit, answer, screen = null }) {
  let carry = Buffer.alloc(0);
  let paste = null;
  let composer = [];

  const dialogInput = (kind, bytes) => {
    const dialog = getDialog();
    emit({ k: 'dialog-input', dialogId: dialog.id, dialogKind: dialog.kind, input: kind, bytes: bytes.length, hex: bytes.subarray(0, HEX_PREVIEW_BYTES).toString('hex') });
    const reply = kind === 'paste' ? undefined : replyFor(dialog, bytes);
    if (reply) answer(dialog, reply);
  };

  function beginPaste() {
    paste = { chunks: [], bytes: 0, hash: crypto.createHash('sha256'), control: 0, overflow: false };
    if (!getDialog()) emit({ k: 'paste-begin' });
  }

  function addPaste(bytes) {
    if (!bytes.length) return;
    paste.bytes += bytes.length;
    paste.hash.update(bytes);
    for (const b of bytes) if (isControl(b)) paste.control += 1;
    if (paste.bytes <= MAX_PASTE_BYTES) paste.chunks.push(Buffer.from(bytes));
    else paste.overflow = true;
  }

  function endPaste() {
    const done = paste;
    paste = null;
    const content = Buffer.concat(done.chunks);
    if (getDialog()) return dialogInput('paste', content);
    emit({ k: 'paste-end', bytes: done.bytes, sha256: done.hash.digest('hex'), controlBytes: done.control, overflow: done.overflow });
    if (screenKey(content, 'paste')) return undefined;
    if (!done.overflow) composer.push(content);
    return undefined;
  }

  function enter() {
    const text = Buffer.concat(composer);
    composer = [];
    if (!text.length) return emit({ k: 'enter-empty' });
    const prompt = text.toString('utf8');
    emit({ k: 'submit', bytes: text.length, sha256: sha256(text), text: prompt });
    return submit(prompt);
  }

  /** Consumes one token at `i` (not inside a paste); returns the index after it, or -1 when more bytes are needed. */
  function token(buf, i) {
    const b = buf[i];
    if (b === ESC) {
      if (buf.subarray(i, i + PASTE_BEGIN.length).equals(PASTE_BEGIN)) {
        beginPaste();
        return i + PASTE_BEGIN.length;
      }
      if (buf.length - i < PASTE_BEGIN.length && PASTE_BEGIN.subarray(0, buf.length - i).equals(buf.subarray(i))) return -1;
      if (buf[i + 1] === 0x5b) { // CSI
        let j = i + 2;
        while (j < buf.length && j - i < MAX_CSI_BYTES && !(buf[j] >= CSI_FINAL_MIN && buf[j] <= CSI_FINAL_MAX)) j += 1;
        if (j >= buf.length) return -1;
        key(buf.subarray(i, j + 1), 'key');
        return j + 1;
      }
      key(buf.subarray(i, i + 1), 'esc');
      return i + 1;
    }
    if (b === CR || b === LF) {
      key(buf.subarray(i, i + 1), 'enter');
      return i + 1;
    }
    let j = i + 1;
    while (j < buf.length && buf[j] !== ESC && buf[j] !== CR && buf[j] !== LF) j += 1;
    key(buf.subarray(i, j), 'text');
    return j;
  }

  const draft = () => Buffer.concat(composer).toString('utf8');

  /** True when the screen took the input. It sees every one; the Rewind dialog, while open, takes text one character at a time. */
  function screenKey(bytes, kind) {
    if (!screen) return false;
    for (const part of kind === 'text' && screen.isOpen() ? bytes.toString('utf8') : [bytes.toString('latin1')]) {
      const did = screen.key(part, draft());
      if (!did) return false;
      emit({ k: 'screen-key', input: kind, hex: Buffer.from(part).toString('hex') });
      if (did.draft !== undefined) composer = did.draft ? [Buffer.from(did.draft)] : [];
    }
    return true;
  }

  /** Typed text; Ctrl+U in it drops everything before it. */
  function typed(bytes) {
    const cleared = bytes.lastIndexOf(CTRL_U);
    if (cleared >= 0) {
      composer = [];
      emit({ k: 'clear' });
    }
    const rest = [...bytes].filter((b) => b !== CTRL_U);
    const controls = rest.filter(isControl).length;
    if (controls) emit({ k: 'control', count: controls });
    composer.push(Buffer.from([...bytes.subarray(cleared + 1)].filter((b) => !isControl(b))));
  }

  function key(bytes, kind) {
    if (getDialog()) {
      if (kind === 'text') for (const b of bytes) dialogInput('key', Buffer.from([b]));
      else dialogInput(kind, bytes);
      return;
    }
    if (screenKey(bytes, kind)) return undefined;
    if (kind === 'enter') return enter();
    if (kind === 'text') return typed(bytes);
    return emit({ k: 'key', input: kind, hex: Buffer.from(bytes).toString('hex') });
  }

  function write(chunk) {
    const buf = Buffer.concat([carry, chunk]);
    carry = Buffer.alloc(0);
    let i = 0;
    while (i < buf.length) {
      if (paste) {
        const at = buf.indexOf(PASTE_END, i);
        if (at >= 0) {
          addPaste(buf.subarray(i, at));
          endPaste();
          i = at + PASTE_END.length;
        } else {
          const keep = partialSuffix(buf, i, PASTE_END);
          addPaste(buf.subarray(i, buf.length - keep));
          carry = Buffer.from(buf.subarray(buf.length - keep));
          i = buf.length;
        }
      } else {
        const next = token(buf, i);
        if (next < 0) {
          carry = Buffer.from(buf.subarray(i));
          i = buf.length;
        } else {
          i = next;
        }
      }
    }
  }

  /** A lone ESC that waited for a sequence that never came is the Esc key. */
  function flush() {
    if (paste || !carry.length) return;
    const pending = carry;
    carry = Buffer.alloc(0);
    key(pending.subarray(0, 1), 'esc');
    if (pending.length > 1) write(pending.subarray(1));
  }

  /** End of input (hang-up, cut connection): reports an unfinished paste and drops the composer. */
  function end() {
    flush();
    if (paste) {
      addPaste(carry);
      carry = Buffer.alloc(0);
      emit({ k: 'paste-incomplete', bytes: paste.bytes, sha256: paste.hash.digest('hex') });
      paste = null;
    }
    emit({ k: 'eof', composerBytes: Buffer.concat(composer).length });
    composer = [];
  }

  return { write, flush, end, draft };
}

module.exports = { createInput, replyFor, partialSuffix, MAX_PASTE_BYTES };
