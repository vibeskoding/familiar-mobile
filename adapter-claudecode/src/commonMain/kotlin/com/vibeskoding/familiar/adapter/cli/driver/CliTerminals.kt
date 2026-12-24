package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.terminal.TerminalScreen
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

/** Opens the CLI's own screens for the person: `attach` for a session, `agents` for the agent view. */
public class CliTerminals(private val connections: HostConnections, private val sessions: SessionDirectory) :
    TerminalOpener {
    override suspend fun open(place: TerminalPlace, size: TerminalSize): Outcome<PlaceTerminal, OpenError> {
        val command = when (place) {
            is TerminalPlace.AgentView -> Outcome.Success(AttachScripts.AGENT_VIEW)
            is TerminalPlace.Session -> attach(place.session)
        }
        return when (command) {
            is Outcome.Success -> run(place, command.value, size)
            is Outcome.Failure -> command
        }
    }

    private suspend fun attach(session: SessionRef): Outcome<String, OpenError> {
        val row = sessions.session(session).first()?.row
        val target = row?.let(AttachTarget::of)
        return when {
            row != null && (row.inPanel || row.inOtherWindow) -> Outcome.Failure(OpenError.HeldElsewhere)
            target == null -> Outcome.Failure(OpenError.NotRunning)
            else -> Outcome.Success(AttachScripts.attach(target))
        }
    }

    private suspend fun run(place: TerminalPlace, command: String, size: TerminalSize) =
        when (val link = connections.link(place.computerId)) {
            is Outcome.Failure -> Outcome.Failure(OpenError.Host(link.error))

            is Outcome.Success -> when (val opened = link.value.openTerminal(command, size)) {
                is Outcome.Success -> Outcome.Success(LinkedTerminal(opened.value, link.value) { isOver(place) })
                is Outcome.Failure -> Outcome.Failure(OpenError.Host(opened.error))
            }
        }

    /**
     * Reads the list again, because the one at hand is from before the end. The session was on it when it was opened,
     * so one that is missing now is over too.
     */
    private suspend fun isOver(place: TerminalPlace): Boolean = when (place) {
        is TerminalPlace.AgentView -> false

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
