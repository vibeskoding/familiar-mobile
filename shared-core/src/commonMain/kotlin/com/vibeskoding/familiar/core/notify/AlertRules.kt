package com.vibeskoding.familiar.core.notify

import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.SessionStatus
import com.vibeskoding.familiar.core.session.needsPerson
import com.vibeskoding.familiar.core.session.statusOf
import kotlin.time.Duration.Companion.seconds

/** A list of sessions is read every 5 s, so for this long after an answer a row may still say that it waits. */
internal val AFTER_ANSWER = 12.seconds

/** Ends of one session within this time make at most one sound (TE-57). A new wait always sounds. */
internal val COALESCE = 5.seconds

/** What the alerts depend on, at one moment. */
public data class AlertSituation(
    val sessions: List<SessionEntry>,
    /** Open requests, the oldest first. */
    val decisions: List<PendingDecision> = emptyList(),
    /** The sessions the person can see now. */
    val onScreen: Set<SessionRef> = emptySet(),
    /** Every saved computer. */
    val computers: Map<Long, ComputerReach> = emptyMap(),
    /** The setting "Lock-screen details". */
    val lockScreenDetails: Boolean = false,
)

/** A saved computer by the person's own [label], and whether it is reached now. */
public data class ComputerReach(val label: String, val isOnline: Boolean)

/**
 * The last wait of a session that the person was told about: its request, when it had a card, and whether it still
 * lasts. It is kept on the phone, so that a restart of the app does not tell the same wait again (US-054.10).
 */
public data class ToldWait(val decisionId: String?, val isOpen: Boolean)

/**
 * What the rules remember between two situations. [board] is what stands in the shade, [loud] the alerts of it that
 * may make a sound now. Space O(sessions).
 */
@ConsistentCopyVisibility
public data class AlertState internal constructor(
    val board: AlertBoard = AlertBoard(),
    val loud: Set<SessionRef> = emptySet(),
    internal val statuses: Map<SessionRef, SessionStatus> = emptyMap(),
    internal val ended: Map<SessionRef, SessionAlert> = emptyMap(),
    internal val deciding: Set<SessionRef> = emptySet(),
    internal val answeredMs: Map<SessionRef, Long> = emptyMap(),
    internal val soundsMs: Map<SessionRef, Long> = emptyMap(),
    /** The waits that were told, for the next start of the app. */
    val told: Map<SessionRef, ToldWait> = emptyMap(),
    internal val contacts: Map<Long, Contact> = emptyMap(),
) {
    /** When the same situation has to be looked at again, or null. */
    public val nextMs: Long? get() = answeredMs.values.minOrNull()?.plus(AFTER_ANSWER.inWholeMilliseconds)

    /** The person has read the summary of [computerId]. */
    public fun withoutSummary(computerId: Long): AlertState =
        copy(board = board.copy(summaries = board.summaries - computerId))

    public companion object {
        /** Nothing is known yet but the waits an earlier start of the app has [told]. */
        public fun startingWith(told: Map<SessionRef, ToldWait>): AlertState = AlertState(told = told)
    }
}

/**
 * The alerts after [now] was seen at [nowMs] (US-054, US-055, US-058). A request and a waiting row are states: their
 * alert stands exactly as long as they do and nobody looks at the session. An end is an event: only a session that was
 * seen working or waiting before can finish, so a first list never tells old news. O(sessions + requests).
 */
