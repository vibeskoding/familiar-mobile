package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.TranscriptItem

/** Something that happened to the messages of one session. */
public sealed interface OutboxEvent {
    /** The person sent [prompt]: it goes at once, or waits while nothing may be typed. */
    public data class Send(val prompt: OutgoingPrompt) : OutboxEvent

    /** The person put [prompt] into the queue. */
    public data class Hold(val prompt: OutgoingPrompt) : OutboxEvent

    /** The person sends a waiting message now, or an unsent one again. */
    public data class SendNow(val id: String) : OutboxEvent

    /** The person changed the text of a waiting message. A text with a [PromptBar] changes nothing. */
    public data class Edit(val id: String, val text: String) : OutboxEvent

    /** The person took a message out that is not on its way. */
    public data class Remove(val id: String) : OutboxEvent

    /** The message was typed and submitted. */
    public data class Typed(val id: String) : OutboxEvent

    /** Nothing was typed; it is tried again later. */
    public data class Refused(val id: String, val wasTyped: Boolean = true) : OutboxEvent

    /** Nothing was typed and trying again cannot help; the message waits for the person. */
    public data class Impossible(val id: String) : OutboxEvent

    /** The connection broke while it was typed. */
    public data class Uncertain(val id: String) : OutboxEvent

    /** The transcript gained [item]. */
    public data class Seen(val item: TranscriptItem) : OutboxEvent

    public data class Turn(val turn: TurnState) : OutboxEvent

    /** Whether the session has no process that could take a message. */
    public data class Asleep(val asleep: Boolean) : OutboxEvent

    /** A process runs the session now. */
    public data object Woken : OutboxEvent

    /** No process could be started for the session. */
    public data object NotWoken : OutboxEvent

    public data class Connected(val connected: Boolean) : OutboxEvent

    public data class AutoCompact(val enabled: Boolean) : OutboxEvent

    /** Time passed. */
    public data object Tick : OutboxEvent
}

/**
 * The result of one event: type [type] now if it is not null, and send a [OutboxEvent.Tick] at [tickAtMillis]. When
 * [startsSession] is true, start a process for the session and tell [OutboxEvent.Woken] or [OutboxEvent.NotWoken].
 */
public data class OutboxStep(
    val state: OutboxState,
    val type: OutgoingPrompt?,
    val tickAtMillis: Long?,
    val startsSession: Boolean = false,
)
