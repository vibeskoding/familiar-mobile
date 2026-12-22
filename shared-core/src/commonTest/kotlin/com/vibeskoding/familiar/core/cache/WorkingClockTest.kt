package com.vibeskoding.familiar.core.cache

import kotlin.test.Test
import kotlin.test.assertEquals

class WorkingClockTest {
    private companion object {
        const val START = 1_797_933_600_000L
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }

    private fun write5m(at: Long? = START) = TranscriptEntry(EntryKind.Assistant, at, write5mTokens = 500)

    private fun write1h(at: Long? = START) = TranscriptEntry(EntryKind.Assistant, at, write1hTokens = 500)

    private fun readOnly(at: Long? = START) = TranscriptEntry(EntryKind.Assistant, at, readTokens = 500)

    private fun failed(at: Long, tokens: Long) =
        TranscriptEntry(EntryKind.Assistant, at, write5mTokens = tokens, isFailedTurn = true)

    private fun working(entries: List<TranscriptEntry>, now: Long = START, offset: Long = 0L) =
        workingClock(entries, now, isWorking = true, hostOffsetMs = offset)

    private fun idle(entries: List<TranscriptEntry>, now: Long) = workingClock(entries, now, isWorking = false)

    @Test
    fun aWorkingTurnShowsTheFullLifetimeOfTheLastRealReplyHoweverOldItIs() {
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 60), working(listOf(write1h()), START + 2 * HOUR))
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 5), working(listOf(write5m()), START + 90 * MINUTE))
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 5), working(listOf(readOnly()), START))
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 60), working(listOf(write1h()), START - HOUR, offset = 5 * HOUR))
    }

    @Test
    fun aReplyWithoutATimestampStillCountsWhileWorkingButNotBetweenTurns() {
        assertEquals(CacheClock.Warm(CacheTtl.FiveMinutes, 5), working(listOf(readOnly(null))))
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 60), working(listOf(write1h(), readOnly(null))))
        assertEquals(CacheClock.Hidden(HiddenReason.NoUsage), idle(listOf(readOnly(null)), START))
    }

    @Test
    fun whenNoTurnWorksItIsExactlyTheCacheClock() {
        val entries = listOf(write5m(), failed(START + 2 * MINUTE, 9))
        for (offset in listOf(0L, 2 * MINUTE)) {
            for (x in listOf(0L, 4 * MINUTE - 1, 4 * MINUTE, 5 * MINUTE - 1, 5 * MINUTE)) {
                assertEquals(
                    cacheClock(entries, START + x, offset),
                    workingClock(entries, START + x, isWorking = false, hostOffsetMs = offset),
                )
            }
        }
        assertEquals(CacheClock.Cooling(CacheTtl.FiveMinutes, 1), idle(entries, START + 4 * MINUTE))
    }

    @Test
    fun nothingToShowStaysHiddenInBothModes() {
        val hiddenCases = listOf(
            emptyList<TranscriptEntry>() to HiddenReason.NoUsage,
            listOf(failed(START, 5)) to HiddenReason.NoUsage,
            listOf(write5m().copy(isSidechain = true)) to HiddenReason.NoUsage,
            listOf(write5m(), TranscriptEntry(EntryKind.CompactBoundary, START)) to HiddenReason.Compacted,
            listOf(write5m(), TranscriptEntry(EntryKind.Assistant, START)) to HiddenReason.NoCacheTokens,
        )
        for ((entries, reason) in hiddenCases) {
            assertEquals(CacheClock.Hidden(reason), working(entries))
            assertEquals(CacheClock.Hidden(reason), idle(entries, START))
        }
    }

    @Test
    fun anErrorReplyNeitherSetsNorChangesTheLifetime() {
        val entries = listOf(write1h(), failed(START + MINUTE, 9))
        assertEquals(CacheClock.Warm(CacheTtl.OneHour, 60), working(entries))
        assertEquals(CacheClock.Cooling(CacheTtl.OneHour, 10), idle(entries, START + 50 * MINUTE))
    }
}
