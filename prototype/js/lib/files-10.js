(function (Fam) {
  'use strict';
  // files-10: log viewer with ANSI colours (SGR mapped to the 16 theme-aware --fam-term-* tokens, everything else stripped)
  // and unified diff / patch viewer (coloured hunks; +/- characters stay visible so colour is never the only cue).
  const files = (Fam.lib.files = Fam.lib.files || {});
  const { RESTRICTION, TOKEN } = files;

  const ANSI_COLOURS = 16;
  const ANSI_BRIGHT_OFFSET = 8;
  const CHANNEL_HIGH = 128;
  const CHANNEL_BRIGHT = 192;
  const CHANNEL_DIM = 64;
  const GRAY_STEPS = [[CHANNEL_DIM, 0], [CHANNEL_HIGH, 8], [CHANNEL_BRIGHT, 7]];
  const CUBE_BASE = 16;
  const CUBE_SIZE = 6;
  const GRAY_BASE = 232;
  const CUBE_LEVELS = [0, 95, 135, 175, 215, 255];
  const LOG_SCORE_ANSI = 0.8;
  const LOG_SCORE_PLAIN = 0.7;
  const LOG_LINE_RATIO = 0.6;
  const LOG_MIN_LINES = 3;
  const DIFF_SCORE_FULL = 0.9;
  const DIFF_SCORE_GIT = 0.8;
  const DIFF_SCORE_HUNK = 0.65;

  // ---- ANSI -----------------------------------------------------------------------------------------------------------

  const ESCAPE_RE = /\u001b\[([0-9;:]*)([\u0020-\u002f]*[\u0040-\u007e])|\u001b\][^\u0007\u001b]*(?:\u0007|\u001b\\)?|\u001b[\u0040-\u005f]/g;
  const PLAIN_STATE = Object.freeze({ fg: null, bg: null, bold: false, dim: false, italic: false, underline: false, inverse: false });

  function nearest16(r, g, b) {
    const max = Math.max(r, g, b);
    const bits = (r >= CHANNEL_HIGH ? 1 : 0) | (g >= CHANNEL_HIGH ? 2 : 0) | (b >= CHANNEL_HIGH ? 4 : 0);
    if (bits === 0) return max >= CHANNEL_DIM ? ANSI_BRIGHT_OFFSET : 0;
    return bits + (max >= CHANNEL_BRIGHT ? ANSI_BRIGHT_OFFSET : 0);
  }

  function from256(n) {
    if (n < ANSI_COLOURS) return n;
    if (n >= GRAY_BASE) {
      const level = 8 + (n - GRAY_BASE) * 10;
      const step = GRAY_STEPS.find(([limit]) => level < limit);
      return step ? step[1] : ANSI_BRIGHT_OFFSET + 7;
    }
    const i = n - CUBE_BASE;
    return nearest16(CUBE_LEVELS[Math.floor(i / (CUBE_SIZE * CUBE_SIZE))], CUBE_LEVELS[Math.floor(i / CUBE_SIZE) % CUBE_SIZE], CUBE_LEVELS[i % CUBE_SIZE]);
  }

  // Extended colour (38/48): returns {colour, used} where used = number of parameters consumed after the 38/48.
  function extendedColour(params, at) {
    if (params[at] === 5) return { colour: from256(params[at + 1] || 0), used: 2 };
    if (params[at] === 2) return { colour: nearest16(params[at + 1] || 0, params[at + 2] || 0, params[at + 3] || 0), used: 4 };
    return { colour: null, used: 1 };
  }

  const SIMPLE_SGR = Object.freeze({
    0: () => PLAIN_STATE,
    1: (s) => Object.assign({}, s, { bold: true }),
    2: (s) => Object.assign({}, s, { dim: true }),
    3: (s) => Object.assign({}, s, { italic: true }),
    4: (s) => Object.assign({}, s, { underline: true }),
    7: (s) => Object.assign({}, s, { inverse: true }),
    22: (s) => Object.assign({}, s, { bold: false, dim: false }),
    23: (s) => Object.assign({}, s, { italic: false }),
    24: (s) => Object.assign({}, s, { underline: false }),
    27: (s) => Object.assign({}, s, { inverse: false }),
    39: (s) => Object.assign({}, s, { fg: null }),
    49: (s) => Object.assign({}, s, { bg: null }),
  });

  function applySgr(state, codes) {
    const params = codes === '' ? [0] : codes.split(/[;:]/).map((c) => (c === '' ? 0 : parseInt(c, 10)));
    let next = state;
    for (let i = 0; i < params.length; i += 1) {
      const p = params[i];
      if (SIMPLE_SGR[p]) next = SIMPLE_SGR[p](next);
      else if (p >= 30 && p <= 37) next = Object.assign({}, next, { fg: p - 30 });
      else if (p >= 90 && p <= 97) next = Object.assign({}, next, { fg: p - 90 + ANSI_BRIGHT_OFFSET });
      else if (p >= 40 && p <= 47) next = Object.assign({}, next, { bg: p - 40 });
      else if (p >= 100 && p <= 107) next = Object.assign({}, next, { bg: p - 100 + ANSI_BRIGHT_OFFSET });
      else if (p === 38 || p === 48) {
        const ext = extendedColour(params, i + 1);
        next = Object.assign({}, next, p === 38 ? { fg: ext.colour } : { bg: ext.colour });
        i += ext.used;
      }
    }
    return next;
  }

  // Splits one line into styled segments. O(line length). Returns the final state for the next line.
  function parseAnsi(text, state) {
    const segments = [];
    let current = state ? Object.assign({}, PLAIN_STATE, state) : PLAIN_STATE;
    let last = 0;
    const push = (to) => { if (to > last) segments.push({ text: text.slice(last, to), state: current }); };
    text.replace(ESCAPE_RE, (match, params, final, at) => {
      push(at);
      if (final === 'm') current = applySgr(current, params);
      last = at + match.length;
      return match;
    });
    push(text.length);
    return { segments, state: current };
  }

  const stripAnsi = (text) => text.replace(ESCAPE_RE, '');
  files.ansi = Object.freeze({ parse: parseAnsi, strip: stripAnsi, PLAIN_STATE });

  function ansiClasses(s) {
    return [
      s.fg === null ? '' : 'files-ansi-fg-' + s.fg,
      s.bg === null ? '' : 'files-ansi-bg-' + s.bg,
      s.bold ? 'files-ansi-bold' : '', s.dim ? 'files-ansi-dim' : '', s.italic ? 'files-ansi-italic' : '',
      s.underline ? 'files-ansi-underline' : '', s.inverse ? 'files-ansi-inverse' : '',
    ].filter(Boolean).join(' ');
  }

  const LEVEL_RULES = Object.freeze([[/\b(?:ERROR|FATAL|CRITICAL)\b/g, 'files-log-error'], [/\b(?:WARN|WARNING)\b/g, 'files-log-warn']]);

  function emitPlain(b, text, styled) {
    if (styled) { b.emit(styled, text); return; }
    let last = 0;
    const hits = [];
    LEVEL_RULES.forEach(([re, cls]) => { text.replace(re, (m, at) => { hits.push({ at, m, cls }); return m; }); });
    hits.sort((a, c) => a.at - c.at).forEach(({ at, m, cls }) => {
      if (at < last) return;
      b.plain(text.slice(last, at));
      b.emit(cls, m);
      last = at + m.length;
    });
    b.plain(text.slice(last));
  }

  const logTokenizer = Object.freeze({
    init: () => PLAIN_STATE,
    line(text, state) {
      const b = files.tokenBuilder();
      const parsed = parseAnsi(text, state);
      parsed.segments.forEach((seg) => emitPlain(b, seg.text, ansiClasses(seg.state)));
      return { nodes: b.done(), state: parsed.state };
    },
  });
  files.tokenizers.register('log', logTokenizer);

  const LOG_LINE_RE = /^\s*(?:\[?\d{4}-\d\d-\d\d[T ]\d\d:\d\d|\[?\d\d:\d\d:\d\d|\[?(?:TRACE|DEBUG|INFO|WARN|WARNING|ERROR|FATAL)\b)/;

  function logScore(text) {
    if (/\u001b\[[0-9;]*m/.test(text)) return { score: LOG_SCORE_ANSI, label: 'Log with ANSI colours' };
    const lines = text.split(/\r\n|\r|\n/).filter((l) => l.trim() !== '');
    const hits = lines.filter((l) => LOG_LINE_RE.test(l)).length;
    if (lines.length >= LOG_MIN_LINES && hits / lines.length >= LOG_LINE_RATIO) return { score: LOG_SCORE_PLAIN, label: 'Log' };
    return null;
  }

  files.registry.register({
    id: 'log',
    title: 'Log',
    families: ['log'],
    restriction: RESTRICTION.TEXT,
    sniff(sample) {
      if (!sample.isText || !sample.text) return null;
      const hit = logScore(sample.text);
      return hit ? { family: 'log', score: hit.score, label: hit.label } : null;
    },
    render(ctx, host, file, opts) { return files.renderLines(ctx, host, file, opts, logTokenizer, 'Log content', { searchText: (i) => stripAnsi(files.source(file).line(i)) }); },
  });

  // ---- diff -----------------------------------------------------------------------------------------------------------

  const HUNK_RE = /^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/;
  const DIFF_CLASS = Object.freeze({ add: TOKEN.string, del: TOKEN.keyword, hunk: TOKEN.heading, meta: TOKEN.meta, ctx: '' });
  const FRESH_DIFF = Object.freeze({ old: 0, new: 0 });

  // One step of the unified-diff line classifier. state = lines still expected in the current hunk (old, new).
  function diffStep(text, given) {
    const state = given && Number.isFinite(given.old) && Number.isFinite(given.new) ? given : FRESH_DIFF;
    if (state.old > 0 || state.new > 0) {
      const c = text[0];
      if (c === '\\') return { kind: 'meta', state };
      if (c === '+') return { kind: 'add', state: { old: state.old, new: state.new - 1 } };
      if (c === '-') return { kind: 'del', state: { old: state.old - 1, new: state.new } };
      if (c === ' ' || text === '') return { kind: 'ctx', state: { old: state.old - 1, new: state.new - 1 } };
      return { kind: 'meta', state: FRESH_DIFF };
    }
    const m = HUNK_RE.exec(text);
    if (!m) return { kind: 'meta', state };
    return { kind: 'hunk', state: { old: m[2] === undefined ? 1 : Number(m[2]), new: m[4] === undefined ? 1 : Number(m[4]) } };
  }

  const diffTokenizer = Object.freeze({
    init: () => FRESH_DIFF,
    line(text, state) {
      const step = diffStep(text, state);
      const b = files.tokenBuilder();
      if (DIFF_CLASS[step.kind]) b.emit(DIFF_CLASS[step.kind], text); else b.plain(text);
      return { nodes: b.done(), state: step.state };
    },
  });
  files.tokenizers.register('diff', diffTokenizer);
  files.diffClassifier = Object.freeze({ step: diffStep, FRESH: FRESH_DIFF });

  function diffKinds(source, count) {
    const kinds = new Array(count);
    let state = FRESH_DIFF;
    for (let i = 0; i < count; i += 1) {
      const step = diffStep(source.line(i), state);
      kinds[i] = step.kind;
      state = step.state;
    }
    return kinds;
  }

  function diffScore(text) {
    const hunk = /^@@ -\d+(?:,\d+)? \+\d+(?:,\d+)? @@/m.test(text);
    const header = /^--- .+\n\+\+\+ /m.test(text);
    if (hunk && header) return DIFF_SCORE_FULL;
    if (/^diff --git /m.test(text)) return DIFF_SCORE_GIT;
    return hunk ? DIFF_SCORE_HUNK : 0;
  }

  files.registry.register({
    id: 'diff',
    title: 'Diff',
    families: ['diff'],
    restriction: RESTRICTION.TEXT,
    priority: 1,
    sniff(sample) {
      if (!sample.isText || !sample.text) return null;
      const score = diffScore(sample.text);
      return score > 0 ? { family: 'diff', score, label: 'Diff (unified patch)' } : null;
    },
    render(ctx, host, file, opts) {
      const source = files.source(file);
      const count = source.readableLines(opts.limitBytes || files.DEFAULT_LIMIT_BYTES);
      const kinds = diffKinds(source, count);
      return files.renderLines(ctx, host, file, opts, diffTokenizer, 'Diff content', { lineClass: (i) => 'files-line--diff-' + kinds[i] });
    },
  });
})(window.Fam = window.Fam || {});
