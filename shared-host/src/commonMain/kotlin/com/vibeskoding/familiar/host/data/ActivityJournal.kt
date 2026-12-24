package com.vibeskoding.familiar.host.data

import com.vibeskoding.familiar.core.report.JournalKind
import com.vibeskoding.familiar.core.report.JournalLine
import com.vibeskoding.familiar.core.report.JournalText
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.report.UsageCounters
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** How many events may wait for the store; a burst beyond it loses its oldest events. */
private const val WAITING_EVENTS = 64
private const val NAMESPACE = "report.journal"
private const val LOG = "log"
private const val USAGE = "usage"

/**
 * The technical log (US-081) and the person's own numbers (US-080), kept on the phone. It sees what every feature
 * reports and passes it on to [next], so "Problem reports" being off changes only what [next] keeps (US-211). The
 * events are handled in order in [scope], so a caller never waits. [today] is the day in the phone's time zone.
 */
public class ActivityJournal(
    private val phoneState: PhoneState,
    private val clock: WallClock,
    private val today: () -> Long,
    scope: CoroutineScope,
    private val next: ProblemRecorder,
) : ProblemRecorder {
    private sealed interface Event {
        data class Happened(val line: JournalLine, val day: Long) : Event

        data object Reset : Event
    }

    private val events = Channel<Event>(WAITING_EVENTS, BufferOverflow.DROP_OLDEST)

    private val stored = phoneState.entries(NAMESPACE).map { it.getOrNull().orEmpty() }

    public val usage: Flow<UsageCounters> = stored.map { UsageCounters.read(it[USAGE]) }

    init {
        scope.launch { for (event in events) handle(event) }
    }

    /** The log, oldest line first. */
    public suspend fun lines(): List<JournalLine> = JournalText.read(stored.first()[LOG].orEmpty())

    /** The person looks at the app. */
    public fun opened() {
        note(JournalLine(clock.nowMillis(), JournalKind.Opened))
    }

    /** Sets every number back to zero; the log stays. */
    public fun resetUsage() {
        events.trySend(Event.Reset)
    }

    override fun problem(code: ProblemCode, state: ProblemState?, error: ProblemReason?) {
        note(JournalLine(clock.nowMillis(), JournalKind.Problem, code = code, reason = error))
        next.problem(code, state, error)
    }

    override fun action(action: ReportAction) {
        note(JournalLine(clock.nowMillis(), JournalKind.Action, action = action))
        next.action(action)
    }

    private fun note(line: JournalLine) {
        events.trySend(Event.Happened(line, today()))
    }

    private suspend fun handle(event: Event) {
        when (event) {
            Event.Reset -> phoneState.write(NAMESPACE, mapOf(USAGE to null))
            is Event.Happened -> keep(event)
        }
    }

    private suspend fun keep(event: Event.Happened) {
        val values = stored.first()
        val lines = JournalText.read(values[LOG].orEmpty()) + event.line
        val usage = counted(UsageCounters.read(values[USAGE]), event)
        val log = JournalText.write(lines.takeLast(JournalText.MAX_LINES))
        phoneState.write(NAMESPACE, mapOf(LOG to log, USAGE to usage.toText()))
    }

    private fun counted(before: UsageCounters, event: Event.Happened): UsageCounters {
        val used = before.used(event.day)
        val action = event.line.action
        return when {
            action != null -> used.did(action)
            event.line.code == ProblemCode.AppClosed -> used.crashed(event.day)
            else -> used
        }
    }
}
