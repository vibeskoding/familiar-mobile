package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.fsm.FsmState
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.TranscriptItem

/** Why a conversation is still too long. */
public enum class CompactionFailure {
    /** The computer tried by itself and failed. */
    ComputerTried,

    /** There is nothing to compact: the conversation is a single exchange. */
    SingleExchange,

    /** It was compacted and the message is still too long. */
    StillTooLong,

    /** It did not finish. */
    Unfinished,
}

/** A message that failed and can be sent again as it was. */
public data class FailedPrompt(val text: String, val attachmentPaths: List<String> = emptyList())

/** Where the compaction of a session stands. */
public sealed interface CompactionState : FsmState {
    public data object Quiet : CompactionState

    /** A message failed as too long at [sinceMillis]; the computer may still compact by itself. */
    public data class TooLong(val record: Int, val prompt: FailedPrompt?, val sinceMillis: Long) : CompactionState

    /** The request was typed at [askedAtMillis]. [begun] once the session was seen busy with it. */
    public data class Running(val askedAtMillis: Long, val begun: Boolean = false, val idleSinceMillis: Long? = null) :
        CompactionState
}

/** What the watch asks for after a step. */
internal sealed interface CompactionAsk {
    /** Compact once, then send [prompt] again when it is known. */
    data class Compact(val record: Int, val prompt: FailedPrompt?) : CompactionAsk

    data object Ended : CompactionAsk

    data class Failed(val why: CompactionFailure) : CompactionAsk
}

internal data class CompactionStep(val watch: CompactionWatch, val ask: CompactionAsk? = null)

/**
 * Decides when a conversation is compacted without being asked (pattern: finite state machine). The rules are those of
 * familiar-vscode `src/core/auto-compact.js`: only after "Prompt is too long", only when the computer did not start by
 * itself, and one error gives at most one compaction. One rule is stricter: a message that was sent again after a
 * compaction and failed again is reported, because compacting for it over and over would never end. O(1) per step.
 */
