package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.harness.AuditingSqlDriver
import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import com.vibeskoding.familiar.app.feature.records.ApprovalDecision
import com.vibeskoding.familiar.app.feature.records.ApprovalEntry
import com.vibeskoding.familiar.app.feature.records.ApprovalOutcome
import com.vibeskoding.familiar.app.feature.records.AuthMethod
import com.vibeskoding.familiar.app.feature.records.CachedSession
import com.vibeskoding.familiar.app.feature.records.HostEvent
import com.vibeskoding.familiar.app.feature.records.SessionCursor
import com.vibeskoding.familiar.core.session.SessionState
import java.sql.SQLException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * The operations of the store that write more than one statement. Each runs through an auditing driver, so a write that
 * escapes its transaction fails here (gate TE-124), and each is shown to roll back as a whole when one statement fails.
 */
class StoreOperationsTest {
    private val store = TestStore.inMemory()
    private val audit = AuditingSqlDriver(store.driver)
    private val database = StoreDatabase.create(audit)
    private val computerId = Fixtures.computer(store.database)
    private val otherComputerId = Fixtures.computer(store.database, "second")

    @AfterTest
    fun close() = store.close()

    private fun count(table: String) = TestStore.scalar(store.driver, "SELECT count(*) FROM $table")

    private fun session(id: String, at: Long, state: SessionState = SessionState.Done, title: String = "title $id") =
        CachedSession(sessionId = id, title = title, state = state, folder = "/work", lastActivityAtMs = at)

    private fun allowed() = ApprovalOutcome(
        ApprovalDecision.Allowed,
        denyReason = null,
        authMethod = AuthMethod.Biometric,
    )

    private fun denied(reason: String?) = ApprovalOutcome(ApprovalDecision.Denied, reason, AuthMethod.None)

    private fun entry(n: Int, outcome: ApprovalOutcome = allowed(), computer: Long = computerId) = ApprovalEntry(
        computerId = computer,
        sessionId = "s",
        tool = "Bash",
        inputHash = Fixtures.digest(n.toByte()),
        outcome = outcome,
        decidedAtMs = n.toLong(),
    )

    private fun assertAtomic() = assertEquals(emptyList(), audit.atomicityViolations())

    // SessionCacheStore

    @Test
    fun replacingTheListKeepsTheFreshRowsAndDropsTheGoneOnes() {
        val sessions = SessionCacheStore(database)
        sessions.replace(computerId, listOf(session("a", 1), session("b", 2), session("c", 3)), cachedAtMs = 10)
        audit.reset()
        val refreshed = listOf(session("b", 5, SessionState.Working, "日本語 🚀"), session("d", 4))
        sessions.replace(computerId, refreshed, cachedAtMs = 20)
        assertAtomic()
        assertEquals(listOf("b", "d"), sessions.page(computerId, null, 10).map { it.session_id })
        assertEquals("日本語 🚀", sessions.page(computerId, null, 1).single().title)
    }

    @Test
    fun replacingWithAnEmptyListClearsOnlyThatComputer() {
        val sessions = SessionCacheStore(database)
        sessions.replace(computerId, listOf(session("a", 1)), cachedAtMs = 10)
        sessions.replace(otherComputerId, listOf(session("a", 1)), cachedAtMs = 10)
        sessions.replace(computerId, emptyList(), cachedAtMs = 20)
        assertEquals(emptyList(), sessions.page(computerId, null, 10))
        assertEquals(1, sessions.page(otherComputerId, null, 10).size)
    }

    @Test
    fun pagesRunNewestFirstWithoutGapsOrRepeatsAtEveryLimit() {
        val sessions = SessionCacheStore(database)
        val all = listOf(session("a", 5), session("b", 5), session("c", 9), session("d", 1), session("e", 5))
        sessions.replace(computerId, all, cachedAtMs = 10)
        val expected = listOf("c", "e", "b", "a", "d")
        listOf(1L, 2L, 4L, 5L, 6L).forEach { limit ->
            val seen = mutableListOf<String>()
            var cursor: SessionCursor? = null
            do {
                val page = sessions.page(computerId, cursor, limit)
                assertEquals(true, page.size <= limit)
                seen += page.map { it.session_id }
                cursor = page.lastOrNull()?.let { SessionCursor(it.last_activity_at_ms, it.session_id) }
            } while (page.size.toLong() == limit)
            assertEquals(expected, seen, "limit $limit")
        }
        assertEquals(emptyList(), sessions.page(computerId, null, 0))
    }

