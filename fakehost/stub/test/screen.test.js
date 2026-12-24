'use strict';
const assert = require('node:assert/strict');
const { test } = require('node:test');
const { createScreen, wrap } = require('../src/screen');
const { createInput } = require('../src/tui');

const SIZE = { columns: 60, rows: 24 };
const RULE = '─'.repeat(SIZE.columns);
const UP = '\x1b[A';
const ESC = '\x1b';
const SHIFT_TAB = '\x1b[Z';

/** A terminal without a process: input machine and screen together, as attach.js joins them. */
function terminal({ prompts = ['one', 'two\nmore', 'three'], isWorking = false, dialog = null } = {}) {
  const screen = createScreen({ ui: { mode: 'default', prompts } });
  const log = { events: [], sent: [], rewinds: [], modes: [] };
  const input = createInput({
    getDialog: () => dialog,
    emit: (event) => log.events.push(event),
    submit: (text) => log.sent.push(text),
    answer: () => {},
    screen: {
      isOpen: screen.isOpen,
      key(bytes, draft) {
        const did = screen.key(bytes, { draft, isWorking });
        if (did?.rewind) log.rewinds.push(did.rewind);
        if (did?.mode) log.modes.push(did.mode);
        return did;
      },
    },
  });
  /** Each key on its own; a lone Esc needs the flush that attach.js does by a timer. */
  const press = (...keys) => keys.forEach((k) => {
    input.write(Buffer.from(k));
    input.flush();
  });
  const rows = (extra = {}) => screen.render({ ...SIZE, conversation: ['done'], dialog, draft: input.draft(), isWorking, ...extra });
  return { press, rows, log, input };
}

test('an idle session shows the message box between two whole rules and its mode below', () => {
  assert.deepEqual(terminal().rows(), ['  done', RULE, '❯ ', RULE, '  ⏸ manual mode on']);
  assert.match(terminal({ isWorking: true }).rows().at(-1), /manual mode on · esc to interrupt$/);
});

test('typed and pasted text stands in the box until Enter or Ctrl+U', () => {
  const t = terminal();
  t.press('\x1b[200~a b\nc\x1b[201~');
  assert.deepEqual(t.rows().slice(1, 5), [RULE, '❯ a b', '  c', RULE]);
  t.press('\x15');
  assert.equal(t.rows()[2], '❯ ');
  assert.deepEqual(t.log.events.map((e) => e.k), ['paste-begin', 'paste-end', 'clear']);
  t.press('x', '\x15y', '\r');
  assert.deepEqual(t.log.sent, ['y']);
});

test('a draft that is too tall is one mark, and the screen never has more rows than the terminal', () => {
  const t = terminal();
  t.press(`\x1b[200~${'line\n'.repeat(30)}\x1b[201~`);
  assert.equal(t.rows().find((r) => r.startsWith('❯')), '❯ [Pasted text #1 +31 lines]');
  assert.equal(terminal().rows({ conversation: Array(100).fill('row') }).length, SIZE.rows);
  assert.equal(terminal().rows({ rows: 3 }).length, 3);
});

test('rows are cut by the width they are drawn with', () => {
  assert.deepEqual(wrap('abcde', 2), ['ab', 'cd', 'e']);
  assert.deepEqual(wrap('漢字か', 4), ['漢字', 'か']);
  assert.deepEqual(wrap('🚀a\n', 2), ['🚀', 'a', '']);
  assert.deepEqual(wrap('', 5), ['']);
});

test('Shift+Tab walks the recorded cycle', () => {
  const t = terminal();
  const footers = [1, 2, 3].map(() => {
    t.press(SHIFT_TAB);
    return t.rows().at(-1).trim();
  });
  assert.deepEqual(footers, ['⏵⏵ accept edits on', '⏸ plan mode on', '⏸ manual mode on']);
  assert.deepEqual(t.log.modes, ['acceptEdits', 'plan', 'default']);
});

test('Esc twice clears a draft, and opens Rewind only when there is none', () => {
  const t = terminal();
  t.press('x', ESC, ESC);
  assert.equal(t.rows()[2], '❯ ');
  t.press(ESC, 'y', ESC);
  assert.equal(t.rows()[2], '❯ y', 'a key between the two ends the pair');
  t.press('\x15', ESC, '\x1b[200~z\x1b[201~', ESC);
  assert.equal(t.rows()[2], '❯ z', 'so does a paste');
  t.press('\x15', ESC, ESC);
  assert.deepEqual(t.rows(), ['  done', '  Rewind', '  Restore the code and/or conversation to the point before…', '    one', '    two', '    three', '  ❯ (current)',
    '  ↑/↓ to navigate · enter to continue · esc to cancel']);
});

