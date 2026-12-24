package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.flow.Flow

/** Every session of every computer, cached first and then live. */
public interface SessionDirectory {
    /** All sessions; emits the cached list now and a new list after every change. */
    public fun sessions(): Flow<List<SessionEntry>>

    /** One session, or null while it is not known. */
    public fun session(ref: SessionRef): Flow<SessionEntry?>

    /** The person asked to read the list again now. */
    public suspend fun refresh()

    /**
     * Makes sure that a process runs [session], so that a message can be typed into it, and returns the session to use
     * from then on. A background session that runs is returned as it is. A saved or stopped one is resumed in the
     * background without a prompt. Calls for one session share one launch, and nothing starts without a connection
     * (US-051, DEC-196). After an error the caller does not try again by itself.
     */
    public suspend fun wake(session: SessionRef): Outcome<SessionRef, WakeError>
}
