package com.vibeskoding.familiar.core.transcript

import com.vibeskoding.familiar.core.session.ContextUse

/** What one line of a conversation proves about the turn or the context. [atMillis] is the computer's time (epoch). */
public sealed interface ConversationSignal {
    public val atMillis: Long?

    /** A message, or the end of a background task, gave the agent work. */
    public data class Prompted(override val atMillis: Long?) : ConversationSignal

    /** The agent called a tool; [callId] waits for its result. */
    public data class Called(override val atMillis: Long?, val callId: String) : ConversationSignal

    /** The call [callId] has its result. */
    public data class Answered(override val atMillis: Long?, val callId: String) : ConversationSignal

    /** The agent wrote something and does not say whether more follows. */
    public data class Wrote(override val atMillis: Long?) : ConversationSignal

    /** The turn is over: finished, failed or stopped by the person. */
    public data class Ended(override val atMillis: Long?) : ConversationSignal

    /** The last request filled the context this far; `null` right after a compaction, until the next request. */
    public data class Filled(override val atMillis: Long?, val use: ContextUse?) : ConversationSignal
}
