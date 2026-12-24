'use strict';
// What `claude attach` draws on a real terminal: the conversation, then the message box with its footer, or a dialog, or the
// Rewind dialog in place of the box. The shapes are the ones the phone's driver recognises (build/p7-terminal: PromptScreen.kt,
// RewindScreen.kt and FakeCli.kt, written from recordings of 2.1.348 and 2.1.357). Pure: state in, rows of text out, keys in,
// actions out. No Esc interrupt: a turn of the stub cannot be stopped from the terminal.
const RULE = '─';
const POINTER = '❯';
const CSI_UP = '\x1b[A';
const CSI_DOWN = '\x1b[B';
const CSI_SHIFT_TAB = '\x1b[Z';
const ESC = '\x1b';
const INDENT = '  ';
const CUT = '…';
const CURRENT = '(current)';
const MAX_QUOTE_ROWS = 3;
/** First code point drawn two columns wide; an estimate that is exact for CJK and emoji. */
const WIDE_FROM = 0x1100;
/** From the technical signs to the dingbats (`⏵ ─ ❯ ✕`): drawn one column wide, as the frame of the screen needs. */
const NARROW_FROM = 0x2300;
const NARROW_TO = 0x27bf;

/**
 * From this many columns the CLI opens a pane with the changed files beside the conversation after an edit (seen 2.1.348
 * and 2.1.357): `│` is its left border and `✕` ends the screen's first row. It is 40 columns wide at 110 and at most 90.
 * It stands beside a dialog, and above the rules of the message box, which span the screen.
 */
const PANE_FROM = 110;
const PANE_NARROWEST = 40;
const PANE_WIDEST = 90;
const BESIDE_PANE = 70;
const PANE_BORDER = '│';
const PANE_CLOSE = '✕';

/** The recorded cycle of Shift+Tab and the footer of each mode. */
const MODES = Object.freeze([
  { mode: 'default', footer: '⏸ manual mode on' },
  { mode: 'acceptEdits', footer: '⏵⏵ accept edits on' },
  { mode: 'plan', footer: '⏸ plan mode on' },
  { mode: 'bypassPermissions', footer: '⏵⏵ bypass permissions on' },
  { mode: 'auto', footer: '⏵⏵ auto mode on' },
]);
/** The modes of a session that was not given others: the first three of the cycle. */
const USUAL_MODES = Object.freeze(MODES.slice(0, 3).map((m) => m.mode));
/** The footers of `allowed`, in the order of the cycle. */
const modesOf = (allowed = USUAL_MODES) => MODES.filter((m) => allowed.includes(m.mode));
/** The choices of the Rewind dialog by number; `null` closes it. */
const REWIND_CHOICES = Object.freeze([
  { label: 'Restore code and conversation', scope: 'both' },
  { label: 'Restore conversation', scope: 'conversation' },
  { label: 'Restore code', scope: 'code' },
  { label: 'Never mind', scope: null },
]);

function widthOf(char) {
  const code = char.codePointAt(0);
  return code >= WIDE_FROM && !(code >= NARROW_FROM && code <= NARROW_TO) ? 2 : 1;
}

/** `text` filled with spaces to `columns`; it is already no wider. */
const padded = (text, columns) => text + ' '.repeat(Math.max(0, columns - [...text].reduce((n, c) => n + widthOf(c), 0)));

const paneWidthOf = (columns, changes) => (changes.length && columns >= PANE_FROM
  ? Math.min(PANE_WIDEST, Math.max(PANE_NARROWEST, columns - BESIDE_PANE))
  : 0);

/**
 * `rows` with the pane of `width` columns beside those before `until`. Its content is that of the files, which a reader of
 * the screen must never take for a dialog or a reply. O(rows x columns).
 */
function withPane(rows, { columns, width, until, changes }) {
  const side = columns - width;
  const lines = changes.flatMap((c) => [` ${c.path}`, ...wrap(c.text, width - 4).map((l) => ` +${l}`)]);
  const paneRow = (y) => (y === 0 ? PANE_CLOSE.padStart(width - 1) : wrap(lines[y - 1] ?? '', width - 1)[0]);
  return rows.map((row, y) => (y < until ? `${padded(row, side)}${PANE_BORDER}${paneRow(y)}` : row));
}

/** `text` cut into rows of at most `columns`; line breaks stay. O(characters). */
function wrap(text, columns) {
  const rows = [];
  for (const line of text.split('\n')) {
    let row = '';
    let used = 0;
    for (const char of line) {
      if (used + widthOf(char) > columns) {
        rows.push(row);
        row = '';
        used = 0;
      }
      row += char;
      used += widthOf(char);
    }
    rows.push(row);
  }
  return rows;
}

/** The first row of `text`, with a mark when something is missing. */
function firstRow(text, columns) {
  const rows = wrap(text.trim().split('\n', 1)[0], columns - CUT.length);
  return rows.length > 1 ? rows[0] + CUT : rows[0];
}

/** The draft beside the pointer; a draft that needs more than half of the screen is one short mark. */
function boxRows(draft, columns, rows) {
  const lines = wrap(draft, columns - INDENT.length);
  const shown = lines.length > rows / 2 ? [`[Pasted text #1 +${lines.length} lines]`] : lines;
  return shown.map((line, i) => (i === 0 ? `${POINTER} ${line}` : INDENT + line));
}

