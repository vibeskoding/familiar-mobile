package com.vibeskoding.familiar.core.transcript

import com.vibeskoding.familiar.core.render.DiffHunk
import com.vibeskoding.familiar.core.render.TextEdit

/**
 * One line of a conversation with what a screen needs to draw it. [offset] is the byte where the line starts in the
 * computer's file: it never changes, so it identifies the line. All text is untrusted and as written.
 */
public sealed interface ConversationEntry {
    public val offset: Long

    /**
     * A line drawn as [item]. [body] is the text behind an item that has none of its own: the thinking, the notice as
     * recorded, the shell command or its output. [steps] are all tool calls of the line.
     */
    public data class Said(
        override val offset: Long,
        val item: TranscriptItem,
        val body: String? = null,
        val steps: List<ToolStep> = emptyList(),
    ) : ConversationEntry

    /** A message of [bytes] bytes: too large to be read with the others, so it is only named. */
    public data class Large(override val offset: Long, val bytes: Long) : ConversationEntry
}

/**
 * A tool call: every field the agent filled in, none left out. Its result is found by [id]. [edits] is what the fields
 * in [editFields] ask to change in a file, so a view can show the change in place of those fields.
 */
public data class ToolStep(
    val id: String,
    val name: String,
    val input: List<ToolField>,
    val edits: List<TextEdit> = emptyList(),
    val editFields: Set<String> = emptySet(),
)

/** One field of a tool's input: a text exactly as written, any other value as JSON. */
public data class ToolField(val name: String, val value: String)

/**
 * What a tool gave back. [omittedBytes] is the size of a result too large to be read, else `null`. [patch] is what it
 * changed in its file, empty when it changed none or does not say.
 */
public data class ToolResult(
    val text: String,
    val pictures: Int = 0,
    val failed: Boolean = false,
    val omittedBytes: Long? = null,
    val patch: List<DiffHunk> = emptyList(),
)
