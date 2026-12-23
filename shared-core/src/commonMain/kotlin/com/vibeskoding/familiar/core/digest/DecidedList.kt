package com.vibeskoding.familiar.core.digest

import com.vibeskoding.familiar.core.text.isJsSpace
import com.vibeskoding.familiar.core.text.skipJsSpace
import com.vibeskoding.familiar.core.text.trimJs

private const val HEADING_PHRASE = "decided for you"
private const val MAX_HEADING_INDENT = 3
private const val MAX_HASHES = 6
private const val MAX_NUMBER_DIGITS = 9
private const val BOLD_MARK = "**"

/**
 * The index of the first place in [text] where [phrase] (lower case ASCII) occurs, ignoring ASCII case only; -1 if
 * none. O(n * phrase).
 */
internal fun indexOfAsciiIgnoreCase(text: String, phrase: String): Int {
    var from = 0
    var found = -1
    while (found < 0 && from + phrase.length <= text.length) {
        if (matchesAsciiIgnoreCase(text, from, phrase)) found = from else from++
    }
    return found
}

internal fun matchesAsciiIgnoreCase(text: String, at: Int, phrase: String): Boolean =
    phrase.indices.all { text[at + it].lowercaseAscii() == phrase[it] }

private fun Char.lowercaseAscii(): Char = if (this in 'A'..'Z') this + ('a' - 'A') else this

/** True when the message mentions the heading anywhere (the cheap test before any line is read). */
internal fun mentionsDecidedHeading(text: String): Boolean = indexOfAsciiIgnoreCase(text, HEADING_PHRASE) >= 0

/**
 * A heading line: up to three white-space characters, optionally one to six `#` and white space or `**`, the words
 * "Decided for you" in any ASCII case, optionally `**`, optionally `:`, then white space only.
 */
private fun isHeading(line: String): Boolean {
    val indent = line.skipJsSpace()
    var at = indent
    if (indent <= MAX_HEADING_INDENT) {
        if (line.getOrNull(at) == '#') {
            val hashes = line.indexOfFirstFrom(at) { it != '#' } - at
            val afterHashes = line.skipJsSpace(at + hashes)
            at = if (hashes in 1..MAX_HASHES && afterHashes > at + hashes) afterHashes else -1
        } else if (line.startsWith(BOLD_MARK, at)) {
            at += BOLD_MARK.length
        }
    } else {
        at = -1
    }
    if (at < 0 || !matchesAsciiIgnoreCaseAt(line, at)) return false
    at += HEADING_PHRASE.length
    if (line.startsWith(BOLD_MARK, at)) at += BOLD_MARK.length
    if (line.getOrNull(at) == ':') at++
    return line.skipJsSpace(at) == line.length
}

private fun matchesAsciiIgnoreCaseAt(line: String, at: Int): Boolean =
    at + HEADING_PHRASE.length <= line.length && matchesAsciiIgnoreCase(line, at, HEADING_PHRASE)

private inline fun String.indexOfFirstFrom(from: Int, predicate: (Char) -> Boolean): Int {
    var at = from
    while (at < length && !predicate(this[at])) at++
    return at
}

/**
 * A numbered line: its number and its text, or `null`. `isSkippable` says the line is a list line without a usable
 * item.
 */
private class NumberedLine(val n: Long, val text: String)

/**
 * `\s*` then `#N` (followed by `.`, `)`, `:` or white space) or `N.` `N)` `N:`, N being 1 to 9 ASCII digits; then
 * one or more white-space characters and a text that holds no U+2028 or U+2029. The text is trimmed; one that is empty
 * after trimming makes a line without an item (`null` text). Returns `null` when the line is not a numbered line.
 */
private fun numberedLine(line: String): NumberedLine? {
    var at = line.skipJsSpace()
    val hashed = line.getOrNull(at) == '#'
    if (hashed) at++
    val digitsEnd = line.indexOfFirstFrom(at) { it !in '0'..'9' }
    val digits = digitsEnd - at
    val mark = line.getOrNull(digitsEnd)
    val markEnds = mark == '.' || mark == ')' || mark == ':'
    val restStart = when {
        digits !in 1..MAX_NUMBER_DIGITS -> -1
        markEnds -> digitsEnd + 1
        hashed && mark != null && mark.isJsSpace() -> digitsEnd
        else -> -1
    }
    val text = if (restStart < 0) null else itemText(line.substring(restStart))
    return text?.let { NumberedLine(line.substring(at, digitsEnd).toLong(), it) }
}

/**
 * The trimmed text after a marker, `""` when it is blank, or `null` when the rest is not "white space, then a text
 * without
 * a line or paragraph separator". The text part may begin inside the white space, but only after the last separator,
 * and
 * everything before it must be white space.
 */
private fun itemText(rest: String): String? {
    val lastSeparator = rest.indexOfLast { it == '\u2028' || it == '\u2029' }
    val start = if (lastSeparator < 0) 1 else lastSeparator + 1
    val valid = rest.isNotEmpty() && rest[0].isJsSpace() && start < rest.length &&
        rest.substring(0, start).all(Char::isJsSpace)
    return if (valid) rest.substring(start).trimJs() else null
}

/**
 * The decisions of the first "Decided for you" list outside a fence that gives at least one item, in order. The last
 * line of a number wins and takes its place; a number below 1 and a line whose text is blank are skipped and the list
 * goes
 * on; the list ends at the first line that is not a numbered line, or at a fence line. O(total length).
 */
internal fun decidedItems(lines: List<String>, inside: BooleanArray): List<DigestDecision> {
    val items = LinkedHashMap<Long, DigestDecision>()
    var heading = lines.indices.firstOrNull { !inside[it] && isHeading(lines[it]) }
    while (heading != null && items.isEmpty()) {
        collectList(lines, inside, heading + 1, items)
        val next = heading + 1
        heading =
            if (items.isEmpty()) (next until lines.size).firstOrNull { !inside[it] && isHeading(lines[it]) } else null
    }
    return items.values.toList()
}

private fun collectList(lines: List<String>, inside: BooleanArray, from: Int, items: MutableMap<Long, DigestDecision>) {
    var at = from
    while (at < lines.size && !inside[at]) {
        val numbered = numberedLine(lines[at]) ?: return
        if (numbered.n >= 1 && numbered.text.isNotEmpty()) {
            items.remove(numbered.n)
            items[numbered.n] = DigestDecision(numbered.n, numbered.text, undoable = true, fromList = true)
        }
        at++
    }
}
