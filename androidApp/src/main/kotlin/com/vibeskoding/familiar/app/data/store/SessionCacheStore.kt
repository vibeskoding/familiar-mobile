package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.db.Session_cache
import com.vibeskoding.familiar.core.session.SessionState

/** One row of the cached Sessions list: list metadata only, never message text (SR-44). */
internal data class CachedSession(
    val sessionId: String,
    val title: String,
    val state: SessionState,
    val folder: String,
    val lastActivityAtMs: Long,
)

/** Where the next page of the cached list starts: strictly after the session [sessionId] active at [activityAtMs]. */
internal data class SessionCursor(val activityAtMs: Long, val sessionId: String)

/** The cache-first Sessions list (US-018): one page at a time, newest first. */
internal class SessionCacheStore(private val database: FamiliarDatabase) {
    private val queries = database.sessionCacheQueries

    /**
     * Makes the cached list of [computerId] equal to [sessions] as read at [cachedAtMs]: every session is upserted and
     * the ones the host no longer reports are dropped, in one transaction, so a reader never sees a half-refreshed
     * list. O(n log m) for n sessions and m cached rows (one index probe each).
     */
    fun replace(computerId: Long, sessions: List<CachedSession>, cachedAtMs: Long) {
        database.transaction {
            sessions.forEach { session ->
                queries.upsertSession(
                    computerId = computerId,
                    sessionId = session.sessionId,
                    title = session.title,
                    state = session.state,
                    folder = session.folder,
                    lastActivityAtMs = session.lastActivityAtMs,
                    cachedAtMs = cachedAtMs,
                )
            }
            queries.deleteSessionsCachedBefore(computerId, cachedAtMs)
        }
    }

    /** At most [limit] sessions of [computerId], newest first, starting after [after] (the first page when null). */
    fun page(computerId: Long, after: SessionCursor?, limit: Long): List<Session_cache> {
        val cursor = after ?: FIRST_PAGE
        return queries.sessionsBefore(computerId, cursor.activityAtMs, cursor.sessionId, limit).executeAsList()
    }

    private companion object {
        /** Every real row sorts before this cursor: the largest time and the smallest session id. */
        val FIRST_PAGE = SessionCursor(activityAtMs = Long.MAX_VALUE, sessionId = "")
    }
}
