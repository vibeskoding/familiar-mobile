package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.core.organise.SessionSearch
import com.vibeskoding.familiar.core.session.SessionRef

/** What every row of the list needs to know besides its own session. */
@Immutable
internal data class RowContext(
    /** The time the ages count from. */
    val nowMillis: Long,
    /** Whether a row names its computer. */
    val showsComputer: Boolean,
    /** The computers that cannot be asked for anything now. */
    val offline: Set<Long> = emptySet(),
    /** The sessions that the computer is changing now. */
    val changing: Set<SessionRef> = emptySet(),
    /** The current project folder of each computer. */
    val projects: Map<Long, String> = emptyMap(),
    /** Finds the parts of a name to mark; null while nobody searches. */
    val search: SessionSearch? = null,
)

internal fun contextOf(ui: SessionListUi): RowContext = RowContext(
    nowMillis = ui.nowMillis,
    showsComputer = ui.computerCount > 1,
    offline = ui.notices.mapTo(mutableSetOf()) { it.computerId },
    changing = ui.changing,
    projects = ui.controls.projects,
    search = ui.search,
)
