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

/** One session as the list shows it. [key] identifies the row across refreshes and is unique within a board. */
public data class SessionCard(val key: String, val row: SessionRow, val activity: SessionActivity)

/** The rows of one section, already ordered; a section without rows is not on the board. */
public data class BoardSection(val section: SessionSection, val cards: List<SessionCard>)

/**
 * What [row] is doing. A background session is what [stateOf] says. For a session the host does not run itself,
 * [stateOf] knows only how the saved conversation ended, so a row that names a live process is read by its activity.
 * O(1).
 */
public fun activityOf(row: SessionRow): SessionActivity = when (stateOf(row)) {
    SessionState.Panel -> SessionActivity.OpenOnComputer
    SessionState.Waiting -> SessionActivity.NeedsYou
    SessionState.Working -> SessionActivity.Working
    SessionState.Done -> SessionActivity.Done
    SessionState.Stopped -> SessionActivity.Stopped
    SessionState.Interrupted -> SessionActivity.Interrupted
    SessionState.Rewound -> SessionActivity.Rewound
    SessionState.Saved -> if (row.hasProcess) liveActivityOf(row) else SessionActivity.Saved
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

/**
 * The rows with the key of each: how often the id came before, then the id (the conversation id, else the short id,
 * else the position). The count first keeps the keys unique whatever ids the host sends, which a lazy list needs.
 */
private fun cardsOf(rows: List<SessionRow>): List<SessionCard> {
    val seen = mutableMapOf<String, Int>()
    return rows.mapIndexed { index, row ->
        val id = row.sessionId ?: row.id ?: "row-$index"
        val repeat = seen.getOrElse(id) { 0 }
        seen[id] = repeat + 1
        SessionCard("$repeat:$id", row, activityOf(row))
    }
}

/** Groups and orders the rows of one computer. O(n log n) time and O(n) space for n rows. */
public fun sessionBoard(rows: List<SessionRow>): List<BoardSection> {
    val bySection = cardsOf(rows).groupBy { sectionOf(it.activity) }
    return SessionSection.entries.mapNotNull { section ->
        bySection[section]?.let {
            BoardSection(section, it.sortedWith(compareBy(orderOf(section)) { card -> card.row }))
        }
    }
}
