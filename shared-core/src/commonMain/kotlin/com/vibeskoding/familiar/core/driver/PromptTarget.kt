package com.vibeskoding.familiar.core.driver

/**
 * One earlier prompt of a conversation, named well enough to find it again in the program's own list, which shows only
 * the first line of each prompt.
 */
public data class PromptTarget(
    /** Uuid of the prompt in the transcript. */
    val uuid: String,
    /** The whole prompt as the transcript holds it. */
    val text: String,
    /** How many later prompts of the active conversation start with the same first line. */
    val laterWithSameFirstLine: Int,
)

/** What going back to an earlier prompt restores. */
public enum class RewindScope { Conversation, CodeAndConversation, Code }
