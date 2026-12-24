package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.Bookmark
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/** The bookmarked messages (US-146), by session and message key. */
internal class BookmarkStore(private val database: FamiliarDatabase) {
    private val queries = database.bookmarkQueries

    fun add(computerId: Long, sessionId: String, messageKey: String, createdAtMs: Long) {
        queries.addBookmark(computerId, sessionId, messageKey, createdAtMs)
    }

    fun remove(computerId: Long, sessionId: String, messageKey: String) {
        queries.removeBookmark(computerId, sessionId, messageKey)
    }

    /** Every bookmarked key of one session as of one moment, read in pages; O(n) in its bookmarks. */
    fun keysOf(computerId: Long, sessionId: String): Set<String> = database.transactionWithResult {
        allPages("", { it }) { queries.bookmarkedKeysAfter(computerId, sessionId, it, PAGE_SIZE) }.toSet()
    }

    /** At most [limit] bookmarks, newest first, older than [beforeId] (the first page when null). */
    fun page(beforeId: Long?, limit: Long): List<Bookmark> =
        queries.bookmarksBefore(beforeId ?: Long.MAX_VALUE, limit).executeAsList()
}
