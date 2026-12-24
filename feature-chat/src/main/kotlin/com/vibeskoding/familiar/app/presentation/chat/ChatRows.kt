package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.MarkdownParser
import com.vibeskoding.familiar.core.render.richPieces
import com.vibeskoding.familiar.core.render.textPieces
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.LineLink
import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.ShellStream
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.TranscriptItem

/** The fields that say most about a call, best first; without one of them the first field is used. */
private val TELLING_FIELDS =
    listOf("command", "file_path", "notebook_path", "path", "pattern", "query", "url", "description", "prompt")

/** An open input or output shows this many lines and the rest when asked (US-022.2). */
private const val FIRST_LINES = 12

/** A headline is one line on the screen; more characters would only cost layout time. The open step has them all. */
private const val HEADLINE_CHARS = 200
private const val MORE = " …"

/** The keys of the open steps by the line they are of, so a line can tell at once whether its own changed. */
internal typealias OpenSteps = Map<Long, Set<String>>

/** [key] opened, or closed when it was open. Every key starts with the offset of its line. */
internal fun OpenSteps.toggled(key: String): OpenSteps {
    val line = lineOf(key) ?: return this
    val keys = this[line].orEmpty()
    return this + (line to if (key in keys) keys - key else keys + key)
}

/**
 * Builds the rows of a conversation and keeps those of every line that did not change, so a new line costs its own
 * text and not that of the whole window (pattern: memoisation). It belongs to one conversation and one coroutine.
 */
internal class ChatRowBuilder(private val markdown: MarkdownParser) {
    /** The rows of one line and everything they were built from. */
    private class Line(
        val entries: List<ConversationEntry>,
        val results: List<ToolResult?>,
        val open: Set<String>,
        val drawn: LineOfRows,
    )

    private var lines: Map<Long, Line> = emptyMap()
    private val branches = Branches()

    /**
     * The rows of [entries], oldest first. [results] holds the tool results by the id of their call and [links] say
     * which lines a rewind left behind. O(characters of the lines that are new or changed) plus one look at every line.
     */
    fun rows(
        entries: List<ConversationEntry>,
        results: Map<String, ToolResult>,
        open: OpenSteps,
        links: List<LineLink> = emptyList(),
    ): List<ChatRow> {
        val next = LinkedHashMap<Long, Line>(entries.size)
        var start = 0
        while (start < entries.size) {
            val offset = entries[start].offset
            var end = start + 1
            while (end < entries.size && entries[end].offset == offset) end++
            next[offset] = lineOf(entries.subList(start, end), results, open[offset].orEmpty(), lines[offset])
            start = end
        }
        lines = next
        val rewound = branches.rewoundIn(links)
        val all = grouped(next.mapValues { it.value.drawn }, open)
        return if (rewound.isEmpty()) all.values.flatten() else withRewound(all, rewound, open)
    }

    private fun lineOf(
        entries: List<ConversationEntry>,
        results: Map<String, ToolResult>,
        open: Set<String>,
        before: Line?,
    ): Line {
        val own = entries.flatMap { it.steps() }.map { results[it.id] }
        val isSame = before != null && before.open == open &&
            before.entries.isSameAs(entries) && before.results.isSameAs(own)
        return if (isSame) before else Line(entries.toList(), own, open, LineRows(markdown, results, open).of(entries))
    }
}

private fun ConversationEntry.steps(): List<ToolStep> = when (this) {
    is ConversationEntry.Said -> steps
    is ConversationEntry.Large -> emptyList()
}

/** Whether both hold the very same objects: a line is read once, so equal texts need no comparing. */
private fun <T> List<T>.isSameAs(other: List<T>): Boolean = size == other.size && indices.all { this[it] === other[it] }

