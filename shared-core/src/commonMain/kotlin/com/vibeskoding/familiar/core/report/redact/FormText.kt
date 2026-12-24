package com.vibeskoding.familiar.core.report.redact

/** The part `[from, until)` of the input that goes, and the [mark] in its place. */
internal data class Taken(val from: Int, val until: Int, val mark: String)

/**
 * A form of the input in which every character knows the range `[from, until)` of the input that it stands for. So what
 * a rule finds in any form is taken out of the input itself.
 */
internal class FormText(val text: String, private val from: IntArray, private val until: IntArray) {
    constructor(text: String) : this(text, IntArray(text.length) { it }, IntArray(text.length) { it + 1 })

    /** True when something was removed between the character at [index] and the one before it. */
    fun isSeam(index: Int): Boolean = index in 1..text.lastIndex && from[index] > until[index - 1]

    /** The places where something was removed. O(length). */
    val seams: List<Int> by lazy { (1..text.lastIndex).filter(::isSeam) }

    /** `[start, end)` of this form as a range of the input. */
    fun taken(start: Int, end: Int, mark: String) = Taken(from[start], until[end - 1], mark)

    /** This form after each of [finders] in turn; what they took out goes to [taken]. */
    fun after(finders: Iterable<Finder>, taken: MutableList<Taken>? = null): FormText =
        finders.fold(this) { form, finder -> form.changed(finder.editsOf(form.text), taken) }

    /** This form with [edits] made, which go from left to right without overlap. O(length). */
    private fun changed(edits: List<TextEdit>, taken: MutableList<Taken>?): FormText {
        if (edits.isEmpty()) return this
        val length = text.length + edits.sumOf { it.text.length - (it.end - it.start) }
        val out = FormWriter(length)
        var read = 0
        edits.forEach { edit ->
            val start = edit.start + edit.head
            val end = edit.end - edit.tail
            val firstFrom = if (start < text.length) from[start] else until[text.lastIndex]
            val lastUntil = if (end > start) until[end - 1] else firstFrom
            val middle = edit.text.substring(edit.head, edit.text.length - edit.tail)
            out.keep(read, start)
            out.write(middle, firstFrom, lastUntil)
            if (lastUntil > firstFrom) taken?.add(Taken(firstFrom, lastUntil, middle))
            read = end
        }
        out.keep(read, text.length)
        return out.form()
    }

    private inner class FormWriter(length: Int) {
        private val characters = StringBuilder(length)
        private val newFrom = IntArray(length)
        private val newUntil = IntArray(length)

        fun keep(start: Int, end: Int) {
            from.copyInto(newFrom, characters.length, start, end)
            until.copyInto(newUntil, characters.length, start, end)
            characters.append(text, start, end)
        }

        fun write(added: String, firstFrom: Int, lastUntil: Int) {
            val end = characters.length + added.length
            newFrom.fill(firstFrom, characters.length, end)
            newUntil.fill(lastUntil, characters.length, end)
            characters.append(added)
        }

        fun form() = FormText(characters.toString(), newFrom, newUntil)
    }

    /** This form with the mark of each of [taken] in place of its range. O(length + ranges x log ranges). */
    fun masked(taken: List<Taken>): String {
        val ranges = joined(taken)
        var next = 0
        var marked = -1
        return buildString(text.length) {
            text.forEachIndexed { index, character ->
                while (next < ranges.size && ranges[next].until <= from[index]) next++
                val range = ranges.getOrNull(next)
                if (range == null || range.from >= until[index]) {
                    append(character)
                } else if (marked != next) {
                    marked = next
                    append(range.mark)
                }
            }
        }
    }
}

/** Overlapping ranges as one, under the mark of the longest. */
private fun joined(taken: List<Taken>): List<Taken> {
    val out = mutableListOf<Taken>()
    var longest = 0
    taken.sortedWith(compareBy<Taken> { it.from }.thenByDescending { it.until }).forEach { each ->
        val last = out.lastOrNull()
        val size = each.until - each.from
        if (last == null || each.from >= last.until) {
            out += each
            longest = size
        } else {
            val mark = if (size > longest) each.mark else last.mark
            longest = maxOf(longest, size)
            out[out.lastIndex] = Taken(last.from, maxOf(last.until, each.until), mark)
        }
    }
    return out
}
