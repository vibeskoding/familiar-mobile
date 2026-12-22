'use strict';
// Reference implementation of the prompt-cache clock while a turn works (corpus function `workingClock`), plain JavaScript, no
// dependency. A layer above `cacheClock`, which it leaves unchanged: when no turn works it IS `cacheClock`; while one works it shows
// the full lifetime of the last real reply, warm. Provenance: familiar-vscode (MIT) `workingClock` in src/core/cache-clock.js
// (branch fix/cache-clock, commit 9ccb871 and newer), which agrees with this file on every corpus case; a reply needs no timestamp
// while working (FORMAT.md, "Prompt-cache clock while a turn works").

const { cacheClock, entryOf, writeTtl, hidden, isObject, TTL_SECONDS, DEFAULT_TTL } = require('./cacheClock');

const SECONDS_PER_MINUTE = 60;

/** A real reply: an assistant record of the main transcript that is not a failed turn. Its timestamp is not read: a full lifetime has no age. */
const isReply = (e) => e.kind === 'assistant' && !e.sidechain && !e.failed;

/** TTL of the reply at `index`: its writes, else what it requested, else the nearest earlier real reply's write, else the default. */
function replyTtl(entries, index) {
  const own = writeTtl(entries[index]) || entries[index].requested;
  if (own) return own;
  for (let j = index - 1; j >= 0; j--) {
    const inherited = isReply(entries[j]) ? writeTtl(entries[j]) : undefined;
    if (inherited) return inherited;
  }
  return DEFAULT_TTL;
}

/** The clock while a turn works: hidden where there is nothing to show, else warm with the full lifetime of the last real reply. */
function fullLifetimeClock(records) {
  const entries = records.map(entryOf);
  for (let i = entries.length - 1; i >= 0; i--) {
    if (entries[i].kind === 'boundary') return hidden('compacted');
    if (!isReply(entries[i])) continue;
    const e = entries[i];
    if (e.read + e.write5m + e.write1h === 0) return hidden('no_cache_tokens');
    const ttl = replyTtl(entries, i);
    return { state: 'warm', reason: null, ttl, minutes: TTL_SECONDS[ttl] / SECONDS_PER_MINUTE };
  }
  return hidden('no_usage');
}

/**
 * `records` and `now` as for `cacheClock`; `context` is optional: `working` (JSON `true` only: a turn is in flight) and
 * `hostOffsetMs` (as for `cacheClock`, read only when no turn works). Returns `{state, reason, ttl, minutes}`, never `busy`.
 * One backward scan: O(n) time, and O(n) extra space here because this reference maps every record first (the Kotlin port reads lazily in O(1)).
 */
function workingClock(records, now, context) {
  const ctx = isObject(context) ? context : {};
  if (ctx.working === true) return fullLifetimeClock(records);
  return cacheClock(records, now, { hostOffsetMs: ctx.hostOffsetMs });
}

module.exports = { workingClock };
