package com.vibeskoding.familiar.app.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.render.MarkdownParser
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.host.transcript.AgentsNow
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** A rotation takes the screen away for less than this. */
private val LINGER = 5.seconds

/**
 * Holds the agents panel of one session (pattern: MVVM). [agents] is what is known of them, and [conversationOf] gives
 * the conversation of one. An agent's conversation is followed only while the panel shows it, and is given up after.
 */
class AgentsModel(
    private val agents: Flow<AgentsNow>,
    private val conversationOf: (AgentId) -> AgentConversation,
    private val markdown: MarkdownParser,
    work: CoroutineDispatcher,
) : ViewModel() {
    /** What the person looks at; a new [reader] starts with nothing opened. */
    private sealed interface Visit {
        data object None : Visit

        data object All : Visit

        class One(val id: AgentId, val reader: AgentWorkReader) : Visit
    }

    private val visit = MutableStateFlow<Visit>(Visit.None)

    val state: StateFlow<AgentsState> = agents.map(::agentsStateOf).flowOn(work)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds), AgentsState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val place: StateFlow<AgentPlace> = visit.flatMapLatest { at ->
        when (at) {
            Visit.None -> flowOf(AgentPlace.Closed)
            Visit.All -> flowOf(AgentPlace.List)
            is Visit.One -> placeOf(at)
        }
    }.flowOn(work)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds), AgentPlace.Closed)

    /** Opens the list of agents, also from one of them. */
    fun openList() {
        visit.value = Visit.All
    }

    fun open(id: AgentId) {
        visit.value = Visit.One(id, AgentWorkReader(conversationOf(id), markdown))
    }

    fun close() {
        visit.value = Visit.None
    }

    fun toggle(key: String) {
        (visit.value as? Visit.One)?.reader?.toggle(key)
    }

    fun showAllCalls() {
        val reader = (visit.value as? Visit.One)?.reader ?: return
        viewModelScope.launch { reader.showAll() }
    }

    private fun placeOf(at: Visit.One): Flow<AgentPlace> {
        val known = agents.map { it as? AgentsNow.Known }
        val run = known.map { now -> now?.runs?.find { it.facts.id == at.id } }
        val line = known.map { now ->
            now?.runs?.find { it.facts.id == at.id }?.let { agentLineOf(it, now.aheadMillis) }
        }
        return combine(line, at.reader.work(run)) { agent, work -> AgentPlace.One(AgentDetail(agent, work)) }
    }
}
