package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.organise.ListGrouping
import com.vibeskoding.familiar.core.organise.ListView
import com.vibeskoding.familiar.core.organise.SessionMarks
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.project.ProjectMemory
import com.vibeskoding.familiar.host.session.BackgroundChoice
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.GroupMemory
import com.vibeskoding.familiar.host.session.SessionChange
import com.vibeskoding.familiar.host.session.SessionControl
import com.vibeskoding.familiar.host.session.SessionMemory
import com.vibeskoding.familiar.host.session.TrashControl
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SessionOrganiserTest {
    private val phone = InMemoryPhoneState()
    private val clock = WallClock { 7 }
    private val memory = SessionMemory(phone, clock)
    private val projects = ProjectMemory(phone, clock)
    private val background = BackgroundChoice(phone)
    private val choices = ListChoices()
    private val asked = mutableListOf<Pair<String, SessionChange>>()
    private var answers = emptyMap<String, ChangeError>()
    private val control = object : SessionControl {
        override val running: StateFlow<Map<SessionRef, SessionChange>> = MutableStateFlow(emptyMap())

        override suspend fun change(session: SessionEntry, change: SessionChange): Outcome<Unit, ChangeError> {
            val id = session.ref.sessionId.value
            asked += id to change
            return answers[id]?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
        }
    }
    private val noTrash = object : TrashControl {
        override suspend fun plan(session: SessionEntry) = error("not asked")

        override suspend fun entries(computerId: Long) = error("not asked")

        override suspend fun restore(computerId: Long, entry: TrashEntry) = error("not asked")
    }
    private var scratch: Outcome<Int, ChangeError> = Outcome.Success(0)
    private val ports = ComputerPorts(control, noTrash, output = { error("not asked") }, scratch = { scratch })
    private val news = mutableListOf<ListNews>()

    private fun entry(id: String) =
        SessionEntry(SessionRef(1, checkNotNull(SessionId.parse(id).getOrNull())), "desk", SessionRow(sessionId = id))

    private fun TestScope.organiser(): SessionOrganiser {
        val memories = OrganiserMemories(memory, GroupMemory(memory, phone, clock), projects, background)
        val organiser = SessionOrganiser(choices, memories, ports, clock, backgroundScope)
        backgroundScope.launch { organiser.news.collect { news += it } }
        return organiser
    }

    private fun TestScope.told(vararg events: ListEvent): List<ListNews> {
        val organiser = organiser()
        events.forEach { organiser.handle(it) }
        runCurrent()
        return news.toList().also { news.clear() }
    }

    @Test
    fun whatOnlyThePhoneKnowsNeverReachesTheComputer() = runTest {
        val session = entry("a").ref
        assertEquals(listOf<ListNews>(ListNews.Archived(listOf(session))), told(ListEvent.Archive(listOf(session))))
        assertEquals(emptyList(), told(ListEvent.Unarchive(listOf(session)), ListEvent.NewGroup("g", listOf(session))))
        val marks = memory.marks().first()
        assertEquals("g", marks.groupOf(session)?.name)
        val group = marks.groups.single()
        val deleted = told(ListEvent.DeleteGroup(group))
        assertEquals(listOf<ListNews>(ListNews.GroupDeleted(group, listOf(session))), deleted)
        assertEquals(SessionMarks(), memory.marks().first())
        told(ListEvent.RestoreGroup(group, listOf(session)), ListEvent.RenameGroup(group, "h"))
        assertEquals("h", memory.marks().first().groupOf(session)?.name)
        told(ListEvent.Assign(listOf(session), null), ListEvent.Show(ListView(ListGrouping.Project)))
        assertEquals(emptyMap(), memory.marks().first().member)
        assertEquals(ListView(ListGrouping.Project), memory.view().first())
        assertEquals(emptyList(), asked)
    }

    @Test
    fun theSearchAndTheComputerChangeAtOnce() = runTest {
        told(ListEvent.Search("x"), ListEvent.OnlyComputer(3))
        assertEquals("x" to 3L, choices.query.value to choices.computerId.value)
        told(ListEvent.Search(null))
        assertEquals(null, choices.query.value)
    }

    @Test
    fun aRenamedSessionTellsHowManyCharactersWereHidden() = runTest {
        val event = ListEvent.Rename(entry("a"), " a\u202Eb \u200B🙂 ")
        assertEquals(listOf<ListNews>(ListNews.Renamed(hidden = 2)), told(event))
        assertEquals(listOf<ListNews>(ListNews.Renamed(hidden = 0)), told(ListEvent.Rename(entry("a"), "a  b")))
        assertEquals("a" to SessionChange.Rename(" a\u202Eb \u200B🙂 "), asked.first())
    }

    @Test
    fun aDismissedSessionCanBeTakenBackUntilItsTimeIsOver() = runTest {
        val (first, second) = entry("a") to entry("b")
        answers = mapOf("b" to ChangeError.OwnWorktree)
        val organiser = organiser()
        organiser.handle(ListEvent.Dismiss(first))
        organiser.handle(ListEvent.Dismiss(second))
        runCurrent()
        organiser.handle(ListEvent.TakeBack(listOf(first.ref)))
        assertEquals(emptyList(), news)
        advanceTimeBy(61.seconds)
        assertEquals(listOf<ListNews>(ListNews.Failed(ChangeProblem.OwnWorktree)), news)
        assertEquals(listOf<Pair<String, SessionChange>>("b" to SessionChange.Dismiss()), asked)
    }

    @Test
    fun aDismissThatErasesScratchFilesWaitsForTheAnswer() = runTest {
        scratch = Outcome.Success(2)
        val session = entry("a")
        val organiser = organiser()
        organiser.handle(ListEvent.Dismiss(session))
        runCurrent()
        assertEquals(DismissQuestion(session, 2), organiser.dismissQuestion.value)
        assertEquals(emptyMap(), organiser.removed.value)
        organiser.handle(ListEvent.DropDismiss)
        advanceTimeBy(61.seconds)
        assertEquals(emptyList(), asked)

        organiser.handle(ListEvent.Dismiss(session))
        runCurrent()
        organiser.handle(ListEvent.ConfirmDismiss)
        organiser.handle(ListEvent.ConfirmDismiss)
        assertEquals(null, organiser.dismissQuestion.value)
        advanceTimeBy(61.seconds)
        val confirmed = SessionChange.Dismiss(confirmedFiles = 2)
        assertEquals(listOf<Pair<String, SessionChange>>("a" to confirmed), asked)
    }

    @Test
    fun aDismissWhoseFilesCannotBeCountedRemovesNothingAndSaysWhy() = runTest {
        scratch = Outcome.Failure(ChangeError.Host(HostError.NotConnected))
        val failed = listOf<ListNews>(ListNews.Failed(ChangeProblem.NoConnection))
        assertEquals(failed, told(ListEvent.Dismiss(entry("a"))))
        advanceTimeBy(61.seconds)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aProjectIsPinnedNamedAndChosenOnThePhone() = runTest {
        val project = ProjectRef(1, "/w/app")
        told(ListEvent.PinProject(project), ListEvent.NameProject(project, "Mine"), ListEvent.ChooseProject(project))
        val kept = projects.remembered().first()
        assertEquals(Triple(setOf(project), "Mine", project), Triple(kept.pinned, kept.aliases[project], kept.last))
        told(ListEvent.UnpinProject(project), ListEvent.NameProject(project, ""), ListEvent.KeepBackgroundOff(1))
        assertEquals<Set<Long>>(setOf(1), background.accepted().first())
        told(ListEvent.ExplainBackground(1))
        assertEquals(emptySet(), background.accepted().first())
        assertEquals(emptySet(), projects.remembered().first().pinned)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aBatchCountsWhatStoppedAndOneSessionSaysWhyItDidNot() = runTest {
        val all = (1..9).map { entry("s$it") }
        answers = mapOf("s2" to ChangeError.NotStopped, "s7" to ChangeError.NotRunning)
        assertEquals(listOf<ListNews>(ListNews.Stopped(7, 2)), told(ListEvent.Stop(all)))
        val alone = told(ListEvent.Stop(listOf(entry("s2"))))
        assertEquals(listOf<ListNews>(ListNews.Failed(ChangeProblem.NotStopped)), alone)
        assertEquals(10, asked.size)
    }

    @Test
    fun aMoveThatAsksForTrustLeadsToTheSession() = runTest {
        answers = mapOf("a" to ChangeError.AsksFirst, "b" to ChangeError.Host(HostError.NotConnected))
        assertEquals(listOf<ListNews>(ListNews.AsksFirst(entry("a").ref)), told(ListEvent.Move(entry("a"), "/w")))
        val noConnection = told(ListEvent.Restart(entry("b")))
        assertEquals(listOf<ListNews>(ListNews.Failed(ChangeProblem.NoConnection)), noConnection)
        assertEquals(listOf<ListNews>(ListNews.Moved("/w")), told(ListEvent.Move(entry("c"), "/w")))
        assertEquals(listOf<ListNews>(ListNews.Restarted), told(ListEvent.Restart(entry("c"))))
    }
}
