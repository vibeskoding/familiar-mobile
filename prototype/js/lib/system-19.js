(function (Fam) {
  'use strict';
  /*
   * system-19: the transcript allow-list and injected text (parity batch B, H-03, US-188, US-189, DEC-159; aligned with familiar-vscode on 2026-12-22).
   * Exposes Fam.lib.system.transcriptAllow. The prototype's store holds entries that are already parsed; this lib is the rule that decides which of them are
   * drawn, so the real reader (a shared corpus function, proposal TE-196) can be checked against the same cases.
   *
   *   project(entries) -> entries to draw (pure, O(n) time, O(n) space)
   *     - Drawn types only: DRAWN (user, assistant, error, tool, subagent, diff, image, system, compaction, steps, thinking, card, workflow, large, unsupported).
   *       Only user, assistant and system (the compaction boundary) RECORDS are drawn; every other record type (titles, snapshots, queue operations, API
   *       requests, cost state, hooks, modes, links, and any type a later CLI adds) is skipped silently, with or without a message. A sidechain is never drawn.
   *     - A user or assistant record whose content cannot be read (`unreadable`) is ONE row "Unsupported item" each; it never collapses with its neighbours.
   *     - An assistant record with `blocks` is judged by its FIRST block: text, thinking, redacted_thinking, tool_use, server_tool_use and mcp_tool_use are
   *       known; any other first-block type is "Unsupported item"; no block at all is skipped. (An entry without `blocks` is already parsed: drawn.)
   *     - A meta user record whose text is `[Image: source: <path>]` (a picture pasted in the CLI terminal) is not drawn.
   *     - Injected text in a user entry is cleaned (cleanPrompt): the entry keeps its id and the cleaned text; each injected block that carries
   *       meaning becomes one compact system line before it (id `<id>:n<i>`); an entry that holds nothing else is dropped.
   *   cleanPrompt(text) -> {text, notes: string[], changed}
   *     task notification -> "Background task: <summary>"; slash command -> "Ran /cmd args"; local command output -> its first line (+ " ..."
   *     when longer); system reminder, local command caveat and editor context blocks are cut out of the prompt.
   *   splitHidden(text) -> {text, notes: string[]}   for a tool result: hidden-tag blocks are NEVER deleted, they are taken out of the output
   *     and returned whole so the row can show them collapsed as "System note".
   *   firstBlockKnown(blocks) -> 'known' | 'unsupported' | 'none'; isImageSourceMeta(entry) -> boolean
   * Untrusted text: nothing here parses HTML; the tags are matched by a fixed closed list and the rest stays plain text.
   * Complexity: every function is one linear pass over its input (regular expressions on a closed tag list, no backtracking across tags).
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const DRAWN = new Set(['user', 'assistant', 'error', 'tool', 'subagent', 'diff', 'image', 'system', 'compaction', 'steps', 'thinking', 'card', 'workflow', 'large', 'unsupported']);
  const KNOWN_FIRST_BLOCKS = new Set(['text', 'thinking', 'redacted_thinking', 'tool_use', 'server_tool_use', 'mcp_tool_use']);
  const IMAGE_SOURCE_RE = /^\[Image: source: [^\]]+\]$/;
  const CUT_TAGS = ['system-reminder', 'local-command-caveat', 'ide_opened_file', 'ide_selection', 'ide_diagnostics'];
  const HIDDEN_TAGS = ['system-reminder', 'local-command-caveat'];
  const NOTE_LINE_CHARS = 160;

  const blockRe = (tag) => new RegExp('<' + tag + '(?:\\s[^>]*)?>([\\s\\S]*?)</' + tag + '>', 'g');
  const CUT_RES = CUT_TAGS.map(blockRe);
  const HIDDEN_RES = HIDDEN_TAGS.map(blockRe);
  const TASK_RE = blockRe('task-notification');
  const STDOUT_RE = blockRe('local-command-stdout');
  const CMD_NAME_RE = blockRe('command-name');
  const CMD_ARGS_RE = blockRe('command-args');
  const CMD_MESSAGE_RE = blockRe('command-message');
  const SUMMARY_RE = /<summary>([\s\S]*?)<\/summary>/;
  const INJECTED_RE = /<(?:system-reminder|local-command-caveat|ide_opened_file|ide_selection|ide_diagnostics|task-notification|local-command-stdout|command-name|command-message|command-args)[\s>]/;

  const clip = (s) => (s.length > NOTE_LINE_CHARS ? s.slice(0, NOTE_LINE_CHARS - 1) + '…' : s);
  const firstOf = (re, text) => { re.lastIndex = 0; const m = re.exec(text); re.lastIndex = 0; return m ? m[1].trim() : ''; };

  function cleanPrompt(raw) {
    const text = String(raw === undefined || raw === null ? '' : raw);
    if (!INJECTED_RE.test(text)) return { text, notes: [], changed: false };
    const notes = [];
    let rest = text;
    rest = rest.replace(TASK_RE, (all, inner) => {
      const summary = (SUMMARY_RE.exec(inner) || [])[1];
      notes.push('Background task: ' + clip((summary || 'finished').trim()));
      return '';
    });
    const name = firstOf(CMD_NAME_RE, rest);
    if (name) {
      const args = firstOf(CMD_ARGS_RE, rest);
      notes.push(clip('Ran ' + name + (args ? ' ' + args : '')));
      rest = rest.replace(CMD_NAME_RE, '').replace(CMD_MESSAGE_RE, '').replace(CMD_ARGS_RE, '');
    }
    rest = rest.replace(STDOUT_RE, (all, inner) => {
      const lines = inner.split('\n').map((l) => l.trim()).filter(Boolean);
      if (lines.length) notes.push(clip(lines[0] + (lines.length > 1 ? ' …' : '')));
      return '';
    });
    CUT_RES.forEach((re) => { rest = rest.replace(re, ''); });
    return { text: rest.trim(), notes, changed: true };
  }

  function splitHidden(raw) {
    let text = String(raw === undefined || raw === null ? '' : raw);
    const notes = [];
    HIDDEN_RES.forEach((re) => {
      text = text.replace(re, (all) => { notes.push(all); return ''; });
    });
    return { text: notes.length ? text.trim() : text, notes };
  }

  function firstBlockKnown(blocks) {
    if (!Array.isArray(blocks) || !blocks.length) return 'none';
    const first = blocks[0];
    return first && KNOWN_FIRST_BLOCKS.has(first.type) ? 'known' : 'unsupported';
  }

  const isImageSourceMeta = (entry) => entry.type === 'user' && IMAGE_SOURCE_RE.test(String(entry.text === undefined || entry.text === null ? '' : entry.text).trim());

  function userParts(entry) {
    const c = cleanPrompt(entry.text);
    if (!c.changed) return [entry];
    const out = c.notes.map((text, i) => ({ id: entry.id + ':n' + i, type: 'system', kind: 'note', ts: entry.ts, text }));
    if (c.text) out.push(Object.assign({}, entry, { text: c.text }));
    return out;
  }

  function project(entries) {
    const out = [];
    (entries || []).forEach((entry) => {
      if (!entry || entry.sidechain) return;
      if (entry.type === 'unreadable') { out.push({ id: entry.id, type: 'unsupported', ts: entry.ts, role: entry.role }); return; }
      if (!DRAWN.has(entry.type)) return;
      if (entry.type === 'assistant' && entry.blocks !== undefined) {
        const kind = firstBlockKnown(entry.blocks);
        if (kind === 'none') return;
        if (kind === 'unsupported') { out.push({ id: entry.id, type: 'unsupported', ts: entry.ts, role: 'assistant' }); return; }
      }
      if (isImageSourceMeta(entry)) return;
      if (entry.type === 'user') userParts(entry).forEach((e) => out.push(e));
      else out.push(entry);
    });
    return out;
  }

  Fam.lib.system.transcriptAllow = { project, cleanPrompt, splitHidden, firstBlockKnown, isImageSourceMeta, DRAWN, HIDDEN_TAGS, KNOWN_FIRST_BLOCKS };
}(window.Fam = window.Fam || {}));
