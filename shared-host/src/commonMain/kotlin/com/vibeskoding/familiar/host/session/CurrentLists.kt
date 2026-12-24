package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** The newest list of every saved computer, and how a reading changes it. Space O(sessions). */
internal class CurrentLists(private val cache: SessionListCache, private val clock: WallClock) {
    private val lists = MutableStateFlow<Map<Long, ComputerSessions>>(emptyMap())

    val all: StateFlow<Map<Long, ComputerSessions>> get() = lists

    /** Drops every computer but [saved]; a new one starts with the list the phone kept. */
    suspend fun keepOnly(saved: Set<Long>) {
        val kept = saved.associateWith { lists.value[it] ?: cache.load(it) ?: ComputerSessions(it) }
        lists.update { now -> kept + now.filterKeys { it in saved } }
    }

    /** The rows a new connection may build on: only a complete list, because a gap in it would never be filled. */
    fun knownRows(computerId: Long): List<SessionRow> =
        lists.value[computerId]?.takeIf { it.isComplete }?.rows.orEmpty()

    /** Says why the newest read gave no list; the older list stays. */
    fun fail(computerId: Long, problem: SessionListError) = change(computerId) { it.copy(problem = problem) }

    /** Takes a [reading] that was built on [known]. */
    suspend fun take(computerId: Long, reading: SessionReading, known: List<SessionRow>) {
        val shown = lists.value[computerId]?.rows
        val rows = if (reading.isComplete || known.isNotEmpty() || shown == null) {
            reading.rows
        } else {
            laidOver(shown, reading.rows)
        }
        val list = ComputerSessions(
            computerId = computerId,
            rows = rows,
            readAtMillis = clock.nowMillis(),
            isComplete = reading.isComplete,
            backgroundOff = reading.backgroundOff,
        )
        change(computerId) { list }
        if (reading.isComplete) cache.save(list)
    }

    private fun change(computerId: Long, change: (ComputerSessions) -> ComputerSessions) {
        lists.update { now -> now[computerId]?.let { now + (computerId to change(it)) } ?: now }
    }
}

/**
 * The live rows of a partial reading over the [shown] ones: a conversation that is live now says so at once, one that
 * is not listed any more is only a saved one, and none leaves before the reading is complete. O(shown + live).
 */
private fun laidOver(shown: List<SessionRow>, live: List<SessionRow>): List<SessionRow> {
    val liveById = live.associateBy { it.sessionId }
    val shownIds = shown.mapNotNullTo(mutableSetOf()) { it.sessionId }
    val rest = live.filter { it.sessionId == null || it.sessionId !in shownIds }
    return rest + shown.map { old -> liveById[old.sessionId]?.withFactsOf(old) ?: old.asSaved() }
}

private fun SessionRow.withFactsOf(old: SessionRow): SessionRow = copy(
    title = title ?: old.title,
    lastActivity = lastActivity ?: old.lastActivity,
    forkedFrom = forkedFrom ?: old.forkedFrom,
)

private fun SessionRow.asSaved(): SessionRow = copy(
    kind = null,
    state = null,
    status = null,
    waitingFor = null,
    pid = null,
    inPanel = false,
    inOtherWindow = false,
    attachedElsewhere = false,
)
