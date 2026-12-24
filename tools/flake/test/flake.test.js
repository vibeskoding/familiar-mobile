'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { casesOf, addRun, quarantineOf, judge, hasRoom, freeMemoryShare, parseArgs } = require('../flake');

const report = (flakyFails) => `<?xml version="1.0"?>
<testsuite name="a.Suite">
  <testcase name="steady &quot;one&quot; &gt; zero" classname="a.Suite" time="0.1"/>
  <testcase name="seeded flaky" classname="a.Suite" time="0.2">${flakyFails ? '<failure message="x">trace</failure>' : ''}</testcase>
  <testcase name="left out" classname="a.Suite"><skipped/></testcase>
  <testcase name="prints" classname="a.Suite"><system-out>ok</system-out></testcase>
</testsuite>`;

const tallyOf = (runs, failed) => {
  const tally = new Map();
  for (let run = 0; run < runs; run += 1) addRun(tally, casesOf(report(run < failed)));
  return tally;
};

const ENTRY = 'a.Suite.seeded flaky\tqa\t2026-02-01\twaits for a timer';

test('a report names each test that ran, with names as written', () => {
  assert.deepEqual(casesOf(report(true)), [
    { id: 'a.Suite.steady "one" > zero', failed: false },
    { id: 'a.Suite.seeded flaky', failed: true },
    { id: 'a.Suite.prints', failed: false },
  ]);
});

test('a seeded flaky test is listed, and it fails the job without an entry', () => {
  const verdict = judge(tallyOf(20, 1), [], '2026-01-01');
  assert.deepEqual(verdict.flaky.map((f) => [f.id, f.failures, f.runs]), [['a.Suite.seeded flaky', 1, 20]]);
  assert.equal(verdict.failing, true);
  assert.equal(judge(tallyOf(20, 0), [], '2026-01-01').failing, false);
});

test('an entry with an owner lets a flaky test pass until its day is over', () => {
  const entries = quarantineOf(`# comment\n\n${ENTRY}\n`);
  const within = judge(tallyOf(20, 3), entries, '2026-02-01');
  assert.equal(within.failing, false);
  assert.equal(within.flaky[0].entry.owner, 'qa');
  const after = judge(tallyOf(20, 0), entries, '2026-02-02');
  assert.equal(after.failing, true);
  assert.deepEqual(after.expired.map((q) => q.id), ['a.Suite.seeded flaky']);
});

test('one failure in a hundred runs is the most that is not flaky', () => {
  assert.equal(judge(tallyOf(100, 1), [], '2026-01-01').flaky.length, 0);
  assert.equal(judge(tallyOf(100, 2), [], '2026-01-01').flaky.length, 1);
});

test('an entry without an owner, a day or a reason is refused', () => {
  for (const bad of ['a.b', 'a.b\t\t2026-01-01\twhy', 'a.b\tqa\tsoon\twhy', 'a.b\tqa\t2026-13-45\twhy', 'a.b\tqa\t2026-01-01']) {
    assert.throws(() => quarantineOf(bad), /needs test, owner, day and reason/, bad);
  }
});

test('a run waits for a loaded or full machine', () => {
  assert.equal(hasRoom(8, 8, 0.5), true);
  assert.equal(hasRoom(8.1, 8, 0.5), false);
  assert.equal(hasRoom(1, 8, 0.19), false);
  assert.equal(freeMemoryShare('MemTotal:  100 kB\nMemFree: 5 kB\nMemAvailable:  40 kB\n'), 0.4);
});

test('the command line takes test tasks only', () => {
  assert.deepEqual(parseArgs([':a:test', '--runs', '3']).tasks, [':a:test']);
  for (const bad of [[], ['--runs', '0', ':a:test'], ['test'], [':a:test', '--daemon']]) assert.throws(() => parseArgs(bad), Error, bad.join(' '));
});
