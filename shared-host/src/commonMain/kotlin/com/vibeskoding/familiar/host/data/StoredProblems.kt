package com.vibeskoding.familiar.host.data

import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemError
import com.vibeskoding.familiar.core.report.ProblemLog
import com.vibeskoding.familiar.core.report.ProblemLogText
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How many events may wait for the store; a burst beyond it says nothing new, so its oldest events go. */
private const val WAITING_EVENTS = 64

/**
 * The record of problems on the phone (US-210, US-211). While "Problem reports" is off nothing is recorded, and turning
 * it off deletes the record at once. The events are handled in order in [scope], so a caller never waits.
 */
public class StoredProblems(
    private val phoneState: PhoneState,
    private val settings: SettingsStore,
    private val clock: WallClock,
    scope: CoroutineScope,
) : ProblemRecorder {
    private sealed interface Event {
        data class Failed(
            val code: ProblemCode,
            val state: ProblemState?,
            val error: ProblemError?,
            val atMillis: Long,
        ) : Event

        data class Did(val action: ReportAction) : Event
    }

    private val events = Channel<Event>(WAITING_EVENTS, BufferOverflow.DROP_OLDEST)
    private val isOn = settings.observe(Settings.problemReports)

    /** Guards [actions] and the stored record, so an event in progress cannot bring back a record that was deleted. */
    private val oneAtATime = Mutex()
    private val actions = ArrayDeque<ReportAction>()

    /** The problems that are still kept, newest last. */
    public val problems: Flow<List<Problem>> =
        phoneState.entries(NAMESPACE).map { logOf(it.getOrNull()).keptAt(clock.nowMillis()).problems }

    init {
        scope.launch { isOn.collect { if (!it) forget() } }
        scope.launch { for (event in events) oneAtATime.withLock { if (isOn.first()) handle(event) } }
    }

    override fun problem(code: ProblemCode, state: ProblemState?, error: ProblemError?) {
        events.trySend(Event.Failed(code, state, error, clock.nowMillis()))
    }

    override fun action(action: ReportAction) {
        events.trySend(Event.Did(action))
    }

    private suspend fun forget() = oneAtATime.withLock {
        actions.clear()
        phoneState.write(NAMESPACE, mapOf(LOG to null))
    }

    private suspend fun handle(event: Event) = when (event) {
        is Event.Failed -> store(event, actions.toList())

        is Event.Did -> {
            actions += event.action
            if (actions.size > ProblemLog.MAX_ACTIONS) actions.removeFirst()
            Unit
        }
    }

    private suspend fun store(event: Event.Failed, actions: List<ReportAction>) {
        val stored = phoneState.entries(NAMESPACE).first().getOrNull()
        val happened = Problem(event.code, event.state, event.error, count = 1, event.atMillis, event.atMillis, actions)
        phoneState.write(NAMESPACE, mapOf(LOG to ProblemLogText.write(logOf(stored).record(happened))))
    }

    private fun logOf(stored: Map<String, String>?) = ProblemLogText.read(stored?.get(LOG).orEmpty())

    private companion object {
        const val NAMESPACE = "report"
        const val LOG = "problems"
    }
}
