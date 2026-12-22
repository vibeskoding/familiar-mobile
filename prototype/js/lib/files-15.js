(function (Fam) {
  'use strict';
  // files-15 (owner b14-preview): pure text-editing helpers for the text editor SC-32: undo history, line endings,
  // find and replace. No DOM. Exposes Fam.lib.files.editing.
  const HISTORY_LIMIT = 200;
  const EOL = Object.freeze({ LF: '\n', CRLF: '\r\n', CR: '\r' });
  const REGEX_SPECIALS = /[.*+?^${}()|[\]\\]/g;

  // Undo/redo stack of editor states {text, start, end}. push(state, merge) drops the redo branch and the oldest state beyond the
  // limit. O(1) per operation.
  function createHistory(initial, limit) {
    const max = limit || HISTORY_LIMIT;
    let states = [initial];
    let at = 0;
    return {
      // merge = true folds the state into the current step (a run of typed characters is one undo step).
      push(state, merge) {
        if (merge || state.text === states[at].text) { states[at] = state; return; }
        states = states.slice(Math.max(0, at + 1 - max + 1), at + 1).concat([state]);
        at = states.length - 1;
      },
      undo() { if (at > 0) at -= 1; return states[at]; },
      redo() { if (at < states.length - 1) at += 1; return states[at]; },
      canUndo: () => at > 0,
      canRedo: () => at < states.length - 1,
    };
  }

  // The line ending of a text: {eol: the string to write back, label: 'LF' | 'CRLF' | 'CR' | 'Mixed'}; a mixed file is
  // written back with its most frequent ending. O(n).
  function detectEol(text) {
    const crlf = (text.match(/\r\n/g) || []).length;
    const lf = (text.match(/\n/g) || []).length - crlf;
    const cr = (text.match(/\r/g) || []).length - crlf;
    const kinds = [['LF', lf], ['CRLF', crlf], ['CR', cr]].filter((k) => k[1] > 0).sort((a, b) => b[1] - a[1]);
    if (!kinds.length) return { eol: EOL.LF, label: 'LF' };
    return { eol: EOL[kinds[0][0]], label: kinds.length > 1 ? 'Mixed' : kinds[0][0] };
  }

  const normalise = (text) => text.replace(/\r\n|\r/g, '\n');
  const restoreEol = (text, eol) => (eol === EOL.LF ? text : text.replace(/\n/g, eol));

  function matcher(query, matchCase) {
    return new RegExp(query.replace(REGEX_SPECIALS, '\\$&'), matchCase ? 'gu' : 'giu');
  }

  // Start indexes of every non-overlapping match. O(n).
  function findAll(text, query, matchCase) {
    if (!query) return [];
    return Array.from(text.matchAll(matcher(query, matchCase)), (m) => m.index);
  }

  // -> {text, count}. The replacement is literal ("$1" stays "$1").
  function replaceAll(text, query, replacement, matchCase) {
    if (!query) return { text, count: 0 };
    let count = 0;
    const out = text.replace(matcher(query, matchCase), () => { count += 1; return replacement; });
    return { text: out, count };
  }

  const lineOfIndex = (text, index) => {
    let line = 0;
    for (let i = text.indexOf('\n'); i >= 0 && i < index; i = text.indexOf('\n', i + 1)) line += 1;
    return line;
  };

  // Distinct 0-based line numbers of ascending indexes in one pass. O(n + m), unlike m calls of lineOfIndex.
  function linesOfIndexes(text, indexes) {
    const out = [];
    let line = 0;
    let pos = 0;
    indexes.forEach((index) => {
      for (let nl = text.indexOf('\n', pos); nl >= 0 && nl < index; nl = text.indexOf('\n', pos)) { line += 1; pos = nl + 1; }
      if (out[out.length - 1] !== line) out.push(line);
    });
    return out;
  }

  Fam.lib.files = Fam.lib.files || {};
  Fam.lib.files.editing = Object.freeze({ createHistory, detectEol, normalise, restoreEol, findAll, replaceAll, lineOfIndex, linesOfIndexes, HISTORY_LIMIT });
}(window.Fam = window.Fam || {}));
