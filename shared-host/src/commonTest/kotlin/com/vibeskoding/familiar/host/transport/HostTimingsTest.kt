package com.vibeskoding.familiar.host.transport

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class HostTimingsTest {
    /** A random source at its lower or upper end. */
    private class Fixed(private val value: Double) : Random() {
        override fun nextBits(bitCount: Int): Int = 0

        override fun nextDouble(): Double = value
    }

    private fun longest(failures: Int): Duration = HostTimings.retryPause(failures, Fixed(1.0))

    @Test
    fun thePauseDoublesUpToAMinute() {
        val pauses = listOf(1, 2, 3, 6, 7, 8, Int.MAX_VALUE).map(::longest)
        assertEquals(listOf(1, 2, 4, 32, 60, 60, 60).map { it.seconds }, pauses)
    }

    @Test
    fun itIsNeverUnderASecondSoARetryCannotSpin() {
        for (failures in listOf(Int.MIN_VALUE, 0, 1, 5, 100)) {
            assertEquals(1.seconds, HostTimings.retryPause(failures, Fixed(0.0)))
        }
    }

    @Test
    fun aSeededSourceRepeats() {
        val pauses = List(20) { HostTimings.retryPause(it, Random(7)) }
        assertEquals(pauses, List(20) { HostTimings.retryPause(it, Random(7)) })
        assertTrue(pauses.all { it in 1.seconds..60.seconds })
    }
}
