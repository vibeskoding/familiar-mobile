package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.transcript.TranscriptItem

private const val MAX_DOUBLINGS = 5

internal fun add(state: OutboxState, prompt: OutgoingPrompt): OutboxState {
    val empty = prompt.kind != PromptKind.Compaction && prompt.typedText.isBlank()
    val compactsAlready = prompt.kind == PromptKind.Compaction &&
        (
            state.compaction.state is CompactionState.Running ||
                state.items.any { it.kind == prompt.kind && it.delivery != PromptDelivery.NotSent }
            )
    val known = state.items.any { it.id == prompt.id }
    return if (empty || compactsAlready || known) state else state.copy(items = state.items + prompt)
}

/** What cannot go now goes back to the queue, so a tap is never lost. */
internal fun sendNow(state: OutboxState, id: String, now: Long): OutboxState {
    val item = state.items.find { it.id == id && !it.inFlight } ?: return state
    val waits = state.typingBlock != null || (item.kind != PromptKind.Compaction && state.compactsNext)
    return state.change(id) { if (waits) it.held(now) else it.sending(now) }
}

/** A command of the shell never waits for a connection: nobody would expect it to run hours later (US-174.5). */
internal fun OutboxState.withoutLateCommands(): OutboxState = if (connected) {
    this
} else {
    copy(
        items = items.map {
            val waits = it.kind == PromptKind.Shell && it.delivery == PromptDelivery.Held
            if (waits) it.copy(hold = PromptHold.Person) else it
        },
    )
}

internal fun remove(state: OutboxState, id: String): OutboxState {
    val item = state.items.find { it.id == id && !it.inFlight } ?: return state
    val rest = state.copy(items = state.items - item)
    return if (item.kind == PromptKind.Compaction) rest.giveUpCompaction() else rest
}

internal fun typed(state: OutboxState, id: String, now: Long): OutboxState {
    val item = state.items.find { it.id == id && it.delivery == PromptDelivery.Sending }
    val told = state.copy(refusals = 0, pausedUntilMillis = 0, turnOpen = true, compactionFailure = null)
    return when {
        item == null -> told
        item.kind == PromptKind.Compaction -> compacting(told, item, now)
        else -> told.change(id) { it.copy(delivery = PromptDelivery.Sent) }
    }
}

/**
 * Takes back that the try for [id] typed it, for a try that ended before its first key: else the same words typed by
 * somebody else would count as this message. A try that did type before stays counted. O(n).
 */
internal fun untyped(state: OutboxState, id: String): OutboxState =
    state.change(id) { if (it.inFlight) it.copy(typedAtMillis = it.earlierTypedAtMillis) else it }

internal fun refused(state: OutboxState, id: String, now: Long): OutboxState {
    val pause = (PromptLimits.RETRY_FIRST_MILLIS shl state.refusals.coerceAtMost(MAX_DOUBLINGS))
        .coerceAtMost(PromptLimits.RETRY_MAX_MILLIS)
    return state.change(id) { if (it.inFlight) it.held(now).copy(hold = it.hold) else it }
        .copy(refusals = state.refusals + 1, pausedUntilMillis = now + pause)
}

internal fun uncertain(state: OutboxState, id: String, now: Long): OutboxState {
    val item = state.items.find { it.id == id && it.inFlight }
    return when (item?.kind) {
        null -> state

        // A compaction that may have started is watched like one that did; its mark in the transcript decides.
        PromptKind.Compaction -> compacting(state, item, now)

        PromptKind.Message, PromptKind.Shell -> state.change(id) { it.unsent(NotSentReason.Unconfirmed) }
    }
}

internal fun seen(state: OutboxState, item: TranscriptItem, now: Long): OutboxState {
    val delivered = deliveredBy(item, state.items)
    val rest = if (delivered.isEmpty()) state.items else state.items - delivered.toSet()
    val sent = delivered.singleOrNull()?.takeIf { it.text.isNotBlank() }
        ?.let { FailedPrompt(it.text, it.attachmentPaths) }
    val step = if (item is TranscriptItem.Failure) {
        state.compaction.failed(item, state.autoCompact, now)
    } else {
        state.compaction.seen(item, sent)
    }
    return state.copy(items = rest, unanswered = unansweredAfter(state, item, delivered)).after(step, now)
}

internal fun OutboxState.unpausedUnless(same: Boolean): OutboxState =
    if (same) this else copy(pausedUntilMillis = 0, refusals = 0)

/** The computer's program may put a prompt back into its box only while nothing followed it. */
private fun unansweredAfter(state: OutboxState, item: TranscriptItem, shown: List<OutgoingPrompt>): String? =
    when (item) {
        is TranscriptItem.Prompt -> shown.singleOrNull()?.typedText ?: item.text

        is TranscriptItem.Unsupported -> state.unanswered

        is TranscriptItem.Reply, is TranscriptItem.Thinking, is TranscriptItem.ToolCall, is TranscriptItem.Compaction,
        is TranscriptItem.Notice, is TranscriptItem.Shell, is TranscriptItem.Interrupted, is TranscriptItem.Failure,
        -> null
    }
