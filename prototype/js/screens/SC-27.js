(function (Fam) {
  'use strict';
  // SC-27 Plan review. Inline: a summary card "Plan ready: n steps" + Review plan. Detail (support pane): the Markdown
  // plan with comments on selected text (or on the line in focus) and a general note. "Send feedback" denies with the message of system-12
  // (biometric, US-037.3); "Keep planning" with nothing written is a plain deny. Approve (manual edits) and the second choice, auto mode, need
  // the biometric. A comment is O(length of the plan) to place; nothing is quadratic.
  const h = Fam.h;
  const cards = Fam.lib.chat.cards;
  const review = () => Fam.lib.system.planReview;

  // The CLI dialog's two ways to approve: manual edits (the default) and auto mode (DEC-176).
  const ASK = Object.freeze({ id: 'default', label: 'Approve, ask before edits', modeLabel: 'Ask before edits' });
  const AUTO = Object.freeze({ id: 'auto', label: 'Approve, use auto mode', modeLabel: 'Auto mode' });
  const BLOCKS = 'h1,h2,h3,h4,h5,h6,p,li,pre,tr';
  const PICK_HINT = 'Select text in the plan, or move to a line with the arrow keys and press Enter.';
  const NUMBERED_STEP = /^\s*\d+[.)]\s/;
  const SECTION_HEADING = /^#{2,3}\s/;

  const markdownOf = (card) => {
    if (card.markdown || card.plan || card.text) return String(card.markdown || card.plan || card.text);
    return (card.steps || []).map((step, i) => (i + 1) + '. ' + step).join('\n');
  };

  // Steps = numbered list items; plans without a numbered list count their "##"/"###" sections. O(lines).
  function stepCount(card) {
    if (Array.isArray(card.steps)) return card.steps.length;
    const lines = markdownOf(card).split('\n');
    const numbered = lines.filter((l) => NUMBERED_STEP.test(l)).length;
    return numbered || lines.filter((l) => SECTION_HEADING.test(l)).length;
  }
  const headingOf = (card) => 'Plan ready: ' + Fam.format.count(stepCount(card), 'step');

  // What a comment would quote, by card: the last selection in the plan, else the line in focus. Not store state: it never redraws.
  const picked = new Map();

  /** `{start, quote}` of `range` inside the plan `root`, without outer blank space, or null. `start` counts characters of the drawn text. */
  function quoteOf(root, range) {
    const quote = range.toString().trim();
    if (!quote) return null;
    const before = document.createRange();
    before.selectNodeContents(root);
    before.setEnd(range.startContainer, range.startOffset);
    return { start: before.toString().length + range.toString().indexOf(quote), quote };
  }

  const blocksOf = (root) => Array.from(root.querySelectorAll(BLOCKS)).filter((el) => !el.querySelector(BLOCKS));

  function quoteOfBlock(root, block) {
    const range = document.createRange();
    range.selectNodeContents(block);
    return quoteOf(root, range);
  }

  function openComment(api, card, target, comment) {
    api.setInput({ comment: comment ? comment.text : '' });
    api.setView({ commenting: { start: target.start, quote: target.quote, id: comment ? comment.id : null }, note: null });
    api.focus('comment');
  }

  // One tab stop for the plan; the arrows move between its lines and Enter comments the line in focus.
  function bindBlocks(root, card, api) {
    const blocks = blocksOf(root);
    blocks.forEach((block, i) => {
      block.tabIndex = i === 0 ? 0 : -1;
      block.dataset.planLine = String(i);
      if (i === 0) block.dataset.cardFocus = '';
    });
    const moveTo = (i) => {
      const next = blocks[Math.max(0, Math.min(i, blocks.length - 1))];
      blocks.forEach((b) => { b.tabIndex = b === next ? 0 : -1; });
      next.focus();
    };
    root.addEventListener('focusin', (e) => {
      const block = blocks.find((b) => b === e.target);
      if (block) picked.set(card.id, quoteOfBlock(root, block));
    });
    root.addEventListener('keydown', (e) => {
      const at = blocks.indexOf(e.target);
      if (at < 0 || e.ctrlKey || e.metaKey || e.altKey) return;
      if (e.key === 'ArrowDown' || e.key === 'ArrowUp') { e.preventDefault(); moveTo(at + (e.key === 'ArrowDown' ? 1 : -1)); }
      else if (e.key === 'Enter') { e.preventDefault(); const target = quoteOfBlock(root, e.target); if (target) openComment(api, card, target); }
    });
  }

  // The last selection made in the plan of the card on screen. Registered once per screen, so redraws add no listener.
  function trackSelection(ctx, cardId) {
    ctx.listen(document, 'selectionchange', () => {
      const selection = document.getSelection();
      const root = ctx.body.querySelector('.fam-card__plan');
      if (!root || !selection.rangeCount || selection.isCollapsed) return;
      const range = selection.getRangeAt(0);
      if (!root.contains(range.commonAncestorContainer)) return;
      const target = quoteOf(root, range);
      if (target) picked.set(cardId, target);
    });
  }

  function planNode(card, api) {
    const markdown = markdownOf(card);
    const render = Fam.lib.chat.renderMarkdown;
    // What is approved shows every hidden character, joiners too: the plan is escaped before it is read as Markdown.
    const content = render ? render(Fam.text.safe(markdown), null, card.sessionId) : h('pre', { class: 'fam-card__code' }, cards.visible(markdown));
    const root = h('div', { class: 'fam-card__plan', role: 'group', 'aria-label': 'Plan' }, content);
    if (cards.statusOf(card) === cards.STATUS.PENDING) bindBlocks(root, card, api);
    return root;
  }

  function commentList(card, api) {
    const comments = review().read(card.id).comments.slice().sort((a, b) => a.start - b.start);
    if (!comments.length) return null;
    const open = cards.statusOf(card) === cards.STATUS.PENDING;
    const item = (c, i) => h('li', { class: 'fam-card__comment' },
      h('blockquote', { class: 'fam-card__excerpt' }, cards.visible(c.quote)),
      h('p', { class: 'fam-card__text' }, cards.visible(c.text)),
      open ? h('div', { class: 'fam-card__buttons' },
        cards.keyed(Fam.ui.iconButton({ icon: 'edit', label: 'Edit comment ' + (i + 1), onClick: () => openComment(api, card, c, c) }), 'edit-' + i),
        cards.keyed(Fam.ui.iconButton({ icon: 'trash', label: 'Remove comment ' + (i + 1), onClick: () => { review().remove(card.id, c.id); api.setView({ changed: Fam.id('r') }); } }), 'remove-' + i)) : null);
    return h('section', { class: 'fam-card__comments', 'aria-label': 'Comments' },
      h('h3', { class: 'fam-card__label' }, 'Comments: ' + comments.length), h('ol', { class: 'fam-card__commentlist' }, comments.map(item)));
  }

  const PEEK_LINES = 3;
  const peekOf = (card) => markdownOf(card).split('\n').filter((l) => l.trim() && !/^#\s/.test(l)).slice(0, PEEK_LINES).join('\n');

  function reviewButton(card) {
    const button = cards.keyed(Fam.ui.button({ label: 'Open plan', variant: 'text', onClick: (e) => { e.stopPropagation(); cards.openDetail(card); } }), 'review');
    button.setAttribute('aria-label', 'Review plan');
    return button;
  }

  function body(card, api) {
    if (api.variant === cards.VARIANT.INLINE) {
      return h('div', { class: 'fam-card__peekbox', on: { click: () => cards.openDetail(card) } },
        h('p', { class: 'fam-card__peek' }, cards.visible(peekOf(card))), reviewButton(card));
    }
    const titled = card.title && !/^#\s/.test(markdownOf(card).trimStart());
    return h('div', { class: 'fam-card__stack' }, titled ? h('p', { class: 'fam-card__lead' }, cards.visible(card.title)) : null, planNode(card, api), commentList(card, api));
  }

  const approve = (card, api, mode) => cards.gated(api, card.id, () => cards.approvePlan(card.id, { id: mode.id, label: mode.modeLabel }));
  const offersAuto = (card) => {
    const session = (Fam.store.get('sessions') || []).find((s) => s.id === card.sessionId);
    return Boolean(session && (session.permissionModes || []).includes(AUTO.id));
  };

  // Feedback with words needs the biometric (US-037.3); nothing written is a plain deny.
  function sendFeedback(card, api, text) {
    if (!text) return cards.keepPlanning(card.id, '');
    return cards.gated(api, card.id, () => cards.signedSend(card.id, 'Send feedback on the plan on ' + cards.computerName(card),
      { decision: cards.DECISION.KEEP_PLANNING, reason: text }));
  }

  function feedbackForm(card, api) {
    const send = () => { sendFeedback(card, api, review().cleanText(field.value())); api.setInput({ feedback: '' }); api.setView({ feedbackOpen: false }); };
    const field = cards.lineField({
      label: 'What should change? (optional)', ariaLabel: 'Feedback: what should change? (optional)', value: api.input().feedback || '',
      onInput: (value) => api.setInput({ feedback: value }), onSubmit: send,
    });
    cards.keyed(field.input, 'feedback');
    return [
      field.el,
      cards.decisionPair({ label: 'Cancel', key: 'cancel', onClick: () => { api.setView({ feedbackOpen: false }); api.focus('keep'); } },
        { label: 'Send', key: 'send-feedback', onClick: send }),
    ];
  }

  function commentForm(card, api, target) {
    const close = () => { api.setView({ commenting: null }); api.focus('comment-open'); };
    const save = () => {
      if (!review().cleanText(field.value())) return;
      if (target.id) review().edit(card.id, target.id, field.value());
      else review().add(card.id, { start: target.start, quote: target.quote, text: field.value() });
      close();
    };
    const field = cards.lineField({ label: 'Your comment', value: api.input().comment || '', onInput: (value) => api.setInput({ comment: value }), onSubmit: save });
    cards.keyed(field.input, 'comment');
    field.input.addEventListener('keydown', (e) => { if (e.key === 'Escape') { e.preventDefault(); e.stopPropagation(); close(); } });
    return [
      h('blockquote', { class: 'fam-card__excerpt' }, cards.visible(target.quote)),
      field.el,
      cards.decisionPair({ label: 'Cancel', key: 'comment-cancel', onClick: close }, { label: target.id ? 'Save comment' : 'Add comment', key: 'comment-save', onClick: save }),
    ];
  }

  function commentButton(card, api) {
    const button = Fam.ui.button({
      label: 'Comment', variant: 'text', icon: 'comment',
      onClick: () => {
        const target = picked.get(card.id);
        if (target) openComment(api, card, target);
        else api.setView({ note: PICK_HINT });
      },
    });
    // Pressing the button must not drop the selection it comments on.
    button.addEventListener('pointerdown', (e) => e.preventDefault());
    return cards.keyed(button, 'comment-open');
  }

  function detailActions(card, api) {
    const { note } = review().read(card.id);
    const feedback = () => { const now = review().read(card.id); return review().message(now.comments, now.note); };
    const hasFeedback = () => feedback() !== '';
    const preview = h('pre', { class: 'fam-card__code', tabindex: 0, role: 'region', 'aria-label': 'Message to send' });
    const details = h('details', { class: 'fam-card__preview' }, h('summary', null, 'Message to send'), preview);
    const pair = cards.decisionPair(
      { label: 'Keep planning', key: 'keep', onClick: () => sendFeedback(card, api, feedback()) },
      { label: ASK.label, key: 'approve', onClick: () => approve(card, api, ASK) });
    const secondary = pair.querySelector('button');
    // The note is typed without a redraw: the preview and the deny button follow it in place.
    function follow() {
      preview.replaceChildren(...[].concat(cards.visible(feedback())));
      details.hidden = !hasFeedback();
      secondary.textContent = hasFeedback() ? 'Send feedback' : 'Keep planning';
    }
    const field = cards.lineField({ label: 'General note (optional)', value: note, onInput: (value) => { review().setNote(card.id, value); follow(); }, onSubmit: () => {} });
    cards.keyed(field.input, 'general-note');
    follow();
    const auto = offersAuto(card) ? Fam.ui.button({ label: AUTO.label, variant: 'outline', onClick: () => approve(card, api, AUTO) }) : null;
    if (auto) auto.dataset.noAutoIcon = '';
    return [
      cards.buttonRow(commentButton(card, api)), field.el, details, pair,
      auto ? cards.buttonRow(cards.keyed(auto, 'approve-auto')) : null,
    ].filter(Boolean);
  }

  function actions(card, api) {
    if (api.view().feedbackOpen) return feedbackForm(card, api);
    if (api.variant === cards.VARIANT.DETAIL) {
      const target = api.view().commenting;
      return target ? commentForm(card, api, target) : cards.withNote(api, detailActions(card, api));
    }
    const row = cards.decisionPair(
      { label: 'Keep planning', key: 'keep', onClick: () => { api.setView({ feedbackOpen: true, note: null }); api.focus('feedback'); } },
      { label: 'Approve', key: 'approve', onClick: () => approve(card, api, ASK) });
    return cards.withNote(api, [row]);
  }

  // Inline cards approve with manual edits; auto mode is one tap away in the header menu.
  const menuItems = (card, api) => (api.variant === cards.VARIANT.INLINE && offersAuto(card)
    ? [{ label: AUTO.label, icon: 'check', onClick: () => approve(card, api, AUTO) }] : []);

  cards.registerKind('plan', { icon: 'checklist', title: headingOf, body, actions, menu: menuItems });

  // Every approval leaves the session in the mode it names, as the CLI dialog does: a session that was in auto or accept-edits mode asks again
  // after "ask before edits".
  Fam.bus.on('chat:card:answered', (payload) => {
    const card = payload.decision === 'approve' ? cards.find(payload.cardId) : null;
    if (card) Fam.lib.chat.composer.modes.apply(card.sessionId, card.answer.mode);
  });

  Fam.registerScreen('SC-27', {
    title: 'Plan review', module: 'chat', kind: 'pane', slot: 'support', parent: 'SC-15',
    render(ctx) {
      const card = cards.find(ctx.params.cardId);
      if (!card) {
        ctx.body.append(Fam.ui.emptyState({ icon: 'info', title: 'This plan no longer exists', text: 'It may have been answered on your computer.' }));
        return;
      }
      ctx.setTitle(cards.sessionTitle(card));
      trackSelection(ctx, card.id);
      ctx.body.append(cards.render(card, ctx, { variant: cards.VARIANT.DETAIL, dock: ctx.dock, place: true }));
    },
  });
}(window.Fam = window.Fam || {}));
