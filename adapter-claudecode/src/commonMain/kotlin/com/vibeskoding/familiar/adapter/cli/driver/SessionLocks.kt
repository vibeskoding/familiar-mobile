package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One lock for each session, shared by everything that attaches to it: an action holds it from before it reads the size
 * of the session's terminal until it detached, so the person's terminal, opened meanwhile, attaches after it and the
 * session ends up with the size of that view.
 */
public class SessionLocks {
    private val guard = Mutex()

    /** They are as few as the sessions a person opens or types into. */
    private val locks = mutableMapOf<SessionRef, Mutex>()

    internal suspend fun of(session: SessionRef): Mutex = guard.withLock { locks.getOrPut(session) { Mutex() } }
}
