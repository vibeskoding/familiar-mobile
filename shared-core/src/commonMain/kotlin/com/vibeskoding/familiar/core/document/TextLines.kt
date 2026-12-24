package com.vibeskoding.familiar.core.document

/**
 * One row of a text on the screen: the line [number], counted from 1, or a further piece of it when [starts] is false.
 */
public data class ShownLine(val number: Int, val text: String, val starts: Boolean = true)

/**
 * A line longer than this is shown in pieces. One text layout of a minified file of a few megabytes would block the
 * screen for seconds; the pieces hold every character.
 */
public const val LINE_PIECE_CHARS: Int = 2_000

/**
 * Cuts a text that arrives in parts into rows. Lines end with LF, CR LF or CR, also when the two characters of one end
 * arrive in different parts. O(n) time for n characters in all, and O(piece) state.
 */
public class LineCutter {
    private val rest = StringBuilder()
    private var number = 1
    private var starts = true
    private var afterReturn = false

    /** The rows that [text] completes. */
    public fun add(text: String): List<ShownLine> = buildList {
        for (char in text) {
            val secondHalfOfEnd = afterReturn && char == '\n'
            afterReturn = char == '\r'
            when {
                secondHalfOfEnd -> Unit

                char == '\n' || char == '\r' -> {
                    add(cut())
                    number++
                    starts = true
                }

                else -> {
                    if (rest.length >= LINE_PIECE_CHARS && !char.isLowSurrogate()) {
                        add(cut())
                        starts = false
                    }
                    rest.append(char)
                }
            }
        }
    }

    /** The last row; an end of line at the end of the file starts no further one. */
    public fun finish(): List<ShownLine> = if (rest.isEmpty()) emptyList() else listOf(cut())

    private fun cut(): ShownLine = ShownLine(number, rest.toString(), starts).also { rest.clear() }
}

/**
 * The rows of a text that grows at its end. Immutable: [plus] shares the rows that are already there, so a screen can
 * keep an older value. Reading a row costs O(log pages), adding a page O(pages).
 */
public class TextLines private constructor(private val pages: List<List<ShownLine>>, private val ends: List<Int>) :
    AbstractList<ShownLine>() {
    override val size: Int get() = ends.lastOrNull() ?: 0

    override fun get(index: Int): ShownLine {
        if (index !in indices) throw IndexOutOfBoundsException("row $index of $size")
        val page = pageOf(index)
        return pages[page][index - startOf(page)]
    }

    public operator fun plus(more: List<ShownLine>): TextLines =
        if (more.isEmpty()) this else TextLines(pages.plusElement(more), ends + (size + more.size))

    /** The row where the line [number] starts, or the last row when the text is shorter. O(log rows). */
    public fun rowOf(number: Int): Int {
        var low = 0
        var high = lastIndex
        while (low < high) {
            val middle = (low + high) ushr 1
            if (this[middle].number < number) low = middle + 1 else high = middle
        }
        return maxOf(low, 0)
    }

    private fun startOf(page: Int): Int = if (page == 0) 0 else ends[page - 1]

    private fun pageOf(index: Int): Int {
        val found = ends.binarySearch(index)
        // `ends` holds the first row after each page: a hit belongs to the next page.
        return if (found >= 0) found + 1 else -(found + 1)
    }

    public companion object {
        public val empty: TextLines = TextLines(emptyList(), emptyList())
    }
}

/** The text of the rows as one string with LF ends, for a viewer that needs all of it. O(n). */
public fun List<ShownLine>.joinedText(): String = buildString {
    this@joinedText.forEachIndexed { index, line ->
        if (index > 0 && line.starts) append('\n')
        append(line.text)
    }
}
