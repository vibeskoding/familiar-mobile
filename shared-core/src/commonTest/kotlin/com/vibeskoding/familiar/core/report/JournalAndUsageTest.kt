package com.vibeskoding.familiar.core.report

import kotlin.test.Test
import kotlin.test.assertEquals

class JournalAndUsageTest {
    private val line = JournalLine(5, JournalKind.Problem, ProblemCode.SendFailed, ProblemReason.Timeout)

    @Test
    fun theLogReadsWhatItWrote() {
        val lines = listOf(line, JournalLine(6, JournalKind.Action, action = ReportAction.Send))
        assertEquals(lines, JournalText.read(JournalText.write(lines)))
    }

    @Test
    fun aBrokenLineIsLeftOutAndAnUnknownWordIsDropped() {
        assertEquals(emptyList(), JournalText.read(""))
        assertEquals(emptyList(), JournalText.read("x problem - - -\n5 nothing - - -\n5 problem"))
        val unknown = JournalText.read("5 problem my-secret-host - -").single()
        assertEquals(JournalLine(5, JournalKind.Problem), unknown)
    }

    @Test
    fun aWeekHasSevenDaysAndOlderOnesLeaveTheList() {
        val usage = (1L..9L).fold(UsageCounters()) { counted, day -> counted.used(day).used(day) }
        assertEquals(9, usage.daysUsed)
        assertEquals((3L..9L).toList(), usage.recentDays)
        assertEquals(7, usage.daysInLastWeek(9))
        assertEquals(1, usage.daysInLastWeek(15))
        assertEquals(0, usage.daysInLastWeek(16))
    }

    @Test
    fun theCountersReadWhatTheyWrote() {
        val usage = UsageCounters(3, listOf(1, 2), 1, 2, 4, 5, 6)
        assertEquals(usage, UsageCounters.read(usage.toText()))
        assertEquals(UsageCounters(), UsageCounters.read(UsageCounters().toText()))
        assertEquals(UsageCounters(), UsageCounters.read(null))
        assertEquals(UsageCounters(), UsageCounters.read("garbage"))
    }
}
