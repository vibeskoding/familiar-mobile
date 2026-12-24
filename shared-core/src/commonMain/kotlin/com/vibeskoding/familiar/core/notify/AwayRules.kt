package com.vibeskoding.familiar.core.notify

import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.needsPerson
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A shorter gap makes no summary (US-058.1). */
internal val SHORT_GAP = 5.minutes

/** After a gap, how long the changes that the first readings bring count as what happened during it. */
internal val CATCH_UP = 30.seconds

/** How well a computer is followed. */
internal sealed interface Contact {
    data object Live : Contact

    /** Not reached since [sinceMs]; null: never since the app started, so the kept list has an unknown age. */
    data class Lost(val sinceMs: Long?) : Contact

    /** Reached again after a gap; [events] are the changes that it brought until [untilMs]. */
    data class CatchingUp(val untilMs: Long, val events: Map<SessionRef, AlertKind>) : Contact
}

/** The contact after a computer was seen [online] or not at [nowMs]; a short gap leaves nothing behind. */
internal fun contactAfter(before: Contact?, online: Boolean, nowMs: Long): Contact = when (before) {
    null -> if (online) catchUp(nowMs) else Contact.Lost(null)

    is Contact.Lost -> when {
        !online -> before
        before.sinceMs != null && nowMs - before.sinceMs <= SHORT_GAP.inWholeMilliseconds -> Contact.Live
        else -> catchUp(nowMs)
    }

    Contact.Live -> if (online) before else Contact.Lost(nowMs)

    is Contact.CatchingUp -> when {
        !online -> Contact.Lost(nowMs)
        nowMs < before.untilMs -> before
        else -> Contact.Live
    }
}

private fun catchUp(nowMs: Long) = Contact.CatchingUp(nowMs + CATCH_UP.inWholeMilliseconds, emptyMap())

/** Counts [fresh] as what happened during the gap, while it is being caught up on. */
internal fun Contact.with(fresh: Map<SessionRef, SessionAlert>): Contact =
    if (this is Contact.CatchingUp) copy(events = events + fresh.mapValues { it.value.kind }) else this

/** One event is told by its own alert. A summary stands until the person has read it or a later gap has one. */
internal fun AlertState.newSummaries(
    now: Map<Long, Contact>,
    computers: Map<Long, ComputerReach>,
): Map<Long, AwaySummary> = now.mapNotNull { (id, contact) ->
    val events = (contact as? Contact.CatchingUp)?.events.orEmpty()
    val isNew = events.size > 1 && events != (contacts[id] as? Contact.CatchingUp)?.events
    if (isNew) id to summaryOf(computers[id]?.label.orEmpty(), events.values) else null
}.toMap()

private fun summaryOf(computer: String, events: Collection<AlertKind>) = AwaySummary(
    computer = computer,
    finished = events.count { it == AlertKind.Finished },
    stopped = events.count { it == AlertKind.Stopped },
    waiting = events.count { it.needsPerson },
)
