package com.vibeskoding.familiar.app.feature.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionState
import com.vibeskoding.familiar.host.repository.RepositoryError

/** One session as the phone last saw it. */
data class CachedSession(
    val sessionId: String,
    val title: String,
    val state: SessionState,
    val folder: String,
    val lastActivityAtMs: Long,
)

/** Where the next page of the cached list starts: strictly after the session [sessionId] active at [activityAtMs]. */
data class SessionCursor(val activityAtMs: Long, val sessionId: String)

/** The last known sessions of each computer, shown until the computer answers (US-018). */
interface SessionCache {
    /** Makes the cached list of [computerId] equal to [sessions]; the ones the computer no longer reports go. */
    suspend fun replace(computerId: Long, sessions: List<CachedSession>): Outcome<Unit, RepositoryError>

    /** At most [limit] sessions, newest first, starting after [after]; the first page when it is null. */
    suspend fun page(
        computerId: Long,
        after: SessionCursor?,
        limit: Int,
    ): Outcome<List<CachedSession>, RepositoryError>
}
