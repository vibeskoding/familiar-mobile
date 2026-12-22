(function (Fam) {
  'use strict';
  // Ported from familiar-vscode src/core/model.js (STATES, stateOf, relationOf, iconOf). Bullets: colour = state,
  // shape = process (full dot while it runs, ring once it stopped), purple = parent folder of the current project,
  // orange = unrelated folder.
  const STATES = Object.freeze({
    panel: { label: 'In chat panel', icon: 'circle-filled', token: 'panel' },
    waiting: { label: 'Needs input', icon: 'circle-filled', token: 'waiting' },
    working: { label: 'Working', icon: 'loading~spin', token: 'working' },
    done: { label: 'Completed', icon: 'circle-filled', token: 'done' },
    stopped: { label: 'Stopped or failed', icon: 'circle-filled', token: 'stopped' },
    saved: { label: 'Saved conversation', icon: 'circle-filled', token: 'saved' },
    interrupted: { label: 'Interrupted by you', icon: 'circle-filled', token: 'interrupted' },
    rewound: { label: 'Rewound or forked', icon: 'circle-filled', token: 'rewound' },
  });
  const OUTSIDE = { label: 'Folder outside the current project', icon: 'circle-filled', token: 'relation-outside', state: 'outside' };
  const OVERLAP = { label: 'Parent folder of the current project', icon: 'circle-filled', token: 'relation-overlap', state: 'overlap' };
  const RING = 'circle-outline';
  const END_STATE = { done: 'done', failed: 'stopped', waiting: 'waiting', interrupted: 'interrupted' };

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

  function isInside(p, folders) { return Fam.path.isInside(p, folders); }

  function relationOf(s, folders) {
    if (!s || !s.cwd || !folders || !folders.length || isInside(s.cwd, folders)) return 'inside';
    return folders.some((f) => isInside(f, [s.cwd])) ? 'overlap' : 'outside';
  }

  function iconOf(s, folders) {
    const relation = relationOf(s, folders);
    const state = stateOf(s);
    // Relation colours (purple, orange) are not drawn on mobile (redesign R1, 2026-12-21): state colour only.
    const base = STATES[state];
    const noProcess = Boolean(s) && !hasProcess(s) && (s.kind === 'background' || Boolean(s.endState));
    const ring = noProcess && base.icon === 'circle-filled';
    return { state, relation, icon: ring ? RING : base.icon, label: base.label, token: base.token, ring, className: 'fam-bullet--' + base.token };
  }

  // Folders that decide overlap and outside colours: the current project of the session's computer.
  function workspaceFolders(computerId) {
    const computer = (Fam.store.get('computers') || []).find((c) => c.id === computerId);
    const project = computer && (Fam.store.get('projects') || []).find((p) => p.id === computer.currentProjectId);
    return project ? [project.path] : [];
  }

  Fam.model = { STATES, stateOf, relationOf, iconOf, workspaceFolders, hasProcess };
}(window.Fam = window.Fam || {}));
