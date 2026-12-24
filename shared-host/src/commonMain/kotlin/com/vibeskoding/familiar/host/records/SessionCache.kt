package com.vibeskoding.familiar.host.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionState
import com.vibeskoding.familiar.host.repository.RepositoryError

/** One session as the phone last saw it. */
public data class CachedSession(
    public val sessionId: String,
    public val title: String,
    public val state: SessionState,
    public val folder: String,
    public val lastActivityAtMs: Long,
)

/** Where the next page of the cached list starts: strictly after the session [sessionId] active at [activityAtMs]. */
public data class SessionCursor(public val activityAtMs: Long, public val sessionId: String)

/** The last known sessions of each computer, shown until the computer answers (US-018). */
public interface SessionCache {
    /** Makes the cached list of [computerId] equal to [sessions]; the ones the computer no longer reports go. */
    public suspend fun replace(computerId: Long, sessions: List<CachedSession>): Outcome<Unit, RepositoryError>

    /** At most [limit] sessions, newest first, starting after [after]; the first page when it is null. */
    public suspend fun page(
        computerId: Long,
        after: SessionCursor?,
        limit: Int,
    ): Outcome<List<CachedSession>, RepositoryError>
}
