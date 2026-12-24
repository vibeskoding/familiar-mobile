package com.vibeskoding.familiar.core.render

/** `:12`, `:12:5` or `#L12-L20` at the end of what was written, with the first line in one of the two groups. */
private val LINE_AT_END = Regex("""(?::(\d+)(?::\d+)?|#L(\d+)(?:-L?\d+)?)$""")

/** A link target that starts so is an address of another kind, such as `mailto:`, and never a file. */
private const val SCHEME_MARK = ':'
private const val QUERY_MARK = '?'
private const val ANCHOR_MARK = '#'

/**
 * [path] as the computer is asked for it: absolute as it is, one in the own home or relative to [project] joined to
 * them. `null` when it cannot be told where it lies (another person's home, no project) or when it holds a hidden
 * character: such a name is shown, never followed. `..` is left to the computer, which follows links first. O(length).
 */
public fun pathOnComputer(path: String, project: String?): String? {
    if (path.isEmpty() || visibleText(path).marks.isNotEmpty()) return null
    val first = path.substringBefore(PATH_SEPARATOR)
    return when {
        path.startsWith(PATH_SEPARATOR) -> path
        first == PATH_HOME -> project?.let { inHome(path.substringAfter(PATH_SEPARATOR, ""), it) }
        path.startsWith(PATH_HOME) -> null
        else -> project?.let { "${it.trimEnd(PATH_SEPARATOR)}$PATH_SEPARATOR$path" }
    }
}

private fun inHome(rest: String, project: String): String? =
    homeOf(partsOf(project))?.let { home -> (home + rest).joinToString("/", prefix = "/").trimEnd(PATH_SEPARATOR) }

/** The line [written] names after its path, or `null`. */
public fun lineNamed(written: String): Int? =
    LINE_AT_END.find(written)?.destructured?.let { (colon, hash) -> (colon + hash).toIntOrNull() }

/**
 * The file a Markdown link to [target] names, without its line; `null` for an address, an anchor and anything with a
 * scheme. Whether there is such a file only the computer can say. O(length).
 */
public fun linkedPath(target: String): String? =
    LINE_AT_END.replace(target, "").takeIf {
        it.isNotEmpty() && !it.startsWith(ANCHOR_MARK) && SCHEME_MARK !in it && QUERY_MARK !in it
    }

/** What a path leads to on the computer. */
public enum class PathKind { File, Folder }
