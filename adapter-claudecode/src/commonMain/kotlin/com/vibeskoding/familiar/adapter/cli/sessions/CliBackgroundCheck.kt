package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.adapter.cli.backgroundRefusalIn
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.BackgroundCheck
import com.vibeskoding.familiar.host.session.SessionListError

/** Lists the sessions once with the user's own command and reads why it refuses, if it does. */
public object CliBackgroundCheck : BackgroundCheck {
    override suspend fun check(link: HostLink): Outcome<BackgroundOff?, SessionListError> =
        when (val list = CliSessionSource(link).list()) {
            is Outcome.Success -> Outcome.Success(null)

            is Outcome.Failure -> {
                val reason = (list.error as? SessionListError.CommandFailed)?.message?.let(::backgroundRefusalIn)
                if (reason == null) list else Outcome.Success(reason)
            }
        }
}
