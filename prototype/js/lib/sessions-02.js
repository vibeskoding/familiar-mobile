(function (Fam) {
  'use strict';
  /*
   * Fam.lib.sessions, part 2 of 2: pure session logic, no DOM. Owner b01-sess-lib. Ported from familiar-vscode
   * src/core/model.js and src/core/grouping.js (state words and sort labels use the mobile vocabulary of SPEC 0.4 and SC-52).
   * Call at render time. `now` defaults to Fam.clock.now(); `s` is a session record of the store.
   *
   * Conventions: store.archived / store.unarchivedAt = {<session id>: epoch ms}; session.groupId = custom group id;
   * groups = [{id, name}] in stored order; session.removePendingUntil = epoch ms | null.
   *
   * IDENTITY AND TEXT
   *   keyOf(s) -> string                       short id ('s18'), else sessionId
   *   labelOf(s) -> string                     name, else title, else id, else folder name; one clean line
   *   cleanLine(value, max?) -> string         visible escapes (Fam.text.safe), one line, at most 200 chars
   *   recency(s) -> ms                         lastActivity, else updatedAt, else startedAt
   *   lastActive(s, now?) -> ms                now while working, else recency
   *   ageShort(ms, now?) -> 'now'|'5m'|'13h'|'3d'   '' when unknown
   *   agoWords(ms, now?) -> '5 minutes'        '' when unknown
   *   localStamp(ms) -> '2026-12-21 14:02 +07:00'
   *   stateWordOf(s) -> {key, text, tone}      key = state key or 'failed'; tone 'attention' (Needs you, Failed, Interrupted, Rewound) | 'muted'
   *   STATE_WORDS                              {state key: mobile word}
   *   accessibleLabel(s, {folders, archived, subpath, project, computer, now}) -> string   screen-reader name of a row
   *   detailRows(s, {extra:[[k,v]], now}) -> {title, rows:[[key, value]]}        State..Summary, then `extra`, then "In Familiar for Visual Studio Code" (SPEC D.5)
   * STATE AND FILTERS
   *   isLiveJob(s), isRunningJob(s), hasProcess(s) -> boolean
   *   isEmptyPanel(s, transcripts) -> boolean   a chat-panel process with no conversation (P-135): listed nowhere
   *   stateCounts(sessions) -> {waiting, stopped, working, panel, done, interrupted, saved, rewound: n}
   *   stateSummary(counts) -> '1 needs you · 2 working'   zero states omitted, '' when none
   *   FILTER_STATES                            {'needs-you','working','done','stopped','saved': [state keys]} (Inbox chips)
   * PATHS AND PANEL
   *   canOpenInPanel(s, folders), isElsewhere(s, folders) -> boolean
   *   aliasesOf(projects) -> {path: alias};  folderLabel(path, aliases) -> alias || folder name
   * SORT
   *   SORTS {key: {label, compare}}, SORT_KEYS [6 keys], STATUS_ORDER, DEFAULT_SORT
   *   sortKey(value) -> key (unknown -> 'nameAsc');  comparator(value) -> (a, b) => number
   *   sortSessions(list, value) -> new sorted array;  byName, byRecency, byWaitingSince (comparators)
   * ARCHIVE AND REMOVAL
   *   isArchived(s, store, days, now?) -> boolean       by hand, or idle (no process) longer than `days` (0 = off)
   *   clearedArchiveMarks(sessions, store) -> [id]      marks that later use of the session has cleared
   *   isRemovalPending(s, now?) -> boolean
   *   partitionBackground(sessions, {store, archiveAfterDays, now}) -> {background:[], archived:[]}
   * GROUPING
   *   folderGroups(sessions, {folders, knownRoots, compare, aliases}) ->
   *       [{key, root, workspace, unknown, name, label, aliased, description, path, computerId, states, count,
   *         items:[{session, subpath}]}]          this window's (current project) folders first, then the others by label,
   *                                               'Unknown folder' last
   *   groupBackground(sessions, groups, compare) -> [{id, name, sessions}]   stored order; the sessions in no group (id null) last,
   *                                                    named 'Ungrouped' only when a group exists, else 'Sessions'
   *   buildProjectTree(rootPath, sessions, compare) -> {name, path, folders:[node], sessions:[s]}
   *   countSessions(node) -> number
   * INBOX
   *   inboxSections(sessions, {computers, filter:{states, computerIds}, groupByComputer, store, archiveAfterDays, now}) ->
   *       [{id:'needs-you'|'working'|'recent'|'computer:<id>'|'not-connected', title, items}]   empty sections omitted
   *   needsYouCount(sessions, {computers, store, archiveAfterDays, now}) -> number           never filtered
   */
  const L = Fam.lib.sessions = Fam.lib.sessions || {};

  const MINUTES_PER_HOUR = 60;
  const HOURS_PER_DAY = 24;
  const HOURS_SHOWN_AS_HOURS = 48;
  const MARK_SLACK_MS = 2000;
  const NAME_MAX_CHARS = 200;
  const DETAIL_VALUE_CHARS = 120;
  const SHORT_ID_CHARS = 8;
  const MAX_PARENT_CHARS = 40;
  const KEPT_TAIL_SEGMENTS = 2;
  const MIN_SEGMENTS_TO_SHORTEN = KEPT_TAIL_SEGMENTS + 2;
  const ELLIPSIS = '…';
  const JUST_NOW = 'now';
  const UNGROUPED = 'Ungrouped';
  const NO_GROUPS = 'Sessions'; // with no group there is nothing to be outside of
  const UNKNOWN_FOLDER = 'Unknown folder';
  const HOME_RE = /^\/(?:home|Users)\/[^/]+/;
  const ONLINE = 'connected';
  const DEFAULT_SORT = 'statusAsc';

  const STATE_WORDS = Object.freeze({
    panel: 'In Visual Studio Code', waiting: 'Needs you', working: 'Working', idle: 'Idle', done: 'Done', stopped: 'Stopped or failed',
    saved: 'Saved', interrupted: 'Interrupted', rewound: 'Rewound',
  });
  const FAILED_WORD = 'Failed';
  const ATTENTION_STATES = new Set(['waiting', 'interrupted', 'rewound']);
  const STATE_NOUNS = Object.freeze({
    waiting: 'needs you', stopped: 'stopped', working: 'working', idle: 'idle', panel: 'in Visual Studio Code', done: 'done',
    interrupted: 'interrupted', saved: 'saved', rewound: 'rewound',
  });
  // What the Inbox filter chips stand for (SC-09, US-095).
  const FILTER_STATES = Object.freeze({
    'needs-you': ['waiting'], working: ['working'], done: ['done'], stopped: ['stopped'], saved: ['saved', 'interrupted', 'rewound'],
  });
  // Needs input first, then failed; same status: by name (familiar-vscode STATUS_ORDER).
  const STATUS_ORDER = Object.freeze(['waiting', 'stopped', 'working', 'idle', 'panel', 'done', 'interrupted', 'saved', 'rewound']);

  const nowMs = () => Fam.clock.now();
  const stateOf = (s) => Fam.model.shownStateOf(s);
  const pad2 = (n) => String(n).padStart(2, '0');
  const collate = (x, y) => x.localeCompare(y, undefined, { numeric: true, sensitivity: 'base' });
  const trimSlash = (p) => String(p).replace(/\/+$/, '');

  /* ---------- identity and text ---------- */

  function cleanLine(value, max) {
    if (value === undefined || value === null) return '';
    const line = Fam.text.safe(value).replace(/\s+/g, ' ').trim();
    return Fam.text.truncate(line, max || NAME_MAX_CHARS);
  }

  function keyOf(s) { return String(s.id || s.sessionId); }

  function labelOf(s) {
    const candidates = [s.name, s.title, s.id, s.cwd ? Fam.path.basename(s.cwd) : ''];
    return candidates.map((c) => cleanLine(c)).find(Boolean) || 'session';
  }

  function recency(s) {
    for (const v of [s.lastActivity, s.updatedAt, s.startedAt]) if (Number.isFinite(v)) return v;
    return 0;
  }

  function hasProcess(s) { return Fam.model.hasProcess(s); }

  function lastActive(s, now) {
    return s.state === 'working' || s.status === 'busy' ? (now === undefined ? nowMs() : now) : recency(s);
  }

  function minutesSince(ms, now) { return Math.max(0, Math.round((now - ms) / Fam.MS.minute)); }

  function ageShort(ms, now) {
    if (!Number.isFinite(ms) || ms <= 0) return '';
    const at = now === undefined ? nowMs() : now;
    if (at - ms < Fam.MS.minute) return JUST_NOW;
    const minutes = minutesSince(ms, at);
    if (minutes < MINUTES_PER_HOUR) return minutes + 'm';
    const hours = Math.floor(minutes / MINUTES_PER_HOUR);
    return hours < HOURS_SHOWN_AS_HOURS ? hours + 'h' : Math.floor(hours / HOURS_PER_DAY) + 'd';
  }

  function agoWords(ms, now) {
    if (!Number.isFinite(ms) || ms <= 0) return '';
    const minutes = minutesSince(ms, now === undefined ? nowMs() : now);
    const perDay = MINUTES_PER_HOUR * HOURS_PER_DAY;
    const [n, unit] = minutes < MINUTES_PER_HOUR ? [minutes, 'minute']
      : minutes < perDay ? [Math.floor(minutes / MINUTES_PER_HOUR), 'hour'] : [Math.floor(minutes / perDay), 'day'];
    return n + ' ' + unit + (n === 1 ? '' : 's');
  }

  function localStamp(ms) {
    if (!Number.isFinite(ms) || ms <= 0) return '';
    const offset = Fam.config.tzOffsetMin;
    const abs = Math.abs(offset);
    return Fam.format.dateTime(ms) + ' ' + (offset >= 0 ? '+' : '-') + pad2(Math.floor(abs / MINUTES_PER_HOUR)) + ':' + pad2(abs % MINUTES_PER_HOUR);
  }

  function isFailed(s) { return stateOf(s) === 'stopped' && (s.state === 'failed' || s.endState === 'failed'); }

  function stateWordOf(s) {
    const state = stateOf(s);
    const failed = isFailed(s);
    return {
      key: failed ? 'failed' : state,
      text: failed ? FAILED_WORD : STATE_WORDS[state],
      tone: failed || ATTENTION_STATES.has(state) ? 'attention' : 'muted',
    };
  }

  // The row's own name carries everything its status icon says (DEC-165): the state word, the status where the word does not say it
  // (an archived or chat-panel session), the place and the fork.
  function accessibleLabel(s, opts) {
    const o = opts || {};
    const now = o.now === undefined ? nowMs() : o.now;
    const icon = Fam.model.iconOf(s, o.folders || [], { archived: o.archived });
    const status = icon.status === 'archived' || icon.state === 'panel' ? Fam.model.STATUSES[icon.status].toLowerCase() : '';
    const where = icon.relation === 'overlap' ? 'parent folder of the current project' : Fam.model.PLACES[icon.location];
    const ago = agoWords(lastActive(s, now), now);
    return [labelOf(s), stateWordOf(s).text.toLowerCase(), status, hasProcess(s) ? 'process running' : 'no process', where, icon.fork ? 'forked' : '',
      o.subpath ? 'in ' + o.subpath : '', o.project, o.computer, ago ? 'last active ' + ago + ' ago' : '']
      .filter(Boolean).join(', ');
  }

  function firstLine(text) {
    if (typeof text !== 'string') return '';
    const line = text.split('\n').map((l) => l.trim()).find(Boolean) || '';
    return line.replace(/\*\*|__|`/g, '').replace(/^[#>*-]+\s*/, '');
  }

  // The extension's own label for the state, shown in Details only ("In Familiar for Visual Studio Code").
  function extensionStateText(s) {
    const state = stateOf(s);
    if (state === 'rewound') return 'Rewound or forked into a newer chat (' + String(s.rewoundTo).slice(0, SHORT_ID_CHARS) + ')';
    return Fam.model.stateLabelOf(s);
  }

  function processText(s) {
    if (!hasProcess(s)) return 'not running';
    const base = s.pid ? 'pid ' + s.pid : 'running';
    return s.inOtherWindow ? base + ' (another Visual Studio Code window)' : base;
  }

  function detailRows(s, opts) {
    const o = opts || {};
    const now = o.now === undefined ? nowMs() : o.now;
    const last = lastActive(s, now);
    const rows = [
      ['State', stateWordOf(s).text], ['Folder', s.cwd],
      ['Session id', s.sessionId], ['Job id', s.kind === 'background' ? s.jobId : ''], ['Process', processText(s)],
      ['Last active', last ? localStamp(last) + ' (' + (ageShort(last, now) === JUST_NOW ? 'just now' : ageShort(last, now) + ' ago') + ')' : ''],
      ['Started', Number.isFinite(s.startedAt) ? localStamp(s.startedAt) : ''],
      ['Prompt', firstLine(s.firstPrompt)], ['Summary', s.summary],
    ].concat(o.extra || [], [['In Familiar for Visual Studio Code', extensionStateText(s)]]);
    return {
      title: labelOf(s),
      rows: rows.map(([k, v]) => [k, cleanLine(v, DETAIL_VALUE_CHARS)]).filter(([, v]) => v !== ''),
    };
  }

  /* ---------- state ---------- */

  function isLiveJob(s) {
    if (!s || s.kind !== 'background') return false;
    const state = stateOf(Object.assign({}, s, { pid: undefined, hasProcess: undefined }));
    return state === 'working' || state === 'waiting';
  }

  function isRunningJob(s) { return Boolean(s) && s.kind === 'background' && (hasProcess(s) || isLiveJob(s)); }

  // A chat-panel process that holds no conversation yet (no transcript): a new chat appears after its first message.
  function isEmptyPanel(s, transcripts) {
    const entries = transcripts && transcripts[keyOf(s)];
    return Boolean(s.inPanel || s.inOtherWindow) && (Boolean(s.empty) || !(entries && (entries.length || (entries.entries && entries.entries.length))));
  }

  function stateCounts(sessions) {
    const counts = {};
    STATUS_ORDER.forEach((k) => { counts[k] = 0; });
    sessions.forEach((s) => { counts[stateOf(s)] += 1; });
    return counts;
  }

  function stateSummary(counts) {
    return STATUS_ORDER.filter((k) => counts[k] > 0).map((k) => counts[k] + ' ' + STATE_NOUNS[k]).join(' · ');
  }

  /* ---------- paths and panel ---------- */

  function sameFolder(a, b) { return trimSlash(a) === trimSlash(b); }

  function canOpenInPanel(s, folders) {
    return Boolean(s && s.sessionId && s.cwd) && (folders || []).some((f) => sameFolder(s.cwd, f));
  }

  function isElsewhere(s, folders) {
    return Boolean(s && s.sessionId && s.cwd && folders && folders.length) && !canOpenInPanel(s, folders);
  }

  function aliasesOf(projects) {
    const out = {};
    (projects || []).forEach((p) => { if (p.alias) out[p.path] = p.alias; });
    return out;
  }

  function folderLabel(path, aliases) {
    return cleanLine((aliases || {})[path]) || cleanLine(Fam.path.basename(path)) || path;
  }

  /* ---------- sort ---------- */

  function byName(a, b) { return collate(labelOf(a), labelOf(b)) || (recency(b) - recency(a)); }
  function byRecency(a, b) { return (recency(b) - recency(a)) || byName(a, b); }
  function byLastActive(a, b) { return (lastActive(b) - lastActive(a)) || byName(a, b); }
  function byStatus(a, b) { return (STATUS_ORDER.indexOf(stateOf(a)) - STATUS_ORDER.indexOf(stateOf(b))) || byName(a, b); }
  const reversed = (compare) => (a, b) => compare(b, a);

  function waitingSince(s) { return Number.isFinite(s.waitingSince) ? s.waitingSince : recency(s); }
  // Oldest wait first (US-017.3).
  function byWaitingSince(a, b) { return (waitingSince(a) - waitingSince(b)) || byName(a, b); }

  const SORTS = Object.freeze({
    nameAsc: { label: 'Name A → Z', compare: byName },
    nameDesc: { label: 'Name Z → A', compare: reversed(byName) },
    timeDesc: { label: 'Last active, newest first', compare: byLastActive },
    timeAsc: { label: 'Last active, oldest first', compare: reversed(byLastActive) },
    statusAsc: { label: 'Status: needs you first', compare: byStatus },
    statusDesc: { label: 'Status, reversed', compare: reversed(byStatus) },
  });
  const SORT_KEYS = Object.freeze(Object.keys(SORTS));

  function sortKey(value) { return SORTS[value] ? value : 'nameAsc'; }
  function comparator(value) { return SORTS[sortKey(value)].compare; }
  function sortSessions(list, value) { return list.slice().sort(comparator(value)); }

  /* ---------- archive and removal ---------- */

  function markCleared(s, mark) { return Number.isFinite(s.lastActivity) && s.lastActivity > mark + MARK_SLACK_MS; }

  function clearedArchiveMarks(sessions, store) {
    const marks = (store && store.archived) || {};
    return sessions.filter((s) => marks[keyOf(s)] && markCleared(s, marks[keyOf(s)])).map(keyOf);
  }

  function isArchived(s, store, days, now) {
    const at = now === undefined ? nowMs() : now;
    const key = keyOf(s);
    const mark = store && store.archived && store.archived[key];
    if (mark && !markCleared(s, mark)) return true;
    const limitDays = Number(days);
    if (!(limitDays > 0) || hasProcess(s) || isLiveJob(s)) return false;
    const limit = at - limitDays * Fam.MS.day;
    const unarchived = (store && store.unarchivedAt && store.unarchivedAt[key]) || 0;
    return recency(s) > 0 && recency(s) < limit && unarchived < limit;
  }

  function isRemovalPending(s, now) {
    return Number.isFinite(s.removePendingUntil) && s.removePendingUntil > (now === undefined ? nowMs() : now);
  }

  function partitionBackground(sessions, opts) {
    const o = opts || {};
    const now = o.now === undefined ? nowMs() : o.now;
    const out = { background: [], archived: [] };
    sessions.forEach((s) => {
      if (s.kind !== 'background' || isRemovalPending(s, now)) return;
      (isArchived(s, o.store, o.archiveAfterDays, now) ? out.archived : out.background).push(s);
    });
    return out;
  }

  /* ---------- grouping ---------- */

  function isInsideFolder(cwd, folder) {
    const base = trimSlash(folder);
    return cwd === base || cwd.indexOf(base + '/') === 0;
  }

  function deepestFolder(cwd, folders) {
    let best = '';
    folders.forEach((f) => { if (isInsideFolder(cwd, f) && trimSlash(f).length >= best.length) best = trimSlash(f); });
    return best;
  }

  // familiar-vscode finds the root by the open folder, else the nearest `.git`; the prototype has no file system, so the
  // known project folders stand in for the repositories.
  function placeOf(s, folders, knownRoots) {
    if (!s.cwd || s.cwd.charAt(0) !== '/') return { root: '', workspace: false, unknown: true };
    const open = deepestFolder(s.cwd, folders);
    if (open) return { root: open, workspace: true, unknown: false };
    return { root: deepestFolder(s.cwd, knownRoots) || trimSlash(s.cwd), workspace: false, unknown: false };
  }

  function subpathOf(cwd, root) {
    return cwd && root && cwd.indexOf(trimSlash(root) + '/') === 0 ? cwd.slice(trimSlash(root).length + 1) : '';
  }

  // The folder that holds `root` for the dim line of a group: the home folder is `~`; a long path keeps its first segment
  // and its last two around an ellipsis. '' for a root without a parent.
  function parentLabel(root) {
    const parent = Fam.path.dirname(root);
    if (parent === root) return '';
    const home = HOME_RE.exec(parent);
    const underHome = Boolean(home) && (parent === home[0] || parent.indexOf(home[0] + '/') === 0);
    const head = underHome ? '~/' : '/';
    const rest = underHome ? parent.slice(home[0].length + 1) : parent.slice(1);
    const full = underHome && !rest ? '~' : head + rest;
    const segments = rest.split('/').filter(Boolean);
    if (full.length <= MAX_PARENT_CHARS || segments.length < MIN_SEGMENTS_TO_SHORTEN) return full;
    const short = head + segments[0] + '/' + ELLIPSIS + '/' + segments.slice(-KEPT_TAIL_SEGMENTS).join('/');
    return short.length < full.length ? short : full;
  }

  function describeGroup(place, computerId, sessions, opts) {
    const sorted = sessions.slice().sort(opts.compare);
    const name = place.unknown ? UNKNOWN_FOLDER : cleanLine(Fam.path.basename(place.root));
    const alias = place.unknown ? '' : cleanLine(opts.aliases[place.root]);
    return {
      key: computerId + '|' + (place.unknown ? '' : place.root),
      root: place.root,
      computerId,
      workspace: place.workspace,
      unknown: place.unknown,
      name,
      label: alias || name,
      aliased: Boolean(alias),
      description: place.unknown ? '' : cleanLine(parentLabel(place.root)),
      path: place.unknown ? '' : cleanLine(place.root),
      states: stateCounts(sorted),
      count: sorted.length,
      items: sorted.map((session) => ({ session, subpath: place.unknown ? '' : cleanLine(subpathOf(session.cwd, place.root)) })),
    };
  }

  const GROUP_RANK = (g) => (g.unknown ? 2 : g.workspace ? 0 : 1);

  // O(n * (F + K) + n log n) for n sessions, F open folders, K known roots; O(n) space.
  function folderGroups(sessions, opts) {
    const o = Object.assign({ folders: [], knownRoots: [], compare: byName, aliases: {} }, opts);
    const places = new Map();
    const members = new Map();
    sessions.forEach((s) => {
      const place = placeOf(s, o.folders, o.knownRoots);
      const computerId = s.computerId || '';
      const id = computerId + '|' + (place.unknown ? '' : place.root);
      if (!places.has(id)) { places.set(id, { place, computerId }); members.set(id, []); }
      members.get(id).push(s);
    });
    return Array.from(places, ([id, p]) => describeGroup(p.place, p.computerId, members.get(id), o))
      .sort((a, b) => (GROUP_RANK(a) - GROUP_RANK(b)) || collate(a.label, b.label) || collate(a.key, b.key));
  }

  // O(S log S): one sort per group.
  function groupBackground(sessions, groups, compare) {
    const cmp = compare || byName;
    const by = new Map(groups.map((g) => [g.id, []]));
    const loose = [];
    sessions.forEach((s) => (by.has(s.groupId) ? by.get(s.groupId) : loose).push(s));
    const out = groups.map((g) => ({ id: g.id, name: g.name, sessions: by.get(g.id).sort(cmp) }));
    if (loose.length) out.push({ id: null, name: groups.length ? UNGROUPED : NO_GROUPS, sessions: loose.sort(cmp) });
    return out;
  }

  function newNode(name, path) { return { name, path, folders: new Map(), sessions: [] }; }

  // A node per folder that holds sessions or leads to one; chains of empty folders are compacted into one `a/b/c` node.
  function compactChain(folder) {
    let cur = folder;
    while (!cur.sessions.length && cur.folders.length === 1) {
      const only = cur.folders[0];
      cur = Object.assign({}, only, { name: cur.name + '/' + only.name });
    }
    return cur;
  }

  function finishNode(node, compare) {
    const folders = Array.from(node.folders.values()).map((f) => compactChain(finishNode(f, compare)));
    folders.sort((a, b) => collate(a.name, b.name));
    return { name: node.name, path: node.path, folders, sessions: node.sessions.slice().sort(compare) };
  }

  // O(S * d + N log N) for S sessions, folder depth d below the root and N nodes; O(N + S) space.
  function buildProjectTree(root, sessions, compare) {
    const top = newNode(Fam.path.basename(root), trimSlash(root));
    sessions.forEach((s) => {
      if (s.cwd && !isInsideFolder(s.cwd, root)) return;
      let node = top;
      subpathOf(s.cwd, root).split('/').filter(Boolean).forEach((part) => {
        if (!node.folders.has(part)) node.folders.set(part, newNode(part, Fam.path.join(node.path, part)));
        node = node.folders.get(part);
      });
      node.sessions.push(s);
    });
    return finishNode(top, compare || byName);
  }

  function countSessions(node) { return node.sessions.length + node.folders.reduce((n, f) => n + countSessions(f), 0); }

  /* ---------- inbox ---------- */

  function offlineComputerIds(computers) {
    return new Set((computers || []).filter((c) => c.status !== ONLINE).map((c) => c.id));
  }

  // Sessions the Inbox may show: archived ones only when they need you, and none that wait to be removed.
  function inboxCandidates(sessions, o, now) {
    return sessions.filter((s) => !isRemovalPending(s, now)
      && (stateOf(s) === 'waiting' || !isArchived(s, o.store, o.archiveAfterDays, now)));
  }

  function matchesFilter(s, filter) {
    const states = (filter && filter.states) || [];
    const computerIds = (filter && filter.computerIds) || [];
    const stateOk = !states.length || states.some((chip) => (FILTER_STATES[chip] || []).indexOf(stateOf(s)) !== -1);
    return stateOk && (!computerIds.length || computerIds.indexOf(s.computerId) !== -1);
  }

  function computerOrder(computers) {
    const order = new Map((computers || []).map((c, i) => [c.id, i]));
    return (id) => (order.has(id) ? order.get(id) : order.size);
  }

  function section(id, title, items) { return { id, title, items }; }

  function computerSections(items, computers) {
    const rank = computerOrder(computers);
    const names = new Map((computers || []).map((c) => [c.id, c.name]));
    const ids = Array.from(new Set(items.map((s) => s.computerId))).sort((a, b) => rank(a) - rank(b));
    return ids.map((id) => section('computer:' + id, names.get(id) || String(id),
      items.filter((s) => s.computerId === id).sort(byRecency)));
  }

  function inboxSections(sessions, opts) {
    const o = opts || {};
    const now = o.now === undefined ? nowMs() : o.now;
    const offline = offlineComputerIds(o.computers);
    const shown = inboxCandidates(sessions, o, now).filter((s) => matchesFilter(s, o.filter));
    const live = shown.filter((s) => !offline.has(s.computerId));
    const needs = live.filter((s) => stateOf(s) === 'waiting').sort(byWaitingSince);
    const rest = live.filter((s) => stateOf(s) !== 'waiting');
    const rank = computerOrder(o.computers);
    const away = shown.filter((s) => offline.has(s.computerId))
      .sort((a, b) => (rank(a.computerId) - rank(b.computerId)) || byRecency(a, b));
    const middle = o.groupByComputer ? computerSections(rest, o.computers) : [
      section('working', 'Working', rest.filter((s) => stateOf(s) === 'working').sort(byRecency)),
      section('recent', 'Recent', rest.filter((s) => stateOf(s) !== 'working').sort(byRecency)),
    ];
    return [section('needs-you', 'Needs you', needs)].concat(middle, [section('not-connected', 'Not connected', away)])
      .filter((sec) => sec.items.length);
  }

  function needsYouCount(sessions, opts) {
    const o = opts || {};
    const now = o.now === undefined ? nowMs() : o.now;
    const offline = offlineComputerIds(o.computers);
    return inboxCandidates(sessions, o, now).filter((s) => !offline.has(s.computerId) && stateOf(s) === 'waiting').length;
  }

  Object.assign(L, {
    UNGROUPED, UNKNOWN_FOLDER, STATE_WORDS, FILTER_STATES, STATUS_ORDER, SORTS, SORT_KEYS, DEFAULT_SORT,
    keyOf, labelOf, cleanLine, recency, lastActive, ageShort, agoWords, localStamp, stateWordOf, accessibleLabel, detailRows,
    hasProcess, isLiveJob, isRunningJob, isEmptyPanel, stateCounts, stateSummary, canOpenInPanel, isElsewhere, aliasesOf, folderLabel,
    sortKey, comparator, sortSessions, byName, byRecency, byWaitingSince, isArchived, clearedArchiveMarks, isRemovalPending,
    partitionBackground, folderGroups, groupBackground, buildProjectTree, countSessions, inboxSections, needsYouCount,
  });
}(window.Fam = window.Fam || {}));
