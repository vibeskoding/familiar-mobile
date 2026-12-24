package com.vibeskoding.familiar.core.text

import kotlin.test.Test
import kotlin.test.assertEquals

class CompactAgeTest {
    private fun age(millis: Long) = compactAge(thenMillis = NOW - millis, nowMillis = NOW)

    @Test
    fun eachUnitStartsAtItsLimit() {
        assertEquals(CompactAge(0, AgeUnit.Now), age(MINUTE - 1))
        assertEquals(CompactAge(1, AgeUnit.Minutes), age(MINUTE))
        assertEquals(CompactAge(59, AgeUnit.Minutes), age(60 * MINUTE - 1))
        assertEquals(CompactAge(1, AgeUnit.Hours), age(60 * MINUTE))
        assertEquals(CompactAge(23, AgeUnit.Hours), age(24 * 60 * MINUTE - 1))
        assertEquals(CompactAge(1, AgeUnit.Days), age(24 * 60 * MINUTE))
    }

    @Test
    fun aComputerClockAheadOfThePhoneReadsAsNow() {
        assertEquals(CompactAge(0, AgeUnit.Now), age(0))
        assertEquals(CompactAge(0, AgeUnit.Now), age(-5 * MINUTE))
        assertEquals(CompactAge(0, AgeUnit.Now), compactAge(Long.MAX_VALUE, NOW))
    }

    private companion object {
        const val MINUTE = 60_000L
        const val NOW = 1_796_119_200_000L
    }
}
