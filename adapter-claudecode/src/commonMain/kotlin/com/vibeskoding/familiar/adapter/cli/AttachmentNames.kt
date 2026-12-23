package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.text.asciiLower

// The shapes of the names an attachment line can hold. Each check is one pass over the name:
// the names come from the transcript, which is untrusted, so no backtracking pattern is used.

private val IMAGE_SUFFIXES = listOf(".png", ".jpg", ".jpeg", ".gif", ".webp")
private const val OWN_FOLDER = "attachments"
private const val PASTE_PREFIX = "paste-"
private const val DROP_PREFIX = "drop-"
private const val OWN_HEX_DIGITS = 16
private const val PASTE_SEGMENTS = 3
private const val DROP_SEGMENTS = 4

/** Where `attachments` stands in the path of a dropped file, counted from the end: folder, name. */
private const val DROP_ROOT_FROM_END = 3

internal fun isImageName(name: String): Boolean = IMAGE_SUFFIXES.any { suffix ->
    val start = name.length - suffix.length
    start >= 0 && suffix.indices.all { name[start + it].asciiLower() == suffix[it] }
}

/**
 * A file Familiar wrote for a pasted or dropped attachment, by the shape of its path:
 * `…/attachments/paste-<16 hex>.<ext>` or `…/attachments/drop-<16 hex>/<name>`, with either separator.
 */
internal fun isOwnFile(name: String): Boolean {
    val parts = name.split('/', '\\')
    val last = parts.last()
    val pasted = parts.size >= PASTE_SEGMENTS && parts[parts.size - 2] == OWN_FOLDER && isPasteName(last)
    val dropped = parts.size >= DROP_SEGMENTS && last.isNotEmpty() &&
        parts[parts.size - DROP_ROOT_FROM_END] == OWN_FOLDER && isDropFolder(parts[parts.size - 2])
    return pasted || dropped
}

private fun isHex(text: String): Boolean =
    text.length == OWN_HEX_DIGITS && text.all { it in '0'..'9' || it in 'a'..'f' }

private fun isPasteName(name: String): Boolean {
    val dot = name.indexOf('.')
    val extension = name.substring(dot + 1)
    return dot >= 0 && name.startsWith(PASTE_PREFIX) && isHex(name.substring(0, dot).removePrefix(PASTE_PREFIX)) &&
        extension.isNotEmpty() && extension.all { it in 'a'..'z' }
}

private fun isDropFolder(name: String): Boolean = name.startsWith(DROP_PREFIX) && isHex(name.removePrefix(DROP_PREFIX))

/** A path from a root: `/`, `~/`, a drive letter or a network share. */
internal fun isAbsolutePath(name: String): Boolean {
    val drive = name.getOrNull(1) == ':' && name[0].asciiLower() in 'a'..'z' && name.getOrNull(2).isSeparator()
    val home = name.startsWith('~') && name.getOrNull(1).isSeparator()
    return drive || home || name.startsWith('/') || name.startsWith("\\\\")
}

private fun Char?.isSeparator(): Boolean = this == '/' || this == '\\'

/** True for a selection mention (`path#L3-5`, `path#12`): it names lines of an open file, not an attached one. */
internal fun hasLineSuffix(name: String): Boolean {
    var start = digitsBefore(name, name.length)
    if (start == name.length) return false
    if (name.getOrNull(start - 1) == '-') {
        val first = digitsBefore(name, start - 1)
        if (first < start - 1) start = first
    }
    if (name.getOrNull(start - 1) == 'L') start--
    return name.getOrNull(start - 1) == '#'
}

/** Where the run of ASCII digits that ends at [end] begins. */
private fun digitsBefore(text: String, end: Int): Int {
    var at = end
    while (at > 0 && text[at - 1] in '0'..'9') at--
    return at
}

/** Something that reads as a path: it has a folder or an extension. */
internal fun isPathLike(name: String): Boolean {
    var at = name.length
    while (at > 0 && (name[at - 1].asciiLower() in 'a'..'z' || name[at - 1] in '0'..'9')) at--
    val hasExtension = at < name.length && name.getOrNull(at - 1) == '.'
    return hasExtension || name.any { it.isSeparator() }
}
