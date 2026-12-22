(function (Fam) {
  'use strict';
  /*
   * system-20: images in the chat (parity batch B, H-04, US-190, DEC-160). Exposes Fam.lib.system.images.
   * An image the user attaches becomes the text token `[Image #N]` in the message and a chip with a thumbnail in the composer; once sent, the bubble
   * shows a 56 dp thumbnail and the file name for every token whose image is known, and a tap opens the full-screen viewer (SC-69: pinch zoom, Back
   * closes). N counts per session and never repeats. There is no cap on the number or the size of images (DEC-150).
   *
   *   Store `ui.images.<sessionId>`: [{n, imageId, name, width, height, bytes, path, sent, removed, missing}]  (path = the upload on the computer)
   *   tokenOf(n) -> "[Image #n]"; numbersIn(text) -> number[] (document order, duplicates kept; pure)
   *   attach(sessionId, photo) -> {n, token}: records the image, never reuses a number (a removed one keeps its place)
   *   pending(sessionId, text) -> items not yet sent whose token is still in the text (the composer chips)
   *   remove(sessionId, n, text) -> the text without that token (the chip's x); markSent(sessionId, text): the images of the sent text are final
   *   tiles(sessionId, text) -> items of the sent message to draw: known, not missing, once per number, in order of appearance
   *   thumbSrc(item) -> an inline SVG data URI (the prototype has no real pixels); fileOf(sessionId, n) -> the file record SC-69 shows
   * A token without a known image, or with a missing file (`missing`), draws no tile; the text keeps the token.
   * Complexity: every function is O(text length + images of the session).
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const TOKEN_RE = /\[Image #(\d+)\]/g;
  const SEED_HUES = [212, 28, 150, 330, 52];
  const path = (sessionId) => 'ui.images.' + sessionId;
  const list = (sessionId) => Fam.store.get(path(sessionId)) || [];

  const tokenOf = (n) => '[Image #' + n + ']';
  function numbersIn(text) {
    const out = [];
    const re = new RegExp(TOKEN_RE.source, 'g');
    let m = re.exec(String(text === undefined || text === null ? '' : text));
    while (m) { out.push(Number(m[1])); m = re.exec(m.input); }
    return out;
  }

  function attach(sessionId, photo) {
    const items = list(sessionId);
    const n = items.reduce((max, i) => Math.max(max, i.n), 0) + 1;
    Fam.store.set(path(sessionId), items.concat([{
      n, imageId: photo.id || Fam.id('img'), name: photo.name, width: photo.width || 0, height: photo.height || 0, bytes: photo.bytes || 0,
      path: photo.path || '', sent: false, removed: false, missing: false,
    }]));
    return { n, token: tokenOf(n) };
  }

  function pending(sessionId, text) {
    const used = new Set(numbersIn(text));
    return list(sessionId).filter((i) => !i.sent && !i.removed && used.has(i.n));
  }

  function remove(sessionId, n, text) {
    Fam.store.set(path(sessionId), list(sessionId).map((i) => (i.n === n ? Object.assign({}, i, { removed: true }) : i)));
    const token = tokenOf(n);
    return String(text).split(token).join('').replace(/ {2,}/g, ' ').replace(/^ +| +$/gm, '');
  }

  function markSent(sessionId, text) {
    const used = new Set(numbersIn(text));
    Fam.store.set(path(sessionId), list(sessionId).map((i) => (i.sent || i.removed ? i : Object.assign({}, i, used.has(i.n) ? { sent: true } : { removed: true }))));
  }

  function tiles(sessionId, text) {
    const by = new Map(list(sessionId).filter((i) => !i.removed && !i.missing).map((i) => [i.n, i]));
    const seen = new Set();
    return numbersIn(text).filter((n) => by.has(n) && !seen.has(n) && seen.add(n)).map((n) => by.get(n));
  }

  const hueOf = (item) => SEED_HUES[(item.n + item.name.length) % SEED_HUES.length];
  function thumbSrc(item) {
    const hue = hueOf(item);
    const svg = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 56 56"><rect width="56" height="56" fill="hsl(' + hue + ',55%,72%)"/><circle cx="18" cy="20" r="7" fill="hsl(' + hue + ',60%,92%)"/><path d="M0 48 L20 30 L34 42 L44 34 L56 46 V56 H0Z" fill="hsl(' + hue + ',50%,42%)"/></svg>';
    return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
  }

  function fileOf(sessionId, n) {
    const item = list(sessionId).find((i) => i.n === n);
    if (!item || item.removed || item.missing) return null;
    return {
      ownerId: 'chat:' + sessionId, projectId: null, name: item.name, path: item.path || item.name, relPath: item.name, type: 'file', size: item.bytes || 1,
      mtime: Fam.clock.now(), family: 'image', detect: 'Raster image (PNG)', meta: { width: item.width, height: item.height }, content: [137, 80, 78, 71, 13, 10, 26, 10],
    };
  }

  const DEMO_PHOTOS = Object.freeze([
    { id: 'ph1', name: 'Screenshot_2026-12-21-09-12.png', bytes: 412 * 1024, width: 1080, height: 2400 },
    { id: 'ph2', name: 'IMG_0042.jpg', bytes: 3.1 * 1024 * 1024, width: 4032, height: 3024 },
    { id: 'ph3', name: 'whiteboard_scan.png', bytes: 24 * 1024 * 1024, width: 8000, height: 6000 },
  ]);

  Fam.lib.system.images = { tokenOf, numbersIn, attach, pending, remove, markSent, tiles, thumbSrc, fileOf, DEMO_PHOTOS };

  // Demo: the sent message of session s07 shows two images and a third whose file is gone on the computer (no tile, token kept).
  Fam.data.extend('ui.images.s07', [
    { n: 1, imageId: 'ph1', name: 'Screenshot_2026-12-21-09-12.png', width: 1080, height: 2400, bytes: 412 * 1024, path: '/home/dev/.cache/familiar/uploads/Screenshot_2026-12-21-09-12.png', sent: true, removed: false, missing: false },
    { n: 2, imageId: 'ph2', name: 'IMG_0042.jpg', width: 4032, height: 3024, bytes: 3.1 * 1024 * 1024, path: '/home/dev/.cache/familiar/uploads/IMG_0042.jpg', sent: true, removed: false, missing: false },
    { n: 3, imageId: 'ph-gone', name: 'old-mockup.png', width: 800, height: 600, bytes: 90 * 1024, path: '/home/dev/.cache/familiar/uploads/old-mockup.png', sent: true, removed: false, missing: true },
  ]);
  Fam.data.extend('transcripts.s07', (items) => (items || []).concat([
    { id: 'e-im-1', type: 'user', ts: Fam.data.base - 4 * 60000, send: 'sent', text: 'The parser output must look like [Image #1] and not like [Image #2]. Ignore [Image #3].' },
  ]));
}(window.Fam = window.Fam || {}));
