package com.vibeskoding.familiar.core.report.redact

/** What has a meaning of its own outside brackets; a backslash starts a literal or a set. */
private const val SYNTAX = "([{^$.?*+|"

/** The length of `\uFFFF` and of `\xFF`. */
private const val UNICODE_ESCAPE = 6
private const val BYTE_ESCAPE = 4
private const val NONE_OR_MORE = "{0"
private val optional = setOf('?', '*')

/** Reads where the parts of a pattern end. Every answer takes O(length of the part). */
internal class PatternParts(private val pattern: String) {
    /**
     * Characters that every match holds, so that a text without one of them need not be searched. Only what stands
     * outside groups and brackets is read; an empty answer says nothing.
     */
    fun requiredCharacters(): String = buildString {
        var at = 0
        while (at < pattern.length) {
            val next = endOfPart(at)
            val character = pattern[next - 1]
            val isLiteral = pattern[at] !in SYNTAX && (next == at + 1 || !character.isLetterOrDigit())
            when {
                pattern[at] == '|' -> return ""
                isLiteral && !isOptional(next) -> append(character)
            }
            at = next
        }
    }

    private fun isOptional(next: Int) = pattern.getOrNull(next) in optional || pattern.startsWith(NONE_OR_MORE, next)

    /** Where the group, the brackets, the count, the escape or the character ends that starts at [at]. */
    private fun endOfPart(at: Int): Int = when (pattern[at]) {
        '(' -> endOfGroup(at)
        '[' -> endOfBrackets(at)
        '{' -> pattern.indexOf('}', at) + 1
        '\\' -> endOfEscape(at)
        else -> at + 1
    }

    private fun endOfEscape(at: Int): Int = when {
        pattern[at + 1] == 'u' -> at + UNICODE_ESCAPE
        pattern.startsWith("x{", at + 1) -> pattern.indexOf('}', at) + 1
        pattern[at + 1] == 'x' -> at + BYTE_ESCAPE
        else -> at + 2
    }

    private fun endOfBrackets(from: Int): Int {
        var at = from + 1
        while (pattern[at] != ']') at += if (pattern[at] == '\\') 2 else 1
        return at + 1
    }

    /** Where the text goes on after the group that opens at [from]. */
    fun endOfGroup(from: Int): Int {
        var depth = 0
        var at = from
        var isInBrackets = false
        do {
            when (pattern[at]) {
                '\\' -> at++
                '[' -> isInBrackets = true
                ']' -> isInBrackets = false
                '(' -> if (!isInBrackets) depth++
                ')' -> if (!isInBrackets) depth--
            }
            at++
        } while (depth > 0)
        return at
    }
}
