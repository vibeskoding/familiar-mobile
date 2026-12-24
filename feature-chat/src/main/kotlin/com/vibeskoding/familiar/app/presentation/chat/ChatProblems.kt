package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Duration.Companion.seconds

/** A conversation that still loads after this is stuck; [ProblemCode.LoadStuck] names the same time. */
private val STUCK = 30.seconds

/** What of the state a report cares about: whether it loads, and why it does not. */
private data class Trouble(val isLoading: Boolean, val problem: ChatProblem?)

/** Records what goes wrong with the conversation whose [states] are shown, until it is cancelled. Never its text. */
internal suspend fun recordProblems(states: Flow<ChatState>, recorder: ProblemRecorder) {
    states.map(::troubleOf).distinctUntilChanged().collectLatest { trouble ->
        if (trouble.isLoading) {
            delay(STUCK)
            recorder.problem(ProblemCode.LoadStuck)
        }
        trouble.problem?.let { recorder.record(it) }
    }
}

private fun troubleOf(state: ChatState): Trouble = when (state) {
    ChatState.Loading -> Trouble(isLoading = true, problem = null)
    is ChatState.Failed -> Trouble(isLoading = false, state.problem)
    ChatState.Empty -> Trouble(isLoading = false, problem = null)
    is ChatState.Content -> Trouble(isLoading = false, state.problem)
}

/** A lost connection is the connection's own problem and is recorded there. */
private fun ProblemRecorder.record(problem: ChatProblem) = when (problem) {
    ChatProblem.NotConnected -> Unit
    ChatProblem.NotFound -> problem(ProblemCode.TranscriptFailed, error = ProblemReason.NotFound)
    ChatProblem.TooSlow -> problem(ProblemCode.TranscriptFailed, error = ProblemReason.Timeout)
    ChatProblem.Other -> problem(ProblemCode.TranscriptFailed)
}
