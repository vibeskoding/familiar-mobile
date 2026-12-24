package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.ApprovalLogStore
import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.db.Approval_log
import com.vibeskoding.familiar.app.feature.records.ApprovalEntry
import com.vibeskoding.familiar.app.feature.records.ApprovalLog
import com.vibeskoding.familiar.app.feature.records.ApprovalOutcome
import com.vibeskoding.familiar.app.feature.records.LoggedApproval
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** [ApprovalLog] in the local store. */
internal class SqlApprovalLog(private val store: LocalStore) : ApprovalLog {
    private val writes = MutableStateFlow(0L)

    override fun changes(): Flow<Unit> = writes.map { }

    override suspend fun record(entry: ApprovalEntry): Outcome<Unit, RepositoryError> = change { it.record(entry) }

    override suspend fun page(beforeId: Long?, limit: Int): Outcome<List<LoggedApproval>, RepositoryError> =
        store.use { ApprovalLogStore(it).page(beforeId, limit.toLong()).map(::logged) }

    override suspend fun clear(): Outcome<Unit, RepositoryError> = change { it.clear() }

    private suspend fun change(work: (ApprovalLogStore) -> Unit): Outcome<Unit, RepositoryError> =
        store.use { work(ApprovalLogStore(it)) }.also { writes.update { count -> count + 1 } }

    private fun logged(row: Approval_log) = LoggedApproval(
        id = row.id,
        entry = ApprovalEntry(
            computerId = row.computer_id,
            sessionId = row.session_id,
            tool = row.tool,
            inputHash = row.input_hash,
            outcome = ApprovalOutcome(row.decision, row.deny_reason, row.auth_method),
            decidedAtMs = row.decided_at_ms,
        ),
    )
}
