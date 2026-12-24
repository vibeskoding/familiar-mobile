package com.vibeskoding.familiar.host.transcript

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.host.agent.HostError
import kotlinx.coroutines.flow.Flow

/** Every agent a session started, as the computer saw them at [atMillis], its own time. */
public data class AgentsSeen(val agents: List<AgentFacts>, val atMillis: Long)

/** Reads the agents of a session without touching them. Nothing is stored. */
public interface AgentsReader {
    /**
     * The agents of [session] now and after every change, until the collection ends. A failure does not end the flow:
     * it says that nothing new can be seen until the next list.
     */
    public fun agents(session: SessionRef): Flow<Outcome<AgentsSeen, HostError>>

    /** Reads the conversation of [agent] in the session it is asked for. */
    public fun conversation(agent: AgentId): ConversationReader
}
