/*
 * chat-09: simulated turns (owner b09-chat-screen). Exposes Fam.lib.chat.turns; call at RENDER or script time.
 * Everything runs on the simulated clock and writes only to the store, so it survives screen changes and is
 * cancelled by app reset.
 *
 *   turns.send(sessionId, text, {offline, now, fromQueue})   append the user bubble (Sending, or "Will send when connected"), deliver (now: a queued
 *                                            message sent at once while a turn works, no second turn)
 *                                            it, then run the reply. Returns the entry id.
 *   turns.run(sessionId, steps, {schedule})  run a declarative timeline; steps: [{at, activity?, append?: entry[],
 *                                            patch?: [{id, ...partial}], end?: true}]. `schedule(ms, fn)` defaults to a
 *                                            private clock scope that interrupt() cancels; scripts pass api.at.
 *                                            A step after interrupt (session no longer working or waiting) is skipped.
 *   turns.resend(sessionId, entryId)         retry a user bubble whose send state is 'failed'.
 *   turns.cancelSend(sessionId, entryId)     stop a chunked send in progress: the bubble becomes "Not sent" with Retry, the text is kept.
 *                                            A message of any size is sent (DEC-150); above PROGRESS_FROM_BYTES it is written to the
 *                                            terminal in CHUNK_BYTES chunks and the bubble shows `sendProgress` (0..1) and Cancel.
 *   turns.resumeArgs(session, prompt) -> [argument]   the command that continues a session with no process: no flag when the CLI keeps a job record of it.
 *   turns.screenTokens(sessionId) -> number | null   the token count of the running turn, as the CLI's status line shows it now (read every
 *                                            SCREEN_READ_MS while the chat is on screen): never below what the transcript recorded.
 *   turns.compact(sessionId, {auto}) -> Promise<{ok, reason?, before?, after?}>   T3: a ~4 s compaction turn ("compacting conversation",
 *                                            tokens falling to ~11 % of the window), then a `compaction` transcript entry
 *                                            {before, after, auto, summary}, context set to `after`. Refused while the session
 *                                            works or is read-only. Typing /compact and sending runs it too.
 *   turns.requestCompact(sessionId) -> {ok, queued?, reason?}   "Compact now" from the context popover, a menu or an error row: runs at
 *                                            once, or is held as a queued item and runs after what is ahead of it. Refused,
 *                                            with a sentence to show, when the session is gone, read-only here or not connected.
 *   turns.isCompactQueued(sessionId)         true while such a held compaction waits.
 *   turns.compactLaterText(sessionId)        what a compaction that is held, or asked for now, waits for.
 *   turns.keepHeld(sessionId) -> count       marks what is held `manual`: it waits for "Send now" and holds back what is queued after it
 *                                            (a takeover sends nothing by itself).
 *   A reply appears line by line while it is written (setting `app.streamReplies`): the entry carries `streaming` until its last line,
 *   and the turn ends after it. At most STREAM_MAX_STEPS drawings, so a reply of n characters costs O(n) per step, O(n) in all.
 *   turns.start(sessionId)                   a new session starts (`starting`; its messages are held): after START_MS its first message is
 *                                            sent once, or it is marked `startFailed` (store `ui.startWillFail`, one time) and keeps everything
 *                                            until start is asked again.
 *   turns.isCompacting(sessionId)            true while a compaction turn runs (the composer must not send; bus 'chat:compaction:start').
 *   turns.interrupt(sessionId)               stop this turn: cancels the timeline, session -> done (idle), system row.
 *   turns.isBusy(sessionId)                  working or waiting.
 *   turns.append(sessionId, entry)           add a transcript entry (id and ts filled in) and return its id.
 *   turns.defaultReply(sessionId)            the generic 3-step reply used for any Send and by IS-07.
 *   turns.scenarios[sessionId]               {steps(), reset(sessionId)}: scripted timelines (s01 = IS-01).
 * Complexity: each step is O(transcript) for the immutable append copy; timelines have a handful of steps.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const SENT_DELAY_MS = 400;
  const CHUNK_BYTES = 65536;
  const PROGRESS_FROM_BYTES = 262144;
  const CHUNK_MS = 100;
  const THINK_MS = 1500;
  const READ_MS = 3000;
  const REPLY_MS = 6000;
  const BUSY = new Set(['working', 'waiting']);
  const COMPACT_MS = 4000;
  const COMPACT_STEP_MS = 500;
  const COMPACT_TARGET_SHARE = 0.11;
  const DEFAULT_CONTEXT = Object.freeze({ used: 620000, limit: 1000000 });
  const COMPACT_COMMAND = /^\/compact(\s|$)/;
  const isCompactCommand = (text) => COMPACT_COMMAND.test(String(text).trim());
  const SUMMARY_LINE_MAX = 90;
  const SUMMARY_FILES = 3;
  const ATTACHED_TEXT = 'Attached from this phone';
  const COPY_PATH = 'ui.host.copyOnResume'; // the session whose resume the simulated CLI turns into a copy (IS-30)
  const COPY_REMOVED_TEXT = 'The CLI started an empty copy instead of continuing this chat, so Familiar removed the copy and sent nothing.';
  const SCREEN_READ_MS = 500;
  const SCREEN_TOKENS_PER_S = 34;       // how fast the simulated CLI writes
  const RECORD_CONTEXT_TOKENS = 4000;   // what a call and its result bring into the context window, simulated
  const STOPPED_TEXT = 'You stopped this turn.';
  const CACHE_DEMO_TOKENS = 12000;
  const START_MS = 1500;
  const FIRST_SENT_MS = 3000;
  const STREAM_STEP_MS = 100;
  const STREAM_MAX_STEPS = 40;
  const COMPACT_LATER_TEXT = 'Compacts when this turn ends.';
  const COMPACT_AFTER_QUEUE_TEXT = 'Compacts after the queued messages are sent or removed.';
  const SIMULATED_REPLY = 'This is a simulated reply. The prototype is not connected to any agent, so nothing ran on the computer.';

  const active = new Map();
  const IS01_PREFIX = 'is01-';
  const IS01_DIFF = [
    '@@ -14,4 +14,6 @@ describe(\'login\', () => {',
    '   await page.fill(\'#password\', \'correct horse\');',
    '   await page.click(\'#submit\');',
    '-  await sleep(500);',
    '+  await waitFor(() => page.isVisible(\'#home\'));',
    '+  expect(page.url()).toContain(\'/home\');',
    '+  expect(await page.title()).toBe(\'Home\');',
    '   await page.screenshot();',
  ].join('\n');
  const IS01_REPLY = [
    '## Why it was flaky', '',
    'The test clicked **Sign in** and checked the page at once. On CI the redirect takes up to 2 s, so a fixed `sleep` lost the race.', '',
    '- Replaced the fixed wait with `waitFor` on the home page.',
    '- Ran `src/login.test.ts` 20 times: all passed.', '',
    '```ts', 'await waitFor(() => page.isVisible(\'#home\'));', '```',
  ].join('\n');

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);
  const stateOf = (id) => (sessionOf(id) ? Fam.model.shownStateOf(sessionOf(id)) : 'saved');
  const isBusy = (id) => BUSY.has(stateOf(id));
  const pathOf = (id) => 'transcripts.' + id;

  function append(sessionId, entry) {
    const full = Object.assign({ id: Fam.id('e'), ts: Fam.clock.now() }, entry);
    if (full.type === 'assistant' && !full.error && !full.cache) full.cache = { ttl: cacheTtlOf(sessionId), tokens: CACHE_DEMO_TOKENS }; // a real reply refreshed the cache (sessions-16)
    Fam.store.append(pathOf(sessionId), full);
    return full.id;
  }

  // The lifetime chosen for the computer (SC-105); without a choice a reply keeps the five minutes of the API.
  const cacheTtlOf = (sessionId) => Fam.lib.sessions.cacheClock.settingOf((sessionOf(sessionId) || {}).computerId) || '5m';

  function patchEntry(sessionId, id, partial) { Fam.store.patchById(pathOf(sessionId), id, partial); }

  // ---- A reply being written -------------------------------------------------------------------------------------
  const streams = new Map(); // sessionId -> {id, text, scope, endsTurn}

  function appendReply(sessionId, entry) {
    const lines = String(entry.text || '').split('\n');
    if (lines.length === 1 || Fam.store.get('app.streamReplies') === false) { append(sessionId, entry); return; }
    stopStream(sessionId, true); // one reply is written at a time
    const perStep = Math.ceil(lines.length / STREAM_MAX_STEPS);
    const id = append(sessionId, Object.assign({}, entry, { text: lines.slice(0, perStep).join('\n'), streaming: true }));
    const stream = { id, text: entry.text, scope: Fam.clock.scope(), endsTurn: false };
    streams.set(sessionId, stream);
    for (let shown = perStep * 2, step = 1; shown < lines.length + perStep; shown += perStep, step += 1) {
      const last = shown >= lines.length;
      stream.scope.after(step * STREAM_STEP_MS, () => Fam.store.batch(() => {
        patchEntry(sessionId, id, last ? { text: entry.text, streaming: false } : { text: lines.slice(0, shown).join('\n') });
        if (last) endStream(sessionId);
      }));
    }
  }

  function endStream(sessionId) {
    const stream = streams.get(sessionId);
    streams.delete(sessionId);
    if (stream && stream.endsTurn && stateOf(sessionId) === 'working') finishTurn(sessionId);
  }

  // Ends the reply being written: a stopped turn keeps the lines already there, `whole` puts in the rest.
  function stopStream(sessionId, whole) {
    const stream = streams.get(sessionId);
    if (!stream) return;
    stream.scope.cancelAll();
    streams.delete(sessionId);
    patchEntry(sessionId, stream.id, whole ? { text: stream.text, streaming: false } : { streaming: false });
  }

  // A turn ends only once its reply is written out.
  function endTurn(sessionId) {
    const stream = streams.get(sessionId);
    if (stream) stream.endsTurn = true;
    else finishTurn(sessionId);
  }

  function patchSession(sessionId, partial) {
    Fam.store.patchById('sessions', sessionId, Object.assign({ lastActivity: Fam.clock.now() }, partial));
  }

  // activityLive {phase, verbSeed, tokens} feeds the working line (chat-01 workingLine): the seed keeps the verb stable for the
  // whole turn, the phase and token count move with the steps.
  let turnSeq = 0;

  function startWorking(sessionId, activity) {
    const was = sessionOf(sessionId);
    const continuing = Boolean(was) && Fam.model.shownStateOf(was) === 'working' && Boolean(was.workingSince);
    const live = continuing && was.activityLive ? was.activityLive
      : { phase: 'thinking', verbSeed: sessionId + '-v' + (turnSeq += 1), tokens: 0 };
    patchSession(sessionId, { state: 'working', status: 'busy', hasProcess: true, activity, workingSince: continuing ? was.workingSince : Fam.clock.now(), activityLive: live });
    endLaunch(sessionId);
  }

  function advanceLive(sessionId, step) {
    const live = (sessionOf(sessionId) || {}).activityLive || { phase: 'thinking', verbSeed: sessionId + '-v' + (turnSeq += 1), tokens: 0 };
    patchSession(sessionId, { activityLive: Object.assign({}, live, { phase: step.phase || live.phase, tokens: live.tokens + (step.tokens || 0) }) });
  }

  // ---- The CLI's own token count, read from its status line (familiar-vscode 76a50989) ---------------------------------
  const counters = new Map(); // sessionId -> {turn, tokens, at}

  /**
   * The transcript records a count only when a whole block of the reply is finished; the status line counts while the turn thinks or writes a call.
   * It shows none while reply text streams, so the last figure holds then. O(1).
   */
  function screenTokens(sessionId) {
    const session = sessionOf(sessionId);
    const live = session && session.activityLive;
    if (!live || Fam.model.shownStateOf(session) !== 'working') { counters.delete(sessionId); return live ? live.tokens : null; }
    if (pendingCompactions.has(sessionId)) return live.tokens;
    const recorded = live.tokens || 0;
    const now = Fam.clock.now();
    const known = counters.get(sessionId);
    const count = known && known.turn === live.verbSeed ? known : { turn: live.verbSeed, tokens: recorded, at: now };
    if (!streams.has(sessionId)) count.tokens += ((now - count.at) / 1000) * SCREEN_TOKENS_PER_S;
    count.tokens = Math.max(count.tokens, recorded);
    count.at = now;
    counters.set(sessionId, count);
    return Math.round(count.tokens);
  }

  /** The context share follows the records of the running turn, in the same change that writes them (the phone reads them within 0.5 s). */
  function growContext(sessionId, step) {
    const grown = (step.tokens || 0) + (step.append || []).filter((e) => e.type === 'tool' || e.type === 'subagent').length * RECORD_CONTEXT_TOKENS;
    if (grown) Fam.lib.chat.context.set(sessionId, Fam.lib.chat.context.get(sessionId).used + grown);
  }

  function finishTurn(sessionId) {
    patchSession(sessionId, { state: 'done', status: 'idle', activity: null, workingSince: null, currentTool: null, activityLive: null });
    if (Fam.lib.chat.agents) Fam.lib.chat.agents.settle(sessionId, 'finished');
    active.delete(sessionId);
    const session = sessionOf(sessionId);
    const onScreen = Fam.router.current().stack.some((e) => e.screen === 'SC-15' && e.params.sessionId === sessionId && e.visible);
    if (!onScreen && session) {
      Fam.notify.post({
        channel: 'finished', title: Fam.text.safe(session.name || session.title) + ' is done', text: 'Open to read the reply.',
        onOpen: { route: Fam.router.link('SC-15', { sessionId }) },
      });
    }
  }

  // Patch fields may be a function of the current entry. A tool or agent leaving 'running' gets its duration.
  function resolveFields(sessionId, p) {
    const entry = (Fam.store.get(pathOf(sessionId)) || []).find((e) => e.id === p.id);
    const fields = typeof p.fields === 'function' ? p.fields(entry) : p.fields;
    if (!entry || !fields.status || fields.status === 'running' || entry.status !== 'running') return fields;
    const now = Fam.clock.now();
    return Object.assign({ durationMs: now - entry.ts, endedAt: now }, fields);
  }

  const syncAgents = (sessionId) => { if (Fam.lib.chat.agents) Fam.lib.chat.agents.syncCounts(sessionId); };

  function applyStep(sessionId, step) {
    if (step.at > 0 && !isBusy(sessionId)) return;
    Fam.store.batch(() => {
      if (step.activity) startWorking(sessionId, step.activity);
      if (step.phase || step.tokens) advanceLive(sessionId, step);
      growContext(sessionId, step);
      (step.append || []).forEach((entry) => (entry.type === 'assistant' && !entry.error ? appendReply : append)(sessionId, entry));
      (step.patch || []).forEach((p) => patchEntry(sessionId, p.id, resolveFields(sessionId, p)));
      if ('current' in step) patchSession(sessionId, { currentTool: step.current });
      if (step.end && stateOf(sessionId) === 'working') endTurn(sessionId);
      syncAgents(sessionId);
    });
  }

  function privateSchedule(sessionId) {
    const scope = Fam.clock.scope();
    active.set(sessionId, scope);
    return (ms, fn) => scope.after(ms, fn);
  }

  function run(sessionId, steps, opts) {
    const schedule = (opts && opts.schedule) || privateSchedule(sessionId);
    steps.forEach((step) => schedule(step.at, () => applyStep(sessionId, step)));
  }

  // ---- Continuing a session that has no process (familiar-vscode 2641e263, 16c949ab) -----------------------------------

  /**
   * The CLI keeps a job record of a session that ran in the background (`jobId`), with its saved options. Any flag then starts an empty copy under a
   * new id and the message goes nowhere, so such a session is continued with none; a saved session without a record gets its name.
   */
  function resumeArgs(session, prompt) {
    const name = session.name || session.title;
    return ['claude', '--resume', session.sessionId, '--bg'].concat(session.jobId || !name ? [] : ['--name=' + name], prompt ? ['--', prompt] : []);
  }

  /**
   * Continues the session with `prompt` when no process holds it. False when the CLI started a copy all the same: the empty copy is removed, nothing was
   * sent, the chat says why, and no second try is made for this session.
   */
  function resume(sessionId, prompt) {
    const session = sessionOf(sessionId);
    if (!session || Fam.model.hasProcess(session)) return true;
    const copied = session.resumeCopied || Fam.store.get(COPY_PATH) === sessionId;
    if (copied) {
      if (!session.resumeCopied) patchSession(sessionId, { resumeCopied: true });
      append(sessionId, { type: 'system', kind: 'not-resumed', text: COPY_REMOVED_TEXT });
      Fam.a11y.announce(COPY_REMOVED_TEXT, 'polite');
      return false;
    }
    patchSession(sessionId, { resumedWith: resumeArgs(session, prompt) });
    const seen = (Fam.store.get(pathOf(sessionId)) || []).some((e) => e.type === 'system' && e.kind === 'attached');
    if (!seen) append(sessionId, { type: 'system', kind: 'attached', text: ATTACHED_TEXT });
    return true;
  }

  function defaultReply(sessionId) {
    const stamp = Fam.id('r');
    const readId = stamp + '-read';
    run(sessionId, [
      { at: 0, activity: 'Thinking', phase: 'thinking', tokens: 60 },
      { at: THINK_MS, activity: 'Reading README.md', phase: 'reading files', tokens: 110, append: [{ id: readId, type: 'tool', tool: 'Read', input: { path: 'README.md' }, status: 'running' }] },
      { at: READ_MS, patch: [{ id: readId, fields: { status: 'ok' } }] },
      { at: REPLY_MS, append: [{ type: 'assistant', text: SIMULATED_REPLY }], end: true },
    ]);
  }

  function replyTo(sessionId) {
    const scenario = SCENARIOS[sessionId];
    if (!scenario) { defaultReply(sessionId); return; }
    scenario.reset(sessionId);
    run(sessionId, scenario.steps());
  }

  const chunking = new Map();
  const entryOf = (sessionId, entryId) => (Fam.store.get(pathOf(sessionId)) || []).find((e) => e.id === entryId);
  const utf8Length = (text) => new TextEncoder().encode(text).length;

  // A very large message goes to the terminal in chunks, with progress and Cancel; it is never refused. O(bytes) once.
  function deliverChunked(sessionId, entryId, chunks) {
    const scope = Fam.clock.scope();
    chunking.set(entryId, scope);
    patchEntry(sessionId, entryId, { sendProgress: 0 });
    for (let i = 1; i <= chunks; i += 1) scope.after(i * CHUNK_MS, () => patchEntry(sessionId, entryId, { sendProgress: i / chunks }));
    scope.after(chunks * CHUNK_MS + SENT_DELAY_MS, () => {
      chunking.delete(entryId);
      patchEntry(sessionId, entryId, { send: 'sent', sendProgress: null });
      replyTo(sessionId);
    });
  }

  function cancelSend(sessionId, entryId) {
    const scope = chunking.get(entryId);
    if (!scope) return false;
    scope.cancelAll();
    chunking.delete(entryId);
    patchEntry(sessionId, entryId, { send: 'failed', sendProgress: null });
    if ((launches.get(sessionId) || {}).id === entryId) endLaunch(sessionId);
    return true;
  }

  function deliver(sessionId, entryId) {
    const entry = entryOf(sessionId, entryId);
    const bytes = entry ? utf8Length(String(entry.text || '')) : 0;
    if (bytes > PROGRESS_FROM_BYTES) { deliverChunked(sessionId, entryId, Math.ceil(bytes / CHUNK_BYTES)); return; }
    Fam.clock.after(SENT_DELAY_MS, () => {
      patchEntry(sessionId, entryId, { send: 'sent' });
      replyTo(sessionId);
    });
  }

  // "Send now" (H-06) while a turn works: the message reaches the session at once and the running turn goes on and reads it at its next step;
  // no second turn starts. A very large one still goes in chunks (deliver).
  function deliverNow(sessionId, entryId) {
    const entry = entryOf(sessionId, entryId);
    if (entry && utf8Length(String(entry.text || '')) > PROGRESS_FROM_BYTES) { deliver(sessionId, entryId); return; }
    Fam.clock.after(SENT_DELAY_MS, () => patchEntry(sessionId, entryId, { send: 'sent' }));
  }

  // Typed "/compact": the bubble is sent, then the compaction turn runs instead of a reply.
  function deliverCommand(sessionId, entryId) {
    Fam.clock.after(SENT_DELAY_MS, () => {
      patchEntry(sessionId, entryId, { send: 'sent' });
      compact(sessionId, { auto: false });
    });
  }

  // sessionId -> {id: the message a launch carries, waiting: [the messages sent before its process ran]}: one launch at a time (US-051.5)
  const launches = new Map();

  /** Hands a message to its session: into the turn that runs (`now`), as a command, or as a prompt that continues a session with no process. */
  function begin(sessionId, id, now) {
    const entry = entryOf(sessionId, id);
    const session = sessionOf(sessionId);
    if (!entry || !session) return; // removed while the message waited for the connection
    const launch = launches.get(sessionId);
    const command = isCompactCommand(entry.text);
    const running = Fam.model.hasProcess(session) || isBusy(sessionId); // a start that was retried works before its process is known
    if (launch && !running && command) { holdSentCompaction(sessionId, entry); return; }
    if (launch && !running) { launch.waiting.push(id); patchEntry(sessionId, id, { send: 'sending' }); return; }
    if (!running && !resume(sessionId, entry.text)) { patchEntry(sessionId, id, { send: 'failed' }); return; }
    patchEntry(sessionId, id, { send: 'sending' });
    if (!running) launches.set(sessionId, { id, waiting: [] });
    if (now && isBusy(sessionId)) deliverNow(sessionId, id);
    else if (command) deliverCommand(sessionId, id);
    else deliver(sessionId, id);
  }

  /** A "/compact" sent during a launch is held like one sent during a turn: handed to the running turn it would be plain text. */
  function holdSentCompaction(sessionId, entry) {
    Fam.store.batch(() => {
      Fam.store.removeById(pathOf(sessionId), entry.id);
      holdCompaction(sessionId, entry.text);
    });
  }

  /** The launch is over: what waited goes to the process it started, or launches it when the first message was cancelled. */
  function endLaunch(sessionId) {
    const launch = launches.get(sessionId);
    if (!launch) return;
    launches.delete(sessionId);
    launch.waiting.forEach((waiting) => begin(sessionId, waiting, true));
    pump(sessionId); // what was held during a launch that was cancelled
  }

  const resend = (sessionId, entryId) => begin(sessionId, entryId, false);

  function whenConnected(computerId, fn) {
    const off = Fam.bus.on('system:connection:restored', (p) => {
      if (p.computerId !== computerId) return;
      off();
      fn();
    });
  }

  function send(sessionId, text, opts) {
    // The first prompt of the first session asks for notification permission (SC-42); the helper is idempotent.
    if (Fam.lib.system && Fam.lib.system.askNotificationsOnce) Fam.lib.system.askNotificationsOnce();
    Fam.lib.system.problemReport.action('composer.send');
    const offline = Boolean(opts && opts.offline);
    const id = append(sessionId, { type: 'user', text, send: offline ? 'queued-offline' : 'sending', fromQueue: Boolean(opts && opts.fromQueue) });
    const now = Boolean(opts && opts.now);
    // Without a connection nothing starts on the computer: the session is continued only when the message can go (US-051.6).
    if (offline) whenConnected(sessionOf(sessionId).computerId, () => begin(sessionId, id, now));
    else begin(sessionId, id, now);
    return id;
  }

  // ---- Compaction (T3) -------------------------------------------------------------------------------------------

  const pendingCompactions = new Map();

  function contextOf(sessionId) {
    const api = Fam.lib.chat.context;
    const value = api ? api.get(sessionId) : Fam.store.get('context.' + sessionId);
    return { used: (value && value.used) || DEFAULT_CONTEXT.used, limit: (value && value.limit) || DEFAULT_CONTEXT.limit };
  }

  const clip = (text) => {
    const line = String(text || '').split('\n')[0].trim();
    return line.length > SUMMARY_LINE_MAX ? line.slice(0, SUMMARY_LINE_MAX - 1) + '\u2026' : line;
  };

  // 3 to 5 lines from the recent turns: the goal, the latest ask and reply, and what was touched. O(transcript).
  function summarize(sessionId) {
    const list = (Fam.store.get(pathOf(sessionId)) || []).filter((e) => !e.rewound);
    const users = list.filter((e) => e.type === 'user' && !Fam.lib.system.shellMode.isRecord(e));
    const replies = list.filter((e) => e.type === 'assistant' && !e.error);
    const tools = list.filter((e) => e.type === 'tool');
    const files = Array.from(new Set(tools.map((t) => t.input && t.input.path).filter(Boolean))).slice(0, SUMMARY_FILES);
    const lines = [];
    if (users.length) lines.push('Goal: ' + clip(users[0].text));
    if (users.length > 1) lines.push('Latest ask: ' + clip(users[users.length - 1].text));
    if (replies.length) lines.push('Last reply: ' + clip(replies[replies.length - 1].text));
    if (tools.length) lines.push(Fam.format.count(tools.length, 'tool call') + (files.length ? ', files: ' + files.join(', ') : ''));
    lines.push('Earlier messages were summarised to free context.');
    return lines.slice(0, 5).join('\n');
  }

  function refusal(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return 'missing';
    if (isBusy(sessionId)) return 'working';
    return Fam.lib.chat.readOnly && Fam.lib.chat.readOnly.kindOf(session) ? 'read-only' : null;
  }

  function compact(sessionId, opts) {
    const reason = refusal(sessionId);
    if (reason) return Promise.resolve({ ok: false, reason });
    const auto = Boolean(opts && opts.auto);
    const { used: before, limit } = contextOf(sessionId);
    const after = Math.round(limit * COMPACT_TARGET_SHARE);
    const scope = Fam.clock.scope();
    active.set(sessionId, scope);
    const seed = sessionId + '-c' + (turnSeq += 1);
    startWorking(sessionId, 'Compacting conversation');
    patchSession(sessionId, { activityLive: { phase: 'compacting conversation', verbSeed: seed, tokens: before } });
    Fam.bus.emit('chat:compaction:start', { sessionId });
    return new Promise((resolve) => {
      pendingCompactions.set(sessionId, resolve);
      const steps = COMPACT_MS / COMPACT_STEP_MS;
      for (let i = 1; i < steps; i += 1) {
        scope.after(i * COMPACT_STEP_MS, () => patchSession(sessionId, {
          activityLive: { phase: 'compacting conversation', verbSeed: seed, tokens: Math.round(before - (before - after) * (i / steps)) },
        }));
      }
      scope.after(COMPACT_MS, () => {
        // Over before the store says so: whoever reacts to the idle session must not still see a compaction.
        active.delete(sessionId);
        pendingCompactions.delete(sessionId);
        Fam.store.batch(() => {
          append(sessionId, { type: 'compaction', before, after, limit, auto, summary: summarize(sessionId) });
          if (Fam.lib.chat.context) Fam.lib.chat.context.set(sessionId, after);
          else Fam.store.set('context.' + sessionId, { used: after, limit });
          patchSession(sessionId, { state: 'done', status: 'idle', activity: null, workingSince: null, activityLive: null });
        });
        resolve({ ok: true, before, after });
      });
    });
  }

  const isCompactQueued = (sessionId) => heldOf(sessionId).some((q) => q.compact);

  // The queue is released in order, so messages ahead of the compaction come first. O(held messages).
  function compactLaterText(sessionId) {
    const held = heldOf(sessionId);
    const at = held.findIndex((q) => q.compact);
    return (at < 0 ? held.length : at) > 0 ? COMPACT_AFTER_QUEUE_TEXT : COMPACT_LATER_TEXT;
  }

  /** Holds one compaction for after the turn and what is queued ahead of it, and says so. O(held messages). */
  function holdCompaction(sessionId, text) {
    if (!isCompactQueued(sessionId)) Fam.store.append('ui.queue.' + sessionId, { id: Fam.id('chat09-compact'), text, compact: true });
    Fam.a11y.announce(compactLaterText(sessionId), 'polite');
  }

  function keepHeld(sessionId) {
    const held = heldOf(sessionId);
    if (held.length) Fam.store.set('ui.queue.' + sessionId, held.map((q) => Object.assign({}, q, { manual: true })));
    return held.length;
  }

  // familiar-vscode F-086: compacting never waits for the user. During a turn the request is held like any queued message.
  function requestCompact(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return { ok: false, reason: 'This session no longer exists.' };
    if (Fam.lib.chat.readOnly.kindOf(session)) return { ok: false, reason: 'This session is read-only here, so it cannot be compacted.' };
    const info = Fam.lib.system.connectionInfo(session.computerId);
    if (!info.writable) return { ok: false, reason: 'Needs a connection to ' + Fam.text.safe(info.name) + '.' };
    if (pendingCompactions.has(sessionId)) return { ok: true, queued: false };
    if (isBusy(sessionId) || holdOf(sessionId) || launches.has(sessionId)) {
      holdCompaction(sessionId, '/compact');
      return { ok: true, queued: true };
    }
    compact(sessionId, { auto: false });
    return { ok: true, queued: false };
  }

  const markFirst = (sessionId, from, to) => Fam.store.update(pathOf(sessionId), (list) => (list || []).map((e) => (e.send === from ? Object.assign({}, e, { send: to }) : e)));

  function start(sessionId) {
    patchSession(sessionId, { starting: true, startFailed: false, state: 'working', status: 'busy', activity: 'Starting' });
    markFirst(sessionId, null, 'sending');
    Fam.clock.after(START_MS, () => {
      const failed = Fam.store.get('ui.startWillFail') === true;
      if (failed) Fam.store.set('ui.startWillFail', false);
      if (!failed) { patchSession(sessionId, { starting: false }); return; }
      Fam.store.batch(() => {
        markFirst(sessionId, 'sending', null);
        patchSession(sessionId, { starting: false, startFailed: true, state: 'failed', status: 'idle', hasProcess: false, pid: null, activity: null });
      });
    });
    Fam.clock.after(FIRST_SENT_MS, () => {
      const session = sessionOf(sessionId);
      if (!session || session.starting || session.startFailed) return;
      markFirst(sessionId, 'sending', 'sent');
      patchSession(sessionId, { activity: 'Working', hasProcess: true });
    });
  }

  function interrupt(sessionId) {
    if (!isBusy(sessionId)) return;
    stopStream(sessionId);
    const scope = active.get(sessionId);
    if (scope) scope.cancelAll();
    active.delete(sessionId);
    const compacting = pendingCompactions.get(sessionId);
    if (compacting) { pendingCompactions.delete(sessionId); compacting({ ok: false, reason: 'stopped' }); }
    Fam.store.batch(() => {
      patchSession(sessionId, { state: 'done', status: 'idle', activity: null, workingSince: null, currentTool: null, activityLive: null });
      if (Fam.lib.chat.agents) Fam.lib.chat.agents.settle(sessionId, 'stopped');
      append(sessionId, { type: 'system', kind: 'stopped', text: STOPPED_TEXT });
    });
    Fam.a11y.announce(STOPPED_TEXT, 'polite');
  }

  // IS-01 timeline, in ms after the user bubble turned Sent (SPEC E: spec time minus 400), plus a subagent (K4).
  function is01Steps() {
    const id = (name) => IS01_PREFIX + name;
    const tool = (name, tool, input, extra) => Object.assign({ id: id(name), type: 'tool', tool, input, status: 'running' }, extra);
    const agentId = id('agent');
    const addChild = (child) => (agent) => {
      const tools = childrenOfAgent(agent).concat([Object.assign({ ts: Fam.clock.now() }, child)]);
      return { tools, children: tools, steps: tools.length, toolCount: tools.length };
    };
    const finishChild = (childId) => (agent) => {
      const now = Fam.clock.now();
      const tools = childrenOfAgent(agent).map((t) => (t.id === childId ? Object.assign({}, t, { status: 'ok', durationMs: now - t.ts, endedAt: now }) : t));
      return { tools, children: tools };
    };
    const finishAgent = (agent) => {
      const now = Fam.clock.now();
      return { status: 'done', durationMs: now - agent.ts, endedAt: now, summary: 'Wrote the waitFor fix.' };
    };
    return [
      { at: 0, activity: 'Thinking', phase: 'thinking', tokens: 90 },
      { at: 2100, activity: 'Reading src/login.test.ts', phase: 'reading files', tokens: 140, current: { tool: 'Read', summary: 'src/login.test.ts' },
        append: [tool('read', 'Read', { path: 'src/login.test.ts' })] },
      { at: 3600, activity: 'Editing src/login.test.ts', phase: 'editing login.test.ts', tokens: 210, current: { tool: 'Edit', summary: 'src/login.test.ts' },
        patch: [{ id: id('read'), fields: { status: 'ok' } }],
        append: [tool('edit', 'Edit', { path: 'src/login.test.ts' }), { id: id('diff'), type: 'diff', path: 'src/login.test.ts', diff: IS01_DIFF, added: 3, removed: 1 }] },
      { at: 4200, append: [{ id: agentId, type: 'subagent', agent: 'general-purpose', agentType: 'general-purpose', title: 'Write the fix',
        text: 'Write the fix', status: 'running', durationMs: null, steps: 0, toolCount: 0, tools: [], children: [] }] },
      { at: 4800, patch: [{ id: agentId, fields: addChild({ id: id('a-grep'), type: 'tool', tool: 'Grep', input: { pattern: 'waitFor', path: 'src' }, status: 'running' }) }] },
      { at: 5300, patch: [{ id: agentId, fields: finishChild(id('a-grep')) }] },
      { at: 5600, activity: 'Running tests', phase: 'running a command', tokens: 300, current: { tool: 'Bash', summary: 'npx vitest run src/login.test.ts --repeat 20' },
        patch: [{ id: id('edit'), fields: { status: 'ok' } }],
        append: [tool('bash', 'Bash', { command: 'npx vitest run src/login.test.ts --repeat 20' })] },
      { at: 6400, patch: [{ id: agentId, fields: addChild({ id: id('a-read'), type: 'tool', tool: 'Read', input: { path: 'src/auth/session.ts' }, status: 'running' }) }] },
      { at: 6900, patch: [{ id: agentId, fields: finishChild(id('a-read')) }] },
      { at: 7600, patch: [{ id: agentId, fields: finishAgent }] },
      { at: 8600, activity: 'Thinking', phase: 'thinking', tokens: 120, current: null, patch: [{ id: id('bash'), fields: { status: 'ok', output: '20 passed', exitCode: 0 } }] },
      { at: 10100, append: [{ id: id('reply'), type: 'assistant', text: IS01_REPLY }] },
      { at: 10600, end: true },
    ];
  }

  const childrenOfAgent = (agent) => (agent && (agent.children || agent.tools)) || [];

  function resetIs01(sessionId) {
    Fam.store.update(pathOf(sessionId), (list) => (list || []).filter((e) => e.id.indexOf(IS01_PREFIX) !== 0));
  }

  const SCENARIOS = { s01: { steps: is01Steps, reset: resetIs01 } };

  // ---- Held messages (DEC-164) -------------------------------------------------------------------------------------
  // Released here, not by the composer, so they go out while another screen is shown. One head per blocked-to-free edge.
  // Time per store change: O(q) for the q sessions that ever held a message.

  const FLUSH_DELAY_MS = 500;
  const free = new Set();
  const flushTimers = new Map();

  /** Why nothing may be written into the session now, {kind, reason}, or null. A send made then is held, never typed into a card or a compaction. */
  function holdOf(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return null;
    // The chat's own line above says that the session is starting or could not start (chat-08); this says what it means for the message.
    if (session.starting || session.startFailed) return { kind: 'starting', reason: 'Sends when the session starts.' };
    if (Fam.model.stateOf(session) === 'waiting') return { kind: 'card', reason: 'Answer the card first.' };
    return pendingCompactions.has(sessionId) ? { kind: 'compacting', reason: 'Compacting the conversation.' } : null;
  }

  /** The one way a composed message or a held one reaches the session: a shell command runs, anything else is a turn. */
  function dispatch(sessionId, text, meta) {
    const actions = Fam.lib.sessions && Fam.lib.sessions.actions;
    if (actions && typeof actions.touch === 'function') actions.touch(sessionId); // a send cancels a pending removal
    if (meta.shell) return Fam.lib.system.shellMode.send(sessionId, text);
    const id = send(sessionId, text, meta);
    if (meta.digest) patchEntry(sessionId, id, { digest: meta.digest }); // a held digest tap keeps the revision it was bound to
    return id;
  }

  const heldOf = (sessionId) => Fam.store.get('ui.queue.' + sessionId) || [];

  function isBlocked(sessionId) {
    const session = sessionOf(sessionId);
    if (!session || Fam.model.shownStateOf(session) === 'working' || holdOf(sessionId) || launches.has(sessionId)) return true;
    if ((heldOf(sessionId)[0] || {}).manual) return true; // the head waits for the user, and the order is kept
    if (Fam.lib.chat.readOnly.kindOf(session)) return true;
    const info = Fam.lib.system.connectionInfo;
    return Boolean(info) && !info(session.computerId).writable;
  }

  function flushHead(sessionId) {
    flushTimers.delete(sessionId);
    const head = heldOf(sessionId)[0];
    if (!head || isBlocked(sessionId)) return;
    if (head.compact) {
      Fam.store.removeById('ui.queue.' + sessionId, head.id);
      compact(sessionId, { auto: false });
      return;
    }
    Fam.a11y.announce('Sending a queued message.', 'polite');
    Fam.store.batch(() => { // the block leaves and the bubble arrives in one change, so nothing shows twice or flashes
      Fam.store.removeById('ui.queue.' + sessionId, head.id);
      dispatch(sessionId, head.text, { shell: Boolean(head.shell), digest: head.digest, fromQueue: true });
    });
  }

  function pump(sessionId) {
    if (isBlocked(sessionId)) {
      free.delete(sessionId);
      const timer = flushTimers.get(sessionId);
      if (timer) { timer.cancel(); flushTimers.delete(sessionId); }
      return;
    }
    if (free.has(sessionId)) return;
    free.add(sessionId);
    if (heldOf(sessionId).length && !flushTimers.has(sessionId)) flushTimers.set(sessionId, Fam.clock.after(FLUSH_DELAY_MS, () => flushHead(sessionId)));
  }

  const pumpAll = () => Object.keys(Fam.store.get('ui.queue') || {}).forEach(pump);

  Fam.onBoot(() => ['sessions', 'computers', 'ui.forceState', 'ui.queue'].forEach((path) => Fam.store.subscribe(path, pumpAll)));
  Fam.bus.on('app:reset', () => { active.clear(); counters.clear(); free.clear(); flushTimers.clear(); streams.clear(); launches.clear(); });

  Fam.lib.chat.turns = { start, keepHeld, requestCompact, isCompactQueued, compactLaterText, dispatch, holdOf, isCompactCommand, send, resend, cancelSend, resumeArgs, screenTokens, SCREEN_READ_MS, run, compact, isCompacting: (id) => pendingCompactions.has(id), interrupt, isBusy, append, defaultReply, scenarios: SCENARIOS };
}(window.Fam = window.Fam || {}));
