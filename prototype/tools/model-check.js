// Node check of the session model (run: node prototype/tools/model-check.js): every stateOf case of conformance/cases/stateOf.json,
// and the state told beside an icon never contradicts it.
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');

const ROOT = path.join(__dirname, '..');
global.window = global;
global.Fam = undefined;
['js/core/kernel.js', 'js/core/model.js'].forEach((f) => require(path.join(ROOT, f)));
const M = window.Fam.model;

const { cases } = JSON.parse(fs.readFileSync(path.join(ROOT, '..', 'conformance/cases/stateOf.json'), 'utf8'));
const failures = cases.filter((c) => M.stateOf(c.input[0]) !== c.expect.ok)
  .map((c) => c.id + ': ' + M.stateOf(c.input[0]) + ', expected ' + c.expect.ok);

const check = (name, fn) => {
  try { fn(); } catch (error) { failures.push(name + ': ' + String(error.message).split('\n')[0]); }
};
const job = (extra) => Object.assign({ kind: 'background' }, extra);
check('a job with no state and nothing busy is told as idle, as its icon is', () => {
  [job({ pid: 3 }), job({ pid: 3, status: 'idle' }), job({ pid: 3, state: 'new-thing' }), job({ hasProcess: true })].forEach((row) => {
    assert.strictEqual(M.shownStateOf(row), 'idle', JSON.stringify(row));
    assert.strictEqual(M.statusOf(row), 'idle', JSON.stringify(row));
  });
});
check('a job with evidence of work is told as working, and no other state changes', () => {
  [job({ state: 'working' }), job({ status: 'busy', pid: 3 })].forEach((row) => assert.strictEqual(M.shownStateOf(row), 'working', JSON.stringify(row)));
  cases.filter((c) => c.expect.ok !== 'working').forEach((c) => assert.strictEqual(M.shownStateOf(c.input[0]), c.expect.ok, c.id));
});
check('an inherited key is never a state', () => {
  ['constructor', 'toString', '__proto__', 'idle'].forEach((state) => assert.strictEqual(M.stateOf({ state }), 'saved', state));
});

if (failures.length) {
  console.error('model-check FAILED ' + failures.length + ':\n  ' + failures.join('\n  '));
  process.exit(1);
}
console.log('model-check ok: ' + cases.length + ' stateOf conformance cases, shown state agrees with the icon');
