'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { MS_PER_S, pause, poll, pollUntil } = require('../wait');

test('pollUntil resolves the first truthy value and stops reading', async () => {
  let reads = 0;
  const value = await pollUntil(() => { reads += 1; return reads === 3 ? 'ready' : false; }, { timeoutMs: 2000, intervalMs: 1 });
  assert.deepEqual([value, reads], ['ready', 3]);
});

test('pollUntil reads once even with no time, and throws at the deadline naming what it waited for', async () => {
  let reads = 0;
  await assert.rejects(pollUntil(() => { reads += 1; return false; }, { timeoutMs: 0, intervalMs: 1, what: 'the moon' }), /timed out after 0 ms waiting for the moon/);
  assert.equal(reads, 1);
  assert.equal(await pollUntil(() => 'now', { timeoutMs: 0, intervalMs: 1 }), 'now');
});

test('the wait is bounded: a condition that never holds ends near the timeout, not later', async () => {
  const started = Date.now();
  await assert.rejects(pollUntil(() => 0, { timeoutMs: 120, intervalMs: 10 }), /timed out/);
  const took = Date.now() - started;
  assert.ok(took >= 110 && took < 1500, `took ${took} ms`);
});

test('poll hands back the last value and whether it timed out; done decides', async () => {
  assert.deepEqual(await poll(() => 5, { timeoutMs: 50, intervalMs: 5, done: (v) => v === 5 }), { value: 5, timedOut: false });
  assert.deepEqual(await poll(() => 4, { timeoutMs: 20, intervalMs: 5, done: (v) => v === 5 }), { value: 4, timedOut: true });
  assert.deepEqual(await poll(() => [], { timeoutMs: 10, intervalMs: 5 }), { value: [], timedOut: false }, 'the default done is truthiness: an empty array is truthy');
});

test('a throw from read ends the wait with that error', async () => {
  await assert.rejects(pollUntil(() => { throw new Error('worker died'); }, { timeoutMs: 1000, intervalMs: 1 }), /worker died/);
});

test('pause waits about as long as asked; MS_PER_S is 1000', async () => {
  const started = Date.now();
  await pause(30);
  assert.ok(Date.now() - started >= 25);
  assert.equal(MS_PER_S, 1000);
});
