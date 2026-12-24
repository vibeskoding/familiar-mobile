package com.vibeskoding.familiar.app.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.PageCursor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What was read of the conversation. */
private sealed interface Reading {
    data object Loading : Reading

    data class Failed(val error: HostError) : Reading

    data class Ready(
        val entries: List<ConversationEntry>,
        val results: Map<String, ToolResult>,
        val cursor: PageCursor?,
        val older: Older,
    ) : Reading
}

/**
 * Holds one conversation while its screen exists (pattern: MVVM, state out and events in). It is read through [reader]
 * from the end backwards and kept in memory only. Rows are built on [work], never on the main thread.
 */
class ChatViewModel(
    private val reader: ConversationReader,
    private val session: SessionRef,
    work: CoroutineDispatcher,
) : ViewModel() {
    private val reading = MutableStateFlow<Reading>(Reading.Loading)
    private val open = MutableStateFlow<Set<String>>(emptySet())

    val state: StateFlow<ChatState> = combine(reading, open, ::stateOf)
        .flowOn(work)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ChatState.Loading)

    init {
        load()
    }

    /** The person asked to try again after a failure. */
    fun retry() {
        if (reading.value !is Reading.Failed) return
        reading.value = Reading.Loading
        load()
    }

    /** Reads the page before the first row; does nothing while one is read and at the start of the conversation. */
    fun loadOlder() {
        val ready = reading.value as? Reading.Ready ?: return
        val cursor = ready.cursor
        if (cursor == null || ready.older == Older.Loading) return
        reading.value = ready.copy(older = Older.Loading)
        viewModelScope.launch {
            reading.value = when (val page = reader.earlier(session, cursor)) {
                is Outcome.Failure -> ready.copy(older = Older.Failed)
                is Outcome.Success -> ready.after(page.value)
            }
        }
    }

    /** Opens the step with [key], or closes it. */
    fun toggle(key: String) = open.update { if (key in it) it - key else it + key }

    private fun load() {
        viewModelScope.launch {
            reading.value = when (val page = reader.latest(session)) {
                is Outcome.Failure -> Reading.Failed(page.error)
                is Outcome.Success -> Reading.Ready(emptyList(), emptyMap(), null, Older.None).after(page.value)
            }
        }
    }

    private fun Reading.Ready.after(page: ConversationPage) = Reading.Ready(
        entries = page.entries + entries,
        results = page.results + results,
        cursor = page.earlier,
        older = if (page.earlier == null) Older.None else Older.More,
    )
}

private fun stateOf(reading: Reading, open: Set<String>): ChatState = when (reading) {
    Reading.Loading -> ChatState.Loading

    is Reading.Failed -> ChatState.Failed(problemOf(reading.error))

    is Reading.Ready -> {
        val rows = chatRows(reading.entries, reading.results, open)
        if (rows.isEmpty() && reading.older == Older.None) ChatState.Empty else ChatState.Content(rows, reading.older)
    }
}
