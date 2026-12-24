package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.records.ApprovalEntry
import com.vibeskoding.familiar.host.records.ApprovalLog
import com.vibeskoding.familiar.host.records.LoggedApproval
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The history without a database, newest first like the real one. */
internal class InMemoryApprovalLog : ApprovalLog {
    private val stored = MutableStateFlow<List<LoggedApproval>>(emptyList())

    override fun changes(): Flow<Unit> = stored.map { }

    override suspend fun record(entry: ApprovalEntry): Outcome<Unit, RepositoryError> {
        stored.update { listOf(LoggedApproval(it.size + 1L, entry)) + it }
        return Outcome.Success(Unit)
    }

    override suspend fun page(beforeId: Long?, limit: Int): Outcome<List<LoggedApproval>, RepositoryError> =
        Outcome.Success(stored.value.filter { it.id < (beforeId ?: Long.MAX_VALUE) }.take(limit))

    override suspend fun clear(): Outcome<Unit, RepositoryError> {
        stored.value = emptyList()
        return Outcome.Success(Unit)
    }
}
