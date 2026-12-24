package com.vibeskoding.familiar.core.notify

import com.vibeskoding.familiar.core.session.SessionRef

/** Why the person is told about a session. */
public enum class AlertKind {
    /** A permission request with a card. */
    Approval,
    Question,
    PlanReview,

    /** The session waits, but there is no card for it: its own dialog is open on the computer. */
    Waiting,
    Finished,

    /** Stopped or failed. */
    Stopped,
    ;

    /** The session cannot go on without the person. */
    public val needsPerson: Boolean get() = this != Finished && this != Stopped
}

/**
 * The one alert of [session]. [computer] is the person's own label; [name] and [detail] were written by the computer
 * and are untrusted: whoever shows them makes hidden characters visible first.
 */
public data class SessionAlert(
    val session: SessionRef,
    val kind: AlertKind,
    val computer: String,
    val name: String? = null,
    val detail: String? = null,
    /** The card to open, and the only thing "Deny" may answer. */
    val decisionId: String? = null,
    /** The person allowed the details on the lock screen (US-054.2). */
    val showsOnLockScreen: Boolean = false,
)

/** What happened on one computer while the phone could not reach it (US-058). */
public data class AwaySummary(val computer: String, val finished: Int = 0, val stopped: Int = 0, val waiting: Int = 0)

/** Everything that stands in the notification shade at one moment. */
public data class AlertBoard(
    val alerts: Map<SessionRef, SessionAlert> = emptyMap(),
    /** By computer. */
    val summaries: Map<Long, AwaySummary> = emptyMap(),
) {
    /** The computers with more than one alert, which Android shows as one group. O(alerts). */
    public val groups: Map<Long, List<SessionAlert>>
        get() = alerts.values.groupBy { it.session.computerId }.filterValues { it.size > 1 }
}