    @Test
    fun aFailedRefreshChangesNothing() {
        val sessions = SessionCacheStore(database)
        sessions.replace(computerId, listOf(session("a", 1), session("b", 2)), cachedAtMs = 10)
        assertFailsWith<SQLException> {
            sessions.replace(
                computerId,
                listOf(session("c", 3), session("d", 4, title = "t".repeat(TITLE_TOO_LONG))),
                cachedAtMs = 20,
            )
        }
        assertEquals(listOf("b", "a"), sessions.page(computerId, null, 10).map { it.session_id })
    }

    // ApprovalLogStore

    @Test
    fun theLogKeepsTheNewestEntriesUpToTheCap() {
        val log = ApprovalLogStore(database)
        (1..3).forEach { log.record(entry(it), maxEntries = 3) }
        assertEquals(3L, count("approval_log"))
        audit.reset()
        log.record(entry(4), maxEntries = 3)
        assertAtomic()
        assertEquals(listOf(4L, 3L, 2L), log.page(null, 10).map { it.decided_at_ms })
        log.record(entry(5), maxEntries = 3)
        assertEquals(listOf(5L, 4L, 3L), log.page(null, 10).map { it.decided_at_ms })
    }

    @Test
    fun theCapHoldsAfterDeleteHistoryLeavesAGapInTheIds() {
        val log = ApprovalLogStore(database)
        (1..4).forEach { log.record(entry(it), maxEntries = 3) }
        log.clear()
        (5..9).forEach { log.record(entry(it), maxEntries = 3) }
        assertEquals(listOf(9L, 8L, 7L), log.page(null, 10).map { it.decided_at_ms })
    }

    @Test
    fun theCapHoldsAfterRemovingAComputerLeavesAGapInTheIds() {
        // Review D-1: 10 entries over 2 computers, remove one (its 5 entries cascade away), then 5 more inserts: the
        // log must hold the cap (10) again, which "id <= newest id - cap" does not (it keeps 8).
        val log = ApprovalLogStore(database)
        (1..10).forEach { n ->
            log.record(entry(n, computer = if (n % 2 == 0) computerId else otherComputerId), maxEntries = 10)
        }
        database.computerQueries.deleteComputer(otherComputerId)
        assertEquals(5L, count("approval_log"))
        (11..15).forEach { log.record(entry(it), maxEntries = 10) }
        assertEquals(10L, count("approval_log"))
        assertEquals(listOf(15L, 14L, 13L, 12L, 11L, 10L, 8L, 6L, 4L, 2L), log.page(null, 20).map { it.decided_at_ms })
    }

    @Test
    fun aCapLargerThanTheLogRemovesNothing() {
        val log = ApprovalLogStore(database)
        (1..3).forEach { log.record(entry(it), maxEntries = 100) }
        assertEquals(3L, count("approval_log"))
    }

    @Test
    fun theCapIsTenThousandEntries() {
        assertEquals(10_000L, ApprovalLogStore.MAX_ENTRIES)
    }

    @Test
    fun pagesOfTheLogHaveNoGapsAndAnEmptyLogHasNoPage() {
        val log = ApprovalLogStore(database)
        assertEquals(emptyList(), log.page(null, 5))
        (1..5).forEach { log.record(entry(it), maxEntries = 10) }
        val first = log.page(null, 2)
        val second = log.page(first.last().id, 2)
        val third = log.page(second.last().id, 2)
        assertEquals(listOf(5L, 4L, 3L, 2L, 1L), (first + second + third).map { it.decided_at_ms })
        assertEquals(emptyList(), log.page(third.last().id, 2))
    }

    @Test
    fun aDenyReasonSurvivesWithUnicodeAndAnAllowedEntryCannotCarryOne() {
        val log = ApprovalLogStore(database)
        log.record(entry(1, denied("nicht jetzt 🙅")))
        assertEquals("nicht jetzt 🙅", log.page(null, 1).single().deny_reason)
        assertFailsWith<SQLException> {
            log.record(
                entry(2, ApprovalOutcome(ApprovalDecision.Allowed, "why", AuthMethod.Biometric)),
            )
        }
        assertEquals(1L, count("approval_log"))
    }

    @Test
    fun aFailedRecordLeavesTheLogAsItWas() {
        val log = ApprovalLogStore(database)
        (1..3).forEach { log.record(entry(it), maxEntries = 3) }
        assertFailsWith<SQLException> {
            log.record(
                entry(4, ApprovalOutcome(ApprovalDecision.Allowed, "why", AuthMethod.None)),
                maxEntries = 3,
            )
        }
        assertEquals(listOf(3L, 2L, 1L), log.page(null, 10).map { it.decided_at_ms })
    }

    @Test
    fun deletingTheHistoryEmptiesIt() {
        val log = ApprovalLogStore(database)
        (1..3).forEach { log.record(entry(it), maxEntries = 10) }
        log.clear()
        assertEquals(0L, count("approval_log"))
    }

