package com.vibeskoding.familiar.core.transcript

import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionState
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.session.stateOf

private const val STATUS_IDLE = "idle"
private const val STATE_BLOCKED = "blocked"

/** Whether a turn runs, as far as the transcript says; [Unsaid] when its last line can mean both. */
public enum class TurnPhase { Unsaid, Running, Ended }

/**
 * What a conversation proves so far, folded over its signals (pattern: finite state machine). [openCalls] are the
 * tool calls of the running turn without a result, oldest first, and [turn] is that turn; [lastAtMillis] is the
 * computer's time of the last signal.
 */
public data class ConversationProgress(
    val phase: TurnPhase = TurnPhase.Unsaid,
    val openCalls: Map<String, ToolKind> = emptyMap(),
    val turn: RunningTurn? = null,
    val context: ContextUse? = null,
    val lastAtMillis: Long? = null,
) {
    /** The progress after [signals], oldest first. O(number of signals), amortised. */
    public fun after(signals: List<ConversationSignal>): ConversationProgress {
        val calls = openCalls.toMutableMap()
        var phase = phase
        var context = context
        var turn = turn
        for (signal in signals) {
            when (signal) {
                is ConversationSignal.Prompted -> {
                    phase = TurnPhase.Running
                    turn = turn ?: RunningTurn(signal.atMillis)
                }

                is ConversationSignal.Called -> {
                    phase = TurnPhase.Running
                    calls[signal.callId] = signal.kind
                }

                is ConversationSignal.Answered -> {
                    phase = TurnPhase.Running
                    calls -= signal.callId
                }

                is ConversationSignal.Wrote -> phase = TurnPhase.Unsaid

                is ConversationSignal.Ended -> {
                    phase = TurnPhase.Ended
                    turn = null
                    calls.clear()
                }

                is ConversationSignal.Spent -> turn = turn?.after(signal)

                is ConversationSignal.Filled -> context = signal.use
            }
        }
        val lastAt = signals.lastOrNull { it.atMillis != null }?.atMillis ?: lastAtMillis
        return ConversationProgress(phase, calls, turn, context, lastAt)
    }
}

/**
 * What a session does now, from the computer's list ([row]) and its conversation ([progress], `null` while nobody
 * reads it). The list proves that a session waits, works or is idle but is a moment late; the conversation is faster
 * and never says why a call has no result. So [TurnState.Idle] needs both to agree, and every doubt is
 * [TurnState.Unknown]. [TurnState.Compacting] is never proven here: the transcript names a compaction only when it is
 * over. O(1).
 */
public fun turnStateOf(row: SessionRow?, progress: ConversationProgress?): TurnState {
    if (row == null) return TurnState.Unknown
    val job = jobStateOf(row)
    return when {
        awaitsNextMessage(row) -> idleOr(row, progress)
        job == SessionState.Waiting -> TurnState.WaitingForPerson
        isIdle(row, job) -> idleOr(row, progress)
        job == SessionState.Working -> TurnState.Working
        else -> TurnState.Unknown
    }
}

/** The state of the work itself, whoever shows or started the session. */
private fun jobStateOf(row: SessionRow): SessionState = stateOf(
    row.copy(kind = SessionRow.KIND_BACKGROUND, inPanel = false, inOtherWindow = false, continued = false),
)

/**
 * The list calls a running session that only waits for its next message blocked and idle (seen on CLI 2.1.348).
 * [stateOf] shows it as waiting, but no dialog is open: for one, the list names what it waits for or says waiting.
 */
private fun awaitsNextMessage(row: SessionRow): Boolean =
    row.hasProcess && row.state == STATE_BLOCKED && row.status == STATUS_IDLE && row.waitingFor.isNullOrEmpty()

/** A job that ended takes a message, which starts it again; a saved conversation without a process does not. */
private fun isIdle(row: SessionRow, job: SessionState): Boolean = when {
    row.state == null && row.status == STATUS_IDLE -> true
    job == SessionState.Done || job == SessionState.Stopped -> row.kind == SessionRow.KIND_BACKGROUND || row.hasProcess
    else -> false
}

private fun idleOr(row: SessionRow, progress: ConversationProgress?): TurnState = when {
    progress == null || progress.phase != TurnPhase.Running || isOver(row, progress) -> TurnState.Idle
    progress.openCalls.isEmpty() -> TurnState.Working
    else -> TurnState.Unknown
}

/** The process that wrote the last line is gone, so nothing of its turn runs any more. */
private fun isOver(row: SessionRow, progress: ConversationProgress): Boolean {
    val startedAt = row.startedAt
    val lastAt = progress.lastAtMillis
    return !row.hasProcess || (startedAt != null && lastAt != null && startedAt > lastAt)
}
