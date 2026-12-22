/*
 * system-16: shell mode of the composer (owner requirement 2026-12-22, via familiar-vscode; SPEC SC-15 "Shell mode", DEC-149, US-174).
 * Exposes Fam.lib.system.shellMode. A leading "!" typed in an empty composer puts it in Shell state; the text then runs as a shell
 * command on the session's computer through the same send path as a message (same sanitiser, queued while a turn runs, refused while
 * the session waits on a card). The transcript shows the result as a user-initiated shell row, never as a tool call.
 *
 * Record shape (recorded by familiar-vscode on CLI 2.1.348, 2026-12-22): the command is a `type:"user"` record whose whole message content is
 * `<bash-input>cmd</bash-input>`; the output is a second `type:"user"` record whose whole content is
 * `<bash-stdout>...</bash-stdout><bash-stderr>...</bash-stderr>` (both tags always present, even when empty); an assistant reply that
 * comments on the output follows. No tool_use, no isMeta, NO exit status. In the prototype's store these are `{type:'user', text}` entries.
 * Strict: a message that only CONTAINS `<bash-input>` is plain text; a missing closing tag is plain text. Text inside the tags is shown with
 * control, escape and bidi characters made visible (Fam.text.safe), as in approvals. A command queued behind a running turn most likely shows as a
 * `queue-operation` record [UNVERIFIED]; the UI keeps "Runs when the turn ends" and keeps the queue in the app.
 *
 *   entryFor(before, after, inputType, data) -> 'type' | 'paste' | null     what an input event does to an empty box (pure)
 *   stripLead(text), lineCount(text), pasteWarning(text, computerName), queuedNote(working)   (pure)
 *   parseInput(text) -> command | null; parseOutput(text) -> {stdout, stderr} | null; isRecord(entry) -> boolean   (pure, strict)
 *   inputRecord(cmd) / outputRecord(stdout, stderr) -> the exact content strings
 *   availability(sessionId) -> {ok, kind: null|'readonly'|'offline'|'card'|'missing', reason}; computerName(sessionId)
 *   outputFor(command, cwd, user) -> {stdout, stderr}: the prototype's fake shell (pure)
 *   send(sessionId, command) -> input record id: appends it, then its output record, then the simulated model reply
 * Store: `ui.shell.<sessionId>` (boolean, the composer is in Shell state; a draft restores with it). The sandbox state is not readable from
 * the record or the transcript, so the UI makes no sandbox claim (SPEC). The origin ("from phone") is app-side metadata on the input entry
 * (`origin`), shown only when the app itself knows it (SPK-53 rule); a row without it has no label.
 * Complexity: every function is O(length of its text); the fake output is capped at MAX_OUTPUT_LINES lines.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const LEAD = '!';
  const RUN_MS = 900;
  const REPLY_THINK_MS = 700;
  const REPLY_MS = 2200;
  const MAX_OUTPUT_LINES = 200;
  const SEQ_DEFAULT = 5;
  const MINUTE_MS = 60000;
  const DEMO_RUN_MS = 4000;
  const DEMO_SESSION = 's05';
  const DEMO_AGE_MIN = { status: 22, failing: 12 };
  const PASTE_INPUTS = ['insertFromPaste', 'insertFromDrop', 'insertFromPasteAsQuotation'];
  const REPLY_TEXT = 'This is a simulated reply. The command and its output are in the context, but the prototype ran nothing on the computer.';
  const FAILING_TEST_LINES = [
    'FAIL src/login.test.ts', '  login', '    x keeps the session after a redirect (212 ms)', '', '  Expected: "/home"', '  Received: "/login"', '',
    '      at Object.<anonymous> (src/login.test.ts:41:24)', '', 'Tests: 1 failed, 11 passed, 12 total',
  ];

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id) || null;
  const computerOf = (id) => { const s = sessionOf(id); return s ? (Fam.store.get('computers') || []).find((c) => c.id === s.computerId) || null : null; };

  // ---- Pure helpers -------------------------------------------------------------------------------------------------------

  /** What an input event does when the box was empty before it: typing "!" enters Shell, pasting text that starts with "!" enters it too. */
  function entryFor(before, after, inputType, data) {
    if (before !== '' || !String(after).startsWith(LEAD)) return null;
    if (inputType === 'insertText' && data === LEAD && after === LEAD) return 'type';
    return PASTE_INPUTS.includes(inputType) ? 'paste' : null;
  }

  const stripLead = (text) => (String(text).startsWith(LEAD) ? String(text).slice(LEAD.length) : String(text));
  const lineCount = (text) => String(text).split('\n').length;

  function pasteWarning(text, computerName) {
    const lines = lineCount(String(text).replace(/\n+$/, ''));
    return lines > 1 ? 'These ' + lines + ' lines run as a shell command on ' + computerName + '. Check them before you send.' : '';
  }

  const queuedNote = (working) => (working ? 'Runs when the turn ends' : '');

  const TAG_FREE = (name) => '((?:(?!<\\/?' + name + '>)[\\s\\S])*)';
  const INPUT_RE = new RegExp('^<bash-input>' + TAG_FREE('bash-input') + '</bash-input>$');
  const OUTPUT_RE = new RegExp('^<bash-stdout>' + TAG_FREE('bash-stdout') + '</bash-stdout><bash-stderr>' + TAG_FREE('bash-stderr') + '</bash-stderr>$');

  /** The command of a record whose WHOLE content is one <bash-input> element; anything else (also mid-string or unclosed) is plain text: null. */
  function parseInput(text) { const m = INPUT_RE.exec(String(text)); return m ? m[1] : null; }

  /** {stdout, stderr} of a record whose whole content is the two output elements in order; otherwise null. */
  function parseOutput(text) { const m = OUTPUT_RE.exec(String(text)); return m ? { stdout: m[1], stderr: m[2] } : null; }

  const isRecord = (entry) => Boolean(entry) && entry.type === 'user' && (parseInput(entry.text) !== null || parseOutput(entry.text) !== null);
  const inputRecord = (cmd) => '<bash-input>' + cmd + '</bash-input>';
  const outputRecord = (stdout, stderr) => '<bash-stdout>' + stdout + '</bash-stdout><bash-stderr>' + stderr + '</bash-stderr>';

  /** The prototype's fake shell. Unknown commands fail like a real shell does ("command not found", 127). */
  function outputFor(command, cwd, user) {
    const text = String(command).trim();
    const word = text.split(/\s+/)[0] || '';
    const rest = text.slice(word.length).trim();
    const ok = (stdout) => ({ stdout, stderr: '' });
    if (word === 'echo') return ok(rest.replace(/^(["'])(.*)\1$/, '$2'));
    if (word === 'pwd') return ok(cwd || '/');
    if (word === 'whoami') return ok(user || 'dev');
    if (word === 'ls') return ok('README.md\nnode_modules\npackage.json\nsrc\ntests');
    if (word === 'git' && /^status\b/.test(rest)) return ok('## main...origin/main\n M README.md\n?? notes.txt');
    if (word === 'seq') {
      const n = Math.min(MAX_OUTPUT_LINES, Math.max(0, parseInt(rest, 10) || SEQ_DEFAULT));
      return ok(Array.from({ length: n }, (_, i) => String(i + 1)).join('\n'));
    }
    if (text === 'npm test') return { stdout: '', stderr: FAILING_TEST_LINES.join('\n') };
    return { stdout: '', stderr: 'bash: ' + word + ': command not found' };
  }

  // ---- Store-backed helpers -------------------------------------------------------------------------------------------

  const computerName = (sessionId) => { const c = computerOf(sessionId); return Fam.text.safe(c ? c.name : 'the computer'); };

  /** Same reasons as Send: read-only (attached elsewhere), no connection (never queued), a card waiting for the answer. */
  function availability(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return { ok: false, kind: 'missing', reason: 'This session is not available.' };
    const chat = Fam.lib.chat;
    const readOnly = chat.readOnly && chat.readOnly.kindOf(session);
    if (readOnly) return { ok: false, kind: 'readonly', reason: chat.readOnly.reasonFor(readOnly, session) };
    const info = Fam.lib.system.connectionInfo ? Fam.lib.system.connectionInfo(session.computerId) : { writable: true };
    if (!info.writable) return { ok: false, kind: 'offline', reason: 'Not connected to ' + computerName(sessionId) + '. A shell command is never queued offline.' };
    if (Fam.model.stateOf(session) === 'waiting') {
      return { ok: false, kind: 'card', reason: 'A card is waiting for your answer. Answer it first; nothing is sent to a session that waits on a card.' };
    }
    return { ok: true, kind: null, reason: '' };
  }

  // ---- Running a command (simulated) ----------------------------------------------------------------------------------

  function send(sessionId, command) {
    const turns = Fam.lib.chat.turns;
    const session = sessionOf(sessionId) || {};
    const id = turns.append(sessionId, { type: 'user', text: inputRecord(command), origin: 'phone' });
    Fam.clock.after(RUN_MS, () => {
      const out = outputFor(command, session.cwd, (computerOf(sessionId) || {}).user);
      turns.append(sessionId, { type: 'user', text: outputRecord(out.stdout, out.stderr) });
      turns.run(sessionId, [
        { at: 0, activity: 'Reading the output', phase: 'reading', tokens: 40 },
        { at: REPLY_THINK_MS, activity: 'Replying', phase: 'replying', tokens: 80 },
        { at: REPLY_MS, append: [{ type: 'assistant', text: REPLY_TEXT }], end: true },
      ]);
    });
    return id;
  }

  Fam.lib.system.shellMode = {
    LEAD, entryFor, stripLead, lineCount, pasteWarning, queuedNote, parseInput, parseOutput, isRecord, inputRecord, outputRecord, outputFor,
    computerName, availability, send,
  };

  // ---- Demo data: two commands in "Update README badges" (s05), after its last message, in the recorded shape ----------------------

  const demo = (id, minutesAgo, cmd, out, origin) => [
    Object.assign({ id: id + '-in', type: 'user', ts: Fam.data.base - minutesAgo * MINUTE_MS, text: inputRecord(cmd) }, origin ? { origin } : {}),
    { id: id + '-out', type: 'user', ts: Fam.data.base - minutesAgo * MINUTE_MS + DEMO_RUN_MS, text: outputRecord(out.stdout, out.stderr) },
  ];
  Fam.data.extend('transcripts.' + DEMO_SESSION, (list) => (list || []).concat(
    demo('e-sh-status', DEMO_AGE_MIN.status, 'git status --short', { stdout: ' M README.md\n?? notes.txt', stderr: '' }, 'phone'),
    demo('e-sh-failing', DEMO_AGE_MIN.failing, 'npm test', { stdout: 'npm test\n> atlas-web@0.4.0 test', stderr: FAILING_TEST_LINES.join('\n') })));
}(window.Fam = window.Fam || {}));
