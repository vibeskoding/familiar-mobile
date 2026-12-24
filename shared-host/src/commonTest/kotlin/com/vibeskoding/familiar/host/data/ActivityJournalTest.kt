package com.vibeskoding.familiar.host.data

import com.vibeskoding.familiar.core.report.JournalKind
import com.vibeskoding.familiar.core.report.JournalText
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.report.UsageCounters
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityJournalTest {
    private val phoneState = InMemoryPhoneState()
    private var now = 1_800_000_000_000L
    private var day = 20_000L
    private val passedOn = mutableListOf<String>()
    private val next = object : ProblemRecorder {
        override fun problem(code: ProblemCode, state: ProblemState?, error: ProblemReason?) {
            passedOn += code.key
        }

        override fun action(action: ReportAction) {
            passedOn += action.key
        }
    }

    private fun TestScope.journal() = ActivityJournal(phoneState, { now }, { day }, backgroundScope, next)

    @Test
    fun whatHappensIsLoggedCountedAndPassedOn() = runTest {
        val journal = journal()
        journal.opened()
        journal.action(ReportAction.Send)
        journal.action(ReportAction.AnswerCard)
        journal.action(ReportAction.OpenSession)
        journal.action(ReportAction.NewChat)
        journal.problem(ProblemCode.ConnectionLost, error = ProblemReason.Offline)
        runCurrent()
        assertEquals(6, journal.lines().size)
        assertEquals(JournalKind.Opened, journal.lines().first().kind)
        assertEquals(ProblemReason.Offline, journal.lines().last().reason)
        assertEquals(listOf("composer.send", "card.answer", "session.open", "chat.new", "connect.lost"), passedOn)
        val usage = journal().usage.first()
        assertEquals(1, usage.daysUsed)
        assertEquals(1, usage.messagesSent)
        assertEquals(1, usage.cardsAnswered)
        assertEquals(1, usage.sessionsOpened)
        assertEquals(1, usage.crashFreeDays)
    }

    @Test
    fun aDayWithACrashIsNotCrashFree() = runTest {
        val journal = journal()
        journal.opened()
        day += 1
        journal.opened()
        journal.problem(ProblemCode.AppClosed)
        journal.problem(ProblemCode.AppClosed)
        runCurrent()
        val usage = journal.usage.first()
        assertEquals(2, usage.daysUsed)
        assertEquals(1, usage.crashFreeDays)
    }

    @Test
    fun theLogKeepsItsNewestLines() = runTest {
        val journal = journal()
        journal.opened()
        runCurrent()
        repeat(JournalText.MAX_LINES) {
            now += 1
            journal.action(ReportAction.Send)
            runCurrent()
        }
        val lines = journal.lines()
        assertEquals(JournalText.MAX_LINES, lines.size)
        assertEquals(JournalKind.Action, lines.first().kind)
        assertEquals(now, lines.last().atMillis)
    }

    @Test
    fun resettingSetsEveryNumberToZeroAndKeepsTheLog() = runTest {
        val journal = journal()
        journal.action(ReportAction.Send)
        journal.resetUsage()
        runCurrent()
        assertEquals(UsageCounters(), journal.usage.first())
        assertEquals(1, journal.lines().size)
    }
}
