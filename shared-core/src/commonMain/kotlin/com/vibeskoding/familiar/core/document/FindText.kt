package com.vibeskoding.familiar.core.document

/**
 * Where [query] next occurs in [text] at or after [from], in any case, going on at the start after the end; null when
 * it does not occur. O(n * m) time for a text of n and a query of m characters, O(1) space.
 */
public fun nextMatch(text: String, query: String, from: Int): IntRange? {
    if (query.isEmpty()) return null
    val after = text.indexOf(query, from, ignoreCase = true)
    val start = if (after >= 0) after else text.indexOf(query, ignoreCase = true)
    return if (start >= 0) start until start + query.length else null
}
