package com.vibeskoding.familiar.app.presentation.chat

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.render.DiffLine
import com.vibeskoding.familiar.core.render.DiffStat
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.TerminalText
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.core.transcript.CompactionFacts
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.ToolTally

/** A point in the conversation that says nothing by itself. */
enum class PointKind { Interrupted, Unsupported, RewoundEnd }

/** What a step row stands for; a tool carries its own name. */
enum class StepKind { Tool, Thinking, Summary, Task, Command, CommandOutput, ShellInput, ShellOutput, SystemNote }

/** What became of a tool call, as far as it is proven; without proof a call without a result is [NoResult]. */
enum class StepOutcome {
    Done,
    Failed,
    Running,
    WaitingForPermission,

    /** The session waits for permission, and which of its open calls asks is not known. */
    MayWaitForPermission,
    WaitingForAnswer,
    NoResult,
}

/** Whether a step has something to open, and whether it is open. */
enum class Expansion { Nothing, Closed, Open }

/** What a detail text is; only the first piece of a text has a heading. */
enum class DetailHeading { None, Field, Result }

/** What the calls of a group that are not over do now. */
@Immutable
sealed interface GroupNow {
    data object Over : GroupNow

    /** The last call that runs does [kind]; [agents] of them are agents. */
    data class Running(val kind: ToolKind, val agents: Int) : GroupNow

    /** [calls] cannot go on without the person. */
    data class Waiting(val calls: Int) : GroupNow
}

/** Whether [this] goes on with what [above] shows, so that no gap may stand between them. */
internal fun ChatRow.continues(above: ChatRow?): Boolean =
    (this is ChatRow.Reply && (block as? MarkdownBlock.CodePart)?.isFirst == false) ||
        (this is ChatRow.Diff && above is ChatRow.Diff) ||
        (this is ChatRow.Detail && heading == DetailHeading.None && above is ChatRow.Detail) ||
        (this is ChatRow.Output && heading == DetailHeading.None && above is ChatRow.Output)

/**
 * One row of the conversation list. A long text is several rows, so the list lays out only what is on the screen. The
 * [key] never changes while the conversation grows at either end.
 */
@Immutable
sealed interface ChatRow {
    val key: String

    /** A piece of what the person sent, untrusted and as written. */
    data class Message(override val key: String, val text: String) : ChatRow

    /** One block of what the agent wrote; the last one of a reply has the [source] of all of it, to copy it. */
    data class Reply(override val key: String, val block: MarkdownBlock, val source: String? = null) : ChatRow

    /** What came with a prompt: [pictures] and the names of other files, safe to show. */
    data class Attached(override val key: String, val pictures: Int, val files: List<String>) : ChatRow

    /**
     * One line for a tool call, a thought or a notice. [name] and [headline] are safe to show. [stat] is what it
     * changed in a file and [lines] the length of its result; [agent] is what an agent used that is done, and
     * [agentId] the agent that can be looked at.
     * `null` when there is nothing to say.
     */
    data class Step(
        override val key: String,
        val kind: StepKind,
        val name: String,
        val headline: String,
        val outcome: StepOutcome?,
        val expansion: Expansion,
        val lines: Int? = null,
        val stat: DiffStat? = null,
        val agent: AgentTally? = null,
        val agentId: AgentId? = null,
    ) : ChatRow

    /** Where the conversation was compacted; open, it says how much the context held before and after. */
    data class Compacted(override val key: String, val facts: CompactionFacts, val expansion: Expansion) : ChatRow

    /**
     * Stands for [calls] tool calls in a row. [tally] is what those did that are over, [failed] of them failed and
     * [open] never got a result; [stat] is what they changed in files. [now] is what the others do.
     */
    data class Group(
        override val key: String,
        val calls: Int,
        val tally: List<ToolTally>,
        val failed: Int,
        val open: Int,
        val stat: DiffStat?,
        val now: GroupNow,
        val expansion: Expansion,
    ) : ChatRow

    /** Asks for the rest of a text of [lines] lines, of which the first are shown. */
    data class ShowAll(override val key: String, val lines: Int) : ChatRow

    /** A piece of what an open step holds, untrusted and as written. [name] is the field's, safe to show. */
    data class Detail(override val key: String, val heading: DetailHeading, val name: String, val text: String) :
        ChatRow

    /** A piece of what a program printed. */
    data class Output(override val key: String, val heading: DetailHeading, val output: TerminalText) : ChatRow

    /** Stands over the lines of a change of [stat]; [wrapKey] turns the wrapping of its long lines on and off. */
    data class DiffHead(override val key: String, val stat: DiffStat, val wrapKey: String, val isWrapped: Boolean) :
        ChatRow

    /** Some [lines] of a change, the longest number of which has [numberWidth] digits. */
    data class Diff(
        override val key: String,
        val lines: List<DiffLine>,
        val numberWidth: Int,
        val isWrapped: Boolean,
    ) : ChatRow

    /** What a result holds beside its text. */
    data class ResultNote(override val key: String, val pictures: Int, val omittedBytes: Long?) : ChatRow

    /** What a failed turn said, untrusted and as written. */
    data class Failure(override val key: String, val text: String) : ChatRow

    /** Stands for [messages] messages a rewind took out of the conversation; open, they follow until its end mark. */
    data class Rewound(override val key: String, val messages: Int, val expansion: Expansion) : ChatRow

    data class Point(override val key: String, val kind: PointKind) : ChatRow

    /** A message too large to show. */
    data class Large(override val key: String, val bytes: Long) : ChatRow
}