public data class CompactionWatch(
    val state: CompactionState = CompactionState.Quiet,
    /** Transcript record of the last failure that was dealt with; records only grow, so an older one is done too. */
    val handledRecord: Int = NO_RECORD,
    /** The last message of the transcript, when a person typed it and it can be sent again. */
    val lastPrompt: FailedPrompt? = null,
    /** The message a compaction made room for, until the session answers. */
    val retried: FailedPrompt? = null,
) {
    /** True while no other message may go first. */
    val busy: Boolean get() = state !is CompactionState.Quiet

    internal fun asked(nowMillis: Long): CompactionWatch {
        val open = state as? CompactionState.TooLong
        return copy(
            state = CompactionState.Running(nowMillis),
            handledRecord = maxOf(handledRecord, open?.record ?: NO_RECORD),
        )
    }

    /** [sent] is the message the phone knows [item] to show, if any: it names files the transcript may not. */
    internal fun seen(item: TranscriptItem, sent: FailedPrompt?): CompactionStep = when (item) {
        is TranscriptItem.Prompt -> CompactionStep(movedOn().copy(lastPrompt = sent ?: sendableAgain(item)))

        // Text the computer's program or another agent wrote is never sent again in the person's name.
        is TranscriptItem.Notice, is TranscriptItem.Shell -> CompactionStep(copy(lastPrompt = null))

        is TranscriptItem.Reply, is TranscriptItem.ToolCall -> CompactionStep(movedOn().copy(retried = null))

        is TranscriptItem.Thinking -> CompactionStep(movedOn())

        is TranscriptItem.Compaction -> compacted()

        is TranscriptItem.Failure, is TranscriptItem.Interrupted, is TranscriptItem.Unsupported -> CompactionStep(this)
    }

    internal fun failed(failure: TranscriptItem.Failure, enabled: Boolean, nowMillis: Long): CompactionStep {
        val (record, text) = failure
        if (record <= handledRecord || !text.startsWith(TOO_LONG)) return CompactionStep(this)
        val handled = copy(state = CompactionState.Quiet, handledRecord = record)
        val why = when {
            state is CompactionState.Running -> CompactionFailure.StillTooLong
            computerTried.containsMatchIn(text) -> CompactionFailure.ComputerTried
            nothingToCompact.containsMatchIn(text) -> CompactionFailure.SingleExchange
            retried != null && retried == lastPrompt -> CompactionFailure.StillTooLong
            else -> null
        }
        return when {
            why != null -> CompactionStep(handled, CompactionAsk.Failed(why))
            !enabled -> CompactionStep(handled)
            else -> CompactionStep(copy(state = CompactionState.TooLong(record, lastPrompt, nowMillis)))
        }
    }

    internal fun ticked(turn: TurnState, enabled: Boolean, nowMillis: Long): CompactionStep = when (state) {
        CompactionState.Quiet -> CompactionStep(this)
        is CompactionState.TooLong -> ownCompaction(state, turn, enabled, nowMillis)
        is CompactionState.Running -> running(state, turn, nowMillis)
    }

    /** When [ticked] has something to say if nothing else happens, or null. */
    internal fun wakeAt(turn: TurnState): Long? = when (state) {
        CompactionState.Quiet -> null

        is CompactionState.TooLong ->
            (state.sinceMillis + PromptLimits.OWN_COMPACTION_MILLIS).takeIf { turn == TurnState.Idle }

        is CompactionState.Running -> state.idleSinceMillis?.let { deadline(state, it) }
    }

    private fun movedOn(): CompactionWatch {
        val open = state as? CompactionState.TooLong ?: return this
        return copy(state = CompactionState.Quiet, handledRecord = maxOf(handledRecord, open.record))
    }

    private fun compacted(): CompactionStep {
        val quiet = movedOn().copy(state = CompactionState.Quiet)
        return CompactionStep(quiet, CompactionAsk.Ended)
    }

    private fun ownCompaction(
        open: CompactionState.TooLong,
        turn: TurnState,
        enabled: Boolean,
        nowMillis: Long,
    ): CompactionStep {
        val quiet = copy(state = CompactionState.Quiet, handledRecord = open.record)
        val waits = turn != TurnState.Idle || nowMillis - open.sinceMillis < PromptLimits.OWN_COMPACTION_MILLIS
        return when {
            !enabled -> CompactionStep(quiet)
            waits -> CompactionStep(this)
            else -> CompactionStep(quiet.copy(retried = open.prompt), CompactionAsk.Compact(open.record, open.prompt))
        }
    }

    private fun running(open: CompactionState.Running, turn: TurnState, nowMillis: Long): CompactionStep {
        val since = open.idleSinceMillis ?: nowMillis
        return when (turn) {
            TurnState.Working, TurnState.Compacting ->
                CompactionStep(copy(state = open.copy(begun = true, idleSinceMillis = null)))

            // Waiting for the person or no connection: nothing is known, so nothing is given up.
            TurnState.WaitingForPerson, TurnState.Unknown ->
                CompactionStep(copy(state = open.copy(idleSinceMillis = null)))

            TurnState.Idle -> if (nowMillis < deadline(open, since)) {
                CompactionStep(copy(state = open.copy(idleSinceMillis = since)))
            } else {
                CompactionStep(copy(state = CompactionState.Quiet), CompactionAsk.Failed(CompactionFailure.Unfinished))
            }
        }
    }

    private fun deadline(open: CompactionState.Running, idleSince: Long): Long = idleSince +
        if (open.begun) PromptLimits.COMPACTION_IDLE_MILLIS else PromptLimits.COMPACTION_START_MILLIS

    /** A picture sent as data cannot be attached again from the transcript, so such a message is not repeated. */
    private fun sendableAgain(item: TranscriptItem.Prompt): FailedPrompt? =
        FailedPrompt(item.text, item.files + item.imagePaths)
            .takeIf { item.images == item.imagePaths.size && item.text.isNotBlank() }

    public companion object {
        /** No failure was dealt with yet. */
        public const val NO_RECORD: Int = -1

        private const val TOO_LONG = "Prompt is too long"
        private val computerTried = Regex("automatic compaction failed", RegexOption.IGNORE_CASE)
        private val nothingToCompact = Regex("single exchange|not enough messages", RegexOption.IGNORE_CASE)
    }
}
