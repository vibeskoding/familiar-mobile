// Node check for the pure parts of the four chat features of 2026-12-22 (run: node prototype/tools/chat-features-check.js).
//   chat-20 tables: toMarkdown, toTsv, summary    chat-19 stickyTurn: pick    chat-18 sideQuestion: parse, answerFor
//   chat-15 bookmarks: firstLine
// Positive and negative cases, limits +/- 1, empty, Unicode, pipes. The DOM behaviour is covered by checks/chat-features.js.
const assert = require('assert');
const path = require('path');
global.window = global;
global.Fam = undefined;
const lib = (name) => path.join(__dirname, '../js/lib/' + name);
require(path.join(__dirname, '../js/core/kernel.js'));
const Fam = window.Fam;
Fam.data = { base: 0, extend() {} };
Fam.store = { get: () => undefined, set() {} };
['chat-15.js', 'chat-18.js', 'chat-19.js', 'chat-20.js'].forEach((f) => require(lib(f)));
const { tables, stickyTurn, sideQuestion, bookmarks } = Fam.lib.chat;
let cases = 0;
const eq = (actual, want, label) => { cases += 1; assert.deepStrictEqual(actual, want, label); };

// ---- tables.toMarkdown / toTsv / summary ----------------------------------------------------------------------------------------
const block = { t: 'table', align: ['left', 'right', 'center', ''], head: ['A', 'B', 'C', 'D'], rows: [['x | y', '1', '', 'tab\there'], ['only one'], ['\u65e5\u672c', '\ud83d\ude00', 'line\nbreak', 'z']] };
eq(tables.MAX_ROWS, 50, 'row cap');
eq(tables.toMarkdown(block).split('\n'), [
  '| A | B | C | D |', '| :--- | ---: | :---: | --- |', '| x \\| y | 1 |  | tab\there |', '| only one |', '| \u65e5\u672c | \ud83d\ude00 | line break | z |', '',
], 'markdown: alignment row, escaped pipe, a short row stays short, newline flattened');
eq(tables.toTsv(block, (t) => t).split('\n'), ['A\tB\tC\tD', 'x | y\t1\t\ttab here', 'only one', '\u65e5\u672c\t\ud83d\ude00\tline break\tz', ''], 'tsv: tabs and newlines in cells become a space, a short row stays short');
eq(tables.toTsv(block, (t) => t.toUpperCase()).split('\n')[1].split('\t')[0], 'X | Y', 'tsv uses the plain-text function');
eq(tables.toMarkdown({ align: [], head: ['h'], rows: [] }), '| h |\n| --- |\n', 'header only');
eq(tables.toMarkdown({ align: [], head: ['h'], rows: [['kept', 'cut']] }), '| h |\n| --- |\n| kept |\n', 'cells past the header are dropped');
const wide = { align: [], head: Array(1000).fill('h'), rows: Array(1000).fill(['x']) };
eq([tables.toMarkdown(wide).length, tables.toTsv(wide).length].map((length) => length < 20000), [true, true], 'a wide header over short rows costs the cells that exist, not rows x columns');
eq(tables.summary({ head: ['a'], rows: [] }), '1 column, 0 rows', 'summary singular and zero');
eq(tables.summary({ head: ['a', 'b'], rows: [[1]] }), '2 columns, 1 row', 'summary plural and singular');

// ---- stickyTurn.pick: the last top that lies above the line (1 px tolerance) --------------------------------------------------------
const pick = (tops, line) => stickyTurn.pick(tops.length, (i) => tops[i], line);
eq(pick([], 0), -1, 'no prompts');
eq(pick([10, 500, 900], 0), -1, 'none passed the edge');
eq(pick([-50, 500, 900], 0), 0, 'first passed');
eq(pick([-900, -300, 200], 0), 1, 'last of the passed ones');
eq(pick([-900, -300, -2], 0), 2, 'all passed');
eq(pick([-1], 0), -1, 'exactly one pixel above is still in view (tolerance)');
eq(pick([-1.01], 0), 0, 'just past the tolerance');
eq(pick([0], 0), -1, 'on the edge is in view');
eq(pick([-5, 0, 40], 40), 1, 'the line moves with the inset');

// ---- sideQuestion.parse ----------------------------------------------------------------------------------------------------------------
const parse = sideQuestion.parse;
eq(parse('/btw hello there'), { question: 'hello there' }, 'with a question');
eq(parse('/btw'), { question: '' }, 'bare command reopens the last exchange');
eq(parse('  /BTW   spaced  '), { question: 'spaced' }, 'case and spaces');
eq(parse('/btw line one\nline two'), { question: 'line one\nline two' }, 'multi-line question');
eq(parse('/btwx hello'), null, 'a longer command word is not /btw');
eq(parse('btw hello'), null, 'no slash');
eq(parse('say /btw hello'), null, 'must start the text');
eq(parse(''), null, 'empty');
eq(parse(null), null, 'null');
eq(sideQuestion.MAX_CHARS, undefined, 'no question length limit (DEC-150)');
eq(sideQuestion.SHOWN_EARLIER, 5, 'earlier questions shown');
eq(sideQuestion.KEEP, undefined, 'no retention cap (DEC-150)');

// ---- sideQuestion.answerFor: only from transcript entries ------------------------------------------------------------------------------
const log = [
  { type: 'user', text: 'Fix the flaky test' }, { type: 'tool', tool: 'Read', input: { path: 'src/a.ts' } },
  { type: 'tool', tool: 'Edit', input: { path: 'src/b.ts' } }, { type: 'tool', tool: 'Bash', input: { command: 'npm test' } },
  { type: 'assistant', text: 'Done.\nMore detail' }, { type: 'assistant', error: true, text: 'API error' },
];
eq(sideQuestion.answerFor('which file did you change?', log), 'The last file touched in this session was `src/b.ts`.\n\nBefore that: `src/a.ts`.', 'file intent');
eq(sideQuestion.answerFor('what command ran last', log), 'The last command was `npm test`.', 'command intent');
eq(sideQuestion.answerFor('which tools did you use', log).split('\n').slice(0, 4), ['This session used these tools:', '', '| Tool | Calls |', '|:--|--:|'], 'tools intent is a table');
eq(sideQuestion.answerFor('summarise', log).split('\n')[2], '- You asked: Fix the flaky test', 'summary intent');
eq(sideQuestion.answerFor('summarise', log).split('\n').pop(), '- Latest reply: Done.', 'the latest reply skips error entries');
eq(sideQuestion.answerFor('which file?', []), 'No file has been read or changed in this session yet.', 'file intent without files');
eq(sideQuestion.answerFor('which command?', []), 'No command has run in this session yet.', 'command intent without commands');
eq(sideQuestion.answerFor('which tools?', []), 'No tool has run in this session yet, so there is nothing to count.', 'tools intent without tools');
eq(sideQuestion.answerFor('anything', undefined).split('\n')[0], 'So far in this session:', 'no transcript at all');
eq(sideQuestion.answerFor('which command?', [{ type: 'tool', tool: 'Bash', input: { command: 'echo `x`' } }]), "The last command was `echo 'x'`.", 'backticks inside a code span are neutralised');

// ---- bookmarks.firstLine ---------------------------------------------------------------------------------------------------------------
eq(bookmarks.firstLine('\n\n  ## Title here\nmore'), 'Title here', 'skips blanks and heading marks');
eq(bookmarks.firstLine(''), '', 'empty');
eq(bookmarks.firstLine(null), '', 'null');
eq(bookmarks.firstLine('x'.repeat(121)).length <= 121, true, 'long lines are shortened');

console.log('chat-features-check ok: ' + cases + ' cases');
