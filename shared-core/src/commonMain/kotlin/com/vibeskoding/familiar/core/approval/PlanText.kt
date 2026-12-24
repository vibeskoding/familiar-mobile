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

private const val FENCE_CHARS = 3
private const val FENCE_MARKS = "`~"
private const val MOST_INDENT = 3
private const val MOST_HASHES = 6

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
private fun fenceOf(line: String): String? = line.unindented()?.let { text ->
    FENCE_MARKS.map { mark -> text.takeWhile { it == mark } }.firstOrNull { it.length >= FENCE_CHARS }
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
    val text = line.unindented().orEmpty()
    val hashes = text.takeWhile { it == '#' }.length
    return when {
        hashes !in 1..MOST_HASHES || text.getOrNull(hashes) != ' ' -> null
        hashes == 1 -> PlanBlockKind.HeadingLarge
        hashes == 2 -> PlanBlockKind.HeadingMedium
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