/** The rows of one line. */
private class LineRows(
    private val markdown: MarkdownParser,
    private val results: Map<String, ToolResult>,
    private val open: Set<String>,
) {
    private val rows = mutableListOf<ChatRow>()

    fun of(entries: List<ConversationEntry>): LineOfRows {
        entries.forEach(::add)
        val isOnlyCalls = entries.all { it is ConversationEntry.Said && it.item is TranscriptItem.ToolCall }
        return LineOfRows(rows, if (isOnlyCalls) entries.flatMap { it.steps() } else emptyList())
    }

    private fun add(entry: ConversationEntry) {
        val key = entry.offset.toString()
        when (entry) {
            is ConversationEntry.Large -> rows += ChatRow.Large(key, entry.bytes)

            is ConversationEntry.Said -> {
                addItem(key, entry)
                entry.steps.forEachIndexed { index, step -> addTool("$key/tool$index", step) }
            }
        }
    }

    private fun addItem(key: String, entry: ConversationEntry.Said) {
        when (val item = entry.item) {
            is TranscriptItem.Prompt -> addPrompt(key, item)

            is TranscriptItem.Reply -> addReply(key, item.text)

            is TranscriptItem.Failure -> addPieces(key, item.text) { at, text -> ChatRow.Failure(at, text) }

            // Its steps are its rows.
            is TranscriptItem.ToolCall -> Unit

            is TranscriptItem.Thinking -> addBody(key, StepKind.Thinking, entry.body)

            is TranscriptItem.Notice -> addBody(key, noticeKind(item.variant), entry.body)

            is TranscriptItem.Shell -> addBody(key, shellKind(item.stream), entry.body)

            is TranscriptItem.Compaction -> rows += ChatRow.Point(key, PointKind.Compacted)

            is TranscriptItem.Interrupted -> rows += ChatRow.Point(key, PointKind.Interrupted)

            // A prompt of the same line may have the plain key.
            is TranscriptItem.Unsupported -> rows += ChatRow.Point("$key/unsupported", PointKind.Unsupported)
        }
    }

    private fun addPrompt(key: String, prompt: TranscriptItem.Prompt) {
        if (prompt.text.isNotEmpty()) addPieces(key, prompt.text) { at, piece -> ChatRow.Message(at, piece) }
        if (prompt.images > 0 || prompt.files.isNotEmpty()) {
            rows += ChatRow.Attached("$key/attached", prompt.images, prompt.files.map { visibleText(it).text })
        }
    }

    /** Every block is a row, so a long reply is laid out only where it is on the screen. */
    private fun addReply(key: String, text: String) {
        val blocks = markdown.parse(text).ifEmpty { listOf(MarkdownBlock.Source(text)) }
        blocks.flatMap(::rowsOf).forEachIndexed { index, block -> rows += ChatRow.Reply(partKey(key, index), block) }
    }

    /** A step that holds one text. */
    private fun addBody(key: String, kind: StepKind, body: String?) {
        val expansion = expansionOf(key, body.isNullOrEmpty())
        rows += ChatRow.Step(key, kind, "", headlineOf(body.orEmpty()), outcome = null, expansion)
        if (expansion == Expansion.Open) addDetail("$key/body", DetailHeading.None, "", body.orEmpty())
    }

    private fun addTool(key: String, step: ToolStep) {
        val result = results[step.id]
        val telling = TELLING_FIELDS.firstNotNullOfOrNull { name -> step.input.find { it.name == name } }
            ?: step.input.firstOrNull()
        val expansion = expansionOf(key, step.input.isEmpty() && result == null)
        rows += ChatRow.Step(
            key,
            StepKind.Tool,
            headlineOf(step.name),
            headlineOf(telling?.value.orEmpty()),
            outcomeOf(result),
            expansion,
        )
        if (expansion == Expansion.Open) {
            step.input.forEachIndexed { index, field ->
                addDetail("$key/in$index", DetailHeading.Field, headlineOf(field.name), field.value)
            }
            result?.let { addResult("$key/out", it) }
        }
    }

    private fun addResult(key: String, result: ToolResult) {
        addDetail(key, DetailHeading.Result, "", result.text)
        if (result.pictures > 0 || result.omittedBytes != null) {
            rows += ChatRow.ResultNote("$key/note", result.pictures, result.omittedBytes)
        }
    }

    private fun addDetail(key: String, heading: DetailHeading, name: String, text: String) {
        var next = heading
        val all = "$key/all"
        val end = if (all in open) text.length else endOfLine(text, FIRST_LINES)
        addPieces(key, text.substring(0, end)) { at, piece ->
            ChatRow.Detail(at, next, name, piece).also { next = DetailHeading.None }
        }
        if (end < text.length) rows += ChatRow.ShowAll(all, text.count { it == '\n' } + 1)
    }

    private inline fun addPieces(key: String, text: String, row: (String, String) -> ChatRow) {
        textPieces(text).forEachIndexed { index, piece -> rows += row(partKey(key, index), piece) }
    }

    private fun expansionOf(key: String, isEmpty: Boolean): Expansion = when {
        isEmpty -> Expansion.Nothing
        key in open -> Expansion.Open
        else -> Expansion.Closed
    }
}

/** Only the first part of a message has the plain key of its line. */
private fun partKey(key: String, index: Int): String = if (index == 0) key else "$key/$index"

private fun rowsOf(block: MarkdownBlock): List<MarkdownBlock> =
    if (block is MarkdownBlock.Paragraph) richPieces(block.line).map(MarkdownBlock::Paragraph) else listOf(block)

/** Where line number [count] of [text] ends, or its end when it has no more lines. A last line feed ends a line. */
private fun endOfLine(text: String, count: Int): Int {
    var end = -1
    repeat(count) {
        end = text.indexOf('\n', end + 1)
        if (end < 0) return text.length
    }
    return if (end == text.lastIndex) text.length else end
}

private fun outcomeOf(result: ToolResult?): StepOutcome = when {
    result == null -> StepOutcome.NoResult
    result.failed -> StepOutcome.Failed
    else -> StepOutcome.Done
}

private fun noticeKind(variant: NoticeVariant): StepKind = when (variant) {
    NoticeVariant.Task -> StepKind.Task
    NoticeVariant.Command -> StepKind.Command
    NoticeVariant.Output -> StepKind.CommandOutput
}

private fun shellKind(stream: ShellStream): StepKind = when (stream) {
    ShellStream.Input -> StepKind.ShellInput
    ShellStream.Output -> StepKind.ShellOutput
}

/** The first line of [text] with something in it, hidden characters shown, and a mark when there is more. */
internal fun headlineOf(text: String): String {
    val start = text.indexOfFirst { !it.isWhitespace() }
    if (start < 0) return ""
    val lineEnd = text.indexOf('\n', start).let { if (it < 0) text.length else it }
    val limit = minOf(lineEnd, start + HEADLINE_CHARS)
    val splitsPair = limit in (start + 1)..<text.length && text[limit - 1].isHighSurrogate()
    val end = if (splitsPair) limit - 1 else limit
    val hasMore = (end until text.length).any { !text[it].isWhitespace() }
    return visibleText(text.substring(start, end)).text + if (hasMore) MORE else ""
}
