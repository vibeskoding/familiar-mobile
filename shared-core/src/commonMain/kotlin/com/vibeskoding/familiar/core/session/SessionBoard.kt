package com.vibeskoding.familiar.core.session

/** What a row of the list says about its session: the states of [SessionState], and a session open on the computer. */
public enum class SessionActivity {
    NeedsYou,
    Working,

    /** A process of the session runs in a terminal or an editor on the computer, and it is not busy. */
    OpenOnComputer,
    Done,
    Stopped,
    Saved,
    Interrupted,
    Rewound,
}

/** The sections of the list, in the order they are shown (US-017.3). */
public enum class SessionSection { NeedsYou, Working, Recent }

/**
 * What [row] is doing. A background session is what [stateOf] says. For a session the host does not run itself,
 * [stateOf] knows only how the last turn on the disk ended, so a row that names a live process is read by its activity.
 * O(1).
 */
public fun activityOf(row: SessionRow): SessionActivity {
    val state = stateOf(row)
    val isLive = row.kind != SessionRow.KIND_BACKGROUND && row.hasProcess
    return if (isLive && state != SessionState.Panel) liveActivityOf(row) else activityOf(state)
}

private fun activityOf(state: SessionState): SessionActivity = when (state) {
    SessionState.Panel -> SessionActivity.OpenOnComputer
    SessionState.Waiting -> SessionActivity.NeedsYou
    SessionState.Working -> SessionActivity.Working
    SessionState.Done -> SessionActivity.Done
    SessionState.Stopped -> SessionActivity.Stopped
    SessionState.Interrupted -> SessionActivity.Interrupted
    SessionState.Rewound -> SessionActivity.Rewound
    SessionState.Saved -> SessionActivity.Saved
}

private fun liveActivityOf(row: SessionRow): SessionActivity = when {
    row.status == STATUS_WAITING || !row.waitingFor.isNullOrEmpty() -> SessionActivity.NeedsYou
    row.status == STATUS_BUSY -> SessionActivity.Working
    else -> SessionActivity.OpenOnComputer
}

internal fun sectionOf(activity: SessionActivity): SessionSection = when (activity) {
    SessionActivity.NeedsYou -> SessionSection.NeedsYou

    SessionActivity.Working -> SessionSection.Working

    SessionActivity.OpenOnComputer, SessionActivity.Done, SessionActivity.Stopped, SessionActivity.Saved,
    SessionActivity.Interrupted, SessionActivity.Rewound,
    -> SessionSection.Recent
}

/** Oldest first where the user is waited for; newest first elsewhere. A row without a time comes last. */
internal fun orderOf(section: SessionSection): Comparator<SessionRow> = when (section) {
    SessionSection.NeedsYou -> compareBy { it.lastActiveAt ?: Long.MAX_VALUE }
    SessionSection.Working, SessionSection.Recent -> compareByDescending { it.lastActiveAt ?: Long.MIN_VALUE }
}
