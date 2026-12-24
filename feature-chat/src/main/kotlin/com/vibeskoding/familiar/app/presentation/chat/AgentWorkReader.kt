package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.MarkdownParser
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentRun
import com.vibeskoding.familiar.core.transcript.AgentState
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transcript.ConversationLines
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.LiveConversation
import com.vibeskoding.familiar.host.transcript.PageCursor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

/** So many calls show at once, the newest; the rest when asked. */
private const val SHOWN_CALLS = 20

/** How the conversation of one agent is read: its [live] end, the pages before it and its [beginning]. */
class AgentConversation(
    val live: Flow<LiveConversation>,
    val earlier: suspend (PageCursor) -> Outcome<ConversationPage, HostError>,
    val beginning: suspend (PageCursor) -> Outcome<ConversationLines, HostError>,
)

/** Turns the [conversation] of one agent into what the panel shows. It belongs to one visit of that agent. */
internal class AgentWorkReader(private val conversation: AgentConversation, private val markdown: MarkdownParser) {
    /** What the person opened: the steps in [steps] and, with [isWhole], every call. */
    private data class Asked(val steps: OpenSteps = emptyMap(), val isWhole: Boolean = false)

    private val pages = EarlierPages(conversation.earlier)
    private val asked = MutableStateFlow(Asked())
    private val prompt = MutableStateFlow<List<ChatRow>>(emptyList())
    private val builder = ChatRowBuilder(markdown)

    /** The work of the agent, which [run] says the state of. Cold; each value costs one look at every line read. */
    fun work(run: Flow<AgentRun?>): Flow<AgentWork> = combine(live(), run, pages.pages, asked, prompt, ::workOf)

    fun toggle(key: String) = asked.update { it.copy(steps = it.steps.toggled(key)) }

    /** Shows every call and reads the pages before the first one until there are none. */
    suspend fun showAll() {
        asked.update { it.copy(isWhole = true) }
        var hasMore = true
        while (hasMore) hasMore = pages.load()
    }

    private fun live(): Flow<LiveConversation> = flow {
        var opening: Long? = null
        conversation.live.collect { live ->
            pages.follow(live)
            emit(live)
            if (live is LiveConversation.Open && live.opening != opening) {
                opening = live.opening
                prompt.value = promptOf(live)
            }
        }
    }

    /** What the agent was asked: the first message of its file, which a long file has far before its newest page. */
    private suspend fun promptOf(live: LiveConversation.Open): List<ChatRow> {
        val start = live.earlier?.let { conversation.beginning(it) }
        val entries = if (start is Outcome.Success) start.value.entries else live.entries
        val prompts = entries.filterIsInstance<ConversationEntry.Said>().map { it.item }
            .filterIsInstance<TranscriptItem.Prompt>()
        val text = prompts.firstOrNull()?.text
        return if (text.isNullOrBlank()) emptyList() else markdown.replyRows("0", text)
    }

    private fun workOf(
        live: LiveConversation,
        run: AgentRun?,
        pages: OlderPages,
        asked: Asked,
        prompt: List<ChatRow>,
    ): AgentWork = when (live) {
        LiveConversation.Loading -> AgentWork.Loading

        is LiveConversation.Failed -> AgentWork.Failed(problemOf(live.error))

        is LiveConversation.Open -> {
            val read = readConversation(live, pages)
            val isRunning = run?.state == AgentState.Running
            val turn = if (isRunning) TurnState.Working else TurnState.Idle
            val facts = CallFacts(read.results, live.progress.openCalls.keys, turn)
            val lines = builder.linesOf(read.entries, facts, asked.steps).values
            val calls = lines.map { it.calls() }.filter { it.isNotEmpty() }
            val shown = if (asked.isWhole) calls else calls.takeLast(SHOWN_CALLS)
            AgentWork.Content(
                report = if (isRunning) AgentReport.Pending else reportOf(lines),
                prompt = prompt,
                calls = shown.flatten(),
                shown = shown.sumOf(::countOf),
                total = maxOf(run?.tools ?: 0L, calls.sumOf(::countOf).toLong()),
                older = if (asked.isWhole || calls.size <= SHOWN_CALLS) read.older else Older.More,
                problem = live.problem?.let(::problemOf),
            )
        }
    }
}

/** The rows of the calls of a line; its other rows stand before them. */
private fun LineOfRows.calls(): List<ChatRow> = rows.dropWhile { !it.isCall() }

private fun ChatRow.isCall(): Boolean = this is ChatRow.Step && kind == StepKind.Tool

private fun countOf(calls: List<ChatRow>): Int = calls.count { it.isCall() }

/** The newest reply; after it the agent did nothing more, else it is no answer. */
private fun reportOf(lines: Collection<LineOfRows>): AgentReport {
    val rows = lines.lastOrNull { it.rows.isNotEmpty() }?.rows.orEmpty()
    val isAnswer = rows.isNotEmpty() && rows.all { it is ChatRow.Reply }
    return if (isAnswer) AgentReport.Written(rows) else AgentReport.None
}
