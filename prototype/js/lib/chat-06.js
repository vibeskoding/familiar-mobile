(function (Fam) {
  'use strict';
  // Terminal emulator core (no DOM): an ANSI/VT parser feeding a cell grid with a main and an alternate screen.
  // Exposes Fam.lib.chat.term. Used by SC-16 (view) and SC-60 (stripAnsi).
  // Complexity: write(s) is O(|s|) plus O(cols) per scroll; resize is O(rows x cols); memory is
  // O((rows + scrollback) x cols) with the scrollback capped. Wide (CJK, emoji) glyphs count as one cell.
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const DEFAULT_COLS = 80;
  const DEFAULT_ROWS = 24;
  const DEFAULT_SCROLLBACK = 1000;
  const TAB_WIDTH = 8;
  const MAX_SEQUENCE_LENGTH = 64;
  const MAX_TITLE_LENGTH = 256;
  const MAX_PARAMS = 16;
  const MAX_PARAM_VALUE = 9999;
  const MAX_CACHED_STYLES = 512;
  const PALETTE_SIZE = 16;
  const BRIGHT_OFFSET = 8;
  const CUBE_START = 16;
  const CUBE_SIDE = 6;
  const CUBE_LEVELS = [0, 95, 135, 175, 215, 255];
  const GRAY_START = 232;
  const GRAY_BASE = 8;
  const GRAY_STEP = 10;
  const COLOUR_MAX = 255;
  const CHAR_PRINTABLE_MIN = 0x20;
  const CHAR_DELETE = 0x7f;
  const CHAR_C1_END = 0x9f;
  const FINAL_MIN = 0x40;
  const FINAL_MAX = 0x7e;

  const G = 0; const E = 1; const C = 2; const O = 3; const OE = 4; const CS = 5; // parser states

  // ---- styles: immutable and interned, so two cells with the same look share one object (run grouping by identity)
  let styleCache = new Map();
  function style(f) {
    const key = [f.fg, f.bg, f.bold, f.dim, f.italic, f.underline, f.inverse, f.strike].join('|');
    let s = styleCache.get(key);
    if (!s) {
      if (styleCache.size >= MAX_CACHED_STYLES) styleCache = new Map();
      s = Object.freeze({ fg: f.fg, bg: f.bg, bold: f.bold, dim: f.dim, italic: f.italic, underline: f.underline, inverse: f.inverse, strike: f.strike });
      styleCache.set(key, s);
    }
    return s;
  }
  const PLAIN = { fg: null, bg: null, bold: false, dim: false, italic: false, underline: false, inverse: false, strike: false };
  const DEFAULT_STYLE = style(PLAIN);
  const withStyle = (s, patch) => style(Object.assign({}, s, patch));

  const makeCell = (ch, s) => Object.freeze({ ch, s });
  const blankCellCache = new Map();
  function blankCell(s) {
    let c = blankCellCache.get(s);
    if (!c) {
      if (blankCellCache.size >= MAX_CACHED_STYLES) blankCellCache.clear();
      c = makeCell(' ', s);
      blankCellCache.set(s, c);
    }
    return c;
  }

  let revCounter = 0;
  const touch = (row) => { revCounter += 1; row.rev = revCounter; return row; };
  function blankRow(cols, s) { return touch(new Array(cols).fill(blankCell(s))); }

  function createBuffer(cols, rows) {
    return {
      lines: Array.from({ length: rows }, () => blankRow(cols, DEFAULT_STYLE)),
      cx: 0, cy: 0, top: 0, bottom: rows - 1, saved: null,
    };
  }

  // ---- colour helpers
  function colour256(n) {
    if (n < PALETTE_SIZE) return n;
    if (n >= GRAY_START) { const g = GRAY_BASE + GRAY_STEP * (n - GRAY_START); return 'rgb(' + g + ', ' + g + ', ' + g + ')'; }
    const i = n - CUBE_START;
    const r = CUBE_LEVELS[Math.floor(i / (CUBE_SIDE * CUBE_SIDE))];
    const g = CUBE_LEVELS[Math.floor(i / CUBE_SIDE) % CUBE_SIDE];
    const b = CUBE_LEVELS[i % CUBE_SIDE];
    return 'rgb(' + r + ', ' + g + ', ' + b + ')';
  }
  const clampColour = (v) => Math.max(0, Math.min(COLOUR_MAX, v | 0));

  // Reads an extended colour (after 38 or 48) at params[i]; returns {value, next}.
  function extendedColour(params, i) {
    if (params[i + 1] === 5) return { value: colour256(clampColour(params[i + 2])), next: i + 3 };
    if (params[i + 1] === 2) {
      const v = 'rgb(' + clampColour(params[i + 2]) + ', ' + clampColour(params[i + 3]) + ', ' + clampColour(params[i + 4]) + ')';
      return { value: v, next: i + 5 };
    }
    return { value: null, next: i + 1 };
  }

  function applySgr(current, params) {
    let s = current;
    const list = params.length ? params : [0];
    for (let i = 0; i < list.length; i += 1) {
      const p = list[i];
      if (p === 0) s = DEFAULT_STYLE;
      else if (p === 1) s = withStyle(s, { bold: true });
      else if (p === 2) s = withStyle(s, { dim: true });
      else if (p === 3) s = withStyle(s, { italic: true });
      else if (p === 4) s = withStyle(s, { underline: true });
      else if (p === 7) s = withStyle(s, { inverse: true });
      else if (p === 9) s = withStyle(s, { strike: true });
      else if (p === 22) s = withStyle(s, { bold: false, dim: false });
      else if (p === 23) s = withStyle(s, { italic: false });
      else if (p === 24) s = withStyle(s, { underline: false });
      else if (p === 27) s = withStyle(s, { inverse: false });
      else if (p === 29) s = withStyle(s, { strike: false });
      else if (p >= 30 && p <= 37) s = withStyle(s, { fg: p - 30 });
      else if (p === 38 || p === 48) {
        const ext = extendedColour(list, i);
        s = withStyle(s, p === 38 ? { fg: ext.value } : { bg: ext.value });
        i = ext.next - 1;
      } else if (p === 39) s = withStyle(s, { fg: null });
      else if (p >= 40 && p <= 47) s = withStyle(s, { bg: p - 40 });
      else if (p === 49) s = withStyle(s, { bg: null });
      else if (p >= 90 && p <= 97) s = withStyle(s, { fg: p - 90 + BRIGHT_OFFSET });
      else if (p >= 100 && p <= 107) s = withStyle(s, { bg: p - 100 + BRIGHT_OFFSET });
    }
    return s;
  }

  function parseParams(text) {
    const body = text.replace(/^[?>!=]/, '');
    if (body === '') return [];
    return body.split(/[;:]/).slice(0, MAX_PARAMS).map((x) => Math.min(MAX_PARAM_VALUE, parseInt(x, 10) || 0));
  }
  const arg = (params, i, dflt) => (params[i] > 0 ? params[i] : dflt);

  function create(options) {
    const opts = options || {};
    let cols = opts.cols || DEFAULT_COLS;
    let rows = opts.rows || DEFAULT_ROWS;
    const scrollbackMax = opts.scrollback === undefined ? DEFAULT_SCROLLBACK : opts.scrollback;

    let main = createBuffer(cols, rows);
    let alt = createBuffer(cols, rows);
    let buf = main;
    let scrollback = [];
    let scrollbackStart = 0; // absolute index of scrollback[0]; grows when rows are trimmed or cleared
    let current = DEFAULT_STYLE;
    let wrapPending = false;
    let modes = { cursor: true, bracketed: false, appCursor: false, autowrap: true, alt: false };
    let title = '';
    let pstate = G;
    let seq = '';
    let revision = 0;

    const clampX = (x) => Math.max(0, Math.min(cols - 1, x));
    const clampY = (y) => Math.max(0, Math.min(rows - 1, y));
    const eraseStyle = () => withStyle(DEFAULT_STYLE, { bg: current.bg });

    function moveTo(x, y) { buf.cx = clampX(x); buf.cy = clampY(y); wrapPending = false; }
    function putCell(x, y, cell) { const row = buf.lines[y]; row[x] = cell; touch(row); }

    function pushScrollback(row) {
      if (scrollbackMax <= 0) { scrollbackStart += 1; return; }
      scrollback.push(row);
      const excess = scrollback.length - scrollbackMax;
      if (excess > 0) { scrollback.splice(0, excess); scrollbackStart += excess; }
    }

    function scrollUp(n) {
      const count = Math.min(n, buf.bottom - buf.top + 1);
      for (let i = 0; i < count; i += 1) {
        const removed = buf.lines.splice(buf.top, 1)[0];
        buf.lines.splice(buf.bottom, 0, blankRow(cols, eraseStyle()));
        if (buf === main && buf.top === 0) pushScrollback(removed);
      }
    }

    function scrollDown(n) {
      const count = Math.min(n, buf.bottom - buf.top + 1);
      for (let i = 0; i < count; i += 1) {
        buf.lines.splice(buf.bottom, 1);
        buf.lines.splice(buf.top, 0, blankRow(cols, eraseStyle()));
      }
    }

    function lineFeed() {
      if (buf.cy === buf.bottom) scrollUp(1);
      else if (buf.cy < rows - 1) buf.cy += 1;
      wrapPending = false;
    }

    function reverseIndex() {
      if (buf.cy === buf.top) scrollDown(1);
      else if (buf.cy > 0) buf.cy -= 1;
      wrapPending = false;
    }

    function print(ch) {
      if (wrapPending && modes.autowrap) { buf.cx = 0; lineFeed(); }
      wrapPending = false;
      putCell(buf.cx, buf.cy, makeCell(ch, current));
      if (buf.cx === cols - 1) wrapPending = true; else buf.cx += 1;
    }

    function eraseCells(y, from, to) {
      const row = buf.lines[y];
      const blank = blankCell(eraseStyle());
      for (let x = Math.max(0, from); x < Math.min(cols, to); x += 1) row[x] = blank;
      touch(row);
    }

    // With a wrap pending the cursor is logically past the last column, so erasing "from the cursor" keeps that cell.
    const eraseFrom = () => (wrapPending ? cols : buf.cx);

    function eraseDisplay(mode) {
      if (mode === 0) {
        eraseCells(buf.cy, eraseFrom(), cols);
        for (let y = buf.cy + 1; y < rows; y += 1) buf.lines[y] = blankRow(cols, eraseStyle());
      } else if (mode === 1) {
        for (let y = 0; y < buf.cy; y += 1) buf.lines[y] = blankRow(cols, eraseStyle());
        eraseCells(buf.cy, 0, buf.cx + 1);
      } else if (mode === 2) {
        for (let y = 0; y < rows; y += 1) buf.lines[y] = blankRow(cols, eraseStyle());
      } else if (mode === 3) {
        scrollbackStart += scrollback.length;
        scrollback = [];
      }
    }

    function eraseLine(mode) {
      if (mode === 0) eraseCells(buf.cy, eraseFrom(), cols);
      else if (mode === 1) eraseCells(buf.cy, 0, buf.cx + 1);
      else if (mode === 2) eraseCells(buf.cy, 0, cols);
    }

    function insertLines(n) {
      if (buf.cy < buf.top || buf.cy > buf.bottom) return;
      const count = Math.min(n, buf.bottom - buf.cy + 1);
      for (let i = 0; i < count; i += 1) {
        buf.lines.splice(buf.bottom, 1);
        buf.lines.splice(buf.cy, 0, blankRow(cols, eraseStyle()));
      }
    }

    function deleteLines(n) {
      if (buf.cy < buf.top || buf.cy > buf.bottom) return;
      const count = Math.min(n, buf.bottom - buf.cy + 1);
      for (let i = 0; i < count; i += 1) {
        buf.lines.splice(buf.cy, 1);
        buf.lines.splice(buf.bottom, 0, blankRow(cols, eraseStyle()));
      }
    }

    function deleteChars(n) {
      const row = buf.lines[buf.cy];
      row.splice(buf.cx, Math.min(n, cols - buf.cx));
      while (row.length < cols) row.push(blankCell(eraseStyle()));
      touch(row);
    }

    function insertChars(n) {
      const row = buf.lines[buf.cy];
      const blanks = new Array(Math.min(n, cols - buf.cx)).fill(blankCell(eraseStyle()));
      row.splice(buf.cx, 0, ...blanks);
      row.length = cols;
      touch(row);
    }

    function saveCursor() { buf.saved = { cx: buf.cx, cy: buf.cy, style: current }; }
    function restoreCursor() {
      if (!buf.saved) { moveTo(0, 0); return; }
      current = buf.saved.style;
      moveTo(buf.saved.cx, buf.saved.cy);
    }

    function enterAlt() {
      if (modes.alt) return;
      saveCursor();
      alt = createBuffer(cols, rows);
      buf = alt;
      modes.alt = true;
      wrapPending = false;
    }

    function leaveAlt() {
      if (!modes.alt) return;
      buf = main;
      modes.alt = false;
      restoreCursor();
    }

    function setMode(code, on) {
      if (code === 1049 || code === 1047 || code === 47) { if (on) enterAlt(); else leaveAlt(); }
      else if (code === 25) modes.cursor = on;
      else if (code === 2004) modes.bracketed = on;
      else if (code === 1) modes.appCursor = on;
      else if (code === 7) modes.autowrap = on;
    }

    function setScrollRegion(params) {
      const top = arg(params, 0, 1) - 1;
      const bottom = arg(params, 1, rows) - 1;
      if (top < bottom && bottom < rows) { buf.top = top; buf.bottom = bottom; } else { buf.top = 0; buf.bottom = rows - 1; }
      moveTo(0, 0);
    }

    function csi(final, text) {
      const priv = text[0] === '?';
      const p = parseParams(text);
      if (priv) {
        if (final === 'h' || final === 'l') p.forEach((code) => setMode(code, final === 'h'));
        return;
      }
      switch (final) {
        case 'A': moveTo(buf.cx, buf.cy - arg(p, 0, 1)); break;
        case 'B': moveTo(buf.cx, buf.cy + arg(p, 0, 1)); break;
        case 'C': moveTo(buf.cx + arg(p, 0, 1), buf.cy); break;
        case 'D': moveTo(buf.cx - arg(p, 0, 1), buf.cy); break;
        case 'E': moveTo(0, buf.cy + arg(p, 0, 1)); break;
        case 'F': moveTo(0, buf.cy - arg(p, 0, 1)); break;
        case 'G': moveTo(arg(p, 0, 1) - 1, buf.cy); break;
        case 'H': case 'f': moveTo(arg(p, 1, 1) - 1, arg(p, 0, 1) - 1); break;
        case 'd': moveTo(buf.cx, arg(p, 0, 1) - 1); break;
        case 'J': eraseDisplay(p[0] || 0); break;
        case 'K': eraseLine(p[0] || 0); break;
        case 'L': insertLines(arg(p, 0, 1)); break;
        case 'M': deleteLines(arg(p, 0, 1)); break;
        case 'P': deleteChars(arg(p, 0, 1)); break;
        case '@': insertChars(arg(p, 0, 1)); break;
        case 'X': eraseCells(buf.cy, buf.cx, buf.cx + arg(p, 0, 1)); break;
        case 'S': scrollUp(arg(p, 0, 1)); break;
        case 'T': scrollDown(arg(p, 0, 1)); break;
        case 'r': setScrollRegion(p); break;
        case 's': saveCursor(); break;
        case 'u': restoreCursor(); break;
        case 'm': current = applySgr(current, p); break;
        default: break; // unsupported sequences are ignored, never fatal
      }
    }

    function tab() {
      const next = (Math.floor(buf.cx / TAB_WIDTH) + 1) * TAB_WIDTH;
      moveTo(Math.min(next, cols - 1), buf.cy);
    }

    function reset() {
      main = createBuffer(cols, rows);
      alt = createBuffer(cols, rows);
      buf = main;
      scrollbackStart += scrollback.length;
      scrollback = [];
      current = DEFAULT_STYLE;
      wrapPending = false;
      modes = { cursor: true, bracketed: false, appCursor: false, autowrap: true, alt: false };
      title = '';
    }

    function ground(ch) {
      const code = ch.codePointAt(0);
      if (ch === '\x1b') { pstate = E; return; }
      if (ch === '\n' || ch === '\x0b' || ch === '\x0c') { lineFeed(); return; }
      if (ch === '\r') { buf.cx = 0; wrapPending = false; return; }
      if (ch === '\b') { buf.cx = Math.max(0, buf.cx - 1); wrapPending = false; return; }
      if (ch === '\t') { tab(); return; }
      if (code < CHAR_PRINTABLE_MIN || (code >= CHAR_DELETE && code <= CHAR_C1_END)) return;
      print(ch);
    }

    function escape(ch) {
      pstate = G;
      if (ch === '[') { pstate = C; seq = ''; }
      else if (ch === ']') { pstate = O; seq = ''; }
      else if (ch === '(' || ch === ')') pstate = CS;
      else if (ch === '7') saveCursor();
      else if (ch === '8') restoreCursor();
      else if (ch === 'M') reverseIndex();
      else if (ch === 'D') lineFeed();
      else if (ch === 'E') { buf.cx = 0; lineFeed(); }
      else if (ch === 'c') reset();
    }

    function csiChar(ch) {
      const code = ch.codePointAt(0);
      if (ch === '\x1b') { pstate = E; return; }
      if (code >= FINAL_MIN && code <= FINAL_MAX) { pstate = G; csi(ch, seq); return; }
      if (code >= CHAR_PRINTABLE_MIN && code < FINAL_MIN) {
        seq += ch;
        if (seq.length > MAX_SEQUENCE_LENGTH) pstate = G;
      }
    }

    function endOsc() {
      pstate = G;
      const m = /^[012];([\s\S]*)$/.exec(seq);
      if (m) title = m[1].slice(0, MAX_TITLE_LENGTH);
    }

    function oscChar(ch) {
      if (ch === '\x07') { endOsc(); return; }
      if (ch === '\x1b') { pstate = OE; return; }
      if (seq.length < MAX_TITLE_LENGTH + 2) seq += ch;
    }

    function feed(ch) {
      if (pstate === G) ground(ch);
      else if (pstate === E) escape(ch);
      else if (pstate === C) csiChar(ch);
      else if (pstate === O) oscChar(ch);
      else if (pstate === OE) { if (ch === '\\') endOsc(); else { pstate = G; escape(ch); } }
      else pstate = G; // CS: one charset designator character, ignored
    }

    function write(text) {
      for (const ch of String(text)) feed(ch);
      revision += 1;
    }

    function resizeBuffer(b, isMain, newCols, newRows) {
      b.lines.forEach((row) => {
        if (row.length > newCols) row.length = newCols;
        while (row.length < newCols) row.push(blankCell(DEFAULT_STYLE));
        touch(row);
      });
      while (b.lines.length > newRows) {
        const dropFromTop = b.cy >= newRows;
        const removed = b.lines.splice(dropFromTop ? 0 : b.lines.length - 1, 1)[0];
        if (dropFromTop) { b.cy -= 1; if (isMain) pushScrollback(removed); }
      }
      while (b.lines.length < newRows) b.lines.push(blankRow(newCols, DEFAULT_STYLE));
      b.cx = Math.min(b.cx, newCols - 1);
      b.cy = Math.min(b.cy, newRows - 1);
      b.top = 0;
      b.bottom = newRows - 1;
      b.saved = null;
    }

    function resize(newCols, newRows) {
      if (newCols === cols && newRows === rows) return;
      resizeBuffer(main, true, newCols, newRows);
      resizeBuffer(alt, false, newCols, newRows);
      cols = newCols;
      rows = newRows;
      wrapPending = false;
      revision += 1;
    }

    return {
      write,
      resize,
      reset() { reset(); revision += 1; },
      get cols() { return cols; },
      get rows() { return rows; },
      get altScreen() { return modes.alt; },
      get bracketedPaste() { return modes.bracketed; },
      get appCursor() { return modes.appCursor; },
      get cursorVisible() { return modes.cursor; },
      get title() { return title; },
      get revision() { return revision; },
      cursor() { return { x: buf.cx, y: buf.cy }; },
      screen() { return buf.lines; },
      scrollback() { return { start: scrollbackStart, rows: scrollback }; },
      text() { return buf.lines.map(rowText); },
    };
  }

  // ---- pure helpers over rows
  function rowText(row) {
    let out = '';
    for (let i = 0; i < row.length; i += 1) out += row[i].ch;
    return out.replace(/\s+$/, '');
  }

  // Groups a row into runs of equal style: [{text, s, x}] (x = first column of the run).
  function rowRuns(row) {
    const runs = [];
    let run = null;
    for (let x = 0; x < row.length; x += 1) {
      const cell = row[x];
      if (run && run.s === cell.s) run.text += cell.ch;
      else { run = { text: cell.ch, s: cell.s, x }; runs.push(run); }
    }
    return runs;
  }

  const ANSI_PATTERN = /\x1b\[[0-?]*[ -/]*[@-~]|\x1b\][^\x07\x1b]*(?:\x07|\x1b\\)|\x1b[()][0-9A-Za-z]|\x1b[@-Z\\-_=>78]/g;
  const CONTROL_PATTERN = /[\x00-\x08\x0b-\x1f\x7f-\x9f]/g;
  // Removes escape sequences and control characters (keeps \n and \t): the SC-60 "ANSI stripped" view.
  function stripAnsi(text) {
    return String(text).replace(ANSI_PATTERN, '').replace(CONTROL_PATTERN, '');
  }

  Fam.lib.chat.term = Object.freeze({
    create, rowText, rowRuns, stripAnsi, DEFAULT_COLS, DEFAULT_ROWS,
  });
}(window.Fam = window.Fam || {}));
