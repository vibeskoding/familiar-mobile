'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { main, adbCalls, parseArgs } = require('../doze');

test('entering Doze unplugs first, and leaving gives the battery back', () => {
  const calls = [];
  const run = (adb, args) => {
    calls.push([adb, ...args].join(' '));
    return '';
  };
  main(['enter', '--serial', 'emulator-5554'], run, { write: () => {} });
  main(['leave', '--adb', '/sdk/adb'], run, { write: () => {} });
  assert.deepEqual(calls, [
    'adb -s emulator-5554 shell dumpsys battery unplug',
    'adb -s emulator-5554 shell dumpsys deviceidle force-idle deep',
    '/sdk/adb shell dumpsys deviceidle unforce',
    '/sdk/adb shell dumpsys battery reset',
  ]);
});

test('an unknown command or option is refused', () => {
  assert.throws(() => adbCalls('toString', null), /unknown command/);
  assert.throws(() => parseArgs(['enter', '--serial']), /missing value/);
  assert.throws(() => parseArgs(['enter', '--force', 'x']), /unknown option/);
});
