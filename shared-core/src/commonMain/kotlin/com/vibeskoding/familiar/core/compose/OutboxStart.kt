package com.vibeskoding.familiar.core.compose

/** True while the message only waits for the session itself. */
internal val OutgoingPrompt.waitsForSession: Boolean get() = hold == PromptHold.Turn || hold == PromptHold.Start

/**
 * Starts the session for the messages that wait, when no process runs it: once for each message the person sent, all
 * waiting ones together (US-051.5). A message whose start ended without a process waits for the person.
 */
internal fun wake(state: OutboxState): OutboxState {
    if (!state.connected || !state.asleep || state.starting) return state
    val rest = state.withStarted { it.unsent(NotSentReason.NotStarted) }
    if (rest.next?.hold != PromptHold.Turn) return rest
    return rest.copy(starting = true, items = rest.items.map { if (it.isNew) it.copy(hold = PromptHold.Start) else it })
}

/** Without a connection nothing is known about the session, so the messages wait for the next one (US-051.6). */
internal fun notWoken(state: OutboxState): OutboxState {
    val told = state.copy(starting = false)
    return if (state.connected) {
        told.copy(items = told.items.map { if (it.isNew) it.copy(hold = PromptHold.Start) else it })
            .withStarted { it.unsent(NotSentReason.NotStarted) }
    } else {
        told.withStarted { it.copy(hold = PromptHold.Turn) }
    }
}

private val OutgoingPrompt.isNew: Boolean get() = delivery == PromptDelivery.Held && hold == PromptHold.Turn

/** Changes every waiting message the session was started for. */
private fun OutboxState.withStarted(by: (OutgoingPrompt) -> OutgoingPrompt): OutboxState = copy(
    items = items.map { if (it.delivery == PromptDelivery.Held && it.hold == PromptHold.Start) by(it) else it },
)
