package com.vibeskoding.familiar.core.compose

/**
 * The `@` mention of [path] (US-031.2): `@path`, or `@"path"` when it holds white space. A path with a double quote
 * cannot be quoted, so it is written plain and made absolute with [root] (the session's folder) when it is relative.
 */
public fun mentionOf(path: String, root: String?): String = when {
    '"' in path -> "@" + if (path.startsWith("/") || root == null) path else root.trimEnd('/') + "/" + path
    path.any(Char::isWhitespace) -> "@\"$path\""
    else -> "@$path"
}

/** The mention of an absolute [path]. */
public fun mentionOf(path: String): String = mentionOf(path, root = null)
