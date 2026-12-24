package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.CheckFindings
import com.vibeskoding.familiar.core.computer.CommandFinding
import com.vibeskoding.familiar.core.computer.Reach
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/** How the check-up looks at a computer. [cards] is `null` in a build that cannot look for approval cards. */
public class CheckTools(public val cli: CliProbe, public val sessions: SessionsLook, public val cards: CardsLook?)

/** Finds out why a computer is not ready (US-011). It installs and changes nothing. */
public class CheckUp(
    private val connections: HostConnections,
    private val tools: CheckTools,
    private val profiles: CliProfiles,
) {
    /**
     * Looks at [computerId] step by step and emits everything found so far after each step; the last value is complete.
     * Cold: every collection looks again, and cancelling it ends the script that runs.
     */
    public fun run(computerId: Long): Flow<CheckFindings> = flow {
        val start = CheckFindings(withCards = tools.cards != null)
        emit(start)
        when (val link = linkTo(computerId)) {
            is Outcome.Failure -> emit(start.copy(reach = link.error))
            is Outcome.Success -> look(computerId, link.value, start.copy(reach = Reach.Online))
        }
    }

    /** A person who asks for a check also asks for a new try, so a computer that was given up on is called again. */
    private suspend fun linkTo(computerId: Long): Outcome<HostLink, Reach> {
        if (stateOf(computerId) is ConnectionState.Offline) connections.retry(computerId)
        return when (val link = connections.link(computerId)) {
            is Outcome.Success -> link
            is Outcome.Failure -> Outcome.Failure(reachOf(stateOf(computerId)))
        }
    }

    private suspend fun stateOf(computerId: Long): ConnectionState? = connections.states().first()[computerId]

    private suspend fun FlowCollector<CheckFindings>.look(computerId: Long, link: HostLink, online: CheckFindings) {
        emit(online)
        val probed = tools.cli.probe(link, profiles.chosenPath(computerId).first())
        if (probed !is Outcome.Success) {
            emit(online.copy(reach = Reach.Unreachable))
            return
        }
        val computer = probed.value.findings
        var found = online.copy(computer = computer, featuresOff = probed.value.featuresOff)
        emit(found)
        if (computer.command is CommandFinding.Found) {
            profiles.remember(computerId, computer.versionText)
            found = found.copy(sessions = tools.sessions.look(link))
            emit(found)
        }
        tools.cards?.let { emit(found.copy(cards = it.look(computerId))) }
    }
}

private fun reachOf(state: ConnectionState?): Reach = when (state) {
    is ConnectionState.Offline -> when (state.reason) {
        OfflineReason.NoNetwork -> Reach.NoNetwork
        OfflineReason.Unreachable -> Reach.Unreachable
        OfflineReason.SignInRefused -> Reach.SignInRefused
        OfflineReason.IdentityNotTrusted -> Reach.IdentityNotTrusted
        OfflineReason.Incompatible -> Reach.Incompatible
    }

    null, ConnectionState.Idle, ConnectionState.Connecting, is ConnectionState.Online,
    is ConnectionState.Reconnecting, ConnectionState.Suspended,
    -> Reach.Unreachable
}
