package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.adapter.cli.asHostError
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.turnStateOf
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration.Companion.seconds

/** Longest wait for a short script of the driver. */
internal val SCRIPT_LIMIT = 10.seconds
private const val STATUS_WAITING = "waiting"

/** A session while it is attached: the [row] it was found by and its [screen]. [readAgain] reads its row anew. */
internal class Attachment(
    val row: SessionRow,
    val screen: AttachedSession,
    private val readAgain: suspend () -> SessionRow,
) {
    /**
     * Stops the drive unless the list, read just now, has the same process of the same job at this conversation, and it
     * is idle: a job can change its conversation, and a turn of another client can open a dialog, while keys are typed.
     */
    suspend fun requireStillIdle() {
        val now = readAgain()
        if (now.id != row.id || now.pid != row.pid) {
            stop(TypeError.Host(HostError.Rejected("another job runs this conversation now")))
        }
        requireIdle(now)
    }
}

/** Stops the drive unless [row] proves that the session is idle; every doubt counts against it. */
internal fun requireIdle(row: SessionRow): Unit = when (turnStateOf(row, progress = null)) {
    TurnState.Idle -> Unit
    TurnState.Working, TurnState.Compacting -> stop(TypeError.TurnRuns)
    TurnState.WaitingForPerson, TurnState.Unknown -> stop(TypeError.NotAtPrompt)
}

/**
 * Attaches to a session for one action, with the size its terminal has, and detaches after it. Actions on one session
 * run one after the other.
 */
internal class SessionAttacher(private val connections: HostConnections, private val sessions: SessionDirectory) {
    private val guard = Mutex()

    /** One lock for each session that was typed into; they are as few as the sessions a person opens. */
    private val locks = mutableMapOf<SessionRef, Mutex>()

    /** Runs [drive] on [session] and detaches in every case. */
    suspend fun <T> attached(session: SessionRef, drive: suspend (Attachment) -> T): Outcome<T, TypeError> =
        lockOf(session).withLock {
            try {
                refuseHeld(session)
                val link = connections.link(session.computerId).orStop()
                val row = runningRow(link, session)
                Outcome.Success(attach(link, row) { drive(Attachment(row, it) { runningRow(link, session) }) })
            } catch (refused: DriveStop) {
                Outcome.Failure(refused.error)
            }
        }

    private suspend fun lockOf(session: SessionRef): Mutex = guard.withLock { locks.getOrPut(session) { Mutex() } }

    /** Only the app's own list knows which window holds a session; the rest of it may be old and is not used. */
    private suspend fun refuseHeld(session: SessionRef) {
        val row = sessions.session(session).first()?.row
            ?: stop(TypeError.Host(HostError.NotFound(session.sessionId)))
        if (row.inPanel || row.inOtherWindow) stop(TypeError.HeldElsewhere)
    }

    /**
     * The one job that runs the conversation of [session], from a list read just now: a job keeps its id when its
     * conversation changes, so an older list could name a job that holds another one by now. Jobs that ended do not
     * count. A session that is blocked and idle just waits for its next message; one that waits for something named, or
     * has the status waiting, shows a dialog. The screen is checked as well. O(rows).
     */
    private suspend fun runningRow(link: HostLink, session: SessionRef): SessionRow {
        val rows = CliSessionSource(link).list().mapError { it.asHostError() }.orStop()
        val running = rows.filter { it.sessionId == session.sessionId.value && it.hasProcess }
        if (running.any { it.kind != SessionRow.KIND_BACKGROUND }) stop(TypeError.HeldElsewhere)
        val row = running.singleOrNull()
            ?: stop(TypeError.Host(HostError.Rejected("not exactly one job runs this conversation")))
        if (!row.waitingFor.isNullOrEmpty() || row.status == STATUS_WAITING) stop(TypeError.NotAtPrompt)
        return row
    }

    private suspend fun <T> attach(link: HostLink, row: SessionRow, drive: suspend (AttachedSession) -> T): T {
        val target = AttachTarget.of(row) ?: stop(TypeError.Host(HostError.Rejected("not a running job")))
        val size = terminalSizeOf(link.run(AttachScripts.size(target), SCRIPT_LIMIT).orStop().stdout)
            ?: stop(TypeError.Host(HostError.Failed("the size of the session's terminal is not known")))
        val channel = link.openTerminal(AttachScripts.attach(target), size).orStop()
        val caller = currentCoroutineContext()[Job] ?: EmptyCoroutineContext
        // The screen is read until the drive has ended by itself: after a cancel it still ends its paste or its walk.
        return withContext(NonCancellable) {
            try {
                coroutineScope {
                    val attached = AttachedSession(channel, size)
                    val reader = launch { attached.read() }
                    try {
                        withContext(caller) { drive(attached) }
                    } finally {
                        reader.cancelAndJoin()
                    }
                }
            } finally {
                channel.close()
            }
        }
    }
}

private fun <T> Outcome<T, HostError>.orStop(): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> stop(TypeError.Host(error))
}
