(function (Fam) {
  'use strict';
  /*
   * Fam.lib.sessions, part 1 of 2: the session row and its DOM helpers. Owner b01-sess-lib. Pure logic is in sessions-02.js.
   * Styles: css/lib/sessions-01.css (prefix .fam-srow, .fam-frow). Call at render time, never at load time.
   *
   *   row(session, opts) -> <li class="fam-row fam-srow" data-session-id>
   *       opts.variant         'relation' (default: bullet = Fam.model.iconOf, purple / orange for other folders)
   *                            | 'inbox' (bullet is always the state colour)
   *       opts.folders         [path] of the current project (variant 'relation'); default Fam.model.workspaceFolders(computerId)
   *       opts.subpath         folder below the group root; leads the title ("src/api · Fix...")
   *       opts.titleNode       Node that replaces the title text (e.g. a search highlight)
   *       opts.subline         extra muted line below the state line (e.g. "Archived by you")
   *       opts.detail          overrides the third line (default: session.activity)
   *       opts.ask             the pending ask shown in full on a waiting row (default: from the pending card, see askOf)
   *       opts.onReview(s)     adds a Review button to waiting rows (the sidebar does not: its rows open the card on tap)
   *       opts.trailing        Node after the text; the age stays on the title line
   *       opts.actions         [{icon, label, danger?, onClick(session)}] icon-only row actions (P-129): revealed by a swipe left on
   *                            touch (reveal only, nothing runs on a full swipe) and shown on hover or focus with a fine pointer
   *       opts.showComputer    computer name after the project (default: 2 or more computers in the store)
   *       opts.showProject     project name in the state line (default true)
   *       opts.hideState       leave the state word out of line 2 (the section header already says it); it stays in the accessible name
   *       opts.dimmed          muted row (computer not connected); the bullet keeps its colour
   *       opts.selected        current row of a list-detail layout (aria-current)
   *       opts.selectMode      multi-select: the row is a checkbox, onToggle replaces onOpen
   *       opts.checked         multi-select state
   *       opts.menuButton      adds a kebab button that calls onMenu
   *       opts.role            'listitem' (default) | 'treeitem' | 'option'
   *       opts.onOpen(s)       tap, Enter, Space
   *       opts.onMenu(s, el)   long press, right click, Shift+F10, kebab; `el` is the row, for anchoring
   *       opts.onToggle(s)     selectMode tap
   *   patchRow(li, session, opts?) -> li       update in place (keeps the element and its focus); omitted opts keep the last ones
   *   folderRow({icon, label, count, path, expanded, current, depth, onToggle(expanded), onMenu(headEl)}) -> <li role="treeitem">
   *       `li.group` is the <ul role="group"> for its child rows; `setFolderExpanded(li, bool)` toggles it from outside
   *   detailsList(session, opts?) -> <dl>      the Details content (SC-19): detailRows plus Computer and Project
   *   tooltipText(session) -> string           native tooltip text of a row
   *   askOf(session) -> string                 the pending ask of a waiting session ("Wants to run: npm test")
   *   currentAliases() -> {path: alias}        project aliases of the seed, overridden by store.alias (SC-54 writes it)
   *   projectOf(session), computerOf(session)  store lookups
   */
  const L = Fam.lib.sessions = Fam.lib.sessions || {};
  const h = Fam.h;

  const ICON_SIZE = 16;
  const SEPARATOR = ' · ';
  const BYPASS_MODE = 'bypassPermissions';
  const SWIPE_REVEAL_PX = 24;
  const MIN_COMPUTERS_FOR_CHIP = 2;
  const WAIT_TEXT = Object.freeze({
    permission: 'Waiting for your permission', question: 'Asking you a question', plan: 'Plan ready for your review',
    terminal: 'Needs the terminal',
  });
    // A session restored from the trash or from a pending removal (SC-57, SC-55) lights up for this long (simulated time).
  const RESTORED_PATH = 'ui.restoredSession';
  const RESTORED_HIGHLIGHT_MS = 1500;

  let restoredTimer = null;

  function restoredId() {
    const flag = Fam.store.get(RESTORED_PATH);
    return flag ? String(flag.id) : '';
  }

  // Marks every mounted row of the restored session (hidden screens stay mounted); the flag is cleared when the highlight ends.
  // The highlight is a static background tint, so it needs no separate reduced-motion rule.
  function highlightRestored(flag) {
    if (!flag) return;
    const id = String(flag.id);
    document.querySelectorAll('.fam-srow').forEach((li) => li.classList.toggle('is-restored', li.dataset.sessionId === id));
    if (restoredTimer) restoredTimer.cancel();
    restoredTimer = Fam.clock.after(RESTORED_HIGHLIGHT_MS, () => {
      restoredTimer = null;
      document.querySelectorAll('.fam-srow.is-restored').forEach((li) => li.classList.remove('is-restored'));
      Fam.store.set(RESTORED_PATH, null);
    });
  }

  Fam.onBoot(() => Fam.store.subscribe(RESTORED_PATH, highlightRestored));

  // The last opts of each row, so patchRow(li, session) can refresh it and the handlers always see the current session.
  const rowState = new WeakMap();

  function byId(list, id) { return (list || []).find((x) => x.id === id); }
  function projectOf(s) { return byId(Fam.store.get('projects'), s.projectId); }
  function computerOf(s) { return byId(Fam.store.get('computers'), s.computerId); }

  function currentAliases() {
    return Object.assign(L.aliasesOf(Fam.store.get('projects')), Fam.store.get('store.alias') || {});
  }

  function projectLabel(s) {
    const project = projectOf(s);
    return project ? L.folderLabel(project.path, currentAliases()) : '';
  }

  function wantsComputerChip(o) {
    if (o.showComputer !== undefined) return o.showComputer;
    return (Fam.store.get('computers') || []).length >= MIN_COMPUTERS_FOR_CHIP;
  }

  // The pending card of a waiting session, as one line.
  function askOf(s) {
    const card = (Fam.store.get('cards') || []).find((c) => c.sessionId === s.id && c.status === 'pending');
    if (!card) return WAIT_TEXT[s.waitingFor] || '';
    if (card.kind === 'permission') return (card.tool === 'Bash' ? 'Wants to run: ' : 'Wants to use ' + card.tool + ': ') + (card.input || card.path || '');
    if (card.kind === 'question') return 'Asks: ' + card.question;
    if (card.kind === 'plan') return 'Plan ready: ' + card.title;
    return WAIT_TEXT[s.waitingFor] || '';
  }

  // What a working session is doing: the activity text kept current by the chat turns (else the seed's currentTool), then its running sub-agents.
  function workingLine(s) {
    const tool = s.activity || (s.currentTool ? s.currentTool.tool + ' ' + s.currentTool.summary : '');
    const agents = s.agentsRunning > 0 ? Fam.format.count(s.agentsRunning, 'agent') : '';
    return [tool, agents].filter(Boolean).join(SEPARATOR);
  }

  function thirdLine(s, o) {
    if (o.ask) return o.ask;
    if (o.detail) return o.detail;
    const state = Fam.model.stateOf(s);
    if (state === 'waiting') return askOf(s);
    return state === 'working' ? workingLine(s) : '';
  }

  // A waiting row on a connected computer.
  function needsYou(s, o) { return Fam.model.stateOf(s) === 'waiting' && !o.dimmed; }

  // Only a caller that passes onReview gets the Review button; the sidebar does not (the row itself opens the card).
  function isReviewable(s, o) { return Boolean(o.onReview) && needsYou(s, o); }

  function tooltipText(s) {
    const d = L.detailRows(s);
    return [d.title].concat(d.rows.map(([k, v]) => k + ': ' + v)).join('\n');
  }

  // Folders that decide the relation colour: none in the Inbox, where the bullet is always the state colour.
  function foldersOf(s, o) {
    return o.variant === 'inbox' ? [] : o.folders || Fam.model.workspaceFolders(s.computerId);
  }

  function bullet(s, o) {
    return Fam.ui.stateBullet(s, { folders: foldersOf(s, o) });
  }

  function titleLine(s, o) {
    return h('span', { class: 'fam-srow__title' },
      o.subpath ? h('span', { class: 'fam-srow__subpath' }, o.subpath + SEPARATOR) : null,
      o.titleNode || L.labelOf(s));
  }

  function isBypass(s) { return s.permissionMode === BYPASS_MODE; }

  function stateLine(s, o) {
    const word = L.stateWordOf(s);
    const project = o.showProject === false ? '' : projectLabel(s);
    const computer = wantsComputerChip(o) ? computerOf(s) : null;
    const parts = [
      o.hideState ? null : h('span', { class: ['fam-srow__state', 'is-' + word.tone], dataset: { state: word.key } }, word.text),
      isBypass(s) ? h('span', { class: 'fam-srow__bypass' }, Fam.icon('unlock', { size: ICON_SIZE }), 'Bypass') : null,
      project ? h('span', { class: 'fam-srow__project' }, project) : null,
      computer ? h('span', { class: 'fam-srow__computer' }, computer.name) : null,
    ].filter(Boolean);
    if (!parts.length) return null;
    // " · " goes between the parts, not before the first.
    return h('span', { class: 'fam-srow__line' }, parts.map((part, i) => (i ? [h('span', { class: 'fam-srow__sep', 'aria-hidden': 'true' }, SEPARATOR), part] : part)));
  }

  function checkBox(checked) {
    return h('span', { class: ['fam-srow__check', checked ? 'is-checked' : ''], 'aria-hidden': 'true' }, checked ? Fam.icon('check', { size: ICON_SIZE }) : null);
  }

  function mainButton(s, o) {
    const third = thirdLine(s, o);
    const label = L.accessibleLabel(s, {
      folders: foldersOf(s, o),
      subpath: o.subpath, project: o.showProject === false ? '' : projectLabel(s),
      computer: wantsComputerChip(o) && computerOf(s) ? computerOf(s).name : '',
    }) + (s.kind === 'background' ? ', background session' : '') + (isBypass(s) ? ', bypass permissions' : '') + (o.dimmed ? ', computer not connected' : '');
    const el = h('div', {
      class: 'fam-row__press fam-srow__main', tabindex: '0', title: tooltipText(s) + (o.dimmed ? '\nComputer not connected' : ''), 'aria-label': label,
      role: o.selectMode ? 'checkbox' : 'button', 'aria-checked': o.selectMode ? String(Boolean(o.checked)) : null,
      'aria-current': o.selected ? 'true' : null,
    },
    o.selectMode ? checkBox(o.checked) : null,
    h('span', { class: 'fam-srow__bullet' }, bullet(s, o)),
    h('span', { class: 'fam-srow__body' },
      h('span', { class: 'fam-srow__head' }, titleLine(s, o), s.kind === 'background' ? h('span', { class: 'fam-srow__bg', role: 'img', 'aria-label': 'Background session', title: 'Background session' }, Fam.icon('layers', { size: ICON_SIZE })) : null, h('span', { class: 'fam-srow__age' }, L.ageShort(L.lastActive(s)))),
      stateLine(s, o),
      o.subline ? h('span', { class: 'fam-srow__extra' }, o.subline) : null,
      third ? h('span', { class: ['fam-srow__extra', 'fam-srow__ask'], title: third }, third) : null));
    return el;
  }

  function activate(li) {
    if (li.classList.contains('is-revealed')) { setRevealed(li, false); return; }
    const st = rowState.get(li);
    const handler = st.opts.selectMode ? st.opts.onToggle : st.opts.onOpen;
    if (handler) handler(st.session);
  }

  function reviewOf(li) {
    const st = rowState.get(li);
    if (st.opts.onReview) st.opts.onReview(st.session);
  }

  function openMenu(li) {
    const st = rowState.get(li);
    if (st.opts.onMenu) st.opts.onMenu(st.session, li);
  }

  // Row actions are ghost icons, no boxes. The container is out of the flow (CSS) and is revealed by hover, focus or a swipe.
  function rowActions(li, s, o) {
    if (!o.actions || !o.actions.length) return null;
    const box = h('div', { class: 'fam-srow__actions', role: 'group', 'aria-label': 'Actions for ' + L.labelOf(s) });
    o.actions.forEach((a) => box.append(h('button', {
      type: 'button', class: ['fam-srow__act', a.danger ? 'is-danger' : ''], title: a.label, 'aria-label': a.label, tabindex: '-1',
      on: { click: (e) => { e.stopPropagation(); setRevealed(li, false); a.onClick(rowState.get(li).session); } },
    }, Fam.icon(a.icon, { size: ICON_SIZE }))));
    return box;
  }

  function setRevealed(li, on) {
    li.classList.toggle('is-revealed', on);
    li.querySelectorAll('.fam-srow__act').forEach((b) => { b.tabIndex = on ? 0 : -1; });
    const box = li.querySelector('.fam-srow__actions');
    if (on && box) li.style.setProperty('--fam-srow-actions-w', box.offsetWidth + 'px');
  }

  // Swipe left reveals the actions, swipe right (or a tap on the row) hides them. Only one row is open at a time.
  function bindSwipe(li) {
    let start = null;
    li.addEventListener('pointerdown', (e) => { start = e.pointerType === 'touch' ? { x: e.clientX, y: e.clientY } : null; });
    li.addEventListener('pointermove', (e) => {
      if (!start || !li.querySelector('.fam-srow__actions')) return;
      const dx = e.clientX - start.x;
      if (Math.abs(dx) < SWIPE_REVEAL_PX || Math.abs(dx) < Math.abs(e.clientY - start.y)) return;
      if (dx < 0) document.querySelectorAll('.fam-srow.is-revealed').forEach((other) => { if (other !== li) setRevealed(other, false); });
      setRevealed(li, dx < 0);
      start = null;
    });
    ['pointerup', 'pointercancel'].forEach((type) => li.addEventListener(type, () => { start = null; }));
  }

  function fill(li, s, o) {
    const hadFocus = li.contains(document.activeElement);
    const main = mainButton(s, o);
    const kids = [main];
    const reviewable = isReviewable(s, o);
    if (reviewable) kids.push(h('div', { class: 'fam-srow__review' }, Fam.ui.button({ label: 'Review', variant: 'tonal', onClick: () => reviewOf(li) })));
    if (o.trailing) kids.push(h('div', { class: 'fam-srow__trailing' }, o.trailing));
    const actions = rowActions(li, s, o);
    if (actions) kids.push(actions);
    if (o.menuButton) {
      kids.push(Fam.ui.iconButton({ icon: 'kebab-vertical', label: 'Actions for ' + L.labelOf(s), onClick: () => openMenu(li) }));
    }
    Fam.clear(li).append(...kids);
    li.dataset.sessionId = L.keyOf(s);
    li.dataset.lines = String(2 + (thirdLine(s, o) || o.subline ? 1 : 0));
    li.setAttribute('role', o.role || 'listitem');
    li.classList.toggle('is-selected', Boolean(o.selected));
    li.classList.toggle('is-dimmed', Boolean(o.dimmed));
    li.classList.toggle('is-checked', Boolean(o.checked));
    li.classList.toggle('is-restored', restoredId() === L.keyOf(s));
    if (hadFocus) main.focus();
  }

  function onKeydown(li, e) {
    if (!e.target.classList.contains('fam-srow__main')) return;
    if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); activate(li); }
  }

  function row(s, opts) {
    const li = h('li', { class: 'fam-row fam-srow' });
    rowState.set(li, { session: s, opts: opts || {} });
    li.addEventListener('click', (e) => { if (e.target.closest('.fam-srow__main')) activate(li); });
    li.addEventListener('keydown', (e) => onKeydown(li, e));
    bindSwipe(li);
    // The menu trigger reuses ui.contextMenu for right click, long press and Shift+F10; it opens SC-19 itself, so it
    // returns no items.
    Fam.ui.contextMenu(li, () => { openMenu(li); return null; });
    fill(li, s, opts || {});
    return li;
  }

  function patchRow(li, s, opts) {
    const o = opts || rowState.get(li).opts;
    rowState.set(li, { session: s, opts: o });
    fill(li, s, o);
    return li;
  }

  /* ---------- folder node of a tree (SC-11, SC-49, SC-50) ---------- */

  function setFolderExpanded(li, expanded) {
    li.setAttribute('aria-expanded', String(expanded));
    li.classList.toggle('is-expanded', expanded);
    li.group.hidden = !expanded;
    li.chevron.replaceChildren(Fam.icon(expanded ? 'chevron-down' : 'chevron-right', { size: ICON_SIZE }));
  }

  function folderRow(o) {
    const group = h('ul', { class: 'fam-frow__group', role: 'group' });
    const chevron = h('span', { class: 'fam-frow__chevron', 'aria-hidden': 'true' });
    const count = Number.isFinite(o.count) ? o.count : null;
    const head = h('div', {
      class: 'fam-row__press fam-frow__head', role: 'button', tabindex: '0',
      'aria-label': o.label + (count === null ? '' : ', ' + Fam.format.count(count, 'session')),
    },
    chevron, h('span', { class: 'fam-frow__icon', 'aria-hidden': 'true' }, Fam.icon(o.icon || 'folder', { size: ICON_SIZE })),
    h('span', { class: 'fam-frow__text' },
      h('span', { class: 'fam-frow__label' }, o.label, o.current ? h('span', { class: 'fam-frow__tag' }, 'Current') : null),
      o.path ? h('span', { class: 'fam-frow__path' }, o.path) : null),
    count === null ? null : h('span', { class: 'fam-frow__count', 'aria-hidden': 'true' }, String(count)));
    const li = h('li', {
      class: 'fam-frow', role: 'treeitem', 'aria-level': String((o.depth || 0) + 1), dataset: { depth: o.depth || 0 },
    }, head, group);
    li.group = group;
    li.chevron = chevron;
    const toggle = () => { const next = li.getAttribute('aria-expanded') !== 'true'; setFolderExpanded(li, next); if (o.onToggle) o.onToggle(next); };
    head.addEventListener('click', toggle);
    head.addEventListener('keydown', (e) => {
      const open = li.getAttribute('aria-expanded') === 'true';
      if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); toggle(); }
      if ((e.key === 'ArrowRight' && !open) || (e.key === 'ArrowLeft' && open)) { e.preventDefault(); toggle(); }
    });
    // On the head, not the node: the child rows inside the node have their own menu.
    Fam.ui.contextMenu(head, () => { if (o.onMenu) o.onMenu(head); return null; });
    setFolderExpanded(li, Boolean(o.expanded));
    return li;
  }

  /* ---------- Details ---------- */

  function detailsList(s, opts) {
    const computer = computerOf(s);
    const extra = [['Computer', computer ? computer.name : ''], ['Project', projectLabel(s)]];
    const d = L.detailRows(s, { now: opts && opts.now, extra });
    const dl = h('dl', { class: 'fam-srow-details' });
    d.rows.forEach(([k, v]) => dl.append(h('dt', null, k), h('dd', null, v)));
    return dl;
  }

  Object.assign(L, { row, patchRow, folderRow, setFolderExpanded, detailsList, tooltipText, askOf, currentAliases, projectOf, computerOf });
}(window.Fam = window.Fam || {}));
