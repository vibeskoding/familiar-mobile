package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ConnectionProblemsTest {
    private class Recorder : ProblemRecorder {
        val entries = mutableListOf<Pair<ProblemCode, ProblemReason?>>()

        override fun problem(code: ProblemCode, state: ProblemState?, error: ProblemReason?) {
            entries += code to error
        }

        override fun action(action: ReportAction) = Unit
    }

    private val recorder = Recorder()
    private val key = HostKey("ssh-ed25519", byteArrayOf(1))

    private suspend fun record(vararg problems: Map<Long, ConnectError>) =
        recordProblems(flowOf(*problems), recorder).let { recorder.entries.toList() }

    @Test
    fun aReasonIsNotedOnceUntilTheComputerWasReached() = runTest {
        val timedOut = mapOf(1L to ConnectError.TimedOut)
        val lost = ProblemCode.ConnectionLost to ProblemReason.Timeout
        assertEquals(listOf(lost, lost), record(timedOut, timedOut, emptyMap(), timedOut))
    }

    @Test
    fun eachComputerAndEachNewReasonCounts() = runTest {
        val both = mapOf(1L to ConnectError.Refused, 2L to ConnectError.NoRoute)
        val expected = listOf(ProblemReason.Refused, ProblemReason.Offline, ProblemReason.Auth)
        val noted = record(both, both + (1L to ConnectError.SignInRefused))
        assertEquals(expected.map { ProblemCode.ConnectionLost to it }, noted)
    }

    @Test
    fun aChangedIdentityHasItsOwnCodeAndAFirstContactIsNoProblem() = runTest {
        val noted = record(
            mapOf(1L to ConnectError.UnverifiedIdentity(key)),
            mapOf(1L to ConnectError.IdentityChanged(key, HostKey("ssh-ed25519", byteArrayOf(2)))),
        )
        assertEquals(listOf<Pair<ProblemCode, ProblemReason?>>(ProblemCode.HostKeyChanged to null), noted)
    }
}
