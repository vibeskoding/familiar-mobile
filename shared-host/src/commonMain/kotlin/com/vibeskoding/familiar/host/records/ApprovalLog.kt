package com.vibeskoding.familiar.host.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow

/** What the owner decided and how they proved it; [denyReason] is the owner's own text and only for a denial. */
public data class ApprovalOutcome(
    public val decision: ApprovalDecision,
    public val denyReason: String?,
    public val authMethod: AuthMethod,
)

/**
 * One decision of the owner. [inputHash] is the SHA-256 of the tool input; the input text itself is never stored. A
 * plain class, not a data class, because it holds a byte array that data-class equality would compare by identity.
 */
public class ApprovalEntry(
    public val computerId: Long,
    public val sessionId: String,
    public val tool: String,
    public val inputHash: ByteArray,
    public val outcome: ApprovalOutcome,
    public val decidedAtMs: Long,
)

/** An entry as it is stored; [id] is the cursor for the page that follows it. */
public class LoggedApproval(public val id: Long, public val entry: ApprovalEntry)

/** The approval history on this phone (US-040); the oldest entries beyond 10,000 are dropped (Proposal P-06). */
public interface ApprovalLog {
    /** Emits now and after every change of the history, so an open list reads its pages again. */
    public fun changes(): Flow<Unit>

    public suspend fun record(entry: ApprovalEntry): Outcome<Unit, RepositoryError>

    /** At most [limit] entries, newest first, older than the entry [beforeId]; the first page when it is null. */
    public suspend fun page(beforeId: Long?, limit: Int): Outcome<List<LoggedApproval>, RepositoryError>

    /** "Delete history" (US-040.2). */
    public suspend fun clear(): Outcome<Unit, RepositoryError>
}
