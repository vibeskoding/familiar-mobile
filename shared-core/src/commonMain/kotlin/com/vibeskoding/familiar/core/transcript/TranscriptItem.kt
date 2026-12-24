package com.vibeskoding.familiar.core.transcript

/** Which compact line a record the computer's program injected is drawn as. */
public enum class NoticeVariant(public val key: String) {
    Task("task"),
    Command("command"),
    Output("output"),
}

/** Which half of a shell command a record holds. */
public enum class ShellStream(public val key: String) {
    Input("input"),
    Output("output"),
}

/**
 * One item of the chat view. [record] is the index of the transcript line it is drawn from, so a view can fetch the
 * line's details. A line gives at most one item of a kind (a prompt may be followed by an [Unsupported] of the same
 * line), so [record] and the kind make a stable key. Contract: `conformance/FORMAT.md`, "Transcript view".
 */
public sealed interface TranscriptItem {
    public val record: Int

    /**
     * What a person sent. [text] has no hidden blocks, attachment lines or paste wrapper lines; `[Image #N]` tokens
     * stay and N counts the [images] from 1. [imagePaths] are the pictures named by a path and [files] the other
     * attached files; pictures sent as data are counted in [images] only.
     */
    public data class Prompt(
        override val record: Int,
        val text: String,
        val images: Int,
        val imagePaths: List<String>,
        val files: List<String>,
    ) : TranscriptItem

    /** A reply that is text, whole and as written. */
    public data class Reply(override val record: Int, val text: String) : TranscriptItem

    /** A reply that starts with thinking. */
    public data class Thinking(override val record: Int) : TranscriptItem

    /** A reply that starts with a tool call. */
    public data class ToolCall(override val record: Int) : TranscriptItem

    /** The conversation was compacted here. */
    public data class Compaction(override val record: Int) : TranscriptItem

    /** A prompt or reply, or a part of a prompt, that cannot be shown. One for each line, never merged. */
    public data class Unsupported(override val record: Int) : TranscriptItem

    /** A line the computer's program wrote in the person's name. */
    public data class Notice(override val record: Int, val variant: NoticeVariant) : TranscriptItem

    /** A `!` shell command or its output. */
    public data class Shell(override val record: Int, val stream: ShellStream) : TranscriptItem

    /** The person stopped the turn. */
    public data class Interrupted(override val record: Int) : TranscriptItem

    /** A turn that failed. [text] is the message as written, empty when the line holds none; it is untrusted. */
    public data class Failure(override val record: Int, val text: String) : TranscriptItem
}
