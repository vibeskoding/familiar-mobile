(function (Fam) {
  'use strict';
  // SC-72 Attach a photo or screenshot: a simulated photo picker with 3 fake images. Tapping a photo attaches it and closes
  // the sheet; a photo over the 20 MiB cap (P-14) is shown disabled and muted. Resolves {path} (inside Familiar's cache
  // folder on the computer, never the project folder, US-103) to the composer, which adds it as an attachment chip.
  const h = Fam.h;
  const KIB = 1024;
  const MIB = KIB * KIB;
  const UPLOAD_CAP_BYTES = 20 * MIB;
  const UPLOAD_DIR = '/home/dev/.cache/familiar/uploads/';
  const UPLOAD_NOTE = 'Uploaded to Familiar\u2019s cache folder on your computer, never into the project folder.';
  const PHOTOS = [
    { id: 'ph1', name: 'Screenshot_2026-12-21-09-12.png', bytes: 412 * KIB, width: 1080, height: 2400 },
    { id: 'ph2', name: 'IMG_0042.jpg', bytes: 3.1 * MIB, width: 4032, height: 3024 },
    { id: 'ph3', name: 'whiteboard_scan.png', bytes: 24 * MIB, width: 8000, height: 6000 },
  ];

  const tooLarge = (photo) => photo.bytes > UPLOAD_CAP_BYTES;
  const sizeText = (photo) => Fam.format.bytes(Math.round(photo.bytes));

  function rowOf(photo, onPick) {
    const large = tooLarge(photo);
    const detail = photo.width + ' × ' + photo.height + ' · ' + sizeText(photo) + (large ? ' · too large, limit ' + Fam.format.bytes(UPLOAD_CAP_BYTES) : '');
    return h('li', null, h('button', {
      class: 'sc72-row', type: 'button', disabled: large, on: { click: () => onPick(photo) },
      aria: { label: photo.name + ', ' + detail },
    }, h('span', { class: 'sc72-thumb', 'aria-hidden': 'true' }, Fam.icons.file(photo.name, { size: 16 })),
    h('span', { class: 'sc72-text' }, h('span', { class: 'sc72-name' }, photo.name), h('span', { class: 'sc72-detail' }, detail))));
  }

  Fam.registerScreen('SC-72', {
    title: 'Attach a photo',
    module: 'chat',
    kind: 'sheet',
    presentation: { compact: 'bottom-sheet', medium: 'dialog', expanded: 'dialog', large: 'dialog' },
    size: 'md',
    render(ctx) {
      const host = h('div', { class: 'sc72-picker' });
      const note = h('p', { class: 'sc72-note' }, UPLOAD_NOTE);
      ctx.body.append(host, note);

      function showPhotos() {
        Fam.clear(host);
        host.append(h('ul', { class: 'sc72-list', 'aria-label': 'Photos' }, PHOTOS.map((p) => rowOf(p, (photo) => ctx.close({ path: UPLOAD_DIR + photo.name })))));
      }

      function showState(kind) {
        Fam.clear(host);
        if (kind === 'loading') host.append(Fam.ui.skeleton({ rows: 3 }));
        else if (kind === 'empty') host.append(Fam.ui.emptyState({ icon: 'file-media', title: 'No photos found', text: 'Take a screenshot or photo, then come back.' }));
        else host.append(Fam.ui.emptyState({
          icon: 'error', title: 'Could not open your photos',
          text: 'Allow photo access for Familiar in system settings, then try again.', actions: [{ label: 'Try again', onClick: render }],
        }));
      }

      function render() {
        const forced = Fam.lib.chat.composer.forcedState();
        if (['loading', 'empty', 'error'].includes(forced)) showState(forced);
        else showPhotos();
      }

      ctx.subscribe('ui.forceState', render);
      render();
    },
  });
}(window.Fam = window.Fam || {}));
