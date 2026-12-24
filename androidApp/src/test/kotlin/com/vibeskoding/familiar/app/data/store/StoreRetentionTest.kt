package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import com.vibeskoding.familiar.app.feature.records.HostEvent
import com.vibeskoding.familiar.app.feature.records.NotificationKind
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Provisional retention (30 days, dec-0003): rows exactly at the window stay, older ones go in bounded batches. */
class StoreRetentionTest {
    private val store = TestStore.inMemory()
    private val database = store.database
    private val computerId = Fixtures.computer(database)
    private val retention = StoreRetention(database)
    private val now = 10_000_000_000_000L
    private val cutoff = now - StoreRetention.WINDOW.inWholeMilliseconds

    @AfterTest
    fun close() = store.close()

    private fun event(id: String, receivedAtMs: Long) = HostEventStore(database).accept(
        computerId,
        listOf(HostEvent(id, "s", "approval", 1)),
        newOffset = 1,
        receivedAtMs = receivedAtMs,
    )

    private fun notify(postedAtMs: Long) = database.notificationQueries.insertNotification(
        computerId,
        "s",
        NotificationKind.Failed,
        postedAtMs,
    )

    private fun count(table: String) = TestStore.scalar(store.driver, "SELECT count(*) FROM $table")

    @Test
    fun theWindowIsThirtyDays() {
        assertEquals(30L * 24 * 60 * 60 * 1000, StoreRetention.WINDOW.inWholeMilliseconds)
    }

    @Test
    fun aRowExactlyAtTheCutoffStaysAndOneMillisecondOlderGoes() {
        event("old", cutoff - 1)
        event("edge", cutoff)
        event("new", cutoff + 1)
        notify(cutoff - 1)
        notify(cutoff)
        assertEquals(2L, retention.purgeExpiredBatch(now))
        assertEquals(2L, count("host_event"))
        assertEquals(1L, count("notification_log"))
        assertEquals(0L, retention.purgeExpiredBatch(now))
    }

    @Test
    fun aBatchRemovesNoMoreThanItsSizeFromEachLog() {
        (1..5).forEach { event("e$it", cutoff - it) }
        (1..3).forEach { notify(cutoff - it) }
        val removed = generateSequence { retention.purgeExpiredBatch(now, batchSize = 2).takeIf { it > 0 } }.toList()
        assertEquals(listOf(4L, 3L, 1L), removed)
        assertEquals(0L, count("host_event") + count("notification_log"))
    }

    @Test
    fun eventsWithTheSameTimestampStillMakeProgressOneBatchAtATime() {
        val other = Fixtures.computer(database, "second")
        (1..3).forEach { event("a$it", cutoff - 1) }
        (1..2).forEach {
            val b = HostEvent("b$it", "s", "approval", 1)
            HostEventStore(database).accept(other, listOf(b), newOffset = 1, receivedAtMs = cutoff - 1)
        }
        val removed = generateSequence { retention.purgeExpiredBatch(now, batchSize = 2).takeIf { it > 0 } }.toList()
        assertEquals(listOf(2L, 2L, 1L), removed)
        assertEquals(0L, count("host_event"))
    }

    @Test
    fun exactlyOneBatchOfExpiredEventsIsRemovedInOneCall() {
        (1..2).forEach { event("e$it", cutoff - it) }
        assertEquals(2L, retention.purgeExpiredBatch(now, batchSize = 2))
        assertEquals(0L, count("host_event"))
    }

    @Test
    fun anEmptyStoreHasNothingToPurge() {
        assertEquals(0L, retention.purgeExpiredBatch(now))
    }

    @Test
    fun anotherComputersRowsAreAlsoPurged() {
        val other = Fixtures.computer(database, "second")
        HostEventStore(database).accept(
            other,
            listOf(HostEvent("x", "s", "approval", 1)),
            newOffset = 1,
            receivedAtMs = cutoff - 5,
        )
        assertEquals(1L, retention.purgeExpiredBatch(now))
    }
}
