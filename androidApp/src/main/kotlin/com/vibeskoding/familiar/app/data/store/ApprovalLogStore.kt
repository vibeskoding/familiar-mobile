package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.Approval_log
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/** What the owner decided and how they proved it; [denyReason] is the owner's own text and only for a denial. */
internal data class ApprovalOutcome(val decision: ApprovalDecision, val denyReason: String?, val authMethod: AuthMethod)

/**
 * One decision of the owner. [inputHash] is the SHA-256 of the tool input; the input text itself is never stored. A
 * plain class, not a data class, because it holds a byte array that data-class equality would compare by identity.
 */
internal class ApprovalEntry(
    val computerId: Long,
    val sessionId: String,
    val tool: String,
    val inputHash: ByteArray,
    val outcome: ApprovalOutcome,
    val decidedAtMs: Long,
)

/** The local approval history (US-040), capped at [MAX_ENTRIES]. */
internal class ApprovalLogStore(private val database: FamiliarDatabase) {
    private val queries = database.approvalQueries

    /**
     * Appends [entry] and, in the same transaction, drops the entries older than the newest [maxEntries] (Proposal
     * P-06: entry 10,001 drops the oldest). Ids only grow and Delete history empties the table, so "older than the
     * cap" is "id <= newest id - cap": O(log n) plus the rows removed, with no walk over the cap's worth of rows.
     */
    fun record(entry: ApprovalEntry, maxEntries: Long = MAX_ENTRIES) {
        database.transaction {
            queries.insertApproval(
                computerId = entry.computerId,
                sessionId = entry.sessionId,
                tool = entry.tool,
                inputHash = entry.inputHash,
                decision = entry.outcome.decision,
                denyReason = entry.outcome.denyReason,
                authMethod = entry.outcome.authMethod,
                decidedAtMs = entry.decidedAtMs,
            )
            queries.deleteApprovalsUpTo(queries.lastApprovalId().executeAsOne() - maxEntries)
        }
    }

    /** At most [limit] entries, newest first, older than the entry [beforeId] (the first page when null). */
    fun page(beforeId: Long?, limit: Long): List<Approval_log> =
        queries.approvalsBefore(beforeId ?: Long.MAX_VALUE, limit).executeAsList()

    /** "Delete history" (US-040.2). */
    fun clear() {
        queries.deleteAllApprovals()
    }

    companion object {
        /** Most entries kept (Proposal P-06). */
        const val MAX_ENTRIES: Long = 10_000L
    }
}
