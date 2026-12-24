package com.vibeskoding.familiar.core.compose

/**
 * The rules of the messages of one session (pattern: pure reducer; the caller types, stores and keeps time).
 *
 * - A message leaves [PromptDelivery.Held] once: it is [PromptDelivery.Sending] before the first key, and only a proof
 *   that nothing was typed puts it back. An unknown fate waits for the person, so nothing is ever sent twice.
 * - A message leaves the list only when the transcript shows it or the person removes it, so nothing is ever lost.
 * - One held message goes for each time the session is free; order is kept.
 *
 * O(items) time for each event.
 */
public object Outbox {
    /** Applies [event] at [nowMillis]. */
    public fun step(state: OutboxState, event: OutboxEvent, nowMillis: Long): OutboxStep {
        val told = apply(state, event, nowMillis).withoutLateCommands()
        val sentByPerson = told.items.sendingSince(state)
        val settled = settle(told, nowMillis)
        if (sentByPerson != null) return OutboxStep(settled, sentByPerson, tickAt(settled))
        val woken = wake(settled)
        val released = release(woken, nowMillis)
        return OutboxStep(
            state = released,
            type = released.items.sendingSince(woken),
            tickAtMillis = tickAt(released),
            startsSession = released.starting && !settled.starting,
        )
    }

    /**
     * The state after a restart from the stored [items]. What was on its way may have arrived, and the transcript
     * before now is not read here, so it waits for the person.
     */
    public fun restore(items: List<OutgoingPrompt>, handledRecord: Int): OutboxState {
        val compactionWaits = items.any { it.kind == PromptKind.Compaction && it.delivery == PromptDelivery.Held }
        val restored = items.mapNotNull { item ->
            when {
                item.kind == PromptKind.Compaction && item.delivery != PromptDelivery.Held -> null

                item.inFlight -> item.unsent(NotSentReason.Unconfirmed)

                item.hold == PromptHold.Compaction && !compactionWaits -> item.unsent(NotSentReason.CompactionFailed)

                // A command that ran long after it was written could do harm (US-174.5).
                item.kind == PromptKind.Shell && item.delivery == PromptDelivery.Held ->
                    item.copy(hold = PromptHold.Person)

                // The start may have been cut short with the app; a session that runs is not started twice.
                item.hold == PromptHold.Start -> item.copy(hold = PromptHold.Turn)

                else -> item
            }
        }
        return OutboxState(items = restored, compaction = CompactionWatch(handledRecord = handledRecord))
    }

    private fun apply(state: OutboxState, event: OutboxEvent, now: Long): OutboxState = when (event) {
        is OutboxEvent.Send -> sendNow(add(state, event.prompt), event.prompt.id, now)

        is OutboxEvent.Hold -> add(state, event.prompt)

        is OutboxEvent.SendNow -> sendNow(state, event.id, now)

        is OutboxEvent.Edit -> state.change(event.id) {
            // The new text was never typed, so no record of the old one may take this message off the list.
            val edited = it.copy(text = event.text, typedAtMillis = null)
            val fixed = it.inFlight || it.kind == PromptKind.Compaction || event.text.isBlank()
            val refused = edited.bar != null || bareCommandOf(edited.typedText) != null
            if (fixed || it.text == event.text || refused) it else edited
        }

        is OutboxEvent.Remove -> remove(state, event.id)

        is OutboxEvent.Typed -> typed(state, event.id, now)

        is OutboxEvent.Refused -> refused(if (event.wasTyped) state else untyped(state, event.id), event.id, now)

        // Every such answer ends a try before its first key.
        is OutboxEvent.Impossible -> untyped(state, event.id).change(event.id) {
            it.held(now).copy(hold = PromptHold.Person)
        }

        is OutboxEvent.Uncertain -> uncertain(state, event.id, now)

        is OutboxEvent.Seen -> seen(state, event.item, now)

        is OutboxEvent.Turn -> state.copy(turn = event.turn).unpausedUnless(state.turn == event.turn)

        is OutboxEvent.Connected ->
            state.copy(connected = event.connected).unpausedUnless(state.connected == event.connected)

        is OutboxEvent.Asleep -> state.copy(asleep = event.asleep)

        OutboxEvent.Woken -> state.copy(starting = false, asleep = false)

        OutboxEvent.NotWoken -> notWoken(state)

        is OutboxEvent.AutoCompact -> state.copy(autoCompact = event.enabled)

        OutboxEvent.Tick -> state
    }

    /** The message that started [PromptDelivery.Sending] since [before]; one event starts at most one. */
    private fun List<OutgoingPrompt>.sendingSince(before: OutboxState): OutgoingPrompt? {
        val earlier = before.items.filter { it.delivery == PromptDelivery.Sending }.mapTo(HashSet()) { it.id }
        return find { it.delivery == PromptDelivery.Sending && it.id !in earlier }
    }
}
