(function (Fam) {
  'use strict';
  // files-14 (owner b14-preview): line diff used by the save conflict (SC-35) and the git changes (SC-62).
  // Exposes Fam.lib.files.diff: lines(a, b) -> ops, hunks(ops, context), unified(ops, names, context), splitLines(text).
  const DEFAULT_CONTEXT = 3;
  const MAX_DIFF_CELLS = 4000000; // LCS table size cap: 4 million cells = 16 MB as Uint32
  const NEWLINE = /\r\n|\r|\n/;

  // "a\nb\n" -> ["a", "b"]; "" -> []: a trailing newline does not start an empty line.
  function splitLines(text) {
    if (text === '') return [];
    const lines = String(text).split(NEWLINE);
    if (lines.length > 1 && lines[lines.length - 1] === '') lines.pop();
    return lines;
  }

  // lines(aText, bText) -> [{type: 'eq'|'del'|'add', text, a, b}] (a, b = 1-based line numbers, 0 when absent), or null
  // when the changed middle part is too large to compare. Common prefix and suffix are trimmed first, then an LCS table
  // is filled: O(n*m) time and space for the n and m lines that differ.
  function lines(aText, bText) {
    const a = splitLines(aText);
    const b = splitLines(bText);
    let start = 0;
    while (start < a.length && start < b.length && a[start] === b[start]) start += 1;
    let endA = a.length;
    let endB = b.length;
    while (endA > start && endB > start && a[endA - 1] === b[endB - 1]) { endA -= 1; endB -= 1; }
    const n = endA - start;
    const m = endB - start;
    if (n * m > MAX_DIFF_CELLS) return null;
    const width = m + 1;
    const table = new Uint32Array((n + 1) * width);
    for (let i = n - 1; i >= 0; i -= 1) {
      for (let j = m - 1; j >= 0; j -= 1) {
        table[i * width + j] = a[start + i] === b[start + j]
          ? table[(i + 1) * width + j + 1] + 1
          : Math.max(table[(i + 1) * width + j], table[i * width + j + 1]);
      }
    }
    const ops = [];
    const push = (type, text, ai, bi) => ops.push({ type, text, a: ai, b: bi });
    for (let k = 0; k < start; k += 1) push('eq', a[k], k + 1, k + 1);
    let i = 0;
    let j = 0;
    while (i < n || j < m) {
      if (i < n && j < m && a[start + i] === b[start + j]) { push('eq', a[start + i], start + i + 1, start + j + 1); i += 1; j += 1; } else if (j >= m || (i < n && table[(i + 1) * width + j] >= table[i * width + j + 1])) { push('del', a[start + i], start + i + 1, 0); i += 1; } else { push('add', b[start + j], 0, start + j + 1); j += 1; }
    }
    for (let k = 0; endA + k < a.length; k += 1) push('eq', a[endA + k], endA + k + 1, endB + k + 1);
    return ops;
  }

  // Groups changed ops with `context` unchanged lines around them; groups that touch are merged. O(ops).
  function hunks(ops, context) {
    const ctxLines = context === undefined ? DEFAULT_CONTEXT : context;
    const keep = new Array(ops.length).fill(false);
    ops.forEach((op, idx) => {
      if (op.type === 'eq') return;
      for (let k = Math.max(0, idx - ctxLines); k <= Math.min(ops.length - 1, idx + ctxLines); k += 1) keep[k] = true;
    });
    const out = [];
    ops.forEach((op, idx) => {
      if (!keep[idx]) return;
      if (!keep[idx - 1] || !out.length) out.push([]);
      out[out.length - 1].push(op);
    });
    return out;
  }

  const MARK = { eq: ' ', del: '-', add: '+' };

  // A unified diff text ("--- a/name", "+++ b/name", "@@ -1,3 +1,4 @@") that the diff viewer of files-01 can render.
  function unified(ops, names, context) {
    const out = ['--- a/' + names.a, '+++ b/' + names.b];
    hunks(ops, context).forEach((hunk) => {
      const aOps = hunk.filter((o) => o.type !== 'add');
      const bOps = hunk.filter((o) => o.type !== 'del');
      const aStart = aOps.length ? aOps[0].a : 0;
      const bStart = bOps.length ? bOps[0].b : 0;
      out.push('@@ -' + aStart + ',' + aOps.length + ' +' + bStart + ',' + bOps.length + ' @@');
      hunk.forEach((o) => out.push(MARK[o.type] + o.text));
    });
    return out.join('\n') + '\n';
  }

  Fam.lib.files = Fam.lib.files || {};
  Fam.lib.files.diff = Object.freeze({ lines, hunks, unified, splitLines, DEFAULT_CONTEXT, MAX_DIFF_CELLS });
}(window.Fam = window.Fam || {}));
