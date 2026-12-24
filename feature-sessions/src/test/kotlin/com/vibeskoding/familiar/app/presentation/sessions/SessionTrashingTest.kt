package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.PlannedItem
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.core.session.TrashItem
import com.vibeskoding.familiar.core.session.TrashKind
import com.vibeskoding.familiar.core.session.TrashManifest
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.SessionChange
import com.vibeskoding.familiar.host.session.SessionControl
import com.vibeskoding.familiar.host.session.TrashControl
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class SessionTrashingTest {
    private val plan = DeletePlan("/c", listOf(PlannedItem(TrashItem(TrashKind.Tasks, "tasks/a"), 1, 2)))
    private val manifest = TrashManifest("s", "/w", "Old talk", 0, emptyList())
    private val entry = TrashEntry("familiar-20261225T000000Z", manifest)
    private var unreadable = emptySet<String>()
    private var answers = emptyMap<String, ChangeError>()
    private var restored: ChangeError? = null
    private val asked = mutableListOf<Pair<String, SessionChange>>()
    private val told = mutableListOf<ListNews>()

    private val control = object : SessionControl {
        override val running: StateFlow<Map<SessionRef, SessionChange>> = MutableStateFlow(emptyMap())

        override suspend fun change(session: SessionEntry, change: SessionChange): Outcome<Unit, ChangeError> {
            val id = session.ref.sessionId.value
            asked += id to change
            return answers[id]?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
        }
    }

    private val trash = object : TrashControl {
        override suspend fun plan(session: SessionEntry): Outcome<DeletePlan, ChangeError> =
            if (session.ref.sessionId.value in unreadable) {
                Outcome.Failure(ChangeError.NothingToDelete)
            } else {
                Outcome.Success(plan)
            }

        override suspend fun entries(computerId: Long): Outcome<List<TrashEntry>, ChangeError> =
            if (computerId == 2L) Outcome.Failure(ChangeError.Outside) else Outcome.Success(listOf(entry))

        override suspend fun restore(computerId: Long, entry: TrashEntry): Outcome<Unit, ChangeError> =
            restored?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
    }

    private fun session(id: String, row: SessionRow = SessionRow(sessionId = id, name = "Name $id")) =
        SessionEntry(SessionRef(1, checkNotNull(SessionId.parse(id).getOrNull())), "desk", row)

    private fun TestScope.trashing() = SessionTrashing(TrashPorts(trash, control) { told += it }, backgroundScope)

    @Test
    fun nothingIsDeletedBeforeThePersonConfirms() = runTest {
        val trashing = trashing()
        val session = session("a")
        trashing.ask(listOf(session))
        assertEquals<DeleteQuestion?>(DeleteQuestion.Reading, trashing.question.value)
        runCurrent()
        val question = DeleteQuestion.Ready(listOf(PlannedDelete(session, plan)), elsewhere = 0, unread = 0)
        assertEquals<DeleteQuestion?>(question, trashing.question.value)
        assertEquals(emptyList(), asked)

        val takenBack = mutableListOf<SessionEntry>()
        trashing.confirm { takenBack += it }
        runCurrent()

        assertNull(trashing.question.value)
        assertEquals(listOf(session), takenBack)
        assertEquals(listOf<Pair<String, SessionChange>>("a" to SessionChange.Delete(plan, "Name a")), asked)
        assertEquals(listOf<ListNews>(ListNews.Deleted(1, 0, 0)), told)
    }

    @Test
    fun aDroppedQuestionDeletesNothing() = runTest {
        val trashing = trashing()
        trashing.ask(listOf(session("a")))
        runCurrent()
        trashing.drop()
        trashing.confirm {}
        runCurrent()

        assertNull(trashing.question.value)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aGroupLeavesOutWhatAnotherProgramRunsAndCountsWhatFailed() = runTest {
        val trashing = trashing()
        val terminal = session("t", SessionRow(sessionId = "t", kind = "interactive", pid = 7))
        val panel = session("p", SessionRow(sessionId = "p", inOtherWindow = true))
        unreadable = setOf("c")
        answers = mapOf("b" to ChangeError.PlanGrew)
        trashing.ask(listOf(session("a"), session("b"), session("c"), terminal, panel))
        runCurrent()
        val question = trashing.question.value as DeleteQuestion.Ready
        assertEquals(listOf("a", "b"), question.ready.map { it.session.ref.sessionId.value })
        assertEquals(2 to 1, question.elsewhere to question.unread)

        trashing.confirm {}
        runCurrent()

        assertEquals(listOf<ListNews>(ListNews.Deleted(deleted = 1, elsewhere = 2, failed = 2)), told)
    }

    @Test
    fun oneSessionThatCannotBeDeletedSaysWhy() = runTest {
        val trashing = trashing()
        trashing.ask(listOf(session("t", SessionRow(sessionId = "t", kind = "interactive", pid = 7))))
        runCurrent()
        unreadable = setOf("a")
        trashing.ask(listOf(session("a")))
        runCurrent()
        unreadable = emptySet()
        answers = mapOf("a" to ChangeError.NotStopped)
        trashing.ask(listOf(session("a")))
        runCurrent()
        trashing.confirm {}
        runCurrent()

        val problems = listOf(ChangeProblem.HeldElsewhere, ChangeProblem.NothingToDelete, ChangeProblem.NotStopped)
        assertEquals(problems.map { ListNews.Failed(it) }, told.filterIsInstance<ListNews.Failed>())
        assertNull(trashing.question.value)
    }

    @Test
    fun theTrashOfEveryComputerIsReadAndAnOfflineOneSaysSo() = runTest {
        val trashing = trashing()
        trashing.open(listOf(1, 2, 3), offline = setOf(3L))
        assertEquals(TrashState.Reading, trashing.page.value?.get(1L))
        runCurrent()

        val page = checkNotNull(trashing.page.value)
        assertEquals<TrashState?>(TrashState.Listed(listOf(entry)), page[1L])
        assertEquals<TrashState?>(TrashState.Unread(ChangeProblem.Outside), page[2L])
        assertEquals<TrashState?>(TrashState.Offline, page[3L])
        trashing.close()
        assertNull(trashing.page.value)
    }

    @Test
    fun aRestoreSaysWhatCameBackOrWhyNot() = runTest {
        val trashing = trashing()
        trashing.open(listOf(1), emptySet())
        trashing.restore(1, entry)
        runCurrent()
        restored = ChangeError.InTheWay
        trashing.restore(1, entry)
        runCurrent()

        val news = listOf(ListNews.Restored("Old talk"), ListNews.Failed(ChangeProblem.InTheWay))
        assertEquals(news, told)
    }

    @Test
    fun aPageThatWasClosedStaysClosed() = runTest {
        val trashing = trashing()
        trashing.open(listOf(1), emptySet())
        trashing.close()
        runCurrent()

        assertNull(trashing.page.value)
    }
}
