package com.vibeskoding.familiar.core.report.redact

private const val WORD = "A-Za-z0-9_"
private const val LINE_END = """\n\r\u2028\u2029"""
private const val SPACE = """\t\n\x0B\f\r \u00A0\u1680\u2000-\u200A\u2028\u2029\u202F\u205F\u3000\uFEFF"""
private const val EVERYTHING = """\x{0}-\x{10FFFF}"""

/** What a class escape stands for, inside brackets. */
private val sets = mapOf('d' to "0-9", 'w' to WORD, 's' to SPACE)

/** The same escapes negated; inside brackets only `[\s\S]`, "anything", uses one. */
private val negatedSets = mapOf('D' to "0-9", 'W' to WORD, 'S' to SPACE)

/** `\b` in front of a word and behind one. Every `\b` of the rules has a word on one known side: one look is enough. */
private const val WORD_START = "(?<![$WORD])"
private const val WORD_END = "(?![$WORD])"
private const val ANY = """[\s\S]"""

/** The start of the pattern, of a group (`(` or `(?:`) and of an alternative. */
private val opening = setOf(null, '(', ':', '|')
private val lookBehinds = listOf("(?<=", "(?<!")

/**
 * Reads the patterns of the report format shared with Familiar for Visual Studio Code (`src/core/redact.js`), which are
 * written for JavaScript. `\d`, `\w`, `\s`, `\b`, `^` and `$` mean something else in Java and something else again on
 * Android, so each one is spelled out here; everything else is the same in all three.
 *
 * Two marks are allowed that JavaScript does not have: a possessive `*+` or `++` after a group, because Java would
 * otherwise use one stack frame for each turn of the group.
 */
internal class SharedSyntax(private val pattern: String, private val isMultiline: Boolean) {
    private val parts = PatternParts(pattern)

    /** The pattern with the same meaning on every platform. */
    fun portable(): String = read(keepsEdges = true)

    /** The pattern without the tests of what stands before it: it is found wherever [portable] is, and more. */
    fun withoutEdges(): String = read(keepsEdges = false)

    private fun read(keepsEdges: Boolean): String = buildString {
        var at = 0
        while (at < pattern.length) {
            val isBehind = lookBehinds.any { pattern.startsWith(it, at) }
            at = when {
                pattern.startsWith(ANY, at) -> {
                    append("[$EVERYTHING]")
                    at + ANY.length
                }

                isBehind && !keepsEdges -> parts.endOfGroup(at)

                pattern[at] == '[' -> readBrackets(at)

                pattern[at] == '\\' -> {
                    val isEdge = pattern[at + 1] == 'b'
                    if (!isEdge) appendEscape(pattern[at + 1])
                    if (isEdge && keepsEdges) append(wordEdge(at))
                    at + 2
                }

                else -> {
                    appendPlain(pattern[at], keepsEdges)
                    at + 1
                }
            }
        }
    }

    private fun StringBuilder.appendPlain(character: Char, keepsEdges: Boolean) {
        when {
            character == '^' -> if (keepsEdges) append(if (isMultiline) "(?<![^$LINE_END])" else "(?<![$EVERYTHING])")
            character == '$' -> append(if (isMultiline) "(?![^$LINE_END])" else "(?![$EVERYTHING])")
            else -> append(character)
        }
    }

    /** Which edge the `\b` at [at] tests: it stands in front of a word where nothing of the word was read yet. */
    private fun wordEdge(at: Int): String = if (pattern.getOrNull(at - 1) in opening) WORD_START else WORD_END

    private fun StringBuilder.appendEscape(letter: Char) {
        when (letter) {
            in sets -> append('[').append(sets[letter]).append(']')
            in negatedSets -> append("[^").append(negatedSets[letter]).append(']')
            else -> append('\\').append(letter)
        }
    }

    /** Copies the brackets that open at [from] and answers where the text goes on. */
    private fun StringBuilder.readBrackets(from: Int): Int {
        append('[')
        var at = from + 1
        while (pattern[at] != ']') {
            if (pattern[at] == '\\') {
                val letter = pattern[at + 1]
                append(sets[letter] ?: "\\$letter")
                at += 2
            } else {
                // Java and ICU read a second "[" and "&&" inside brackets as set operations.
                if (pattern[at] == '[' || pattern[at] == '&') append('\\')
                append(pattern[at])
                at++
            }
        }
        append(']')
        return at + 1
    }
}
