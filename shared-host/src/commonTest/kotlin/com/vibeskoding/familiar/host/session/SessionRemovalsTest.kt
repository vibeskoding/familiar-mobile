package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SessionRemovalsTest {
    private val asked = mutableListOf<Pair<SessionRef, SessionChange>>()
    private var answer: Outcome<Unit, ChangeError> = Outcome.Success(Unit)
    private val ended = mutableListOf<Outcome<Unit, ChangeError>>()
    private val control = object : SessionControl {
        override val running: StateFlow<Map<SessionRef, SessionChange>> = MutableStateFlow(emptyMap())

        override suspend fun change(session: SessionEntry, change: SessionChange): Outcome<Unit, ChangeError> {
            asked += session.ref to change
            return answer
        }
    }

    private fun entry(id: String) =
        SessionEntry(SessionRef(1, checkNotNull(SessionId.parse(id).getOrNull())), "desk", SessionRow(sessionId = id))

    private fun TestScope.removals() =
        SessionRemovals(control, WallClock { currentTime }, backgroundScope) { ended += it }

    @Test
    fun aRemovedSessionLeavesTheComputerOnlyWhenItsTimeIsOver() = runTest {
        val removals = removals()
        removals.remove(entry("a"))
        removals.remove(entry("a"))
        assertEquals(60_000, removals.pending.value.values.single().endsAtMillis)
        advanceTimeBy(59.seconds)
        assertEquals(emptyList(), asked)
        advanceTimeBy(2.seconds)
        assertEquals<List<Pair<SessionRef, SessionChange>>>(listOf(entry("a").ref to SessionChange.Dismiss()), asked)
        assertEquals(1, ended.size)
        assertEquals(emptyMap(), removals.pending.value)
        assertFalse(removals.restore(entry("a").ref))
    }

    @Test
    fun theFilesThePersonAgreedToGoWithTheRemoval() = runTest {
        removals().remove(entry("a"), confirmedFiles = 3)
        advanceTimeBy(61.seconds)
        assertEquals<List<SessionChange>>(listOf(SessionChange.Dismiss(3)), asked.map { it.second })
    }

    @Test
    fun aSessionTakenBackInTheLastSecondStays() = runTest {
        val removals = removals()
        removals.remove(entry("a"))
        removals.remove(entry("b"))
        advanceTimeBy(59.seconds)
        assertTrue(removals.restore(entry("a").ref))
        advanceTimeBy(5.seconds)
        assertEquals(listOf(entry("b").ref), asked.map { it.first })
    }

    @Test
    fun aSessionRemovedAgainGetsItsWholeTimeAgain() = runTest {
        val removals = removals()
        removals.remove(entry("a"))
        advanceTimeBy(30.seconds)
        removals.restore(entry("a").ref)
        removals.remove(entry("a"))
        advanceTimeBy(40.seconds)
        assertEquals(emptyList(), asked)
        advanceTimeBy(21.seconds)
        assertEquals(1, asked.size)
    }

    @Test
    fun aRemovalTheComputerRefusesIsTold() = runTest {
        answer = Outcome.Failure(ChangeError.OwnWorktree)
        removals().remove(entry("a"))
        advanceTimeBy(61.seconds)
        assertEquals(listOf(answer), ended)
    }
}
