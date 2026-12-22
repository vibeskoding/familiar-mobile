package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.Approval_log
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import java.text.BreakIterator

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
     * Appends [entry] and, in the same transaction, drops the entries beyond the newest [maxEntries] (Proposal P-06:
     * entry 10,001 drops the oldest). The first entry outside the cap is found by rank, so gaps left in the ids by
     * a removed computer cannot make the log hold fewer than the cap. O(cap) in the worst case: one walk over the
     * index entries to skip.
     */
    fun record(entry: ApprovalEntry, maxEntries: Long = MAX_ENTRIES) {
        database.transaction {
            queries.insertApproval(
                computerId = entry.computerId,
                sessionId = entry.sessionId,
                tool = entry.tool,
                inputHash = entry.inputHash,
                decision = entry.outcome.decision,
                denyReason = entry.outcome.denyReason?.let(::truncateDenyReason),
                authMethod = entry.outcome.authMethod,
                decidedAtMs = entry.decidedAtMs,
            )
            val newestOutsideCap = queries.approvalIdAtRank(Long.MAX_VALUE, maxEntries).executeAsOneOrNull()
            if (newestOutsideCap != null) {
                queries.deleteApprovalsUpTo(newestOutsideCap)
            }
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

        /** Most characters (code points, as SQLite `length` counts them) of a stored deny reason, ellipsis included. */
        const val DENY_REASON_MAX_CHARS: Int = 1_024

        /** Closes a truncated deny reason. */
        const val ELLIPSIS: String = "\u2026"
    }
}

/**
 * The history copy of a deny reason (owner rule 2026-12-22, audit L-13: no artificial limits). The full reason goes to
 * the CLI; only the stored copy is cut. A reason of at most [ApprovalLogStore.DENY_REASON_MAX_CHARS] characters is
 * returned unchanged. A longer one is cut on a grapheme boundary, never inside a surrogate pair or a combining
 * sequence, and closed with an ellipsis, so the result never exceeds the cap (the schema CHECK stays as a safeguard).
 * An empty reason is returned as is and still fails the CHECK, as before. O(n) time and space in the reason length.
 */
internal fun truncateDenyReason(reason: String): String {
    val cap = ApprovalLogStore.DENY_REASON_MAX_CHARS
    if (reason.codePointCount(0, reason.length) <= cap) return reason
    val ellipsis = ApprovalLogStore.ELLIPSIS
    val limit = reason.offsetByCodePoints(0, cap - ellipsis.codePointCount(0, ellipsis.length))
    val boundaries = BreakIterator.getCharacterInstance().apply { setText(reason) }
    val cut = if (boundaries.isBoundary(limit)) limit else boundaries.preceding(limit)
    return reason.substring(0, cut) + ellipsis
}
