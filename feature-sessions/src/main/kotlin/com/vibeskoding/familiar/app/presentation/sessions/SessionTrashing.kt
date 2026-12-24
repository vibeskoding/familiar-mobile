package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.organise.nameOf
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.core.session.isHeldElsewhere
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.SessionChange
import com.vibeskoding.familiar.host.session.SessionControl
import com.vibeskoding.familiar.host.session.TrashControl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** A session that can be deleted, with what that would move. */
data class PlannedDelete(val session: SessionEntry, val plan: DeletePlan)

/** The question before sessions are deleted (US-142). */
sealed interface DeleteQuestion {
    data object Reading : DeleteQuestion

    /** [elsewhere] are left out because an editor or a terminal runs them, [unread] because they could not be read. */
    data class Ready(val ready: List<PlannedDelete>, val elsewhere: Int, val unread: Int) : DeleteQuestion
}

/** The deleted sessions of one computer (US-149). */
sealed interface TrashState {
    data object Reading : TrashState

    data class Listed(val entries: List<TrashEntry>) : TrashState

    data object Offline : TrashState

    data class Unread(val problem: ChangeProblem) : TrashState
}

/** True when a delete of [row] would take it from a program that Familiar did not start. */
internal fun isOpenElsewhere(row: SessionRow): Boolean =
    isHeldElsewhere(row) || (row.hasProcess && row.kind != SessionRow.KIND_BACKGROUND)

/** How the delete of sessions reaches the computer and what it says afterwards. */
internal class TrashPorts(val trash: TrashControl, val control: SessionControl, val tell: suspend (ListNews) -> Unit)

/**
 * Deletes sessions into the trash of their computer and brings them back. Every delete is asked first, with what it
 * moves. The work belongs to [scope], so it goes on when the list is left.
 */
internal class SessionTrashing(private val ports: TrashPorts, private val scope: CoroutineScope) {
    private val asked = MutableStateFlow<DeleteQuestion?>(null)
    private val shown = MutableStateFlow<Map<Long, TrashState>?>(null)
    private var planning: Job? = null

    val question: StateFlow<DeleteQuestion?> = asked.asStateFlow()

    /** The trash of each computer while the person looks at it, else `null`. */
    val page: StateFlow<Map<Long, TrashState>?> = shown.asStateFlow()

    fun ask(sessions: List<SessionEntry>) {
        planning?.cancel()
        asked.value = DeleteQuestion.Reading
        planning = scope.launch {
            val (elsewhere, ours) = sessions.partition { isOpenElsewhere(it.row) }
            val plans = batched(ours) { session -> session to ports.trash.plan(session) }
            val ready = plans.mapNotNull { (session, plan) -> plan.getOrNull()?.let { PlannedDelete(session, it) } }
            if (ready.isEmpty()) {
                asked.value = null
                val error = plans.firstNotNullOfOrNull { (_, plan) -> (plan as? Outcome.Failure)?.error }
                ports.tell(ListNews.Failed(problemOf(error ?: ChangeError.HeldElsewhere)))
            } else {
                asked.value = DeleteQuestion.Ready(ready, elsewhere.size, plans.size - ready.size)
            }
        }
    }

    fun drop() {
        planning?.cancel()
        asked.value = null
    }

    /** Deletes what the question shows; [beforeEach] takes back a removal that still waits. */
    fun confirm(beforeEach: (SessionEntry) -> Unit) {
        val question = asked.value as? DeleteQuestion.Ready ?: return
        asked.value = null
        scope.launch {
            val outcomes = batched(question.ready) { (session, plan) ->
                beforeEach(session)
                ports.control.change(session, SessionChange.Delete(plan, nameOf(session.row)))
            }
            ports.tell(newsOf(outcomes, question))
        }
    }

    /** [outcomes] are in the order of the sessions the question showed. */
    private fun newsOf(outcomes: List<Outcome<Unit, ChangeError>>, question: DeleteQuestion.Ready): ListNews {
        val failures = outcomes.mapNotNull { (it as? Outcome.Failure)?.error }
        val deleted = outcomes.size - failures.size
        return if (deleted == 0 && outcomes.size == 1) {
            ListNews.Failed(problemOf(failures.single()))
        } else {
            val jobsLeft = question.ready.zip(outcomes)
                .sumOf { (planned, outcome) -> if (outcome is Outcome.Success) planned.plan.jobsLeft.size else 0 }
            ListNews.Deleted(deleted, question.elsewhere, failures.size + question.unread, jobsLeft)
        }
    }

    /** Reads the trash of [computers]; those in [offline] say so. */
    fun open(computers: List<Long>, offline: Set<Long>) {
        shown.value = computers.associateWith { if (it in offline) TrashState.Offline else TrashState.Reading }
        computers.filterNot { it in offline }.forEach { scope.launch { read(it) } }
    }

    fun close() {
        shown.value = null
    }

    fun restore(computerId: Long, entry: TrashEntry) {
        scope.launch {
            val news = when (val outcome = ports.trash.restore(computerId, entry)) {
                is Outcome.Success -> ListNews.Restored(entry.manifest?.title.orEmpty())
                is Outcome.Failure -> ListNews.Failed(problemOf(outcome.error))
            }
            ports.tell(news)
            read(computerId)
        }
    }

    private suspend fun read(computerId: Long) {
        val state = when (val entries = ports.trash.entries(computerId)) {
            is Outcome.Success -> TrashState.Listed(entries.value)
            is Outcome.Failure -> TrashState.Unread(problemOf(entries.error))
        }
        // A page that was closed meanwhile stays closed.
        shown.update { all -> all?.let { if (computerId in it) it + (computerId to state) else it } }
    }

    private suspend fun <T, R> batched(items: List<T>, work: suspend (T) -> R): List<R> {
        val gate = Semaphore(BATCH_WIDTH)
        return coroutineScope { items.map { async { gate.withPermit { work(it) } } }.awaitAll() }
    }
}
