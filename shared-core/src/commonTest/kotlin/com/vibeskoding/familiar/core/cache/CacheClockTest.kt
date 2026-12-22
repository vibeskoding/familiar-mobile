package com.vibeskoding.familiar.core.cache

import com.vibeskoding.familiar.core.session.SessionState
import kotlin.test.Test
import kotlin.test.assertEquals

class CacheClockTest {
    private companion object {
        const val START = 1_797_933_600_000L
        const val SECOND = 1000L
        const val MINUTE = 60 * SECOND
    }

    private fun write5m(at: Long = START, tokens: Long = 500) =
        TranscriptEntry(EntryKind.Assistant, at, write5mTokens = tokens)

    private fun write1h(at: Long = START, tokens: Long = 500) =
        TranscriptEntry(EntryKind.Assistant, at, write1hTokens = tokens)

    private fun readOnly(at: Long, requested: CacheTtl? = null) =
        TranscriptEntry(EntryKind.Assistant, at, readTokens = 50_000, requestedTtl = requested)

    private fun boundary(at: Long) = TranscriptEntry(EntryKind.CompactBoundary, at)

    private fun failed(at: Long) = TranscriptEntry(EntryKind.Assistant, at, isFailedTurn = true)

    @Test
    fun noEntriesAndNoQualifyingEntryAreHidden() {
        assertEquals(CacheClock.Hidden(HiddenReason.NoUsage), cacheClock(emptyList(), START))
        val unusable = listOf(
            failed(START),
            write5m().copy(isSidechain = true),
            write5m().copy(timestampMs = null),
            TranscriptEntry(EntryKind.Other, START, write5mTokens = 500),
        )
        assertEquals(CacheClock.Hidden(HiddenReason.NoUsage), cacheClock(unusable, START))
    }

    @Test
    fun aLatestEntryWithoutCacheTokensIsHiddenEvenWhenAnEarlierOneWasWarm() {
        val entries = listOf(write5m(), TranscriptEntry(EntryKind.Assistant, START + SECOND))
        assertEquals(CacheClock.Hidden(HiddenReason.NoCacheTokens), cacheClock(entries, START + 2 * SECOND))
    }

