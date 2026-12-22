(function (Fam) {
  'use strict';
  // files-13 (owner b14-preview): simulated phone storage, the folders the system file picker SC-79 shows. Fake data
  // only. Files saved through the picker are kept in the store (cleared by the app reset). Exposes Fam.lib.files.phone.
  const STORE_PATH = 'ui.phoneStorage.saved';
  const FOLDERS = Object.freeze(['Downloads', 'Documents', 'Pictures']);
  const MAX_NAME_BYTES = 255;
  const FORBIDDEN_NAME = /[/\u0000]/;
  const BYTES_PER_KIB = 1024;

  const seed = (folder, name, sizeBytes, modifiedAt, mime) => Object.freeze({
    folder, name, sizeBytes, mime, modifiedTs: Date.parse(modifiedAt),
  });

  const SEED = Object.freeze([
    seed('Downloads', 'ssh_config', 412, '2026-12-19T20:15:00+07:00', 'text/plain'),
    seed('Downloads', 'report-q4.pdf', 312 * BYTES_PER_KIB, '2026-12-17T09:30:00+07:00', 'application/pdf'),
    seed('Downloads', 'notes.txt', 12, '2026-12-10T18:02:00+07:00', 'text/plain'),
    seed('Documents', 'todo.md', 21, '2026-12-20T07:45:00+07:00', 'text/markdown'),
    seed('Pictures', 'screenshot-2026-12-20.png', 840 * BYTES_PER_KIB, '2026-12-20T22:10:00+07:00', 'image/png'),
  ]);

  const encoder = new TextEncoder();
  const byteLength = (text) => encoder.encode(text).length;
  const byName = (a, b) => a.name.localeCompare(b.name, undefined, { sensitivity: 'base', numeric: true });

  const all = () => SEED.concat(Fam.store.get(STORE_PATH) || []);

  // Files of one folder, sorted by name. O(n log n) for n files.
  function list(folder) {
    return all().filter((f) => f.folder === folder).sort(byName);
  }

  const find = (folder, name) => all().find((f) => f.folder === folder && f.name === name) || null;

  // "report.final.pdf" -> ["report.final", ".pdf"]; a leading dot belongs to the stem (".env" -> [".env", ""]).
  function splitExtension(name) {
    const i = name.lastIndexOf('.');
    return i <= 0 ? [name, ''] : [name.slice(0, i), name.slice(i)];
  }

  // The system picker never overwrites: a taken name becomes "name (1).ext", then "(2)". O(k) lookups for k clashes.
  function uniqueName(folder, name) {
    if (!find(folder, name)) return name;
    const [stem, ext] = splitExtension(name);
    let n = 1;
    while (find(folder, stem + ' (' + n + ')' + ext)) n += 1;
    return stem + ' (' + n + ')' + ext;
  }

  // An error sentence for an unusable file name, or null when the name is fine.
  function validateName(name) {
    if (!name || !name.trim()) return 'Enter a file name.';
    if (name === '.' || name === '..') return 'This name is not allowed.';
    if (FORBIDDEN_NAME.test(name)) return 'A file name cannot contain a slash.';
    if (byteLength(name) > MAX_NAME_BYTES) return 'This name is too long.';
    return null;
  }

  // Adds a file to a folder under the exact name given (run uniqueName first to avoid a clash). Returns the entry.
  function save(folder, file) {
    const entry = Object.freeze({
      folder, name: file.name, sizeBytes: file.sizeBytes, mime: file.mime || 'application/octet-stream', modifiedTs: Fam.clock.now(),
    });
    Fam.store.append(STORE_PATH, entry);
    return entry;
  }

  Fam.lib.files = Fam.lib.files || {};
  Fam.lib.files.phone = Object.freeze({ FOLDERS, list, find, uniqueName, validateName, save, splitExtension, MAX_NAME_BYTES });
}(window.Fam = window.Fam || {}));
