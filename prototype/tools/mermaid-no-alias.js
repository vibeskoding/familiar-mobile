#!/usr/bin/env node
'use strict';
// Familiar's patch to the vendored Mermaid (12.4.1, MIT): its YAML loader refuses every alias (`*name`).
// The loader reads the front matter of a diagram and the data in `@{ ... }`, and follows aliases: some 25 lines that name each other stand for
// 2^25 values, which Mermaid copies, merges and prints, and the page hangs. No check of the text holds, because Mermaid rewrites a source before
// it reads it (a removed directive can join `@` to `{`). So the one function of the loader that reads an alias (js-yaml `readAlias`) throws: the
// diagram shows the error and its source. An anchor (`&name`) that nothing follows is harmless and stays. The same rule as familiar-vscode.
//
// patch(library) applies the edit to the pristine dist/mermaid.min.js; it fails unless the library has exactly one alias reader of the expected
// form, so a new Mermaid version stops here instead of shipping without it. Run by gen-reply-vendor.js; alone:
//   node prototype/tools/mermaid-no-alias.js <mermaid.min.js>

const REFUSAL = 'YAML aliases (*name) are not supported in a diagram';
const MARK = '/*familiar-no-alias*/';
/** The start of `readAlias` in the minified library, up to its test for `*` (42): `$1` is kept, and what follows is never reached. */
const READ_ALIAS = /(function [\w$]+\(([\w$]+)\)\{let ([\w$]+)=\2\.input\.charCodeAt\(\2\.position\);if\(\3!==42\)return!1;)(?=[^}]{0,600}?unidentified alias)/g;
/** The words of that function's own error: one alias reader in the whole library. */
const READER_WORDS = 'unidentified alias';

/** O(length). */
function patch(library) {
  if (library.includes(MARK)) throw new Error('mermaid-no-alias: the library is already patched');
  const readers = (library.match(READ_ALIAS) || []).length;
  const words = library.split(READER_WORDS).length - 1;
  if (readers !== 1 || words !== 1) throw new Error('mermaid-no-alias: expected one alias reader, found ' + readers + ' (its error text ' + words + ' times)');
  return library.replace(READ_ALIAS, '$1' + MARK + 'throw new Error(' + JSON.stringify(REFUSAL) + ');');
}

module.exports = { patch, MARK, REFUSAL };

if (require.main === module) {
  const fs = require('fs');
  const file = process.argv[2];
  if (!file) throw new Error('usage: node mermaid-no-alias.js <mermaid.min.js>');
  fs.writeFileSync(file, patch(fs.readFileSync(file, 'utf8')));
}
