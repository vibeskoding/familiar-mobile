package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.connection.HostConnections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private typealias Launched = Outcome<SessionRef, WakeError>

/**
 * One launch at a time for each session (US-051.5): whoever asks meanwhile waits for the same one. A launch belongs to
 * [scope] and not to its first caller, so a message that is cancelled takes no launch away from the others. A session
 * that the computer once copied instead of continuing is not launched again (US-051.4).
 */
internal class SessionLaunches(
    private val connections: HostConnections,
    private val launcher: SessionLauncher,
    private val scope: CoroutineScope,
) {
    private val lock = Mutex()
    private val running = mutableMapOf<SessionRef, Deferred<Launched>>()
    private val copied = mutableMapOf<SessionRef, WakeError.Copied>()

    suspend fun wake(session: SessionRef, row: SessionRow): Launched {
        val launch = lock.withLock {
            val earlier = copied[session]
            if (earlier != null) return Outcome.Failure(earlier)
            running.getOrPut(session) { scope.async { launch(session, row) } }
        }
        return launch.await()
    }

    private suspend fun launch(session: SessionRef, row: SessionRow): Launched {
        var result: Launched? = null
        try {
            return start(session, row).also { result = it }
        } finally {
            withContext(NonCancellable) {
                lock.withLock {
                    running.remove(session)
                    (result?.errorOrNull() as? WakeError.Copied)?.let { copied[session] = it }
                }
            }
        }
    }

    private suspend fun start(session: SessionRef, row: SessionRow): Launched =
        when (val link = connections.link(session.computerId)) {
            is Outcome.Failure -> Outcome.Failure(WakeError.Host(link.error))

            is Outcome.Success -> when (val resumed = launcher.resume(link.value, row)) {
                is Outcome.Failure -> resumed
                is Outcome.Success -> Outcome.Success(session)
            }
        }
}
