package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentFacts
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.AgentSurroundings
import com.vibeskoding.familiar.core.transcript.agentRuns
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transcript.AgentsReader
import com.vibeskoding.familiar.host.transcript.AgentsSeen
import com.vibeskoding.familiar.host.transcript.LiveConversation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.shareIn
import kotlin.time.Duration.Companion.seconds

private val LINGER = 5.seconds

/** An agent that falls silent changes nothing on the computer, so its state is looked at again this often. */
private val LOOK_AGAIN = 15.seconds

/** What is known of the agents of a session. */
sealed interface AgentsNow {
    data object Loading : AgentsNow

    /** Nothing was read yet; trying goes on. */
    data class Failed(val error: HostError) : AgentsNow

    /**
     * The agents as a tree in display order. The computer's clock is [aheadMillis] before the phone's; [problem] says
     * why changes cannot be seen now, else `null`.
     */
    data class Known(val runs: List<AgentRun>, val aheadMillis: Long, val problem: HostError? = null) : AgentsNow
}

/** What a session's conversation says that decides whether its agents run. */
private data class Around(val conversation: LiveConversation.Open?, val turn: TurnState, val isAlive: Boolean)

/** What the computer said last, and how far its clock was before the phone's then. */
private data class Told(val agents: List<AgentFacts>?, val aheadMillis: Long, val problem: HostError?)

/** What decides about agents beside their own files. */
class AgentSources(
    val conversations: LiveConversations,
    val turn: (SessionRef) -> Flow<TurnState>,
    val sessions: () -> SessionDirectory,
)

/**
 * The one place that follows the agents of a session (pattern: repository). However many readers there are, the
 * computer is watched once, and not at all without one. Everything stays in memory.
 */
class SessionAgents(
    private val reader: () -> AgentsReader,
    private val sources: AgentSources,
    private val clock: WallClock,
    private val scope: CoroutineScope,
    private val work: CoroutineDispatcher,
) {
    private val lock = Any()
    private val shared = mutableMapOf<SessionRef, Flow<AgentsNow>>()

    /** The agents of [session] now and after every change, for as long as this is collected. */
    fun of(session: SessionRef): Flow<AgentsNow> = synchronized(lock) {
        shared.getOrPut(session) {
            follow(session).flowOn(work).shareIn(
                scope,
                SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds, replayExpirationMillis = 0L),
                replay = 1,
            )
        }
    }

    private fun follow(session: SessionRef): Flow<AgentsNow> =
        combine(told(session), around(session), ticks()) { told, around, now -> agentsNow(told, around, now) }
            .distinctUntilChanged()

    private fun told(session: SessionRef): Flow<Told> = flow {
        emitAll(
            reader().agents(session).scan(Told(agents = null, aheadMillis = 0L, problem = null)) { before, update ->
                when (update) {
                    is Outcome.Failure -> before.copy(problem = update.error)
                    is Outcome.Success -> toldBy(update.value)
                }
            },
        )
    }

    private fun toldBy(seen: AgentsSeen) =
        Told(seen.agents, aheadMillis = seen.atMillis - clock.nowMillis(), problem = null)

    private fun around(session: SessionRef): Flow<Around> = flow {
        val isAlive = sources.sessions().session(session).map { it?.row?.hasProcess == true }.distinctUntilChanged()
        val conversation = sources.conversations.of(session).map { it as? LiveConversation.Open }
        emitAll(combine(conversation, sources.turn(session), isAlive, ::Around))
    }

    private fun ticks(): Flow<Long> = flow {
        while (true) {
            emit(clock.nowMillis())
            delay(LOOK_AGAIN)
        }
    }
}

private fun agentsNow(told: Told, around: Around, nowMillis: Long): AgentsNow {
    val problem = told.problem
    val agents = told.agents ?: return if (problem == null) AgentsNow.Loading else AgentsNow.Failed(problem)
    val isBusy = around.turn == TurnState.Working || around.turn == TurnState.WaitingForPerson
    val surroundings = AgentSurroundings(
        results = around.conversation?.results.orEmpty(),
        open = if (isBusy) around.conversation?.progress?.openCalls?.keys.orEmpty() else emptySet(),
        isAlive = around.isAlive,
        nowMillis = nowMillis + told.aheadMillis,
    )
    return AgentsNow.Known(agentRuns(agents, surroundings), told.aheadMillis, problem)
}
