package com.vibeskoding.familiar.core.transcript

/**
 * The turn that runs since [startedAtMillis], the computer's time, `null` when the message that started it was not
 * read. [tokens] is what the agent wrote in it so far; [lastMessage] wrote [lastTokens] of them.
 */
public data class RunningTurn(
    val startedAtMillis: Long?,
    val tokens: Long = 0L,
    val lastMessage: String? = null,
    val lastTokens: Long = 0L,
) {
    /** This turn after a line of [spent]. A message is several lines and each says the count of the whole so far. */
    public fun after(spent: ConversationSignal.Spent): RunningTurn {
        val known = if (spent.messageId == lastMessage) lastTokens else 0L
        val count = maxOf(known, spent.tokens)
        return copy(tokens = tokens - known + count, lastMessage = spent.messageId, lastTokens = count)
    }
}
