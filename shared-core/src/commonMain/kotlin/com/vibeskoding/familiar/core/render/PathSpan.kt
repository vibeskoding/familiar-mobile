package com.vibeskoding.familiar.core.render

/** The characters [start] until [end] of a text name the file or folder [path]; a line number after it is left out. */
public data class PathSpan(val start: Int, val end: Int, val path: String)

/** The longest path an operating system takes (Windows). A longer word is not judged, so its cost has a bound. */
private const val LONGEST_PATH = 32_767
private const val LONGEST_EXTENSION = 8
private const val SEPARATOR = '/'
private const val HOME = "~"
private const val UP = ".."
private const val HERE = "."
private val QUOTES = setOf('"', '\'', '`', '\u201c', '\u201d', '\u2018', '\u2019')
private val DELIMITERS = "<>,;|(){}".toSet() + QUOTES
private val BEFORE = "[*@".toSet()
private val AFTER = ".,;:!?)]}>*\u2026".toSet()

/** What tells an address, a pattern or an escape the app wrote from a path. */
private val NEVER_IN_PATHS = setOf('*', '?', '@', '=', '$', ':', '\\')

/** `:12`, `:12:5` or `#L12` after a path: a place in the file. */
private val PLACE = Regex("""(?::\d+(?::\d+)?|#L\d+(?:-L?\d+)?)$""")

/**
 * The paths in [text], in order. A word counts when it can hardly be anything else: it starts at the root, at home or
 * with a dot folder, ends with a slash, or has a slash and a file name with an extension. A bare file name, an address
 * and words such as "and/or" or "application/json" do not. Time O(n), a fixed number of passes over each word.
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
    while (start < end && text[end - 1] in AFTER) end--
    val word = text.substring(start, end)
    val path = PLACE.replace(word, "")
    return if (isPath(path)) PathSpan(start, end, path) else null
}

private fun isPath(word: String): Boolean {
    if (SEPARATOR !in word || "//" in word || word.any { it in NEVER_IN_PATHS }) return false
    val parts = word.split(SEPARATOR).filter { it.isNotEmpty() }
    val hasFileName = parts.isNotEmpty() && hasExtension(parts.last())
    return when (parts.firstOrNull()) {
        null -> false

        HOME, UP, HERE -> word.length > 2

        else -> when {
            word.startsWith(SEPARATOR) -> parts.size > 1 || hasFileName
            word.endsWith(SEPARATOR) -> parts.size > 1 && !isHost(parts.first())
            else -> hasFileName && !isHost(parts.first())
        }
    }
}

/** `a.kt` and `.env`, not `2.5` or `etc.`. */
private fun hasExtension(name: String): Boolean {
    val extension = name.substringAfterLast('.', missingDelimiterValue = "")
    return extension.length in 1..LONGEST_EXTENSION && extension.all { it.isLetterOrDigit() } &&
        extension.any { it.isLetter() }
}

/** `example.com/a.html` is an address without its scheme. A folder with a dot in its name is taken for one too. */
private fun isHost(first: String): Boolean = '.' in first.drop(1)

private val HOMES = setOf("home", "Users")

/**
 * Whether [path] lies outside the folder [project], an absolute path. Both are read as text: a link on the disk is not
 * followed. What cannot be told, such as whose home it is, counts as outside. O(length).
 */
public fun isOutside(path: String, project: String): Boolean {
    val root = partsOf(project)
    val parts = path.split(SEPARATOR).filter { it.isNotEmpty() }
    val target = when {
        path.startsWith(SEPARATOR) -> partsOf(path)
        parts.firstOrNull() == HOME -> homeOf(root)?.let { resolved(it + parts.drop(1)) }
        else -> resolved(root + parts)
    }
    return target == null || target.size < root.size || target.subList(0, root.size) != root
}

private fun partsOf(absolute: String): List<String> = resolved(absolute.split(SEPARATOR).filter { it.isNotEmpty() })

/** [parts] without `.` and with every `..` taken back; above the root is the root. */
private fun resolved(parts: List<String>): List<String> {
    val kept = ArrayList<String>(parts.size)
    for (part in parts) {
        when (part) {
            HERE -> Unit
            UP -> kept.removeLastOrNull()
            else -> kept += part
        }
    }
    return kept
}

/** The home folder the [project] lies in: `/home/name`, `/Users/name` or `/root`. */
private fun homeOf(project: List<String>): List<String>? = when (project.firstOrNull()) {
    in HOMES -> project.take(2).takeIf { it.size == 2 }
    "root" -> project.take(1)
    else -> null
}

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
