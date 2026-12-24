package com.vibeskoding.familiar.adapter.cli.probe

import com.vibeskoding.familiar.adapter.cli.sessions.CliBackgroundCheck
import com.vibeskoding.familiar.core.computer.SessionsFinding
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.SessionsLook
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionListError

/** Runs the command for the list of sessions, the one the app itself lives from (US-011.5, US-011.10). */
public class CliSessionsLook : SessionsLook {
    override suspend fun look(link: HostLink): SessionsFinding = when (val asked = CliBackgroundCheck.check(link)) {
        is Outcome.Success -> asked.value?.let { SessionsFinding.Off(it) } ?: SessionsFinding.Works
        is Outcome.Failure -> findingOf(asked.error)
    }
}

private fun findingOf(error: SessionListError): SessionsFinding = when (error) {
    is SessionListError.CommandFailed -> SessionsFinding.Fails(error.message)
    SessionListError.CommandNotFound -> SessionsFinding.Fails("")
    SessionListError.UnexpectedOutput -> SessionsFinding.Unreadable
    is SessionListError.Transport -> SessionsFinding.NoAnswer
}
