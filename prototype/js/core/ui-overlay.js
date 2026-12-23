(function (Fam) {
  'use strict';
  const h = Fam.h;
  const ui = Fam.ui;
  const POPOVER_GAP = 4;
  const EDGE_MARGIN = 8;
  const DEFAULT_PRESENTATION = {
    sheet: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    popover: { compact: 'bottom-sheet', medium: 'popover', expanded: 'popover', large: 'popover' },
    overlay: { compact: 'fullscreen', medium: 'fullscreen', expanded: 'fullscreen', large: 'fullscreen' },
  };
  // A full-screen sheet whose content lays itself out around the hinge (a frame that uses both halves) opts out of the one-half rule by carrying
  // data-hinge-aware on its root or on an element inside it. Opt in only when the HINGE smoke gate passes for the screen.
  const HINGE_AWARE = '[data-hinge-aware]';
  const POPOVER_MIN_ROOM = 120;
  const SPLIT_MARGIN = 16;
  const FOLD_CLEARANCE = 24; // dp kept free below a tabletop fold: no control within 24 dp of it (layout.css --fam-hinge-clear)
  const SIDE_SHEET_MAX = 420;
  const SIZE_CAP = { sm: 400, md: 560, lg: 640, pmd: 520 };
  const stack = [];

  function overlayRoot() { return Fam.shell.overlayRoot(); }

  // The usable screen box away from the hinge: x0/y0 is where the right half (vertical hinge) or the lower half (horizontal hinge) starts.
  function hingeRegion(lay) {
    const hg = lay.hinge;
    if (hg && hg.orientation === 'vertical') return { x0: hg.x + hg.w, y0: 0, split: true };
    if (hg && hg.orientation === 'horizontal') return { x0: 0, y0: hg.y + hg.h + FOLD_CLEARANCE, split: true };
    return { x0: 0, y0: 0, split: false };
  }

  function placeSheet(o) {
    const lay = Fam.layout.get();
    const kind = o.kind;
    const table = Object.assign({}, DEFAULT_PRESENTATION[kind], o.presentation);
    let mode = table[lay.sizeClass] || table.compact;
    if (mode === 'popover' && !o.anchor) mode = o.popoverFallback || 'dialog';
    o.sheet.dataset.presentation = mode;
    const cap = SIZE_CAP[o.size] || Fam.config.capDialog;
    o.sheet.style.setProperty('--fam-sheet-cap', cap + 'px');
    const sheet = o.sheet;
    sheet.style.left = ''; sheet.style.top = ''; sheet.style.right = ''; sheet.style.bottom = ''; sheet.style.transform = '';
    sheet.style.width = ''; sheet.style.maxWidth = ''; sheet.style.maxHeight = '';
    // Content never sits across a hinge (CLAUDE.md 8): every sheet lives in ONE screen half. Book posture (vertical hinge): the right half.
    // Tabletop (horizontal hinge): the lower half. Popovers stay in the half of their anchor (see positionPopover).
    const box = hingeRegion(lay);
    const regionW = lay.width - box.x0;
    const regionH = lay.height - box.y0;
    if (mode === 'dialog' && box.split) {
      sheet.style.left = (box.x0 + regionW / 2) + 'px';
      sheet.style.top = (box.y0 + regionH / 2) + 'px';
      sheet.style.width = (regionW - 2 * SPLIT_MARGIN) + 'px';
      sheet.style.maxHeight = (regionH - 2 * SPLIT_MARGIN) + 'px';
    } else if (mode === 'fullscreen' && box.split && !(sheet.matches(HINGE_AWARE) || sheet.querySelector(HINGE_AWARE))) {
      sheet.style.left = box.x0 + 'px'; sheet.style.top = box.y0 + 'px';
    } else if (mode === 'bottom-sheet' && box.split) {
      sheet.style.left = box.x0 + 'px'; sheet.style.right = '0px'; sheet.style.maxWidth = 'none';
      sheet.style.maxHeight = (regionH - SPLIT_MARGIN) + 'px';
    } else if (mode === 'side-sheet' && box.split) {
      sheet.style.top = box.y0 + 'px'; sheet.style.width = Math.min(SIDE_SHEET_MAX, regionW) + 'px';
    } else if (mode === 'popover') {
      positionPopover(o);
    }
    o.scrim.hidden = kind === 'overlay';
    sheet.dataset.topAligned = o.topAligned ? 'true' : 'false';
  }

  // Keeps the popover fully inside the window: below the anchor if it fits, else above, else the larger side with a capped height (the menu scrolls).
  function positionPopover(o) {
    const appRect = Fam.shell.appEl().getBoundingClientRect();
    const scale = Fam.device.scale();
    const a = o.anchor.getBoundingClientRect();
    const sheet = o.sheet;
    sheet.style.maxHeight = '';
    const w = sheet.offsetWidth;
    const hh = sheet.offsetHeight;
    const win = Fam.layout.get();
    const aLeft = (a.left - appRect.left) / scale;
    const aRight = (a.right - appRect.left) / scale;
    const aTop = (a.top - appRect.top) / scale;
    const aBottom = (a.bottom - appRect.top) / scale;
    // Bounds: the whole window, or the screen half that holds the anchor when a hinge splits it (a popover never crosses the hinge).
    const hg = win.hinge;
    let xMin = EDGE_MARGIN; let xMax = win.width - EDGE_MARGIN; let yMin = EDGE_MARGIN; let yMax = win.height - EDGE_MARGIN;
    if (hg && hg.orientation === 'vertical') { if (aLeft >= hg.x + hg.w) xMin = hg.x + hg.w + EDGE_MARGIN; else xMax = hg.x - EDGE_MARGIN; }
    if (hg && hg.orientation === 'horizontal') { if (aTop >= hg.y + hg.h) yMin = hg.y + hg.h + FOLD_CLEARANCE; else yMax = hg.y - FOLD_CLEARANCE; } // no control within 24 dp of a tabletop fold
    let x = aLeft > (xMin + xMax) / 2 ? aRight - w : aLeft;
    x = Math.max(xMin, Math.min(xMax - w, x));
    const below = yMax - aBottom - POPOVER_GAP;
    const above = aTop - POPOVER_GAP - yMin;
    let y;
    if (hh <= below) y = aBottom + POPOVER_GAP;
    else if (hh <= above) y = aTop - hh - POPOVER_GAP;
    else if (Math.max(below, above) < POPOVER_MIN_ROOM) { sheet.style.maxHeight = (yMax - yMin) + 'px'; y = yMin; } // the anchor fills the half: sit inside it
    else if (below >= above) { sheet.style.maxHeight = below + 'px'; y = aBottom + POPOVER_GAP; }
    else { sheet.style.maxHeight = above + 'px'; y = yMin; }
    sheet.style.left = x + 'px'; sheet.style.top = y + 'px';
  }

  // Initial focus: the first field or option (never the close button); the sheet itself when it has none.
  function focusInitial(sheet) {
    const target = sheet.querySelector('[data-autofocus]') || Fam.a11y.focusables(sheet).find((n) => !n.hasAttribute('data-close') && !n.hasAttribute('data-no-autofocus'));
    (target || sheet).focus({ preventScroll: true });
  }

  // Rule Q: every text action in a sheet or dialog carries a leading 16 px icon from the central action map (none when the map has no entry,
  // never a wrong glyph). Runs on the first render and on later renders (an observer, disconnected when the overlay closes).
  const ACTION_ICON_SIZE = 16;
  function iconizeActions(sheet) {
    sheet.querySelectorAll('.fam-btn:not([data-no-auto-icon])').forEach((btn) => {
      if (btn.querySelector('.fam-icon') || btn.closest('.fam-menu, [role="menu"], [role="listbox"]')) return;
      const label = btn.querySelector('.fam-btn__label');
      const name = label && Fam.icons.forAction(label.textContent);
      if (name) btn.insertBefore(Fam.icon(name, { size: ACTION_ICON_SIZE }), btn.firstChild);
    });
  }
  function watchActionIcons(sheet) {
    let queued = false;
    const run = () => { queued = false; iconizeActions(sheet); };
    const observer = new MutationObserver(() => { if (!queued) { queued = true; requestAnimationFrame(run); } });
    observer.observe(sheet, { childList: true, subtree: true });
    return () => observer.disconnect();
  }

  // Builds the chrome (scrim, sheet, head, body, foot) and returns the overlay record.
  function buildOverlay(o) {
    const title = h('h2', { class: 'fam-sheet__title', id: Fam.id('sheet-title') });
    const subtitle = h('p', { hidden: true });
    const actions = h('div', { class: 'fam-appbar__actions' });
    const head = h('div', { class: 'fam-sheet__head' }, title, actions);
    const body = h('div', { class: 'fam-sheet__body' });
    const foot = h('div', { class: 'fam-sheet__foot' });
    const sheet = h('section', {
      class: 'fam-sheet', role: o.kind === 'overlay' ? 'region' : 'dialog', 'aria-modal': o.kind === 'overlay' ? null : 'true', 'aria-labelledby': title.id,
      dataset: { screen: o.screen || null, kind: o.kind, menu: o.menu ? 'true' : null, picker: o.picker ? 'true' : null },
    }, o.kind === 'overlay' || o.headless ? null : head, body, foot);
    const scrim = h('div', { class: 'fam-scrim', on: { click: () => { if (o.dismissible !== false) rec.close(undefined); } } });
    const rec = Object.assign({ sheet, scrim, head, body, foot, title, subtitle, actions, restoreFocus: document.activeElement, closed: null, resolve: null }, o);
    rec.closed = new Promise((res) => { rec.resolve = res; });
    rec.close = (result) => closeOverlay(rec, result);
    if (o.kind !== 'overlay' && !o.headless && o.dismissible !== false) { const x = ui.iconButton({ icon: 'close', label: 'Close', onClick: () => rec.close(undefined) }); x.dataset.close = ''; head.append(x); }
    sheet.tabIndex = -1;
    overlayRoot().append(scrim, sheet);
    rec.untrap = Fam.a11y.trap(sheet);
    rec.unwatchIcons = watchActionIcons(sheet);
    stack.push(rec);
    placeSheet(rec);
    rec.offLayout = Fam.layout.subscribe(() => placeSheet(rec));
    Fam.bus.emit('overlay:open', { screen: o.screen });
    return rec;
  }

  function closeOverlay(rec, result) {
    const i = stack.indexOf(rec);
    if (i < 0) return;
    stack.splice(i, 1);
    if (rec.scope) rec.scope.dispose();
    rec.offLayout(); rec.untrap(); rec.unwatchIcons();
    rec.sheet.remove(); rec.scrim.remove();
    if (rec.restoreFocus && document.contains(rec.restoreFocus)) rec.restoreFocus.focus({ preventScroll: true });
    rec.resolve(result);
    Fam.bus.emit('overlay:close', { screen: rec.screen });
  }

  ui.topOverlay = () => stack[stack.length - 1] || null;
  ui.isOpen = (screen) => stack.some((rec) => rec.screen === screen);
  // Esc and Back close the top overlay unless its screen is not dismissible (app lock).
  ui.dismissTop = function dismissTop() { const t = ui.topOverlay(); if (!t) return false; if (t.dismissible === false) return true; t.close(undefined); return true; };
  ui.close = function close(result) { const t = ui.topOverlay(); if (t) t.close(result); };
  ui.closeAll = function closeAll() { while (stack.length) stack[stack.length - 1].close(undefined); };
  /** True when screen params name the session (its chat, its files, a picture of its chat). */
  ui.namesSession = (params, sessionId) => Boolean(params) && (params.sessionId === sessionId || params.ownerId === sessionId
    || String(params.chat || '').startsWith(sessionId + ':'));
  // A session that is gone takes the screens that name it along. One the user cannot dismiss (the app lock, a system prompt) stays,
  // whatever it names: only its own way out closes it. O(open overlays).
  ui.closeForSession = function closeForSession(sessionId) {
    stack.filter((rec) => rec.dismissible !== false && ui.namesSession(rec.params, sessionId)).reverse().forEach((rec) => rec.close(undefined));
  };

  ui.sheet = function sheet(o) {
    const rec = buildOverlay({ kind: o.kind || 'sheet', presentation: o.presentation, size: o.size, dismissible: o.dismissible, anchor: o.anchor, headless: o.headless, menu: o.menu, picker: o.picker, popoverFallback: o.popoverFallback });
    rec.title.textContent = o.title || '';
    if (o.body) rec.body.append(o.body);
    (o.actions || []).forEach((a) => rec.foot.append(ui.button({ label: a.label, variant: a.variant || 'tonal', autofocus: a.autofocus, onClick: () => { rec.close(a.result); if (a.onClick) a.onClick(); } })));
    if (o.onClose) rec.closed.then(o.onClose);
    placeSheet(rec); // again, now that the body is laid out (popover height decides flip and clamp)
    iconizeActions(rec.sheet);
    focusInitial(rec.sheet);
    return { el: rec.sheet, body: rec.body, close: rec.close, closed: rec.closed };
  };

  ui.dialog = function dialog(o) {
    const body = o.body || h('p', { class: 'fam-dialog__text' }, o.text || '');
    return ui.sheet({ title: o.title, body, presentation: { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' }, size: o.size || 'sm', dismissible: o.dismissible, actions: o.actions });
  };

  ui.confirm = function confirm(o) {
    const danger = o.tone === 'danger';
    const handle = ui.dialog({
      title: o.title, text: o.text, dismissible: true,
      actions: [{ label: o.cancelLabel || 'Cancel', variant: 'text', result: false, autofocus: true }, { label: o.confirmLabel || 'OK', variant: danger ? 'danger' : 'filled', result: true }],
    });
    return handle.closed.then((r) => r === true);
  };

  // Opens a registered screen of kind sheet, popover or overlay.
  ui.open = function open(id, params) {
    const def = Fam.screens.get(id);
    if (!def) throw new Error('Unknown screen ' + id);
    const kind = def.kind === 'popover' || def.kind === 'overlay' ? def.kind : 'sheet';
    const p = Object.freeze(Object.assign({}, params));
    const rec = buildOverlay({ kind, screen: id, params: p, presentation: def.presentation, size: def.size, dismissible: def.dismissible, anchor: p.anchor, topAligned: def.topAligned, headless: def.headless, menu: def.menu, picker: def.picker, popoverFallback: def.popoverFallback });
    const entry = { key: Fam.id('overlay'), screen: id, params: p, slot: 'overlay', dest: null, overlay: rec, visible: true };
    const scope = Fam.createScope();
    rec.scope = scope;
    const bar = { el: rec.head, title: rec.title, subtitle: rec.subtitle, actions: rec.actions, entry };
    const ctx = Fam.createScreenCtx(entry, def, rec.sheet, scope, bar, rec.body, rec.foot);
    entry.ctx = ctx;
    try {
      const cleanup = def.render(ctx, rec.sheet);
      if (typeof cleanup === 'function') scope.onDispose(cleanup);
    } catch (err) {
      console.error('Overlay ' + id + ' failed to render', err);
      rec.body.append(ui.banner({ tone: 'error', title: 'This view failed to load', text: String(err && err.message) }));
    }
    placeSheet(rec);
    iconizeActions(rec.sheet);
    focusInitial(rec.sheet);
    return { closed: rec.closed, close: rec.close };
  };

  // Mounts a registered banner screen into a container; returns {close()}.
  ui.mountBanner = function mountBanner(id, params, container) {
    const def = Fam.screens.get(id);
    if (!def) throw new Error('Unknown screen ' + id);
    const scope = Fam.createScope();
    const entry = { key: Fam.id('banner'), screen: id, params: Object.freeze(Object.assign({}, params)), slot: 'banner', dest: null, visible: true };
    const body = h('div', { class: 'fam-banner-host' });
    const root = h('div', { class: 'fam-banner-root', dataset: { screen: id } }, body);
    const bar = { el: h('div'), title: h('div'), subtitle: h('div'), actions: h('div'), entry };
    const ctx = Fam.createScreenCtx(entry, def, root, scope, bar, body, h('div'));
    container.append(root);
    try { const cleanup = def.render(ctx, root); if (typeof cleanup === 'function') scope.onDispose(cleanup); } catch (err) { console.error('Banner ' + id + ' failed', err); }
    return { el: root, close() { scope.dispose(); root.remove(); } };
  };

  // ---- Menus -----------------------------------------------------------------------------------------------------
  // Item schema (all optional except label):
  //   {label, icon, onClick, danger, disabled, checked (single choice mark), shortcut, separator: true, section: 'LABEL'}
  //   {optionId}  a stable id copied to the row's data-option-id (pickers that preview on hover or focus find the item with it)
  //   {fileName, folder?, open?}  instead of icon: a file system entry; it gets its Material Icon Theme icon (Fam.icons.file), the same everywhere
  //   {type: 'segmented', label, options: [{value, label, icon?}], value, onChange(value)}   2-3 choices in one inline row
  //   {type: 'switch', label, checked, onChange(bool)}                                      boolean; the menu stays open
  // Danger items are moved last, after a rule. The icon gutter exists only when some item has an icon.

  function orderMenuItems(items) {
    const normal = items.filter((i) => !i.danger);
    const danger = items.filter((i) => i.danger);
    if (!danger.length) return items;
    const last = normal[normal.length - 1];
    return normal.concat(last && last.separator ? [] : [{ separator: true }], danger);
  }

  // The menu list without an overlay: SC-19 and other screens reuse it. onPick() runs before a plain item's onClick.
  ui.menuList = function menuList(rawItems, opts) {
    const onPick = (opts && opts.onPick) || (() => {});
    const items = orderMenuItems(rawItems).map((i) => ((i.separator || i.section || i.icon || i.fileName) ? i : Object.assign({}, i, { icon: Fam.icons.forAction(i.id || i.label) || undefined })));
    const hasIcons = true; // the icon column is always present and aligned
    const list = h('ul', { class: ['fam-menu', hasIcons ? 'has-icons' : ''], role: 'menu', 'aria-label': (opts && opts.label) || 'Menu' });
    const buttons = [];
    const lead = (item) => {
      if (item.fileName) return Fam.icons.file(item.fileName, { folder: Boolean(item.folder), open: Boolean(item.open), size: 16 });
      return hasIcons ? (item.icon ? Fam.icon(item.icon, { size: 16 }) : h('span', { class: 'fam-menu__noicon' })) : null;
    };
    const inline = Boolean(opts && opts.inlineHints);
    if (inline) list.classList.add('fam-menu--inline');
    const hintOf = (item, b) => {
      if (!item.hint) return null;
      if (inline) { b.title = item.hint; return null; }
      const id = Fam.id('hint');
      b.setAttribute('aria-describedby', id);
      b.title = item.hint;
      return h('span', { class: 'fam-sr-only', id }, item.hint);
    };
    items.forEach((item) => {
      if (item.separator) { list.append(h('li', { class: 'fam-menu__sep', role: 'separator' })); return; }
      if (item.section) { list.append(h('li', { class: 'fam-menu__section', role: 'presentation' }, item.icon ? Fam.icon(item.icon, { size: 16 }) : null, item.section)); return; }
      if (item.type === 'custom') { list.append(h('li', { class: 'fam-menu__row', role: 'none' }, item.node)); return; }
      if (item.type === 'slider') {
        const input = h('input', { type: 'range', class: 'fam-menu__slider', min: item.min, max: item.max, step: item.step || 1, value: item.value, 'aria-label': item.label, on: { input: () => item.onChange(Number(input.value)) } });
        list.append(h('li', { class: 'fam-menu__row', role: 'none' }, lead(item), h('span', { class: 'fam-menu__rowlabel' }, item.label), input));
        return;
      }
      if (item.type === 'segmented') {
        const options = item.options || (item.items || []).map((x) => ({ value: x.id, label: x.label, icon: x.icon }));
        const seg = ui.segmented({ items: options.map((x) => ({ id: x.value, label: x.label, icon: x.icon })), value: item.value, label: item.label, onChange: (v) => item.onChange(v) });
        seg.classList.add('fam-menu__seg');
        list.append(h('li', { class: 'fam-menu__row', role: 'none' }, lead(item), h('span', { class: 'fam-menu__rowlabel' }, item.label), seg));
        return;
      }
      if (item.type === 'switch') {
        const b = h('button', {
          type: 'button', role: 'menuitemcheckbox', class: 'fam-menu__item', disabled: Boolean(item.disabled), 'aria-checked': String(Boolean(item.checked)),
          on: { click: () => { const next = b.getAttribute('aria-checked') !== 'true'; b.setAttribute('aria-checked', String(next)); item.onChange(next); } },
        }, lead(item), h('span', { class: 'fam-menu__label' }, item.label), inline && item.hint ? h('span', { class: 'fam-menu__hint' }, item.hint) : null, h('span', { class: 'fam-menu__switch', 'aria-hidden': 'true' }));
        buttons.push(b);
        list.append(h('li', { role: 'none' }, b, hintOf(item, b)));
        return;
      }
      const b = h('button', {
        type: 'button', role: item.checked === undefined ? 'menuitem' : 'menuitemradio', class: ['fam-menu__item', item.danger ? 'is-danger' : ''],
        dataset: Object.assign({}, item.tone ? { tone: item.tone } : {}, item.optionId ? { optionId: item.optionId } : {}), disabled: Boolean(item.disabled), 'aria-checked': item.checked === undefined ? null : String(Boolean(item.checked)),
        on: { click: () => { onPick(item); if (item.onClick) item.onClick(); } },
      }, lead(item), h('span', { class: 'fam-menu__label' }, item.label), inline && item.hint ? h('span', { class: 'fam-menu__hint' }, item.hint) : null,
      item.value !== undefined && item.value !== null ? h('span', { class: 'fam-menu__value' }, item.value) : null,
      item.shortcut ? h('kbd', { class: 'fam-menu__kbd' }, item.shortcut) : null, item.checked ? Fam.icon('check', { size: 16 }) : null,
      item.next ? h('span', { class: 'fam-menu__next' }, Fam.icon('chevron-right', { size: 16 })) : null);
      buttons.push(b);
      list.append(h('li', { role: 'none' }, b, hintOf(item, b)));
    });
    list.addEventListener('keydown', (e) => {
      if (e.target.closest && e.target.closest('.fam-segmented, .fam-menu__slider')) return; // these controls own their arrow, Home, End and letter keys
      const enabled = buttons.filter((x) => !x.disabled);
      const i = enabled.indexOf(document.activeElement);
      let next = null;
      if (e.key === 'ArrowDown') next = enabled[(i + 1) % enabled.length];
      else if (e.key === 'ArrowUp') next = enabled[(i - 1 + enabled.length) % enabled.length];
      else if (e.key === 'Home') next = enabled[0];
      else if (e.key === 'End') next = enabled[enabled.length - 1];
      else if (e.key.length === 1) next = enabled.find((x) => x.textContent.trim().toLowerCase().indexOf(e.key.toLowerCase()) === 0);
      if (next) { e.preventDefault(); next.focus(); }
    });
    return { el: list, count: items.length, buttons, focusFirst() { const first = buttons.find((x) => !x.disabled); if (first) first.focus(); } };
  };

  // ---- Pickers: compact popup modals for choose-from-a-list surfaces (Addendum V) -------------------------------------------
  // items: menuList items (label, icon, hint, value, checked, keywords, section/separator, switch/segmented/slider/custom rows).
  // pickerBody builds the content (title, pinned filter, the only scroller, footer) for screens that render into ctx.body of a registered
  // sheet (def: presentation dialog everywhere, headless: true, picker: true); picker() opens a modal itself. Filtering is O(n) per keystroke.
  const PICKER_CONTROL_TYPES = ['segmented', 'switch', 'slider', 'custom'];
  const textOf = (v) => (typeof v === 'string' || typeof v === 'number' ? v : '');
  const haystack = (item) => [item.label, textOf(item.hint), textOf(item.value), Array.isArray(item.keywords) ? item.keywords.join(' ') : item.keywords].filter(Boolean).join(' ').toLowerCase();

  function filterPickerItems(items, query) {
    const q = query.trim().toLowerCase();
    if (!q) return items;
    const out = [];
    let pendingSection = null;
    items.forEach((item) => {
      if (item.separator) return;
      if (item.section) { pendingSection = item; return; }
      if (haystack(item).indexOf(q) < 0) return;
      if (pendingSection) { out.push(pendingSection); pendingSection = null; }
      out.push(item);
    });
    return out;
  }

  ui.pickerBody = function pickerBody(o) {
    const root = h('div', { class: 'fam-picker' });
    let items = o.items || [];
    let status = null;
    let view = null;
    const titleRow = o.title ? h('div', { class: 'fam-picker__title' }, o.icon ? Fam.icon(o.icon, { size: 16 }) : null, h('span', null, o.title)) : null;
    const listHost = h('div', { class: 'fam-picker__list' });
    const footer = o.footer ? h('div', { class: 'fam-picker__footer' }, o.footer) : null;
    let input = null;
    if (o.filter) {
      const fine = Fam.device.pointerFine() || Fam.shell.keyboardActive();
      input = h('input', { type: 'text', role: 'searchbox', class: 'fam-picker__filter', placeholder: o.placeholder || 'Filter', 'aria-label': o.placeholder || 'Filter', autocomplete: 'off', spellcheck: 'false',
        dataset: fine ? { autofocus: '' } : { noAutofocus: '' } });
      input.addEventListener('input', render);
      input.addEventListener('keydown', (e) => {
        if (e.key === 'ArrowDown') { e.preventDefault(); if (view) view.focusFirst(); }
        else if (e.key === 'Enter') { e.preventDefault(); const first = view && view.buttons.find((b) => !b.disabled && b.getAttribute('role') !== 'menuitemcheckbox'); if (first) first.click(); }
      });
    }
    const filterBar = input ? h('div', { class: 'fam-picker__filterbar' }, Fam.icon('search', { size: 16 }), input) : null;

    function render() {
      Fam.clear(listHost);
      view = null;
      if (status) {
        const text = { loading: 'Loading', empty: 'Nothing to choose from', error: 'Could not load' }[status.kind] || status.text;
        listHost.append(h('div', { class: 'fam-picker__status', role: status.kind === 'error' ? 'alert' : 'status' },
          status.kind === 'loading' ? Fam.icon('loading~spin', { size: 16 }) : Fam.icon(status.kind === 'error' ? 'error' : 'info', { size: 16 }), h('span', null, status.text || text)));
        return;
      }
      const shown = filterPickerItems(items, input ? input.value : '');
      const pickable = shown.filter((i) => !i.section && !i.separator && PICKER_CONTROL_TYPES.indexOf(i.type) < 0);
      if (!pickable.length && !shown.some((i) => PICKER_CONTROL_TYPES.indexOf(i.type) >= 0)) {
        listHost.append(h('div', { class: 'fam-picker__status', role: 'status' }, Fam.icon('search', { size: 16 }), h('span', null, input && input.value ? 'No matches' : 'Nothing to choose from')));
        return;
      }
      view = ui.menuList(shown, { label: o.title, inlineHints: true, onPick: (item) => { if (o.onPick) o.onPick(item); } });
      listHost.append(view.el);
    }

    root.append(...[titleRow, filterBar, listHost, footer].filter(Boolean));
    render();
    return {
      el: root,
      setItems(next) { items = next; render(); },
      setStatus(next) { status = next; render(); },
      query() { return input ? input.value : ''; },
      focusFilter() { if (input) input.focus({ preventScroll: true }); },
      focusFirst() { if (view) view.focusFirst(); },
    };
  };

  // Opens a picker modal: {title, icon?, items, filter, placeholder, size: 'sm'|'md', onPick(item), footer} -> {close, closed, setItems, setStatus, el}.
  ui.picker = function picker(o) {
    let handle;
    const body = ui.pickerBody(Object.assign({}, o, { onPick: (item) => { handle.close(); if (o.onPick) o.onPick(item); } }));
    const dialog = { compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' };
    handle = ui.sheet({ title: o.title, body: body.el, kind: 'sheet', headless: true, picker: true, size: o.size === 'md' ? 'pmd' : 'sm', presentation: dialog });
    return { close: handle.close, closed: handle.closed, el: handle.el, setItems: body.setItems, setStatus: body.setStatus, focusFilter: body.focusFilter };
  };

  // Compact option menu: an anchored popover at every size (a bottom sheet only when there is no anchor); it scrolls itself at 70 % height.
  ui.menu = function menu(o) {
    let handle;
    const view = ui.menuList(o.items, { label: o.title, onPick: () => handle.close() });
    const popover = { compact: 'popover', medium: 'popover', expanded: 'popover', large: 'popover' };
    handle = ui.sheet({ title: o.title, body: view.el, anchor: o.anchor, kind: 'sheet', headless: true, menu: true, presentation: popover, popoverFallback: 'bottom-sheet' });
    view.focusFirst();
    return handle;
  };

  ui.contextMenu = function contextMenu(el, itemsFn) {
    const open = (x, y, target) => {
      const items = itemsFn();
      if (!items || !items.length) return;
      const anchor = { getBoundingClientRect: () => ({ left: x, right: x, top: y, bottom: y, width: 0, height: 0 }) };
      ui.menu({ anchor: target || anchor, items });
    };
    el.addEventListener('contextmenu', (e) => { e.preventDefault(); open(e.clientX, e.clientY); });
    el.addEventListener('keydown', (e) => {
      if (e.key === 'ContextMenu' || (e.key === 'F10' && e.shiftKey)) { e.preventDefault(); open(0, 0, e.currentTarget); }
    });
    let timer = null;
    const cancel = () => { if (timer !== null) { clearTimeout(timer); timer = null; } };
    // Input-gesture timer, not simulated behaviour: cleared on pointer up, move, cancel and leave.
    el.addEventListener('pointerdown', (e) => { if (e.pointerType === 'touch') { const x = e.clientX; const y = e.clientY; timer = setTimeout(() => { timer = null; open(x, y); }, Fam.config.longPressMs); } });
    ['pointerup', 'pointermove', 'pointercancel', 'pointerleave'].forEach((t) => el.addEventListener(t, cancel));
  };

  // ---- Toast -----------------------------------------------------------------------------------------------------
  const toasts = [];
  let activeToast = null;
  function showNextToast() {
    if (activeToast || !toasts.length) return;
    const t = toasts.shift();
    const host = Fam.shell.toastRoot();
    const el = h('div', { class: ['fam-toast', 'fam-toast--' + (t.tone || 'info')], role: 'status' },
      h('span', { class: 'fam-toast__text' }, t.text),
      t.action ? ui.button({ label: t.action.label, variant: 'text', onClick: () => { t.action.onClick(); dismiss(); } }) : null);
    host.append(el);
    const timer = t.durationMs === 0 ? null : Fam.clock.after(t.durationMs || Fam.config.toastMs, () => dismiss());
    function dismiss() {
      if (activeToast !== api) return;
      if (timer) timer.cancel();
      el.remove(); activeToast = null; showNextToast();
    }
    const api = { dismiss };
    activeToast = api;
    t.api = api;
  }
  ui.toast = function toast(o) {
    const sys = Fam.lib && Fam.lib.system && Fam.lib.system.snackbar;
    if (sys && sys.show) return sys.show(o);
    const rec = { text: o.text, action: o.action, tone: o.tone, durationMs: o.durationMs, api: null };
    const proxy = { dismiss() { if (rec.api) rec.api.dismiss(); else { const i = toasts.indexOf(rec); if (i >= 0) toasts.splice(i, 1); } } };
    toasts.push(rec);
    showNextToast();
    return proxy;
  };
  ui.resetOverlays = function resetOverlays() {
    ui.closeAll();
    toasts.length = 0;
    if (activeToast) { const t = activeToast; activeToast = null; Fam.clear(Fam.shell.toastRoot()); t.dismiss = () => {}; }
  };
}(window.Fam = window.Fam || {}));
