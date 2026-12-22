'use strict';
// Loads and validates the conformance corpus (format: conformance/FORMAT.md). Pure file reading, no dependency.
// Cost: O(total bytes of the cases and fixtures read); every file is capped at MAX_FILE_BYTES.
const fs = require('fs');
const path = require('path');

const SCHEMA_VERSION = 1;
const MAX_FILE_BYTES = 1024 * 1024;
const CASE_ID = /^[a-z0-9][a-z0-9-]*$/;
const FUNCTION_NAME = /^[A-Za-z][A-Za-z0-9]*$/;
const ERROR_CODES = new Set(['invalid-json', 'not-array', 'name-starts-with-dash', 'invalid-session-id']);
const DIRECTIVES = new Set(['$file', '$json']);

class CorpusError extends Error {}

/** `rel` resolved below `root`; rejects absolute paths, `..` escapes, non-files and files over the cap. */
function fixturePath(root, rel) {
  if (typeof rel !== 'string' || !rel || rel.includes('\0') || path.isAbsolute(rel)) throw new CorpusError(`bad fixture path: ${JSON.stringify(rel)}`);
  const full = path.resolve(root, rel);
  const inside = path.relative(root, full);
  if (inside === '' || inside === '..' || inside.startsWith(`..${path.sep}`) || path.isAbsolute(inside)) throw new CorpusError(`fixture path leaves the corpus: ${rel}`);
  const stat = fs.statSync(full, { throwIfNoEntry: false });
  if (!stat || !stat.isFile()) throw new CorpusError(`fixture is not a file: ${rel}`);
  if (stat.size > MAX_FILE_BYTES) throw new CorpusError(`fixture over ${MAX_FILE_BYTES} bytes: ${rel}`);
  return full;
}

/** Replaces `{"$file": p}` by the UTF-8 text of p and `{"$json": p}` by its parsed JSON, anywhere in `value`. */
function resolveDirectives(root, value) {
  if (Array.isArray(value)) return value.map((v) => resolveDirectives(root, v));
  if (value === null || typeof value !== 'object') return value;
  const keys = Object.keys(value);
  const reserved = keys.filter((k) => k.startsWith('$'));
  if (reserved.length === 0) return Object.fromEntries(keys.map((k) => [k, resolveDirectives(root, value[k])]));
  if (keys.length !== 1 || !DIRECTIVES.has(reserved[0])) throw new CorpusError(`unknown or mixed directive: ${keys.join(',')}`);
  const text = fs.readFileSync(fixturePath(root, value[reserved[0]]), 'utf8');
  return reserved[0] === '$file' ? text : JSON.parse(text);
}

function validateCase(fn, c, seen) {
  const where = `${fn}/${c && c.id}`;
  if (!c || typeof c.id !== 'string' || !CASE_ID.test(c.id)) throw new CorpusError(`${where}: bad id`);
  if (seen.has(c.id)) throw new CorpusError(`${where}: duplicate id`);
  seen.add(c.id);
  if (!Array.isArray(c.input)) throw new CorpusError(`${where}: input must be an array`);
  const kinds = ['ok', 'error'].filter((k) => c.expect && Object.hasOwn(c.expect, k));
  if (kinds.length !== 1 || Object.keys(c.expect).length !== 1) throw new CorpusError(`${where}: expect needs exactly one of ok, error`);
  if (kinds[0] === 'error' && !ERROR_CODES.has(c.expect.error)) throw new CorpusError(`${where}: unknown error code ${c.expect.error}`);
}

/** Loads one `cases/<function>.json` file into a suite with resolved inputs and expectations. */
function loadSuite(root, file) {
  const full = fixturePath(root, file);
  const doc = JSON.parse(fs.readFileSync(full, 'utf8'));
  if (doc.schema !== SCHEMA_VERSION) throw new CorpusError(`${file}: schema ${doc.schema}, want ${SCHEMA_VERSION}`);
  if (typeof doc.function !== 'string' || !FUNCTION_NAME.test(doc.function)) throw new CorpusError(`${file}: bad function name`);
  if (path.basename(file, '.json') !== doc.function) throw new CorpusError(`${file}: file name must equal the function name`);
  if (!Array.isArray(doc.cases) || doc.cases.length === 0) throw new CorpusError(`${file}: no cases`);
  const seen = new Set();
  const cases = doc.cases.map((c) => {
    validateCase(doc.function, c, seen);
    return { id: c.id, description: c.description || '', input: resolveDirectives(root, c.input), expect: resolveDirectives(root, c.expect) };
  });
  return { function: doc.function, description: doc.description || '', cases };
}

/** Every suite of `<root>/cases/`, sorted by function name. */
function loadCorpus(root) {
  const dir = path.join(root, 'cases');
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  const folder = entries.find((e) => e.isDirectory());
  if (folder) throw new CorpusError(`cases/${folder.name} is a subfolder; suites are files directly in cases/`);
  return entries.map((e) => e.name).filter((f) => f.endsWith('.json')).sort().map((f) => loadSuite(root, `cases/${f}`));
}

module.exports = { CorpusError, ERROR_CODES, SCHEMA_VERSION, MAX_FILE_BYTES, loadCorpus, loadSuite, resolveDirectives, fixturePath };
