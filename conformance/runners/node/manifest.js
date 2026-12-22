'use strict';
// SHA-256 manifest of the corpus files (cases/ and fixtures/), so a consumer (familiar-vscode) can verify its pinned copy.
//   node manifest.js build  <corpus-root>   writes <corpus-root>/MANIFEST.json
//   node manifest.js verify <corpus-root>   exits 1 on a changed, missing or unlisted file
// Files are hashed as raw bytes (see .gitattributes: the corpus is never newline-converted).
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const { MAX_FILE_BYTES } = require('./corpus');

const MANIFEST = 'MANIFEST.json';
const COVERED_DIRS = ['cases', 'fixtures'];
const MANIFEST_SCHEMA = 1;

const sha256 = (bytes) => crypto.createHash('sha256').update(bytes).digest('hex');

/** POSIX-style relative paths of every regular file below the covered directories, sorted. O(files log files). */
function listCovered(root) {
  const found = [];
  const walk = (rel) => {
    for (const entry of fs.readdirSync(path.join(root, rel), { withFileTypes: true })) {
      const child = `${rel}/${entry.name}`;
      if (entry.isDirectory()) walk(child);
      else if (entry.isFile()) found.push(child);
      else throw new Error(`not a regular file: ${child}`);
    }
  };
  for (const dir of COVERED_DIRS) if (fs.existsSync(path.join(root, dir))) walk(dir);
  return found.sort();
}

function hashFile(root, rel) {
  const full = path.join(root, rel);
  if (fs.statSync(full).size > MAX_FILE_BYTES) throw new Error(`over ${MAX_FILE_BYTES} bytes: ${rel}`);
  return sha256(fs.readFileSync(full));
}

/** One digest over the sorted `<sha256>  <path>` lines (the format of sha256sum), so one value pins the whole corpus. */
const corpusDigest = (files) => sha256(files.map((f) => `${f.sha256}  ${f.path}\n`).join(''));

function buildManifest(root) {
  const files = listCovered(root).map((rel) => ({ path: rel, sha256: hashFile(root, rel) }));
  return { schema: MANIFEST_SCHEMA, algorithm: 'sha256', files, corpusSha256: corpusDigest(files) };
}

/** Differences between the manifest on disk and the files: `changed`, `missing` (listed, absent) and `unlisted` paths. */
function verifyManifest(root) {
  const manifest = JSON.parse(fs.readFileSync(path.join(root, MANIFEST), 'utf8'));
  if (manifest.schema !== MANIFEST_SCHEMA || manifest.algorithm !== 'sha256' || !Array.isArray(manifest.files)) throw new Error('unsupported manifest');
  const listedPaths = manifest.files.map((f) => f.path);
  if (new Set(listedPaths).size !== listedPaths.length) throw new Error('unsupported manifest: a path is listed twice');
  const present = new Set(listCovered(root));
  const listed = new Set(listedPaths);
  const changed = [];
  const missing = [];
  for (const f of manifest.files) {
    if (!present.has(f.path)) missing.push(f.path);
    else if (hashFile(root, f.path) !== f.sha256) changed.push(f.path);
  }
  const unlisted = [...present].filter((p) => !listed.has(p));
  const digestOk = corpusDigest(manifest.files) === manifest.corpusSha256;
  return { changed, missing, unlisted, digestOk, ok: !changed.length && !missing.length && !unlisted.length && digestOk };
}

function main(argv) {
  const [command, rootArg] = argv;
  if (!['build', 'verify'].includes(command) || !rootArg) {
    process.stderr.write('usage: manifest.js build|verify <corpus-root>\n');
    return 2;
  }
  const root = path.resolve(rootArg);
  if (command === 'build') {
    const manifest = buildManifest(root);
    fs.writeFileSync(path.join(root, MANIFEST), `${JSON.stringify(manifest, null, 2)}\n`);
    process.stdout.write(`${manifest.files.length} files, corpusSha256 ${manifest.corpusSha256}\n`);
    return 0;
  }
  const result = verifyManifest(root);
  process.stdout.write(`${JSON.stringify(result)}\n`);
  return result.ok ? 0 : 1;
}

if (require.main === module) process.exitCode = main(process.argv.slice(2));

module.exports = { MANIFEST, buildManifest, verifyManifest, listCovered, corpusDigest, sha256 };
