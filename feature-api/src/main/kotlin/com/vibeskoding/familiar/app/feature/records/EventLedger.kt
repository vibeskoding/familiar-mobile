package com.vibeskoding.familiar.app.feature.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.repository.RepositoryError

/** One event read from a computer's spool: metadata only, never the tool input (SR-44). */
data class HostEvent(val eventId: String, val sessionId: String, val kind: String, val eventAtMs: Long)

/** The last notification that was posted for a session. */
data class PostedNotification(val kind: NotificationKind, val postedAtMs: Long)

/** Which events of a computer were seen and what was announced, so that nothing is announced twice. */
interface EventLedger {
    /**
     * Records [events] and moves the place to resume to [newOffset], in one transaction. The result holds the events
     * seen for the first time: only those may notify.
     */
    suspend fun accept(
        computerId: Long,
        events: List<HostEvent>,
        newOffset: Long,
    ): Outcome<List<HostEvent>, RepositoryError>

    /** The byte offset of the computer's event file to go on from; 0 at first. */
    suspend fun offset(computerId: Long): Outcome<Long, RepositoryError>

    /** Records that a notification of [kind] was posted for [session] now. */
    suspend fun notified(session: SessionRef, kind: NotificationKind): Outcome<Unit, RepositoryError>

    suspend fun lastNotification(session: SessionRef): Outcome<PostedNotification?, RepositoryError>
}
