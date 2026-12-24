package com.vibeskoding.familiar.core.compose

/** Waits of the outbox, in milliseconds. They decide when, never how much: a message has no size or count limit. */
public object PromptLimits {
    /** How long a message waits for a connection before the person must send it again (US-028.4): 24 h. */
    public const val HOLD_MILLIS: Long = 24L * 60 * 60 * 1000

    /** How long the session must take messages without a break before the next held one goes. */
    public const val SETTLE_MILLIS: Long = 500

    /** How long an idle session may not show a typed message before it counts as unconfirmed (US-027.7). */
    public const val CONFIRM_MILLIS: Long = 30_000

    /** The first pause after an idle session refused a message; it doubles up to [RETRY_MAX_MILLIS]. */
    public const val RETRY_FIRST_MILLIS: Long = 2_000

    /** The longest pause between two tries. */
    public const val RETRY_MAX_MILLIS: Long = 60_000

    /** How long the computer's own compaction gets to start after a message failed as too long. */
    public const val OWN_COMPACTION_MILLIS: Long = 2_000

    /** How long a session may stand idle after a compaction began, without its mark in the transcript. */
    public const val COMPACTION_IDLE_MILLIS: Long = 2_000

    /** How long a requested compaction gets to begin. The transcript reaches the phone late on a slow connection. */
    public const val COMPACTION_START_MILLIS: Long = 30_000
}
