package com.vibeskoding.familiar.core.files

private val SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

/**
 * The path that a link [target] of the document at [document] names, or null when it is an address or a place inside
 * the document. The path may still hold `..`: the computer resolves it, and the access rules judge the result. O(n).
 */
public fun linkedPath(document: String, target: String): String? {
    val path = target.substringBefore('#').substringBefore('?')
    return when {
        path.isEmpty() || SCHEME.containsMatchIn(target) || target.startsWith("//") -> null
        path.startsWith('/') -> path
        else -> "${document.substringBeforeLast('/')}/$path"
    }
}
