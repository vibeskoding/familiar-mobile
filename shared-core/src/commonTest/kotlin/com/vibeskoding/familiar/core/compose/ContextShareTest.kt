package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.ContextUse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContextShareTest {
    private fun percent(used: Long, limit: Long) = ContextShare.of(ContextUse(used, limit))?.percent

    @Test
    fun roundsDownAndNeverLeavesTheScale() {
        assertEquals(0, percent(0, 200_000))
        assertEquals(0, percent(1_999, 200_000))
        assertEquals(1, percent(2_000, 200_000))
        assertEquals(29, percent(29, 100))
        assertEquals(99, percent(199_999, 200_000))
        assertEquals(100, percent(200_000, 200_000))
        assertEquals(100, percent(Long.MAX_VALUE, 1))
        assertEquals(49, percent(Long.MAX_VALUE / 2 - Long.MAX_VALUE / 200, Long.MAX_VALUE))
    }

    @Test
    fun numbersThatMakeNoSenseGiveNoShare() {
        assertNull(percent(1, 0))
        assertNull(percent(1, -1))
        assertNull(percent(-1, 100))
    }

    @Test
    fun warnsAtTheTwoLimits() {
        val levels = listOf(0, 79, 80, 94, 95, 100).map { ContextShare(it).level }
        val expected = listOf(
            ContextLevel.Normal,
            ContextLevel.Normal,
            ContextLevel.Filling,
            ContextLevel.Filling,
            ContextLevel.AlmostFull,
            ContextLevel.AlmostFull,
        )
        assertEquals(expected, levels)
    }

    @Test
    fun onlyTheRealEndsLookEmptyOrFull() {
        val drawn = listOf(0, 1, 4, 5, 96, 97, 99, 100).map { ContextShare(it).drawnPercent }
        assertEquals(listOf(0, 4, 4, 5, 96, 96, 96, 100), drawn)
    }
}
