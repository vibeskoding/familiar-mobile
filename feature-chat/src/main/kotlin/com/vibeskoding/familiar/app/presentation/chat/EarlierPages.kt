package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.LineLink
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.LiveConversation
import com.vibeskoding.familiar.host.transcript.PageCursor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** The pages before the live part of the conversation. They belong to one [opening] of it and are void after it. */
internal data class OlderPages(
    val opening: Long? = null,
    val entries: List<ConversationEntry> = emptyList(),
    val results: Map<String, ToolResult> = emptyMap(),
    val links: List<LineLink> = emptyList(),
    val cursor: PageCursor? = null,
    val reading: Older = Older.More,
) {
    fun with(page: ConversationPage) = copy(
        entries = page.lines.entries + entries,
        results = page.lines.results + results,
        links = page.lines.links + links,
        cursor = page.earlier,
        reading = Older.More,
    )
}

/** All of a conversation that was read: its live end and, before it, the pages asked for. */
internal data class ReadConversation(
    val entries: List<ConversationEntry>,
    val results: Map<String, ToolResult>,
    val links: List<LineLink>,
    val older: Older,
)

/** [live] with the [pages] before it, unless those belong to another opening. O(entries), references only. */
internal fun readConversation(live: LiveConversation.Open, pages: OlderPages): ReadConversation {
    val own = pages.takeIf { it.opening == live.opening }
    val cursor = if (own == null) live.earlier else own.cursor
    return ReadConversation(
        entries = own?.entries.orEmpty() + live.entries,
        results = own?.results.orEmpty() + live.results,
        links = own?.links.orEmpty() + live.links,
        older = if (cursor == null) Older.None else own?.reading ?: Older.More,
    )
}

/** Reads the pages before the live part of one conversation with [earlier], one at a time. They stay in memory. */
internal class EarlierPages(private val earlier: suspend (PageCursor) -> Outcome<ConversationPage, HostError>) {
    private val current = MutableStateFlow(OlderPages())
    val pages: StateFlow<OlderPages> = current

    /** Where the live part starts now; set by the same flow the screen shows. */
    private val liveStart = MutableStateFlow<LiveConversation.Open?>(null)

    fun follow(live: LiveConversation) {
        liveStart.value = live as? LiveConversation.Open
    }

    /**
     * Reads the page before the first line; does nothing while one is read and at the start of the conversation.
     * Returns whether there is more to read after it.
     */
    suspend fun load(): Boolean {
        val start = liveStart.value
        val before = current.value.takeIf { it.opening == start?.opening }
            ?: OlderPages(start?.opening, cursor = start?.earlier)
        val cursor = before.cursor
        if (cursor == null || before.reading == Older.Loading) return false
        current.value = before.copy(reading = Older.Loading)
        val next = when (val page = earlier(cursor)) {
            is Outcome.Failure -> before.copy(reading = Older.Failed)
            is Outcome.Success -> before.with(page.value)
        }
        // A new opening meanwhile made these pages void.
        current.update { if (it.opening == next.opening) next else it }
        return next.cursor != null && next.reading == Older.More
    }
}
