package com.vibeskoding.familiar.core.approval

/*
 * A plan is what the person approves, so it is drawn with its own characters (DEC-227): this reading of Markdown only
 * chooses how a line looks. No mark is taken out, nothing is decoded, no block is drawn as a picture and no line, row
 * or cell is left away. What is read wrongly here looks plain or bold in the wrong place and hides nothing.
 */

/** How a run of lines of a plan is drawn. */
public enum class PlanBlockKind { HeadingLarge, HeadingMedium, HeadingSmall, Prose, Table, Code }

/**
 * Lines of a plan that are drawn one way. [source] is every character of them, so the sources of all blocks joined by
 * line feeds are the plan. [code] is what stands between the two fences of a [PlanBlockKind.Code] block.
 */
public data class PlanBlock(val kind: PlanBlockKind, val source: String, val code: String? = null)

/** What a part of a line of a plan looks like; its marks, such as `**`, stay part of it. */
public enum class PlanSpanKind { Bold, Code, Link }

/** The characters [start] until [end] of a text. */
public data class PlanSpan(val start: Int, val end: Int, val kind: PlanSpanKind)

private const val FENCE_CHARS = 3
private const val MOST_INDENT = 3
private const val MOST_HASHES = 6
private const val BOLD = "**"

/** The blocks of [markdown] in order. Time and space O(n). */
public fun planBlocks(markdown: String): List<PlanBlock> {
    val lines = markdown.split('\n')
    val blocks = mutableListOf<PlanBlock>()
    var at = 0
    while (at < lines.size) {
        val fence = fenceOf(lines[at])
        val heading = headingOf(lines[at])
        at = when {
            fence != null -> readFence(lines, at, fence, blocks)

            heading != null -> {
                blocks += PlanBlock(heading, lines[at])
                at + 1
            }

            else -> readRun(lines, at, blocks)
        }
    }
    return blocks
}

/** The fence that [line] opens, such as "```" or "~~~~"; null when it opens none. */
private fun fenceOf(line: String): String? {
    val text = line.unindented() ?: return null
    val mark = text.firstOrNull()?.takeIf { it == '`' || it == '~' } ?: return null
    val run = text.takeWhile { it == mark }
    return run.takeIf { it.length >= FENCE_CHARS }
}

private fun closes(line: String, fence: String): Boolean {
    val text = line.unindented()?.trimEnd() ?: return false
    return text.length >= fence.length && text.all { it == fence.first() }
}

/** The line without its indent, or null when it is indented too far to open or close anything. */
private fun String.unindented(): String? = trimStart(' ').takeIf { length - it.length <= MOST_INDENT }

/** A fence without an end holds the rest of the plan. */
private fun readFence(lines: List<String>, from: Int, fence: String, out: MutableList<PlanBlock>): Int {
    var end = from + 1
    while (end < lines.size && !closes(lines[end], fence)) end++
    val inner = lines.subList(from + 1, end).joinToString("\n")
    val next = minOf(end + 1, lines.size)
    out += PlanBlock(PlanBlockKind.Code, lines.subList(from, next).joinToString("\n"), inner)
    return next
}

private fun headingOf(line: String): PlanBlockKind? {
    val text = line.unindented() ?: return null
    val hashes = text.takeWhile { it == '#' }.length
    if (hashes !in 1..MOST_HASHES || text.getOrNull(hashes) != ' ') return null
    return when (hashes) {
        1 -> PlanBlockKind.HeadingLarge
        2 -> PlanBlockKind.HeadingMedium
        else -> PlanBlockKind.HeadingSmall
    }
}

private fun isTableLine(line: String): Boolean = line.unindented()?.startsWith('|') == true

/** The lines from [from] that are all of a table, or all prose. */
private fun readRun(lines: List<String>, from: Int, out: MutableList<PlanBlock>): Int {
    val isTable = isTableLine(lines[from])
    var end = from + 1
    while (end < lines.size && continues(lines[end], isTable)) end++
    val kind = if (isTable) PlanBlockKind.Table else PlanBlockKind.Prose
    out += PlanBlock(kind, lines.subList(from, end).joinToString("\n"))
    return end
}

private fun continues(line: String, isTable: Boolean): Boolean =
    fenceOf(line) == null && headingOf(line) == null && isTableLine(line) == isTable

/** A web address ends before a space, a quote, a bracket of HTML or a backtick. */
private val ADDRESS = Regex("""https?://[^\s<>"'`]+""")
private const val END_MARKS = ".,;:!?*_~]|}"

/**
 * The parts of [text], a visible text, that look different, sorted by their start. A web address counts only when it
 * holds no backslash: what is shown as a `\u` code is not the address itself, so it is never offered to copy.
 * Time and space O(n log n) for n characters at most.
 */
public fun planSpans(text: String): List<PlanSpan> {
    val spans = mutableListOf<PlanSpan>()
    var start = 0
    while (start <= text.length) {
        val end = text.indexOf('\n', start).takeIf { it >= 0 } ?: text.length
        marked(text, start, end, spans)
        start = end + 1
    }
    ADDRESS.findAll(text).forEach { match ->
        if ('\\' !in match.value) {
            val length = addressLength(match.value)
            spans += PlanSpan(match.range.first, match.range.first + length, PlanSpanKind.Link)
        }
    }
    return spans.sortedBy { it.start }
}

/** Pairs of backticks, and outside of them pairs of `**`, on the line from [from] until [until]. */
private fun marked(text: String, from: Int, until: Int, out: MutableList<PlanSpan>) {
    var codeFrom = -1
    var boldFrom = -1
    var at = from
    while (at < until) {
        when {
            text[at] == '`' -> {
                var end = at
                while (end < until && text[end] == '`') end++
                if (codeFrom < 0) {
                    codeFrom = at
                } else {
                    out += PlanSpan(codeFrom, end, PlanSpanKind.Code)
                    codeFrom = -1
                }
                at = end
            }

            codeFrom < 0 && at + 1 < until && text.startsWith(BOLD, at) -> {
                if (boldFrom < 0) {
                    boldFrom = at
                } else {
                    out += PlanSpan(boldFrom, at + BOLD.length, PlanSpanKind.Bold)
                    boldFrom = -1
                }
                at += BOLD.length
            }

            else -> at++
        }
    }
}

/** [address] without the punctuation of the sentence around it, such as the ")" of a Markdown link. O(n). */
private fun addressLength(address: String): Int {
    var unopened = address.count { it == ')' } - address.count { it == '(' }
    var length = address.length
    while (length > 0) {
        val last = address[length - 1]
        if (last == ')' && unopened > 0) {
            unopened--
        } else if (last !in END_MARKS) {
            break
        }
        length--
    }
    return length
}
