package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import com.vibeskoding.familiar.app.feature.records.ApprovalDecision
import com.vibeskoding.familiar.app.feature.records.ApprovalEntry
import com.vibeskoding.familiar.app.feature.records.ApprovalOutcome
import com.vibeskoding.familiar.app.feature.records.AuthMethod
import com.vibeskoding.familiar.app.feature.records.CachedSession
import com.vibeskoding.familiar.app.feature.records.NotificationKind
import com.vibeskoding.familiar.core.session.SessionState
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The closed sets are types in Kotlin and `CHECK` lists in SQL; both sides must name the same values. */
class StoreEnumsTest {
    private val store = TestStore.inMemory()
    private val database = store.database
    private val computerId = Fixtures.computer(database)

    @AfterTest
    fun close() = store.close()

    @Test
    fun everySessionStateIsStoredAndReadBack() {
        val sessions = SessionCacheStore(database)
        val rows = SessionState.entries.mapIndexed { i, state -> CachedSession("s$i", "t", state, "/f", i.toLong()) }
        sessions.replace(computerId, rows, cachedAtMs = 1)
        val stored = sessions.page(computerId, null, limit = 100).map { it.state }
        assertEquals(SessionState.entries.toSet(), stored.toSet())
        assertEquals(8, SessionState.entries.size)
    }

    @Test
    fun everyDecisionAndAuthMethodIsStoredAndReadBack() {
        val log = ApprovalLogStore(database)
        var n = 0
        ApprovalDecision.entries.forEach { decision ->
            AuthMethod.entries.forEach { auth ->
                val reason = if (decision == ApprovalDecision.Denied) "no" else null
                log.record(
                    ApprovalEntry(
                        computerId,
                        "s",
                        "Bash",
                        Fixtures.digest(),
                        ApprovalOutcome(decision, reason, auth),
                        n++.toLong(),
                    ),
                )
            }
        }
        val stored = log.page(null, limit = 100).map { it.decision to it.auth_method }
        assertEquals(
            ApprovalDecision.entries.flatMap { d -> AuthMethod.entries.map { d to it } }.toSet(),
            stored.toSet(),
        )
    }

    @Test
    fun everyNotificationKindIsStoredAndTheLastOneReadBack() {
        NotificationKind.entries.forEachIndexed { i, kind ->
            database.notificationQueries.insertNotification(computerId, "s", kind, i.toLong())
        }
        val last = database.notificationQueries.lastNotificationForSession(computerId, "s").executeAsOne()
        assertEquals(NotificationKind.entries.last(), last.kind)
        assertEquals(
            NotificationKind.entries.size.toLong(),
            TestStore.scalar(store.driver, "SELECT count(*) FROM notification_log"),
        )
        assertEquals(4, NotificationKind.entries.size)
    }

    @Test
    fun everyStateOfSharedCoreRoundTripsThroughTheColumnAdapterAndTheCheckList() {
        val adapter = CodedAdapter(SessionState.entries) { it.key }
        SessionState.entries.forEach { state ->
            assertEquals(state, adapter.decode(adapter.encode(state)), state.name)
            // The CHECK list of session_cache.state accepts the key as it is, so the two lists cannot drift apart.
            TestStore.execute(
                store.driver,
                "INSERT INTO session_cache VALUES ($computerId, 'raw-${state.key}', 't', '${state.key}', 'f', 0, 0)",
            )
        }
        assertEquals(
            SessionState.entries.size.toLong(),
            TestStore.scalar(store.driver, "SELECT count(*) FROM session_cache"),
        )
    }

    @Test
    fun codesAreUniqueAndNeverEmpty() {
        val sets: List<List<String>> = listOf(
            SessionState.entries.map { it.key },
            ApprovalDecision.entries.map { it.code },
            AuthMethod.entries.map { it.code },
            NotificationKind.entries.map { it.code },
        )
        sets.forEach { codes ->
            assertEquals(codes.size, codes.toSet().size)
            assertEquals(emptyList(), codes.filter { it.isBlank() })
        }
    }

    @Test
    fun aCodeThatNoEntryHasFailsLoudly() {
        val adapter = CodedAdapter(SessionState.entries) { it.key }
        assertEquals(SessionState.Done, adapter.decode("done"))
        assertEquals("rewound", adapter.encode(SessionState.Rewound))
        assertFailsWith<IllegalStateException> { adapter.decode("Done") }
        assertFailsWith<IllegalStateException> { adapter.decode("") }
        assertFailsWith<IllegalStateException> { adapter.decode("blocked") }
    }
}
