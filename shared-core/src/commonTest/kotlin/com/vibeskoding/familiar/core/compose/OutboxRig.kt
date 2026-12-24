package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.TranscriptItem

/** Drives the outbox like the app does: it runs every wake-up in time order and records what would be typed. */
internal class OutboxRig(turn: TurnState = TurnState.Idle, connected: Boolean = true) {
    var state = OutboxState()
        private set
    var now = START
        private set
    val typed = mutableListOf<OutgoingPrompt>()
    private var wake: Long? = null
    private var record = 0

    /** How often a process was started for the session. */
    var starts = 0
        private set

    init {
        on(OutboxEvent.Connected(connected))
        on(OutboxEvent.Turn(turn))
    }

    fun on(event: OutboxEvent) {
        val step = Outbox.step(state, event, now)
        state = step.state
        wake = step.tickAtMillis
        if (step.startsSession) starts++
        step.type?.let { typed += it }
    }

    /** Lets [millis] pass and runs each wake-up at its own time. */
    fun pass(millis: Long) {
        val end = now + millis
        var rounds = 0
        while (true) {
            val at = wake?.takeIf { it <= end } ?: break
            check(rounds++ < MAX_ROUNDS) { "the outbox wakes itself without end" }
            now = maxOf(now, at)
            on(OutboxEvent.Tick)
        }
        now = end
    }

    fun turn(turn: TurnState) = on(OutboxEvent.Turn(turn))

    fun send(id: String, text: String = "text $id") = on(OutboxEvent.Send(prompt(id, text)))

    fun hold(id: String, text: String = "text $id") = on(OutboxEvent.Hold(prompt(id, text)))

    fun prompt(id: String, text: String) =
        OutgoingPrompt(id, text, kind = OutgoingPrompt.kindOf(text), createdAtMillis = now)

    /** The keys of the last typed message arrived. */
    fun arrives() = on(OutboxEvent.Typed(typed.last().id))

    fun showsPrompt(text: String) = shows { TranscriptItem.Prompt(it, text, 0, emptyList(), emptyList()) }

    fun shows(item: (Int) -> TranscriptItem) = on(OutboxEvent.Seen(item(record++)))

    fun fails(text: String = "Prompt is too long") = shows { TranscriptItem.Failure(it, text) }

    /** [text] was typed on the computer and failed as too long; the session is idle again. */
    fun failsFor(text: String, error: String = "Prompt is too long") {
        showsPrompt(text)
        turn(TurnState.Working)
        fails(error)
        turn(TurnState.Idle)
    }

    val typedTexts get() = typed.map { it.typedText }
    val deliveries get() = state.items.map { it.id to it.delivery }

    companion object {
        const val START = 1_000_000L
        private const val MAX_ROUNDS = 1_000
    }
}
