package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionStatus
import com.vibeskoding.familiar.core.session.needsPerson
import com.vibeskoding.familiar.core.session.statusOf
import com.vibeskoding.familiar.core.settings.BackgroundConnection
import kotlin.time.Duration.Companion.hours

/** How many sessions of a computer run ([working]) and how many wait for the person ([waiting]). */
public data class ActiveSessions(public val working: Int = 0, public val waiting: Int = 0) {
    internal val any: Boolean get() = working + waiting > 0
}

/** Which connections stay open now. */
public sealed interface KeptConnections {
    /** The app is on screen: nothing is let go. */
    public data object All : KeptConnections

    /** The app is in the background: only these computers, by id, with what their sessions do. */
    public data class Only(public val computers: Map<Long, ActiveSessions>) : KeptConnections
}

/** Everything the background rule of US-057 depends on, at one moment. */
internal data class BackgroundSituation(
    val onScreen: Boolean,
    val policy: BackgroundConnection,
    val states: Map<Long, ConnectionState>,
    val sessions: Map<Long, ActiveSessions>,
    val orders: Orders,
) {
    /** The computers worth a connection: those that dial or are connected, and every one while it is brought back. */
    val wanted: Map<Long, ConnectionState>
        get() = if (orders.resume) states else states.filterValues { it.isWanted() }

    /** Every computer of a resume has been called: none of them still stands where a new process left it. */
    val isResumed: Boolean
        get() = orders.resume && states.isNotEmpty() &&
            states.values.none { it == ConnectionState.Idle || it == ConnectionState.Suspended }
}

/** What the person or the system asked of the rule. */
internal data class Orders(val ended: Boolean = false, val resume: Boolean = false)

/** Why a computer is worth a connection in the background, and since when (the caller's clock). */
internal data class Hold(val reason: Reason, val active: ActiveSessions, val sinceMs: Long) {
    enum class Reason {
        /** A session works or waits, and the computer says so now. */
        Active,

        /** A session worked or waited when the computer was last heard. */
        OutOfReach,

        /** No session works or waits: the last one has finished, or there was none when the app left the screen. */
        Quiet,
    }

    /** From this moment the connection is not worth its battery any more; null while that is not in sight. */
    val untilMs: Long?
        get() = when (reason) {
            Reason.Active -> null
            Reason.OutOfReach -> sinceMs + OUT_OF_REACH_LIMIT.inWholeMilliseconds
            Reason.Quiet -> sinceMs + BackgroundConnection.LINGER.inWholeMilliseconds
        }
}

/** A computer that was switched off while a session worked would otherwise be called every minute for days. */
internal val OUT_OF_REACH_LIMIT = 1.hours

/** The active sessions of every computer that has one. O(sessions). */
internal fun activeByComputer(entries: List<SessionEntry>): Map<Long, ActiveSessions> =
    entries.groupBy { it.ref.computerId }
        .mapValues { (_, all) ->
            ActiveSessions(
                working = all.count { statusOf(it.row) == SessionStatus.Working },
                waiting = all.count { needsPerson(it.row) },
            )
        }
        .filterValues { it.any }

/**
 * The holds after [situation] arrived at [nowMs]. They start when the app leaves the screen, so that a short look at
 * another app never costs a connection. O(computers).
 */
internal fun holdsAfter(before: Map<Long, Hold>, situation: BackgroundSituation, nowMs: Long): Map<Long, Hold> {
    if (situation.onScreen) return emptyMap()
    return situation.wanted.mapValues { (id, state) ->
        val active = situation.sessions[id] ?: ActiveSessions()
        val reason = when {
            !active.any -> Hold.Reason.Quiet
            state is ConnectionState.Online -> Hold.Reason.Active
            else -> Hold.Reason.OutOfReach
        }
        val since = before[id]?.takeIf { it.reason == reason }?.sinceMs ?: nowMs
        Hold(reason, active, since)
    }
}

/** What stays open at [nowMs]. O(computers). */
internal fun keptAt(situation: BackgroundSituation, holds: Map<Long, Hold>, nowMs: Long): KeptConnections = when {
    situation.onScreen -> KeptConnections.All

    situation.orders.ended -> KeptConnections.Only(emptyMap())

    else -> when (situation.policy) {
        BackgroundConnection.OnlyWhileOpen -> KeptConnections.Only(emptyMap())

        BackgroundConnection.Always -> KeptConnections.Only(
            situation.wanted.mapValues { (id, _) ->
                situation.sessions[id] ?: ActiveSessions()
            },
        )

        BackgroundConnection.WhileWorking -> KeptConnections.Only(
            holds.filterValues { hold -> hold.untilMs.let { it == null || nowMs < it } }.mapValues { it.value.active },
        )
    }
}
