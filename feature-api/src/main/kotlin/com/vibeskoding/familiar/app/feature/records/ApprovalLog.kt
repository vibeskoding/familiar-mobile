package com.vibeskoding.familiar.app.feature.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow

/** What the owner decided and how they proved it; [denyReason] is the owner's own text and only for a denial. */
data class ApprovalOutcome(val decision: ApprovalDecision, val denyReason: String?, val authMethod: AuthMethod)

/**
 * One decision of the owner. [inputHash] is the SHA-256 of the tool input; the input text itself is never stored. A
 * plain class, not a data class, because it holds a byte array that data-class equality would compare by identity.
 */
class ApprovalEntry(
    val computerId: Long,
    val sessionId: String,
    val tool: String,
    val inputHash: ByteArray,
    val outcome: ApprovalOutcome,
    val decidedAtMs: Long,
)

/** An entry as it is stored; [id] is the cursor for the page that follows it. */
class LoggedApproval(val id: Long, val entry: ApprovalEntry)

/** The approval history on this phone (US-040); the oldest entries beyond 10,000 are dropped (Proposal P-06). */
interface ApprovalLog {
    /** Emits now and after every change of the history, so an open list reads its pages again. */
    fun changes(): Flow<Unit>

    suspend fun record(entry: ApprovalEntry): Outcome<Unit, RepositoryError>

    /** At most [limit] entries, newest first, older than the entry [beforeId]; the first page when it is null. */
    suspend fun page(beforeId: Long?, limit: Int): Outcome<List<LoggedApproval>, RepositoryError>

    /** "Delete history" (US-040.2). */
    suspend fun clear(): Outcome<Unit, RepositoryError>
}
