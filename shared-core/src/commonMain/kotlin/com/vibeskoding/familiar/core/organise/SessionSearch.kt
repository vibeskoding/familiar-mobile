package com.vibeskoding.familiar.core.organise

import com.vibeskoding.familiar.core.project.NameSearch
import com.vibeskoding.familiar.core.project.nameOfPath
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.cleanName

private val SPACES = Regex("\\s+")

/** The name of a session as every list shows it; empty when nobody named it. */
public fun nameOf(row: SessionRow): String = cleanName(row.name).ifEmpty { cleanName(row.title) }

/**
 * Finds sessions by the words of [query] in their name and the name of their folder (US-095.1). Every word must be
 * somewhere; case and accents do not count. [decompose] is the one of [NameSearch].
 */
public class SessionSearch(query: String, decompose: (String) -> String) {
    private val words = query.split(SPACES).filter { it.isNotEmpty() }.map { NameSearch(it, decompose) }

    /** True for a query without a word. */
    public val matchesAll: Boolean = words.isEmpty()

    /** O(words x length of the names). */
    public fun matches(row: SessionRow): Boolean {
        val names = listOf(nameOf(row), cleanName(nameOfPath(row.cwd.orEmpty())))
        return words.all { word -> names.any(word::isIn) }
    }

    /** The parts of [text] that a word of the query matches, in order and never overlapping. */
    public fun rangesIn(text: String): List<IntRange> {
        val merged = mutableListOf<IntRange>()
        words.flatMap { it.rangesIn(text) }.sortedBy { it.first }.forEach { next ->
            val last = merged.lastOrNull()
            if (last != null && next.first <= last.last + 1) {
                merged[merged.lastIndex] = last.first..maxOf(last.last, next.last)
            } else {
                merged += next
            }
        }
        return merged
    }
}
