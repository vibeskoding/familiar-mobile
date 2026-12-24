package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ChatProblemsTest {
    private val recorded = mutableListOf<Pair<ProblemCode, ProblemReason?>>()
    private val states = MutableStateFlow<ChatState>(ChatState.Loading)

    private val recorder = object : ProblemRecorder {
        override fun problem(code: ProblemCode, state: ProblemState?, error: ProblemReason?) {
            recorded += code to error
        }

        override fun action(action: ReportAction) = Unit
    }

    private fun TestScope.record() =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { recordProblems(states, recorder) }

    @Test
    fun loadingForHalfAMinuteIsStuck() = runTest {
        record()
        advanceTimeBy(30.seconds)
        assertEquals(emptyList(), recorded)
        advanceTimeBy(1.milliseconds)
        assertEquals(listOf<Pair<ProblemCode, ProblemReason?>>(ProblemCode.LoadStuck to null), recorded)
    }

    @Test
    fun aConversationThatOpensInTimeIsNoProblem() = runTest {
        record()
        advanceTimeBy(29.seconds)
        states.value = ChatState.Empty
        advanceTimeBy(60.seconds)
        states.value = ChatState.Failed(ChatProblem.NotConnected)
        assertEquals(emptyList(), recorded)
    }

    @Test
    fun aProblemIsRecordedOnceWithItsReason() = runTest {
        record()
        states.value = ChatState.Failed(ChatProblem.NotFound)
        states.value = ChatState.Content(emptyList(), Older.None, ChatProblem.TooSlow)
        states.value = ChatState.Content(emptyList(), Older.More, ChatProblem.TooSlow)
        states.value = ChatState.Failed(ChatProblem.Other)
        val expected = listOf(ProblemReason.NotFound, ProblemReason.Timeout, null)
        assertEquals(expected.map { ProblemCode.TranscriptFailed to it }, recorded)
    }
}
