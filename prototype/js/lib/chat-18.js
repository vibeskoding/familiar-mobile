/*
 * chat-18: side questions, "/btw" (owner "owner feedback 2026-12-22", feature 2). Exposes Fam.lib.chat.sideQuestion. Store and fake
 * answering only; the screen is SC-99. Behaviour follows the public documentation of the CLI's /btw command
 * (https://code.claude.com/docs/en/interactive-mode, "Side questions with /btw", read 2026-12-22): the question and its answer are NOT added
 * to the conversation, it works while a turn runs and does not interrupt it, it has no tool access (it answers from what the session
 * already holds), the answer is a single response, earlier side questions are all kept in memory (no count cap, DEC-150; never on disk); the
 * overlay shows the newest 5 earlier ones and a "Show N older" button for the rest, and the answer can be copied as raw Markdown.
 *
 *   sideQuestion.parse(text)             -> null | {question}   "/btw" or "/btw <question>" (case-insensitive, must start the text)
 *   sideQuestion.availability(sessionId) -> {ok, kind: null | 'offline' | 'readonly' | 'untrusted' | 'gone', reason}
 *                                           untrusted: the question runs the CLI in the session's folder without its trust question, and that
 *                                           would start the folder's own hooks and MCP servers, so nothing starts in a folder not trusted yet
 *   sideQuestion.ask(sessionId, text)    -> {ok: true, id} | {ok: false, reason: 'empty' | 'busy' | 'offline' | 'readonly' | 'untrusted' | 'gone'}
 *   sideQuestion.retry(sessionId, id)    asks the same question again (an exchange in the error state)
 *   sideQuestion.list(sessionId)         -> exchanges, oldest first: {id, question, answer, status: 'asking' | 'answered' | 'error', error, askedAt, answeredAt}
 *   sideQuestion.clear(sessionId)        -> the removed exchanges; sideQuestion.restore(sessionId, exchanges) puts them back
 *   sideQuestion.answerFor(question, entries) -> Markdown (pure; from the transcript entries only)
 *
 * Store: `ui.btw.<sessionId>` (an array; never `transcripts.*`, never the session row), so nothing here touches the conversation or the
 * running turn. Complexity: ask O(1); answering is O(transcript entries) once.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const PATH = 'ui.btw.';
  const SHOWN_EARLIER = 5;
  const ANSWER_DELAY_MS = 1500;
  const COMMAND = /^\/btw(?:\s+([\s\S]*))?$/i;
  const REASON = Object.freeze({
    empty: 'Type a question first.',
    busy: 'A side question is already being answered.',
    readonly: 'This session is read-only here, so it cannot take a side question.',
    untrusted: 'Side questions need a trusted folder. Earlier answers stay readable.',
    gone: 'This session no longer exists.',
  });
  const FACT_LINES = 3;
  const SUMMARY_FILES = 4;

  const pathOf = (sessionId) => PATH + sessionId;
  const all = (sessionId) => Fam.store.get(pathOf(sessionId)) || [];
  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id) || null;
  const transcriptOf = (id) => Fam.store.get('transcripts.' + id) || [];
  const forced = () => Fam.store.get('ui.forceState');
  const firstLine = (text) => String(text || '').split(/\r?\n/).map((l) => l.trim()).find(Boolean) || '';

  function parse(text) {
    const m = COMMAND.exec(String(text || '').trim());
    return m ? { question: (m[1] || '').trim() } : null;
  }

  function availability(sessionId) {
    const session = sessionOf(sessionId);
    if (!session) return { ok: false, kind: 'gone', reason: REASON.gone };
    if (session.inPanel || session.inOtherWindow || session.attachedElsewhere) return { ok: false, kind: 'readonly', reason: REASON.readonly };
    const info = Fam.lib.system && Fam.lib.system.connectionInfo ? Fam.lib.system.connectionInfo(session.computerId) : { writable: true };
    if (forced() === 'offline' || !info.writable) {
      return { ok: false, kind: 'offline', reason: (info.reason || 'Not connected to this computer') + '. Side questions run on the computer, so they need a connection.' };
    }
    const { folderNeedsTrust } = Fam.lib.sessions || {};
    if (folderNeedsTrust && folderNeedsTrust(session.computerId, session.cwd || '')) return { ok: false, kind: 'untrusted', reason: REASON.untrusted };
    return { ok: true, kind: null, reason: '' };
  }

  // ---- Fake answering: from the transcript only, no tools ----------------------------------------------------------------------

  const isShellRecord = (e) => Boolean(Fam.lib.system && Fam.lib.system.shellMode && Fam.lib.system.shellMode.isRecord(e)); // a shell command is not a prompt (system-16)

  function factsOf(entries) {
    const facts = { firstPrompt: '', files: [], lastCommand: '', lastReply: '', tools: new Map() };
    entries.forEach((e) => {
      if (e.type === 'user' && !isShellRecord(e) && !facts.firstPrompt) facts.firstPrompt = firstLine(e.text);
      if (e.type === 'assistant' && !e.error && e.text) facts.lastReply = firstLine(e.text);
      if (e.type !== 'tool') return;
      const input = e.input || {};
      facts.tools.set(e.tool, (facts.tools.get(e.tool) || 0) + 1);
      if (input.path && !facts.files.includes(input.path)) facts.files.push(input.path);
      if (input.command) facts.lastCommand = input.command;
    });
    return facts;
  }

  const code = (text) => '`' + String(text).replace(/`/g, '\'') + '`';
  const INTENTS = Object.freeze([
    { id: 'tools', test: /\b(tools?|used)\b/i },
    { id: 'file', test: /\b(files?|config|path|edit(ed)?|chang(e|ed))\b/i },
    { id: 'command', test: /\b(commands?|ran|run|script)\b/i },
    { id: 'summary', test: /\b(summar\w*|recap|so far|status|doing|done)\b/i },
  ]);

  function toolTable(facts) {
    const rows = Array.from(facts.tools.entries()).sort((a, b) => b[1] - a[1]);
    if (!rows.length) return 'No tool has run in this session yet, so there is nothing to count.';
    return ['This session used these tools:', '', '| Tool | Calls |', '|:--|--:|'].concat(rows.map(([name, n]) => '| ' + code(name) + ' | ' + n + ' |')).join('\n');
  }

  function fileAnswer(facts) {
    if (!facts.files.length) return 'No file has been read or changed in this session yet.';
    const last = facts.files[facts.files.length - 1];
    const others = facts.files.slice(-SUMMARY_FILES, -1).reverse();
    return 'The last file touched in this session was ' + code(last) + '.' + (others.length ? '\n\nBefore that: ' + others.map(code).join(', ') + '.' : '');
  }

  function commandAnswer(facts) {
    return facts.lastCommand ? 'The last command was ' + code(facts.lastCommand) + '.' : 'No command has run in this session yet.';
  }

  function summaryAnswer(facts) {
    const lines = ['So far in this session:', '', '- You asked: ' + (facts.firstPrompt || 'nothing yet')];
    if (facts.tools.size) lines.push('- ' + Array.from(facts.tools.values()).reduce((a, b) => a + b, 0) + ' tool calls, touching ' + (facts.files.length ? facts.files.slice(-FACT_LINES).map(code).join(', ') : 'no files'));
    lines.push('- Latest reply: ' + (facts.lastReply || 'none yet'));
    return lines.join('\n');
  }

  function answerFor(question, entries) {
    const facts = factsOf(Array.isArray(entries) ? entries : []);
    const intent = INTENTS.find((i) => i.test.test(String(question || '')));
    const make = { tools: toolTable, file: fileAnswer, command: commandAnswer, summary: summaryAnswer }[intent ? intent.id : 'summary'];
    return make(facts);
  }

  // ---- Exchanges ---------------------------------------------------------------------------------------------------------------

  const write = (sessionId, list) => Fam.store.set(pathOf(sessionId), list);
  const patch = (sessionId, id, fields) => write(sessionId, all(sessionId).map((x) => (x.id === id ? Object.assign({}, x, fields) : x)));

  function settle(sessionId, id) {
    const exchange = all(sessionId).find((x) => x.id === id);
    if (!exchange || exchange.status !== 'asking') return;
    const gate = availability(sessionId);
    if (forced() === 'error') { patch(sessionId, id, { status: 'error', error: 'The computer could not answer this side question. Try again in a moment.' }); return; }
    if (!gate.ok) { patch(sessionId, id, { status: 'error', error: 'The connection was lost before the answer arrived.' }); return; }
    patch(sessionId, id, { status: 'answered', answer: answerFor(exchange.question, transcriptOf(sessionId)), answeredAt: Fam.clock.now() });
  }

  function start(sessionId, question, id) {
    const exchange = { id, question, answer: '', status: 'asking', error: '', askedAt: Fam.clock.now(), answeredAt: null };
    write(sessionId, all(sessionId).filter((x) => x.id !== id).concat([exchange]));
    Fam.clock.after(ANSWER_DELAY_MS, () => settle(sessionId, id));
    return id;
  }

  function ask(sessionId, text) {
    const question = String(text || '').trim();
    if (!question) return { ok: false, reason: 'empty' };
    const gate = availability(sessionId);
    if (!gate.ok) return { ok: false, reason: gate.kind };
    if (all(sessionId).some((x) => x.status === 'asking')) return { ok: false, reason: 'busy' };
    return { ok: true, id: start(sessionId, question, Fam.id('btw')) };
  }

  function retry(sessionId, id) {
    const exchange = all(sessionId).find((x) => x.id === id);
    if (!exchange) return { ok: false, reason: 'gone' };
    const gate = availability(sessionId);
    if (!gate.ok) return { ok: false, reason: gate.kind };
    return { ok: true, id: start(sessionId, exchange.question, id) };
  }

  function clear(sessionId) {
    const removed = all(sessionId);
    write(sessionId, []);
    return removed;
  }

  Fam.lib.chat.sideQuestion = {
    SHOWN_EARLIER, REASON, parse, availability, ask, retry, clear, answerFor,
    list: all, restore: (sessionId, exchanges) => write(sessionId, exchanges.concat(all(sessionId))),
  };
}(window.Fam = window.Fam || {}));
