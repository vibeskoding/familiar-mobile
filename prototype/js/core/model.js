(function (Fam) {
  'use strict';
  // Ported from familiar-vscode src/core/model.js (STATES, stateOf, statusOf, locationOf, isForked). A status icon says two things (DEC-165,
  // docs/status-icons.md of familiar-vscode): its colour is the status, its shape is where the session's folder lies against the current
  // project of its computer (the phone's "open folders") and whether the conversation was forked. Pure: the caller passes folders and archive.
  const STATES = Object.freeze({
    panel: { label: 'In chat panel' },
    waiting: { label: 'Needs input' },
    working: { label: 'Working' },
    done: { label: 'Completed' },
    stopped: { label: 'Stopped or failed' },
    saved: { label: 'Saved conversation' },
    interrupted: { label: 'Interrupted by you' },
    rewound: { label: 'Rewound or forked' },
  });
  const STATUSES = Object.freeze({ idle: 'Idle', running: 'Working', input: 'Needs you', done: 'Done', killed: 'Stopped or failed', archived: 'Archived' });
  const PLACES = Object.freeze({ root: 'in the current project folder', inside: 'below the current project folder', outside: 'outside the current project folder' });
  const STATUS_OF_STATE = Object.freeze({ waiting: 'input', done: 'done', stopped: 'killed', rewound: 'archived' });
  const END_STATE = { done: 'done', failed: 'stopped', waiting: 'waiting', interrupted: 'interrupted' };
  const PR_STATUSES = Object.freeze({ open: 'open', draft: 'draft', review: 'review required', approved: 'approved', changes: 'changes requested', merged: 'merged', closed: 'closed' });

  function hasProcess(s) { return s.pid !== undefined && s.pid !== null ? Boolean(s.pid) : Boolean(s.hasProcess); }

  function stateOf(s) {
    if (!s) return 'saved';
    if (s.inPanel || s.inOtherWindow) return 'panel';
    if (s.kind !== 'background') {
      if (s.state && STATES[s.state] && s.state !== 'done' && s.state !== 'stopped') return s.state;
      return s.rewoundTo ? 'rewound' : END_STATE[s.endState] || 'saved';
    }
    if (s.status === 'waiting' || s.waitingFor || s.state === 'blocked' || s.state === 'waiting') return 'waiting';
    if (s.state === 'working' || s.status === 'busy') return 'working';
    if (s.state === 'failed' || s.state === 'stopped') return 'stopped';
    if (s.state === 'done') return 'done';
    return hasProcess(s) ? 'working' : 'stopped';
  }

  // What the icon's colour says. A chat panel is not a status: the row shows what its process does. A session that needs you stays
  // "needs you" when archived (US-094.1); otherwise an archived one reads archived.
  function statusOf(s, opts) {
    const state = stateOf(s && Object.assign({}, s, { inPanel: false, inOtherWindow: false }));
    const live = Boolean(s) && s.kind !== 'background' && hasProcess(s);
    if (state === 'waiting' || (live && (s.status === 'waiting' || Boolean(s.waitingFor)))) return 'input';
    if (opts && opts.archived) return 'archived';
    if (state === 'working' || (live && s.status === 'busy')) return 'running';
    // A live process whose last turn is not known to have ended is idle, not killed.
    if (live && state === 'stopped' && s.status !== 'idle') return 'idle';
    return STATUS_OF_STATE[state] || 'idle';
  }

  function isInside(p, folders) { return Fam.path.isInside(p, folders); }

  const sameFolder = (a, b) => String(a).replace(/\/+$/, '') === String(b).replace(/\/+$/, '');

  // root: the folder itself; inside: below it; outside: anywhere else, a parent of it and no folder at all included.
  function locationOf(s, folders) {
    if (!s || !s.cwd || !folders || !folders.length) return 'outside';
    if (folders.some((f) => sameFolder(s.cwd, f))) return 'root';
    return isInside(s.cwd, folders) ? 'inside' : 'outside';
  }

  function isForked(s) {
    return Boolean(s) && [].concat(s.forkedFrom || [], s.copiedFrom || []).some((id) => typeof id === 'string' && id !== '');
  }

  function relationOf(s, folders) {
    if (!s || !s.cwd || !folders || !folders.length || isInside(s.cwd, folders)) return 'inside';
    return folders.some((f) => isInside(f, [s.cwd])) ? 'overlap' : 'outside';
  }

  // opts.archived: the caller's knowledge (the archive is a store mark, not a field of the row).
  function iconOf(s, folders, opts) {
    const state = stateOf(s);
    const status = statusOf(s, opts);
    const location = locationOf(s, folders);
    const fork = isForked(s);
    const name = status === 'running' ? 'running' : location + (fork ? '-fork' : '') + '-' + status;
    return { state, relation: relationOf(s, folders), status, location, fork, name, label: STATES[state].label };
  }

  // The text the icon carries, so that neither colour nor shape is ever the only carrier. `word` is the list's own state word.
  function describeIcon(info, word) {
    const parts = [STATUSES[info.status]];
    if (word && word !== parts[0]) parts.push(word);
    parts.push(PLACES[info.location]);
    if (info.fork) parts.push('forked');
    return parts.join(', ');
  }

  // Folders that decide the shape and the relation words: the current project of the session's computer.
  function workspaceFolders(computerId) {
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === computerId);
    const project = computer && (Fam.store.get('projects') || []).find((p) => p.id === computer.currentProjectId);
    return project ? [project.path] : [];
  }

  // A pull request the header may show: a positive number and a known status, else none.
  function pullRequestOf(pr) {
    if (!pr || !Number.isInteger(pr.number) || pr.number < 1 || !Object.hasOwn(PR_STATUSES, pr.status)) return null;
    return { number: pr.number, status: pr.status, word: PR_STATUSES[pr.status] };
  }

  // The header line of a session (DEC-166): folder, linked worktree, branch and pull request. A session's own git facts win over its
  // project's; a folder that is not a repository has the folder only.
  function headerGitOf(s, project) {
    const git = Boolean(project && project.git);
    const folderPath = (s && s.cwd) || (project && project.path) || '';
    const branch = (git && (s.branch || project.branch)) || '';
    return {
      folderPath, folder: folderPath ? Fam.path.basename(folderPath) : '', branch,
      tree: (branch && s.worktreeName) || '', pr: branch ? pullRequestOf(s.pr || (s.branch ? null : project.pr)) : null,
    };
  }

  Fam.model = { STATES, STATUSES, PLACES, PR_STATUSES, stateOf, statusOf, locationOf, isForked, relationOf, iconOf, describeIcon, workspaceFolders, hasProcess, headerGitOf };
}(window.Fam = window.Fam || {}));
