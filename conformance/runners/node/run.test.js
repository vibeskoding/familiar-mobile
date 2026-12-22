'use strict';
// Runs the conformance corpus against one implementation: `node --test "conformance/runners/node/**/*.test.js"`.
//   CONFORMANCE_ADAPTER=reference (default) | vsc   (vsc needs FAMILIAR_VSC_MODEL, see adapters/vsc.js)
//   CONFORMANCE_ROOT=<corpus root>                  (default: the corpus beside this runner)
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('path');
const { loadCorpus } = require('./corpus');
const { observe } = require('./harness');

const root = path.resolve(process.env.CONFORMANCE_ROOT || path.join(__dirname, '..', '..'));
const adapterName = process.env.CONFORMANCE_ADAPTER || 'reference';
if (!/^[a-z]+$/.test(adapterName)) throw new Error(`bad adapter name: ${adapterName}`);
const adapter = require(`./adapters/${adapterName}`);
// An adapter may declare an area it has not implemented yet in `pending` ({ function: reason }); that suite is reported as
// skipped with the reason instead of failing. The reference adapter has none, so the shipped corpus never skips there.
const pending = adapter.pending || {};

for (const suite of loadCorpus(root)) {
  if (typeof adapter[suite.function] !== 'function' && pending[suite.function]) {
    test(`${adapterName}: ${suite.function}`, { skip: `pending: ${pending[suite.function]}` }, () => {});
    continue;
  }
  test(`${adapterName}: ${suite.function}`, async (t) => {
    assert.equal(typeof adapter[suite.function], 'function', `adapter ${adapterName} lacks ${suite.function}`);
    for (const c of suite.cases) {
      await t.test(c.id, () => {
        assert.deepEqual(observe(adapter, suite.function, c.input), c.expect, c.description || c.id);
      });
    }
  });
}
