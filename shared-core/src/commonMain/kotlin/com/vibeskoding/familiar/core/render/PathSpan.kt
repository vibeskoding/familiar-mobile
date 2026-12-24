package com.vibeskoding.familiar.core.render

/** The characters [start] until [end] of a text name the file or folder [path]; a line number after it is left out. */
public data class PathSpan(val start: Int, val end: Int, val path: String)

/** The longest path an operating system takes (Windows). A longer word is not judged, so its cost has a bound. */
private const val LONGEST_PATH = 32_767
private const val LONGEST_EXTENSION = 8
internal const val PATH_SEPARATOR = '/'
internal const val PATH_HOME = "~"
internal const val PATH_UP = ".."
internal const val PATH_HERE = "."
private val QUOTES = setOf('"', '\'', '`', '\u201c', '\u201d', '\u2018', '\u2019')
private val DELIMITERS = "<>,;|(){}".toSet() + QUOTES
private val BEFORE = "[*@".toSet()
private val AFTER = ".,;:!?)]}>*\u2026".toSet()

private const val SCHEME_END = "://"

/** What tells an address, a pattern or an escape the app wrote from a path. */
private val NEVER_IN_PATHS = setOf('*', '?', '@', '=', '$', ':', '\\')

/** `:12`, `:12:5` or `#L12` after a path: a place in the file. */
private val PLACE = Regex("""(?::\d+(?::\d+)?|#L\d+(?:-L?\d+)?)$""")

/**
 * The paths in [text], in order. A word counts when it can hardly be anything else: it starts at the root, at a home or
 * with a dot folder, ends with a slash, or has a slash and a file name with an extension. A word that goes up with `..`
 * always counts, since that is how a path leaves the project unseen. A bare file name, an address and words such as
 * "and/or" or "application/json" do not. Time O(n), a fixed number of passes over each word.
 */
public fun findPaths(text: String): List<PathSpan> {
    val found = mutableListOf<PathSpan>()
    var start = 0
    while (start < text.length) {
        var end = start
        while (end < text.length && !text[end].isWhitespace() && text[end] !in DELIMITERS) end++
        pathIn(text, start, end)?.let(found::add)
        start = end + 1
    }
    return found
}

private fun pathIn(text: String, from: Int, until: Int): PathSpan? {
    if (until - from !in 2..LONGEST_PATH) return null
    var start = from
    var end = until
    while (start < end && text[start] in BEFORE) start++
    while (start < end && text[end - 1] in AFTER && !endsUp(text, start, end)) end--
    val word = text.substring(start, end)
    val path = PLACE.replace(word, "")
    return if (isPath(path)) PathSpan(start, end, path) else null
}

/** Whether the word ends in `/..`: these dots are a part of the path, not the end of a sentence. */
private fun endsUp(text: String, start: Int, end: Int): Boolean =
    end - start > PATH_UP.length && text.startsWith("$PATH_SEPARATOR$PATH_UP", end - PATH_UP.length - 1)

private fun isPath(word: String): Boolean {
    val parts = word.split(PATH_SEPARATOR).filter { it.isNotEmpty() }
    return when {
        PATH_SEPARATOR !in word || SCHEME_END in word -> false
        PATH_UP in parts -> word.length > PATH_UP.length + 1
        word.any { it in NEVER_IN_PATHS } -> false
        else -> isPlainPath(word, parts)
    }
}

private fun isPlainPath(word: String, parts: List<String>): Boolean {
    val hasFileName = parts.isNotEmpty() && hasExtension(parts.last())
    val first = parts.firstOrNull() ?: return false
    return when {
        first == PATH_HERE || isHome(first) -> parts.size > 1
        word.startsWith(PATH_SEPARATOR) -> parts.size > 1 || hasFileName
        word.endsWith(PATH_SEPARATOR) -> parts.size > 1 && !isHost(first)
        else -> hasFileName && !isHost(first)
    }
}

/** `~` or `~name`, the home of somebody else; `~5` is a number. */
private fun isHome(first: String): Boolean = first.startsWith(PATH_HOME) && first.getOrNull(1)?.isDigit() != true

/** `a.kt` and `.env`, not `2.5` or `etc.`. */
private fun hasExtension(name: String): Boolean {
    val extension = name.substringAfterLast('.', missingDelimiterValue = "")
    return extension.length in 1..LONGEST_EXTENSION && extension.all { it.isLetterOrDigit() } &&
        extension.any { it.isLetter() }
}

/** `example.com/a.html` is an address without its scheme. A folder with a dot in its name is taken for one too. */
private fun isHost(first: String): Boolean = '.' in first.drop(1)

/** This line with its paths marked; the words of a link keep only the link. O(characters + spans x log spans). */
public fun RichLine.withPaths(): RichLine {
    val links = SpanWalk(spans.filter { it.style is InlineStyle.Link })
    val codes = SpanWalk(spans.filter { it.style == InlineStyle.Code })
    val paths = findPaths(text).filterNot(links::meets)
        .map { InlineSpan(it.start, it.end, InlineStyle.Path(it.path, isInCode = codes.meets(it))) }
    return if (paths.isEmpty()) this else copy(spans = spans + paths)
}

/** Walks along [spans], none of which lies in another, while it is asked about paths from left to right. */
private class SpanWalk(spans: List<InlineSpan>) {
    private val sorted = spans.sortedBy { it.start }
    private var next = 0

    fun meets(path: PathSpan): Boolean {
        while (next < sorted.size && sorted[next].end <= path.start) next++
        return next < sorted.size && sorted[next].start < path.end
    }
}
