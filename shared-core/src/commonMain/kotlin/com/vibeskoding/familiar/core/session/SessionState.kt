package com.vibeskoding.familiar.core.session

import com.vibeskoding.familiar.core.session.SessionRow.Companion.KIND_BACKGROUND

/**
 * The eight states of a session row, shared with the VS Code sibling (product rule P7). [key] is the stable wire name
 * the conformance corpus and the stored state use.
 */
public enum class SessionState(public val key: String) {
    /** Open in a chat panel. */
    Panel("panel"),

    /** Needs input from the user. */
    Waiting("waiting"),

    /** Running. */
    Working("working"),

    /** Completed. */
    Done("done"),

    /** Stopped or failed. */
    Stopped("stopped"),

    /** A saved conversation with no marker. */
    Saved("saved"),

    /** Stopped by the user. */
    Interrupted("interrupted"),

    /** The original of a rewound or forked conversation. */
    Rewound("rewound"),
}

private const val STATE_BLOCKED = "blocked"
private const val STATE_WORKING = "working"
private const val STATE_FAILED = "failed"
private const val STATE_STOPPED = "stopped"
private const val STATE_DONE = "done"
internal const val STATUS_WAITING = "waiting"
internal const val STATUS_BUSY = "busy"

/** How a saved conversation ended, by the raw `endState` text; any other text, in any case, is not an end state. */
private val END_STATES: Map<String, SessionState> = mapOf(
    "done" to SessionState.Done,
    "failed" to SessionState.Stopped,
    "waiting" to SessionState.Waiting,
    "interrupted" to SessionState.Interrupted,
)

/**
 * The state of [row]; `null` is a saved conversation. Order of precedence: open in a panel; for a session that is not
 * a background one, rewound, then its end state; for a background one, waiting, working, stopped (raw `failed` and
 * `stopped`), done, and last the process (`working` with one, `stopped` without). A background record of a
 * conversation continued after a compaction ([SessionRow.continued] with a [SessionRow.rewoundTo] and no process) is
 * [SessionState.Rewound] unless it is waiting or working.
 *
 * An unknown `endState` or `state` never fails: it falls to the default of its branch. O(1) time and space.
 */
public fun stateOf(row: SessionRow?): SessionState = when {
    row == null -> SessionState.Saved
    row.inPanel || row.inOtherWindow -> SessionState.Panel
    row.kind != KIND_BACKGROUND -> savedStateOf(row)
    else -> backgroundStateOf(row)
}

private fun savedStateOf(row: SessionRow): SessionState =
    if (row.rewoundTo.isNullOrEmpty()) END_STATES[row.endState] ?: SessionState.Saved else SessionState.Rewound

private fun isWaiting(row: SessionRow): Boolean =
    row.status == STATUS_WAITING || !row.waitingFor.isNullOrEmpty() || row.state == STATE_BLOCKED

private fun isSuperseded(row: SessionRow): Boolean = row.continued && !row.rewoundTo.isNullOrEmpty() && !row.hasProcess

private fun backgroundStateOf(row: SessionRow): SessionState {
    val state = jobStateOf(row)
    val live = state == SessionState.Waiting || state == SessionState.Working
    return if (isSuperseded(row) && !live) SessionState.Rewound else state
}

private fun jobStateOf(row: SessionRow): SessionState = when {
    isWaiting(row) -> SessionState.Waiting
    row.state == STATE_WORKING || row.status == STATUS_BUSY -> SessionState.Working
    row.state == STATE_FAILED || row.state == STATE_STOPPED -> SessionState.Stopped
    row.state == STATE_DONE -> SessionState.Done
    row.hasProcess -> SessionState.Working
    else -> SessionState.Stopped
}
