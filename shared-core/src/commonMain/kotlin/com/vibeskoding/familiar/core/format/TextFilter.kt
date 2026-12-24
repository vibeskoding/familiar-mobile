package com.vibeskoding.familiar.core.format

/**
 * Matches rows while the person types: every word of the query must appear in one of the row's texts, in any order and
 * whatever the case. An empty query matches everything. O(length of the texts) per word.
 */
public class TextFilter(query: String) {
    private val words = query.split(' ', '\t', '\n').filter { it.isNotEmpty() }

    public fun matches(vararg texts: String?): Boolean =
        words.all { word -> texts.any { it?.contains(word, ignoreCase = true) == true } }
}
