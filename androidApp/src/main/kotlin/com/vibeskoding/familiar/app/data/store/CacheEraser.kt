package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/**
 * Clear cache (US-082, DEC-109): removes what can be rebuilt from the computer, in one transaction. Computers, pinned
 * host keys, the approval history, the event ledger and settings stay (US-082.1).
 */
internal class CacheEraser(private val database: FamiliarDatabase) {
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
