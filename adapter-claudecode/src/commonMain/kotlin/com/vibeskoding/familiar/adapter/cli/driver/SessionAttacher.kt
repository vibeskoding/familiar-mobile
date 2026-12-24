package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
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

/**
 * Attaches to a session for one action, with the size its terminal has, and detaches after it. Actions on one session
 * run one after the other.
 */
internal class SessionAttacher(private val connections: HostConnections, private val sessions: SessionDirectory) {
    private val guard = Mutex()

    /** One lock for each session that was typed into; they are as few as the sessions a person opens. */
    private val locks = mutableMapOf<SessionRef, Mutex>()

    /** Runs [drive] on [session] and detaches in every case. */
    suspend fun <T> attached(
        session: SessionRef,
        drive: suspend (SessionRow, AttachedSession) -> T,
    ): Outcome<T, TypeError> = lockOf(session).withLock {
        try {
            val row = rowOf(session)
            Outcome.Success(attach(session, row) { drive(row, it) })
        } catch (refused: DriveStop) {
            Outcome.Failure(refused.error)
        }
    }

    private suspend fun lockOf(session: SessionRef): Mutex = guard.withLock { locks.getOrPut(session) { Mutex() } }

    /**
     * The session as the list knows it. A session that is blocked and idle just waits for its next message; one that
     * waits for something named, or has the status waiting, shows a dialog. The screen is checked as well.
     */
    private suspend fun rowOf(session: SessionRef): SessionRow {
        val row = sessions.session(session).first()?.row
            ?: stop(TypeError.Host(HostError.NotFound(session.sessionId)))
        if (row.inPanel || row.inOtherWindow) stop(TypeError.HeldElsewhere)
        if (!row.waitingFor.isNullOrEmpty() || row.status == STATUS_WAITING) stop(TypeError.NotAtPrompt)
        return row
    }

    private suspend fun <T> attach(session: SessionRef, row: SessionRow, drive: suspend (AttachedSession) -> T): T {
        val target = AttachTarget.of(row) ?: stop(TypeError.Host(HostError.Rejected("not a running job")))
        val link = connections.link(session.computerId).orStop()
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
