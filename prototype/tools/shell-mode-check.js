// Node check for the pure parts of the composer's shell mode (run: node prototype/tools/shell-mode-check.js).
//   system-16 shellMode: entryFor, stripLead, lineCount, pasteWarning, parseInput, parseOutput, isRecord, inputRecord, outputRecord, outputFor
// Positive and negative cases, empty, Unicode, bidi and escapes, look-alike records. The DOM behaviour is covered by checks/shell-mode.js.
const assert = require('assert');
const path = require('path');
global.window = global;
global.Fam = undefined;
require(path.join(__dirname, '../js/core/kernel.js'));
const Fam = window.Fam;
Fam.data = { base: 0, extend() {} };
Fam.store = { get: () => undefined, set() {} };
Fam.lib.chat = {};
require(path.join(__dirname, '../js/lib/system-16.js'));
const sh = Fam.lib.system.shellMode;
let cases = 0;
const eq = (actual, want, label) => { cases += 1; assert.deepStrictEqual(actual, want, label); };

// ---- entryFor: only an EMPTY box before the input, and only typing "!" itself or a paste that starts with "!" ----------------------------
eq(sh.entryFor('', '!', 'insertText', '!'), 'type', 'typing ! in an empty box');
eq(sh.entryFor('', '!ls', 'insertFromPaste', null), 'paste', 'pasting !ls in an empty box');
eq(sh.entryFor('', '!a\nb', 'insertFromPaste', null), 'paste', 'a multi-line paste');
eq(sh.entryFor('', '!ls', 'insertFromDrop', null), 'paste', 'a drop counts as a paste');
eq(sh.entryFor('x', 'x!', 'insertText', '!'), null, 'typing ! after text');
eq(sh.entryFor('x', '!x', 'insertText', '!'), null, 'typing ! before text is not an entry (box was not empty)');
eq(sh.entryFor('', 'a', 'insertText', 'a'), null, 'typing another character');
eq(sh.entryFor('', '!ls', 'insertText', '!ls'), null, 'a keyboard that commits a whole word is not the typed "!"');
eq(sh.entryFor('', ' !ls', 'insertFromPaste', null), null, 'a paste with a leading space is not a leading "!"');
eq(sh.entryFor('', '', 'insertText', ''), null, 'empty after');
eq(sh.entryFor('', '!', 'deleteContentBackward', null), null, 'a deletion never enters');
eq(sh.entryFor('', '!', 'insertText', null), null, 'no data');

// ---- strip and line count -------------------------------------------------------------------------------------------------------------
eq(sh.stripLead('!ls'), 'ls', 'one leading !');
eq(sh.stripLead('!!ls'), '!ls', 'only one');
eq(sh.stripLead('ls'), 'ls', 'none');
eq(sh.stripLead(''), '', 'empty');
eq([sh.lineCount(''), sh.lineCount('a'), sh.lineCount('a\nb'), sh.lineCount('a\n')], [1, 1, 2, 2], 'line counts');

// ---- pasteWarning: more than one line only; a trailing newline is not a line --------------------------------------------------------------
eq(sh.pasteWarning('ls', 'Studio'), '', 'one line');
eq(sh.pasteWarning('ls\n', 'Studio'), '', 'one line and a trailing newline');
eq(sh.pasteWarning('a\nb', 'Studio'), 'These 2 lines run as a shell command on Studio. Check them before you send.', 'two lines');
eq(sh.pasteWarning('a\n\nb', 'Build box'), 'These 3 lines run as a shell command on Build box. Check them before you send.', 'a blank line counts');
eq(sh.pasteWarning('', 'Studio'), '', 'empty');
eq(sh.queuedNote(true), 'Runs when the turn ends', 'queued note while working');
eq(sh.queuedNote(false), '', 'no note when idle');

