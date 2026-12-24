package com.vibeskoding.familiar.core.report.redact

/** How far a rule reads from a seam before it is given the whole rest. */
private const val SEAM_WINDOW = 4096

/** A part of [text] that is read without copying it. */
private class Part(private val text: String, private val start: Int, end: Int) : CharSequence {
    override val length = end - start

    override fun get(index: Int): Char = text[start + index]

    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
        text.substring(start + startIndex, start + endIndex)

    override fun toString(): String = text.substring(start, start + length)
}

/**
 * What [rules] find at a seam, a place where something was removed: a token may start there although the joined text
 * shows no boundary. Every rule is read at the seams as if the text started there; what it matched is not read again.
 */
internal fun atSeams(rules: List<Rule>, form: FormText): List<Taken> =
    if (form.seams.isEmpty()) emptyList() else rules.flatMap { atSeams(it, form) }

private fun atSeams(rule: Rule, form: FormText): List<Taken> = buildList {
    val nextStart = rule.startsIn(form.text)
    val read = rule.atStarts()
    var index = 0
    while (index < form.seams.size) {
        // No seam between this one and the start can match, so a rule that finds nothing costs one search of the text.
        val start = nextStart(form.seams[index])
        if (start < 0) return@buildList
        index = form.seams.firstAtOrAfter(start)
        if (form.seams.getOrNull(index) == start) {
            val match = matchAt(start, form.text, read)
            match?.edit?.let { form.takenBy(it, start) }?.let(::add)
            // Past a match that stays, too: its rest stays for the same reason, and reading each would be quadratic.
            index = if (match == null) index + 1 else form.seams.firstAtOrAfter(maxOf(start + match.end, start + 1))
        }
    }
}

private fun matchAt(start: Int, text: String, read: (CharSequence) -> StartMatch?): StartMatch? {
    val end = minOf(start + SEAM_WINDOW, text.length)
    val near = read(Part(text, start, end))
    val isCut = near != null && start + near.end == end && end < text.length
    return if (isCut) read(Part(text, start, text.length)) else near
}

/** The index of the first place at or after [place], or the size of the list. */
private fun List<Int>.firstAtOrAfter(place: Int): Int = binarySearch(place).let { if (it < 0) -it - 1 else it }

/** The part of [edit], made at [at], that is not kept; null when all of it is. */
private fun FormText.takenBy(edit: TextEdit, at: Int): Taken? {
    val start = at + edit.start + edit.head
    val end = at + edit.end - edit.tail
    return if (end > start) taken(start, end, edit.text.substring(edit.head, edit.text.length - edit.tail)) else null
}
