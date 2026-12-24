package com.vibeskoding.familiar.core.session

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome

/** What a session's icon says with its colour (DEC-165). */
public enum class SessionStatus { Idle, Working, NeedsYou, Done, Stopped, Archived }

/** What a session's icon says with its shape: where its folder lies against the computer's current project. */
public enum class SessionPlace {
    /** The project folder itself. */
    Project,

    /** A folder below it. */
    Inside,

    /** Any other folder, no folder, or no current project. */
    Outside,
}

/** The one icon of a session: 6 statuses, 3 places and the fork mark give 36 cells. */
public data class SessionIcon(val status: SessionStatus, val place: SessionPlace, val forked: Boolean)

/** Whether the person archived the session; a mark the phone keeps, not a field of the row. */
public enum class ArchiveMark { Listed, Archived }

private const val STATE_WORKING = "working"
private const val STATUS_IDLE = "idle"

/**
 * The status of [row]. Being open in a panel is not a status: such a row shows what its process does, else how its last
 * turn ended. A live process that has not said it is idle may still finish its turn, so it is never shown as stopped.
 * O(1).
 */
public fun statusOf(row: SessionRow, mark: ArchiveMark = ArchiveMark.Listed): SessionStatus {
    val state = stateOf(row.copy(inPanel = false, inOtherWindow = false))
    return when {
        mark == ArchiveMark.Archived || state == SessionState.Rewound -> SessionStatus.Archived
        row.kind != SessionRow.KIND_BACKGROUND && row.hasProcess -> liveStatusOf(row, state)
        state == SessionState.Working && !row.saysWorking -> SessionStatus.Idle
        else -> plainStatusOf(state)
    }
}

/** True when the session waits for the person now; the one rule of the list section, the badge and the notice. O(1). */
public fun needsPerson(row: SessionRow): Boolean = statusOf(row) == SessionStatus.NeedsYou

private val SessionRow.saysWorking: Boolean get() = state == STATE_WORKING || status == STATUS_BUSY

private val SessionRow.saysWaiting: Boolean get() = status == STATUS_WAITING || !waitingFor.isNullOrEmpty()

private fun liveStatusOf(row: SessionRow, state: SessionState): SessionStatus = when {
    row.saysWaiting -> SessionStatus.NeedsYou
    row.status == STATUS_BUSY -> SessionStatus.Working
    state == SessionState.Stopped && row.status != STATUS_IDLE -> SessionStatus.Idle
    else -> plainStatusOf(state)
}

private fun plainStatusOf(state: SessionState): SessionStatus = when (state) {
    SessionState.Waiting -> SessionStatus.NeedsYou
    SessionState.Working -> SessionStatus.Working
    SessionState.Done -> SessionStatus.Done
    SessionState.Stopped -> SessionStatus.Stopped
    SessionState.Rewound -> SessionStatus.Archived
    SessionState.Panel, SessionState.Saved, SessionState.Interrupted -> SessionStatus.Idle
}

/** Where [folder] lies against [project]; both are absolute paths of the same computer. O(length of the paths). */
public fun placeOf(folder: String?, project: String?): SessionPlace {
    val at = folder.orEmpty().withoutEndSlash()
    val root = project.orEmpty().withoutEndSlash()
    return when {
        at.isEmpty() || root.isEmpty() -> SessionPlace.Outside
        at == root -> SessionPlace.Project
        at.startsWith(if (root == "/") root else "$root/") -> SessionPlace.Inside
        else -> SessionPlace.Outside
    }
}

private fun String.withoutEndSlash(): String = if (length > 1) trimEnd('/').ifEmpty { "/" } else this

/** The icon of [row] while [project] is the current project of its computer. A continuation is not a fork. O(1). */
public fun iconOf(row: SessionRow, project: String?, mark: ArchiveMark = ArchiveMark.Listed): SessionIcon =
    SessionIcon(statusOf(row, mark), placeOf(row.cwd, project), forked = isForked(row))

private fun isForked(row: SessionRow): Boolean {
    val source = row.forkedFrom?.let { SessionId.parse(it) }
    return source is Outcome.Success && source.value.value != row.sessionId
}
