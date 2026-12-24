package com.vibeskoding.familiar.app.presentation.approvals

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.approval.CardDecision
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.signing.hexOf
import com.vibeskoding.familiar.host.records.ApprovalDecision
import com.vibeskoding.familiar.host.records.ApprovalLog
import com.vibeskoding.familiar.host.records.AuthMethod
import com.vibeskoding.familiar.host.records.LoggedApproval
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the approval history shows (US-040). */
@Immutable
sealed interface HistoryState {
    data object Loading : HistoryState

    data object Failed : HistoryState

    /** The [entries] read so far, newest first; [hasMore] when older ones can be read. */
    data class Loaded(val entries: List<HistoryRow>, val hasMore: Boolean) : HistoryState
}

/** How the person was confirmed for an answer. */
enum class HistoryProof { Biometric, ScreenLock, None }

/** One answer of the history. [reason] is the person's own text of a denial. */
@Immutable
data class HistoryRow(
    val id: Long,
    val decision: CardDecision,
    val tool: String,
    val inputHash: String,
    val proof: HistoryProof,
    val reason: String?,
    val decidedAtMillis: Long,
)

private fun rowOf(logged: LoggedApproval): HistoryRow = logged.entry.run {
    HistoryRow(
        id = logged.id,
        decision = when (outcome.decision) {
            ApprovalDecision.Allowed -> CardDecision.Allowed
            ApprovalDecision.Denied -> CardDecision.Denied
            ApprovalDecision.Answered -> CardDecision.Answered
        },
        tool = tool,
        inputHash = hexOf(inputHash),
        proof = when (outcome.authMethod) {
            AuthMethod.Biometric -> HistoryProof.Biometric
            AuthMethod.DeviceCredential -> HistoryProof.ScreenLock
            AuthMethod.None -> HistoryProof.None
        },
        reason = outcome.denyReason,
        decidedAtMillis = decidedAtMs,
    )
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

    private suspend fun read(before: List<HistoryRow>) {
        shown.value = when (val page = log.page(before.lastOrNull()?.id, PAGE)) {
            is Outcome.Failure -> HistoryState.Failed

            is Outcome.Success -> {
                val rows = page.value.map(::rowOf)
                HistoryState.Loaded(before + rows, hasMore = rows.size == PAGE)
            }
        }
    }

    private companion object {
        const val PAGE = 50
    }
}
