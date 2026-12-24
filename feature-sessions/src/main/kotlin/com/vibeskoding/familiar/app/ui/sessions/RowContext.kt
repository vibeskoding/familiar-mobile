package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.sessions.SessionListUi
import com.vibeskoding.familiar.core.organise.SessionSearch
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.project.tidyPath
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
    /** The computers without background sessions, where no session can be continued. */
    val withoutBackground: Set<Long> = emptySet(),
    /** The sessions that the computer is changing now. */
    val changing: Set<SessionRef> = emptySet(),
    /** The current project folder of each computer. */
    val projects: Map<Long, String> = emptyMap(),
    /** The short names the person gave to projects. */
    val aliases: Map<ProjectRef, String> = emptyMap(),
    /** Finds the parts of a name to mark; null while nobody searches. */
    val search: SessionSearch? = null,
) {
    /** What a folder is called on screen: its short name, else its own; null without a folder. */
    fun nameOf(computerId: Long, folder: String?): String? =
        aliases[ProjectRef(computerId, tidyPath(folder.orEmpty()))] ?: folderOf(folder)

    /** True when [folder] is the one of [project]. */
    fun isIn(folder: String?, project: ProjectRef): Boolean = tidyPath(folder.orEmpty()) == tidyPath(project.folder)
}

internal fun contextOf(ui: SessionListUi): RowContext = RowContext(
    nowMillis = ui.nowMillis,
    showsComputer = ui.computerCount > 1,
    offline = ui.notices.mapTo(mutableSetOf()) { it.computerId },
    withoutBackground = ui.background.mapTo(mutableSetOf()) { it.computerId },
    changing = ui.changing,
    projects = ui.controls.projects,
    aliases = ui.controls.aliases,
    search = ui.search,
)
