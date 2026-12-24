package com.vibeskoding.familiar.app.data.composer

import com.vibeskoding.familiar.core.compose.NotSentReason
import com.vibeskoding.familiar.core.compose.OutboxEvent
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.composer.SendProblem
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.TypeError

/** Tells the [recorder] what the person sees go wrong with a message, in codes and never in text. */
internal class OutboxReport(private val recorder: () -> ProblemRecorder) {
    /** One event took the messages from [before] to [after]. O(messages). */
    fun stepped(event: OutboxEvent, before: OutboxState, after: OutboxState) {
        if (event is OutboxEvent.Send || event is OutboxEvent.SendNow) recorder().action(ReportAction.Send)
        val known = before.items.associate { it.id to it.notSent }
        after.items.filter { it.notSent != known[it.id] }.forEach { item ->
            when (item.notSent) {
                NotSentReason.Unconfirmed ->
                    recorder().problem(ProblemCode.SendUnconfirmed, stateOf(after), ProblemReason.Timeout)

                NotSentReason.Expired ->
                    recorder().problem(ProblemCode.SendFailed, stateOf(after), ProblemReason.Offline)

                NotSentReason.CompactionFailed -> recorder().problem(ProblemCode.SendFailed, stateOf(after))

                // [failed] has said so with its reason.
                NotSentReason.NotStarted, null -> Unit
            }
        }
    }

    /** Records [problem] unless the message only waits for the session, which is no failure. */
    fun failed(problem: SendProblem, outbox: OutboxState): Unit = when (problem) {
        SendProblem.NotStored -> recorder().problem(ProblemCode.SendFailed, stateOf(outbox))
        is SendProblem.NotStarted -> recorder().problem(ProblemCode.StartFailed, error = reasonOf(problem.error))
        is SendProblem.Refused -> refused(problem.error, stateOf(outbox))
    }

    private fun refused(error: TypeError, state: ProblemState?) {
        when (error) {
            // The message waits and goes by itself, or [stepped] records that its fate is unknown.
            TypeError.TurnRuns, TypeError.NotAtPrompt, TypeError.HeldElsewhere, TypeError.Uncertain -> Unit

            is TypeError.TypedElsewhere, TypeError.UnknownScreen, TypeError.NotOffered, TypeError.NothingToType,
            is TypeError.PassesLooserMode,
            -> recorder().problem(ProblemCode.SendFailed, state, ProblemReason.Refused)

            is TypeError.Host -> recorder().problem(ProblemCode.SendFailed, state, reasonOf(error.cause))
        }
    }
}

private fun stateOf(outbox: OutboxState): ProblemState? = when (outbox.turn) {
    TurnState.Working, TurnState.Compacting -> ProblemState.Working
    TurnState.WaitingForPerson -> ProblemState.WaitingForAnswer
    TurnState.Idle, TurnState.Unknown -> null
}

private fun reasonOf(error: WakeError): ProblemReason? = when (error) {
    WakeError.FolderGone -> ProblemReason.NotFound
    WakeError.HeldElsewhere, is WakeError.Copied -> ProblemReason.Refused
    is WakeError.Host -> reasonOf(error.cause)
}

private fun reasonOf(error: HostError): ProblemReason? = when (error) {
    HostError.NotConnected -> ProblemReason.Offline
    HostError.TimedOut -> ProblemReason.Timeout
    is HostError.NotFound -> ProblemReason.NotFound
    is HostError.Rejected, is HostError.Unsupported -> ProblemReason.Refused
    is HostError.Failed -> null
}
