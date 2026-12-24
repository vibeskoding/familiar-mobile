package com.vibeskoding.familiar.core.compose

/** How full the context gets before the program compacts it by itself (US-229). */
public sealed interface CompactWindow {
    /** The program picks the size for the model. */
    public data object Auto : CompactWindow

    public data class Tokens(val count: Long) : CompactWindow
}

/** Why a typed size is not one. */
public enum class WindowProblem { Empty, NotANumber, TooSmall, TooLarge }

public sealed interface WindowSize {
    public data class Valid(val window: CompactWindow) : WindowSize

    public data class Invalid(val problem: WindowProblem) : WindowSize
}

/** The smallest window the program takes: "auto, or at least 100k tokens" (`claude --help`, 2.1.357). */
private const val MIN_TOKENS = 100_000L
private const val MAX_TOKENS = 1_000_000_000L
private const val THOUSAND = 1_000L
private const val MILLION = 1_000_000L
private const val AUTO = "auto"
private const val MAX_DIGITS = 10
private const val MAX_FRACTION_DIGITS = 6
private const val DECIMAL = 10L

private val typedSize = Regex("""(\d{1,3}(?:[,_ ]\d{3})+|\d+)(?:\.(\d+))?\s*([km])?""")
private val groupMarks = Regex("[,_ ]")

/** The sizes offered by name (familiar-vscode `compact-window`, 94ccf7fc). */
public val COMPACT_WINDOW_PRESETS: List<CompactWindow> =
    listOf(CompactWindow.Auto) + listOf(200, 400, 600, 1_000).map { CompactWindow.Tokens(it * THOUSAND) }

/**
 * A size as the person types it, read as `/autocompact` reads one: `auto`, a count such as `250,000`, or a number with
 * `k` or `M`. A result that is no whole count of tokens is refused. O(length).
 */
public fun windowSizeOf(typed: String): WindowSize = when (val text = typed.trim().lowercase()) {
    "" -> WindowSize.Invalid(WindowProblem.Empty)

    AUTO -> WindowSize.Valid(CompactWindow.Auto)

    else -> typedSize.matchEntire(text)?.destructured?.let { (whole, fraction, suffix) ->
        windowOf(whole.replace(groupMarks, "").trimStart('0'), fraction.trimEnd('0'), multiplierOf(suffix))
    } ?: WindowSize.Invalid(WindowProblem.NotANumber)
}

private fun multiplierOf(suffix: String): Long = when (suffix) {
    "k" -> THOUSAND
    "m" -> MILLION
    else -> 1L
}

/** [whole] and [fraction] of the number typed, as digits. */
private fun windowOf(whole: String, fraction: String, multiplier: Long): WindowSize = when {
    whole.length > MAX_DIGITS -> WindowSize.Invalid(WindowProblem.TooLarge)

    // No multiplier has more zeros than this, so a longer fraction is never a whole count of tokens.
    fraction.length > MAX_FRACTION_DIGITS -> WindowSize.Invalid(WindowProblem.NotANumber)

    else -> countedWindow(whole.ifEmpty { "0" }.toLong(), fraction, multiplier)
}

/** Counted without a float, which would miss `1.1M`. */
private fun countedWindow(whole: Long, fraction: String, multiplier: Long): WindowSize {
    var scale = 1L
    repeat(fraction.length) { scale *= DECIMAL }
    val parts = fraction.ifEmpty { "0" }.toLong() * multiplier
    val tokens = whole * multiplier + parts / scale
    return when {
        parts % scale != 0L -> WindowSize.Invalid(WindowProblem.NotANumber)
        tokens < MIN_TOKENS -> WindowSize.Invalid(WindowProblem.TooSmall)
        tokens > MAX_TOKENS -> WindowSize.Invalid(WindowProblem.TooLarge)
        else -> WindowSize.Valid(CompactWindow.Tokens(tokens))
    }
}

/** The size in the short form the program takes: `auto`, `1M`, `400k`, or the whole count. */
public fun sizeTextOf(window: CompactWindow): String = when (window) {
    CompactWindow.Auto -> AUTO

    is CompactWindow.Tokens -> when {
        window.count % MILLION == 0L -> "${window.count / MILLION}M"
        window.count % THOUSAND == 0L -> "${window.count / THOUSAND}k"
        else -> window.count.toString()
    }
}

/** The message that sets [window] in a running session. */
public fun autocompactCommandOf(window: CompactWindow): String = "/autocompact " + sizeTextOf(window)
