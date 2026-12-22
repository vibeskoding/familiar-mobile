// Node check for Fam.format.tokens and Fam.format.duration (run: node prototype/tools/format-check.js).
const assert = require('assert');
const path = require('path');
global.window = global;
global.Fam = undefined;
require(path.join(__dirname, '../js/core/kernel.js'));
const F = window.Fam.format;
const tokens = [[null, '0'], [undefined, '0'], [NaN, '0'], [-5, '0'], [0, '0'], [893, '893'], [999, '999'], [999.4, '999'], [1000, '1.0k'], [1049, '1.0k'], [1050, '1.1k'],
  [12400, '12.4k'], [370600, '370.6k'], [999949, '999.9k'], [999950, '1.0M'], [1000000, '1.0M'], [1234567, '1.2M']];
tokens.forEach(([input, want]) => assert.strictEqual(F.tokens(input), want, 'tokens(' + input + ')'));
const SEC = 1000;
const MIN = 60 * SEC;
const HOUR = 60 * MIN;
const durations = [[null, '0s'], [-1, '0s'], [0, '0s'], [999, '0s'], [18 * SEC, '18s'], [59 * SEC + 999, '59s'], [MIN, '1m 0s'], [MIN + 12 * SEC, '1m 12s'],
  [59 * MIN + 59 * SEC, '59m 59s'], [59 * MIN + 59 * SEC + 999, '59m 59s'], [HOUR, '1h 0m'], [3 * HOUR, '3h 0m'], [3 * HOUR + 5 * MIN + 59 * SEC, '3h 5m']];
const precise = [[null, '0.0s'], [300, '0.3s'], [2100, '2.1s'], [9999, '9.9s'], [10 * SEC, '10s'], [18 * SEC, '18s'], [MIN, '1m 0s'], [3 * HOUR, '3h 0m']];
precise.forEach(([input, want]) => assert.strictEqual(F.duration(input, { precise: true }), want, 'precise(' + input + ')'));
const compact = [[MIN, '1m'], [2 * MIN, '2m'], [MIN + 12 * SEC, '1m 12s'], [18 * SEC, '18s'], [3 * HOUR, '3h 0m'], [2100, '2s']];
compact.forEach(([input, want]) => assert.strictEqual(F.duration(input, { compact: true }), want, 'compact(' + input + ')'));
assert.strictEqual(F.duration(2 * MIN + 3 * SEC, { precise: true, compact: true }), '2m 3s');
const days = [[23 * HOUR + 59 * MIN, '23h 59m'], [24 * HOUR, '1d 0h'], [26 * HOUR, '1d 2h'], [3 * 24 * HOUR + 4 * HOUR + 30 * MIN, '3d 4h'], [76 * HOUR, '3d 4h']];
days.forEach(([input, want]) => assert.strictEqual(F.duration(input), want, 'days(' + input + ')'));
durations.forEach(([input, want]) => assert.strictEqual(F.duration(input), want, 'duration(' + input + ')'));
console.log('format-check ok: ' + tokens.length + ' token and ' + (durations.length + days.length + precise.length + compact.length + 1) + ' duration cases');
