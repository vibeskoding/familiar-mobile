package com.vibeskoding.familiar.host.transcript

import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.host.agent.HostError

/** What is known of the agents of a session. */
public sealed interface AgentsNow {
    public data object Loading : AgentsNow

    /** Nothing was read yet; trying goes on. */
    public data class Failed(val error: HostError) : AgentsNow

    /**
     * The agents as a tree in display order. The computer's clock is [aheadMillis] before the phone's; [problem] says
     * why changes cannot be seen now, else `null`.
     */
    public data class Known(val runs: List<AgentRun>, val aheadMillis: Long, val problem: HostError? = null) :
        AgentsNow
}
