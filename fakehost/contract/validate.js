'use strict';
// Validates `agents --json` rows, hook payloads and transcript rows against conformance/schema/claude-contract.json.
// The same schema is applied to the fake claude stub and to recordings of the real CLI, so drift in either shows up as a mismatch
// (SPK-12: "0 field-name or type mismatches"; TE-130 repeats it nightly).
//
//   node validate.js agents <file.json>...       each file: an array of rows, or a list of {rows: [...]} captures
//   node validate.js hook <file.json>...         each file: one hook payload
//   node validate.js transcript <file.jsonl>...  each file: one row per line
// Exit 0: no mismatch; 1: mismatches (listed); 2: usage. Extra fields are additive and never a mismatch.
const fs = require('fs');
const path = require('path');

const SCHEMA = JSON.parse(fs.readFileSync(path.join(__dirname, '..', '..', 'conformance', 'schema', 'claude-contract.json'), 'utf8'));
const MAX_FILE_BYTES = 8 * 1024 * 1024;
const OK = 0;
const MISMATCH = 1;
const USAGE = 2;

/** The JSON type name of `value`: string, integer, number, boolean, null, array or object. */
function typeOf(value) {
  if (value === null) return 'null';
  if (Array.isArray(value)) return 'array';
  if (typeof value === 'number') return Number.isInteger(value) ? 'integer' : 'number';
  return typeof value;
}

/** Mismatch strings for `obj` against `fields` (`{name: {types, required}}`) and optional `enums`; `where` names the row. */
function check(obj, fields, where, enums = {}) {
  const out = [];
  for (const [key, spec] of Object.entries(fields)) {
    if (!(key in obj)) {
      if (spec.required) out.push(`MISSING ${where}.${key}`);
      continue;
    }
    const actual = typeOf(obj[key]);
    if (!spec.types.includes(actual)) out.push(`TYPE ${where}.${key}: got ${actual}, want ${spec.types.join('|')}`);
    if (enums[key] && !enums[key].includes(obj[key])) out.push(`ENUM ${where}.${key}: ${JSON.stringify(obj[key])} not in ${JSON.stringify(enums[key])}`);
  }
  return out;
}

function validateAgentRow(row, where = 'agents') {
  const spec = SCHEMA.agentRow;
  const out = check(row, spec.fields, where, spec.enums);
  if (row.kind === spec.requiredWhen.kind) {
    for (const key of spec.requiredWhen.fields) if (!(key in row)) out.push(`MISSING ${where}.${key} (required for ${row.kind} rows)`);
  }
  return out;
}

function validateHookPayload(payload, where = 'hook') {
  const event = payload && payload.hook_event_name;
  const out = check(payload, SCHEMA.hookCommon, `${where}:${event}`);
  const specific = SCHEMA.hookByEvent[event];
  return specific ? [...out, ...check(payload, specific, `${where}:${event}`)] : out;
}

function validateTranscriptRow(row, where = 'transcript') {
  const spec = SCHEMA.transcriptByType[row && row.type];
  return spec ? check(row, spec, `${where}:${row.type}`) : [];
}

const rowsOf = (data) => (Array.isArray(data) ? data.flatMap((d) => (d && Array.isArray(d.rows) ? d.rows : [d])) : []);

function readCapped(file) {
  if (fs.statSync(file).size > MAX_FILE_BYTES) throw new Error(`${file}: over ${MAX_FILE_BYTES} bytes`);
  return fs.readFileSync(file, 'utf8');
}

/** `{checked, mismatches}` for the files of one kind. */
function validateFiles(kind, files) {
  let checked = 0;
  const mismatches = [];
  for (const file of files) {
    const text = readCapped(file);
    const name = path.basename(file);
    if (kind === 'agents') {
      rowsOf(JSON.parse(text)).forEach((row, i) => {
        checked += 1;
        mismatches.push(...validateAgentRow(row, `${name}[${i}]`));
      });
    } else if (kind === 'hook') {
      checked += 1;
      mismatches.push(...validateHookPayload(JSON.parse(text), name));
    } else {
      text.split('\n').filter(Boolean).forEach((line, i) => {
        checked += 1;
        mismatches.push(...validateTranscriptRow(JSON.parse(line), `${name}:${i + 1}`));
      });
    }
  }
  return { checked, mismatches };
}

function main(argv, out = process.stdout, err = process.stderr) {
  const [kind, ...files] = argv;
  if (!['agents', 'hook', 'transcript'].includes(kind) || files.length === 0) {
    err.write('usage: validate.js agents|hook|transcript <file>...\n');
    return USAGE;
  }
  const { checked, mismatches } = validateFiles(kind, files);
  out.write(`${kind}: checked ${checked}, mismatches ${mismatches.length}\n`);
  mismatches.slice(0, 50).forEach((m) => out.write(`  ${m}\n`));
  return mismatches.length ? MISMATCH : OK;
}

if (require.main === module) process.exitCode = main(process.argv.slice(2));

module.exports = { validateAgentRow, validateHookPayload, validateTranscriptRow, validateFiles, check, typeOf, SCHEMA };
