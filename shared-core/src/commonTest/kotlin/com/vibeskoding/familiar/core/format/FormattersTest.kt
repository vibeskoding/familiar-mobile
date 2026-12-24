package com.vibeskoding.familiar.core.format

import kotlin.test.Test
import kotlin.test.assertEquals

class FormattersTest {
    @Test
    fun tokensChangeTheirUnitExactlyAtTheBoundary() {
        val expected = mapOf(
            null to "0", -1L to "0", 0L to "0", 999L to "999", 1_000L to "1.0k", 1_049L to "1.0k", 1_050L to "1.1k",
            999_949L to "999.9k", 999_950L to "1.0M", 1_000_000L to "1.0M", 12_340_000L to "12.3M",
            Long.MAX_VALUE to "9223372036854.8M",
        )
        assertEquals(expected, expected.mapValues { (count, _) -> formatTokens(count) })
    }

    @Test
    fun bytesUseBinaryUnitsAndNeverReach1024OfOne() {
        val expected = mapOf(
            null to "0 B", -5L to "0 B", 0L to "0 B", 1_023L to "1023 B", 1_024L to "1.0 KiB", 1_536L to "1.5 KiB",
            10_188L to "9.9 KiB", 10_189L to "10 KiB", 20_480L to "20 KiB", 1_048_063L to "1023 KiB",
            1_048_064L to "1.0 MiB", 1_048_576L to "1.0 MiB", 5_368_709_120L to "5.0 GiB",
            Long.MAX_VALUE to "8388608 TiB",
        )
        assertEquals(expected, expected.mapValues { (size, _) -> formatBytes(size) })
    }

    @Test
    fun elapsedTimeKeepsTwoUnits() {
        val minute = 60_000L
        val hour = 60 * minute
        val expected = mapOf(
            null to "0s", -1L to "0s", 0L to "0s", 999L to "0s", 59_999L to "59s", minute to "1m 0s",
            hour - 1 to "59m 59s", hour to "1h 0m", 24 * hour - 1 to "23h 59m", 24 * hour to "1d 0h",
            76 * hour to "3d 4h",
        )
        assertEquals(expected, expected.mapValues { (millis, _) -> formatElapsed(millis) })
    }

    @Test
    fun preciseShowsATenthBelowTenSecondsAndCompactDropsZeroSeconds() {
        val precise = mapOf(0L to "0.0s", 2_199L to "2.1s", 9_999L to "9.9s", 10_000L to "10s", 61_000L to "1m 1s")
        assertEquals(precise, precise.mapValues { (millis, _) -> formatElapsed(millis, ElapsedStyle.Precise) })
        val compact = mapOf(0L to "0s", 120_000L to "2m", 121_000L to "2m 1s", 3_600_000L to "1h 0m")
        assertEquals(compact, compact.mapValues { (millis, _) -> formatElapsed(millis, ElapsedStyle.Compact) })
    }
}
