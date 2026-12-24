package com.vibeskoding.familiar.host.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.repository.RepositoryError

/** One event read from a computer's spool: metadata only, never the tool input (SR-44). */
public data class HostEvent(
    public val eventId: String,
    public val sessionId: String,
    public val kind: String,
    public val eventAtMs: Long,
)

/** The last notification that was posted for a session. */
public data class PostedNotification(public val kind: NotificationKind, public val postedAtMs: Long)

/** Which events of a computer were seen and what was announced, so that nothing is announced twice. */
public interface EventLedger {
    /**
     * Records [events] and moves the place to resume to [newOffset], in one transaction. The result holds the events
     * seen for the first time: only those may notify.
     */
    public suspend fun accept(
        computerId: Long,
        events: List<HostEvent>,
        newOffset: Long,
    ): Outcome<List<HostEvent>, RepositoryError>

    /** The byte offset of the computer's event file to go on from; 0 at first. */
    public suspend fun offset(computerId: Long): Outcome<Long, RepositoryError>

    /** Records that a notification of [kind] was posted for [session] now. */
    public suspend fun notified(session: SessionRef, kind: NotificationKind): Outcome<Unit, RepositoryError>

    public suspend fun lastNotification(session: SessionRef): Outcome<PostedNotification?, RepositoryError>
}
