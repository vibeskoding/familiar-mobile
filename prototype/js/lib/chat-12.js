/*
 * chat-12: rewind and fork of a conversation (owner b09-chat-screen). Exposes Fam.lib.chat.history; store-only, no UI.
 *
 *   history.rewind(sessionId, entryId) -> {ok, text}   The user message and every later entry get `rewound: true` (they stay
 *                                                      in the history, grey); a running turn is stopped first; pending
 *                                                      cards of rewound entries become 'superseded'; a system row says
 *                                                      where it went back to. `text` is the message to put in the composer.
 *   history.fork(sessionId, entryId) -> {ok, id, text} A new saved session "Fork of <title>" holding the transcript before
 *                                                      the message (rewound flags dropped, running tools closed, card rows
 *                                                      left out). The original is untouched. Added to store 'sessions'.
 * Complexity: O(transcript) per call.
 */
(function (Fam) {
  'use strict';
  Fam.lib = Fam.lib || {};
  Fam.lib.chat = Fam.lib.chat || {};

  const REWOUND_TEXT = 'Rewound to here. Later messages stay in the history as rewound.';
  const SHORT_ID = /^s(\d+)$/;
  const UUID_PREFIX = '0b1e5a7c-0000-4000-8000-';
  const UUID_DIGITS = 12;
  const SHORT_DIGITS = 2;

  const pathOf = (id) => 'transcripts.' + id;
  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);

  function locate(sessionId, entryId) {
    const list = Fam.store.get(pathOf(sessionId)) || [];
    const index = list.findIndex((e) => e.id === entryId);
    return index >= 0 && list[index].type === 'user' ? { list, index } : null;
  }

  function rewind(sessionId, entryId) {
    if (!locate(sessionId, entryId)) return { ok: false };
    Fam.lib.chat.turns.interrupt(sessionId);
    const { list, index } = locate(sessionId, entryId);
    const text = list[index].text || '';
    Fam.store.batch(() => {
      Fam.store.set(pathOf(sessionId), list.map((e, i) => (i >= index && !e.rewound ? Object.assign({}, e, { rewound: true }) : e)));
      list.slice(index).filter((e) => e.type === 'card').forEach((e) => {
        const card = (Fam.store.get('cards') || []).find((c) => c.id === e.cardId);
        if (card && card.status === 'pending') Fam.store.patchById('cards', card.id, { status: 'superseded' });
      });
      Fam.lib.chat.turns.append(sessionId, { type: 'system', kind: 'rewound', text: REWOUND_TEXT });
    });
    return { ok: true, text };
  }

  function nextNumber() {
    return (Fam.store.get('sessions') || []).reduce((max, s) => {
      const m = SHORT_ID.exec(s.id);
      return m ? Math.max(max, Number(m[1])) : max;
    }, 0) + 1;
  }

  const closed = (e) => {
    const copy = Object.assign({}, e);
    delete copy.rewound;
    if (copy.status === 'running') copy.status = 'ok';
    return copy;
  };

  function fork(sessionId, entryId) {
    const found = locate(sessionId, entryId);
    const source = sessionOf(sessionId);
    if (!found || !source) return { ok: false };
    const n = nextNumber();
    const id = 's' + String(n).padStart(SHORT_DIGITS, '0');
    const now = Fam.clock.now();
    const entries = found.list.slice(0, found.index).filter((e) => e.type !== 'card').map(closed);
    const session = Object.assign({}, source, {
      id, sessionId: UUID_PREFIX + String(n).padStart(UUID_DIGITS, '0'), title: 'Fork of ' + (source.name || source.title), name: null,
      kind: 'saved', state: 'saved', hasProcess: false, pid: null, endState: null, forkedFrom: sessionId, startedAt: now, lastActivity: now,
      groupId: null, archivedAt: null, removePendingUntil: null, attachedElsewhere: false, inPanel: false, inOtherWindow: false, worktree: false,
      waitingFor: null, rewoundTo: null, unread: false, activity: null, workingSince: null, currentTool: null, agentsRunning: 0, resumedOnComputer: false,
    });
    Fam.store.batch(() => {
      Fam.store.append('sessions', session);
      Fam.store.set(pathOf(id), entries);
    });
    return { ok: true, id, text: found.list[found.index].text || '' };
  }

  Fam.lib.chat.history = { rewind, fork };
}(window.Fam = window.Fam || {}));
