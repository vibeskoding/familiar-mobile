package com.vibeskoding.familiar.core.approval

import com.vibeskoding.familiar.core.digest.CodePointSet
import com.vibeskoding.familiar.core.render.TextMark
import com.vibeskoding.familiar.core.render.VisibleText
import com.vibeskoding.familiar.core.render.visibleText

/** Greek, Cyrillic, Armenian, Cherokee, Greek Extended, letterlike symbols and full-width forms: Latin lookalikes. */
private val LOOKALIKES = CodePointSet.of(
    listOf("370-3ff 400-52f 530-58f 13a0-13ff 1f00-1fff 2100-214f ab70-abbf ff01-ff5e"),
)

/** Spaces that look like the plain one but separate no words for a shell. */
private val ODD_SPACES = CodePointSet.of(listOf("a0-a0 1680-1680 2000-200a 202f-202f 205f-205f 3000-3000"))

/** The high surrogates of the mathematical alphabets, whose styled letters look like plain Latin ones. */
private const val STYLED_LATIN_HIGH = '\uD835'
private const val HEX_RADIX = 16
private const val ESCAPE_DIGITS = 4

/**
 * [raw] as a card shows it before a person decides (TE-52): [visibleText], and also every letter of another script or
 * style inside a word with Latin letters and every unusual space as an escape, because a name with one Cyrillic letter
 * reads like another word than it is. A text that is written in another script stays readable. Time and space O(n).
 */
public fun cardText(raw: String): VisibleText {
    val shown = visibleText(raw)
    val writer = LookalikeWriter(shown)
    var from = 0
    shown.marks.forEach { mark ->
        writer.words(from, mark.start)
        writer.escape(mark)
        from = mark.end
    }
    writer.words(from, shown.text.length)
    return writer.result()
}

/** [cardText] on one line: a line break is a mark, so one entry of a list can never look like two. */
public fun cardLine(raw: String): String = cardText(raw.replace("\r\n", "\n")).text.replace('\n', '\u23CE')

private fun isLatin(char: Char): Boolean = char in 'a'..'z' || char in 'A'..'Z'

private fun isLookalike(char: Char): Boolean = char.code in LOOKALIKES || char == STYLED_LATIN_HIGH

private fun isLetter(char: Char): Boolean = isLatin(char) || isLookalike(char)

/** Copies a visible text and moves its marks along while it writes more escapes. */
private class LookalikeWriter(source: VisibleText) {
    private val text = source.text
    private val out = StringBuilder(text.length)
    private val marks = mutableListOf<TextMark>()

    /** An escape that is there already. */
    fun escape(mark: TextMark) {
        marks += TextMark(out.length, out.length + mark.end - mark.start)
        out.append(text, mark.start, mark.end)
    }

    fun words(from: Int, until: Int) {
        var at = from
        while (at < until) {
            val end = wordEnd(at, until)
            word(at, end)
            at = end
        }
    }

    /** The end of the run of letters from [from], or the index after one other character. */
    private fun wordEnd(from: Int, until: Int): Int {
        var end = from
        while (end < until && isLetterAt(end, from)) end++
        return maxOf(end, from + 1)
    }

    /** Also the second half of a styled letter, which is a surrogate pair. */
    private fun isLetterAt(index: Int, wordFrom: Int): Boolean =
        isLetter(text[index]) || (index > wordFrom && text[index - 1] == STYLED_LATIN_HIGH)

    private fun word(from: Int, until: Int) {
        val letters = from until until
        val mixed = letters.any { isLatin(text[it]) } && letters.any { isLookalike(text[it]) }
        letters.forEach { index ->
            val char = text[index]
            if (char.code in ODD_SPACES || (mixed && !isLatin(char))) writeEscaped(char) else out.append(char)
        }
    }

    private fun writeEscaped(char: Char) {
        val start = out.length
        out.append("\\u").append(char.code.toString(HEX_RADIX).uppercase().padStart(ESCAPE_DIGITS, '0'))
        marks += TextMark(start, out.length)
    }

    fun result(): VisibleText = VisibleText(out.toString(), marks)
}
