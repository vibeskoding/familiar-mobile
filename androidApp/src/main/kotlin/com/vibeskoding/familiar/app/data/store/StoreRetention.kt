package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * Retention of the two logs that only exist to dedupe and coalesce: the host event ledger and the notification log.
 * The window matches the host spool (30 days, `02-architecture.md` section 4). **Provisional**: the plan sets no
 * period, so this waits for the product owner (dec-0003).
 */
internal class StoreRetention(private val database: FamiliarDatabase) {
    /**
     * Removes up to [batchSize] expired rows from each log in one transaction and returns how many went. A caller (a
     * periodic job) repeats until it returns 0, so no purge holds the write lock for long. A row exactly [WINDOW] old
     * is kept. Each statement walks an index range: O(batch log n).
     */
    fun purgeExpiredBatch(nowMs: Long, batchSize: Long = BATCH_SIZE): Long {
        val cutoffMs = nowMs - WINDOW.inWholeMilliseconds
        return database.transactionWithResult {
            purgeEvents(cutoffMs, batchSize) + database.notificationQueries.deleteExpiredNotifications(
                cutoffMs,
                batchSize,
            ).value
        }
    }

    /** Walks the index from its oldest entry to the first key outside the batch, then deletes the range before it. */
    private fun purgeEvents(cutoffMs: Long, batchSize: Long): Long {
        val queries = database.hostStreamQueries
        val boundary = queries.expiredEventBoundary(cutoffMs, batchSize).executeAsOneOrNull()
            ?: return queries.deleteExpiredEvents(cutoffMs).value
        return queries.deleteEventsBeforeKey(boundary.received_at_ms, boundary.computer_id, boundary.event_id).value
    }

    companion object {
        /** How long a ledger or log row is kept (provisional). */
        val WINDOW: Duration = 30.days

        /** Rows removed per statement. */
        const val BATCH_SIZE: Long = 500L
    }
}
