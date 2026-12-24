package com.vibeskoding.familiar.core.project

/** The dotless i of Turkish; it counts as the same letter as `i`, `I` and `İ` (US-047.1). */
private const val DOTLESS_I = 'ı'
private const val SHARP_S = 'ß'
private const val CAPITAL_SHARP_S = 'ẞ'

/** Combining marks: what is left of an accent after a letter was taken apart. */
private val MARKS = '\u0300'..'\u036F'

/**
 * Finds names while the person types: case and accents do not count, whatever the language of the phone. [decompose]
 * takes composed letters apart (Unicode NFD), which every platform does in its own way.
 */
public class NameSearch(query: String, private val decompose: (String) -> String) {
    private val wanted = plain(query.trim())

    /** True for an empty query. */
    public val matchesAll: Boolean = wanted.isEmpty()

    /** The entry of a folder: the query is a part of its name. */
    public fun isIn(name: String): Boolean = matchesAll || wanted in plain(name)

    /** A known project: the letters of the query stand in [text] in the same order, with gaps. O(length). */
    public fun isSpreadIn(text: String): Boolean {
        var next = 0
        for (letter in plain(text)) {
            if (next < wanted.length && letter == wanted[next]) next++
        }
        return next == wanted.length
    }

    /**
     * Every place in [name] that the query matches, as ranges of [name] itself; empty for an empty query. O(length).
     */
    public fun rangesIn(name: String): List<IntRange> {
        if (matchesAll) return emptyList()
        val sources = mutableListOf<Int>()
        val letters = StringBuilder(name.length)
        name.forEachIndexed { index, letter ->
            letters.append(plain(letter.toString()))
            while (sources.size < letters.length) sources += index
        }
        return generateSequence(letters.indexOf(wanted)) { letters.indexOf(wanted, it + wanted.length) }
            .takeWhile { it >= 0 }
            .map { sources[it]..sources[it + wanted.length - 1] }
            .toList()
    }

    /** Lower case is taken without a language, so Turkish rules never apply. */
    private fun plain(text: String): String = buildString(text.length) {
        for (letter in decompose(text)) {
            when (letter) {
                in MARKS -> Unit
                DOTLESS_I -> append('i')
                SHARP_S, CAPITAL_SHARP_S -> append("ss")
                else -> append(letter.lowercaseChar())
            }
        }
    }
}
