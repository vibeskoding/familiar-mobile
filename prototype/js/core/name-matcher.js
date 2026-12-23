/*
 * name-matcher: finds many known names in a text at once (Aho-Corasick over the reversed names). Pure: no DOM, no store.
 *
 *   Fam.nameMatcher(names, {separated, never}) -> {endsOf(text, ok) -> Int32Array}
 *       separated: any run of spaces, line breaks, "_" or "-" stands for any other, between the parts of a name
 *       never:     characters after which `ok` is false whatever else the text holds (the end of a name is not there)
 *       endsOf:    for each index, the end of the longest name that starts there and that ok(text, start, end) takes, or -1
 *   Fam.nameMatcher.fold(character) -> the one form of all characters a case-insensitive Unicode pattern holds equal
 *
 * Time: building O(total length of the names); endsOf O(length of the text), plus one step for each shorter name at a
 * start that only the text itself can refuse (with separated names: a "_" follows). Space O(length + total length).
 */
(function (Fam) {
  'use strict';

  const SEPARATOR = /^[\s_-]$/u;
  const GAP = ' ';
  const SYNTAX = /[.*+?^${}()|[\]\\/]/g;
  // Letters a case-insensitive pattern holds equal although no case mapping joins them.
  const folds = new Map([['\u1FD3', '\u0390'], ['\u1FE3', '\u03B0'], ['\uFB06', '\uFB05']]);

  const sameIgnoringCase = (pattern, text) => new RegExp('^' + pattern.replace(SYNTAX, '\\$&') + '$', 'iu').test(text);

  function fold(character) {
    let found = folds.get(character);
    if (found === undefined) {
      found = [character.toUpperCase().toLowerCase(), character.toLowerCase()].find((each) => each !== character
        && String.fromCodePoint(each.codePointAt(0)) === each && sameIgnoringCase(each, character)) || character;
      folds.set(character, found);
    }
    return found;
  }

  // The folded characters of `text` with the range of each; with `separated`, a run of separators is one GAP.
  function symbolsOf(text, separated) {
    const symbols = [];
    const starts = new Int32Array(text.length);
    const ends = new Int32Array(text.length);
    for (let i = 0; i < text.length;) {
      const character = String.fromCodePoint(text.codePointAt(i));
      const symbol = separated && SEPARATOR.test(character) ? GAP : fold(character);
      if (!(separated && symbol === GAP && symbols[symbols.length - 1] === GAP)) {
        starts[symbols.length] = i;
        symbols.push(symbol);
      }
      i += character.length;
      ends[symbols.length - 1] = i;
    }
    return { symbols, starts, ends };
  }

  const trieNode = (depth) => ({ next: new Map(), depth, fail: null, name: null, out: null, shorter: null });

  // The trie of the names read backwards, so that what ends a match in the automaton starts it in the text.
  function trieOf(names, separated) {
    const root = trieNode(0);
    names.forEach((name) => {
      const { symbols } = symbolsOf(name, separated);
      let from = 0;
      let to = symbols.length;
      if (separated) {
        while (symbols[from] === GAP) from += 1;
        while (to > from && symbols[to - 1] === GAP) to -= 1;
      }
      let node = root;
      for (let k = to - 1; k >= from; k -= 1) {
        let child = node.next.get(symbols[k]);
        if (!child) {
          child = trieNode(node.depth + 1);
          node.next.set(symbols[k], child);
        }
        node = child;
      }
      if (node !== root) node.name = symbols.slice(from, to);
    });
    return root;
  }

  // The node for `symbol` after `node`, over the fail links.
  function step(root, node, symbol) {
    let at = node;
    while (at !== root && !at.next.has(symbol)) at = at.fail;
    return at.next.get(symbol) || root;
  }

  // Fail links breadth first. `out` is the longest name that starts where a node's string starts; `shorter` is the next
  // name to try when `ok` refuses this one, past those that are followed by a character of `never`.
  function link(root, never) {
    const queue = [root];
    for (let head = 0; head < queue.length; head += 1) {
      const node = queue[head];
      node.next.forEach((child, symbol) => {
        child.fail = node === root ? root : step(root, node.fail, symbol);
        child.out = child.name ? child : child.fail.out;
        const next = child.fail.out;
        if (child.name && next) child.shorter = never && never.test(child.name[next.depth]) ? next.shorter : next;
        queue.push(child);
      });
    }
  }

  Fam.nameMatcher = function (names, options) {
    const { separated = false, never = null } = options || {};
    const root = trieOf(names, separated);
    link(root, never);
    function endsOf(text, ok) {
      const found = new Int32Array(text.length).fill(-1);
      if (!root.next.size) return found;
      const { symbols, starts, ends } = symbolsOf(text, separated);
      let node = root;
      for (let k = symbols.length - 1; k >= 0; k -= 1) {
        node = step(root, node, symbols[k]);
        for (let each = node.out; each; each = each.shorter) {
          const end = ends[k + each.depth - 1];
          if (!ok || ok(text, starts[k], end)) {
            found[starts[k]] = end;
            break;
          }
        }
      }
      return found;
    }
    return Object.freeze({ endsOf });
  };
  Fam.nameMatcher.fold = fold;
}(window.Fam = window.Fam || {}));