// ---- the recorded shape: strict ---------------------------------------------------------------------------------------------------------
eq(sh.parseInput('<bash-input>ls -la</bash-input>'), 'ls -la', 'an input record');
eq(sh.parseInput('<bash-input></bash-input>'), '', 'an empty command is still a record');
eq(sh.parseInput('<bash-input>a\nb</bash-input>'), 'a\nb', 'multi-line');
eq(sh.parseInput('<bash-input>echo \u202Eevil \u001b[31m</bash-input>'), 'echo \u202Eevil \u001b[31m', 'bidi and escape stay in the text (made visible by the renderer)');
eq(sh.parseInput('<bash-input>caf\u00e9 \ud83d\ude00</bash-input>'), 'caf\u00e9 \ud83d\ude00', 'Unicode');
eq(sh.parseInput('run <bash-input>ls</bash-input>'), null, 'mid-string prefix');
eq(sh.parseInput('<bash-input>ls</bash-input> now'), null, 'mid-string suffix');
eq(sh.parseInput('<bash-input>ls'), null, 'missing closing tag');
eq(sh.parseInput('ls</bash-input>'), null, 'missing opening tag');
eq(sh.parseInput('<bash-input>a</bash-input><bash-input>b</bash-input>'), null, 'two elements');
eq(sh.parseInput('<bash-input>a<bash-input>b</bash-input>'), null, 'nested opening tag');
eq(sh.parseInput(' <bash-input>ls</bash-input>'), null, 'leading space');
eq(sh.parseInput('<BASH-INPUT>ls</BASH-INPUT>'), null, 'case matters');
eq(sh.parseInput(''), null, 'empty text');
eq(sh.parseOutput('<bash-stdout>a</bash-stdout><bash-stderr>b</bash-stderr>'), { stdout: 'a', stderr: 'b' }, 'an output record');
eq(sh.parseOutput('<bash-stdout></bash-stdout><bash-stderr></bash-stderr>'), { stdout: '', stderr: '' }, 'both tags, both empty');
eq(sh.parseOutput('<bash-stdout>a\nb</bash-stdout><bash-stderr>\u001b[1mx</bash-stderr>'), { stdout: 'a\nb', stderr: '\u001b[1mx' }, 'multi-line and escapes');
eq(sh.parseOutput('<bash-stdout>a</bash-stdout>'), null, 'stderr element missing');
eq(sh.parseOutput('<bash-stderr>b</bash-stderr><bash-stdout>a</bash-stdout>'), null, 'wrong order');
eq(sh.parseOutput('<bash-stdout>a</bash-stdout><bash-stderr>b'), null, 'missing closing tag');
eq(sh.parseOutput('x<bash-stdout>a</bash-stdout><bash-stderr>b</bash-stderr>'), null, 'mid-string');
eq(sh.parseOutput('<bash-stdout>a</bash-stdout> <bash-stderr>b</bash-stderr>'), null, 'text between the elements');
eq(sh.parseOutput('<bash-stdout>a<bash-stdout></bash-stdout><bash-stderr>b</bash-stderr>'), null, 'nested tag');
eq(sh.isRecord({ type: 'user', text: '<bash-input>ls</bash-input>' }), true, 'record: input');
eq(sh.isRecord({ type: 'user', text: '<bash-stdout></bash-stdout><bash-stderr></bash-stderr>' }), true, 'record: output');
eq(sh.isRecord({ type: 'assistant', text: '<bash-input>ls</bash-input>' }), false, 'an assistant message is never a record');
eq(sh.isRecord({ type: 'user', text: 'hello' }), false, 'a prompt');
eq(sh.isRecord(null), false, 'null');
eq(sh.parseInput(sh.inputRecord('echo hi')), 'echo hi', 'builder round trip: input');
eq(sh.parseOutput(sh.outputRecord('o', 'e')), { stdout: 'o', stderr: 'e' }, 'builder round trip: output');
eq(Object.keys(sh.parseOutput(sh.outputRecord('o', 'e'))).sort(), ['stderr', 'stdout'], 'no exit status in the output record');

// ---- the fake shell -----------------------------------------------------------------------------------------------------------------------
eq(sh.outputFor('echo hi there', '/x', 'dev'), { stdout: 'hi there', stderr: '' }, 'echo');
eq(sh.outputFor('echo "quoted"', '/x', 'dev').stdout, 'quoted', 'echo strips one pair of quotes');
eq(sh.outputFor('pwd', '/work/app', 'dev').stdout, '/work/app', 'pwd');
eq(sh.outputFor('seq 3', '/x', 'dev').stdout, '1\n2\n3', 'seq');
eq(sh.outputFor('seq 100000', '/x', 'dev').stdout.split('\n').length, 200, 'seq is capped at 200 lines');
eq(sh.outputFor('seq 0', '/x', 'dev').stdout.split('\n').length, 5, 'seq 0 falls back to the default (5)');
eq(sh.outputFor('nosuch x', '/x', 'dev'), { stdout: '', stderr: 'bash: nosuch: command not found' }, 'unknown command');
eq(sh.outputFor('npm test', '/x', 'dev').stderr.split('\n').length, 10, 'npm test has 10 stderr lines');
eq(sh.outputFor('', '/x', 'dev').stderr, 'bash: : command not found', 'empty command');
console.log('shell-mode-check ok: ' + cases + ' cases');
