package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.CliFindings
import com.vibeskoding.familiar.core.computer.SessionsFinding
import com.vibeskoding.familiar.core.computer.VersionedFeature
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink

/** What one look at the command found, and what its version turns off. */
public data class ProbedCli(val findings: CliFindings, val featuresOff: Set<VersionedFeature>)

/** Looks for the command-line program on a connected computer; the agent adapter implements it. */
public fun interface CliProbe {
    /** [chosenPath] is the path the person typed for this computer, or `null` to search for the command. */
    public suspend fun probe(link: HostLink, chosenPath: String?): Outcome<ProbedCli, HostError>
}

/** Asks a computer whether it can list sessions; the agent adapter implements it. */
public fun interface SessionsLook {
    public suspend fun look(link: HostLink): SessionsFinding
}
