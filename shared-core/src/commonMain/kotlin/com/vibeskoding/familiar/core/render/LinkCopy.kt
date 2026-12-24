package com.vibeskoding.familiar.core.render

/**
 * What "Copy link", "Copy path" and "Copy relative path" put on the clipboard (US-199.4). Copying reads the text
 * only: nothing is opened or looked up on the computer.
 */
public sealed interface LinkCopy {
    /** An address, as it is written: its real target, never its label. */
    public data class Address(val address: String) : LinkCopy

    /**
     * A path: [path] is absolute when the folder of the project tells how; [relative] is set only when the path lies
     * inside that folder.
     */
    public data class File(val path: String, val relative: String?) : LinkCopy
}

/** A scheme. One letter is a drive, and a number after the colon is a line of a file, not the rest of an address. */
private val SCHEME = Regex("""^[A-Za-z][A-Za-z0-9+.\-]+:(?!\d+(?::\d+)?$)""")

/** The line, and perhaps the column, that a link names after its path. Line 0 and a line past an Int are none. */
private val PLACE = Regex("""(?::(\d+)(?::(\d+))?|#L(\d+)(?:-L?\d+)?)$""")

/**
 * What can be copied of the link [target], exactly as it is written in the text: an address when it has a scheme or is
 * only a place in a page, else a path, seen from the folder [project]. O(length).
 */
public fun linkCopyOf(target: String, project: String?): LinkCopy {
    val seen = oneLineText(target)
    val isAddress = SCHEME.containsMatchIn(target) || target.startsWith("#") || target.startsWith("//")
    return if (isAddress) LinkCopy.Address(seen) else fileOf(seen, project)
}

private fun fileOf(seen: String, project: String?): LinkCopy.File {
    val place = PLACE.find(seen)
    val written = if (place == null) seen else seen.substring(0, place.range.first)
    val suffix = place?.let(::suffixOf).orEmpty()
    val absolute = absolutePath(written, project)
    val relative = if (absolute == null || project == null) null else inside(absolute, project)
    return LinkCopy.File((absolute ?: written) + suffix, relative?.let { it + suffix })
}

private fun suffixOf(place: MatchResult): String {
    val line = (place.groups[1] ?: place.groups[3])?.value?.toIntOrNull()?.takeIf { it > 0 } ?: return ""
    val column = place.groups[2]?.value?.toIntOrNull()?.takeIf { it > 0 }
    return if (column == null) ":$line" else ":$line:$column"
}

/** [path] from the root, as far as it can be told from the folder of the project; `null` when it cannot. */
private fun absolutePath(path: String, project: String?): String? {
    val parts = path.split(PATH_SEPARATOR).filter { it.isNotEmpty() }
    return when {
        path.startsWith(PATH_SEPARATOR) -> joined(resolvedParts(parts))
        project == null || !project.startsWith(PATH_SEPARATOR) -> null
        parts.firstOrNull() == PATH_HOME -> homeOf(partsOf(project))?.let { joined(resolvedParts(it + parts.drop(1))) }
        path.startsWith(PATH_HOME) -> null
        else -> joined(resolvedParts(partsOf(project) + parts))
    }
}

/** [absolute] as seen from the folder [project], or `null` outside of it and for the folder itself. */
private fun inside(absolute: String, project: String): String? {
    val root = partsOf(project)
    val parts = partsOf(absolute)
    val isInside = parts.size > root.size && parts.subList(0, root.size) == root
    return if (isInside) parts.drop(root.size).joinToString(PATH_SEPARATOR.toString()) else null
}

private fun joined(parts: List<String>): String {
    val separator = PATH_SEPARATOR.toString()
    return parts.joinToString(separator, prefix = separator)
}
