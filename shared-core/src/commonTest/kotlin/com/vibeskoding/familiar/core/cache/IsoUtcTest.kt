package com.vibeskoding.familiar.core.cache

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IsoUtcTest {
    private fun ms(text: String): Long? = IsoUtc.parseMillis(text)

    @Test
    fun readsTheEpochAndOrdinaryTimestamps() {
        assertEquals(0L, ms("1970-01-01T00:00:00Z"))
        assertEquals(1_797_933_600_000L, ms("2026-12-22T10:00:00.000Z"))
        assertEquals(-1000L, ms("1969-12-31T23:59:59Z"))
        assertEquals(253_402_300_799_999L, ms("9999-12-31T23:59:59.999Z"))
    }

    @Test
    fun theFractionIsCutToMillisecondsNeverRounded() {
        val base = 1_797_933_600_000L
        assertEquals(base + 500, ms("2026-12-22T10:00:00.5Z"))
        assertEquals(base + 120, ms("2026-12-22T10:00:00.12Z"))
        assertEquals(base, ms("2026-12-22T10:00:00.0009Z"))
        assertEquals(base + 123, ms("2026-12-22T10:00:00.123999999Z"))
    }

    @Test
    fun leapDaysFollowTheGregorianRule() {
        assertEquals(1_709_164_800_000L, ms("2024-02-29T00:00:00Z"))
        assertEquals(951_782_400_000L, ms("2000-02-29T00:00:00Z"))
        assertNull(ms("2023-02-29T00:00:00Z"))
        assertNull(ms("1900-02-29T00:00:00Z"))
    }

    @Test
    fun impossibleDatesAndTimesAreNotTimestamps() {
        val bad = listOf(
            "2026-02-30T10:00:00Z", "2026-04-31T10:00:00Z", "2026-00-10T10:00:00Z", "2026-13-10T10:00:00Z",
            "2026-12-00T10:00:00Z", "2026-12-32T10:00:00Z", "2026-12-22T24:00:00Z", "2026-12-22T10:60:00Z",
            "2026-12-22T10:00:60Z",
        )
        for (text in bad) assertNull(ms(text), text)
    }

    @Test
    fun anyOtherShapeIsNotATimestamp() {
        val bad = listOf(
            "", "yesterday", "2026-12-22", "2026-12-22T10:00Z", "2026-12-22T10:00:00", "2026-12-22T10:00:00+07:00",
            "2026-12-22T10:00:00.000+00:00", "2026-12-22 10:00:00Z", "2026-12-22t10:00:00Z", "2026-12-22T10:00:00z",
            "2026-12-22T10:00:00.Z", "2026-12-22T10:00:00.1234567890Z",
            "2026-12-22T10:00:00Z ", " 2026-12-22T10:00:00Z",
            "2026-12-22T10:00:00ZZ", "26-12-22T10:00:00Z", "2026/12/22T10:00:00Z", "2026-12-22T1O:00:00Z",
            "\u0662\u0660\u0662\u0666-12-22T10:00:00Z", "2026-12-22T10:00:00,5Z", "-2026-12-22T10:00:00Z",
        )
        for (text in bad) assertNull(ms(text), text)
    }
}
