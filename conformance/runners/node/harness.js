'use strict';
// What an implementation does with a case, compared with the corpus. Shared by the runner and its self-checks.
const { errorCode } = require('./errors');

/** The result of `adapter[fn](...input)` as a corpus expectation: `{ok}` (undefined becomes null, as in JSON) or `{error: code}`. */
function observe(adapter, fn, input) {
  try {
    const result = adapter[fn](...input);
    return { ok: result === undefined ? null : result };
  } catch (err) {
    const error = errorCode(err);
    if (!error) throw err;
    return { error };
  }
}

/** Every case of `suites` on which `adapter` differs from the expectation: `{function, id, expected, actual}`. O(cases). */
function failures(adapter, suites) {
  const out = [];
  for (const suite of suites) {
    for (const c of suite.cases) {
      const actual = observe(adapter, suite.function, c.input);
      if (JSON.stringify(actual) !== JSON.stringify(c.expect)) out.push({ function: suite.function, id: c.id, expected: c.expect, actual });
    }
  }
  return out;
}

module.exports = { observe, failures };
