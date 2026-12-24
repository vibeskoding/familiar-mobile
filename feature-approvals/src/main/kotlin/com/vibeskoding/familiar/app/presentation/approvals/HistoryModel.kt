package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.records.ApprovalLog
import com.vibeskoding.familiar.host.records.LoggedApproval
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the approval history shows (US-040). */
sealed interface HistoryState {
    data object Loading : HistoryState

    data object Failed : HistoryState

    /** The [entries] read so far, newest first; [hasMore] when older ones can be read. */
    data class Loaded(val entries: List<LoggedApproval>, val hasMore: Boolean) : HistoryState
}

/** Reads the history page by page; it works without a connection. */
class HistoryModel(private val log: ApprovalLog) {
    private val shown = MutableStateFlow<HistoryState>(HistoryState.Loading)

    val state: StateFlow<HistoryState> = shown.asStateFlow()

    /** Shows the newest page now and after every change, until it is cancelled. */
    suspend fun watch() = log.changes().collect { read(before = emptyList()) }

    /** Reads the newest page again after a failure. */
    suspend fun reload() = read(before = emptyList())

    /** Adds the page after the last entry on the screen. */
    suspend fun more() {
        (shown.value as? HistoryState.Loaded)?.takeIf { it.hasMore }?.let { read(before = it.entries) }
    }

    /** "Delete history", after the person confirmed it. */
    suspend fun clear() {
        if (log.clear() is Outcome.Failure) shown.value = HistoryState.Failed
    }

    private suspend fun read(before: List<LoggedApproval>) {
        shown.value = when (val page = log.page(before.lastOrNull()?.id, PAGE)) {
            is Outcome.Failure -> HistoryState.Failed
            is Outcome.Success -> HistoryState.Loaded(before + page.value, hasMore = page.value.size == PAGE)
        }
    }

    private companion object {
        const val PAGE = 50
    }
}
