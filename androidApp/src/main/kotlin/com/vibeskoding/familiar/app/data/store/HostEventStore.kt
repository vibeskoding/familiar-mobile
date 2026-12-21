package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/** One event read from a computer's spool: metadata only, never the tool input (SR-44). */
internal data class HostEvent(val eventId: String, val sessionId: String, val kind: String, val eventAtMs: Long)

/** The event ledger of a computer: which events were seen, and where to resume reading the spool. */
internal class HostEventStore(private val database: FamiliarDatabase) {
    private val queries = database.hostStreamQueries

    /**
     * Records a batch read from the spool and moves the resume offset past it, in one transaction: a crash can neither
     * lose events behind an advanced offset nor re-read them as new. Returns how many events were new (a duplicate id
     * is ignored, so the caller notifies once per id). O(n) index probes for n events.
     */
    fun accept(computerId: Long, events: List<HostEvent>, newOffset: Long, receivedAtMs: Long): Int =
        database.transactionWithResult {
            val rowsWritten = events.map { event ->
                queries.recordEvent(
                    computerId = computerId,
                    eventId = event.eventId,
                    sessionId = event.sessionId,
                    kind = event.kind,
                    eventAtMs = event.eventAtMs,
                    receivedAtMs = receivedAtMs,
                ).value
            }
            queries.upsertEventOffset(computerId, newOffset, receivedAtMs)
            rowsWritten.count { it == 1L }
        }

    /** The byte offset to resume the event tail from; 0 when nothing was read yet. */
    fun offset(computerId: Long): Long = queries.eventOffset(computerId).executeAsOneOrNull() ?: 0L

    /** Forgets events received before [cutoffMs]; returns how many were removed. */
    fun pruneBefore(cutoffMs: Long): Long = queries.deleteEventsReceivedBefore(cutoffMs).value
}
