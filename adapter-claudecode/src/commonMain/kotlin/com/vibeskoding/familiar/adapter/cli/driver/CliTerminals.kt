package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.terminal.OpenError
import com.vibeskoding.familiar.host.terminal.PlaceTerminal
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalOpener
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.flow.first

/** Opens the CLI's own screens for the person: `attach` for a session, `agents` for the agent view. */
public class CliTerminals(private val connections: HostConnections, private val sessions: SessionDirectory) :
    TerminalOpener {
    override suspend fun open(place: TerminalPlace, size: TerminalSize): Outcome<PlaceTerminal, OpenError> {
        val command = when (place) {
            is TerminalPlace.AgentView -> Outcome.Success(AttachScripts.AGENT_VIEW)
            is TerminalPlace.Session -> attach(place.session)
        }
        return when (command) {
            is Outcome.Success -> run(place.computerId, command.value, size)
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

    private suspend fun run(computerId: Long, command: String, size: TerminalSize): Outcome<PlaceTerminal, OpenError> =
        when (val link = connections.link(computerId)) {
            is Outcome.Failure -> Outcome.Failure(OpenError.Host(link.error))

            is Outcome.Success -> when (val opened = link.value.openTerminal(command, size)) {
                is Outcome.Success -> Outcome.Success(LinkedTerminal(opened.value, link.value))
                is Outcome.Failure -> Outcome.Failure(OpenError.Host(opened.error))
            }
        }
}

/** A terminal that remembers the [link] it runs on: another link that works says nothing about this one. */
private class LinkedTerminal(private val channel: TerminalChannel, private val link: HostLink) :
    PlaceTerminal,
    TerminalChannel by channel {
    override suspend fun hasEnded(): Boolean = link.run(AttachScripts.NOTHING, SCRIPT_LIMIT) is Outcome.Success
}
