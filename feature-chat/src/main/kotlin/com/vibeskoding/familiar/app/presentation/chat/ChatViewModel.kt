package com.vibeskoding.familiar.app.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.render.MarkdownParser
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transcript.AgentsNow
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.LiveConversation
import com.vibeskoding.familiar.host.transcript.PageCursor
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A rotation takes the screen away for less than this; a screen that stays away stops the reading. */
private val LINGER = 5.seconds

/**
 * Holds one conversation while its screen exists (pattern: MVVM, state out and events in). [live] is the followed end
 * of it, which goes on by itself after a [reconnect], and [earlier] reads the pages before; both stay in memory only.
 * [turn] is what the session does now and [agents] what is known of the agents it started. [outgoing] are the messages
 * of this phone that are not in the transcript yet.
 * Rows are built on [work], never on the main thread, and nothing is followed while no screen shows them.
 */
class ChatViewModel(
    live: Flow<LiveConversation>,
    turn: Flow<TurnState>,
    agents: Flow<AgentsNow>,
    earlier: suspend (PageCursor) -> Outcome<ConversationPage, HostError>,
    private val reconnect: suspend () -> Unit,
    markdown: MarkdownParser,
    work: CoroutineDispatcher,
    outgoing: Flow<List<OutgoingPrompt>> = emptyFlow(),
) : ViewModel() {
    private val pages = EarlierPages(earlier)
    private val open = MutableStateFlow<OpenSteps>(emptyMap())
    private val builder = ChatRowBuilder(markdown)

    val state: StateFlow<ChatState> =
        combine(
            live.onEach(pages::follow),
            // The conversation is shown before anything is known about the turn or the agents.
            combine(
                turn.onStart { emit(TurnState.Unknown) }.distinctUntilChanged(),
                agents.onStart { emit(AgentsNow.Loading) }.map(::agentsOf).distinctUntilChanged(),
                ::Pair,
            ),
            pages.pages,
            open,
        ) { conversation, (turn, agents), pages, open ->
            stateOf(conversation, Now(turn, agents), pages, open)
        }.flowOn(work)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds), ChatState.Loading)

    /**
     * How many messages the person has sent from this phone while the conversation was watched; a message that waited
     * and goes out later is not sent again (US-140.6).
     */
    val sent: StateFlow<Int> = outgoing.newMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds), 0)

    /** The person asked to try again after a failure. */
    fun retry() {
        viewModelScope.launch { reconnect() }
    }

    /** Reads the page before the first row; does nothing while one is read and at the start of the conversation. */
    fun loadOlder() {
        viewModelScope.launch { pages.load() }
    }

    /** Opens the step with [key], or closes it. */
    fun toggle(key: String) = open.update { it.toggled(key) }

    private fun stateOf(conversation: LiveConversation, now: Now, pages: OlderPages, open: OpenSteps): ChatState =
        when (conversation) {
            LiveConversation.Loading -> ChatState.Loading
            is LiveConversation.Failed -> ChatState.Failed(problemOf(conversation.error))
            is LiveConversation.Open -> contentOf(conversation, now, readConversation(conversation, pages), open)
        }

    private fun contentOf(live: LiveConversation.Open, now: Now, read: ReadConversation, open: OpenSteps): ChatState {
        val progress = live.progress
        val askers = progress.openCalls.filterValues { it != ToolKind.Agent }.keys
        val facts = CallFacts(read.results, progress.openCalls.keys, now.turn, now.agents, askers)
        val rows = builder.rows(read.entries, facts, open, read.links)
        val problem = live.problem?.let(::problemOf)
        val isEmpty = rows.isEmpty() && read.older == Older.None && problem == null
        if (isEmpty) return ChatState.Empty
        val working = workingOf(progress, now.turn, now.agents)
        return ChatState.Content(rows, read.older, problem, working, progress.context?.limitTokens)
    }

    /** What the session does, beside what its conversation says. */
    private data class Now(val turn: TurnState, val agents: Map<String, AgentRun>)
}

/** The count of the ids that were not there before; what is there at the start was not sent now. O(n) each. */
private fun Flow<List<OutgoingPrompt>>.newMessages(): Flow<Int> = flow {
    var known: Set<String>? = null
    var count = 0
    collect { messages ->
        val ids = messages.mapTo(HashSet(), OutgoingPrompt::id)
        count += known?.let { before -> ids.count { it !in before } } ?: 0
        known = ids
        emit(count)
    }
}

/** The agents by the call that started them. O(n). */
private fun agentsOf(now: AgentsNow): Map<String, AgentRun> = when (now) {
    AgentsNow.Loading, is AgentsNow.Failed -> emptyMap()
    is AgentsNow.Known -> now.runs.mapNotNull { run -> run.facts.callId?.let { it to run } }.toMap()
}
