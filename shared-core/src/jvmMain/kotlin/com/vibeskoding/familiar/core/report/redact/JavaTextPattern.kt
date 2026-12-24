package com.vibeskoding.familiar.core.report.redact

import java.text.Normalizer
import java.util.regex.Matcher
import java.util.regex.Pattern

internal actual fun compilePattern(source: String, ignoreCase: Boolean): TextPattern =
    JavaTextPattern(Pattern.compile(source, if (ignoreCase) ANY_CASE else 0))

internal actual fun nfkc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC)

/** Android always compares every script when the case does not matter, so the JVM does too. */
private const val ANY_CASE = Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE

private class JavaTextPattern(private val pattern: Pattern) : TextPattern {
    override fun eachIn(text: String, action: (Found) -> Unit) {
        val matcher = pattern.matcher(text)
        val found = MatcherFound(matcher)
        while (matcher.find()) action(found)
    }

    override fun isIn(text: String): Boolean = pattern.matcher(text).find()

    override fun startsIn(text: String): (Int) -> Int {
        val matcher = pattern.matcher(text)
        return { from -> if (matcher.find(from)) matcher.start() else -1 }
    }

    override fun atStarts(): (CharSequence) -> Found? {
        val matcher = pattern.matcher("")
        val found = MatcherFound(matcher)
        return { part -> found.takeIf { matcher.reset(part).lookingAt() } }
    }
}

private class MatcherFound(private val matcher: Matcher) : Found {
    override val start: Int get() = matcher.start()
    override val end: Int get() = matcher.end()
    override val value: String get() = matcher.group()

    override fun group(index: Int): String = matcher.group(index).orEmpty()
}
