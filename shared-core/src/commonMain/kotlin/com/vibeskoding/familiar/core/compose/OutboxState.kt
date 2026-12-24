package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState

/** Why the next held message does not go out by itself now. */
public enum class QueueBlock {
    Offline,

    /** No process runs the session; the next message starts one. */
    Asleep,

    /** It is not known what the session does. */
    Unknown,
    Working,

    /** A card or a dialog waits for the person; typed text could answer it. */
    Card,
    Compacting,

    /** An earlier message is not in the transcript yet. */
    InFlight,

    /** The next message goes only when the person sends it. */
    Person,
}

/** Everything the phone knows about the messages of one session on their way to the computer. */
public data class OutboxState(
    /** Messages the transcript does not show yet, in sending order. */
    val items: List<OutgoingPrompt> = emptyList(),
    val turn: TurnState = TurnState.Unknown,
    val connected: Boolean = false,
    /** True when it is known that no process runs the session. */
    val asleep: Boolean = false,
    /** A process is being started for the session. */
    val starting: Boolean = false,
    val autoCompact: Boolean = true,
    val compaction: CompactionWatch = CompactionWatch(),
    /** The last compaction that failed, until the next message is typed. */
    val compactionFailure: CompactionFailure? = null,
    /** Since when the session is idle and connected, or null. */
    val idleSinceMillis: Long? = null,
    /** Since when nothing blocks the next held message, or null. */
    val freeSinceMillis: Long? = null,
    /** No held message goes by itself before this time: the session refused one although it looked idle. */
    val pausedUntilMillis: Long = 0,
    val refusals: Int = 0,
    /** A message was typed and its turn may still run, so the session is worth watching. */
    val turnOpen: Boolean = false,
    /** The last prompt of the transcript while nothing followed it; the program may have put it back into its box. */
    val unanswered: String? = null,
) {
    /** The next message that may go out by itself: the oldest one that does not wait for an answer about its fate. */
    public val next: OutgoingPrompt? get() = items.firstOrNull { it.delivery == PromptDelivery.Held }

    /** Why nothing may be typed into the session, or null. A running turn is no reason: it reads what is typed. */
    public val typingBlock: QueueBlock?
        get() = when {
            !connected -> QueueBlock.Offline

            asleep || starting -> QueueBlock.Asleep

            compaction.state is CompactionState.Running -> QueueBlock.Compacting

            else -> when (turn) {
                TurnState.Idle, TurnState.Working -> null
                TurnState.WaitingForPerson -> QueueBlock.Card
                TurnState.Compacting -> QueueBlock.Compacting
                TurnState.Unknown -> QueueBlock.Unknown
            }
        }

    /** True when a compaction is about to run: other messages wait behind it. A running turn still reads them. */
    internal val compactsNext: Boolean
        get() = items.any { item ->
            val goesNext = item.delivery == PromptDelivery.Held && item.waitsForSession
            item.kind == PromptKind.Compaction && (item.inFlight || (goesNext && turn != TurnState.Working))
        }

    /** Why [next] does not go by itself, or null when it does. */
    public val queueBlock: QueueBlock?
        get() = typingBlock ?: when {
            turn == TurnState.Working -> QueueBlock.Working
            compaction.busy || next?.hold == PromptHold.Compaction -> QueueBlock.Compacting
            items.any(OutgoingPrompt::inFlight) -> QueueBlock.InFlight
            next?.hold == PromptHold.Person -> QueueBlock.Person
            else -> null
        }

    /** True when nothing happens by itself any more, so the session need not be followed while nobody looks at it. */
    public val atRest: Boolean
        get() = (next == null || next?.hold == PromptHold.Person) && items.none(OutgoingPrompt::inFlight) &&
            !compaction.busy && !turnOpen
}
