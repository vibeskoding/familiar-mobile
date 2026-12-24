package com.vibeskoding.familiar.host.data

import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.fake.InMemorySettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class StoredProblemsTest {
    private val phoneState = InMemoryPhoneState()
    private val settings = InMemorySettings()
    private var now = 1_800_000_000_000L

    /** A new record is a new process: it shares only what the phone stores. */
    private fun TestScope.record() = StoredProblems(phoneState, settings, { now }, backgroundScope)

    @Test
    fun aProblemKeepsTheLastEightActionsBeforeIt() = runTest {
        val record = record()
        record.action(ReportAction.OpenSession)
        repeat(8) { record.action(ReportAction.Send) }
        record.problem(ProblemCode.SendFailed, ProblemState.Working, ProblemReason.Offline)
        record.action(ReportAction.AnswerCard)
        runCurrent()
        val problem = record.problems.first().single()
        assertEquals(List(8) { ReportAction.Send }, problem.actions)
        assertEquals(ProblemReason.Offline, problem.error)
        assertEquals(listOf(problem), record().problems.first())
    }

    @Test
    fun turningItOffDeletesTheRecordAndTurningItOnStartsEmpty() = runTest {
        val record = record()
        record.action(ReportAction.Send)
        record.problem(ProblemCode.SendFailed)
        runCurrent()
        assertEquals(1, record.problems.first().size)
        settings.set(Settings.problemReports, false)
        runCurrent()
        assertEquals(emptyList(), record.problems.first())
        record.problem(ProblemCode.StartFailed)
        runCurrent()
        settings.set(Settings.problemReports, true)
        runCurrent()
        assertEquals(emptyList(), record.problems.first())
        now += 1
        record.problem(ProblemCode.CardFailed)
        runCurrent()
        assertEquals(listOf(ProblemCode.CardFailed), record.problems.first().map { it.code })
        assertEquals(emptyList(), record.problems.first().single().actions)
    }

    @Test
    fun aRecordLeftFromBeforeIsDeletedWhenItIsOffAtTheStart() = runTest {
        record().problem(ProblemCode.LoadStuck)
        runCurrent()
        settings.set(Settings.problemReports, false)
        val next = record()
        runCurrent()
        assertEquals(emptyList(), next.problems.first())
    }

    @Test
    fun aBurstNeverStopsTheCallerNorTheDeletion() = runTest {
        val record = record()
        repeat(1_000) { record.problem(ProblemCode.TapWithoutEffect) }
        settings.set(Settings.problemReports, false)
        repeat(1_000) { record.problem(ProblemCode.TapWithoutEffect) }
        runCurrent()
        assertEquals(emptyList(), record.problems.first())
    }

    @Test
    fun anOldProblemIsNotShownEvenWhenNothingNewWasRecorded() = runTest {
        val record = record()
        record.problem(ProblemCode.AppClosed)
        runCurrent()
        now += 8L * 24 * 60 * 60 * 1_000
        assertEquals(emptyList(), record.problems.first())
    }
}
