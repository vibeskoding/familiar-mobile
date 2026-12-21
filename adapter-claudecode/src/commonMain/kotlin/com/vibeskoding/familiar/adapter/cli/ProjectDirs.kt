package com.vibeskoding.familiar.adapter.cli

private const val SEPARATOR = '-'

private fun Char.isAsciiAlphanumeric(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

/**
 * The name of the CLI's per-project transcript folder for the working directory [dir]: every UTF-16 code unit outside
 * `A-Za-z0-9` becomes `-`. A character outside the Basic Multilingual Plane is two code units and gives two dashes.
 *
 * Time and space O(n), n = length of [dir] in code units.
 */
public fun encodeProjectDir(dir: String): String = buildString(dir.length) {
    for (char in dir) append(if (char.isAsciiAlphanumeric()) char else SEPARATOR)
}

/**
 * The working directory among [cwds] whose encoding is [dirName], or `null`. The encoding is not reversible (`/w/a.b`
 * and `/w/a-b` share one), so the first match in list order wins.
 *
 * Time O(total length of [cwds]), space O(longest cwd).
 */
public fun cwdForProjectDir(
    dirName: String,
    cwds: List<String>,
    caseSensitivity: CaseSensitivity = CaseSensitivity.Sensitive,
): String? {
    val want = dirName.foldedFor(caseSensitivity)
    return cwds.firstOrNull { encodeProjectDir(it).foldedFor(caseSensitivity) == want }
}

private fun String.foldedFor(caseSensitivity: CaseSensitivity): String = when (caseSensitivity) {
    CaseSensitivity.Sensitive -> this
    CaseSensitivity.Insensitive -> lowercase()
}
