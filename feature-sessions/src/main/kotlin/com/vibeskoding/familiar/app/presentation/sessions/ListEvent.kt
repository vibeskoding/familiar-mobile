package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.organise.ListView
import com.vibeskoding.familiar.core.organise.SessionGroup
import com.vibeskoding.familiar.core.project.ProjectRef
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.TrashEntry

/** What a person does to the list and to the sessions on it. */
sealed interface ListEvent {
    /** Something that only the phone knows; it works without a connection and at once. */
    sealed interface OnPhone : ListEvent

    /** Something the computer has to do. */
    sealed interface OnComputer : ListEvent

    /** Deleting into the trash of a computer and coming back from it (US-142, US-149). */
    sealed interface OnTrash : ListEvent

    /** Asks what deleting [sessions] would move; nothing is deleted before [ConfirmDelete]. */
    data class AskDelete(val sessions: List<SessionEntry>) : OnTrash

    data object ConfirmDelete : OnTrash

    data object DropDelete : OnTrash

    /** Shows the deleted sessions of [computers]; those in [offline] cannot be read. */
    data class OpenTrash(val computers: List<Long>, val offline: Set<Long>) : OnTrash

    data object CloseTrash : OnTrash

    data class Restore(val computerId: Long, val entry: TrashEntry) : OnTrash

    /** Looking at what a background session printed last (US-097.3). */
    sealed interface OnOutput : ListEvent

    data class ShowOutput(val session: SessionEntry) : OnOutput

    data object CloseOutput : OnOutput

    /** The answer to the question before a dismiss that erases scratch files. */
    sealed interface OnDismiss : ListEvent

    data object ConfirmDismiss : OnDismiss

    data object DropDismiss : OnDismiss

    data class Show(val view: ListView) : OnPhone

    /** Finds [query] in the names; null closes the search. */
    data class Search(val query: String?) : OnPhone

    /** Shows the sessions of one computer, or of all for null. */
    data class OnlyComputer(val computerId: Long?) : OnPhone

    data class Archive(val sessions: List<SessionRef>) : OnPhone

    data class Unarchive(val sessions: List<SessionRef>) : OnPhone

    /** Puts [sessions] into a group, or into none for null. */
    data class Assign(val sessions: List<SessionRef>, val groupId: String?) : OnPhone

    /** Makes a group and puts [sessions] into it. */
    data class NewGroup(val name: String, val sessions: List<SessionRef> = emptyList()) : OnPhone

    data class RenameGroup(val group: SessionGroup, val name: String) : OnPhone

    data class DeleteGroup(val group: SessionGroup) : OnPhone

    data class RestoreGroup(val group: SessionGroup, val members: List<SessionRef>) : OnPhone

    /** Makes [project] the current one of its computer. */
    data class ChooseProject(val project: ProjectRef) : OnPhone

    data class PinProject(val project: ProjectRef) : OnPhone

    data class UnpinProject(val project: ProjectRef) : OnPhone

    /** Calls [project] by a short name; an empty one gives it back its own. */
    data class NameProject(val project: ProjectRef, val name: String) : OnPhone

    /** Takes [session] off the background list when its time to be taken back is over (US-097.1). */
    data class Dismiss(val session: SessionEntry) : OnPhone

    /** Takes back the removal of [sessions]. */
    data class TakeBack(val sessions: List<SessionRef>) : OnPhone

    /** The person is fine without background sessions on the computer; the list explains it no more. */
    data class KeepBackgroundOff(val computerId: Long) : OnPhone

    /** The person wants the explanation back. */
    data class ExplainBackground(val computerId: Long) : OnPhone

    data class Rename(val session: SessionEntry, val name: String) : OnComputer

    /** Ends the processes of [sessions]; their conversations stay. */
    data class Stop(val sessions: List<SessionEntry>) : OnComputer

    data class Restart(val session: SessionEntry) : OnComputer

    data class Move(val session: SessionEntry, val folder: String) : OnComputer
}

/** What came of a [ListEvent], when the list itself does not show it. */
sealed interface ListNews {
    data class Archived(val sessions: List<SessionRef>) : ListNews

    data class GroupDeleted(val group: SessionGroup, val members: List<SessionRef>) : ListNews

    /** [hidden] invisible characters were left out of the name. */
    data class Renamed(val hidden: Int) : ListNews

    /** [stopped] sessions ended, and [failed] did not. */
    data class Stopped(val stopped: Int, val failed: Int) : ListNews

    data object Restarted : ListNews

    /** The session is off the background list of its computer. */
    data object Dismissed : ListNews

    data class Moved(val folder: String) : ListNews

    /**
     * [deleted] are in the trash; [elsewhere] run in an editor or a terminal and [failed] could not be deleted.
     * [jobsLeft] background jobs of the deleted ones were not moved.
     */
    data class Deleted(val deleted: Int, val elsewhere: Int, val failed: Int, val jobsLeft: Int = 0) : ListNews

    /** The session called [title] is back. */
    data class Restored(val title: String) : ListNews

    /** The session moved, and only its own screen shows what it asks now. */
    data class AsksFirst(val session: SessionRef) : ListNews

    data class Failed(val problem: ChangeProblem) : ListNews
}

/** Why a session was not changed. */
sealed interface ChangeProblem {
    data object NoName : ChangeProblem

    data object HeldElsewhere : ChangeProblem

    data object Busy : ChangeProblem

    data object InProgress : ChangeProblem

    data object NotRunning : ChangeProblem

    data object OwnWorktree : ChangeProblem

    /** Dismissing would erase [count] scratch files, more than the person agreed to. */
    data class ScratchFiles(val count: Int) : ChangeProblem

    data object FolderGone : ChangeProblem

    data object NotStopped : ChangeProblem

    data object NotSeen : ChangeProblem

    data object NoConnection : ChangeProblem

    data object NothingToDelete : ChangeProblem

    data object PlanGrew : ChangeProblem

    data object Outside : ChangeProblem

    data object InTheWay : ChangeProblem

    data object TrashDamaged : ChangeProblem

    /** The file at [path] did not move; [putBack] when everything else is where it was. */
    data class NotMoved(val path: String, val putBack: Boolean, val folder: String) : ChangeProblem

    /** The command on the computer said no, in these words. */
    data class Refused(val message: String) : ChangeProblem
}
