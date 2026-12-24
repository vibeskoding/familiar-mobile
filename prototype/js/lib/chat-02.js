(function (Fam) {
  'use strict';
  // chat-02: the chat composer (SC-15 dock) and the picker list shared by SC-21 (@ files) and SC-22 (/ commands).
  //
  // Public API (owner b07-composer):
  //   Fam.lib.chat.composer.mount(ctx, container, opts) -> {el, focus(), setMode(mode), setReadOnlyReason(text, {label, onClick}?),
  //                                                         insertText(text), insertQuote(text) -> boolean, prefill(text) -> boolean, destroy()}
  //     opts: {sessionId (required), onSend(text, {offline, fromQueue, now, shell, digest}) (required), queueHost, onQueued(), onQueueResized(), onInterrupt(), onOpenTerminal(command),
  //            placeholder}
  //     One box: the field, then a footer `+ / ring agents model·effort ... clock mode Stop Queue Send` (addendum T4, DEC-164). Held messages are drawn
  //     into opts.queueHost (the end of the transcript). "+" opens a menu
  //     (attach file, attach photo, mention, side question). Sending "/btw <question>" opens SC-99 instead of sending (never queued). The ring (chat-13, SC-88) shows the context window share. The mode
  //     button shows its full label from 840 dp of window width (icon and chevron below) and opens SC-64; Shift+Tab cycles
  //     modes with a hardware keyboard. When the footer does not fit, items move into a vertical ⋮ menu in the order
  //     clock, model, ring, then the mode word and the agents sentence shorten, then "/" ("/" first while Queue shows), then Approvals; the agents chip and Queue never move.
  //     The Approvals button (SC-108) shows once there is a closed request or the mode asks for nothing, with the count the popup has not shown yet.
  //     mode: 'normal' | 'working' | 'readonly' | 'offline'. "Working" is also derived from sessions[id] in the store.
  //     Store: draft `ui.drafts.<sessionId>` (string), queue `ui.queue.<sessionId>` ([{id, text}]),
  //            `ui.composer.<sessionId>` {model, mode, modeId} (SC-23, requestMode), attachments `ui.context.<sessionId>`.
  //     Bus: `chat:composer:insert {sessionId, text}` inserts text at the caret (used by "Mention in chat").
  //     Shell mode (owner requirement 2026-12-22, system-16): a "!" typed (or text starting with "!" pasted) into an EMPTY box enters Shell; Backspace
  //     on the empty box, Esc (hardware keyboard) or a tap on the Shell chip leaves it. Menus enter it through enterShell(). A programmatic insert
  //     (quote, prefill, bus insert, insertText) never produces a leading "!" and never enters Shell. A message that starts with "!" cannot be sent.
  //     enterShell() -> boolean, leaveShell(), isShell() are on the returned object; onSend gets meta.shell = true for a command.
  //   Fam.lib.chat.composer.DRAG_MIME: a dragged file row sets this dataTransfer type to its project-relative path; dropping
  //     it on the box inserts `@path ` (US-138).
  //   Fam.lib.chat.composer.filesOf(sessionId) -> what `@` offers: the files and folders of the session's folder (SC-21).
  //   Fam.lib.chat.composer.util -> pure helpers (sanitize, enterAction, triggerAt,
  //                                 applyInsertion, fuzzyScore, fuzzyRank).
  //   Fam.lib.chat.picker.mount(ctx, container, spec) -> {focus(), refresh(), setStatus(status, text)} (SC-21, SC-22).
  const h = Fam.h;
  Fam.lib.chat = Fam.lib.chat || {};

  const DRAG_MIME = 'application/x-familiar-path';
  const QUEUE_PREVIEW_CHARS = 60;
  const CLOCK_ACTION = 'Change the cache lifetime';
  const HELD_TEXT = 'Held until you send it';
  const PICKER_RESULT_CAP = 100;
  const COMPOSER_MODES = ['normal', 'working', 'readonly', 'offline'];
  const DEFAULT_MODE_ID = 'default';
  const MODE_ICON_FALLBACK = 'circle-filled';
  const DEFAULT_PLACEHOLDER = 'Message…';
  const READ_ONLY_FALLBACK = 'Read-only while open in another window';
  const OFFLINE_PLACEHOLDER = 'Queue a message · sends when connected';
  const QUEUE_PLACEHOLDER = 'Queue a message…';
  const SHELL_PLACEHOLDER = 'Command to run…';
  const SHELL_QUEUE_PLACEHOLDER = 'Command to run when the turn ends…';
  const SHELL_PUT_REFUSAL = 'Leave shell mode to put this in the box.';
  const BANG_HINT = 'A message cannot start with "!". To run a command, use Shell command in the + menu.';
  const SHELL_QUEUE_PREFIX = '$ ';
  const FIELD_MAX_VIEW_RATIO = 0.4;
  const FIELD_MIN_PX = 48; // never below one line with its padding, also with the phone keyboard open
  const CLOCK_TICK_MS = 60000;
  const DIGEST_COUNT_MAX = 99;
  const DEFAULT_MODEL = 'Sonnet 5.5';
  const DEFAULT_EFFORT = 'Medium';
  // The agents chip never overflows (addendum Y): the live agent count is always visible.
  const FOOTER_OVERFLOW_ORDER = ['clock', 'model', 'ring', 'digest', 'slash', 'log'];
  // What gives way, in order, when the footer is too narrow: the ring percentage, then the items that move into the ⋮ menu,
  // the mode word before "/". Anything that still fits afterwards comes back (layoutFooter).
  const DEGRADE_STEPS = ['percent', 'clock', 'model', 'ring', 'mode', 'agents', 'digest', 'slash', 'log'];
  // Addendum AB (#59): labels (the mode name, the word "agents") show from Fam.config.breakpoints.expanded (840 dp); values (ring %, clock, model) whenever they fit.
  const FUZZY = { match: 1, consecutive: 5, boundary: 8, basename: 10, gapCap: 3, lengthPenalty: 0.01 };
  const WORD_BOUNDARY = '/._- ';
  // C0 (except tab and newline), DEL, C1, and bidi embedding/override/isolate controls.
  const CONTROL_RE = /[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F-\u009F\u202A-\u202E\u2066-\u2069]/g;
  const LINE_BREAK_RE = /\r\n?|\u2028|\u2029/g;
  const WHITESPACE_RE = /\s/;

  // ---- Pure helpers (no DOM) ---------------------------------------------------------------------------------------

  /** Normalise line breaks to \n and drop control and bidi override characters. O(n). */
  /**
   * The `@` mention of a path (US-031.2, H-16): `@path`; a path with a space or tab is `@"path"` (the CLI reads it as one mention); a path that
   * contains a double quote cannot be quoted, so it goes as the plain absolute path (`cwd` + `/` + path unless it is absolute already).
   */
  function mentionToken(path, cwd) {
    const p = String(path);
    if (p.indexOf('"') >= 0) return '@' + (p.charAt(0) === '/' || !cwd ? p : cwd.replace(/\/+$/, '') + '/' + p);
    return /\s/.test(p) ? '@"' + p + '"' : '@' + p;
  }

  function sanitize(text) {
    return String(text).replace(LINE_BREAK_RE, '\n').replace(CONTROL_RE, '');
  }

  /**
   * What an Enter keydown does. DEC-64: with a hardware keyboard Enter sends and Shift+Enter inserts a newline, swappable
   * in settings (then Enter inserts a newline and Shift/Ctrl/Meta+Enter sends); the on-screen keyboard always inserts a
   * newline. Returns 'send' or null (leave the default: a newline). Nothing here can answer a card.
   */
  function enterAction(event, enterSends, hardwareKeyboard) {
    if (event.key !== 'Enter' || event.isComposing || !hardwareKeyboard) return null;
    const modified = event.shiftKey || event.ctrlKey || event.metaKey;
    if (enterSends) return event.shiftKey ? null : 'send';
    return modified ? 'send' : null;
  }

  /** '@' or '/' when the character just typed (at caret - 1) opens a picker: @ after whitespace or at the start, / only at index 0. */
  function triggerAt(text, caret) {
    const at = caret - 1;
    const ch = text[at];
    if (ch === '/' && at === 0) return '/';
    if (ch === '@' && (at === 0 || WHITESPACE_RE.test(text[at - 1]))) return '@';
    return null;
  }

  /** Replace text[from, to) by `insert`; returns the new text and caret. */
  function applyInsertion(text, from, to, insert) {
    return { text: text.slice(0, from) + insert + text.slice(to), caret: from + insert.length };
  }

  /** A selection as a Markdown quote: every line prefixed "> "; the caret goes to the next line, no blank line. Empty selection: ''. */
  function quoteBlock(text) {
    const body = sanitize(text).replace(/\s+$/, '');
    return body ? body.split('\n').map((line) => '> ' + line).join('\n') + '\n' : '';
  }

  /** The text to insert after `before`: the quote starts on its own line. */
  function quoteInsertion(before, text) {
    const quote = quoteBlock(text);
    if (!quote || !before || before.endsWith('\n')) return quote;
    return '\n' + quote;
  }

  function fuzzyScore(query, text) {
    const q = query.toLowerCase().replace(/\s+/g, '');
    const t = text.toLowerCase();
    const baseStart = t.lastIndexOf('/') + 1;
    let from = 0;
    let prev = -2;
    let score = 0;
    for (let i = 0; i < q.length; i += 1) {
      const idx = t.indexOf(q[i], from);
      if (idx < 0) return -1;
      score += FUZZY.match;
      if (idx === prev + 1) score += FUZZY.consecutive;
      if (idx === 0 || WORD_BOUNDARY.includes(t[idx - 1])) score += FUZZY.boundary;
      if (idx >= baseStart) score += FUZZY.basename;
      score -= Math.min(idx - from, FUZZY.gapCap);
      prev = idx;
      from = idx + 1;
    }
    return score - t.length * FUZZY.lengthPenalty;
  }

  /** Items matching `query` best first; an empty query keeps `tiebreak` order. O(m (|q||t| + log m)). */
  function fuzzyRank(items, query, textOf, tiebreak) {
    const cmp = tiebreak || (() => 0);
    if (!query.trim()) return items.slice().sort(cmp);
    return items
      .map((item) => ({ item, score: fuzzyScore(query, textOf(item)) }))
      .filter((r) => r.score >= 0)
      .sort((a, b) => b.score - a.score || cmp(a.item, b.item))
      .map((r) => r.item);
  }

  // ---- What `@` offers (SC-21; familiar-vscode 23aedc79) -----------------------------------------------------------------

  // Folders whose content is never offered: dependencies, version control, build output and caches.
  const SKIPPED_FOLDERS = new Set(['node_modules', '.git', 'dist', 'out', 'build', '.cache', '.venv', '__pycache__']);
  const HIDDEN_PATH_RE = /(^|\/)\./;
  const MENTION_TYPES = new Set(['file', 'symlink', 'dir']);

  const isMentionable = (n, rel) => MENTION_TYPES.has(n.type) && !n.ignored && !n.protectedFile && !/protected/i.test(String(n.family || n.detect || ''))
    && !rel.split('/').some((part) => part === '..' || SKIPPED_FOLDERS.has(part));

  /** `path` below `root`, or null when it is not inside it: the folder itself and its parents are never offered. */
  const below = (path, root) => { const base = root.replace(/\/+$/, '') + '/'; return path.startsWith(base) && path.length > base.length ? path.slice(base.length) : null; };

  /**
   * What the computer lists below `root`: [{node, rel}]. The seed holds `files[projectId]` as a flat array per project; a worktree has the files of its
   * project. A link is listed and not entered (familiar-vscode readFolder), so none leads in a circle or out of the folder.
   * O(projects + files * depth).
   */
  function filesBelow(root, session) {
    const files = Fam.store.get('files') || {};
    const throughLink = (path, links) => links.size > 0 && path.split('/').some((part, i, parts) => i > 0 && links.has(parts.slice(0, i).join('/')));
    return (Fam.store.get('projects') || []).filter((p) => p.computerId === session.computerId).flatMap((p) => {
      const base = session.worktree && root === session.cwd && p.id === session.projectId ? root : p.path;
      const listed = (files[p.id] || []).map((node) => ({ node, path: node.path.startsWith('/') ? node.path : base + '/' + node.path }));
      const links = new Set(listed.filter((e) => e.node.type === 'symlink').map((e) => e.path));
      return listed.filter((e) => !throughLink(e.path, links)).map((e) => ({ node: e.node, rel: below(e.path, root) }));
    }).filter((e) => e.rel !== null && isMentionable(e.node, e.rel));
  }

  /**
   * The files and folders of the session's folder, then of the folders added to it, never those around them: [{path, shown, dir, type}] with `path` as
   * the mention writes it (relative to the session's folder, absolute in an added one) and `shown` as the row reads it. Files opened on this phone
   * come first, the last one on top; then what is near, folders before files, by name; dot files last. O(projects + files log files).
   */
  function filesOf(sessionId) {
    const session = sessionOf(sessionId);
    if (!session || !session.cwd) return [];
    const { cwd } = session;
    const added = Fam.lib.sessions.folders.of(sessionId).all.filter((dir) => dir !== cwd && below(dir, cwd) === null);
    const opened = new Map([cwd].concat(added).flatMap((root) => Fam.lib.files.fileOps.recentPaths(session.computerId, root)).map((path, i) => [path, i]));
    const entryOf = (root, own) => ({ node, rel }) => ({
      path: own ? rel : root + '/' + rel, shown: own ? rel : Fam.path.basename(root) + '/' + rel, dir: node.type === 'dir', type: node.type,
      used: opened.has(root + '/' + rel) ? opened.get(root + '/' + rel) : Infinity,
    });
    const order = (a, b) => (a.used === b.used ? 0 : a.used - b.used) || HIDDEN_PATH_RE.test(a.shown) - HIDDEN_PATH_RE.test(b.shown)
      || a.shown.split('/').length - b.shown.split('/').length || b.dir - a.dir || (a.shown < b.shown ? -1 : 1);
    return filesBelow(cwd, session).map(entryOf(cwd, true)).concat(added.flatMap((root) => filesBelow(root, session).map(entryOf(root, false)))).sort(order);
  }

  // ---- Permission modes (US-102, US-129; data-driven) -------------------------------------------------------------
  // The phone is a remote (owner decision 2026-12-21, brief §9): it offers exactly the modes the session itself allows
  // (`session.permissionModes`, CLI order) and adds no restriction. A mode with `effect` needs one confirm naming it
  // (no biometric); default and plan switch at once. Approval cards keep their biometric elsewhere.

  const BYPASS_MODE_ID = 'bypassPermissions';
  const PERMISSION_MODES = [
    { id: 'default', label: 'Ask before edits', icon: 'shield', text: 'Every edit and command waits for you' },
    { id: 'acceptEdits', label: 'Edit automatically', icon: 'edit', text: 'Edits apply at once; commands still ask', effect: 'The agent will edit files without asking.' },
    { id: 'plan', label: 'Plan mode', icon: 'checklist', text: 'Plans only, changes nothing' },
    { id: 'auto', label: 'Auto', icon: 'rocket', text: 'A classifier checks each action',
      effect: 'The agent will edit files and run commands without asking you. A classifier checks each action.' },
    { id: BYPASS_MODE_ID, label: 'Bypass permissions', icon: 'unlock', text: 'Runs every tool without asking. No approval cards will appear.',
      effect: 'Runs every tool without asking. No approval cards will appear.', danger: true },
  ];
  const FALLBACK_MODE_IDS = ['default', 'acceptEdits', 'plan', 'auto'];
  const MODE_TONES = PERMISSION_MODES.map((m) => m.id);

  const metaOf = (sessionId) => Fam.store.get('ui.composer.' + sessionId) || {};
  const sessionOf = (sessionId) => (Fam.store.get('sessions') || []).find((s) => s.id === sessionId);
  const modelOf = (sessionId) => metaOf(sessionId).model || (sessionOf(sessionId) || {}).model || DEFAULT_MODEL;

  // ---- Effort (US-033; familiar-vscode 68b92747): a chosen level stays chosen and reads as pending until the CLI took it -------------------------
  const EFFORT_CONFIRM_MS = 800;
  const EFFORT_BUSY = '. It applies from your next message; the running turn keeps the old level.';
  const EFFORT_PENDING = Object.freeze({ applying: ', applying\u2026', queued: ', queued' });
  const effortAskOf = (sessionId) => metaOf(sessionId).effortAsk || null;
  /** The pending choice, else what the session has. */
  const effortOf = (sessionId) => (effortAskOf(sessionId) || {}).level || metaOf(sessionId).effort || (sessionOf(sessionId) || {}).effort || DEFAULT_EFFORT;
  const effortText = (sessionId) => effortOf(sessionId) + (effortAskOf(sessionId) ? EFFORT_PENDING[effortAskOf(sessionId).state] : '');

  /** A command can be typed: a process runs the session, its computer is connected and no card holds it. */
  function canType(sessionId) {
    const session = sessionOf(sessionId);
    return Boolean(session) && Fam.model.hasProcess(session) && Fam.lib.system.connectionInfo(session.computerId).writable && Fam.model.stateOf(session) !== 'waiting';
  }

  function typeEffort(sessionId, ask) {
    setComposerMeta(sessionId, { effortAsk: Object.assign({}, ask, { state: 'applying' }) });
    Fam.clock.after(EFFORT_CONFIRM_MS, () => {
      const now = effortAskOf(sessionId);
      if (!now || now.id !== ask.id) return;
      if (!canType(sessionId)) { setComposerMeta(sessionId, { effortAsk: Object.assign({}, ask, { state: 'queued' }) }); return; }
      const text = 'Effort set to ' + ask.level + (Fam.model.stateOf(sessionOf(sessionId)) === 'working' ? EFFORT_BUSY : '');
      Fam.store.batch(() => {
        setComposerMeta(sessionId, { effort: ask.level, effortAsk: null });
        postSystemRow(sessionId, text);
      });
      Fam.a11y.announce(text, 'polite');
    });
  }

  /** Asks the CLI for `level`; false when it is the one shown already. While nothing can be typed the choice waits (releaseEfforts). */
  function setEffort(sessionId, level) {
    if (level === effortOf(sessionId)) return false;
    const ask = { id: Fam.id('effort'), level };
    if (canType(sessionId)) typeEffort(sessionId, ask);
    else setComposerMeta(sessionId, { effortAsk: Object.assign(ask, { state: 'queued' }) });
    return true;
  }

  /** Types every choice that waited, once its session takes commands again. O(sessions with a choice). */
  function releaseEfforts() {
    Object.keys(Fam.store.get('ui.composer') || {}).forEach((sessionId) => {
      const ask = effortAskOf(sessionId);
      if (ask && ask.state === 'queued' && canType(sessionId)) typeEffort(sessionId, ask);
    });
  }
  Fam.onBoot(() => ['sessions', 'computers'].forEach((path) => Fam.store.subscribe(path, releaseEfforts)));

  const modeById = (id) => PERMISSION_MODES.find((m) => m.id === id) || PERMISSION_MODES[0];

  /** The modes the session allows, in CLI order. Falls back to the usual four while the seed has no field. */
  function availableModes(sessionId) {
    const session = sessionOf(sessionId);
    const allowed = (session && session.permissionModes) || FALLBACK_MODE_IDS;
    return PERMISSION_MODES.filter((m) => allowed.includes(m.id));
  }

  function currentModeId(sessionId) {
    const session = sessionOf(sessionId);
    return metaOf(sessionId).modeId || (session && session.permissionMode) || DEFAULT_MODE_ID;
  }

  /** One confirmation naming the effect; no biometric for a mode switch (owner decision, brief §9). Cancel, Esc and a tap outside keep the mode. */
  function approveChange(mode) {
    return Fam.ui.confirm({ title: 'Change to ' + mode.label + '?', text: mode.effect, confirmLabel: 'Change', tone: mode.danger ? 'danger' : undefined });
  }

  /** Switches the session's mode; resolves true when it is set. A cancelled confirm leaves the previous mode. */
  async function requestMode(sessionId, modeId) {
    const mode = availableModes(sessionId).find((m) => m.id === modeId);
    if (!mode) return false;
    if (mode.id === currentModeId(sessionId)) return true;
    if (mode.effect && !(await approveChange(mode))) {
      Fam.a11y.announce('Mode not changed.', 'polite');
      return false;
    }
    applyModeId(sessionId, mode.id);
    return true;
  }

  /** A switch the user already confirmed elsewhere (a plan approved with auto mode): no second question. */
  function applyModeId(sessionId, modeId) {
    const mode = availableModes(sessionId).find((m) => m.id === modeId);
    if (!mode || mode.id === currentModeId(sessionId)) return;
    setComposerMeta(sessionId, { mode: mode.label, modeId: mode.id });
    postSystemRow(sessionId, 'Permission mode: ' + mode.label);
    Fam.a11y.announce('Mode: ' + mode.label, 'polite');
  }

  /** Shift+Tab: the next mode the session allows after the current one (wraps). */
  function cycleMode(sessionId) {
    const list = availableModes(sessionId);
    const at = list.findIndex((m) => m.id === currentModeId(sessionId));
    return requestMode(sessionId, list[(at + 1) % list.length].id);
  }

  // ---- Composer view -----------------------------------------------------------------------------------------------

  function footerButton(content, label, className) {
    return h('button', { class: 'chat02-btn ' + (className || ''), type: 'button', title: label, aria: { label } }, content);
  }

  const chipText = (cls, text) => h('span', { class: cls }, text);

  /** One box, two rows: the text row, then the footer (+ / agents model·effort ... clock mode Stop Send, with a ⋮ for overflow). */
  function buildView(opts) {
    const hintId = Fam.id('chat02-hint');
    const queueList = h('ul', { class: 'chat02-queue', aria: { label: 'Queued messages' }, hidden: true });
    const context = h('div', { class: 'chat02-context', hidden: true });
    const field = h('textarea', {
      class: 'chat02-field', rows: 1, placeholder: opts.placeholder, autocomplete: 'off', autocapitalize: 'sentences',
      enterkeyhint: 'enter', aria: { label: 'Message', describedby: hintId },
    });
    const hint = h('p', { class: 'chat02-hint', id: hintId, hidden: true });
    const shellNote = h('p', { class: 'chat02-shellnote', hidden: true });
    const shellChip = h('button', { class: 'chat02-shellchip', type: 'button', aria: { label: 'Shell mode. Leave shell mode' } },
      h('span', { class: 'chat02-shellchip__sym', 'aria-hidden': 'true' }, '$'), h('span', { 'aria-hidden': 'true' }, 'Shell'), Fam.icon('close', { size: 14 }));
    const shellOn = h('span', { class: 'chat02-shellbar__on' });
    const shellBar = h('div', { class: 'chat02-shellbar', hidden: true }, shellChip, shellOn);
    const plus = footerButton(Fam.icon('add'), 'Add to message', 'chat02-btn--plus');
    plus.setAttribute('aria-haspopup', 'menu');
    const slash = footerButton(h('span', { class: 'chat02-slash', 'aria-hidden': 'true' }, '/'), 'Commands', 'chat02-btn--slash');
    const usage = Fam.lib.chat.context;
    const ringGlyph = usage.ring(usage.get(opts.sessionId));
    const ringPercent = h('span', { class: 'chat02-ring__pct', 'aria-hidden': 'true' });
    const ring = footerButton([ringGlyph.el, ringPercent], 'Context', 'chat02-btn--ring');
    ring.setAttribute('aria-haspopup', 'dialog');
    const agents = h('button', { class: 'chat02-chip chat02-agents', type: 'button', hidden: true });
    const digest = h('button', { class: 'chat02-chip chat02-digest', type: 'button', hidden: true, aria: { haspopup: 'dialog' } });
    const model = h('button', { class: 'chat02-chip chat02-model', type: 'button' });
    const more = footerButton(Fam.icon('kebab-vertical'), 'More composer options', 'chat02-btn--more');
    more.hidden = true;
    more.setAttribute('aria-haspopup', 'menu');
    const clock = h('button', { class: 'chat02-clock', type: 'button', hidden: true, aria: { haspopup: 'dialog' } });
    const logCount = h('span', { class: 'chat02-log__count', 'aria-hidden': 'true', hidden: true });
    const log = footerButton([Fam.icon('pass'), logCount], 'Approvals', 'chat02-btn--log');
    log.hidden = true;
    log.setAttribute('aria-haspopup', 'dialog');
    const modeBtn = h('button', { class: 'chat02-modebtn', type: 'button', aria: { haspopup: 'dialog' } });
    const stop = footerButton(h('span', { class: 'chat02-stopglyph', 'aria-hidden': 'true' }), 'Stop this turn', 'chat02-btn--stop');
    stop.hidden = true;
    const queueBtn = footerButton(Fam.icon('clockface'), 'Queue message', 'chat02-btn--queue');
    queueBtn.hidden = true;
    const send = footerButton(Fam.icon('send'), 'Send', 'chat02-btn--send');
    const footer = h('div', { class: 'chat02-footer' }, plus, slash, ring, agents, digest, model, more, h('span', { class: 'chat02-spacer' }), log, clock, modeBtn, stop, queueBtn, send);
    const box = h('div', { class: 'chat02-box' }, context, shellBar, field, hint, shellNote, footer);
    const readOnlyAction = h('button', { class: 'chat02-readonly__action', type: 'button', hidden: true });
    const readOnly = h('div', { class: 'chat02-readonly', tabindex: '-1', hidden: true }, Fam.icon('eye', { size: 16 }), h('span', { class: 'chat02-readonly__text' }), readOnlyAction);
    const root = h('div', { class: 'chat02', dataset: { mode: 'normal' } }, box, readOnly);
    (opts.queueHost || root).prepend(queueList);
    return { root, queueList, context, field, hint, shellNote, shellChip, shellOn, shellBar, footer, plus, slash, ring, ringGlyph, ringPercent, agents, digest, model, more, log, logCount, clock, modeBtn, stop, queueBtn, send, box, readOnly, readOnlyAction };
  }

  function labelButton(btn, label) {
    btn.setAttribute('aria-label', label);
    btn.title = label;
  }

  /** Text edits of the message field. Every edit goes through replaceRange so the draft and controls stay in sync. */
  // `toDraft` runs before every insert the app makes: it goes into the user's own draft, never into a recalled prompt.
  function createFieldEditor(field, onChange, cwdOf, toDraft) {
    function stripControlCharacters() {
      const raw = field.value;
      const clean = sanitize(raw);
      if (clean === raw) return;
      const caret = sanitize(raw.slice(0, field.selectionStart)).length;
      field.value = clean;
      field.setSelectionRange(caret, caret);
    }

    function replaceRange(from, to, insert) {
      const next = applyInsertion(field.value, from, to, insert);
      field.value = next.text;
      field.setSelectionRange(next.caret, next.caret);
      onChange();
      field.focus();
    }

    function insertAtCaret(text) {
      toDraft();
      const caret = field.selectionStart;
      const gap = caret > 0 && !WHITESPACE_RE.test(field.value[caret - 1]) ? ' ' : '';
      replaceRange(caret, field.selectionEnd, gap + sanitize(text));
    }

    function insertMention(path, triggerIndex) {
      toDraft();
      const token = mentionToken(sanitize(path), cwdOf()) + ' ';
      if (triggerIndex !== null && field.value[triggerIndex] === '@') replaceRange(triggerIndex, triggerIndex + 1, token);
      else insertAtCaret(token);
    }

    /** Replaces the typed "/" (or inserts at the start when none was typed) by the command, or by nothing when it opens a screen. */
    function applyCommand(result, triggerIndex) {
      toDraft();
      const typed = triggerIndex !== null && field.value[triggerIndex] === '/';
      const from = typed ? triggerIndex : 0;
      replaceRange(from, typed ? from + 1 : from, result.opensTerminal || result.opensModel ? '' : result.command + ' ');
    }

    return { stripControlCharacters, replaceRange, insertAtCaret, insertMention, applyCommand };
  }

  /** The dialog that edits a held message. It may be sent while the dialog is open: then it says so and the text stays selectable and copyable. */
  function openQueueEdit(cfg, item, onSaved) {
    const field = h('textarea', { class: 'chat02-edit__field', rows: 4, aria: { label: 'Queued message' }, dataset: { autofocus: '' } });
    field.value = item.text;
    const gone = h('p', { class: 'chat02-edit__gone', role: 'status' });
    const cancel = Fam.ui.button({ label: 'Cancel', variant: 'text', onClick: () => handle.close() });
    const save = Fam.ui.button({ label: 'Save', variant: 'filled', onClick: saveEdit });
    const body = h('div', { class: 'chat02-edit' }, field, gone, h('div', { class: 'chat02-edit__buttons' }, cancel, save));
    const handle = Fam.ui.dialog({ title: 'Edit queued message', body, dismissible: true });
    const stillHeld = () => (Fam.store.get(cfg.path) || []).some((q) => q.id === item.id);

    function sync() {
      const sent = !stillHeld();
      save.hidden = sent;
      save.disabled = !field.value.trim();
      field.readOnly = sent;
      gone.textContent = sent ? 'This message was already sent.' : '';
      if (sent) cancel.textContent = 'Close';
    }

    function saveEdit() {
      const text = sanitize(field.value).trim();
      if (!text || !stillHeld()) return;
      // A digest answer that was rewritten no longer answers that revision of the question.
      Fam.store.patchById(cfg.path, item.id, text === item.text ? { text } : { text, digest: null });
      handle.close();
      onSaved();
    }

    field.addEventListener('input', sync);
    const off = Fam.store.subscribe(cfg.path, sync);
    handle.closed.then(off);
    sync();
    return handle;
  }

  /**
   * Messages held by the Queue button (or because nothing may be written to the session yet): kept in the store and drawn as the last blocks of the
   * transcript. chat-09 sends them by themselves. O(n) per redraw in the number of held messages.
   */
  function createQueue(ctx, scope, cfg) {
    const read = () => Fam.store.get(cfg.path) || [];
    const expanded = new Set();
    let drawn = '';

    const previewOf = (text) => Fam.text.truncate(Fam.text.prose(text).replace(/\s+/g, ' '), QUEUE_PREVIEW_CHARS);

    /** Why Send now is off: the same reasons that keep the queue from flushing. Null while a send may happen (a working turn is not a reason). */
    function gateReason() {
      if (cfg.holdReason()) return cfg.holdReason();
      return cfg.isOffline() ? 'Not connected to ' + cfg.computerName() + '.' : null;
    }

    /** "Show more" exists only while the clamped text hides something. */
    function fold(text, more, id) {
      const open = expanded.has(id);
      text.dataset.open = String(open);
      more.hidden = !open && text.scrollHeight <= text.clientHeight + 1;
    }

    const sizes = new ResizeObserver((entries) => entries.forEach((e) => {
      const more = e.target.nextElementSibling;
      const was = more.hidden;
      fold(e.target, more, e.target.closest('li').dataset.id);
      if (more.hidden !== was) cfg.onResized();
    }));
    scope.onDispose(() => sizes.disconnect());

    function itemBlock(item, index, total, reason) {
      const kind = item.shell || item.compact ? 'command' : 'message';
      const act = (label, onClick, disabled = false) => {
        const button = Fam.ui.button({ label, variant: 'text', disabled, onClick });
        button.classList.add('chat02-queue__act');
        button.dataset.act = label;
        button.setAttribute('aria-label', label + ' queued ' + kind + ': ' + previewOf(item.text));
        if (disabled && reason) button.title = reason;
        return button;
      };
      const text = h('span', { class: 'chat02-queue__text' }, (item.shell ? SHELL_QUEUE_PREFIX : '') + Fam.text.prose(item.text));
      const more = h('button', { type: 'button', class: 'chat02-queue__more' }, expanded.has(item.id) ? 'Show less' : 'Show more');
      more.hidden = true;
      more.addEventListener('click', () => {
        if (!expanded.delete(item.id)) expanded.add(item.id);
        more.textContent = expanded.has(item.id) ? 'Show less' : 'Show more';
        fold(text, more, item.id);
      });
      // A held compaction has no text to edit and cannot run before the turn ends: it can only be taken back. What a takeover
      // kept (`manual`) goes only on "Send now", a compaction too.
      const waiting = item.manual ? HELD_TEXT : (item.compact ? Fam.lib.chat.turns.compactLaterText(cfg.sessionId) : null);
      // One line says what the message waits for; offline adds which computer.
      const plain = cfg.isOffline() ? 'Will send when connected' : reason || 'Queued';
      const tag = waiting || plain;
      const why = reason && tag !== reason && (!item.compact || item.manual) ? reason : null;
      const li = h('li', { class: 'chat02-queue__item', dataset: { id: item.id, shell: item.shell ? 'true' : null } },
        h('div', { class: 'chat02-queue__bubble' }, h('span', { class: 'fam-sr-only' }, 'Queued ' + kind + ' ' + (index + 1) + ' of ' + total + ': '), text, more),
        h('div', { class: 'chat02-queue__foot' }, h('span', { class: 'chat02-queue__tag' }, tag),
          h('div', { class: 'chat02-queue__actions' },
            item.compact && !item.manual ? null : act('Send now', () => sendNow(item), Boolean(reason)),
            item.compact ? null : act('Edit', () => openQueueEdit(cfg, item, () => focusAction(item.id, 'Edit'))),
            act('Remove', () => { Fam.store.removeById(cfg.path, item.id); ctx.announce('Queued ' + kind + ' removed.', 'polite'); cfg.focusField(); }))),
        why ? h('span', { class: 'chat02-queue__why' }, why) : null);
      return { li, text };
    }

    function focusAction(id, label) {
      const li = Array.from(cfg.listEl.children).find((el) => el.dataset.id === id);
      const button = li && li.querySelector('[data-act="' + label + '"]');
      if (button) button.focus(); else cfg.focusField();
    }

    function render() {
      const items = read();
      const reason = gateReason();
      const key = JSON.stringify([reason, cfg.isOffline(), cfg.isReadOnly(), items.map((i) => [i.id, i.text, Boolean(i.shell), Boolean(i.manual)])]);
      if (key === drawn) return; // a store change that moves nothing here must not rebuild the blocks under a focused button
      drawn = key;
      sizes.disconnect();
      Fam.clear(cfg.listEl);
      cfg.listEl.hidden = cfg.isReadOnly() || items.length === 0;
      items.forEach((item, index) => {
        const block = itemBlock(item, index, items.length, reason);
        cfg.listEl.append(block.li);
        // Folded now, not on the next frame: a snap to the end that follows must already count "Show more".
        fold(block.text, block.text.nextElementSibling, item.id);
        sizes.observe(block.text);
      });
    }

    /** The block leaves and the bubble arrives in one store change, so nothing shows twice or flashes. */
    function release(item, extra) {
      Fam.store.batch(() => {
        Fam.store.removeById(cfg.path, item.id);
        cfg.deliver(item.text, Boolean(item.shell), item.digest, extra);
      });
    }

    /** Send now: goes out at once through the same guarded send path, without waiting for the turn to end. A second tap finds nothing to send. */
    function sendNow(item) {
      const held = read().find((q) => q.id === item.id);
      if (!held || gateReason()) return;
      if (held.compact) {
        Fam.store.removeById(cfg.path, held.id);
        cfg.compact();
      } else {
        ctx.announce('Sending now.', 'polite');
        release(held, { now: true });
      }
      cfg.focusField();
    }

    function enqueue(text, shell) {
      Fam.store.append(cfg.path, shell ? { id: Fam.id('chat02-q'), text, shell: true } : { id: Fam.id('chat02-q'), text });
      ctx.announce(shell ? 'Command queued. It runs when the turn ends.' : 'Message queued.', 'polite');
      cfg.onQueued();
    }

    return { render, enqueue };
  }

  /**
   * Whether the caret stands on the first (or last) drawn line of the box, wrapped lines included (familiar-vscode F-089): the text is
   * laid out in a copy of the box and the lines of the caret and of that end are compared. O(length) per arrow press.
   */
  function onEdgeLine(field, edge) {
    const caret = field.selectionStart;
    const beside = edge === 'first' ? field.value.slice(0, caret) : field.value.slice(caret);
    if (beside.includes('\n')) return false;
    if (!beside) return true;
    const style = getComputedStyle(field);
    const marker = () => h('span', null, '\u200b');
    const at = marker();
    const end = marker();
    const copy = h('div', { class: 'chat02-measure', 'aria-hidden': 'true' },
      edge === 'first' ? end : null, field.value.slice(0, caret), at, field.value.slice(caret), edge === 'first' ? null : end);
    ['font', 'letterSpacing', 'lineHeight', 'paddingLeft', 'paddingRight', 'wordBreak', 'overflowWrap'].forEach((name) => { copy.style[name] = style[name]; });
    copy.style.width = field.clientWidth + 'px';
    field.parentElement.append(copy);
    const same = at.offsetTop === end.offsetTop;
    copy.remove();
    return same;
  }

  /**
   * Prompt recall (familiar-vscode F-089). Hardware keyboard: Up on the first line walks back through the messages sent in this chat,
   * newest first; Down on the last line walks forward and past the newest gives the draft back. Touch: a long press on the empty box
   * (or "Previous prompts" in "+") opens the list (SC-104). A recalled text is never sent and never stored as the draft.
   */
  function createRecall(cfg) {
    const { field } = cfg;
    let at = -1; // -1: the box holds the draft
    let draft = '';
    let list = [];
    let timer = null;
    let touch = false;

    const reset = () => { at = -1; };

    function show(text, caret) {
      field.value = text;
      field.setSelectionRange(caret === 'start' ? 0 : text.length, caret === 'start' ? 0 : text.length);
      cfg.show();
    }

    function older() {
      if (at < 0) { list = Fam.lib.chat.messageHistory.prompts(cfg.sessionId); draft = field.value; }
      if (at + 1 >= list.length) return false;
      at += 1;
      show(list[at].text, 'start');
      return true;
    }

    function newer() {
      at -= 1;
      show(at < 0 ? draft : list[at].text, 'end');
    }

    /** Puts the draft back, for text that is about to be added to the box. */
    function restore() {
      if (at < 0) return;
      at = -1;
      show(draft, 'end');
    }

    /** True when the key was used for recall. */
    function onKey(event) {
      const plain = !(event.altKey || event.ctrlKey || event.metaKey || event.shiftKey);
      if (!plain || event.isComposing || !cfg.hardwareKeyboard() || !cfg.enabled() || field.selectionStart !== field.selectionEnd) return false;
      let used = false;
      if (event.key === 'ArrowUp' && onEdgeLine(field, 'first')) used = older();
      else if (event.key === 'ArrowDown' && at >= 0 && onEdgeLine(field, 'last')) { newer(); used = true; }
      if (used) event.preventDefault();
      return used;
    }

    function cancelPress() {
      if (timer !== null) clearTimeout(timer);
      timer = null;
    }

    const pressable = () => !field.value && cfg.enabled();

    function pick() {
      cancelPress();
      return cfg.choose();
    }

    function wire() {
      // Input-gesture timer (a real press duration, as in Fam.ui.contextMenu), not simulated behaviour.
      cfg.scope.listen(field, 'pointerdown', (event) => {
        touch = event.pointerType === 'touch';
        if (touch && pressable()) timer = setTimeout(() => { timer = null; cfg.choose(); }, Fam.config.longPressMs);
      });
      ['pointerup', 'pointermove', 'pointercancel', 'pointerleave'].forEach((type) => cfg.scope.listen(field, type, cancelPress));
      cfg.scope.listen(field, 'contextmenu', (event) => {
        if (!touch || !pressable()) return;
        event.preventDefault();
        pick();
      });
      cfg.scope.onDispose(cancelPress);
    }

    return { reset, restore, onKey, pick, wire };
  }

  function createComposer(ctx, container, opts) {
    const sessionId = opts.sessionId;
    const scope = Fam.createScope();
    const view = buildView(opts);
    const { root, field } = view;
    const state = { mode: 'normal', shell: false, shellRefusal: '', lastValue: '', picking: false, wasWorking: false, clockKey: null, layoutQueued: false, shownImages: 0 };
    const paths = { draft: 'ui.drafts.' + sessionId, queue: 'ui.queue.' + sessionId, meta: 'ui.composer.' + sessionId, context: 'ui.context.' + sessionId, shell: 'ui.shell.' + sessionId };
    const shellLib = () => Fam.lib.system.shellMode;

    const storeWorking = () => {
      const session = (Fam.store.get('sessions') || []).find((s) => s.id === sessionId);
      return Boolean(session) && Fam.model.shownStateOf(session) === 'working';
    };
    const isWorking = () => state.mode === 'working' || storeWorking();
    const messageText = () => sanitize(field.value).trim();
    const hold = () => Fam.lib.chat.turns.holdOf(sessionId);
    const attachments = () => Fam.store.get(paths.context) || [];
    const images = () => Fam.lib.system.images;
    const hardwareKeyboard = () => Fam.store.get('ui.hardwareKeyboard') === true;
    const enterSends = () => Fam.lib.system.settings.get('app.enterSends');

    // -- sync of the controls with the field, mode and store
    function syncControls() {
      const text = messageText();
      const working = isWorking();
      const shell = state.shell;
      const avail = shellLib().availability(sessionId);
      const bang = !shell && text.startsWith(shellLib().LEAD);
      const canSend = Boolean(text) && !bang && (!shell || avail.ok);
      const held = !shell && Boolean(hold());
      field.placeholder = shell ? (working ? SHELL_QUEUE_PLACEHOLDER : SHELL_PLACEHOLDER)
        : (state.mode === 'offline' && OFFLINE_PLACEHOLDER) || (working ? QUEUE_PLACEHOLDER : opts.placeholder);
      view.send.disabled = !canSend;
      view.send.hidden = text ? held : working;
      view.queueBtn.hidden = shell || bang || !text || !(working || held);
      view.stop.hidden = !working;
      labelButton(view.send, shell ? (working || hold() ? 'Queue command' : 'Run command') : 'Send');
      const hint = shellHint({ shell, bang, avail, text });
      renderShell(working);
      view.hint.hidden = !hint;
      if (hint) { view.hint.textContent = hint.text; view.hint.dataset.tone = hint.tone; }
      renderClock();
      layoutFooter();
    }

    /** The single warning line: the shell warnings only (refusal, "!" message, card waiting, multi-line paste). Message size and queue length have no limit (DEC-150). */
    function shellHint(info) {
      if (info.bang) return { tone: 'error', text: state.shellRefusal || BANG_HINT };
      if (!info.shell) return null;
      if (!info.avail.ok) return { tone: 'error', text: info.avail.reason };
      const warning = shellLib().pasteWarning(info.text, shellLib().computerName(sessionId));
      return warning ? { tone: 'warning', text: warning } : null;
    }

    /** The Shell bar, the code-type field and the neutral one-line fact (queued behind the running turn). */
    function renderShell(working) {
      const shell = state.shell;
      root.dataset.shell = shell ? 'true' : 'false';
      view.box.dataset.shell = shell ? 'true' : 'false';
      view.shellBar.hidden = !shell;
      field.classList.toggle('chat02-field--shell', shell);
      const notes = shell ? [shellLib().queuedNote(working)].filter(Boolean) : [];
      view.shellNote.hidden = notes.length === 0;
      view.shellNote.textContent = notes.join(' · ');
      view.shellOn.textContent = shell ? 'on ' + shellLib().computerName(sessionId) : '';
    }

    function applyMode() {
      const readOnly = state.mode === 'readonly';
      root.dataset.mode = readOnly ? 'readonly' : state.mode;
      view.box.hidden = readOnly;
      view.readOnly.hidden = !readOnly;
      const avail = shellLib().availability(sessionId);
      if (state.shell && !avail.ok && avail.kind !== 'card') leaveShell(avail.reason);
      queue.render();
      syncControls();
    }

    // -- field text and draft
    function commitField() {
      state.lastValue = field.value;
      Fam.store.set(paths.draft, field.value);
      if (images().pending(sessionId, field.value).length !== state.shownImages) renderContext();
      syncControls();
    }

    const editor = createFieldEditor(field, commitField, () => (sessionOf(sessionId) || {}).cwd, () => recall.restore());

    const recall = createRecall({
      scope, field, sessionId,
      enabled: () => !state.shell && state.mode !== 'readonly',
      hardwareKeyboard,
      show: () => { state.lastValue = field.value; renderContext(); syncControls(); },
      choose: async () => {
        if (state.picking) return; // a long press reports itself twice (the timer and the context menu)
        const result = await pick('SC-104', root, { recall: true });
        if (scope.disposed) return;
        if (result && result.text) putDraft(result.text);
        else field.focus();
      },
    });

    /** Shell state (system-16). Entering is refused where Send is refused (read-only, offline); a waiting card still lets the command be typed, not sent. */
    function enterShell() {
      if (state.shell) return true;
      const avail = shellLib().availability(sessionId);
      if (!avail.ok && avail.kind !== 'card') {
        state.shellRefusal = avail.reason;
        syncControls();
        ctx.announce(avail.reason, 'assertive');
        return false;
      }
      state.shell = true;
      state.shellRefusal = '';
      Fam.store.set(paths.shell, true);
      syncControls();
      ctx.announce('Shell mode. The text runs as a command on ' + shellLib().computerName(sessionId) + '. Backspace on an empty box or Escape leaves it.', 'polite');
      return true;
    }

    function leaveShell(reason) {
      if (!state.shell) return;
      state.shell = false;
      Fam.store.set(paths.shell, false);
      syncControls();
      ctx.announce(reason ? 'Shell mode ended. ' + reason : 'Shell mode off.', 'polite');
    }

    function openTerminal(command) {
      if (opts.onOpenTerminal) opts.onOpenTerminal(command);
      else Fam.router.setSupport('SC-16', { sessionId });
      ctx.announce(command + ' opens in Terminal.', 'polite');
    }

    // -- overlays: SC-21, SC-22, SC-23, SC-64, SC-72
    async function pick(screenId, anchor, extra) {
      if (state.picking || !Fam.screens.has(screenId)) return undefined;
      state.picking = true;
      try {
        return await Fam.ui.open(screenId, Object.assign({ sessionId, anchor }, extra)).closed;
      } finally {
        state.picking = false;
      }
    }

    async function applyCommandResult(result, triggerIndex) {
      editor.applyCommand(result, triggerIndex);
      if (result.opensTerminal) openTerminal(result.command);
      else if (result.opensModel) await pick('SC-23', view.modeBtn);
    }

    const isTypedSlash = (index) => index !== null && field.value[index] === '/';

    async function openPicker(kind, triggerIndex, params) {
      const result = await pick(kind === '@' ? 'SC-21' : 'SC-22', root, params);
      if (scope.disposed) return;
      if (result && kind === '/' && result.shell) {
        if (isTypedSlash(triggerIndex)) editor.replaceRange(triggerIndex, triggerIndex + 1, '');
        enterShell();
        field.focus();
      } else if (result && kind === '@' && result.path) editor.insertMention(result.path, triggerIndex);
      else if (result && kind === '/' && result.command) await applyCommandResult(result, triggerIndex);
      else if (result && result.handled && isTypedSlash(triggerIndex)) editor.replaceRange(triggerIndex, triggerIndex + 1, '');
      else field.focus();
    }

    /** A bare command that has a view on the phone, or a reason to stay in the terminal, opens it and is not sent (files-17). */
    function openCommand(name) {
      field.value = '';
      commitField();
      return Fam.lib.chat.commands.open(name, sessionId, async (screen, params) => {
        if (screen === 'SC-22') { await openPicker('/', null, params); return; }
        await pick(screen, screen === 'SC-88' ? anchorFor(view.ring) : root, params);
        if (!scope.disposed) field.focus();
      });
    }

    /** The command to open instead of sending, or '': never with a file or a picture, which make it a message. */
    const commandToOpen = () => (attachments().length || images().pending(sessionId, field.value).length ? '' : Fam.lib.chat.commands.bare(messageText()));

    /** SC-72 (US-190, H-04): the photo becomes the token `[Image #N]` in the text and a chip with its thumbnail; there is no cap on the number or the size. */
    async function openAttach() {
      const result = await pick('SC-72', root);
      if (scope.disposed) return;
      if (result && result.photo) {
        const image = images().attach(sessionId, Object.assign({}, result.photo, { path: result.path }));
        editor.insertAtCaret(image.token + ' ');
        renderContext();
      }
      field.focus();
    }

    async function attachProjectFile() {
      const result = await pick('SC-21', root);
      if (scope.disposed) return;
      if (result && result.path) Fam.store.append(paths.context, { id: Fam.id('chat02-ctx'), path: result.path });
      field.focus();
    }

    /** SC-99 (owner feedback 2026-12-22): a side question about this session, not added to the conversation. Never queued behind a running turn. */
    async function openSideQuestion(question) {
      await pick('SC-99', root, { question });
      if (!scope.disposed) field.focus();
    }

    /** The "Shell command" row of the + menu: disabled with its reason where Send is refused. */
    function shellMenuItem() {
      const avail = shellLib().availability(sessionId);
      const blocked = !avail.ok && avail.kind !== 'card';
      return {
        label: 'Shell command', icon: 'terminal', hint: blocked ? avail.reason : '! runs a command on ' + shellLib().computerName(sessionId),
        disabled: blocked, onClick: () => { enterShell(); field.focus(); },
      };
    }

    function openPlusMenu() {
      Fam.ui.menu({
        anchor: view.plus, title: 'Add to message',
        items: [
          { label: 'Attach file', icon: 'file', onClick: attachProjectFile },
          { label: 'Attach photo', icon: 'file-media', onClick: openAttach },
          { label: 'Mention a file', icon: 'mention', onClick: () => (opts.onOpenMention ? opts.onOpenMention() : openPicker('@', null)) },
          { separator: true },
          { label: 'Previous prompts', icon: 'history', disabled: state.shell, onClick: () => recall.pick() },
          { label: 'Side question', icon: 'comment', onClick: () => openSideQuestion('') },
          shellMenuItem(),
        ],
      });
    }

    /** The control a popover anchors to: the control itself, or the ⋮ button while that control sits in the ⋮ menu. */
    const anchorFor = (el) => (el.dataset.overflow === 'true' ? view.more : el);

    async function openOverlayFrom(screenId, control) {
      await pick(screenId, anchorFor(control));
      if (!scope.disposed && Fam.shell.keyboardActive()) anchorFor(control).focus(); // no focus ring after a touch or mouse pick
    }

    const openModelSheet = () => openOverlayFrom('SC-23', view.model);
    const openAgentsSheet = () => openOverlayFrom('SC-85', view.agents);
    const openDigestSheet = () => openOverlayFrom('SC-102', view.digest);
    const openApprovals = () => openOverlayFrom('SC-108', view.log);
    const openContextPopover = () => openOverlayFrom('SC-88', view.ring);
    const openCacheLifetime = () => openOverlayFrom('SC-105', view.clock);

    async function openModeSheet() {
      await pick('SC-64', view.modeBtn);
      if (!scope.disposed) view.modeBtn.focus();
    }

    // -- context chips (attachments) and the mode button
    function renderContext() {
      const items = attachments();
      const shots = images().pending(sessionId, field.value);
      state.shownImages = shots.length;
      Fam.clear(view.context);
      items.forEach((item) => {
        view.context.append(Fam.ui.chip({
          label: Fam.text.safe(Fam.path.basename(item.path)), fileName: Fam.path.basename(item.path), removable: true,
          onRemove: () => Fam.store.removeById(paths.context, item.id),
        }));
      });
      shots.forEach((shot) => view.context.append(h('span', { class: 'chat02-imgchip' },
        h('img', { class: 'chat02-imgchip__thumb', src: images().thumbSrc(shot), alt: '', width: 32, height: 32 }),
        h('span', { class: 'chat02-imgchip__label' }, images().tokenOf(shot.n) + ' ' + Fam.text.safe(shot.name)),
        h('button', { type: 'button', class: 'chat02-imgchip__remove', aria: { label: 'Remove ' + images().tokenOf(shot.n) },
          on: { click: () => { recall.restore(); field.value = images().remove(sessionId, shot.n, field.value); commitField(); renderContext(); field.focus(); } } }, Fam.icon('close', { size: 12 })))));
      const count = items.length + shots.length;
      view.context.append(h('span', { class: 'chat02-ctxcount' }, count + ' attached'));
      view.context.hidden = count === 0;
    }

    const labelsShown = () => Fam.layout.get().width >= Fam.config.breakpoints.expanded;

    function renderModeButton() {
      const mode = modeById(currentModeId(sessionId));
      Fam.clear(view.modeBtn);
      view.modeBtn.className = 'chat02-modebtn ' + modeClass(mode.id);
      view.modeBtn.dataset.labeled = String(labelsShown());
      view.modeBtn.append(Fam.icon(modeIcon(mode.id)), h('span', { class: 'chat02-modebtn__label' }, mode.label), Fam.icon('chevron-down', { size: 12 }));
      view.modeBtn.setAttribute('aria-label', 'Mode: ' + mode.label);
      view.modeBtn.title = 'Mode: ' + mode.label + (hardwareKeyboard() ? ' (Shift+Tab)' : '');
      view.box.dataset.tone = mode.id;
      layoutFooter();
    }

    // -- footer chips: model and effort, agents, clock
    const sessionNow = () => sessionOf(sessionId) || {};
    const modelName = () => modelOf(sessionId);
    const effortName = () => effortText(sessionId);
    const plural = (n, word) => n + ' ' + word + (n === 1 ? '' : 's');

    function renderModel() {
      Fam.clear(view.model);
      view.model.append(chipText('chat02-model__name', modelName()), chipText('chat02-model__effort', effortName()));
      view.model.setAttribute('aria-label', 'Model: ' + modelName() + ', effort ' + effortName() + '. Change');
      layoutFooter();
    }

    /**
     * Glyph and number on a phone (the live agents and background tasks while any runs, else all agents); from 840 dp the sentence, which with a
     * background task is the live count alone ("4 running") so the footer keeps its room; the accessible name is the full sentence of chat-17
     * (H-10: the main agent is not counted, Running only on evidence). Brand colour while one runs, muted otherwise, hidden when no agent ever
     * ran and no task runs.
     */
    function renderAgents() {
      const { running, total, tasks } = Fam.lib.chat.agents.counts(sessionId);
      const live = running + tasks;
      const sentence = Fam.lib.chat.agents.sentence(sessionId);
      view.agents.hidden = total === 0 && tasks === 0;
      view.agents.dataset.running = String(live > 0);
      view.agents.dataset.labeled = String(labelsShown());
      Fam.clear(view.agents);
      view.agents.append(Fam.icon('hubot', { size: 14 }), chipText('chat02-agents__count', String(live || total)), chipText('chat02-agents__word', tasks ? live + ' running' : sentence));
      view.agents.setAttribute('aria-label', sentence + '. Open');
      layoutFooter();
    }

    /**
     * The decision digest chip (system-17): glyph and count ("3", "99+" above 99), the word from 840 dp ("3 waiting"); a 7 px dot while a question waits;
     * quiet (muted, "2 decided") while only unseen decisions stand; hidden at 0 and 0. Opens SC-102.
     */
    function renderDigest() {
      const info = Fam.lib.system.digest.chip(sessionId);
      view.digest.hidden = !info.show;
      view.more.dataset.dot = String(info.waiting > 0 && moved.has('digest'));
      if (!info.show) { layoutFooter(); return; }
      const count = info.quiet ? info.decided : info.waiting;
      view.digest.dataset.quiet = String(info.quiet);
      view.digest.dataset.labeled = String(labelsShown());
      Fam.clear(view.digest);
      view.digest.append(Fam.icon('checklist', { size: 14 }), chipText('chat02-digest__count', count > DIGEST_COUNT_MAX ? DIGEST_COUNT_MAX + '+' : String(count)),
        chipText('chat02-digest__word', info.quiet ? 'decided' : 'waiting'), ...(info.quiet ? [] : [h('span', { class: 'chat02-digest__dot', 'aria-hidden': 'true' })]));
      view.digest.setAttribute('aria-label', info.quiet ? plural(info.decided, 'decision') + ' decided. Open the list' : plural(info.waiting, 'decision') + ' waiting. Open the list');
      layoutFooter();
    }

    /** The Approvals button (sessions-13, SC-108): there while the popup holds something, with the count of what it has not shown yet. */
    function renderLog() {
      const info = Fam.lib.sessions.approvals.log(sessionId);
      const name = 'Approvals' + (info.fresh ? ', ' + info.fresh + ' new' : '');
      view.log.hidden = !info.note && !info.done.length;
      view.logCount.hidden = !info.fresh;
      view.logCount.textContent = info.fresh ? String(info.fresh) : '';
      labelButton(view.log, name);
      layoutFooter();
    }

    /**
     * The prompt-cache clock ("4m", DEC-146, DEC-156): sessions-16 decides state and minutes from the transcript (full lifetime while a turn works,
     * then a countdown from the last real reply; hidden with nothing to show). Cooling is emphasised, cold shows a glyph and no number. Its width
     * changes with the text and its presence, so the footer is measured again then.
     */
    function renderClock() {
      const clock = Fam.lib.sessions.cacheClock;
      const result = clock.compute(Fam.store.get('transcripts.' + sessionId), { now: Fam.clock.now(), working: isWorking() });
      const key = result.state + ':' + result.minutes;
      if (key === state.clockKey) return;
      state.clockKey = key;
      const show = result.state !== 'hidden';
      view.clock.hidden = !show;
      view.clock.dataset.state = result.state;
      if (show) {
        const label = clock.describe(result);
        Fam.clear(view.clock);
        view.clock.append(Fam.icon(result.state === 'cold' ? 'circle-slash' : 'clockface', { size: 14 }), ...(result.state === 'cold' ? [] : [chipText('chat02-clock__text', result.minutes + 'm')]));
        view.clock.title = label;
        view.clock.setAttribute('aria-label', label);
        view.clock.setAttribute('aria-description', CLOCK_ACTION);
      }
      layoutFooter();
    }

    // -- context ring (chat-13): redraws on the store's `context.<sessionId>`
    const contextInfo = () => Fam.lib.chat.context.get(sessionId);

    function renderRing() {
      const info = contextInfo();
      view.ringGlyph.update(info);
      view.ringPercent.textContent = Fam.lib.chat.context.percent(info.share) + '%';
      labelButton(view.ring, Fam.lib.chat.context.describe(info));
    }

    // -- priority overflow. Values show whenever they fit (addendum T4, #59); when the footer is wider than its box the
    // DEGRADE_STEPS give way one by one until it fits, then each step is tried again in the same order and kept
    // if it still fits (so a wide model chip does not take the clock with it). At most 2 * DEGRADE_STEPS.length measures.
    const movable = { clock: view.clock, model: view.model, ring: view.ring, digest: view.digest, slash: view.slash, log: view.log };
    const moved = new Set();

    const stepPresent = (step) => {
      if (step === 'percent') return true;
      if (step === 'mode') return labelsShown();
      return step === 'agents' ? labelsShown() && !view.agents.hidden : !movable[step].hidden;
    };

    function setStep(step, on) {
      if (step === 'percent') view.ring.dataset.labeled = String(!on);
      else if (step === 'mode') view.modeBtn.dataset.short = String(on);
      else if (step === 'agents') view.agents.dataset.labeled = String(!on && labelsShown());
      else if (on) { movable[step].dataset.overflow = 'true'; moved.add(step); }
      else { delete movable[step].dataset.overflow; moved.delete(step); }
      view.more.hidden = moved.size === 0;
      view.more.dataset.dot = String(moved.has('digest') && Fam.lib.system.digest.chip(sessionId).waiting > 0);
    }

    /** Measures once per task however many chips changed: every render asks, one microtask answers. */
    function layoutFooter() {
      if (state.layoutQueued) return;
      state.layoutQueued = true;
      queueMicrotask(() => {
        state.layoutQueued = false;
        if (!scope.disposed) measureFooter();
      });
    }

    function measureFooter() {
      if (!view.footer.clientWidth) return;
      // Queue never moves to the ⋮ menu; while it shows, "/" gives way first.
      const steps = view.queueBtn.hidden ? DEGRADE_STEPS : ['slash'].concat(DEGRADE_STEPS.filter((step) => step !== 'slash'));
      const fits = () => view.footer.scrollWidth <= view.footer.clientWidth;
      const applied = [];
      steps.forEach((step) => setStep(step, false));
      if (fits()) return;
      const fitted = steps.some((step) => {
        if (!stepPresent(step)) return false;
        setStep(step, true);
        applied.push(step);
        return fits();
      });
      if (!fitted) return;
      applied.forEach((step) => {
        setStep(step, false);
        if (!fits()) setStep(step, true);
      });
    }

    function digestMenuLabel() {
      const info = Fam.lib.system.digest.chip(sessionId);
      return 'Decisions' + (info.waiting ? ' \u00b7 ' + info.waiting + ' waiting' : '');
    }

    function openMoreMenu() {
      const labels = {
        clock: { label: view.clock.title, icon: 'clockface', onClick: openCacheLifetime },
        model: { label: 'Model: ' + modelName() + ' · ' + effortName(), icon: 'hubot', onClick: openModelSheet },
        ring: { label: Fam.lib.chat.context.describe(contextInfo()), icon: 'dashboard', onClick: openContextPopover },
        digest: { label: digestMenuLabel(), icon: 'checklist', onClick: openDigestSheet },
        slash: { label: 'Commands', icon: 'symbol-namespace', onClick: () => openPicker('/', null) },
        log: { label: view.log.title, icon: 'pass', onClick: openApprovals },
      };
      Fam.ui.menu({ anchor: view.more, title: 'More', items: FOOTER_OVERFLOW_ORDER.filter((k) => moved.has(k)).map((k) => labels[k]) });
    }

    // -- queue
    const queue = createQueue(ctx, scope, {
      sessionId,
      path: paths.queue,
      listEl: view.queueList,
      isReadOnly: () => state.mode === 'readonly',
      isOffline: () => shellLib().availability(sessionId).kind === 'offline',
      holdReason: () => (hold() || {}).reason,
      deliver: (text, shell, digest, extra) => deliver(text, true, shell, digest, extra),
      computerName: () => shellLib().computerName(sessionId),
      compact: () => Fam.lib.chat.turns.requestCompact(sessionId),
      onQueued: () => { if (opts.onQueued) opts.onQueued(); },
      onResized: () => { if (opts.onQueueResized) opts.onQueueResized(); },
      focusField: () => field.focus(),
    });

    /** Sends through onSend. Nothing compacts first: the CLI compacts at the start of a turn by itself (SPK-43). */
    function deliver(text, fromQueue, shell, digest, extra) {
      const meta = Object.assign({ offline: state.mode === 'offline', fromQueue, shell: Boolean(shell), digest: digest || null }, extra);
      opts.onSend(text, meta);
    }

    function onStateChange() {
      const working = isWorking();
      if (working !== state.wasWorking) {
        state.wasWorking = working;
        syncControls();
      }
      queue.render();
    }

    // -- actions
    const withAttachments = (text) => [text].concat(attachments().map((a) => mentionToken(a.path, (sessionOf(sessionId) || {}).cwd))).join('\n');

    /** Exactly /exit or /quit detaches (DEC-150, US-175): the session keeps running, nothing is sent or queued, a system row says so. */
    function detach() {
      const pty = Fam.lib.chat.pty;
      field.value = '';
      commitField();
      Fam.lib.chat.turns.append(sessionId, { type: 'system', kind: 'info', text: pty.DETACHED_TEXT });
      ctx.announce(pty.DETACHED_TEXT, 'polite');
      field.focus();
    }

    function submit() {
      if (view.send.disabled || (view.send.hidden && view.queueBtn.hidden)) return;
      if (state.shell) { submitShell(); return; }
      if (Fam.lib.chat.pty.DETACH_COMMANDS.includes(messageText())) { detach(); return; }
      const side = Fam.lib.chat.sideQuestion && Fam.lib.chat.sideQuestion.parse(messageText());
      if (side) {
        field.value = '';
        commitField();
        openSideQuestion(side.question);
        return;
      }
      const command = commandToOpen();
      if (command) { openCommand(command); return; }
      const text = takeMessage();
      // Send goes out at once, also into a running turn. A "/compact" typed then runs after the turn, as in the CLI.
      if (hold() || (isWorking() && Fam.lib.chat.turns.isCompactCommand(text))) queue.enqueue(text);
      else deliver(text, false, false, null, { now: true });
      field.focus();
    }

    /** The Queue button: hold the message until the turn ends. */
    function holdMessage() {
      if (view.queueBtn.hidden) return;
      const command = commandToOpen();
      if (command) { openCommand(command); return; }
      const text = takeMessage();
      queue.enqueue(text);
      field.focus();
    }

    /** The composed message (attachments and pictures included); the box and the chips are emptied. */
    function takeMessage() {
      const text = images().compose(sessionId, withAttachments(messageText()));
      recall.reset();
      field.value = '';
      Fam.store.set(paths.context, []);
      commitField();
      return text;
    }

    /** The same send path as a message: the same sanitiser (messageText), queued while a turn runs. Shell ends once the command is sent. */
    function submitShell() {
      const command = messageText();
      if (!command || !shellLib().availability(sessionId).ok) return;
      field.value = '';
      commitField();
      const waits = isWorking() || Boolean(hold());
      leaveShell();
      if (waits) queue.enqueue(command, true);
      else deliver(command, false, true);
      field.focus();
    }

    function interrupt() {
      if (isWorking() && opts.onInterrupt) opts.onInterrupt();
    }

    // -- events
    function onInput(event) {
      if (event.isComposing) return;
      recall.reset(); // typed over: what stands in the box is now the draft
      const before = state.lastValue;
      editor.stripControlCharacters();
      const entry = state.shell ? null : shellLib().entryFor(before, field.value, event.inputType, event.data);
      if (entry && enterShell()) {
        field.value = shellLib().stripLead(field.value);
        field.setSelectionRange(field.value.length, field.value.length);
      } else if (!field.value.startsWith(shellLib().LEAD)) {
        state.shellRefusal = '';
      }
      commitField();
      if (entry) return;
      const kind = event.inputType === 'insertText' ? triggerAt(field.value, field.selectionStart) : null;
      if (kind) openPicker(kind, field.selectionStart - 1);
    }

    /** Shift+Tab cycles modes only when the field is empty or the caret is at its very start, so focus can still move back. */
    function shouldCycleMode(event) {
      const atStart = field.selectionStart === 0 && field.selectionEnd === 0;
      return event.key === 'Tab' && event.shiftKey && hardwareKeyboard() && !event.isComposing && (!field.value || atStart);
    }

    /** US-126.2: Esc stops a running turn from 840 dp with a hardware keyboard, when no overlay or support pane is open. */
    const escStopsTurn = () => hardwareKeyboard() && Fam.layout.get().width >= Fam.config.breakpoints.expanded
      && isWorking() && !Fam.ui.topOverlay() && !Fam.router.activeSupport();

    const isCommandShortcut = (event) => hardwareKeyboard() && (event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k';

    // A key pressed elsewhere (on a card) and still held when the focus came here types nothing until it is released; Tab only passes through. An
    // Enter pressed right after a card was answered was meant for the card too: it neither sends nor queues a draft (US-035.10).
    const CARRIED_ENTER_MS = 500;
    const pressedHere = new Set();
    let handedOverAt = -Infinity;
    const keyOf = (event) => event.code || event.key;

    function isCarriedOver(event) {
      if (event.repeat) return event.key !== 'Tab' && !pressedHere.has(keyOf(event));
      pressedHere.add(keyOf(event));
      return event.key === 'Enter' && event.timeStamp - handedOverAt < CARRIED_ENTER_MS;
    }

    function onKeydown(event) {
      if (isCarriedOver(event)) { event.preventDefault(); event.stopPropagation(); return; }
      if (recall.onKey(event)) return;
      if (state.shell && event.key === 'Backspace' && !field.value && !event.isComposing) {
        event.preventDefault();
        leaveShell();
      } else if (state.shell && event.key === 'Escape' && hardwareKeyboard()) {
        event.preventDefault();
        event.stopPropagation();
        leaveShell();
      } else if (enterAction(event, enterSends(), hardwareKeyboard()) === 'send') {
        event.preventDefault();
        // A held Enter sends once.
        if (!event.repeat) submit();
      } else if (isCommandShortcut(event)) {
        event.preventDefault();
        openPicker('/', null);
      } else if (event.key === '.' && event.ctrlKey) {
        event.preventDefault();
        interrupt();
      } else if (shouldCycleMode(event)) {
        event.preventDefault();
        cycleMode(sessionId);
      } else if (event.key === 'Escape') {
        event.stopPropagation();
        if (escStopsTurn()) {
          event.preventDefault();
          interrupt();
        } else {
          view.modeBtn.focus();
        }
      }
    }

    // -- drag a file from the Files pane: the dragged row carries its project-relative path in DRAG_MIME (US-138).
    // A file or image dragged in from another app is not refused: it goes through the same Attach path as the + menu (US-138.3, US-103).
    const dragsPath = (event) => Boolean(event.dataTransfer) && Array.from(event.dataTransfer.types).includes(DRAG_MIME);
    const dragsFiles = (event) => Boolean(event.dataTransfer) && Array.from(event.dataTransfer.types).includes('Files');

    function onDragOver(event) {
      if (!(dragsPath(event) || dragsFiles(event)) || state.mode === 'readonly') return;
      event.preventDefault();
      event.dataTransfer.dropEffect = 'copy';
      view.box.dataset.drop = 'true';
    }

    function onDrop(event) {
      delete view.box.dataset.drop;
      if (state.mode === 'readonly') return;
      if (dragsFiles(event) && !dragsPath(event)) { event.preventDefault(); openAttach(); return; }
      const path = dragsPath(event) ? event.dataTransfer.getData(DRAG_MIME) : '';
      if (!path) return;
      event.preventDefault();
      editor.insertMention(path, null);
    }

    function wire() {
      scope.listen(view.box, 'dragover', onDragOver);
      scope.listen(view.box, 'dragleave', () => { delete view.box.dataset.drop; });
      scope.listen(view.box, 'drop', onDrop);
      scope.listen(field, 'input', onInput);
      scope.listen(field, 'keydown', onKeydown);
      scope.listen(field, 'keyup', (event) => { pressedHere.delete(keyOf(event)); });
      scope.listen(field, 'compositionend', () => { recall.reset(); editor.stripControlCharacters(); commitField(); });
      scope.listen(view.send, 'click', submit);
      scope.listen(view.queueBtn, 'click', holdMessage);
      scope.listen(view.shellChip, 'click', () => { leaveShell(); field.focus(); });
      scope.listen(view.stop, 'click', interrupt);
      scope.listen(view.modeBtn, 'click', openModeSheet);
      scope.listen(view.readOnlyAction, 'click', () => { if (readOnlyHandler) readOnlyHandler(); });
      scope.listen(view.plus, 'click', openPlusMenu);
      scope.listen(view.slash, 'click', () => openPicker('/', null));
      scope.listen(view.model, 'click', openModelSheet);
      scope.listen(view.agents, 'click', openAgentsSheet);
      scope.listen(view.digest, 'click', openDigestSheet);
      scope.listen(view.log, 'click', openApprovals);
      scope.listen(view.more, 'click', openMoreMenu);
      scope.listen(view.ring, 'click', openContextPopover);
      scope.listen(view.clock, 'click', openCacheLifetime);
      recall.wire();
      Fam.lib.sessions.approvals.paths(sessionId).forEach((path) => scope.subscribe(path, renderLog));
      scope.on('chat:composer:focus', (request) => { if (request.sessionId === sessionId && !view.box.hidden && ctx.isVisible()) { focusQuietly(); request.taken = true; } });
      scope.listen(field, 'pointerdown', wakeKeyboard);
      scope.listen(field, 'blur', () => { pressedHere.clear(); wakeKeyboard(); });
      scope.subscribe('context.' + sessionId, renderRing);
      scope.onDispose(Fam.layout.subscribe(() => { renderModeButton(); renderRing(); renderAgents(); renderDigest(); }));
      scope.subscribe(paths.draft, (value) => { if ((value || '') !== field.value) { recall.reset(); field.value = value || ''; state.lastValue = field.value; syncControls(); } });
      scope.subscribe(paths.queue, () => { queue.render(); syncControls(); });
      scope.subscribe(paths.meta, renderModeButton);
      scope.subscribe('sessions', () => { renderModeButton(); renderModel(); renderAgents(); renderClock(); });
      scope.subscribe('transcripts.' + sessionId, renderClock);
      scope.subscribe('agents.' + sessionId, renderAgents);
      scope.subscribe('computers', () => { renderAgents(); onStateChange(); });
      scope.subscribe('ui.forceState', onStateChange);
      scope.subscribe('transcripts.' + sessionId, renderDigest);
      scope.subscribe('ui.digest.seen.' + sessionId, renderDigest);
      scope.on('chat:composer:put', (event) => { if (event && event.sessionId === sessionId && !view.box.hidden) event.result = putDraft(event.text); });
      scope.subscribe(paths.meta, renderModel);
      scope.every(CLOCK_TICK_MS, renderClock);
      scope.subscribe(paths.context, renderContext);
      scope.subscribe('sessions', onStateChange);
      scope.on('chat:compaction:start', (event) => { if (event && event.sessionId === sessionId) syncControls(); });
      scope.subscribe('app.enterSends', syncControls);
      scope.subscribe('ui.hardwareKeyboard', renderModeButton);
      scope.on('chat:composer:insert', (event) => { if (event && event.sessionId === sessionId && !view.box.hidden) insertText(event.text); });
      scope.subscribe('sessions', syncControls);
    }

    /** Inserts a selection as a Markdown quote at the caret, then focuses the field; the draft is kept and the field grows. */
    function insertQuote(text) {
      if (state.mode === 'readonly') return false;
      recall.restore();
      const caret = field.selectionStart;
      const insert = quoteInsertion(field.value.slice(0, caret), text);
      if (!insert) return false;
      editor.replaceRange(caret, field.selectionEnd, insert);
      return true;
    }

    /** A programmatic insert never starts the message with "!" (it would be a shell command nobody typed): refused in an empty box. */
    function insertText(text) {
      if (!state.shell && !field.value.trim() && sanitize(text).trimStart().startsWith(shellLib().LEAD)) return false;
      editor.insertAtCaret(text);
      return true;
    }

    /**
     * Decision digest hand-off (system-17): puts text at the end of the box after a blank line when a draft exists, never replacing it, and focuses the
     * field. Refused in Shell state and read-only (no box). Returns {ok, reason?}. Nothing is sent.
     */
    function putDraft(text) {
      if (state.mode === 'readonly') return { ok: false, reason: READ_ONLY_FALLBACK };
      if (state.shell) return { ok: false, reason: SHELL_PUT_REFUSAL };
      recall.restore();
      const before = field.value;
      const gap = !before.trim() ? '' : (before.endsWith('\n\n') ? '' : (before.endsWith('\n') ? '\n' : '\n\n'));
      editor.replaceRange(before.trim() ? before.length : 0, before.length, gap + sanitize(text)); // a whitespace-only draft is empty: replaced, so the box holds exactly the text
      return { ok: true };
    }

    /** Puts one line of text in an empty box (caret at the end) and never sends it. A draft in progress is kept: returns false. */
    function prefill(text) {
      recall.restore();
      if (field.value.trim() || state.mode === 'readonly') return false;
      const line = sanitize(text).replace(/\s*\n\s*/g, ' ').trim();
      if (line.startsWith(shellLib().LEAD)) return false;
      field.value = line;
      field.setSelectionRange(line.length, line.length);
      commitField();
      field.focus();
      return true;
    }

    /** Focus given by the app after a card was answered: on touch the on-screen keyboard stays closed until the person taps the box. */
    function focusQuietly() {
      if (!Fam.shell.keyboardActive()) field.inputMode = 'none';
      field.focus({ preventScroll: true });
      handedOverAt = performance.now();
    }
    const wakeKeyboard = () => { field.inputMode = ''; };

    let readOnlyHandler = null;

    /** The read-only line (replaces the box): text, and an optional text action {label, onClick} such as "Continue here". */
    function setReadOnlyReason(text, action) {
      view.readOnly.querySelector('.chat02-readonly__text').textContent = text || READ_ONLY_FALLBACK;
      readOnlyHandler = action ? action.onClick : null;
      view.readOnlyAction.hidden = !action;
      if (action) view.readOnlyAction.textContent = action.label;
    }

    function setMode(mode) {
      if (!COMPOSER_MODES.includes(mode)) throw new Error('chat-02: unknown composer mode ' + mode);
      state.mode = mode;
      applyMode();
      onStateChange();
    }

    function destroy() {
      scope.dispose();
      view.queueList.remove();
      root.remove();
    }

    const sizeField = (layout) => root.style.setProperty('--chat02-field-max', Math.max(FIELD_MIN_PX, Math.round(layout.height * FIELD_MAX_VIEW_RATIO)) + 'px');
    scope.onDispose(Fam.layout.subscribe(sizeField));
    sizeField(Fam.layout.get());
    field.value = Fam.store.get(paths.draft) || '';
    state.lastValue = field.value;
    state.shell = Fam.store.get(paths.shell) === true;
    setReadOnlyReason();
    renderModel();
    renderAgents();
    renderDigest();
    renderLog();
    renderModeButton();
    renderRing();
    renderContext();
    queue.render();
    wire();
    state.wasWorking = isWorking();
    applyMode();
    container.append(root);
    const resizer = new ResizeObserver(layoutFooter);
    resizer.observe(view.footer);
    scope.onDispose(() => resizer.disconnect());
    layoutFooter();
    ctx.onDispose(destroy);
    return { el: root, focus() { (state.mode === 'readonly' ? view.readOnly : field).focus(); }, setMode, setReadOnlyReason, insertText, insertQuote, prefill, enterShell, leaveShell, isShell: () => state.shell, destroy };
  }

  function mount(ctx, container, opts) {
    if (!opts || !opts.sessionId || typeof opts.onSend !== 'function') throw new Error('chat-02: mount needs {sessionId, onSend}');
    return createComposer(ctx, container, Object.assign({ placeholder: DEFAULT_PLACEHOLDER }, opts));
  }

  const forcedState = () => Fam.store.get('ui.forceState') || 'auto';

  /** Per-session choices written by SC-23 (model, effort) and requestMode (mode, modeId). */
  function setComposerMeta(sessionId, partial) {
    Fam.store.patch('ui.composer.' + sessionId, partial);
  }

  /** A system row at the end of the transcript, e.g. "Model set to Model B". */
  function postSystemRow(sessionId, text) {
    Fam.store.append('transcripts.' + sessionId, { id: Fam.id('chat02-sys'), type: 'system', text, ts: Fam.clock.now() });
  }

  /** CSS class for a permission-mode button (a mode id); styled in chat-02.css. Pair it with modeIcon. */
  function modeClass(modeId) {
    return 'chat02-mode--' + (MODE_TONES.includes(modeId) ? modeId : DEFAULT_MODE_ID);
  }

  /** Codicon of a permission mode; falls back while an icon is not vendored yet. */
  function modeIcon(modeId) {
    const name = modeById(modeId).icon;
    return Fam.icons.has(name) ? name : MODE_ICON_FALLBACK;
  }

  Fam.lib.chat.composer = {
    mount,
    mentionToken,
    DRAG_MIME,
    modeClass,
    modeIcon,
    modelOf,
    effortOf,
    effortText,
    setEffort,
    modes: { list: availableModes, currentId: currentModeId, request: requestMode, apply: applyModeId, cycle: cycleMode },
    filesOf,
    setComposerMeta,
    postSystemRow,
    forcedState,
    util: { sanitize, enterAction, triggerAt, applyInsertion, quoteBlock, quoteInsertion, fuzzyScore, fuzzyRank },
  };

  // ---- Picker list (filter field + listbox), the body of the SC-21 popup modal ------------------------------------------

  const PICKER_LOAD_MS = 600;
  const PICKER_ICON_SIZE = 16;

  /**
   * spec: {label, placeholder, loadingText, emptyText, errorText, search(query) -> [{id, icon | fileName (with folder: true for a folder), title, subtitle?, tag?}]
   *        best first, onPick(item)}.
   * Rows are one line (icon, title, muted subtitle, muted tag) and reuse the core picker styles; the list is the only scroller.
   * The filter field keeps focus; arrows move the active option (aria-activedescendant), Enter picks, Esc is the overlay's.
   * The picker lists after a short simulated load and honours the panel's Force state (loading, error, empty).
   */
  function mountPicker(ctx, container, spec) {
    const listId = Fam.id('chat02-list');
    const input = h('input', {
      class: 'fam-picker__filter chat02-picker__search', type: 'search', placeholder: spec.placeholder, autocomplete: 'off', spellcheck: 'false',
      role: 'combobox', aria: { label: spec.label, expanded: 'false', controls: listId, autocomplete: 'list' },
    });
    const list = h('ul', { class: 'fam-menu fam-menu--inline fam-picker__list chat02-picker__list', id: listId, role: 'listbox', aria: { label: spec.label } });
    const status = h('p', { class: 'fam-picker__status chat02-picker__status' });
    const retry = Fam.ui.button({ label: 'Retry', variant: 'tonal', onClick: () => load() });
    retry.classList.add('chat02-picker__retry');
    const filterBar = h('div', { class: 'fam-picker__filterbar' }, Fam.icon('search', { size: PICKER_ICON_SIZE }), input);
    const root = h('div', { class: 'fam-picker chat02-picker' }, filterBar, status, retry, list);
    const model = { status: 'ready', results: [], active: 0 };
    container.append(root);

    function setActive(index) {
      const count = model.results.length;
      model.active = count ? (index + count) % count : 0;
      Array.from(list.children).forEach((li, i) => {
        li.setAttribute('aria-selected', String(i === model.active));
        if (i === model.active) {
          input.setAttribute('aria-activedescendant', li.id);
          li.scrollIntoView({ block: 'nearest' });
        }
      });
      if (!count) input.removeAttribute('aria-activedescendant');
    }

    function rowOf(item) {
      const li = h('li', { class: 'fam-menu__item chat02-picker__row', id: Fam.id('chat02-opt'), role: 'option', title: item.subtitle ? item.title + ' ' + item.subtitle : item.title, aria: { selected: 'false' } },
        item.icon || !item.fileName ? Fam.icon(item.icon || 'file', { size: PICKER_ICON_SIZE }) : Fam.icons.file(item.fileName, { size: PICKER_ICON_SIZE, folder: Boolean(item.folder) }),
        h('span', { class: 'fam-menu__label' }, item.title),
        item.subtitle ? h('span', { class: 'fam-menu__hint' }, item.subtitle) : null,
        item.tag ? h('span', { class: 'fam-menu__value' }, item.tag) : null);
      li.addEventListener('click', () => spec.onPick(item));
      return li;
    }

    const statusText = () => ({ loading: spec.loadingText, error: spec.errorText }[model.status] || (model.results.length ? '' : spec.emptyText));

    function render() {
      Fam.clear(list);
      const listing = model.status === 'ready' && forcedState() !== 'empty';
      model.results = listing ? spec.search(input.value).slice(0, PICKER_RESULT_CAP) : [];
      model.results.forEach((item) => list.append(rowOf(item)));
      list.hidden = !model.results.length;
      input.setAttribute('aria-expanded', String(model.results.length > 0));
      const text = statusText();
      status.textContent = text;
      status.hidden = !text;
      status.dataset.tone = model.status === 'error' ? 'error' : 'info';
      retry.hidden = model.status !== 'error';
      input.setAttribute('aria-busy', String(model.status === 'loading'));
      setActive(0);
    }

    function setStatus(next) {
      model.status = next;
      render();
    }

    function load() {
      const forced = forcedState();
      if (forced === 'error') { setStatus('error'); return; }
      setStatus('loading');
      if (forced !== 'loading') ctx.after(PICKER_LOAD_MS, () => setStatus('ready'));
    }

    ctx.listen(input, 'input', () => {
      render();
      ctx.announce(model.results.length ? model.results.length + ' matches' : spec.emptyText, 'polite');
    });
    ctx.listen(input, 'keydown', (event) => {
      const step = { ArrowDown: 1, ArrowUp: -1 }[event.key];
      if (step) { event.preventDefault(); setActive(model.active + step); }
      else if (event.key === 'Enter' && model.results[model.active]) { event.preventDefault(); spec.onPick(model.results[model.active]); }
    });
    ctx.subscribe('ui.forceState', () => load());

    load();
    return { focus() { input.focus(); }, refresh: render };
  }

  Fam.lib.chat.picker = { mount: mountPicker };
}(window.Fam = window.Fam || {}));
