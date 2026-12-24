package com.vibeskoding.familiar.core.compose

internal fun compacting(state: OutboxState, item: OutgoingPrompt, now: Long): OutboxState =
    state.copy(items = state.items - item, compaction = state.compaction.asked(now))

internal fun OutboxState.after(step: CompactionStep, now: Long): OutboxState {
    val next = copy(compaction = step.watch)
    return when (val ask = step.ask) {
        null -> next

        // Whoever compacted, a request that still waits has nothing left to do.
        CompactionAsk.Ended -> next.copy(
            items = items.filterNot { it.kind == PromptKind.Compaction && !it.inFlight }
                .map { if (it.hold == PromptHold.Compaction) it.copy(hold = PromptHold.Turn) else it },
        )

        is CompactionAsk.Failed -> next.giveUpCompaction().copy(compactionFailure = ask.why)

        is CompactionAsk.Compact -> next.copy(items = compactionFirst(ask, now) + items)
    }
}

internal fun compactionFirst(ask: CompactionAsk.Compact, now: Long): List<OutgoingPrompt> = listOfNotNull(
    OutgoingPrompt("compact-${ask.record}-$now", "", kind = PromptKind.Compaction, createdAtMillis = now),
    ask.prompt?.let {
        OutgoingPrompt(
            id = "again-${ask.record}-$now",
            text = it.text,
            attachmentPaths = it.attachmentPaths,
            hold = PromptHold.Compaction,
            createdAtMillis = now,
        )
    },
)

internal fun OutboxState.giveUpCompaction(): OutboxState = copy(
    items = items.map {
        if (it.hold == PromptHold.Compaction) it.unsent(NotSentReason.CompactionFailed) else it
    },
)
