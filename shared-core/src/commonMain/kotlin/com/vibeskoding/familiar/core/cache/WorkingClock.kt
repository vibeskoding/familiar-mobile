package com.vibeskoding.familiar.core.cache

private const val SECONDS_PER_MINUTE = 60

/** Whether a turn is in flight, and what the clock needs to know in each case. */
public sealed interface TurnState {
    /** A turn works: the clock shows the full lifetime and needs no clock reading. */
    public data object Working : TurnState

    /** No turn works: [nowMs] is the caller's clock and [hostOffsetMs] the host clock minus it, as for [cacheClock]. */
    public data class Idle(val nowMs: Long, val hostOffsetMs: Long = 0L) : TurnState
}

/**
 * The prompt-cache clock as the display shows it, given the [turn] state.
 *
 * When no turn works ([TurnState.Idle]) it is exactly [cacheClock]: the countdown from the last real reply, where
 * the error reply of a failed or stopped turn is skipped. While one works ([TurnState.Working]), the turn's own
 * requests keep refreshing the cache and their lines arrive only when each request ends, so the age of the last line
 * would show a false cooling or cold. The clock is then [CacheClock.Warm] with the full lifetime of the last real
 * reply (5m when nothing says otherwise), never cooling or cold. It stays hidden where there is nothing to show: no
 * real reply, a reply without cache tokens, or a compaction after the last reply. It is never [HiddenReason.Busy].
 *
 * While working, no clock is read and a reply needs no timestamp: a full lifetime has no age. [cacheClock] is
 * unchanged; this is a layer above it.
 *
 * Time O(n) (one backward scan; the TTL lookup of a read-only reply scans back at most once more), space O(1) beyond
 * the list.
 */
public fun workingClock(entries: List<TranscriptEntry>, turn: TurnState): CacheClock = when (turn) {
    TurnState.Working -> fullLifetimeClock(entries)
    is TurnState.Idle -> cacheClock(entries, turn.nowMs, turn.hostOffsetMs)
}

private fun fullLifetimeClock(entries: List<TranscriptEntry>): CacheClock {
    val last = entries.indexOfLast { it.kind == EntryKind.CompactBoundary || it.isReply }
    val entry = entries.getOrNull(last)
    return hiddenOf(entry)
        ?: ttlAt(entries, last) { line -> line.isReply }.let { CacheClock.Warm(it, it.seconds / SECONDS_PER_MINUTE) }
}
