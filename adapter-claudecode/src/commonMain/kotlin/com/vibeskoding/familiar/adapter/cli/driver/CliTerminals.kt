package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.adapter.cli.asHostError
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.FolderTrust
import com.vibeskoding.familiar.host.terminal.OpenError
import com.vibeskoding.familiar.host.terminal.PlaceTerminal
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalOpener
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** How long a session that ended may still be listed as running. */
private val END_IS_LISTED_WITHIN = 5.seconds

/** Opens the CLI's own screens for the person: of a session, of all of them, and of a program started in a folder. */
public class CliTerminals(private val connections: HostConnections, private val sessions: SessionDirectory) :
    TerminalOpener {
    override suspend fun open(place: TerminalPlace, size: TerminalSize): Outcome<PlaceTerminal, OpenError> {
        if (place is TerminalPlace.Session && isHeld(place.session)) return Outcome.Failure(OpenError.HeldElsewhere)
        return connections.link(place.computerId).mapError(OpenError::Host).flatMap { link ->
            commandFor(link, place).flatMap { command -> run(link, place, command, size) }
        }
    }

    /** Only the app's own list knows which window holds a session; the rest of it may be old and is not used. */
    private suspend fun isHeld(session: SessionRef): Boolean =
        sessions.session(session).first()?.row?.let { it.inPanel || it.inOtherWindow } == true

    private suspend fun commandFor(link: HostLink, place: TerminalPlace): Outcome<String, OpenError> = when (place) {
        is TerminalPlace.AgentView -> Outcome.Success(AttachScripts.AGENT_VIEW)

        is TerminalPlace.Folder -> AttachScripts.inFolder(place.folder)?.let { Outcome.Success(it) }
            ?: Outcome.Failure(OpenError.Host(HostError.Rejected("not a folder a program can start in")))

        is TerminalPlace.Session -> CliSessionSource(link).list().mapError { OpenError.Host(it.asHostError()) }
            .flatMap { rows -> jobOf(place.session, rows) }.map(AttachScripts::attach)
    }

    /**
     * The one job that runs the conversation of [session]. [rows] is a list read just now: a job keeps its id when its
     * conversation changes, so an older list could name a job that shows another one by now. A job that waits for an
     * answer is fine, because the terminal is where the person gives it. O(rows).
     */
    private fun jobOf(session: SessionRef, rows: List<SessionRow>): Outcome<AttachTarget, OpenError> {
        val running = rows.filter { it.sessionId == session.sessionId.value && it.hasProcess }
        val target = running.singleOrNull()?.let(AttachTarget::of)
        return when {
            running.isEmpty() -> Outcome.Failure(OpenError.NotRunning)
            running.any { it.kind != SessionRow.KIND_BACKGROUND } -> Outcome.Failure(OpenError.HeldElsewhere)
            target == null -> Outcome.Failure(OpenError.Host(HostError.Rejected("no single job can be attached")))
            else -> Outcome.Success(target)
        }
    }

    private suspend fun run(
        link: HostLink,
        place: TerminalPlace,
        command: String,
        size: TerminalSize,
    ): Outcome<PlaceTerminal, OpenError> = link.openTerminal(command, size)
        .mapError(OpenError::Host)
        .map { channel -> LinkedTerminal(channel, link) { isOver(place) } }

    /**
     * Reads the list again, because the one at hand is from before the end. The session was on it when it was opened,
     * so one that is missing now is over too.
     */
    private suspend fun isOver(place: TerminalPlace): Boolean = when (place) {
        is TerminalPlace.AgentView -> false

        // The program was all there is.
        is TerminalPlace.Folder -> true

        is TerminalPlace.Session -> {
            sessions.refresh()
            withTimeoutOrNull(END_IS_LISTED_WITHIN) {
                sessions.session(place.session).map { it?.row?.hasProcess == true }.firstOrNull { !it }
            } != null
        }
    }
}

/** A terminal that remembers the [link] it runs on: another link that works says nothing about this one. */
private class LinkedTerminal(
    private val channel: TerminalChannel,
    private val link: HostLink,
    private val isOver: suspend () -> Boolean,
) : PlaceTerminal,
    TerminalChannel by channel {
    override suspend fun hasEnded(): Boolean = link.run(AttachScripts.NOTHING, SCRIPT_LIMIT) is Outcome.Success

    override fun folderTrust(screen: TerminalScreen): FolderTrust = folderTrustOf(screen)

    override suspend fun isSessionOver(): Boolean = isOver()
}
