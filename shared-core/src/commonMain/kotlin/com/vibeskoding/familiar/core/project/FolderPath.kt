package com.vibeskoding.familiar.core.project

private const val SEPARATOR = '/'
private const val HOME = "~"

/** One part of a path that can be opened: its [name] and the whole [path] up to it. */
public data class PathStep(val name: String, val path: String)

public fun isAbsolutePath(path: String?): Boolean = path?.startsWith(SEPARATOR) == true

/** [path] without slashes at its end; the root stays the root. */
public fun tidyPath(path: String): String = path.trimEnd(SEPARATOR).ifEmpty { path.take(1) }

/** The last part of [path], and the root by its slash. */
public fun nameOfPath(path: String): String = tidyPath(path).let { it.substringAfterLast(SEPARATOR).ifEmpty { it } }

/** The folder that holds [path], or null for the root. */
public fun parentOf(path: String): String? {
    val tidy = tidyPath(path)
    return if (tidy == "$SEPARATOR") null else tidy.substringBeforeLast(SEPARATOR).ifEmpty { "$SEPARATOR" }
}

/** The path of [name] in the folder [parent]. */
public fun childOf(parent: String, name: String): String = tidyPath(parent).trimEnd(SEPARATOR) + SEPARATOR + name

/** Every step from the root to [path], for the breadcrumb. O(length of the path x its depth). */
public fun stepsOf(path: String): List<PathStep> {
    val tidy = tidyPath(path)
    val ends = tidy.indices.filter { it > 0 && tidy[it] == SEPARATOR && tidy[it - 1] != SEPARATOR }
    val below = if (tidy == "$SEPARATOR") emptyList() else ends + tidy.length
    val root = PathStep("$SEPARATOR", "$SEPARATOR")
    return listOf(root) + below.map { end -> tidy.substring(0, end).let { PathStep(nameOfPath(it), it) } }
}

/**
 * The absolute path that the person means with [typed] (US-045.2): `~` is [home], and a path without a slash at its
 * start is below [current]. The computer resolves `..` and links afterwards. Null for nothing.
 */
public fun typedPath(typed: String, current: String, home: String): String? = when {
    typed.isBlank() -> null
    typed == HOME -> home
    typed.startsWith("$HOME$SEPARATOR") -> tidyPath(childOf(home, typed.drop(2)))
    isAbsolutePath(typed) -> tidyPath(typed)
    else -> tidyPath(childOf(current, typed))
}
