package com.vibeskoding.familiar.app.presentation.chat

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.transcript.ToolTally

/** A point in the conversation that says nothing by itself. */
enum class PointKind { Compacted, Interrupted, Unsupported, RewoundEnd }

/** What a step row stands for; a tool carries its own name. */
enum class StepKind { Tool, Thinking, Task, Command, CommandOutput, ShellInput, ShellOutput }

/** How a tool call ended, as far as the transcript says. */
enum class StepOutcome { Done, Failed, NoResult }

/** Whether a step has something to open, and whether it is open. */
enum class Expansion { Nothing, Closed, Open }

/** What a detail text is; only the first piece of a text has a heading. */
enum class DetailHeading { None, Field, Result }

/**
 * One row of the conversation list. A long text is several rows, so the list lays out only what is on the screen. The
 * [key] never changes while the conversation grows at either end.
 */
@Immutable
sealed interface ChatRow {
    val key: String

    /** A piece of what the person sent, untrusted and as written. */
    data class Message(override val key: String, val text: String) : ChatRow

    /** One block of what the agent wrote. */
    data class Reply(override val key: String, val block: MarkdownBlock) : ChatRow

    /** What came with a prompt: [pictures] and the names of other files, safe to show. */
    data class Attached(override val key: String, val pictures: Int, val files: List<String>) : ChatRow

    /** One line for a tool call, a thought or a notice. [name] and [headline] are safe to show. */
    data class Step(
        override val key: String,
        val kind: StepKind,
        val name: String,
        val headline: String,
        val outcome: StepOutcome?,
        val expansion: Expansion,
    ) : ChatRow

    /** Stands for [calls] tool calls in a row, of which [failed] failed and [open] have no result yet. */
    data class Group(
        override val key: String,
        val tally: List<ToolTally>,
        val calls: Int,
        val failed: Int,
        val open: Int,
        val expansion: Expansion,
    ) : ChatRow

    /** Asks for the rest of a text of [lines] lines, of which the first are shown. */
    data class ShowAll(override val key: String, val lines: Int) : ChatRow

    /** A piece of what an open step holds, untrusted and as written. [name] is the field's, safe to show. */
    data class Detail(override val key: String, val heading: DetailHeading, val name: String, val text: String) :
        ChatRow

    /** What a result holds beside its text. */
    data class ResultNote(override val key: String, val pictures: Int, val omittedBytes: Long?) : ChatRow

    /** A piece of what a failed turn said. */
    data class Failure(override val key: String, val text: String) : ChatRow

    /** Stands for [messages] messages a rewind took out of the conversation; open, they follow until its end mark. */
    data class Rewound(override val key: String, val messages: Int, val expansion: Expansion) : ChatRow

    data class Point(override val key: String, val kind: PointKind) : ChatRow

    /** A message too large to show. */
    data class Large(override val key: String, val bytes: Long) : ChatRow
}
