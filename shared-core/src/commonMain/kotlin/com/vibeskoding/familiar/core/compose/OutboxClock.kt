package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState

/** Applies what time alone decides, and notes since when the session is idle and free. */
internal fun settle(state: OutboxState, now: Long): OutboxState {
    val idle = state.connected && state.turn == TurnState.Idle
    val idleSince = if (idle) state.idleSinceMillis ?: now else null
    val shownTurn = if (state.connected) state.turn else TurnState.Unknown
    val watched = state.copy(idleSinceMillis = idleSince)
        .after(state.compaction.ticked(shownTurn, state.autoCompact, now), now)
    val aged = watched.copy(items = watched.items.map { aged(it, idleSince, now) })
    val turnOver = idleSince != null && now - idleSince >= PromptLimits.CONFIRM_MILLIS
    return aged.copy(
        freeSinceMillis = if (aged.next != null && aged.queueBlock == null) state.freeSinceMillis ?: now else null,
        turnOpen = aged.turnOpen && !turnOver,
    )
}

internal fun aged(item: OutgoingPrompt, idleSince: Long?, now: Long): OutgoingPrompt {
    val confirmBy = confirmBy(item, idleSince)
    return when {
        confirmBy != null && now >= confirmBy -> item.unsent(NotSentReason.Unconfirmed)

        item.delivery == PromptDelivery.Held && now - item.createdAtMillis > PromptLimits.HOLD_MILLIS ->
            item.unsent(NotSentReason.Expired)

        else -> item
    }
}

internal fun confirmBy(item: OutgoingPrompt, idleSince: Long?): Long? =
    if (item.delivery == PromptDelivery.Sent && idleSince != null) {
        maxOf(item.typedAtMillis ?: 0, idleSince) + PromptLimits.CONFIRM_MILLIS
    } else {
        null
    }

internal fun release(state: OutboxState, now: Long): OutboxState {
    val head = state.next
    val at = releaseAt(state)
    if (head == null || at == null || now < at) return state
    return state.change(head.id) { it.sending(now) }.copy(freeSinceMillis = null)
}

internal fun releaseAt(state: OutboxState): Long? =
    state.freeSinceMillis?.let { maxOf(it + PromptLimits.SETTLE_MILLIS, state.pausedUntilMillis) }

internal fun tickAt(state: OutboxState): Long? {
    val items = state.items.mapNotNull { item ->
        if (item.delivery == PromptDelivery.Held) {
            item.createdAtMillis + PromptLimits.HOLD_MILLIS + 1
        } else {
            confirmBy(item, state.idleSinceMillis)
        }
    }
    val turnOver = state.idleSinceMillis?.takeIf { state.turnOpen }?.plus(PromptLimits.CONFIRM_MILLIS)
    val shownTurn = if (state.connected) state.turn else TurnState.Unknown
    return (items + listOfNotNull(releaseAt(state), state.compaction.wakeAt(shownTurn), turnOver)).minOrNull()
}
