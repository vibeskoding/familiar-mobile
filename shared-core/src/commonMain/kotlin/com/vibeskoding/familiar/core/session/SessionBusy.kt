package com.vibeskoding.familiar.core.session

/**
 * True while the process of [row] works or waits for an answer, so that ending it would lose something. A process that
 * says it is idle is not busy, whatever the record of its job says. O(1).
 */
public fun isBusy(row: SessionRow): Boolean = row.hasProcess && when (row.status) {
    STATUS_BUSY, STATUS_WAITING -> true
    null -> !row.waitingFor.isNullOrEmpty() || stateOf(row) == SessionState.Working
    else -> !row.waitingFor.isNullOrEmpty()
}

/** True when a program on the computer that Familiar did not start runs the session: an editor or a terminal. */
public fun isHeldElsewhere(row: SessionRow): Boolean =
    row.inPanel || row.inOtherWindow || (row.hasProcess && row.kind != SessionRow.KIND_BACKGROUND)
