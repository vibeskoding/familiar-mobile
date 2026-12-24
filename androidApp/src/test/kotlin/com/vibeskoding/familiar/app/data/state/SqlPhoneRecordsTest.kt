package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionState
import com.vibeskoding.familiar.host.records.ApprovalDecision
import com.vibeskoding.familiar.host.records.ApprovalEntry
import com.vibeskoding.familiar.host.records.ApprovalOutcome
import com.vibeskoding.familiar.host.records.AuthMethod
import com.vibeskoding.familiar.host.records.CachedSession
import com.vibeskoding.familiar.host.records.HostEvent
import com.vibeskoding.familiar.host.records.NotificationKind
import com.vibeskoding.familiar.host.records.PostedNotification
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalCoroutinesApi::class)
class SqlPhoneRecordsTest {
    private val opened = TestStore.inMemory()
    private val dispatcher = UnconfinedTestDispatcher()
    private val records = SqlPhoneRecords(LocalStore(dispatcher) { Outcome.Success(opened.database) }) { NOW }
    private val session = SessionRef(Fixtures.computer(opened.database), sessionId("s-1"))
    private val otherSession = session.copy(sessionId = sessionId("s-2"))

    @AfterTest
    fun close() = opened.close()

    @Test
    fun theApprovalHistoryPagesNewestFirstAndTellsItsReaders() = runTest(dispatcher) {
        val changes = mutableListOf<Unit>()
        backgroundScope.launch(dispatcher) { records.approvals.changes().toList(changes) }
        repeat(3) { records.approvals.record(approval(tool = "T$it")) }
        val first = assertNotNull(records.approvals.page(beforeId = null, limit = 2).getOrNull())
        val second = assertNotNull(records.approvals.page(first.last().id, limit = 2).getOrNull())
        assertEquals(listOf("T2", "T1", "T0"), (first + second).map { it.entry.tool })
        assertEquals("no 🚀", first.first().entry.outcome.denyReason)
        records.approvals.clear()
        assertEquals(emptyList(), records.approvals.page(null, 2).getOrNull())
        assertEquals(5, changes.size)
    }

    @Test
    fun theSessionCacheGivesBackWhatWasStored() = runTest(dispatcher) {
        val cached = CachedSession("s-1", "عمل", SessionState.Working, "/p", 5)
        records.sessions.replace(session.computerId, listOf(cached))
        assertEquals(listOf(cached), records.sessions.page(session.computerId, null, 10).getOrNull())
    }

    @Test
    fun onlyAnEventSeenForTheFirstTimeMayNotify() = runTest(dispatcher) {
        val (a, b) = listOf("a", "b").map { HostEvent(it, "s-1", "approval", 1) }
        assertEquals(listOf(a), records.events.accept(session.computerId, listOf(a, a), 10).getOrNull())
        assertEquals(listOf(b), records.events.accept(session.computerId, listOf(a, b), 20).getOrNull())
        assertEquals(20L, records.events.offset(session.computerId).getOrNull())
    }

    @Test
    fun theLastNotificationBelongsToItsSession() = runTest(dispatcher) {
        records.events.notified(session, NotificationKind.Completed)
        val posted = PostedNotification(NotificationKind.Completed, NOW)
        assertEquals(posted, records.events.lastNotification(session).getOrNull())
        assertEquals(Outcome.Success(null), records.events.lastNotification(otherSession))
    }

    @Test
    fun bookmarksFollowEveryChangeAndClearCacheRemovesThem() = runTest(dispatcher) {
        val seen = mutableListOf<Set<String>?>()
        backgroundScope.launch(dispatcher) { records.bookmarks.keysOf(session).collect { seen += it.getOrNull() } }
        records.bookmarks.add(session, "m-1")
        records.bookmarks.add(session, "m-2")
        records.bookmarks.remove(session, "m-1")
        assertEquals(listOf("m-2"), records.bookmarks.page(null, 10).getOrNull()?.map { it.messageKey })
        assertEquals(Outcome.Success(emptySet()), records.bookmarks.keysOf(otherSession).first())
        records.approvals.record(approval("Bash"))
        records.clearCache(session.computerId)
        assertEquals(listOf(emptySet(), setOf("m-1"), setOf("m-1", "m-2"), setOf("m-2"), emptySet()), seen.toList())
        assertEquals(1, records.approvals.page(null, 10).getOrNull()?.size)
    }

    @Test
    fun theCacheSizeCountsBytesPerComputerAndIsZeroOnceCleared() = runTest(dispatcher) {
        val second = Fixtures.computer(opened.database, "second")
        assertEquals(0L, records.cacheSizeBytes(null).getOrNull())
        records.sessions.replace(session.computerId, listOf(CachedSession("s-1", "é", SessionState.Done, "/p", 5)))
        records.sessions.replace(second, listOf(CachedSession("s", "", SessionState.Done, "", 5)))
        records.bookmarks.add(session, "m-1")
        assertEquals(13L, records.cacheSizeBytes(session.computerId).getOrNull())
        assertEquals(14L, records.cacheSizeBytes(null).getOrNull())
        records.clearCache(session.computerId)
        assertEquals(1L, records.cacheSizeBytes(null).getOrNull())
    }

    @Test
    fun expiredEventsGoInAsManyBatchesAsTheyNeedAndNewOnesStay() = runTest(dispatcher) {
        val old = (1..1_001).map { HostEvent("old-$it", "s-1", "approval", 1) }
        SqlPhoneRecords(LocalStore(dispatcher) { Outcome.Success(opened.database) }) { 1L }
            .events.accept(session.computerId, old, 1)
        records.events.accept(session.computerId, listOf(HostEvent("new", "s-1", "approval", 1)), 2)
        records.purgeExpired()
        assertEquals(1L, TestStore.scalar(opened.driver, "SELECT count(*) FROM host_event"))
    }

    private fun approval(tool: String) = ApprovalEntry(
        computerId = session.computerId,
        sessionId = "s-1",
        tool = tool,
        inputHash = Fixtures.digest(),
        outcome = ApprovalOutcome(ApprovalDecision.Denied, "no 🚀", AuthMethod.None),
        decidedAtMs = NOW,
    )

    private fun sessionId(text: String) = assertNotNull(SessionId.parse(text).getOrNull())

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