    // HostEventStore

    private fun event(id: String, at: Long = 1) = HostEvent(
        eventId = id,
        sessionId = "s",
        kind = "approval",
        eventAtMs = at,
    )

    @Test
    fun aBatchCountsNewEventsIgnoresDuplicatesAndMovesTheOffset() {
        val events = HostEventStore(database)
        audit.reset()
        val first = listOf(event("a"), event("b"))
        assertEquals(first, events.accept(computerId, first, newOffset = 100, receivedAtMs = 5))
        assertAtomic()
        assertEquals(
            listOf(event("c")),
            events.accept(computerId, listOf(event("b"), event("c"), event("c")), newOffset = 250, receivedAtMs = 6),
        )
        assertEquals(3L, count("host_event"))
        assertEquals(250L, events.offset(computerId))
        assertEquals(0L, events.offset(otherComputerId))
    }

    @Test
    fun anEmptyBatchStillMovesTheOffset() {
        val events = HostEventStore(database)
        assertEquals(emptyList(), events.accept(computerId, emptyList(), newOffset = 7, receivedAtMs = 1))
        assertEquals(7L, events.offset(computerId))
    }

    @Test
    fun theSameEventIdOnTwoComputersIsTwoEvents() {
        val events = HostEventStore(database)
        val same = listOf(event("a"))
        assertEquals(same, events.accept(computerId, same, newOffset = 1, receivedAtMs = 1))
        assertEquals(same, events.accept(otherComputerId, same, newOffset = 1, receivedAtMs = 1))
    }

    @Test
    fun aBrokenEventRollsBackTheWholeBatchAndTheOffset() {
        val events = HostEventStore(database)
        events.accept(computerId, listOf(event("a")), newOffset = 10, receivedAtMs = 1)
        val broken = HostEvent(eventId = "z", sessionId = "s", kind = "k".repeat(33), eventAtMs = 1)
        assertFailsWith<SQLException> {
            events.accept(
                computerId,
                listOf(event("b"), broken),
                newOffset = 99,
                receivedAtMs = 2,
            )
        }
        assertEquals(1L, count("host_event"))
        assertEquals(10L, events.offset(computerId))
    }

    // CacheEraser

    private fun fill(id: Long) {
        SessionCacheStore(database).replace(id, listOf(session("s", 1)), cachedAtMs = 1)
        database.bookmarkQueries.addBookmark(id, "s", "m", 1)
        database.hostStreamQueries.upsertTranscriptOffset(id, "s", 5, Fixtures.digest(), 1)
        ApprovalLogStore(database).record(entry(1, computer = id))
        HostEventStore(database).accept(id, listOf(event("e")), newOffset = 1, receivedAtMs = 1)
        database.computerQueries.pinHostKey(id, Fixtures.ED25519, Fixtures.hostKeyBlob(Fixtures.ED25519), 1)
    }

    private fun rowsOf(id: Long) = listOf(
        "session_cache",
        "bookmark",
        "transcript_offset",
        "approval_log",
        "host_event",
        "event_offset",
        "host_key",
    )
        .associateWith { TestStore.scalar(store.driver, "SELECT count(*) FROM $it WHERE computer_id = $id") }

    @Test
    fun clearingOneComputerRemovesItsCacheAndKeepsWhatCannotBeRebuilt() {
        fill(computerId)
        fill(otherComputerId)
        audit.reset()
        CacheEraser(database).clearComputer(computerId)
        assertAtomic()
        assertEquals(
            mapOf(
                "session_cache" to 0L,
                "bookmark" to 0L,
                "transcript_offset" to 0L,
                "approval_log" to 1L,
                "host_event" to 1L,
                "event_offset" to 1L,
                "host_key" to 1L,
            ),
            rowsOf(computerId),
        )
        assertEquals(1L, rowsOf(otherComputerId).getValue("session_cache"))
        assertEquals(2L, count("computer"))
    }

    @Test
    fun clearingEverythingRemovesTheCacheOfEveryComputer() {
        fill(computerId)
        fill(otherComputerId)
        audit.reset()
        CacheEraser(database).clearAll()
        assertAtomic()
        listOf("session_cache", "bookmark", "transcript_offset").forEach { assertEquals(0L, count(it), it) }
        listOf("approval_log", "host_event", "event_offset", "host_key", "computer").forEach {
            assertEquals(
                true,
                count(it) > 0,
                it,
            )
        }
    }

    @Test
    fun clearingAnEmptyCacheIsHarmless() {
        CacheEraser(database).clearAll()
        CacheEraser(database).clearComputer(computerId)
        assertEquals(2L, count("computer"))
    }

    private companion object {
        const val TITLE_TOO_LONG = 1025
    }
}