    @Test
    fun theStatesFollowTheRemainingTimeOfTheFiveMinuteLifetime() {
        val entries = listOf(write5m())
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 5), cacheClock(entries, START))
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 2), cacheClock(entries, START + 4 * MINUTE - 1))
        assertEquals(CacheClock.Cooling(CacheTtl.FiveMinutes, 1), cacheClock(entries, START + 4 * MINUTE))
        assertEquals(CacheClock.Cooling(CacheTtl.FiveMinutes, 1), cacheClock(entries, START + 5 * MINUTE - 1))
        assertEquals(CacheClock.Cold(CacheTtl.FiveMinutes), cacheClock(entries, START + 5 * MINUTE))
        assertEquals(CacheClock.Cold(CacheTtl.FiveMinutes), cacheClock(entries, START + 99 * MINUTE))
    }

    @Test
    fun theStatesFollowTheRemainingTimeOfTheOneHourLifetime() {
        val entries = listOf(write1h())
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 60), cacheClock(entries, START))
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 13), cacheClock(entries, START + 48 * MINUTE - 1))
        assertEquals(CacheClock.Cooling(CacheTtl.OneHour, 12), cacheClock(entries, START + 48 * MINUTE))
        assertEquals(CacheClock.Cooling(CacheTtl.OneHour, 1), cacheClock(entries, START + 60 * MINUTE - 1))
        assertEquals(CacheClock.Cold(CacheTtl.OneHour), cacheClock(entries, START + 60 * MINUTE))
    }

    @Test
    fun theStateKeysAreTheWireNames() {
        val keys = listOf(
            CacheClock.Hidden(HiddenReason.Busy),
            CacheClock.Warm(CacheTtl.OneHour, 1),
            CacheClock.Cooling(CacheTtl.OneHour, 1),
            CacheClock.Cold(CacheTtl.OneHour),
        ).map { it.key }
        assertEquals(listOf("hidden", "warm", "cooling", "cold"), keys)
        assertEquals(listOf("5m", "1h"), CacheTtl.entries.map { it.key })
        assertEquals(
            listOf("busy", "no_usage", "no_cache_tokens", "compacted"),
            HiddenReason.entries.map { it.key },
        )
    }

    @Test
    fun aFutureEntryNeverShowsMoreThanItsLifetime() {
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 60), cacheClock(listOf(write1h(START + 10 * MINUTE)), START))
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 5), cacheClock(listOf(write5m(Long.MAX_VALUE / 2)), START))
    }

    @Test
    fun theHostOffsetMovesNowAndNegativeElapsedIsClamped() {
        val entries = listOf(write5m())
        assertEquals(CacheClock.Cooling(CacheTtl.FiveMinutes, 1), cacheClock(entries, START, 4 * MINUTE))
        assertEquals(CacheClock.Cold(CacheTtl.FiveMinutes), cacheClock(entries, START + 2 * MINUTE, 5 * MINUTE))
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 5), cacheClock(entries, START + 3 * MINUTE, -3 * MINUTE))
    }

    @Test
    fun onlyAWorkingSessionIsHidden() {
        val entries = listOf(write5m())
        assertEquals(
            CacheClock.Hidden(HiddenReason.Busy),
            cacheClock(entries, START, sessionState = SessionState.Working),
        )
        assertEquals(
            CacheClock.Hidden(HiddenReason.Busy),
            cacheClock(emptyList(), START, sessionState = SessionState.Working),
        )
        for (state in SessionState.entries - SessionState.Working) {
            assertEquals(
                CacheClock.Warm(CacheTtl.FiveMinutes, 5),
                cacheClock(entries, START, sessionState = state),
                "$state",
            )
        }
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 5), cacheClock(entries, START, sessionState = null))
    }

    @Test
    fun theLatestEntrySetsTheLifetimeAndTheLaterOneWinsATie() {
        assertEquals(
            CacheClock.Warm(CacheTtl.OneHour, 59),
            cacheClock(listOf(write5m(), write1h(START + 400 * SECOND)), START + 500 * SECOND),
        )
        assertEquals(
            CacheClock.Cold(CacheTtl.FiveMinutes),
            cacheClock(listOf(write1h(), write5m(START + 10 * MINUTE)), START + 16 * MINUTE),
        )
        assertEquals(
            CacheClock.Warm(CacheTtl.OneHour, 30),
            cacheClock(listOf(write5m(), write1h()), START + 30 * MINUTE),
        )
        assertEquals(
            CacheClock.Warm(CacheTtl.FiveMinutes, 3),
            cacheClock(listOf(write1h(), write5m()), START + 2 * MINUTE),
        )
    }

    @Test
    fun anEntryThatWroteBothLifetimesCountsAsTheShorterOne() {
        val both = TranscriptEntry(EntryKind.Assistant, START, write5mTokens = 100, write1hTokens = 100)
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 4), cacheClock(listOf(both), START + 100 * SECOND))
    }

    @Test
    fun aReadOnlyEntryTakesItsRequestedLifetimeThenTheEarlierWriteThenTheDefault() {
        assertEquals(
            CacheClock.Warm(CacheTtl.OneHour, 59),
            cacheClock(listOf(write5m(), readOnly(START + 100 * SECOND, CacheTtl.OneHour)), START + 160 * SECOND),
        )
        assertEquals(
            CacheClock.Warm(CacheTtl.OneHour, 58),
            cacheClock(listOf(write1h(), readOnly(START + 100 * SECOND)), START + 250 * SECOND),
        )
        assertEquals(
            CacheClock.Warm(CacheTtl.FiveMinutes, 4),
            cacheClock(listOf(readOnly(START)), START + 100 * SECOND),
        )
    }

    @Test
    fun inheritingALifetimeSkipsFailedSidechainAndNonAssistantEntries() {
        val entries = listOf(
            write1h(START),
            failed(START + SECOND),
            write5m(START + 2 * SECOND).copy(isSidechain = true),
            TranscriptEntry(EntryKind.Other, START + 3 * SECOND, write5mTokens = 9),
            readOnly(START + 4 * SECOND),
        )
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 60), cacheClock(entries, START + 4 * SECOND))
    }

    @Test
    fun aFailedOrSubagentEntryNeverRefreshesTheClock() {
        val subagent = write5m(START + 200 * SECOND).copy(isSidechain = true)
        val entries = listOf(write1h(), failed(START + 100 * SECOND), subagent)
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 57), cacheClock(entries, START + 200 * SECOND))
    }

    @Test
    fun aCompactionHidesUntilTheNextResponseRestartsTheClock() {
        assertEquals(
            CacheClock.Hidden(HiddenReason.Compacted),
            cacheClock(listOf(write1h(), boundary(START + MINUTE)), START),
        )
        assertEquals(CacheClock.Hidden(HiddenReason.Compacted), cacheClock(listOf(boundary(START)), START))
        assertEquals(
            CacheClock.Hidden(HiddenReason.Compacted),
            cacheClock(listOf(write1h(), boundary(START + MINUTE), failed(START + 2 * MINUTE)), START),
        )
        val after = listOf(write1h(), boundary(START + MINUTE), write1h(START + MINUTE + 10 * SECOND))
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 59), cacheClock(after, START + 2 * MINUTE + 10 * SECOND))
    }

    @Test
    fun aLongTranscriptIsOneBackwardScan() {
        val entries = List(200_000) { TranscriptEntry(EntryKind.Other) } + write5m()
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 5), cacheClock(entries, START))
    }
}
