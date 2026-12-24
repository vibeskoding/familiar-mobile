package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.MarkdownParser
import com.vibeskoding.familiar.core.render.codeParts
import com.vibeskoding.familiar.core.render.documentCard
import com.vibeskoding.familiar.core.render.richPieces
import com.vibeskoding.familiar.core.render.terminalText
import com.vibeskoding.familiar.core.render.textPieces
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.core.transcript.CompactionFacts
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.LineLink
import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.ShellStream
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.TranscriptItem

/** A headline is one line on the screen; more characters would only cost layout time. The open step has them all. */
private const val HEADLINE_CHARS = 200

/** So much of an output is read for its headline: colours take characters that are not seen. */
private const val HEAD_CHARS = 2_000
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
        val proofs: List<Proof>,
        val open: Set<String>,
        val drawn: LineOfRows,
    )

    /** What else than its result decides how the row of a call looks. */
    private data class Proof(val outcome: StepOutcome, val tally: AgentTally?, val agent: AgentId?)

    private var lines: Map<Long, Line> = emptyMap()
    private val branches = Branches()

    /**
     * The rows of [entries], oldest first. [facts] say what became of their tool calls and [links] which lines a
     * rewind left behind. O(characters of the lines that are new or changed) plus one look at every line.
     */
    fun rows(
        entries: List<ConversationEntry>,
        facts: CallFacts,
        open: OpenSteps,
        links: List<LineLink> = emptyList(),
    ): List<ChatRow> {
        val drawn = linesOf(entries, facts, open)
        val rewound = branches.rewoundIn(links)
        val all = grouped(drawn, open)
        return if (rewound.isEmpty()) all.values.flatten() else withRewound(all, rewound, open)
    }

    /** The rows of each line of [entries] by its offset, for the lines alone; costs what [rows] does. */
    fun linesOf(entries: List<ConversationEntry>, facts: CallFacts, open: OpenSteps): Map<Long, LineOfRows> {
        val next = LinkedHashMap<Long, Line>(entries.size)
        var start = 0
        while (start < entries.size) {
            val offset = entries[start].offset
            var end = start + 1
            while (end < entries.size && entries[end].offset == offset) end++
            next[offset] = lineOf(entries.subList(start, end), facts, open[offset].orEmpty(), lines[offset])
            start = end
        }
        lines = next
        return next.mapValues { it.value.drawn }
    }

    private fun lineOf(entries: List<ConversationEntry>, facts: CallFacts, open: Set<String>, before: Line?): Line {
        val steps = entries.flatMap { it.steps() }
        val results = steps.map { facts.results[it.id] }
        val proofs = steps.map { Proof(facts.outcomeOf(it), facts.tallyOf(it), facts.agents[it.id]?.facts?.id) }
        val isSame = before != null && before.open == open && before.proofs == proofs &&
            before.entries.isSameAs(entries) && before.results.isSameAs(results)
        if (isSame) return before
        return Line(entries.toList(), results, proofs, open, LineRows(markdown, facts, open).of(entries))
    }
}

private fun ConversationEntry.steps(): List<ToolStep> = when (this) {
    is ConversationEntry.Said -> steps
    is ConversationEntry.Large, is ConversationEntry.Summary -> emptyList()
}

/** Whether both hold the very same objects: a line is read once, so equal texts need no comparing. */
private fun <T> List<T>.isSameAs(other: List<T>): Boolean = size == other.size && indices.all { this[it] === other[it] }

