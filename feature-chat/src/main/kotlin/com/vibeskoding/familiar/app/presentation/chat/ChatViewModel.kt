package com.vibeskoding.familiar.app.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.render.MarkdownParser
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.LineLink
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.LiveConversation
import com.vibeskoding.familiar.host.transcript.PageCursor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

/** A rotation takes the screen away for less than this; a screen that stays away stops the reading. */
private val LINGER = 5.seconds

/** The pages before the live part of the conversation. They belong to one [opening] of it and are void after it. */
private data class OlderPages(
    val opening: Long? = null,
    val entries: List<ConversationEntry> = emptyList(),
    val results: Map<String, ToolResult> = emptyMap(),
    val links: List<LineLink> = emptyList(),
    val cursor: PageCursor? = null,
    val reading: Older = Older.More,
)

/**
 * Holds one conversation while its screen exists (pattern: MVVM, state out and events in). [live] is the followed end
 * of it, which goes on by itself after a [reconnect], and [earlier] reads the pages before; both stay in memory only.
 * [turn] is what the session does now.
 * Rows are built on [work], never on the main thread, and nothing is followed while no screen shows them.
 */
class ChatViewModel(
    live: Flow<LiveConversation>,
    turn: Flow<TurnState>,
    private val earlier: suspend (PageCursor) -> Outcome<ConversationPage, HostError>,
    private val reconnect: suspend () -> Unit,
    markdown: MarkdownParser,
    work: CoroutineDispatcher,
) : ViewModel() {
    private val pages = MutableStateFlow(OlderPages())
    private val open = MutableStateFlow<OpenSteps>(emptyMap())
    private val builder = ChatRowBuilder(markdown)

    /** Where the live part starts now; set by the same flow the screen shows. */
    private val liveStart = MutableStateFlow<LiveConversation.Open?>(null)

    val state: StateFlow<ChatState> =
        combine(
            live.onEach { liveStart.value = it as? LiveConversation.Open },
            // The conversation is shown before anything is known about the turn.
            turn.onStart { emit(TurnState.Unknown) }.distinctUntilChanged(),
            pages,
            open,
            ::stateOf,
        ).flowOn(work)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LINGER.inWholeMilliseconds), ChatState.Loading)

    /** The person asked to try again after a failure. */
    fun retry() {
        viewModelScope.launch { reconnect() }
    }

    /** Reads the page before the first row; does nothing while one is read and at the start of the conversation. */
    fun loadOlder() {
        val start = liveStart.value ?: return
        val before = pages.value.takeIf { it.opening == start.opening }
            ?: OlderPages(start.opening, cursor = start.earlier)
        val cursor = before.cursor
        if (cursor == null || before.reading == Older.Loading) return
        pages.value = before.copy(reading = Older.Loading)
        viewModelScope.launch {
            val next = when (val page = earlier(cursor)) {
                is Outcome.Failure -> before.copy(reading = Older.Failed)
                is Outcome.Success -> before.with(page.value)
            }
            // A new opening meanwhile made these pages void.
            pages.update { if (it.opening == next.opening) next else it }
        }
    }

    /** Opens the step with [key], or closes it. */
    fun toggle(key: String) = open.update { it.toggled(key) }

    private fun stateOf(
        conversation: LiveConversation,
        turn: TurnState,
        pages: OlderPages,
        open: OpenSteps,
    ): ChatState = when (conversation) {
        LiveConversation.Loading -> ChatState.Loading
        is LiveConversation.Failed -> ChatState.Failed(problemOf(conversation.error))
        is LiveConversation.Open -> contentOf(conversation, turn, pages.of(conversation), open)
    }

    private fun contentOf(
        conversation: LiveConversation.Open,
        turn: TurnState,
        pages: OlderPages?,
        open: OpenSteps,
    ): ChatState {
        val cursor = if (pages == null) conversation.earlier else pages.cursor
        val older = if (cursor == null) Older.None else pages?.reading ?: Older.More
        val rows = builder.rows(
            pages?.entries.orEmpty() + conversation.entries,
            CallFacts(pages?.results.orEmpty() + conversation.results, conversation.progress.openCalls.keys, turn),
            open,
            pages?.links.orEmpty() + conversation.links,
        )
        val progress = conversation.progress
        val problem = conversation.problem?.let(::problemOf)
        val isEmpty = rows.isEmpty() && older == Older.None && problem == null
        if (isEmpty) return ChatState.Empty
        return ChatState.Content(rows, older, problem, workingOf(progress, turn), progress.context?.limitTokens)
    }

    private fun OlderPages.of(live: LiveConversation.Open): OlderPages? = takeIf { it.opening == live.opening }

    private fun OlderPages.with(page: ConversationPage) = copy(
        entries = page.lines.entries + entries,
        results = page.lines.results + results,
        links = page.lines.links + links,
        cursor = page.earlier,
        reading = Older.More,
    )
}