/** A permission, question or plan dialog: its pointer stands one column further right than the one of the message box. */
function dialogRows(dialog, columns) {
  const rule = RULE.repeat(columns);
  const options = (labels) => labels.map((label, i) => ` ${i === 0 ? POINTER : ' '} ${i + 1}. ${label}`);
  const body = {
    question: () => {
      const [first] = dialog.input.questions;
      return [` ${first.question}`, ...options(first.options.map((o) => o.label)), ' enter to select · esc to cancel'];
    },
    plan: () => [' Ready to code?', ...wrap(dialog.input.plan, columns - 1).map((l) => ` ${l}`), ...options(['Yes, proceed', 'No, keep planning']), ' esc to cancel'],
    permission: () => [` ${dialog.tool}`, ...wrap(JSON.stringify(dialog.input), columns - 1).map((l) => ` ${l}`), ' Do you want to proceed?', ...options(['Yes', 'No']), ' tab to amend · esc to cancel'],
  }[dialog.kind]();
  return [rule, ...body, rule];
}

/** The state of one attached terminal: `ui = {mode, modes, prompts}` comes from the session, the draft from the input machine. */
function createScreen({ ui }) {
  const modes = modesOf(ui.modes);
  let mode = Math.max(0, modes.findIndex((m) => m.mode === ui.mode));
  let prompts = [...ui.prompts];
  let changes = [...(ui.changes ?? [])];
  let view = 'box';
  let at = 0;
  let escapes = 0;

  const listRows = (columns, rows) => {
    const all = [...prompts, CURRENT];
    const room = Math.max(1, rows - 3); // the two titles and the footer
    const from = Math.max(0, Math.min(at - Math.floor(room / 2), all.length - room));
    const shown = all.slice(from, from + room).map((p, i) => `  ${from + i === at ? POINTER : ' '} ${firstRow(p, columns - 4)}`);
    return ['  Rewind', '  Restore the code and/or conversation to the point before…', ...shown, '  ↑/↓ to navigate · enter to continue · esc to cancel'];
  };
  const confirmRows = (columns) => {
    const quote = wrap(prompts[at].trim(), columns - 5);
    const kept = quote.slice(0, MAX_QUOTE_ROWS);
    if (quote.length > kept.length) kept[kept.length - 1] += CUT;
    return ['  Rewind', '  Restore to the point before you sent this message:', ...kept.map((q) => `  │ ${q}`), '  │ (11s ago)',
      ...REWIND_CHOICES.map((c, i) => `  ${i === 0 ? POINTER : ' '} ${i + 1}. ${c.label}`), '  enter to confirm · esc to go back'];
  };

  function choose(number) {
    const choice = REWIND_CHOICES[number - 1];
    if (!choice) return {};
    view = 'box';
    return choice.scope ? { rewind: { index: at, scope: choice.scope }, draft: prompts[at] } : {};
  }

  /** A key while the Rewind dialog is open; every key belongs to it. */
  function inRewind(bytes) {
    if (bytes === ESC) view = view === 'confirm' ? 'list' : 'box';
    else if (view === 'confirm') return bytes === '\r' ? choose(1) : /^[1-9]$/.test(bytes) ? choose(Number(bytes)) : {};
    else if (bytes === CSI_UP) at = Math.max(0, at - 1);
    else if (bytes === CSI_DOWN) at = Math.min(prompts.length, at + 1);
    else if (bytes === '\r') view = at === prompts.length ? 'box' : 'confirm';
    return {};
  }

  /** Esc twice: clears a draft, or opens the Rewind dialog when there is none. */
  function escape(draft, isWorking) {
    escapes = isWorking ? 0 : escapes + 1;
    if (escapes < 2) return {};
    escapes = 0;
    if (draft) return { draft: '' };
    view = 'list';
    at = prompts.length;
    return {};
  }

  return {
    /** True while the Rewind dialog takes the keys. */
    isOpen: () => view !== 'box',
    /**
     * One key as the bytes of the terminal. Resolves what it did: `null` when the key is not the screen's, otherwise an object
     * with any of `mode` (the new one), `rewind` ({index, scope}) and `draft` (what the message box holds now).
     */
    key(bytes, { draft, isWorking }) {
      if (view !== 'box') return inRewind(bytes);
      if (bytes === ESC) return escape(draft, isWorking);
      escapes = 0;
      if (bytes !== CSI_SHIFT_TAB) return null;
      mode = (mode + 1) % modes.length;
      return { mode: modes[mode].mode };
    },
    /** The prompts of the session changed. */
    setPrompts(next) {
      prompts = [...next];
      at = Math.min(at, prompts.length);
    },
    /** The session wrote more files. */
    setChanges(next) {
      changes = [...next];
    },
    /** The whole screen as at most `rows` rows. */
    render({ columns, rows, conversation, dialog, draft, isWorking }) {
      const rule = RULE.repeat(columns);
      const footer = INDENT + modes[mode].footer + (isWorking ? ' · esc to interrupt' : '');
      const views = { box: () => [rule, ...boxRows(draft, columns, rows), rule, footer], list: () => listRows(columns, rows), confirm: () => confirmRows(columns) };
      const width = view === 'box' ? paneWidthOf(columns, changes) : 0;
      const side = columns - width;
      const bottom = (dialog ? dialogRows(dialog, side) : views[view]()).slice(-rows);
      const room = rows - bottom.length;
      const above = room > 0 ? conversation.flatMap((text) => wrap(text, side - INDENT.length)).slice(-room).map((l) => INDENT + l) : [];
      if (!width) return [...above, ...bottom];
      const all = [...Array(room - above.length).fill(''), ...above, ...bottom];
      // The rules of the message box span the screen, so the pane ends above them; a dialog leaves it its whole height.
      return withPane(all, { columns, width, until: dialog ? rows : room, changes });
    },
  };
}

module.exports = { createScreen, MODES, USUAL_MODES, modesOf, REWIND_CHOICES, wrap };
