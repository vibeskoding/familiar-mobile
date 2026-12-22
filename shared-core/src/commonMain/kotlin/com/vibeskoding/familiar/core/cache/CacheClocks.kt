package com.vibeskoding.familiar.core.cache

import com.vibeskoding.familiar.core.session.SessionState

internal val DEFAULT_TTL = CacheTtl.FiveMinutes
private const val MS_PER_SECOND = 1000L
private const val MS_PER_MINUTE = 60_000L

/** Cooling is the last fifth (20%) of the lifetime: a presentation choice, not evidence-based. */
private const val COOLING_DIVISOR = 5L

/**
 * The prompt-cache clock of a session, from the parsed lines of its main transcript ([entries], in file order; never
 * subagent files). The latest qualifying assistant line sets the clock: its timestamp is the start and its own writes
 * (else the TTL it requested, else the nearest earlier write, else 5m) give the lifetime.
 *
 * [nowMs] is the caller's clock in epoch milliseconds and [hostOffsetMs] is the host clock minus the caller's clock, so
 * the host's "now" is their sum (the phone measures the offset once per connection). Elapsed time is clamped at 0: a
 * line ahead of now never shows more than its lifetime. A session in [SessionState.Working] is hidden: the request in
 * flight has refreshed the cache but has no line yet.
 *
 * Whole milliseconds throughout, so no float rounds a boundary: remaining time is rounded up to whole minutes; at 20%
 * or less it is cooling; at 0 or less it is cold.
 *
 * Time O(n) (one backward scan; the TTL lookup of a read-only line scans back at most once more), space O(1) beyond the
 * list. A busy session answers without reading [entries].
 *
 * Callers that read a transcript from disk (E-07) need not parse the whole file: pass the parsed lines of a tail window
 * that starts on a line boundary, widened until it holds a qualifying line and, when that line is read-only without a
 * requested lifetime, the earlier write it inherits from (or the start of the file). Only lines after the latest
 * qualifying line, and that line's own inheritance, decide the result.
 */
public fun cacheClock(
    entries: List<TranscriptEntry>,
    nowMs: Long,
    hostOffsetMs: Long = 0L,
    sessionState: SessionState? = null,
): CacheClock = if (sessionState == SessionState.Working) {
    CacheClock.Hidden(HiddenReason.Busy)
} else {
    clockOfEntries(entries, nowMs + hostOffsetMs)
}

private fun clockOfEntries(entries: List<TranscriptEntry>, hostNowMs: Long): CacheClock {
    val last = entries.indexOfLast { it.kind == EntryKind.CompactBoundary || it.qualifies }
    val entry = entries.getOrNull(last)
    return hiddenOf(entry)
        ?: entry?.timestampMs?.let { clockOf(it, ttlAt(entries, last) { line -> line.qualifies }, hostNowMs) }
        ?: CacheClock.Hidden(HiddenReason.NoUsage)
}

/**
 * Why the clock shows nothing for the deciding [entry] (the last line that is a compaction or counts), or `null` when
 * it can show.
 */
internal fun hiddenOf(entry: TranscriptEntry?): CacheClock.Hidden? = when {
    entry == null -> CacheClock.Hidden(HiddenReason.NoUsage)
    entry.kind == EntryKind.CompactBoundary -> CacheClock.Hidden(HiddenReason.Compacted)
    entry.cacheTokens == 0L -> CacheClock.Hidden(HiddenReason.NoCacheTokens)
    else -> null
}

/**
 * The lifetime of the entry the line at [index] wrote or refreshed: its own writes, else the lifetime it requested,
 * else the write of the nearest earlier line for which [isSource] holds, else the default.
 */
internal fun ttlAt(entries: List<TranscriptEntry>, index: Int, isSource: (TranscriptEntry) -> Boolean): CacheTtl {
    val entry = entries[index]
    return entry.writtenTtl()
        ?: entry.requestedTtl
        ?: entries.subList(0, index).asReversed()
            .firstNotNullOfOrNull { if (isSource(it)) it.writtenTtl() else null }
        ?: DEFAULT_TTL
}

private fun clockOf(startMs: Long, ttl: CacheTtl, hostNowMs: Long): CacheClock {
    val ttlMs = ttl.seconds * MS_PER_SECOND
    val elapsedMs = maxOf(0L, hostNowMs - startMs)
    val remainingMs = ttlMs - elapsedMs
    val minutes = ((remainingMs + MS_PER_MINUTE - 1) / MS_PER_MINUTE).toInt()
    return when {
        remainingMs <= 0 -> CacheClock.Cold(ttl)
        remainingMs * COOLING_DIVISOR <= ttlMs -> CacheClock.Cooling(ttl, minutes)
        else -> CacheClock.Warm(ttl, minutes)
    }
}
