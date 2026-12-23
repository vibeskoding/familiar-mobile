/*
 * files-19: black out parts of a picture before it is attached to a problem report (SPEC SC-81 "Attachments"). The picture
 * is decoded, drawn and encoded again as PNG, which drops its metadata (the location included). A box is painted into the
 * pixels, not kept as a layer, and the file the user chose is never changed.
 *
 *   Fam.lib.files.blackout.open(blob) -> Promise<Blob|null>   null when cancelled; rejects when the file is not a picture
 *
 * Pointer: drag a box. Keyboard, on the picture: Enter adds a box, arrows move it, Shift+arrows resize it, Delete removes it.
 * Time O(pixels + boxes) a repaint, space O(pixels + changes x boxes).
 */
(function (Fam) {
  'use strict';
  const h = Fam.h;
  Fam.lib.files = Fam.lib.files || {};

  const STEP_SHARE = 0.02;
  const NEW_BOX_WIDTH_SHARE = 0.3;
  const NEW_BOX_HEIGHT_SHARE = 0.08;
  const MIN_DRAG_PX = 4;
  const OUTLINE_SHARE = 0.005;
  const ALWAYS_DIALOG = Object.freeze({ compact: 'dialog', medium: 'dialog', expanded: 'dialog', large: 'dialog' });
  const ARROWS = Object.freeze({ ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] });
  const HELP = 'Drag to draw a box. With a keyboard: Enter adds a box, arrows move it, Shift and arrows resize it, Delete removes it.';

  const boxCount = (n) => (n === 1 ? '1 box' : (n || 'no') + ' boxes');
  const clamp = (value, low, high) => Math.min(high, Math.max(low, value));

  function paint(context, bitmap, boxes) {
    context.drawImage(bitmap, 0, 0);
    context.fillStyle = 'black';
    boxes.forEach((b) => context.fillRect(b.x, b.y, b.w, b.h));
  }

  const encode = (canvas) => new Promise((resolve, reject) => canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('could not encode'))), 'image/png'));

  function editor(bitmap) {
    const canvas = h('canvas', {
      class: 'fam-blackout__canvas', width: bitmap.width, height: bitmap.height, tabindex: '0', role: 'application',
      'data-autofocus': '', aria: { label: 'Picture, no boxes. ' + HELP },
    });
    const context = canvas.getContext('2d');
    const history = [[]];
    let selected = -1;
    let drag = null;

    const boxes = () => history[history.length - 1];
    const step = () => Math.max(1, Math.round(bitmap.width * STEP_SHARE));

    function show(live) {
      const list = live ? boxes().concat([live]) : boxes();
      paint(context, bitmap, list);
      const box = list[selected];
      if (box && !live) {
        context.strokeStyle = 'white';
        context.lineWidth = Math.max(1, Math.round(bitmap.width * OUTLINE_SHARE));
        context.strokeRect(box.x, box.y, box.w, box.h);
      }
      canvas.dataset.boxes = String(boxes().length);
      canvas.setAttribute('aria-label', 'Picture, ' + boxCount(boxes().length) + '. ' + HELP);
    }

    function commit(next, note) {
      history.push(next);
      selected = Math.min(selected, next.length - 1);
      show();
      Fam.a11y.announce(note, 'polite');
    }

    function fit(box) {
      const w = clamp(Math.round(box.w), 1, bitmap.width);
      const hh = clamp(Math.round(box.h), 1, bitmap.height);
      return { x: clamp(Math.round(box.x), 0, bitmap.width - w), y: clamp(Math.round(box.y), 0, bitmap.height - hh), w, h: hh };
    }

    function add(box) {
      selected = boxes().length;
      commit(boxes().concat([fit(box)]), 'Box added');
    }

    const addCentred = () => {
      const w = bitmap.width * NEW_BOX_WIDTH_SHARE;
      const hh = bitmap.height * NEW_BOX_HEIGHT_SHARE;
      add({ x: (bitmap.width - w) / 2, y: (bitmap.height - hh) / 2, w, h: hh });
    };

    function remove() {
      if (selected < 0) return;
      const next = boxes().filter((b, i) => i !== selected);
      selected = next.length - 1;
      commit(next, 'Box removed');
    }

    function undo() {
      if (history.length < 2) return;
      history.pop();
      selected = boxes().length - 1;
      show();
      Fam.a11y.announce('Undone', 'polite');
    }

    function nudge(dx, dy, resize) {
      const box = boxes()[selected];
      if (!box) return;
      const d = step();
      const moved = resize ? { x: box.x, y: box.y, w: box.w + dx * d, h: box.h + dy * d } : { x: box.x + dx * d, y: box.y + dy * d, w: box.w, h: box.h };
      commit(boxes().map((b, i) => (i === selected ? fit(moved) : b)), resize ? 'Box resized' : 'Box moved');
    }

    function onKey(e) {
      if (ARROWS[e.key]) { e.preventDefault(); nudge(ARROWS[e.key][0], ARROWS[e.key][1], e.shiftKey); return; }
      if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); addCentred(); return; }
      if (e.key === 'Delete' || e.key === 'Backspace') { e.preventDefault(); remove(); return; }
      if ((e.ctrlKey || e.metaKey) && e.key === 'z') { e.preventDefault(); undo(); }
    }

    function pointOf(e) {
      const rect = canvas.getBoundingClientRect();
      return {
        x: clamp((e.clientX - rect.left) * (bitmap.width / rect.width), 0, bitmap.width),
        y: clamp((e.clientY - rect.top) * (bitmap.height / rect.height), 0, bitmap.height),
      };
    }
    const between = (a, b) => ({ x: Math.min(a.x, b.x), y: Math.min(a.y, b.y), w: Math.abs(a.x - b.x), h: Math.abs(a.y - b.y) });

    canvas.addEventListener('keydown', onKey);
    canvas.addEventListener('pointerdown', (e) => { drag = pointOf(e); canvas.setPointerCapture(e.pointerId); });
    canvas.addEventListener('pointermove', (e) => { if (drag) show(fit(between(drag, pointOf(e)))); });
    canvas.addEventListener('pointerup', (e) => {
      if (!drag) return;
      const box = between(drag, pointOf(e));
      drag = null;
      if (box.w >= MIN_DRAG_PX && box.h >= MIN_DRAG_PX) add(box); else show();
    });
    canvas.addEventListener('pointercancel', () => { drag = null; show(); });
    show();

    const el = h('div', { class: 'fam-blackout' },
      h('p', { class: 'fam-blackout__help' }, HELP),
      h('div', { class: 'fam-blackout__tools' },
        Fam.ui.button({ label: 'Add box', icon: 'add', variant: 'tonal', onClick: addCentred }),
        Fam.ui.button({ label: 'Undo', icon: 'discard', variant: 'text', onClick: undo })),
      canvas);
    // The export holds the boxes and no selection outline.
    const flatten = () => { paint(context, bitmap, boxes()); return encode(canvas); };
    return { el, flatten };
  }

  function open(blob) {
    return createImageBitmap(blob).then((bitmap) => {
      const view = editor(bitmap);
      const sheet = Fam.ui.sheet({
        title: 'Black out', body: view.el, presentation: ALWAYS_DIALOG, size: 'lg',
        actions: [{ label: 'Cancel', variant: 'text', result: null }, { label: 'Done', variant: 'filled', result: 'done' }],
      });
      return sheet.closed
        .then((result) => (result === 'done' ? view.flatten() : null))
        .finally(() => bitmap.close());
    });
  }

  Fam.lib.files.blackout = Object.freeze({ open });
}(window.Fam = window.Fam || {}));
