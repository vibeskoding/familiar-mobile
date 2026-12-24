package com.vibeskoding.familiar.core.render

/** Where a line [inOld] and its replacement [inNew] differ, in whole words; `null` where nothing is to be marked. */
internal data class ChangedWords(val inOld: TextMark?, val inNew: TextMark?)

/**
 * The middle of [old] and [new] between the words both start and end with. Lines without a common word have no mark:
 * the whole line is the change. O(length), without a table of the two: a line may be a whole minified file.
 */
internal fun changedWords(old: String, new: String): ChangedWords {
    val shortest = minOf(old.length, new.length)
    var head = 0
    while (head < shortest && old[head] == new[head]) head++
    while (head > 0 && (splitsWord(old, head) || splitsWord(new, head))) head--
    var tail = 0
    while (tail < shortest - head && old[old.lastIndex - tail] == new[new.lastIndex - tail]) tail++
    while (tail > 0 && (splitsWord(old, old.length - tail) || splitsWord(new, new.length - tail))) tail--
    val hasCommon = !old.regionIsBlank(0, head) || !old.regionIsBlank(old.length - tail, old.length)
    return if (hasCommon) {
        ChangedWords(markOf(head, old.length - tail), markOf(head, new.length - tail))
    } else {
        ChangedWords(null, null)
    }
}

private fun markOf(start: Int, end: Int): TextMark? = if (start < end) TextMark(start, end) else null

private fun String.regionIsBlank(start: Int, end: Int): Boolean = (start until end).all { this[it].isWhitespace() }

/** Whether [index] lies inside a word of [text], or inside a surrogate pair. */
private fun splitsWord(text: String, index: Int): Boolean =
    index in 1..<text.length && isWordPart(text[index - 1]) && isWordPart(text[index])

private fun isWordPart(char: Char): Boolean = char.isLetterOrDigit() || char == '_' || char.isSurrogate()
