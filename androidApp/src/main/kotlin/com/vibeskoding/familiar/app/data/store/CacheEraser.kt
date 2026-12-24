package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/**
 * Clear cache (US-082, DEC-109): removes what can be rebuilt from the computer, in one transaction. Computers, pinned
 * host keys, the approval history, the event ledger and settings stay (US-082.1).
 */
internal class CacheEraser(private val database: FamiliarDatabase) {
    /** The bytes of text and hashes that [clearComputer] would remove; O(rows of the computer). */
    fun sizeOf(computerId: Long): Long = database.transactionWithResult {
        val sessions = database.sessionCacheQueries.sessionBytesOf(computerId).executeAsOne()
        val bookmarks = database.bookmarkQueries.bookmarkBytesOf(computerId).executeAsOne()
        val offsets = database.hostStreamQueries.offsetBytesOf(computerId).executeAsOne()
        (sessions + bookmarks + offsets).toLong()
    }

    /** [sizeOf] of every computer. */
    fun sizeOfAll(): Long = database.transactionWithResult {
        allPages(0L, { it.id }) { database.computerQueries.computersAfter(it, PAGE_SIZE) }.sumOf { sizeOf(it.id) }
    }

    /** Clears the cache of one computer. */
    fun clearComputer(computerId: Long) {
        database.transaction {
            database.sessionCacheQueries.deleteSessionsOf(computerId)
            database.bookmarkQueries.deleteBookmarksOf(computerId)
            database.hostStreamQueries.deleteTranscriptOffsetsOf(computerId)
        }
    }

    /** Clears the cache of every computer. */
    fun clearAll() {
        database.transaction {
            database.sessionCacheQueries.deleteAllSessions()
            database.bookmarkQueries.deleteAllBookmarks()
            database.hostStreamQueries.deleteAllTranscriptOffsets()
        }
    }
}
