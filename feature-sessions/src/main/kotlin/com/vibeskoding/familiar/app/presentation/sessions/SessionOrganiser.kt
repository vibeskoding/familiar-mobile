package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.host.project.ProjectMemory
import com.vibeskoding.familiar.host.session.BackgroundChoice
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.GroupMemory
import com.vibeskoding.familiar.host.session.PendingRemoval
import com.vibeskoding.familiar.host.session.RecentOutput
import com.vibeskoding.familiar.host.session.ScratchFiles
import com.vibeskoding.familiar.host.session.SessionChange
import com.vibeskoding.familiar.host.session.SessionControl
import com.vibeskoding.familiar.host.session.SessionMemory
import com.vibeskoding.familiar.host.session.SessionRemovals
import com.vibeskoding.familiar.host.session.TrashControl
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** How many sessions of a batch the computer works on at once, so that a large one does not slow it down. */
internal const val BATCH_WIDTH = 4

/** What the phone keeps about sessions and projects. */
class OrganiserMemories(
    val sessions: SessionMemory,
    val groups: GroupMemory,
    val projects: ProjectMemory,
    val background: BackgroundChoice,
)

/** The ways to the computers that the list uses. */
class ComputerPorts(
    val control: SessionControl,
    val trash: TrashControl,
    val output: RecentOutput,
    val scratch: ScratchFiles,
)

/**
 * Does what the person asks for on the list. The work belongs to [scope] and not to the screen; [news] waits until a
 * screen reads it, and each is read once.
 */
class SessionOrganiser(
    private val filter: ListChoices,
    private val memories: OrganiserMemories,
    computers: ComputerPorts,
    clock: WallClock,
    private val scope: CoroutineScope,
) {
    private val control = computers.control
    private val told = Channel<ListNews>(Channel.UNLIMITED)
    private val removals = SessionRemovals(control, clock, scope) { ended ->
        told.send(
            when (ended) {
                is Outcome.Success -> ListNews.Dismissed
                is Outcome.Failure -> ListNews.Failed(problemOf(ended.error))
            },
        )
    }

    private val trashing = SessionTrashing(TrashPorts(computers.trash, control, told::send), scope)
    private val outputs = OutputPages(computers.output, scope)
    private val dismissing = SessionDismissing(computers.scratch, removals, told::send, scope)

    /** The question before a dismiss that erases scratch files, while one is asked. */
    val dismissQuestion: StateFlow<DismissQuestion?> get() = dismissing.question

    /** The recent output of a session, while the person looks at it. */
    val outputPage: StateFlow<OutputPage?> get() = outputs.page

    /** The question before a delete, while one is asked. */
    val question: StateFlow<DeleteQuestion?> get() = trashing.question

    /** The deleted sessions of each computer, while the person looks at them. */
    val trashPage: StateFlow<Map<Long, TrashState>?> get() = trashing.page

    /** The sessions that leave the background list soon. */
    val removed: StateFlow<Map<SessionRef, PendingRemoval>> get() = removals.pending

    val news: Flow<ListNews> = told.receiveAsFlow()

    fun handle(event: ListEvent) {
        // The field and the chip follow the finger, so they never wait for a coroutine.
        when (event) {
            is ListEvent.Search -> filter.query.value = event.query
            is ListEvent.OnlyComputer -> filter.computerId.value = event.computerId
            is ListEvent.Dismiss -> dismissing.dismiss(event.session)
            is ListEvent.TakeBack -> event.sessions.forEach(removals::restore)
            is ListEvent.OnPhone -> scope.launch { keep(event) }
            is ListEvent.OnComputer -> scope.launch { change(event) }
            is ListEvent.OnTrash -> handleTrash(event)
            is ListEvent.ShowOutput -> outputs.open(event.session)
            ListEvent.CloseOutput -> outputs.close()
            ListEvent.ConfirmDismiss -> dismissing.confirm()
            ListEvent.DropDismiss -> dismissing.drop()
        }
    }

    private fun handleTrash(event: ListEvent.OnTrash) = when (event) {
        is ListEvent.AskDelete -> trashing.ask(event.sessions)
        ListEvent.ConfirmDelete -> trashing.confirm { removals.restore(it.ref) }
        ListEvent.DropDelete -> trashing.drop()
        is ListEvent.OpenTrash -> trashing.open(event.computers, event.offline)
        ListEvent.CloseTrash -> trashing.close()
        is ListEvent.Restore -> trashing.restore(event.computerId, event.entry)
    }

    private suspend fun keep(event: ListEvent.OnPhone) = when (event) {
        is ListEvent.Search, is ListEvent.OnlyComputer, is ListEvent.Dismiss, is ListEvent.TakeBack -> Unit

        is ListEvent.Show -> memories.sessions.show(event.view)

        is ListEvent.Archive -> {
            memories.sessions.archive(event.sessions)
            told.send(ListNews.Archived(event.sessions))
        }

        is ListEvent.Unarchive -> memories.sessions.unarchive(event.sessions)

        is ListEvent.Assign -> memories.sessions.assign(event.sessions, event.groupId)

        is ListEvent.NewGroup -> {
            val group = memories.groups.create(event.name)
            if (group != null && event.sessions.isNotEmpty()) memories.sessions.assign(event.sessions, group.id)
            Unit
        }

        is ListEvent.RenameGroup -> memories.groups.rename(event.group, event.name)

        is ListEvent.DeleteGroup -> {
            val members = memories.groups.delete(event.group)
            told.send(ListNews.GroupDeleted(event.group, members))
        }

        is ListEvent.RestoreGroup -> memories.groups.restore(event.group, event.members)

        is ListEvent.ChooseProject -> memories.projects.choose(event.project)

        is ListEvent.PinProject -> memories.projects.pin(event.project)

        is ListEvent.UnpinProject -> memories.projects.unpin(event.project)

        is ListEvent.NameProject -> memories.projects.rename(event.project, event.name)

        is ListEvent.KeepBackgroundOff -> memories.background.accept(event.computerId)

        is ListEvent.ExplainBackground -> memories.background.reconsider(event.computerId)
    }

    private suspend fun change(event: ListEvent.OnComputer) {
        val news = when (event) {
            is ListEvent.Rename ->
                newsOf(event.session, SessionChange.Rename(event.name), ListNews.Renamed(hiddenIn(event.name)))

            is ListEvent.Restart -> newsOf(event.session, SessionChange.Restart, ListNews.Restarted)

            is ListEvent.Move -> newsOf(event.session, SessionChange.Move(event.folder), ListNews.Moved(event.folder))

            is ListEvent.Stop -> stop(event.sessions)
        }
        told.send(news)
    }

    private suspend fun newsOf(session: SessionEntry, change: SessionChange, done: ListNews): ListNews =
        when (val outcome = control.change(session, change)) {
            is Outcome.Success -> done
            is Outcome.Failure -> newsOf(session, outcome.error)
        }

    private fun newsOf(session: SessionEntry, error: ChangeError): ListNews =
        if (error == ChangeError.AsksFirst) ListNews.AsksFirst(session.ref) else ListNews.Failed(problemOf(error))

    /** One session tells why it did not end; of several, the count is told. */
    private suspend fun stop(sessions: List<SessionEntry>): ListNews {
        val outcomes = coroutineScope {
            val places = Semaphore(BATCH_WIDTH)
            sessions.map { async { places.withPermit { control.change(it, SessionChange.Stop) } } }.awaitAll()
        }
        val failures = outcomes.filterIsInstance<Outcome.Failure<ChangeError>>()
        val only = failures.singleOrNull()?.takeIf { sessions.size == 1 }
        return if (only != null) {
            ListNews.Failed(problemOf(only.error))
        } else {
            ListNews.Stopped(stopped = outcomes.size - failures.size, failed = failures.size)
        }
    }
}

