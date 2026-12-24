package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.adapter.cli.asHostError
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRef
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
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** How long a session that ended may still be listed as running. */
private val END_IS_LISTED_WITHIN = 5.seconds

/** The box and every dialog take more rows than this; `attach` prints one line with the job's name before them. */
private const val SCREEN_ROWS = 2

/**
 * Opens the CLI's own screens for the person: of a session, of all of them, and of a program started in a folder. A
 * session is attached under its lock of [locks], so an action of the app that runs ends first and the view comes last.
 */
public class CliTerminals(
    private val connections: HostConnections,
    private val sessions: SessionDirectory,
    private val locks: SessionLocks,
) : TerminalOpener {
    override suspend fun open(place: TerminalPlace, size: TerminalSize): Outcome<PlaceTerminal, OpenError> =
        if (place is TerminalPlace.Session) {
            locks.of(place.session).withLock { attach(place, size) }
        } else {
            attach(place, size)
        }

    private suspend fun attach(place: TerminalPlace, size: TerminalSize): Outcome<PlaceTerminal, OpenError> {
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

    private suspend fun run(
        link: HostLink,
        place: TerminalPlace,
        command: String,
        size: TerminalSize,
    ): Outcome<PlaceTerminal, OpenError> = link.openTerminal(command, size)
        .mapError(OpenError::Host)
        .map { channel -> LinkedTerminal(channel, link, trustReader(place)) { isOver(place) } }

    private fun trustReader(place: TerminalPlace): (TerminalScreen) -> FolderTrust =
        if (place is TerminalPlace.Session) ::sessionTrustOf else ::folderTrustOf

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
    private val trustOf: (TerminalScreen) -> FolderTrust,
    private val isOver: suspend () -> Boolean,
) : PlaceTerminal,
    TerminalChannel by channel {
    override suspend fun hasEnded(): Boolean = link.run(AttachScripts.NOTHING, SCRIPT_LIMIT) is Outcome.Success

    override fun folderTrust(screen: TerminalScreen): FolderTrust = trustOf(screen)

    override fun showsProgram(screen: TerminalScreen): Boolean =
        screen.rows.count { it.text.isNotEmpty() } >= SCREEN_ROWS

    override suspend fun isSessionOver(): Boolean = isOver()
}
