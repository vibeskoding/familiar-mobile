(function (Fam) {
  'use strict';
  // SC-104 Chat history (familiar-vscode F-087) and, with `recall`, Previous prompts (F-089). Params: sessionId, recall.
  // History: "Search this chat"; with an empty box your messages newest first, else the hits of both sides with "You" or "AI" and
  // the words marked; a tap closes the sheet, scrolls the chat to the message and highlights it. Recall: your messages only; a tap
  // closes with {text} for the box and nothing is sent. Pages of PAGE_ROWS with "Show more", no cap. Data: files-20.
  const h = Fam.h;
  const PAGE_ROWS = 50;
  const JUMP_FLAG = 'ui.chatJump';
  const SEARCH_LABEL = 'Search this chat';
  const ROLE_WORDS = Object.freeze({ you: 'You', ai: 'AI' });

  const sessionOf = (id) => (Fam.store.get('sessions') || []).find((s) => s.id === id);

  const whenOf = (ts) => {
    if (!ts) return null;
    const today = Fam.format.date(ts) === Fam.format.date(Fam.clock.now());
    return h('time', { class: 'sc104-row__time', title: Fam.format.dateTime(ts) }, today ? Fam.format.time(ts) : Fam.format.age(ts));
  };

  const partNode = (part) => (part.hit ? h('mark', { class: 'sc104-hit' }, Fam.text.safe(part.text)) : Fam.text.safe(part.text));

  function rowNode(row, searching, onPick) {
    const { message } = row;
    const role = searching ? h('span', { class: 'sc104-row__role' }, ROLE_WORDS[message.role]) : null;
    const pictures = message.pics ? h('span', { class: 'sc104-row__pics' }, Fam.icon('file-media', { size: 14 }), h('span', { class: 'fam-sr-only' }, 'Has pictures')) : null;
    const button = h('button', { type: 'button', class: 'sc104-row', dataset: { id: message.id }, on: { click: () => onPick(message) } },
      role, h('span', { class: 'sc104-row__text' }, row.cut ? '…' : null, row.parts.map(partNode)), pictures, whenOf(message.ts));
    return h('li', null, button);
  }

  /** What stops the list from being shown: {kind, text} or null. Recall reads the phone's own copy, so it needs no computer. */
  function blockOf(session, recall) {
    const forced = Fam.store.get('ui.forceState');
    if (forced === 'loading') return { kind: 'loading', text: 'Loading...' };
    if (forced === 'error') return { kind: 'error', text: 'The chat could not be read.' };
    if (recall) return null;
    const info = Fam.lib.system.connectionInfo(session.computerId);
    return info.writable ? null : { kind: 'offline', text: 'Needs a connection to ' + Fam.text.safe(info.name) + '.' };
  }

  const countText = (total) => total + (total === 1 ? ' message' : ' messages');

  function render(ctx) {
    const { sessionId, recall } = ctx.params;
    if (!sessionOf(sessionId)) { ctx.close(); return; }
    ctx.setTitle(recall ? 'Previous prompts' : 'Chat history');
    let limit = PAGE_ROWS;

    const search = Fam.ui.textField({ label: SEARCH_LABEL, type: 'search', value: '', onInput: () => { limit = PAGE_ROWS; draw(); } });
    search.input.autocomplete = 'off';
    // On a touch phone the keyboard would cover the list; it opens when the box is tapped.
    if (!Fam.shell.keyboardActive() && !Fam.device.pointerFine()) search.input.dataset.noAutofocus = '';
    const status = h('p', { class: 'sc104-status', role: 'status' });
    const list = h('ul', { class: 'sc104-list', aria: { label: recall ? 'Your messages' : 'Messages' } });
    const more = Fam.ui.button({ label: 'Show more', variant: 'text', onClick: () => { limit += PAGE_ROWS; const last = list.children.length; draw(); list.children[last].querySelector('button').focus(); } });
    more.classList.add('sc104-more');
    ctx.body.append(h('div', { class: 'sc104' }, search.el, status, list, more));

    function pick(message) {
      if (recall) { ctx.close({ text: message.text }); return; }
      ctx.close();
      Fam.lib.chat.openTab(sessionId, 'chat');
      Fam.store.set(JUMP_FLAG, { sessionId, entryId: message.id });
    }

    function result(query) {
      const history = Fam.lib.chat.messageHistory;
      if (!recall) return history.search(sessionId, query, limit);
      const words = history.fold(query).split(/\s+/).filter(Boolean);
      const matches = history.prompts(sessionId).filter((m) => words.every((word) => m.folded.includes(word)));
      return { total: matches.length, rows: matches.slice(0, limit).map((message) => ({ message, cut: false, parts: [{ text: message.text.slice(0, 200).split('\n', 1)[0], hit: false }] })) };
    }

    function statusText(found, query) {
      if (found.total) return countText(found.total);
      return query ? 'No matches.' : 'No messages yet.';
    }

    function draw() {
      const session = sessionOf(sessionId);
      if (!session) { ctx.close(); return; }
      const focused = list.contains(document.activeElement) ? document.activeElement.dataset.id : null;
      const blocked = blockOf(session, recall);
      const query = search.value().trim();
      const found = blocked ? { total: 0, rows: [] } : result(query);
      status.dataset.state = blocked ? blocked.kind : '';
      status.textContent = blocked ? blocked.text : statusText(found, query);
      Fam.clear(list);
      list.append(...found.rows.map((row) => rowNode(row, !recall && Boolean(query), pick)));
      more.hidden = found.total <= found.rows.length;
      if (focused) { const again = list.querySelector('[data-id="' + CSS.escape(focused) + '"]'); if (again) again.focus(); }
    }

    // Up and Down walk the rows from the search box; Enter there takes the first one.
    ctx.listen(ctx.body, 'keydown', (event) => {
      const rows = Array.from(list.querySelectorAll('button'));
      if (event.key === 'Enter' && event.target === search.input && rows.length) { event.preventDefault(); rows[0].click(); return; }
      const step = { ArrowDown: 1, ArrowUp: -1 }[event.key];
      if (!step || !rows.length) return;
      event.preventDefault();
      const next = rows.indexOf(document.activeElement) + step;
      if (next < 0) search.input.focus();
      else rows[Math.min(next, rows.length - 1)].focus();
    });
    ['sessions', 'computers', 'transcripts.' + sessionId, 'ui.forceState'].forEach((path) => ctx.subscribe(path, draw));
    draw();
    // On touch the sheet takes the focus: a focused first row would read as a chosen message.
    Fam.lib.chat.agentConfig.skipInitialFocusOnTouch(list);
  }

  Fam.registerScreen('SC-104', {
    title: 'Chat history',
    module: 'chat',
    kind: 'sheet',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'side-sheet', large: 'side-sheet' },
    size: 'md',
    render,
  });
}(window.Fam = window.Fam || {}));
