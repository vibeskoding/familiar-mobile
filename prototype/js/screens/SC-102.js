(function (Fam) {
  'use strict';
  // SC-102 Decisions (owner request 2026-12-22, via familiar-vscode; DEC-153; libs system-17 and system-18): everything the agent asked or decided in this session,
  // in three sections (Waiting for you, Decided for you, Earlier), newest first. A bottom sheet on compact and medium windows, a centred modal from 840 dp; in book
  // posture it lives in the right half, in tabletop in the lower half (never across a hinge). Opened from the composer chip, a card's "Open all" and the Command
  // menu row "Decisions"; never opens by itself. Params: sessionId, anchor?, from? ('SC-22').
  // The list is stable while open: rows that arrive are counted in an "N new. Show" bar, state changes happen in place. A tap on an option sends exactly
  // "{id}: {label}" (see system-17). Complexity: a redraw is O(rows shown), at most 50 per section.
  Fam.registerScreen('SC-102', {
    title: 'Decisions',
    module: 'chat',
    kind: 'sheet',
    size: 'pmd',
    presentation: { compact: 'bottom-sheet', medium: 'bottom-sheet', expanded: 'dialog', large: 'dialog' },
    render(ctx) {
      Fam.lib.system.digestUi.sheet(ctx, ctx.params.sessionId);
    },
  });
}(window.Fam = window.Fam || {}));
