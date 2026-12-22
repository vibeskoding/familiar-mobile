(function (Fam) {
  'use strict';
  /*
   * system-20: images in the chat (parity batch B, H-04, US-190, DEC-160; aligned with familiar-vscode's message-images rules on 2026-12-22).
   * Exposes Fam.lib.system.images.
   * A message with pictures is ONE user record (content: image blocks first, then the text). The text holds `[Image #N]` tokens, and the app appends one trailing
   * line per picture, `@path` or `@"path with space"`. Pictures are numbered from 1 in the message: the image blocks first (`entry.images`, the blocks'
   * names and sizes), else the trailing `@path` lines in order. Token N is picture N. The transcript is never changed: only the bubble drops the trailing image
   * `@path` lines and the `<pasted_content ...>` wrapper lines. There is no cap on the number or the size of images (DEC-150).
   *
   *   Composer (store `ui.images.<sessionId>`: [{n, name, width, height, bytes, path, removed}], numbered from 1 in the draft, never reused inside it):
   *     tokenOf(n); numbersIn(text) -> number[] (document order, duplicates kept); attach(sessionId, photo) -> {n, token}
   *     pending(sessionId, text) -> the chips: images whose token is still in the text; remove(sessionId, n, text) -> the text without that token
   *     compose(sessionId, text) -> the text to send: tokens renumbered 1.. in order of first appearance, then one trailing line per picture; empties the draft list
   *   Bubble (pure):
   *     parse(entry) -> {text, pictures: [{n, name, path, width, height, bytes, missing}]}  `text` without the trailing image `@path` lines and the
   *       `<pasted_content ...>` / `</pasted_content>` lines; pictures from the blocks, else from the lines; a path seen at attach time gives name and size
   *     tiles(entry) -> the pictures to draw: referenced by a token (or all when the text has none), not missing, once each, in order
   *     fileOf(sessionId, entryId, n) -> the file record SC-69 shows; thumbSrc(item) -> an inline SVG data URI (the prototype has no real pixels)
   * Registry `ui.imageFiles` ({path: {name, width, height, bytes, missing}}) remembers every attached picture by its upload path.
   * Complexity: every function is O(text length + pictures).
   */
  Fam.lib = Fam.lib || {};
  Fam.lib.system = Fam.lib.system || {};

  const TOKEN_RE = /\[Image #(\d+)\]/g;
  const IMAGE_EXT_RE = /\.(png|jpe?g|gif|webp|bmp|heic|heif|avif|tiff?|svg|ico)$/i;
  const PATH_LINE_RE = /^@(?:"([^"\n]+)"|(\S+))$/;
  const WRAPPER_RE = /^<\/?pasted_content(?:\s[^>]*)?>$/;
  const SEED_HUES = [212, 28, 150, 330, 52];
  const path = (sessionId) => 'ui.images.' + sessionId;
  const list = (sessionId) => Fam.store.get(path(sessionId)) || [];
  const files = () => Fam.store.get('ui.imageFiles') || {};
  const lineOf = (p) => Fam.lib.chat.composer.mentionToken(p, '');

  const tokenOf = (n) => '[Image #' + n + ']';
  function numbersIn(text) {
    const out = [];
    const src = String(text === undefined || text === null ? '' : text);
    const re = new RegExp(TOKEN_RE.source, 'g');
    let m = re.exec(src);
    while (m) { out.push(Number(m[1])); m = re.exec(src); }
    return out;
  }

  function attach(sessionId, photo) {
    const items = list(sessionId);
    const n = items.reduce((max, i) => Math.max(max, i.n), 0) + 1;
    const record = { name: photo.name, width: photo.width || 0, height: photo.height || 0, bytes: photo.bytes || 0, path: photo.path || photo.name, removed: false };
    Fam.store.set(path(sessionId), items.concat([Object.assign({ n }, record)]));
    Fam.store.patch('ui.imageFiles', { [record.path]: { name: record.name, width: record.width, height: record.height, bytes: record.bytes, missing: false } });
    return { n, token: tokenOf(n) };
  }

  function pending(sessionId, text) {
    const used = new Set(numbersIn(text));
    return list(sessionId).filter((i) => !i.removed && used.has(i.n));
  }

  function remove(sessionId, n, text) {
    Fam.store.set(path(sessionId), list(sessionId).map((i) => (i.n === n ? Object.assign({}, i, { removed: true }) : i)));
    return String(text).split(tokenOf(n)).join('').replace(/ {2,}/g, ' ').replace(/^ +| +$/gm, '');
  }

  function compose(sessionId, text) {
    const items = pending(sessionId, text);
    const order = [];
    numbersIn(text).forEach((n) => { if (items.some((i) => i.n === n) && order.indexOf(n) < 0) order.push(n); });
    const renumber = new Map(order.map((n, i) => [n, i + 1]));
    const body = String(text).replace(new RegExp(TOKEN_RE.source, 'g'), (all, n) => (renumber.has(Number(n)) ? tokenOf(renumber.get(Number(n))) : all));
    Fam.store.set(path(sessionId), []);
    const lines = order.map((n) => lineOf(items.find((i) => i.n === n).path));
    return [body].concat(lines).join('\n');
  }

  function parse(entry) {
    const src = String(entry.text === undefined || entry.text === null ? '' : entry.text).split('\n');
    const paths = [];
    while (src.length) {
      const m = PATH_LINE_RE.exec(src[src.length - 1].trim());
      if (!m || !IMAGE_EXT_RE.test(m[1] || m[2])) break;
      paths.unshift(m[1] || m[2]);
      src.pop();
    }
    const known = files();
    const blocks = Array.isArray(entry.images) ? entry.images : [];
    const pictures = (blocks.length ? blocks : paths.map((p) => ({ path: p }))).map((b, i) => {
      const seen = known[b.path || paths[i]] || {};
      const p = b.path || paths[i] || '';
      return { n: i + 1, path: p, name: b.name || seen.name || (p ? Fam.path.basename(p) : 'Image ' + (i + 1)), width: b.width || seen.width || 0, height: b.height || seen.height || 0, bytes: b.bytes || seen.bytes || 0, missing: Boolean(b.missing || seen.missing) };
    });
    return { text: src.filter((l) => !WRAPPER_RE.test(l.trim())).join('\n').replace(/\s+$/, ''), pictures };
  }

  function tiles(entry) {
    const parsed = parse(entry);
    const used = numbersIn(parsed.text);
    const seen = new Set();
    const wanted = used.length ? used : parsed.pictures.map((p) => p.n);
    return wanted.filter((n) => !seen.has(n) && seen.add(n)).map((n) => parsed.pictures[n - 1]).filter((p) => p && !p.missing);
  }

  const hueOf = (item) => SEED_HUES[(item.n + String(item.name).length) % SEED_HUES.length];
  function thumbSrc(item) {
    const hue = hueOf(item);
    const svg = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 56 56"><rect width="56" height="56" fill="hsl(' + hue + ',55%,72%)"/><circle cx="18" cy="20" r="7" fill="hsl(' + hue + ',60%,92%)"/><path d="M0 48 L20 30 L34 42 L44 34 L56 46 V56 H0Z" fill="hsl(' + hue + ',50%,42%)"/></svg>';
    return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
  }

  function fileOf(sessionId, entryId, n) {
    const entry = (Fam.store.get('transcripts.' + sessionId) || []).find((e) => e.id === entryId);
    const picture = entry ? parse(entry).pictures[n - 1] : null;
    if (!picture || picture.missing) return null;
    return {
      ownerId: 'chat:' + sessionId, projectId: null, name: picture.name, path: picture.path || picture.name, relPath: picture.name, type: 'file', size: picture.bytes || 1,
      mtime: Fam.clock.now(), family: 'image', detect: 'Raster image (PNG)', meta: { width: picture.width, height: picture.height }, content: [137, 80, 78, 71, 13, 10, 26, 10],
    };
  }

  const DEMO_PHOTOS = Object.freeze([
    { id: 'ph1', name: 'Screenshot_2026-12-21-09-12.png', bytes: 412 * 1024, width: 1080, height: 2400 },
    { id: 'ph2', name: 'IMG_0042.jpg', bytes: 3.1 * 1024 * 1024, width: 4032, height: 3024 },
    { id: 'ph3', name: 'whiteboard_scan.png', bytes: 24 * 1024 * 1024, width: 8000, height: 6000 },
  ]);

  Fam.lib.system.images = { tokenOf, numbersIn, attach, pending, remove, compose, parse, tiles, thumbSrc, fileOf, DEMO_PHOTOS };

  // Demo (session s07): ONE user record, image blocks first; #3 is missing on the computer (no tile, token kept); the trailing @path lines and the
  // pasted-content wrapper are dropped from the bubble. A meta record "[Image: source: ...]" follows and is not drawn.
  Fam.data.extend('transcripts.s07', (items) => (items || []).concat([
    { id: 'e-im-1', type: 'user', ts: Fam.data.base - 4 * 60000, send: 'sent',
      images: [{ name: 'Screenshot_2026-12-21-09-12.png', width: 1080, height: 2400, bytes: 412 * 1024 }, { name: 'IMG_0042.jpg', width: 4032, height: 3024, bytes: 3.1 * 1024 * 1024 }, { name: 'old mockup.png', width: 800, height: 600, bytes: 90 * 1024, missing: true }],
      text: 'The parser output must look like [Image #1] and not like [Image #2]. Ignore [Image #3].\n<pasted_content id="1">\nexpected: 3 modules\n</pasted_content>\n@/home/dev/.cache/familiar/uploads/Screenshot_2026-12-21-09-12.png\n@/home/dev/.cache/familiar/uploads/IMG_0042.jpg\n@"/home/dev/.cache/familiar/uploads/old mockup.png"' },
    { id: 'e-im-2', type: 'user', ts: Fam.data.base - 4 * 60000, isMeta: true, text: '[Image: source: /home/dev/Pictures/terminal-paste.png]' },
  ]));
}(window.Fam = window.Fam || {}));
