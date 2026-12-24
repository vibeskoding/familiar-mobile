package com.vibeskoding.familiar.app.feature

import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.session.SessionRef

/** Every place the app can show. One feature owns each; the shell decides in which pane it is drawn. */
sealed interface Destination {
    /** A place that belongs to one session. */
    sealed interface InSession : Destination {
        val session: SessionRef
    }

    /** The one session list, home on a phone and the sidebar on a wide window. */
    data object Sessions : Destination

    /** Search over the text of every conversation (US-117). */
    data object Search : Destination

    data object NewSession : Destination

    /** One project: the real path of its [folder] on the computer, its sessions and its files (US-044.4). */
    data class Project(val computerId: Long, val folder: String) : Destination

    /** The conversation of [session]. */
    data class Chat(override val session: SessionRef) : InSession

    /** The agents of [session]. */
    data class Agents(override val session: SessionRef) : InSession

    data class Terminal(override val session: SessionRef) : InSession

    /** The command line's own view of every agent on a computer, in the terminal (US-041.8). */
    data class AgentTerminal(val computerId: Long) : Destination

    /**
     * A terminal in [folder], an absolute path on the computer, for a start that no session can show yet: the command
     * line first asks whether the folder is trusted (US-043.1).
     */
    data class FolderTerminal(val computerId: Long, val folder: String) : Destination

    /** Files of the project of [session], opened at [path] or at the project folder. */
    data class Files(override val session: SessionRef, val path: String? = null) : InSession

    /** One file, at [line] when the link named one. */
    data class FileView(override val session: SessionRef, val path: String, val line: Int? = null) : InSession

    data class Changes(override val session: SessionRef) : InSession

    /** The full card of one request. */
    data class Decision(val id: String) : Destination

    data object ApprovalHistory : Destination

    data object Computers : Destination

    data object AddComputer : Destination

    data class ComputerDetails(val computerId: Long) : Destination

    /** The approval cards of a computer: consent, state, reinstall and removal (US-013 to US-015). */
    data class ComputerCards(val computerId: Long) : Destination

    data object Settings : Destination

    data object About : Destination

    /** The report of a problem to the makers of the app (US-108); [code] names the problem it starts from. */
    data class Report(val code: ProblemCode? = null) : Destination
}

/** Moves between places. The shell implements it; a screen gets plain callbacks from its feature's wiring. */
interface Navigator {
    fun open(destination: Destination)

    fun back()

    /**
     * The session [former] goes on as [next], as after `/clear` (US-191.5): its places follow it, and one session is
     * never open in two places. The shell does it; a navigator that keeps no places has nothing to do.
     */
    fun sessionBecame(former: SessionRef, next: SessionRef) = Unit
}
