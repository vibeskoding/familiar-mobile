package com.vibeskoding.familiar.host.session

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
}
