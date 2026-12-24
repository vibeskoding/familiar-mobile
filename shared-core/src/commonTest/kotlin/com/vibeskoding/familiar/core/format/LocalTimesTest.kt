package com.vibeskoding.familiar.core.format

import kotlin.test.Test
import kotlin.test.assertEquals

class LocalTimesTest {
    private fun at(minutes: Int) = LocalTimes { minutes }

    @Test
    fun aMomentIsShownInTheZoneWithItsOffset() {
        val moment = 1_795_817_280_000L
        assertEquals("2026-11-27 22:08 +00:00", at(0).dateTime(moment))
        assertEquals("2026-11-28 05:08 +07:00", at(7 * 60).dateTime(moment))
        assertEquals("2026-11-27 18:38 -03:30", at(-210).dateTime(moment))
        assertEquals("2026-11-28 03:53 +05:45", at(345).dateTime(moment))
    }

    @Test
    fun theOffsetIsTheOneOfThatMomentAcrossADaylightSavingChange() {
        val change = 1_774_746_000_000L
        val berlin = LocalTimes { moment -> if (moment < change) 60 else 120 }
        assertEquals("2026-03-29 01:59 +01:00", berlin.dateTime(change - 1))
        assertEquals("2026-03-29 03:00 +02:00", berlin.dateTime(change))
    }

    @Test
    fun theDateIsRightAroundLeapDaysYearsAndTheEpoch() {
        val days = mapOf(
            -1L to "1969-12-31", 0L to "1970-01-01", 58L to "1970-02-28", 59L to "1970-03-01", 789L to "1972-02-29",
            11_016L to "2000-02-29", 11_017L to "2000-03-01", 19_722L to "2023-12-31", 19_723L to "2024-01-01",
            19_782L to "2024-02-29", 47_540L to "2100-02-28", 47_541L to "2100-03-01",
        )
        assertEquals(days, days.mapValues { (day, _) -> at(0).date(day * 86_400_000L) })
    }

    @Test
    fun theLastMillisecondOfAMinuteBelongsToIt() {
        assertEquals("00:00", at(0).time(59_999L))
        assertEquals("00:01", at(0).time(60_000L))
        assertEquals("23:59", at(0).time(-1L))
    }
}
