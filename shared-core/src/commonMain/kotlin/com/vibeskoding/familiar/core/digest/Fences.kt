package com.vibeskoding.familiar.core.digest

import com.vibeskoding.familiar.core.text.trimJs

private const val MAX_FENCE_INDENT = 3
private const val MIN_FENCE_SIZE = 3
private const val LINE_SEPARATOR = '\u2028'
private const val PARAGRAPH_SEPARATOR = '\u2029'

/**
 * A fenced block: its info string (trimmed), its lines joined with line feeds, and whether a closing fence ended it.
 */
internal data class Fence(val info: String, val body: String, val closed: Boolean)

/** The fences of a message and which lines belong to one (the opening, the content and the closing line). */
internal class FenceScan(val found: List<Fence>, val inside: BooleanArray)

private class OpenFence(val char: Char, val size: Int, val info: String) {
    val body = ArrayList<String>()
}

/**
 * The lines of [text]: a line ends at CR LF, LF or a lone CR; a text that ends with a line end has a last empty line.
 * O(n).
 */
internal fun splitLines(text: String): List<String> {
    val lines = ArrayList<String>()
    var start = 0
    var at = 0
    while (at < text.length) {
        val char = text[at]
        if (char == '\n' || char == '\r') {
            lines.add(text.substring(start, at))
            if (char == '\r' && text.getOrNull(at + 1) == '\n') at++
            start = at + 1
        }
        at++
    }
    lines.add(text.substring(start))
    return lines
}

/** Length of the run of [char] in [line] from [from]. */
private fun runLength(line: String, from: Int, char: Char): Int {
    var at = from
    while (at < line.length && line[at] == char) at++
    return at - from
}

/**
 * `(indent, fence character, size)` of a line that starts with at most three spaces and a run of 3 or more backticks or
 * tildes.
 */
private fun fenceStart(line: String): Triple<Int, Char, Int>? {
    val indent = runLength(line, 0, ' ')
    val char = line.getOrNull(indent)
    val size = if (indent <= MAX_FENCE_INDENT && (char == '`' || char == '~')) runLength(line, indent, char) else 0
    return if (char != null && size >= MIN_FENCE_SIZE) Triple(indent, char, size) else null
}

/**
 * The opening of a fence on [line]: the info string may not hold a backtick after a backtick fence, nor a line or
 * paragraph separator.
 */
private fun openingOf(line: String): OpenFence? {
    val (indent, char, size) = fenceStart(line) ?: return null
    val info = line.substring(indent + size)
    val blocked = info.any { it == LINE_SEPARATOR || it == PARAGRAPH_SEPARATOR } || (char == '`' && '`' in info)
    return if (blocked) null else OpenFence(char, size, info.trimJs())
}

/** True when [line] closes [open]: the same character, at least as many, then only spaces and tabs. */
private fun closes(line: String, open: OpenFence): Boolean {
    val (indent, char, size) = fenceStart(line) ?: return false
    return char == open.char && size >= open.size && line.substring(indent + size).all { it == ' ' || it == '\t' }
}

/**
 * The fences of [lines], CommonMark style: an opening line of at most 3 spaces then 3 or more backticks (the info
 * string
 * holds none) or tildes, a closing line of the same character, at least as long, with nothing after it. A fence inside
 * another fence is text. A fence nested in a list item or a block quote is not looked for. One that never closes runs
 * to the
 * end and is `closed = false`. O(total length).
 */
internal fun scanFences(lines: List<String>): FenceScan {
    val found = ArrayList<Fence>()
    val inside = BooleanArray(lines.size)
    var open: OpenFence? = null
    lines.forEachIndexed { index, line ->
        val current = open
        if (current == null) {
            open = openingOf(line)
            inside[index] = open != null
        } else {
            inside[index] = true
            if (closes(line, current)) {
                found.add(Fence(current.info, current.body.joinToString("\n"), closed = true))
                open = null
            } else {
                current.body.add(line)
            }
        }
    }
    open?.let { found.add(Fence(it.info, it.body.joinToString("\n"), closed = false)) }
    return FenceScan(found, inside)
}
