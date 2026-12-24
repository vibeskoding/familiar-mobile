package com.vibeskoding.familiar.adapter.cli.agents

import com.vibeskoding.familiar.adapter.cli.AgentTranscript
import com.vibeskoding.familiar.adapter.cli.CliConversationReader
import com.vibeskoding.familiar.adapter.cli.FollowEnd
import com.vibeskoding.familiar.adapter.cli.followAgain
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.transcript.AgentsReader
import com.vibeskoding.familiar.host.transcript.AgentsSeen
import com.vibeskoding.familiar.host.transcript.ConversationReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration.Companion.seconds

private const val FIELD_SEPARATOR = '\t'

/** Reads the agents of a session from the files its CLI keeps of them. It writes nothing on either side. */
public class CliAgentsReader(private val connections: HostConnections) : AgentsReader {
    override fun agents(session: SessionRef): Flow<Outcome<AgentsSeen, HostError>> = flow {
        connections.followAgain(session.computerId, onFailure = { emit(Outcome.Failure(it)) }) { link ->
            // Each connection starts a new script, which reads every file again from its start.
            val ledger = AgentLedger()
            var failure: HostError? = null
            var brought = false
            link.follow(watchAgentsScript(session.sessionId)).collect { line ->
                when (line) {
                    is Outcome.Failure -> failure = line.error

                    is Outcome.Success -> ledger.take(line.value)?.let {
                        brought = true
                        emit(Outcome.Success(it))
                    }
                }
            }
            FollowEnd(failure, brought)
        }
    }

    override fun conversation(agent: AgentId): ConversationReader =
        CliConversationReader(connections, AgentTranscript(agent))
}

/** Folds the lines of one run of [watchAgentsScript]. It belongs to one coroutine. */
internal class AgentLedger {
    private val agents = LinkedHashMap<AgentId, AgentFacts>()

    /** Takes one [line]; the agents when it ends a round, else `null`. An unknown line is passed over. */
    fun take(line: String): AgentsSeen? {
        val fields = line.split(FIELD_SEPARATOR)
        return when (fields.first()) {
            FACTS_MARK -> {
                AgentLine.parse(fields.drop(1))?.let { agents[it.facts.id] = agents[it.facts.id].after(it) }
                null
            }

            ROUND_MARK -> fields.getOrNull(1)?.toLongOrNull()
                ?.let { AgentsSeen(agents.values.toList(), it.seconds.inWholeMilliseconds) }

            else -> null
        }
    }
}
