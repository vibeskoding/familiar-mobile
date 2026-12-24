package com.vibeskoding.familiar.core.render

private val HOMES = setOf("home", "Users")

/**
 * Whether [path] lies outside the folder [project], an absolute path. Both are read as text: a link on the disk is not
 * followed. What cannot be told, such as whose home it is, counts as outside. O(length).
 */
public fun isOutside(path: String, project: String): Boolean {
    val root = partsOf(project)
    val parts = path.split(PATH_SEPARATOR).filter { it.isNotEmpty() }
    val target = when {
        path.startsWith(PATH_SEPARATOR) -> partsOf(path)
        parts.firstOrNull() == PATH_HOME -> homeOf(root)?.let { resolvedParts(it + parts.drop(1)) }
        path.startsWith(PATH_HOME) -> null
        else -> resolvedParts(root + parts)
    }
    return target == null || target.size < root.size || target.subList(0, root.size) != root
}

internal fun partsOf(absolute: String): List<String> =
    resolvedParts(absolute.split(PATH_SEPARATOR).filter { it.isNotEmpty() })

/** [parts] without `.` and with every `..` taken back; above the root is the root. */
internal fun resolvedParts(parts: List<String>): List<String> {
    val kept = ArrayList<String>(parts.size)
    for (part in parts) {
        when (part) {
            PATH_HERE -> Unit
            PATH_UP -> kept.removeLastOrNull()
            else -> kept += part
        }
    }
    return kept
}

/** The home folder the [project] lies in: `/home/name`, `/Users/name` or `/root`. */
internal fun homeOf(project: List<String>): List<String>? = when (project.firstOrNull()) {
    in HOMES -> project.take(2).takeIf { it.size == 2 }
    "root" -> project.take(1)
    else -> null
}
