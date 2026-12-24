package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState

/** What a request to compact the conversation would do now (US-218.1, US-218.4). */
public enum class CompactPlan {
    Now,

    /** It waits until the running turn or the open card is over. */
    AfterTurn,

    /** It waits behind messages the person queued before it. */
    AfterQueue,

    /** One waits already, so a second one would do nothing. */
    Waiting,

    /** The conversation is being compacted. */
    Running,

    /** What the session does is still being read. A request is kept, and what is read decides when it runs. */
    Reading,

    /** The computer cannot be reached; nothing would be sent. */
    Unreachable,
}

/** What compacting would do in the state [outbox]. */
public fun compactPlanOf(outbox: OutboxState): CompactPlan {
    val asked = outbox.items.filter { it.kind == PromptKind.Compaction && it.delivery != PromptDelivery.NotSent }
    return when {
        asked.any { it.delivery == PromptDelivery.Held } -> CompactPlan.Waiting

        asked.isNotEmpty() -> CompactPlan.Running

        else -> when (outbox.typingBlock) {
            QueueBlock.Offline -> CompactPlan.Unreachable

            QueueBlock.Unknown -> CompactPlan.Reading

            QueueBlock.Compacting -> CompactPlan.Running

            QueueBlock.Asleep -> CompactPlan.Now

            QueueBlock.Card -> laterPlan(outbox)

            null, QueueBlock.Working, QueueBlock.InFlight, QueueBlock.Person ->
                if (outbox.turn == TurnState.Working) laterPlan(outbox) else CompactPlan.Now
        }
    }
}

private fun laterPlan(outbox: OutboxState): CompactPlan =
    if (outbox.next == null) CompactPlan.AfterTurn else CompactPlan.AfterQueue
