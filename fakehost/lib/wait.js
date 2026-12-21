'use strict';
// The one bounded wait of the fake host code (stub, oracle, harness and tests). Nothing waits without a deadline.
const MS_PER_S = 1000;

const pause = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/**
 * Calls `read()` until `done(value)` is true or `timeoutMs` has passed. Always reads once. Resolves `{value, timedOut}` with the
 * last value read. A throw from `read` ends the wait with that error. Cost: O(timeoutMs / intervalMs) reads.
 */
async function poll(read, { timeoutMs, intervalMs, done = Boolean }) {
  const deadline = Date.now() + timeoutMs;
  for (;;) {
    const value = await read();
    if (done(value)) return { value, timedOut: false };
    if (Date.now() >= deadline) return { value, timedOut: true };
    await pause(intervalMs);
  }
}

/** Like `poll`, but resolves the first truthy value and throws `timed out ... waiting for <what>` at the deadline. */
async function pollUntil(read, { timeoutMs, intervalMs, what = 'condition' }) {
  const { value, timedOut } = await poll(read, { timeoutMs, intervalMs });
  if (timedOut) throw new Error(`timed out after ${timeoutMs} ms waiting for ${what}`);
  return value;
}

module.exports = { MS_PER_S, pause, poll, pollUntil };
