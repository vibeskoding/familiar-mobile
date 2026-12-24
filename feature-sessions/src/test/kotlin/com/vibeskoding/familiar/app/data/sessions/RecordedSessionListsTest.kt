package com.vibeskoding.familiar.app.data.sessions

import com.vibeskoding.familiar.app.feature.records.CachedSession
import com.vibeskoding.familiar.app.feature.records.SessionCache
import com.vibeskoding.familiar.app.feature.records.SessionCursor
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionState
import com.vibeskoding.familiar.core.session.stateOf
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.session.ComputerSessions
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecordedSessionListsTest {
    private class Table : SessionCache {
        val rows = mutableMapOf<Long, List<CachedSession>>()
        var isBroken = false

        override suspend fun replace(computerId: Long, sessions: List<CachedSession>): Outcome<Unit, RepositoryError> {
            rows[computerId] = sessions.sortedWith(compareBy({ -it.lastActivityAtMs }, { it.sessionId }))
            return Outcome.Success(Unit)
        }

        override suspend fun page(
            computerId: Long,
            after: SessionCursor?,
            limit: Int,
        ): Outcome<List<CachedSession>, RepositoryError> {
            if (isBroken) return Outcome.Failure(RepositoryError.Unavailable("broken"))
            val all = rows[computerId].orEmpty()
            val from = after?.let { cursor -> all.indexOfFirst { it.sessionId == cursor.sessionId } + 1 } ?: 0
            return Outcome.Success(all.drop(from).take(limit))
        }
    }

    private val table = Table()
    private val lists = RecordedSessionLists({ table }, InMemoryPhoneState())

    private fun list(rows: List<SessionRow>) = ComputerSessions(1, rows, readAtMillis = 9, isComplete = true)

    @Test
    fun everyStateComesBackAsItWas() = runTest {
        val job = SessionRow(kind = SessionRow.KIND_BACKGROUND)
        val rows = listOf(
            job.copy(state = "working"),
            job.copy(state = "blocked"),
            job.copy(state = "done"),
            job.copy(state = "failed"),
            SessionRow(),
            SessionRow(endState = "interrupted"),
            SessionRow(rewoundTo = "x"),
            SessionRow(inPanel = true),
        ).mapIndexed { index, row -> row.copy(sessionId = "s$index", title = "T$index", lastActivity = 100L - index) }
        lists.save(list(rows))
        val kept = lists.load(1)?.rows.orEmpty()
        assertEquals(rows.map { stateOf(it) }, kept.map { stateOf(it) })
        assertEquals(SessionState.entries.toSet(), kept.map { stateOf(it) }.toSet())
        assertEquals(rows.map { it.title }, kept.map { it.title })
    }

    @Test
    fun aKeptListSaysWhenItWasReadAndThatNothingMayBuildOnIt() = runTest {
        lists.save(list(listOf(SessionRow(sessionId = "a", waitingFor = "secret question"))))
        val kept = lists.load(1)
        assertEquals(9L to false, kept?.readAtMillis to kept?.isComplete)
        assertNull(kept?.rows?.single()?.waitingFor)
        assertNull(lists.load(2))
    }

    @Test
    fun moreThanOnePageIsReadWhole() = runTest {
        listOf(499, 500, 501, 1_000).forEach { count ->
            lists.save(list(List(count) { SessionRow(sessionId = "s$it", lastActivity = it.toLong()) }))
            assertEquals(count, lists.load(1)?.rows?.size)
        }
    }

    @Test
    fun rowsTheTableCannotHoldAreCutOrLeftOut() = runTest {
        val long = SessionRow(sessionId = "a", title = "é".repeat(2_000), cwd = "/" + "x".repeat(5_000), startedAt = -5)
        lists.save(list(listOf(long, long, SessionRow(name = "no id"), SessionRow(sessionId = "../x"))))
        val row = lists.load(1)?.rows.orEmpty().single()
        assertEquals(listOf(1_024, 4_096), listOf(row.title?.length, row.cwd?.length))
        assertEquals(0L, row.lastActivity)
    }

    @Test
    fun aBrokenTableIsNoKeptList() = runTest {
        lists.save(list(listOf(SessionRow(sessionId = "a"))))
        table.isBroken = true
        assertNull(lists.load(1))
    }
}
