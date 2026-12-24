package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How long a removed session can be taken back (US-097.1). */
public val RESTORE_WINDOW: Duration = 60.seconds

/**
 * A session that leaves the computer's list at [endsAtMillis] unless the person takes it back. [confirmedFiles] are the
 * scratch files the person agreed to lose with it.
 */
public data class PendingRemoval(val session: SessionEntry, val endsAtMillis: Long, val confirmedFiles: Int = 0)

/**
 * Takes sessions off the background list after [RESTORE_WINDOW], so that a slip of the finger costs nothing. Until then
 * nothing happened on the computer: when the app ends before, the session simply stays. [onEnd] gets how each removal
 * ended that nobody took back.
 */
public class SessionRemovals(
    private val control: SessionControl,
    private val clock: WallClock,
    private val scope: CoroutineScope,
    private val onEnd: suspend (Outcome<Unit, ChangeError>) -> Unit,
) {
    private val current = MutableStateFlow<Map<SessionRef, PendingRemoval>>(emptyMap())

    /** The removals that can still be taken back, the oldest first. */
    public val pending: StateFlow<Map<SessionRef, PendingRemoval>> = current.asStateFlow()

    /** Starts the time of [session]; a second call for it changes nothing. */
    public fun remove(session: SessionEntry, confirmedFiles: Int = 0) {
        val endsAt = clock.nowMillis() + RESTORE_WINDOW.inWholeMilliseconds
        val removal = PendingRemoval(session, endsAt, confirmedFiles)
        val before = current.getAndUpdate { if (session.ref in it) it else it + (session.ref to removal) }
        if (session.ref !in before) scope.launch { endLater(removal) }
    }

    /** Takes [session] back; true when its time was still running. */
    public fun restore(session: SessionRef): Boolean = session in current.getAndUpdate { it - session }

    /** Whoever takes the removal out of the map first decides, so a session taken back is never removed. */
    private suspend fun endLater(removal: PendingRemoval) {
        delay(RESTORE_WINDOW)
        val ref = removal.session.ref
        val before = current.getAndUpdate { if (it[ref] === removal) it - ref else it }
        if (before[ref] === removal) {
            onEnd(control.change(removal.session, SessionChange.Dismiss(removal.confirmedFiles)))
        }
    }
}
