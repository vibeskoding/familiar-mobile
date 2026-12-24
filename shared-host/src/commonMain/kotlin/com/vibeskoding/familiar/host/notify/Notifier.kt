package com.vibeskoding.familiar.host.notify

import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.notify.AlertBoard
import com.vibeskoding.familiar.core.notify.AlertSituation
import com.vibeskoding.familiar.core.notify.AlertState
import com.vibeskoding.familiar.core.notify.AwaySummary
import com.vibeskoding.familiar.core.notify.ComputerReach
import com.vibeskoding.familiar.core.notify.SessionAlert
import com.vibeskoding.familiar.core.notify.after
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The notification shade of the phone, one place for each session and each computer. */
public interface AlertTray {
    /** Takes away everything that an earlier process of the app left. */
    public fun clear()

    /** Shows [alert] in the place of its session, with a sound when it [rings]. */
    public fun show(alert: SessionAlert, rings: Boolean)

    public fun takeAway(session: SessionRef)

    /** Holds the [alerts] of one computer together; none when there is no group any more. */
    public fun group(computerId: Long, alerts: List<SessionAlert>)

    /** Shows [summary], or takes it away when it is null. */
    public fun summary(computerId: Long, summary: AwaySummary?)
}

/** What the alerts depend on. [onScreen] holds the sessions the person can see now. */
public class NotifierInputs(
    public val sessions: Flow<List<SessionEntry>>,
    public val decisions: Flow<List<PendingDecision>>,
    public val onScreen: Flow<Set<SessionRef>>,
    public val computers: Flow<Map<Long, ComputerReach>>,
    /** Whether the lock screen may show more than that a session needs the person. */
    public val lockScreenDetails: Flow<Boolean>,
)

/**
 * Keeps [tray] equal to what the rules say (US-054, US-055, US-058). It touches only what differs from the last time,
 * so an alert that the person swiped away stays away. [now] counts milliseconds, also while the phone sleeps.
 */
public class Notifier(
    private val inputs: NotifierInputs,
    private val tray: AlertTray,
    private val waits: ToldWaits,
    private val now: () -> Long,
) {
    private val state = MutableStateFlow(AlertState.startingWith(emptyMap()))

    /** The rules and the tray change together. */
    private val change = Mutex()

    /** What happened while a computer was out of reach, by its id, until the person has read it. */
    public val summaries: Flow<Map<Long, AwaySummary>> = state.map { it.board.summaries }.distinctUntilChanged()

    /** Follows the inputs until it is cancelled. */
    public suspend fun run() {
        state.value = AlertState.startingWith(waits.load())
        tray.clear()
        // Every input starts empty: a request must be told also while a list is still being read.
        combine(
            inputs.sessions.onStart { emit(emptyList()) },
            inputs.decisions.onStart { emit(emptyList()) },
            inputs.onScreen.onStart { emit(emptySet()) },
            inputs.computers.onStart { emit(emptyMap()) },
            inputs.lockScreenDetails.onStart { emit(false) },
            ::AlertSituation,
        ).distinctUntilChanged().collectLatest { situation ->
            do {
                moveTo { it.after(situation, now()) }
                val next = state.value.nextMs
                next?.let { delay(it - now()) }
            } while (next != null)
        }
    }

    /** The person has read the summary of [computerId]. */
    public suspend fun putAway(computerId: Long): Unit = moveTo { it.withoutSummary(computerId) }

    private suspend fun moveTo(next: (AlertState) -> AlertState) = change.withLock {
        val before = state.value
        val after = next(before)
        state.value = after
        show(before.board, after)
        if (after.told != before.told) waits.save(before.told, after.told)
    }

    /** O(alerts). */
    private fun show(before: AlertBoard, now: AlertState) {
        val board = now.board
        val groups = board.groups
        (before.alerts.keys - board.alerts.keys).forEach(tray::takeAway)
        board.alerts.filter { (ref, alert) -> before.alerts[ref] != alert }
            .forEach { (ref, alert) -> tray.show(alert, rings = ref in now.loud) }
        changed(before.groups, groups).forEach { id -> tray.group(id, groups[id].orEmpty()) }
        changed(before.summaries, board.summaries).forEach { id -> tray.summary(id, board.summaries[id]) }
    }

    private fun <V> changed(before: Map<Long, V>, now: Map<Long, V>): Set<Long> =
        (before.keys + now.keys).filter { before[it] != now[it] }.toSet()
}
