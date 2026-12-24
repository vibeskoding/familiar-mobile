package com.vibeskoding.familiar.adapter.cli.probe

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.core.computer.SessionsFinding
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.SessionsLook
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionListError

/** Runs the command for the list of sessions, the one the app itself lives from (US-011.5). */
public class CliSessionsLook : SessionsLook {
    override suspend fun look(link: HostLink): SessionsFinding = when (val listed = CliSessionSource(link).list()) {
        is Outcome.Success -> SessionsFinding.Works
        is Outcome.Failure -> findingOf(listed.error)
    }
}

private fun findingOf(error: SessionListError): SessionsFinding = when (error) {
    is SessionListError.CommandFailed -> SessionsFinding.Fails(error.message)
    SessionListError.CommandNotFound -> SessionsFinding.Fails("")
    SessionListError.UnexpectedOutput -> SessionsFinding.Unreadable
    is SessionListError.Transport -> SessionsFinding.NoAnswer
}
