package com.vibeskoding.familiar.core.report.redact

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.Foundation.NSMakeRange
import platform.Foundation.NSMatchingAnchored
import platform.Foundation.NSMatchingWithTransparentBounds
import platform.Foundation.NSRegularExpression
import platform.Foundation.NSRegularExpressionCaseInsensitive
import platform.Foundation.NSString
import platform.Foundation.NSTextCheckingResult
import platform.Foundation.create
import platform.Foundation.enumerateMatchesInString
import platform.Foundation.firstMatchInString
import platform.Foundation.precomposedStringWithCompatibilityMapping
import platform.Foundation.rangeAtIndex

@OptIn(ExperimentalForeignApi::class)
internal actual fun compilePattern(source: String, ignoreCase: Boolean): TextPattern {
    val options = if (ignoreCase) NSRegularExpressionCaseInsensitive else 0uL
    return IosTextPattern(NSRegularExpression(pattern = source, options = options, error = null))
}

@OptIn(BetaInteropApi::class)
internal actual fun nfkc(text: String): String =
    NSString.create(string = text).precomposedStringWithCompatibilityMapping

/** The regular expressions of iOS are those of ICU, as on Android. */
@OptIn(ExperimentalForeignApi::class)
private class IosTextPattern(private val pattern: NSRegularExpression) : TextPattern {
    override fun eachIn(text: String, action: (Found) -> Unit) {
        val whole = NSMakeRange(0uL, text.length.toULong())
        pattern.enumerateMatchesInString(text, options = 0uL, range = whole) { match, _, _ ->
            if (match != null) action(IosFound(text, match))
        }
    }

    override fun isIn(text: String): Boolean = first(text, options = 0uL) != null

    override fun startsIn(text: String): (Int) -> Int = { from ->
        val rest = NSMakeRange(from.toULong(), (text.length - from).toULong())
        pattern.firstMatchInString(text, NSMatchingWithTransparentBounds, rest)?.let { IosFound(text, it).start } ?: -1
    }

    override fun atStarts(): (CharSequence) -> Found? = { part ->
        val text = part.toString()
        first(text, options = NSMatchingAnchored)?.let { IosFound(text, it) }
    }

    private fun first(text: String, options: ULong): NSTextCheckingResult? =
        pattern.firstMatchInString(text, options, NSMakeRange(0uL, text.length.toULong()))
}

@OptIn(ExperimentalForeignApi::class)
private class IosFound(private val text: String, private val match: NSTextCheckingResult) : Found {
    override val start: Int get() = match.range.useContents { location.toInt() }
    override val end: Int get() = match.range.useContents { (location + length).toInt() }
    override val value: String get() = text.substring(start, end)

    override fun group(index: Int): String = match.rangeAtIndex(index.toULong()).useContents {
        if (length == 0uL) "" else text.substring(location.toInt(), (location + length).toInt())
    }
}
