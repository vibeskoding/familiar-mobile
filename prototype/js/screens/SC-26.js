(function (Fam) {
  'use strict';
  // SC-26 Question card. Single choice (radio) or multi (checkbox), plus "Other" with a text field.
  // Arrows choose, Space toggles, Enter submits. Submit needs the biometric (signed answer).
  const h = Fam.h;
  const cards = Fam.lib.chat.cards;

  const OTHER = -1;

  const optionsOf = (card) => (card.options || []).map((o) => (typeof o === 'string' ? { label: o } : o));
  const allowsOther = (card) => card.allowOther !== false;

  // Turns the draft into the answer to send, or null while nothing valid is chosen. O(options).
  function resolveAnswer(card, input) {
    const options = optionsOf(card);
    const selected = input.selected || [];
    const other = (input.other || '').trim();
    const wantsOther = selected.includes(OTHER);
    if (wantsOther && !other) return null;
    const choices = selected.filter((i) => i !== OTHER && options[i]).map((i) => options[i].label);
    if (wantsOther) choices.push(other);
    if (!choices.length) return null;
    return { label: choices.join(', '), choices, other: wantsOther ? other : null };
  }

  const isReady = (card, api) => resolveAnswer(card, api.input()) !== null;

  function submit(card, api) {
    const answer = resolveAnswer(card, api.input());
    if (answer) cards.gated(api, card.id, () => cards.submitAnswer(card.id, answer));
  }

  // The question is the card's title; this is only the options. Single choice selects on tap; "Other…" turns into an
  // inline 36 dp field in place. Submit is enabled (view.ready) only once a valid choice exists.
  function body(card, api) {
    const input = api.input();
    const multi = Boolean(card.multi || card.multiple);
    const open = cards.statusOf(card) === cards.STATUS.PENDING;
    const name = Fam.id('q');
    const selected = new Set(input.selected || []);
    const syncReady = () => { const ready = isReady(card, api); if (api.view().ready !== ready) api.setView({ ready }); };

    function choose(index, on, otherField) {
      const current = new Set(api.input().selected || []);
      if (!multi) current.clear();
      if (on) current.add(index); else current.delete(index);
      api.setInput({ selected: Array.from(current) });
      if (on && index === OTHER) otherField.input.focus();
      syncReady();
    }

    function optionRow(index, label, hint, extra, otherField) {
      const control = h('input', {
        type: multi ? 'checkbox' : 'radio', name, checked: selected.has(index), disabled: !open,
        dataset: { cardKey: extra || 'option-' + index, cardFocus: index === 0 ? '' : null },
        on: { change: (e) => choose(index, e.target.checked, otherField) },
      });
      const text = h('span', { class: ['fam-card__option-text', otherField ? 'fam-card__other-text' : ''] }, h('span', cards.visible(label)),
        hint ? h('span', { class: 'fam-card__option-hint' }, cards.visible(hint)) : null);
      return h('label', { class: 'fam-card__option' }, control, text, otherField ? h('span', { class: 'fam-card__other-field' }, otherField.el) : null);
    }

    const rows = optionsOf(card).map((o, i) => optionRow(i, o.label, o.description));
    if (allowsOther(card)) {
      const otherField = cards.lineField({
        label: 'Your own answer', value: input.other || '', onInput: (value) => { api.setInput({ other: value }); syncReady(); }, onSubmit: () => submit(card, api),
      });
      cards.keyed(otherField.input, 'other');
      otherField.input.disabled = !open;
      rows.push(optionRow(OTHER, 'Other…', null, 'option-other', otherField));
    }
    const group = h('fieldset', {
      class: 'fam-card__choices', role: multi ? 'group' : 'radiogroup', 'aria-labelledby': api.titleId,
      on: { keydown: (e) => { if (e.key === 'Enter' && e.target.tagName === 'INPUT' && e.target.type !== 'text') { e.preventDefault(); submit(card, api); } } },
    }, rows);
    return group;
  }

  function actions(card, api) {
    const skip = cards.keyed(Fam.ui.button({ label: 'Skip', variant: 'text', onClick: () => cards.skip(card.id) }), 'skip');
    const submitBtn = cards.keyed(Fam.ui.button({ label: 'Submit', variant: 'filled', disabled: !isReady(card, api), onClick: () => submit(card, api) }), 'submit');
    return cards.withNote(api, [cards.buttonRow(skip, submitBtn)]);
  }

  cards.registerKind('question', { icon: 'question', title: (card) => cards.escapeText(card.question || 'Question'), body, actions });

  Fam.registerScreen('SC-26', {
    title: 'Question', module: 'chat', kind: 'component',
    render(ctx) {
      const card = cards.find(ctx.params.cardId);
      if (card) ctx.body.append(cards.render(card, ctx, { variant: cards.VARIANT.INLINE }));
    },
  });

  // ---- Interaction script IS-03: AskUserQuestion, then plan review (SC-26, SC-27, SC-73) -----------------------------
  // IS-03 opens s03 with the question; "IS-3-next" is the panel's "Next": it opens s04 with the plan. The follow-ups
  // (assistant text, done, revised plan) are driven by the answers the owner gives, not by a fixed timeline.
  const IS03 = Object.freeze({
    TAG: 'IS-03', QUESTION_CARD: 'k-q-1', QUESTION_SESSION: 's03', PLAN_CARD: 'k-plan-1', REVISED_CARD: 'k-plan-1b', PLAN_SESSION: 's04',
    CREATING_MS: 2000, DONE_MS: 6000, REVISE_MS: 3000, // counted from the tap on Send, so the answer's own sending time is subtracted
    CREATING_TEXT: 'Creating invoices_v2…', CREATING_ACTIVITY: 'Creating invoices_v2', REVISING_ACTIVITY: 'Revising the plan', APPLYING_ACTIVITY: 'Applying the plan',
    REVISED_TITLE: 'Dark mode for the settings page (revised)',
    REVISED_STEPS: Object.freeze([
      'Add colour tokens for the dark palette.', 'Add a theme toggle to the settings page.', 'Persist the choice on the device.',
      'Cover the toggle with tests.', 'Roll out behind a flag, then remove the flag.',
    ]),
  });
  const revisedMarkdown = () => ['# ' + IS03.REVISED_TITLE, ''].concat(IS03.REVISED_STEPS.map((step, i) => (i + 1) + '. ' + step)).join('\n');

  let followUps = [];
  let stopListening = null;

  function clearFollowUps() {
    followUps.forEach((handle) => handle.cancel());
    followUps = [];
    if (stopListening) { stopListening(); stopListening = null; }
  }
  const later = (ms, fn) => { followUps.push(Fam.clock.after(ms, fn)); };
  const patchSession = (id, partial) => Fam.store.patchById('sessions', id, partial);

  // Back to the seeded state: drop what an earlier run appended, re-deliver the seeded card as pending.
  function resetScenario(sessionId, cardId, extraCardIds) {
    Fam.store.update('transcripts.' + sessionId, (list) => (list || []).filter((e) => e.script !== IS03.TAG && !extraCardIds.includes(e.cardId)));
    extraCardIds.forEach((id) => Fam.store.removeById('cards', id));
    const seeded = cards.find(cardId);
    if (!seeded) return false;
    patchSession(sessionId, { activity: null });
    cards.arrive(seeded);
    return true;
  }

  // Calls fn(payload) once for the next answer to cardId.
  function onAnswered(cardId, fn) {
    const off = Fam.bus.on('chat:card:answered', (payload) => { if (payload.cardId === cardId) { off(); fn(payload); } });
    const previous = stopListening;
    stopListening = () => { off(); if (previous) previous(); };
  }

  function runQuestion(api) {
    clearFollowUps();
    if (!resetScenario(IS03.QUESTION_SESSION, IS03.QUESTION_CARD, [])) { api.say('Card ' + IS03.QUESTION_CARD + ' is missing.'); return; }
    api.router.go('#/session/' + IS03.QUESTION_SESSION + '/chat');
    api.say('Question on s03: pick "Create a new table and backfill" and Submit.');
    onAnswered(IS03.QUESTION_CARD, () => {
      patchSession(IS03.QUESTION_SESSION, { activity: IS03.CREATING_ACTIVITY });
      later(IS03.CREATING_MS, () => Fam.lib.chat.turns.append(IS03.QUESTION_SESSION, { type: 'assistant', text: IS03.CREATING_TEXT, script: IS03.TAG }));
      later(IS03.DONE_MS, () => patchSession(IS03.QUESTION_SESSION, { state: 'done', activity: null, hasProcess: true }));
    });
  }

  // When the old plan is open in the supporting pane, the revised plan takes its place.
  function showRevisedPlan() {
    const top = Fam.router.current().top;
    if (top && top.screen === 'SC-27' && top.params.cardId === IS03.PLAN_CARD) {
      Fam.router.replace('SC-27', { sessionId: IS03.PLAN_SESSION, cardId: IS03.REVISED_CARD });
    }
  }

  function onPlanAnswered(payload) {
    if (payload.decision === 'keepPlanning') {
      patchSession(IS03.PLAN_SESSION, { activity: IS03.REVISING_ACTIVITY });
      later(IS03.REVISE_MS - cards.SENDING_MS, () => {
        cards.arrive({ id: IS03.REVISED_CARD, sessionId: IS03.PLAN_SESSION, kind: 'plan', title: IS03.REVISED_TITLE, plan: revisedMarkdown() });
        showRevisedPlan();
        onAnswered(IS03.REVISED_CARD, onPlanAnswered);
      });
    } else if (payload.decision === 'approve') {
      patchSession(IS03.PLAN_SESSION, { activity: IS03.APPLYING_ACTIVITY });
    }
  }

  function runPlan(api) {
    clearFollowUps();
    if (!resetScenario(IS03.PLAN_SESSION, IS03.PLAN_CARD, [IS03.REVISED_CARD])) { api.say('Card ' + IS03.PLAN_CARD + ' is missing.'); return; }
    api.router.go('#/session/' + IS03.PLAN_SESSION + '/chat');
    api.say('Plan on s04: Review plan, then Keep planning with feedback or Approve.');
    onAnswered(IS03.PLAN_CARD, onPlanAnswered);
  }

  Fam.scripts.register('IS-03', {
    title: 'Question card (then plan review)',
    description: 'Opens s03 with a question. Choose an option and Submit; the biometric confirms. Then run "Next".',
    run: runQuestion,
  });
  Fam.scripts.register('IS-3-next', {
    title: 'Next: plan review',
    description: 'Next: opens s04 with a plan. Keep planning with feedback (a revised plan arrives after 3 s) or Approve.',
    run: runPlan,
  });
}(window.Fam = window.Fam || {}));