public fun AlertState.after(now: AlertSituation, nowMs: Long): AlertState {
    val rows = now.sessions.associateBy { it.ref }
    val requests = now.decisions.groupBy { it.session }.mapValues { (_, open) -> open.first() }
    val answered = (answeredMs + (deciding - requests.keys).associateWith { nowMs })
        .filter { (ref, at) -> ref !in requests && nowMs - at < AFTER_ANSWER.inWholeMilliseconds }
    val statuses = rows.mapValues { statusOf(it.value.row) }
    val needing = rows.values.filter { waits(it.row) && it.ref !in answered }.associate { it.ref to waitingAlert(it) } +
        requests.mapValues { (ref, request) -> requestAlert(request, rows[ref], now.computers[ref.computerId]) }
    val ended = endedAfter(rows, statuses, now.onScreen)

    val news = ended.filterKeys { it !in this.ended } + needing.filterKeys { startsToWait(it) }
    val contacts = now.computers.mapValues { (id, computer) ->
        contactAfter(contacts[id], computer.isOnline, nowMs).with(news.filterKeys { it.computerId == id })
    }
    val summaries = (board.summaries + newSummaries(contacts, now.computers)).filterKeys { it in contacts }
    val told = summaries.keys.flatMap { (contacts[it] as? Contact.CatchingUp)?.events?.keys.orEmpty() }.toSet()
    val untold = ended - told
    val alerts = (untold + needing).filterKeys { it !in now.onScreen }
        .mapValues { it.value.copy(showsOnLockScreen = now.lockScreenDetails) }
    val loud = alerts.filterValues { alert ->
        if (alert.kind.needsPerson) isNewWait(alert) else isNewEnd(alert, nowMs)
    }
    val open = rows.values.filter { needsPerson(it.row) }.map { it.ref } + requests.keys
    return AlertState(
        board = AlertBoard(alerts, summaries),
        loud = loud.keys,
        statuses = statuses,
        ended = untold,
        deciding = requests.keys,
        answeredMs = answered,
        soundsMs = soundsMs.filterKeys { it in rows } + loud.mapValues { nowMs },
        told = toldAfter(alerts, open.toSet(), now),
        contacts = contacts,
    )
}

/** Whether a wait that is there now was not there before; a session that is new to the phone may wait for days. */
private fun AlertState.startsToWait(session: SessionRef): Boolean =
    statuses[session].let { it != null && it != SessionStatus.NeedsYou }

/** A session that is open in the editor on the computer is in front of the person already (US-017.2). */
private fun waits(row: SessionRow): Boolean = needsPerson(row) && !row.inPanel && !row.inOtherWindow

/** The ends that nobody has seen: the ones before that still hold, and those that [rows] bring. */
private fun AlertState.endedAfter(
    rows: Map<SessionRef, SessionEntry>,
    now: Map<SessionRef, SessionStatus>,
    onScreen: Set<SessionRef>,
): Map<SessionRef, SessionAlert> = rows.values.filter { it.ref !in onScreen }.mapNotNull { entry ->
    val before = statuses[entry.ref]
    val wasActive = before == SessionStatus.Working || before == SessionStatus.NeedsYou
    val kind = endOf(entry.row, now[entry.ref])
    when {
        kind == null -> null
        wasActive -> SessionAlert(entry.ref, kind, entry.computerLabel, nameOf(entry.row))
        else -> ended[entry.ref]?.takeIf { it.kind == kind }
    }
}.associateBy { it.session }

/**
 * Whether [alert] is another wait than the last one that was told. Its request says so; without one on both sides it
 * is the same wait for as long as the session went on waiting, so the card and the plain "waits" are one.
 */
private fun AlertState.isNewWait(alert: SessionAlert): Boolean {
    val last = told[alert.session] ?: return true
    val hasBoth = last.decisionId != null && alert.decisionId != null
    return if (hasBoth) last.decisionId != alert.decisionId else !last.isOpen
}

private fun AlertState.isNewEnd(alert: SessionAlert, nowMs: Long): Boolean =
    board.alerts[alert.session]?.kind != alert.kind &&
        soundsMs[alert.session].let { it == null || nowMs - it >= COALESCE.inWholeMilliseconds }

/**
 * A wait that has an alert is told. One that a list does not show any more has ended, but its request is remembered: a
 * new connection may bring the same one again. What is not known now, such as the lists right after a start, stays.
 */
private fun AlertState.toldAfter(
    alerts: Map<SessionRef, SessionAlert>,
    open: Set<SessionRef>,
    now: AlertSituation,
): Map<SessionRef, ToldWait> {
    val listed = now.sessions.mapTo(mutableSetOf()) { it.ref }
    val before = told.filterKeys { now.computers.isEmpty() || it.computerId in now.computers }
        .mapValues { (ref, wait) -> if (ref in listed) wait.copy(isOpen = ref in open) else wait }
        .filterValues { it.isOpen || it.decisionId != null }
    val shown = alerts.values.filter { it.kind.needsPerson }.associate { alert ->
        alert.session to ToldWait(alert.decisionId ?: before[alert.session]?.decisionId, isOpen = true)
    }
    return before + shown
}
