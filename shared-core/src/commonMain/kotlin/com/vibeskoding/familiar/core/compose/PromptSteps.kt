package com.vibeskoding.familiar.core.compose

internal inline fun OutboxState.change(id: String, by: (OutgoingPrompt) -> OutgoingPrompt): OutboxState =
    copy(items = items.map { if (it.id == id) by(it) else it })

/** Back in the queue. A message the person sends again waits anew, so it is not expired at once. */
internal fun OutgoingPrompt.held(now: Long): OutgoingPrompt = copy(
    delivery = PromptDelivery.Held,
    hold = PromptHold.Turn,
    notSent = null,
    createdAtMillis = if (notSent == null) createdAtMillis else now,
)

internal fun OutgoingPrompt.sending(now: Long): OutgoingPrompt = copy(
    delivery = PromptDelivery.Sending,
    hold = if (hold == PromptHold.Start) hold else PromptHold.Turn,
    notSent = null,
    typedAtMillis = now,
)

internal fun OutgoingPrompt.unsent(why: NotSentReason): OutgoingPrompt =
    copy(delivery = PromptDelivery.NotSent, hold = PromptHold.Turn, notSent = why)
