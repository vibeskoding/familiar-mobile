(function (Fam) {
  'use strict';
  // Fake PTY for SC-16: key and paste encoding (what a real terminal sends), an input decoder, and three fake
  // programs (a shell, a full-screen session viewer on the alternate screen, and a one-question dialog).
  // Also the deterministic job-output generator used by SC-60. Exposes Fam.lib.chat.pty. No DOM, no real timers:
  // delays go through spec.after (the simulated clock, owned by the screen scope).
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const ESC = '\x1b';
  const PASTE_START = ESC + '[200~';
  const PASTE_END = ESC + '[201~';
  const DETACH_COMMANDS = ['/exit', '/quit'];
  const DETACHED_TEXT = 'Detached. The session keeps running.';
  const REPLY_MS = 1200;
  const DIALOG_DONE_MS = 900;
  const INSTALL_DELAY_MS = 250;
  const PASSWORD_ATTEMPTS = 3;
  const DEMO_PASSWORD = 'correct';
  const PREFIX_WIDTH = 6;
  const STATE_COLUMN = 12;
  const MIN_TEXT_WIDTH = 1;
  const FRAME_ROWS = 2; // prompt line and hint line below the transcript
  const PROMPT = '› ';
  const SHELL_HANDOFF = /^sudo\s/; // commands the viewer hands to the shell instead of sending as a message
  const JOB_LINE_MS = 3000;
  const JOB_DEFAULT_LINES = 200;
  const HASH_MULTIPLIER = 31;
  const SECONDS_PER_MINUTE = 60;
  const MS_PER_SECOND = 1000;

  // ---- ANSI helpers
  const RESET = ESC + '[0m';
  const COLOUR = { bold: 1, dim: 2, red: 31, green: 32, yellow: 33, blue: 34, magenta: 35, cyan: 36 };
  const paint = (code, text) => ESC + '[' + code + 'm' + text + RESET;
  const at = (row, col) => ESC + '[' + row + ';' + col + 'H';
  const clearScreen = ESC + '[H' + ESC + '[2J' + ESC + '[3J';
  const safe = (text) => Fam.text.safe(text);
  const pad2 = (n) => String(n).padStart(2, '0');

  // ---- what the phone sends (encoding) ---------------------------------------------------------------------------
  const KEY_CODES = {
    enter: '\r', backspace: '\x7f', tab: '\t', esc: ESC, 'shift-tab': ESC + '[Z', pgup: ESC + '[5~', pgdn: ESC + '[6~',
    home: ESC + '[H', end: ESC + '[F', delete: ESC + '[3~',
  };
  const ARROW_FINAL = { up: 'A', down: 'B', right: 'C', left: 'D' };
  const CTRL_MASK = 0x1f;

  function encodeKey(name, appCursor) {
    if (ARROW_FINAL[name]) return ESC + (appCursor ? 'O' : '[') + ARROW_FINAL[name];
    return KEY_CODES[name] || '';
  }

  // ctrl+<letter> becomes the control code; alt+<char> becomes ESC + char; anything else is sent as typed.
  function encodeChar(ch, mods) {
    const m = mods || {};
    if (m.ctrl && /^[a-z]$/i.test(ch)) return String.fromCharCode(ch.toUpperCase().charCodeAt(0) & CTRL_MASK);
    return m.alt ? ESC + ch : ch;
  }

  // Paste text is untrusted: ESC and other control characters could close the bracket early or inject keys.
  function sanitizePaste(text) {
    return String(text).replace(/\r\n?/g, '\n').replace(/[\x00-\x08\x0b-\x1f\x7f-\x9f]/g, '');
  }

  // Bracketed: the program receives the paste as one unit and never runs it line by line.
  function encodePaste(text, bracketed) {
    const clean = sanitizePaste(text);
    return bracketed ? PASTE_START + clean + PASTE_END : clean.replace(/\n/g, '\r');
  }

  // ---- what the program receives (decoding) ----------------------------------------------------------------------
  const SEQUENCES = [
    [ESC + '[A', 'up'], [ESC + 'OA', 'up'], [ESC + '[B', 'down'], [ESC + 'OB', 'down'],
    [ESC + '[C', 'right'], [ESC + 'OC', 'right'], [ESC + '[D', 'left'], [ESC + 'OD', 'left'],
    [ESC + '[Z', 'shift-tab'], [ESC + '[5~', 'pgup'], [ESC + '[6~', 'pgdn'], [ESC + '[H', 'home'],
    [ESC + '[F', 'end'], [ESC + '[3~', 'delete'],
  ];
  const CTRL_LETTER_BASE = 96;

  function charToken(ch) {
    const code = ch.codePointAt(0);
    if (ch === '\r' || ch === '\n') return { type: 'key', key: 'enter' };
    if (ch === '\x7f' || ch === '\b') return { type: 'key', key: 'backspace' };
    if (ch === '\t') return { type: 'key', key: 'tab' };
    if (ch === ESC) return { type: 'key', key: 'esc' };
    if (code < ' '.charCodeAt(0)) return { type: 'key', key: 'ctrl-' + String.fromCharCode(code + CTRL_LETTER_BASE) };
    return { type: 'char', ch };
  }

  // decode(input) emits {type:'key', key} | {type:'char', ch} | {type:'paste', text}. Paste may span several calls.
  function createDecoder(emit) {
    let pasting = false;
    let pasteBuf = '';
    return function decode(input) {
      let i = 0;
      while (i < input.length) {
        if (pasting) {
          const end = input.indexOf(PASTE_END, i);
          const chunk = end < 0 ? input.slice(i) : input.slice(i, end);
          pasteBuf += chunk;
          if (end < 0) return;
          emit({ type: 'paste', text: pasteBuf });
          pasting = false;
          pasteBuf = '';
          i = end + PASTE_END.length;
        } else if (input.startsWith(PASTE_START, i)) {
          pasting = true;
          i += PASTE_START.length;
        } else {
          const seq = SEQUENCES.find((s) => input.startsWith(s[0], i));
          if (seq) { emit({ type: 'key', key: seq[1] }); i += seq[0].length; } else {
            const ch = String.fromCodePoint(input.codePointAt(i));
            i += ch.length;
            emit(charToken(ch));
          }
        }
      }
    };
  }

  // ---- text helpers ----------------------------------------------------------------------------------------------
  function fit(text, width, fill) {
    const chars = Array.from(text);
    if (chars.length > width) return chars.slice(0, Math.max(0, width - 1)).join('') + '…';
    return text + (fill || ' ').repeat(width - chars.length);
  }

  function wrap(text, width) {
    const w = Math.max(MIN_TEXT_WIDTH, width);
    const out = [];
    let line = '';
    String(text).split(/\s+/).filter(Boolean).forEach((word) => {
      let rest = Array.from(word);
      while (rest.length > w) {
        if (line) { out.push(line); line = ''; }
        out.push(rest.slice(0, w).join(''));
        rest = rest.slice(w);
      }
      const piece = rest.join('');
      if (!line) line = piece;
      else if (Array.from(line).length + 1 + rest.length <= w) line += ' ' + piece;
      else { out.push(line); line = piece; }
    });
    if (line || !out.length) out.push(line);
    return out;
  }

  function lineEditor() {
    let chars = [];
    let caret = 0;
    return {
      insert(str) {
        const add = Array.from(str);
        chars = chars.slice(0, caret).concat(add, chars.slice(caret)); // no spread: a huge paste would exceed the argument limit
        caret += add.length;
      },
      backspace() { if (caret > 0) { chars.splice(caret - 1, 1); caret -= 1; } },
      del() { if (caret < chars.length) chars.splice(caret, 1); },
      left() { caret = Math.max(0, caret - 1); },
      right() { caret = Math.min(chars.length, caret + 1); },
      home() { caret = 0; },
      end() { caret = chars.length; },
      set(str) { chars = Array.from(str); caret = chars.length; },
      clear() { chars = []; caret = 0; },
      text() { return chars.join(''); },
      get caret() { return caret; },
      get length() { return chars.length; },
    };
  }

  // Applies the editing keys shared by every line-based program. Returns true when the key was an edit.
  function editKey(ed, token) {
    if (token.type === 'char') { ed.insert(token.ch); return true; }
    const keys = { backspace: ed.backspace, delete: ed.del, left: ed.left, right: ed.right, home: ed.home, end: ed.end, 'ctrl-a': ed.home, 'ctrl-e': ed.end };
    if (token.type === 'key' && keys[token.key]) { keys[token.key](); return true; }
    return false;
  }

  // ---- fixtures --------------------------------------------------------------------------------------------------
  const HELP_LINES = [
    'Commands',
    '  /help   show this list',
    '  /clear  clear the transcript',
    '  /exit   detach; the session keeps running (/quit and ctrl+d on an empty prompt too)',
    '  esc     interrupt the current reply',
    '  up down browse earlier messages',
  ];
  const REPLY_TEXT = 'Noted. This is a demo terminal: nothing is sent to a computer.';
  const LS_ENTRIES = [['src/', true], ['docs/', true], ['logs/', true], ['package.json', false], ['README.md', false]];
  const SHELL_COMMANDS = ['help', 'pwd', 'ls', 'echo', 'clear', 'agent', 'paste-mode', 'sudo apt install ripgrep', 'exit'];

  function hostFor(session, computer) {
    const user = (computer && computer.user) || 'dev';
    const name = computer ? computer.name.toLowerCase().split(' ')[0] : 'computer';
    const cwd = (session && session.cwd) || '/home/' + user;
    const home = '/home/' + user;
    const shown = cwd === home ? '~' : cwd.indexOf(home + '/') === 0 ? '~' + cwd.slice(home.length) : cwd;
    return { user: safe(user), name: safe(name), cwd: safe(shown), fullCwd: cwd };
  }

  function seedLog(session) {
    const s = session || {};
    const prompt = s.firstPrompt || s.title || 'Start a session';
    return [
      { tag: 'you', text: prompt },
      { tag: 'agent', text: 'I will start by reading the files that matter.' },
      { tag: 'tool', text: 'read   src/index.js' },
      { tag: 'tool', text: 'run    npm test  (exit 1)', warn: true },
      { tag: 'agent', text: s.summary || 'Working on it.' },
    ];
  }

  // The questions a terminal-only dialog can ask. Card shapes are read defensively: {kind, tool, input, ...}.
  // Everything a card says reaches the terminal with its hidden characters escaped, so no part can restyle, hide or move another.
  // The title and each option are one line: a line feed in them is written as \u000A, so it cannot start a line that reads as another option.
  function dialogFor(kind, card, host, path) {
    const dialog = questionOf(kind, card || {}, host, path);
    const { escapeText } = Fam.lib.chat.cards;
    const oneLine = (text) => escapeText(text).replace(/\n/g, '\\u000A');
    return {
      kind: dialog.kind, title: oneLine(dialog.title), lines: dialog.lines.flatMap((text) => escapeText(text).split('\n')),
      options: dialog.options.map((o) => ({ label: oneLine(o.label), accept: o.accept })),
    };
  }

  function questionOf(kind, c, host, path) {
    const options = (labels, accepts) => labels.map((label, i) => ({ label, accept: accepts[i] }));
    if (kind === 'confirm') {
      return { kind, title: c.title, lines: [c.subject], options: options(c.all, c.all.map(() => true)) };
    }
    if (kind === 'trust') {
      return {
        kind, title: 'Do you trust the files in this folder?', lines: [path || host.fullCwd],
        options: options(['Yes, proceed', 'No, exit'], [true, false]),
      };
    }
    if (kind === 'permission') {
      return {
        kind, title: 'Allow this action?', lines: [(c.tool ? c.tool + ': ' : '') + (c.input || c.command || 'a command')],
        options: options(['Allow once', 'Deny'], [true, false]),
      };
    }
    if (kind === 'question') {
      const labels = (c.options || []).map((o) => (typeof o === 'string' ? o : o.label)).filter(Boolean);
      const list = labels.length ? labels : ['Option 1', 'Option 2'];
      return { kind, title: c.question || c.title || 'Choose an option', lines: [], options: options(list, list.map(() => true)) };
    }
    if (kind === 'plan') {
      return { kind, title: 'Approve this plan?', lines: [c.title || 'The plan is ready'], options: options(['Approve', 'Keep planning'], [true, false]) };
    }
    return {
      kind: 'signin', title: c.title || 'A tool server asks you to sign in', lines: [],
      options: options(['Sign in', 'Skip'], [true, false]),
    };
  }

  const DIALOG_KINDS = ['trust', 'permission', 'question', 'plan', 'confirm'];
  const dialogKindOf = (card) => (card && DIALOG_KINDS.indexOf(card.kind) >= 0 ? card.kind : 'signin');

  // ---- programs --------------------------------------------------------------------------------------------------
  // Each program: {start(), input(token), resize(), stop()}; api = {write, size(), after(ms, fn)}.

  function shellProgram(api, host, launchAgent) {
    const ed = lineEditor();
    const history = [];
    let historyIndex = 0;
    let started = false;
    let mode = 'prompt'; // 'prompt' | 'password'
    let attempts = 0;
    let queue = [];
    let busy = false;
    let echoQueued = false;
    const out = (text) => api.write(text);
    const prompt = () => paint(COLOUR.green, host.user + '@' + host.name) + ':' + paint(COLOUR.blue, host.cwd) + '$ ';
    const promptWidth = () => host.user.length + host.name.length + host.cwd.length + 4;
    const maxLine = () => Math.max(MIN_TEXT_WIDTH, api.size().cols - promptWidth() - 1);
    const shown = (text) => text.replace(/\n/g, '↵');

    function redraw() {
      const after = ed.length - ed.caret;
      out('\r' + prompt() + shown(ed.text()) + ESC + '[K' + (after ? ESC + '[' + after + 'D' : ''));
    }

    function showPrompt() { out(prompt()); }

    function lsLine() {
      return LS_ENTRIES.map(([name, dir]) => (dir ? paint(COLOUR.blue + ';' + COLOUR.bold, name) : name)).join('  ');
    }

    function setPasteMode(on) { out(ESC + '[?2004' + (on ? 'h' : 'l')); }

    function startPassword() {
      mode = 'password';
      busy = true;
      ed.clear();
      out('[sudo] password for ' + host.user + ': ');
    }

    function installDone() {
      out('Reading package lists... Done\r\n' + paint(COLOUR.green, 'ripgrep is now installed') + ' (demo, nothing changed)\r\n');
      busy = false;
      showPrompt();
      drain();
    }

    function checkPassword() {
      const ok = ed.text() === DEMO_PASSWORD;
      ed.clear();
      out('\r\n');
      if (ok) { mode = 'prompt'; api.after(INSTALL_DELAY_MS, installDone); return; }
      attempts += 1;
      if (attempts >= PASSWORD_ATTEMPTS) {
        attempts = 0; mode = 'prompt'; busy = false; queue = [];
        out('sudo: ' + PASSWORD_ATTEMPTS + ' incorrect password attempts\r\n');
        showPrompt();
        return;
      }
      out('Sorry, try again.\r\n[sudo] password for ' + host.user + ': ');
    }

    // Returns after running one command; sets busy when the command takes over the terminal.
    function run(line) {
      const [cmd, ...rest] = line.trim().split(/\s+/);
      if (!cmd) { showPrompt(); return; }
      if (cmd === 'help') out(SHELL_COMMANDS.map((c) => '  ' + c).join('\r\n') + '\r\n');
      else if (cmd === 'pwd') out(safe(host.fullCwd) + '\r\n');
      else if (cmd === 'ls') out(lsLine() + '\r\n');
      else if (cmd === 'echo') out(safe(rest.join(' ')) + '\r\n');
      else if (cmd === 'clear') out(clearScreen);
      else if (cmd === 'exit') out('This is a demo shell; it keeps running.\r\n');
      else if (cmd === 'paste-mode') { setPasteMode(rest[0] !== 'off'); out('bracketed paste ' + (rest[0] === 'off' ? 'off' : 'on') + '\r\n'); }
      else if (cmd === 'agent') { busy = true; launchAgent(); return; }
      else if (cmd === 'sudo' && rest.join(' ') === 'apt install ripgrep') { attempts = 0; startPassword(); return; }
      else out(paint(COLOUR.red, 'bash: ' + safe(cmd) + ': command not found') + '\r\n');
      showPrompt();
    }

    // The first queued line was echoed while typing; later ones (pasted lines) are echoed after the prompt run() printed.
    function drain() {
      while (queue.length && !busy) {
        if (echoQueued) out(safe(queue[0]) + '\r\n');
        echoQueued = true;
        run(queue.shift());
      }
      if (!queue.length) echoQueued = false;
    }

    function submit() {
      const text = ed.text();
      ed.clear();
      historyIndex = history.length + 1;
      out('\r\n');
      if (text.trim()) history.push(text);
      queue = queue.concat(text.split('\n'));
      drain();
    }

    function browse(step) {
      const next = historyIndex + step;
      if (next < 0 || next > history.length) return;
      historyIndex = next;
      ed.set(history[next] || '');
      redraw();
    }

    function onPaste(text) {
      if (mode === 'password') { ed.insert(text.replace(/\n/g, '')); return; }
      ed.insert(text.slice(0, maxLine()));
      redraw();
    }

    function onKey(token) {
      const key = token.key;
      if (key === 'ctrl-c') { out('^C\r\n'); ed.clear(); queue = []; busy = false; mode = 'prompt'; showPrompt(); return; }
      if (mode === 'password') {
        if (key === 'enter') checkPassword(); else if (key === 'backspace') ed.backspace();
        return;
      }
      if (busy) return;
      if (key === 'enter') submit();
      else if (key === 'up') browse(-1);
      else if (key === 'down') browse(1);
      else if (key === 'ctrl-l') { out(clearScreen); redraw(); }
      else if (key === 'ctrl-d' && !ed.length) out('\r\nThis is a demo shell; it keeps running.\r\n' + prompt());
      else if (editKey(ed, token)) redraw();
    }

    return {
      // Runs a command handed over by another program, shown as if typed at the prompt.
      inject(line) {
        out(safe(line) + '\r\n');
        queue.push(line);
        drain();
      },
      start() {
        if (started) { busy = false; showPrompt(); drain(); return; }
        started = true;
        setPasteMode(true);
        out(paint(COLOUR.dim, '# demo shell. Try: sudo apt install ripgrep  (password: ' + DEMO_PASSWORD + ')  or: agent') + '\r\n');
        showPrompt();
      },
      input(token) {
        if (token.type === 'paste') { onPaste(token.text); return; }
        if (mode === 'password' && token.type === 'char') { ed.insert(token.ch); return; }
        if (token.type === 'key') onKey(token); else if (!busy) { ed.insert(token.ch); redraw(); }
      },
      resize() { if (!busy && mode === 'prompt') redraw(); },
      stop() {},
    };
  }

  function agentProgram(api, session, onExit) {
    const ed = lineEditor();
    const log = seedLog(session);
    const sent = [];
    const pastes = [];
    let historyIndex = 0;
    let working = null;
    let scroll = 0;
    let exitArmed = false;
    let finished = false;

    const out = (text) => api.write(text);

    function entryLines(entry, textWidth) {
      const label = { you: paint(COLOUR.green, 'you   '), agent: paint(COLOUR.blue, 'agent '), tool: paint(COLOUR.dim, 'tool  '), note: '      ', cont: '      ' }[entry.tag];
      return wrap(safe(entry.text), textWidth).map((text, i) => {
        const styled = entry.warn ? paint(COLOUR.yellow, text) : entry.tag === 'tool' ? paint(COLOUR.dim, text) : text;
        return (i === 0 ? label : '      ') + styled;
      });
    }

    // Plain lines, no frame: transcript on top, then the prompt line and one dim hint line at the bottom.
    function draw() {
      if (finished) return;
      const { cols, rows } = api.size();
      const body = Math.max(1, rows - FRAME_ROWS);
      const all = [].concat(...log.map((e) => entryLines(e, cols - PREFIX_WIDTH)));
      scroll = Math.max(0, Math.min(scroll, Math.max(0, all.length - body)));
      const frame = all.slice(Math.max(0, all.length - body - scroll), all.length - scroll);
      while (frame.length < body) frame.push('');
      const viewW = Math.max(MIN_TEXT_WIDTH, cols - PROMPT.length);
      const chars = Array.from(ed.text());
      const start = Math.max(0, ed.caret - viewW + 1);
      frame.push(paint(COLOUR.green, PROMPT) + chars.slice(start, start + viewW).join(''));
      frame.push((working ? paint(COLOUR.yellow, 'working… ') : '') + paint(COLOUR.dim, 'esc to interrupt'));
      const screen = frame.slice(0, rows).map((line, i) => at(i + 1, 1) + line + ESC + '[K').join('');
      out(screen + at(Math.min(rows, body + 1), PROMPT.length + 1 + ed.caret - start) + ESC + '[?25h');
    }

    function say(tag, text, extra) { log.push(Object.assign({ tag, text }, extra)); scroll = 0; }

    function expand(text) {
      return pastes.reduce((acc, p) => acc.replace(p.placeholder, p.text), text);
    }

    function startReply() {
      working = api.after(REPLY_MS, () => { working = null; say('agent', REPLY_TEXT); draw(); });
    }

    function interrupt() {
      if (!working) return false;
      working.cancel();
      working = null;
      say('note', '[interrupted]');
      return true;
    }

    // Detach (DEC-150, US-175): the session keeps running and nothing is written to the PTY; the viewer only notes it.
    function detach() {
      say('note', DETACHED_TEXT);
    }

    // pendingCommand: a line to hand to the shell after leaving (a command typed into the viewer).
    function leave(pendingCommand) {
      if (working) { working.cancel(); working = null; }
      finished = true;
      out(ESC + '[?2004l' + ESC + '[?1l' + ESC + '[?1049l');
      onExit(pendingCommand);
    }

    function submit() {
      const text = ed.text().trim();
      ed.clear();
      exitArmed = false;
      if (!text) return;
      sent.push(text);
      historyIndex = sent.length;
      if (DETACH_COMMANDS.includes(text)) { detach(); return; }
      if (SHELL_HANDOFF.test(text)) { leave(text); return; }
      if (text === '/help') HELP_LINES.forEach((l) => say('note', l));
      else if (text === '/clear') log.length = 0;
      else {
        expand(text).split('\n').forEach((line, i) => say(i === 0 ? 'you' : 'cont', line));
        startReply();
      }
    }

    function browse(step) {
      const next = historyIndex + step;
      if (next < 0 || next > sent.length) return;
      historyIndex = next;
      ed.set(sent[next] || '');
    }

    function complete() {
      const text = ed.text();
      const match = text.charAt(0) === '/' ? ['/help', '/clear', '/exit', '/quit'].find((c) => c.indexOf(text) === 0) : null;
      if (match) ed.set(match);
    }

    function onPaste(text) {
      if (text.indexOf('\n') < 0) { ed.insert(text); return; }
      const placeholder = '[paste: ' + text.split('\n').length + ' lines]';
      pastes.push({ placeholder, text });
      ed.insert(placeholder);
    }

    function onKey(token) {
      const key = token.key;
      const armed = exitArmed;
      exitArmed = false;
      if (key === 'enter') submit();
      else if (key === 'esc') interrupt();
      else if (key === 'ctrl-c') {
        if (!interrupt()) {
          if (armed) { leave(); return; }
          exitArmed = true;
          say('note', 'Press ctrl+c again to leave.');
        }
      } else if (key === 'ctrl-d') { if (!ed.length) detach(); }
      else if (key === 'up') browse(-1);
      else if (key === 'down') browse(1);
      else if (key === 'pgup') scroll += Math.max(1, api.size().rows - FRAME_ROWS - 1);
      else if (key === 'pgdn') scroll = Math.max(0, scroll - Math.max(1, api.size().rows - FRAME_ROWS - 1));
      else if (key === 'tab') complete();
      else editKey(ed, token);
      draw();
    }

    return {
      start() {
        finished = false;
        out(ESC + '[?1049h' + ESC + '[?1h' + ESC + '[?2004h' + ESC + '[2J');
        draw();
      },
      input(token) {
        if (token.type === 'paste') { onPaste(token.text); draw(); return; }
        if (token.type === 'char') { exitArmed = false; ed.insert(token.ch); draw(); return; }
        onKey(token);
      },
      resize() { draw(); },
      stop() { if (working) working.cancel(); },
    };
  }

  // `claude agents`-style list of the computer's sessions on the alternate screen (parity: Open Agent View in Terminal).
  // items: [{id, title, state, activity}]. Up and down select, Enter attaches, q or Esc leaves.
  function agentViewProgram(api, computerName, items, onAttach, onExit) {
    let index = 0;
    let finished = false;
    const out = (text) => api.write(text);

    function itemLine(item, selected, cols) {
      const word = paint(COLOUR.yellow, fit(item.state, STATE_COLUMN));
      const title = fit(item.title, Math.max(MIN_TEXT_WIDTH, cols - STATE_COLUMN - 3));
      return selected ? paint(COLOUR.cyan, '❯ ') + word + ' ' + paint(COLOUR.bold, title) : '  ' + word + ' ' + title;
    }

    // Plain lines: a dim heading, one line per session, a dim hint at the bottom. No frame.
    function draw() {
      if (finished) return;
      const { cols, rows } = api.size();
      const body = Math.max(1, rows - 2);
      const first = Math.max(0, Math.min(index - body + 1, Math.max(0, items.length - body)));
      const frame = [paint(COLOUR.dim, 'Agents · ' + safe(computerName))];
      for (let i = 0; i < body; i += 1) {
        const item = items[first + i];
        frame.push(item ? itemLine(item, first + i === index, cols) : '');
      }
      frame.push(paint(COLOUR.dim, 'up down select · enter attach · q quit'));
      out(frame.slice(0, rows).map((line, k) => at(k + 1, 1) + line + ESC + '[K').join('') + ESC + '[?25l');
    }

    function leave() {
      finished = true;
      out(ESC + '[?25h' + ESC + '[?1l' + ESC + '[?1049l');
      onExit();
    }

    return {
      start() { finished = false; out(ESC + '[?1049h' + ESC + '[?1h' + ESC + '[2J'); draw(); },
      input(token) {
        if (token.type === 'key' && token.key === 'up') index = Math.max(0, index - 1);
        else if (token.type === 'key' && token.key === 'down') index = Math.min(items.length - 1, index + 1);
        else if (token.type === 'key' && token.key === 'enter') { if (items[index]) onAttach(items[index].id); return; }
        else if ((token.type === 'char' && token.ch === 'q') || (token.type === 'key' && token.key === 'esc')) { leave(); return; }
        else return;
        draw();
      },
      resize() { draw(); },
      stop() {},
    };
  }

  // A single question with numbered options, drawn on the main screen. Digits pick, arrows move, Enter confirms. The echoed answer carries no
  // check or cross glyph on any option (owner feedback 2026-12-22: Allow once and Deny are text only everywhere); the colour tells accepted from declined.
  // The text of the question goes on behind a bar, so none of its lines starts where an option starts.
  const GUTTER = '  │ ';
  function dialogProgram(api, dialog, onAnswered) {
    let index = 0;
    let answered = false;
    const out = (text) => api.write(text);

    function draw() {
      const width = api.size().cols;
      const wrapped = (text, indent, code) => wrap(text, width - indent.length).map((l) => indent + (code ? paint(code, l) : l));
      const quoted = (text, code) => wrapped(text, GUTTER, code);
      const [head, ...rest] = wrap(dialog.title, width - GUTTER.length);
      const lines = [paint(COLOUR.bold, head), ...rest.map((l) => GUTTER + paint(COLOUR.bold, l)), ...dialog.lines.flatMap((l) => quoted(l, COLOUR.dim)), ''];
      dialog.options.forEach((o, i) => {
        const number = (i + 1) + '. ';
        const mark = i === index ? '❯ ' : '  ';
        // A long label goes on under itself, indented: a line of it never starts where an option starts.
        wrap(o.label, width - mark.length - number.length).forEach((part, n) => {
          const text = (n ? ' '.repeat(mark.length + number.length) : mark + number) + part;
          lines.push(i === index ? paint(COLOUR.cyan, text) : text);
        });
      });
      lines.push('', ...wrapped('Press a number, or use the arrows, then Enter', '', COLOUR.dim));
      out(clearScreen + lines.join('\r\n'));
    }

    function answer(i) {
      answered = true;
      const option = dialog.options[i];
      out('\r\n\r\n' + paint(option.accept ? COLOUR.green : COLOUR.yellow, (i + 1) + '. ' + option.label) + '\r\n');
      onAnswered({ kind: dialog.kind, index: i, label: option.label, accepted: option.accept });
    }

    return {
      start() { draw(); },
      input(token) {
        if (answered || token.type === 'paste') return;
        if (token.type === 'char' && /^[1-9]$/.test(token.ch) && Number(token.ch) <= dialog.options.length) index = Number(token.ch) - 1;
        else if (token.key === 'up') index = Math.max(0, index - 1);
        else if (token.key === 'down') index = Math.min(dialog.options.length - 1, index + 1);
        else if (token.key === 'esc') { answer(dialog.options.length - 1); return; }
        else if (token.key === 'enter') { answer(index); return; }
        else return;
        draw();
      },
      resize() { if (!answered) draw(); },
      stop() {},
    };
  }

  // ---- the PTY ---------------------------------------------------------------------------------------------------
  const SCENARIOS = ['agent', 'shell', 'password', 'trust', 'dialog', 'agent-view'];
  const scenarioOf = (name) => (SCENARIOS.indexOf(name) >= 0 ? name : 'agent');

  // spec: {scenario, session, computer, card, path (folder shown in a trust prompt), agents, cols, rows, write(str), after(ms, fn) -> {cancel}, onDialog(outcome), onAttach(id)}
  function create(spec) {
    const host = hostFor(spec.session, spec.computer);
    let size = { cols: spec.cols, rows: spec.rows };
    let disposed = false;
    let active = null;
    const api = {
      write(text) { if (!disposed) spec.write(text); },
      size() { return size; },
      after(ms, fn) { return spec.after(ms, () => { if (!disposed) fn(); }); },
    };

    const run = (program) => { if (active) active.stop(); active = program; program.start(); };
    const shell = shellProgram(api, host, () => run(agent()));
    function agent() {
      return agentProgram(api, spec.session, (command) => { run(shell); if (command) shell.inject(command); });
    }

    function startDialog(kind) {
      const dialog = dialogFor(kind, spec.card, host, spec.path);
      const done = (outcome) => {
        spec.onDialog(outcome);
        if (outcome.accepted) api.after(DIALOG_DONE_MS, () => run(agent()));
      };
      run(dialogProgram(api, dialog, done));
    }

    const decode = createDecoder((token) => { if (active) active.input(token); });
    const scenario = scenarioOf(spec.scenario);

    return {
      scenario,
      start() {
        if (scenario === 'agent') run(agent());
        else if (scenario === 'trust') startDialog('trust');
        else if (scenario === 'dialog') startDialog(dialogKindOf(spec.card));
        else if (scenario === 'agent-view') run(agentViewProgram(api, spec.computer ? spec.computer.name : 'computer', spec.agents || [], spec.onAttach, () => run(shell)));
        else run(shell);
      },
      input(bytes) { if (!disposed) decode(String(bytes)); },
      resize(cols, rows) { size = { cols, rows }; if (active) active.resize(); },
      dispose() { disposed = true; if (active) active.stop(); },
    };
  }

  // ---- fake output of a background job (SC-60) -------------------------------------------------------------------
  const JOB_STEPS = [
    ['info', 'Reading project files'],
    ['info', 'Running npm test'],
    ['ok', '12 passed'],
    ['warn', 'Slow test: login.spec.ts (4.2 s)'],
    ['info', 'Editing src/auth/session.js'],
    ['err', '1 failed: session expires too early'],
    ['info', 'Re-running the failed test'],
    ['ok', 'All tests passed'],
  ];
  const LEVEL_COLOUR = { info: COLOUR.cyan, ok: COLOUR.green, warn: COLOUR.yellow, err: COLOUR.red };

  const hashOf = (text) => Array.from(String(text)).reduce((h, ch) => (h * HASH_MULTIPLIER + ch.charCodeAt(0)) % 0x7fffffff, 7);

  // count lines, oldest first, ending at endTs (default: now); deterministic per session id. Contains ANSI colours on purpose.
  function jobOutput(sessionId, count, endTs) {
    const n = count === undefined ? JOB_DEFAULT_LINES : count;
    const seed = hashOf(sessionId);
    const now = endTs === undefined ? (Fam.clock ? Fam.clock.now() : 0) : endTs;
    const lines = [];
    for (let i = 0; i < n; i += 1) {
      const ts = now - (n - i) * JOB_LINE_MS;
      const [level, text] = JOB_STEPS[(seed + i) % JOB_STEPS.length];
      const stamp = Fam.format ? Fam.format.time(ts) : '00:00';
      const secs = pad2(Math.floor(ts / MS_PER_SECOND) % SECONDS_PER_MINUTE);
      lines.push(paint(COLOUR.dim, stamp + ':' + secs) + ' ' + paint(LEVEL_COLOUR[level], level.padEnd(4)) + ' ' + text);
    }
    return lines;
  }

  Fam.lib.chat.pty = Object.freeze({
    create, encodeKey, encodeChar, encodePaste, sanitizePaste, createDecoder, hostFor, dialogFor, dialogKindOf, jobOutput,
    SCENARIOS, DEMO_PASSWORD, DETACH_COMMANDS, DETACHED_TEXT,
  });
}(window.Fam = window.Fam || {}));