/** The rows of one line. */
private class LineRows(
    private val markdown: MarkdownParser,
    private val facts: CallFacts,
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

            is ConversationEntry.Summary -> addBody("$key/summary", StepKind.Summary, entry.text)

            is ConversationEntry.Said -> {
                addItem(key, entry)
                entry.steps.forEachIndexed { index, step -> rows += toolRows("$key/tool$index", step, facts, open) }
            }
        }
    }

    private fun addItem(key: String, entry: ConversationEntry.Said) {
        when (val item = entry.item) {
            is TranscriptItem.Prompt -> addPrompt(key, item)

            is TranscriptItem.Reply -> rows += markdown.replyRows(key, item.text)

            is TranscriptItem.Failure -> rows += ChatRow.Failure(key, item.text)

            // Its steps are its rows.
            is TranscriptItem.ToolCall -> Unit

            // Empty or hidden thinking has nothing to open, so it takes no row (US-168.1).
            is TranscriptItem.Thinking ->
                entry.body?.takeIf { it.isNotBlank() }?.let { addBody(key, StepKind.Thinking, it) }

            is TranscriptItem.Notice -> addBody(key, noticeKind(item.variant), entry.body)

            is TranscriptItem.Shell -> addBody(key, shellKind(item.stream), entry.body)

            is TranscriptItem.Compaction -> addCompaction(key, entry.compaction)

            is TranscriptItem.Interrupted -> rows += ChatRow.Point(key, PointKind.Interrupted)

            // A prompt of the same line may have the plain key.
            is TranscriptItem.Unsupported -> rows += ChatRow.Point("$key/unsupported", PointKind.Unsupported)
        }
    }

    private fun addCompaction(key: String, known: CompactionFacts?) {
        val facts = known ?: CompactionFacts(isAuto = false, before = null, after = null, atMillis = null)
        rows += ChatRow.Compacted(key, facts, expansionOf(key, facts.before == null && facts.after == null, open))
    }

    private fun addPrompt(key: String, prompt: TranscriptItem.Prompt) {
        if (prompt.text.isNotEmpty()) addPieces(key, prompt.text) { at, piece -> ChatRow.Message(at, piece) }
        if (prompt.images > 0 || prompt.files.isNotEmpty()) {
            rows += ChatRow.Attached("$key/attached", prompt.images, prompt.files.map { visibleText(it).text })
        }
    }

    /** A step that holds one text. */
    private fun addBody(key: String, kind: StepKind, body: String?) {
        val text = body.orEmpty()
        val expansion = expansionOf(key, text.isEmpty(), open)
        val isOutput = kind == StepKind.CommandOutput || kind == StepKind.ShellOutput
        val headline = headlineOf(if (isOutput) terminalText(text.take(HEAD_CHARS)).text else text)
        rows += ChatRow.Step(key, kind, "", headline, outcome = null, expansion)
        if (expansion == Expansion.Open) {
            val details = DetailRows(open)
            rows += if (isOutput) {
                details.ofOutput("$key/body", DetailHeading.None, text)
            } else {
                details.ofText("$key/body", DetailHeading.None, "", text)
            }
        }
    }

    private inline fun addPieces(key: String, text: String, row: (String, String) -> ChatRow) {
        textPieces(text).forEachIndexed { index, piece -> rows += row(partKey(key, index), piece) }
    }
}

/** The rows of the reply [text]. Every block is one, so a long reply is laid out only where it is on the screen. */
internal fun MarkdownParser.replyRows(key: String, text: String): List<ChatRow.Reply> {
    val blocks = parse(text).ifEmpty { listOf(MarkdownBlock.Source(text)) }.flatMap(::rowsOf)
    return blocks.mapIndexed { index, block ->
        ChatRow.Reply(partKey(key, index), block, text.takeIf { index == blocks.lastIndex })
    }
}

private fun rowsOf(block: MarkdownBlock): List<MarkdownBlock> = when (block) {
    is MarkdownBlock.Paragraph -> richPieces(block.line).map(MarkdownBlock::Paragraph)

    // A card is one row; code is one for each part of it, so a long box is laid out only where it is seen.
    is MarkdownBlock.Code -> if (documentCard(block) == null) codeParts(block) else listOf(block)

    is MarkdownBlock.CodePart, is MarkdownBlock.Heading, is MarkdownBlock.Items, is MarkdownBlock.Quote,
    is MarkdownBlock.Rule, is MarkdownBlock.Source, is MarkdownBlock.Table,
    -> listOf(block)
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
