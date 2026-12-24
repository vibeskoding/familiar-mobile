package com.vibeskoding.familiar.core.compose

/** How far a message got. At most once: a message whose fate is unknown is [NotSent], never sent again by itself. */
public enum class PromptDelivery {
    /** Waits on the phone. */
    Held,

    /** Being typed now. Stored before the first key, so a restart can never type it a second time. */
    Sending,

    /** Typed and submitted; the transcript does not show it yet. */
    Sent,

    /** Waits for the person; [OutgoingPrompt.notSent] says why. */
    NotSent,
}

/** What a message is for the session. */
public enum class PromptKind {
    Message,

    /** A command for the computer's shell; [OutgoingPrompt.text] has no leading `!`. */
    Shell,

    /** The request to compact the conversation. It has no bubble and no text of the person. */
    Compaction,
}

/** What a [PromptDelivery.Held] message waits for. */
public enum class PromptHold {
    /** The session takes a message. */
    Turn,

    /** As [Turn], after the session was started for it; it starts the session no second time. */
    Start,

    /** The compaction that must make room for it ends. */
    Compaction,

    /** The person sends it; it keeps its place, so nothing behind it goes first. */
    Person,
}

/** Why a message is [PromptDelivery.NotSent]. */
public enum class NotSentReason {
    /** It may have arrived: the person checks the chat before sending it again. */
    Unconfirmed,

    /** It waited for a connection longer than [PromptLimits.HOLD_MILLIS]. */
    Expired,

    /** The compaction that had to make room for it failed. */
    CompactionFailed,

    /** No process runs the session, and starting one did not work. */
    NotStarted,
}

/** A message the person wrote. [attachmentPaths] are absolute paths on the computer. */
public data class OutgoingPrompt(
    val id: String,
    val text: String,
    val attachmentPaths: List<String> = emptyList(),
    val delivery: PromptDelivery = PromptDelivery.Held,
    val kind: PromptKind = PromptKind.Message,
    val hold: PromptHold = PromptHold.Turn,
    /** Set exactly while [delivery] is [PromptDelivery.NotSent]. */
    val notSent: NotSentReason? = null,
    /** When the person wrote it, milliseconds since the epoch. */
    val createdAtMillis: Long = 0,
    /** When typing it started, or null while it was never typed. */
    val typedAtMillis: Long? = null,

    /** [typedAtMillis] as it was before the try that runs, for a try that ends before its first key. Not stored. */
    val earlierTypedAtMillis: Long? = null,
) {
    /** Exactly what is typed into the session. */
    public val typedText: String
        get() = when (kind) {
            PromptKind.Message -> (listOf(text) + attachmentPaths.map(::mentionOf)).filter(String::isNotEmpty)
                .joinToString("\n")

            PromptKind.Shell -> SHELL_LEAD + text

            PromptKind.Compaction -> COMPACT_COMMAND
        }

    /**
     * What keeps this message from ever being typed, wherever its text came from, or null. A [PromptKind.Shell] is
     * meant to run. O(length).
     */
    public val bar: PromptBar?
        get() = if (kind == PromptKind.Message) barOf(promptText(typedText)) else null

    /** True from the first key until the transcript shows it or its fate is given up. */
    public val inFlight: Boolean get() = delivery == PromptDelivery.Sending || delivery == PromptDelivery.Sent

    public companion object {
        /** The command that compacts a conversation. */
        public const val COMPACT_COMMAND: String = "/compact"

        internal const val SHELL_LEAD: String = "!"

        /** The kind of a message typed as [text]: only the bare compact command is a [PromptKind.Compaction]. */
        public fun kindOf(text: String): PromptKind =
            if (text.trim() == COMPACT_COMMAND) PromptKind.Compaction else PromptKind.Message
    }
}
