package com.vibeskoding.familiar.core.compose

/** How well a path fits what was typed; the first one is the best (familiar-vscode `composer-mentions.js`). */
private enum class MentionRank { NameStarts, NameHolds, PathHolds, NameInOrder, PathInOrder }

private class Ranked(val entry: MentionEntry, val rank: MentionRank) {
    val hidden = entry.path.startsWith('.') || "/." in entry.path
    val depth = entry.path.count { it == '/' }
}

private val bestFirst: Comparator<Ranked> = compareBy<Ranked> { it.rank }
    .thenBy { it.hidden }
    .thenBy { it.depth }
    .thenByDescending { it.entry.isFolder }
    .thenBy { it.entry.path }

/** The best [limit] of [entries] for the typed [query]. O(text of the entries + m log m) for m matches. */
public fun searchMentions(
    entries: List<MentionEntry>,
    query: String,
    limit: Int = MENTIONS_SHOWN,
): List<MentionEntry> {
    val wanted = query.trim().lowercase()
    return entries.mapNotNull { entry -> rankOf(entry, wanted)?.let { Ranked(entry, it) } }
        .sortedWith(bestFirst)
        .take(limit)
        .map { it.entry }
}

private fun rankOf(entry: MentionEntry, wanted: String): MentionRank? {
    val path = entry.path.lowercase()
    val name = path.substringAfterLast('/')
    return when {
        name.startsWith(wanted) -> MentionRank.NameStarts
        wanted in name -> MentionRank.NameHolds
        wanted in path -> MentionRank.PathHolds
        name.holdsInOrder(wanted) -> MentionRank.NameInOrder
        path.holdsInOrder(wanted) -> MentionRank.PathInOrder
        else -> null
    }
}

private fun String.holdsInOrder(letters: String): Boolean {
    var next = 0
    for (char in this) if (next < letters.length && char == letters[next]) next++
    return next == letters.length
}

/** More rows than this are not read; typing one more letter is faster. */
public const val MENTIONS_SHOWN: Int = 100
