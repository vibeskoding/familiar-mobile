'use strict';
// Reference implementation of the prompt-cache clock (corpus function `cacheClock`), plain JavaScript, no dependency.
//
// Provenance: the definition and the 28 seed cases come from the familiar-vscode spike SPK-cache (MIT, copyright
// Vibeskoding, 2026-12-22: REPORT.md, reference/cache_clock.py, reference/corpus.json version 1). This file is a port with the
// reading rules of FORMAT.md ("Prompt-cache clock") added: it works in whole milliseconds, so no float rounds a boundary.

const TTL_SECONDS = { '5m': 300, '1h': 3600 };
const DEFAULT_TTL = '5m'; // used only when nothing says otherwise (conservative)
const COOLING_DIVISOR = 5; // cooling is the last 1/5 (20%) of the TTL: a presentation choice
const MS_PER_SECOND = 1000;
const MS_PER_MINUTE = 60 * MS_PER_SECOND;
const TIMESTAMP = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.(\d{1,9}))?Z$/;
const MS_DIGITS = 3;

const isObject = (v) => v !== null && typeof v === 'object' && !Array.isArray(v);
const isCount = (v) => Number.isInteger(v) && v >= 0;
const count = (v) => (isCount(v) ? v : 0);
const hidden = (reason) => ({ state: 'hidden', reason, ttl: null, minutes: null });

const isLeap = (y) => (y % 4 === 0 && y % 100 !== 0) || y % 400 === 0;
const daysInMonth = (y, m) => [31, isLeap(y) ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][m - 1];

/** Days from 1970-01-01 to a civil date (proleptic Gregorian). */
function daysFromCivil(y, m, d) {
  const year = m <= 2 ? y - 1 : y;
  const era = Math.floor(year / 400);
  const yoe = year - era * 400;
  const doy = Math.floor((153 * (m + (m > 2 ? -3 : 9)) + 2) / 5) + d - 1;
  const doe = yoe * 365 + Math.floor(yoe / 4) - Math.floor(yoe / 100) + doy;
  return era * 146097 + doe - 719468;
}

/**
 * Epoch milliseconds of an ISO 8601 UTC timestamp `YYYY-MM-DDTHH:MM:SS[.f{1,9}]Z`, else undefined: any other shape (an offset
 * instead of `Z`, no `T`, a lower-case letter, an impossible date, a number) is not a timestamp. The fraction is cut to
 * milliseconds, never rounded.
 */
function parseTimestamp(text) {
  const m = typeof text === 'string' ? TIMESTAMP.exec(text) : null;
  if (!m) return undefined;
  const [year, month, day, hour, minute, second] = m.slice(1, 7).map(Number);
  if (month < 1 || month > 12 || day < 1 || day > daysInMonth(year, month) || hour > 23 || minute > 59 || second > 59) return undefined;
  const ms = Number((m[7] || '').padEnd(MS_DIGITS, '0').slice(0, MS_DIGITS));
  return ((daysFromCivil(year, month, day) * 24 + hour) * 60 + minute) * 60 * MS_PER_SECOND + second * MS_PER_SECOND + ms;
}

/** What the clock reads of one transcript line; a field of the wrong type counts as absent (FORMAT.md, "Wrong types"). */
function entryOf(record) {
  if (!isObject(record)) return { kind: 'other' };
  const message = isObject(record.message) ? record.message : {};
  const usage = isObject(message.usage) ? message.usage : {};
  const split = isObject(usage.cache_creation) ? usage.cache_creation : {};
  // The split object counts when it has any key at all, even an unknown one: then the aggregate is ignored (cache_clock.py).
  const hasSplit = Object.keys(split).length > 0;
  const kind = record.type === 'assistant' ? 'assistant' : record.type === 'system' && record.subtype === 'compact_boundary' ? 'boundary' : 'other';
  return {
    kind,
    timestamp: parseTimestamp(record.timestamp),
    sidechain: record.isSidechain === true,
    failed: record.isApiErrorMessage === true || message.model === '<synthetic>',
    read: count(usage.cache_read_input_tokens),
    // Without the split object (absent, not an object, or empty: the older shape) the aggregate counts as a write of unknown TTL, so as 5m.
    write5m: hasSplit ? count(split.ephemeral_5m_input_tokens) : count(usage.cache_creation_input_tokens),
    write1h: hasSplit ? count(split.ephemeral_1h_input_tokens) : 0,
    requested: record.promptCacheRequested === '5m' || record.promptCacheRequested === '1h' ? record.promptCacheRequested : undefined,
  };
}

/** A record that can set the clock: an assistant record of the main transcript that is not a failed turn and has a timestamp. */
const qualifies = (e) => e.kind === 'assistant' && !e.sidechain && !e.failed && e.timestamp !== undefined;

/** TTL of the entry a record wrote: the shorter one when both were written; undefined for a read-only record. */
function writeTtl(e) {
  if (e.write5m > 0) return '5m';
  return e.write1h > 0 ? '1h' : undefined;
}

/** TTL of the entry the record at `index` wrote or refreshed: its writes, else what it requested, else the nearest earlier write. */
function ttlAt(records, index) {
  const own = writeTtl(records[index]) || records[index].requested;
  if (own) return own;
  for (let j = index - 1; j >= 0; j--) {
    const inherited = qualifies(records[j]) ? writeTtl(records[j]) : undefined;
    if (inherited) return inherited;
  }
  return DEFAULT_TTL;
}

/**
 * State of the prompt-cache clock. `records` are the parsed lines of the main transcript in file order, `now` is an ISO UTC
 * timestamp on the caller's clock, `context` is optional: `sessionState` (a stateOf key; `working` hides the clock while a
 * request is in flight) and `hostOffsetMs` (host clock minus caller clock, whole milliseconds, default 0).
 * Returns `{state, reason, ttl, minutes}`. One backward scan: O(n) time, and O(n) extra space here because this
 * reference maps every record first (the Kotlin port reads lazily in O(1)). A product reading a transcript tail passes a window
 * of the last lines, widened until it holds a qualifying record and, for a read-only one, the write it inherits from.
 */
function cacheClock(records, now, context) {
  const ctx = isObject(context) ? context : {};
  if (ctx.sessionState === 'working') return hidden('busy');
  const hostNow = parseTimestamp(now) + (Number.isInteger(ctx.hostOffsetMs) ? ctx.hostOffsetMs : 0);
  const entries = records.map(entryOf);
  for (let i = entries.length - 1; i >= 0; i--) {
    if (entries[i].kind === 'boundary') return hidden('compacted');
    if (qualifies(entries[i])) return clockOf(entries, i, hostNow);
  }
  return hidden('no_usage');
}

function clockOf(entries, last, hostNow) {
  const e = entries[last];
  if (e.read + e.write5m + e.write1h === 0) return hidden('no_cache_tokens');
  const ttl = ttlAt(entries, last);
  const ttlMs = TTL_SECONDS[ttl] * MS_PER_SECOND;
  const remaining = ttlMs - Math.max(0, hostNow - e.timestamp);
  if (remaining <= 0) return { state: 'cold', reason: null, ttl, minutes: 0 };
  const state = remaining * COOLING_DIVISOR <= ttlMs ? 'cooling' : 'warm';
  return { state, reason: null, ttl, minutes: Math.ceil(remaining / MS_PER_MINUTE) };
}

module.exports = { cacheClock, parseTimestamp, entryOf, writeTtl, hidden, isObject, TTL_SECONDS, DEFAULT_TTL };