/** How many visible places of [name] are lost when its invisible characters are removed. */
private fun hiddenIn(name: String): Int = name.solidCharacters() - cleanName(name).solidCharacters()

private fun String.solidCharacters(): Int = count { !it.isWhitespace() && !it.isLowSurrogate() }

internal fun problemOf(error: ChangeError): ChangeProblem = when (error) {
    ChangeError.NoName -> ChangeProblem.NoName
    ChangeError.HeldElsewhere -> ChangeProblem.HeldElsewhere
    ChangeError.Busy -> ChangeProblem.Busy
    ChangeError.InProgress -> ChangeProblem.InProgress
    ChangeError.NotRunning -> ChangeProblem.NotRunning
    ChangeError.OwnWorktree -> ChangeProblem.OwnWorktree
    is ChangeError.ScratchFiles -> ChangeProblem.ScratchFiles(error.count)
    ChangeError.FolderGone -> ChangeProblem.FolderGone
    ChangeError.NotStopped -> ChangeProblem.NotStopped
    ChangeError.NotSeen, ChangeError.AsksFirst -> ChangeProblem.NotSeen
    ChangeError.NothingToDelete -> ChangeProblem.NothingToDelete
    ChangeError.PlanGrew -> ChangeProblem.PlanGrew
    ChangeError.Outside -> ChangeProblem.Outside
    ChangeError.InTheWay -> ChangeProblem.InTheWay
    ChangeError.TrashDamaged -> ChangeProblem.TrashDamaged
    is ChangeError.NotMoved -> ChangeProblem.NotMoved(error.path, error.putBack, error.folder)
    is ChangeError.Refused -> ChangeProblem.Refused(error.message)
    is ChangeError.Host -> ChangeProblem.NoConnection
}