test('Rewind asks what to restore, tells the session, and puts the prompt back into the box', () => {
  const t = terminal();
  t.press(ESC, ESC, UP, UP, '\r');
  assert.deepEqual(t.rows().slice(1), ['  Rewind', '  Restore to the point before you sent this message:', '  │ two', '  │ more', '  │ (11s ago)',
    '  ❯ 1. Restore code and conversation', '    2. Restore conversation', '    3. Restore code', '    4. Never mind', '  enter to confirm · esc to go back']);
  t.press('2');
  assert.deepEqual(t.log.rewinds, [{ index: 1, scope: 'conversation' }]);
  assert.deepEqual(t.rows().slice(1, 5), [RULE, '❯ two', '  more', RULE]);
  assert.deepEqual(t.log.sent, []);
});

test('Rewind can be left at every step without a change', () => {
  for (const keys of [[ESC], ['\r'], [UP, '\r', ESC, ESC], [UP, '\r', '4']]) {
    const t = terminal();
    t.press(ESC, ESC, ...keys);
    assert.equal(t.rows()[2], '❯ ', JSON.stringify(keys));
    assert.deepEqual([t.log.rewinds, t.log.sent], [[], []]);
  }
});

test('no key of the Rewind dialog reaches the message box, and Esc does not open it while the session works', () => {
  const t = terminal();
  t.press(ESC, ESC, 'abc', '9', '\x1b[200~pasted\x1b[201~', ESC);
  assert.equal(t.rows()[2], '❯ ');
  const working = terminal({ isWorking: true });
  working.press(ESC, ESC);
  assert.equal(working.rows()[2], '❯ ');
});

test('a dialog takes the place of the box, and its pointer never stands in the first column', () => {
  const dialogs = [
    { kind: 'permission', tool: 'Bash', input: { command: 'rm -rf x' } },
    { kind: 'plan', input: { plan: 'step 1\nstep 2' } },
    { kind: 'question', input: { questions: [{ question: 'Which?', options: [{ label: 'A' }, { label: 'B' }] }] } },
  ];
  for (const dialog of dialogs) {
    const rows = terminal({ dialog }).rows();
    assert.ok(rows.includes(' ❯ 1. ' + { permission: 'Yes', plan: 'Yes, proceed', question: 'A' }[dialog.kind]), dialog.kind);
    assert.ok(!rows.some((r) => r.startsWith('❯')), dialog.kind);
    assert.ok(rows.some((r) => r.includes('esc to cancel')), dialog.kind);
  }
});

const CHANGES = [{ path: 'src/app.js', text: 'Do you want to proceed?\n ❯ 1. Yes' }];
const PERMISSION = { kind: 'permission', tool: 'Bash', input: { command: 'ls' } };

const paneRows = (columns, dialog = null, changes = CHANGES) => createScreen({ ui: { mode: 'default', prompts: [], changes } })
  .render({ columns, rows: 20, conversation: ['done'], dialog, draft: '', isWorking: false });
const borderOf = (row) => [...row].indexOf('│');

test('the pane with the changed files opens from 110 columns, 40 wide there and at most 90', () => {
  assert.ok(paneRows(109).every((row) => !row.includes('│') && !row.includes('✕')), 'one column too few');
  assert.ok(paneRows(200, null, []).every((row) => !row.includes('│')), 'nothing was changed');
  for (const [columns, at] of [[110, 70], [200, 110], [500, 410]]) {
    const rows = paneRows(columns);
    assert.equal(rows.length, 20);
    assert.equal(borderOf(rows[0]), at, `${columns} columns`);
    assert.ok(rows[0].endsWith('✕') && rows[0].length === columns);
    assert.match(rows[1], /│ src\/app\.js$/);
  }
});

test('the pane ends above the rules of the message box, and beside a dialog it takes the whole height', () => {
  const box = paneRows(110);
  assert.deepEqual(box.slice(-4).map((row) => row.includes('│')), [false, false, false, false]);
  assert.equal(box.at(-3).slice(0, 1), '❯');
  assert.equal(box.at(-1).includes('manual mode'), true);
  assert.equal(box.at(-2), '─'.repeat(110));
  const dialog = paneRows(110, PERMISSION);
  assert.ok(dialog.every((row) => borderOf(row) === 70));
  assert.equal(dialog.at(-1).slice(0, 70), '─'.repeat(70), 'no rule of the dialog spans the screen');
});
