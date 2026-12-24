package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink

/** What a person can do to a session from outside its conversation. The conversation is kept by every one of them. */
public sealed interface SessionChange {
    /** Gives it a [name] of any length; invisible characters are left out. */
    public data class Rename(val name: String) : SessionChange

    /** Ends its background process. */
    public data object Stop : SessionChange

    /** Ends its background process and starts it again under the same id. */
    public data object Restart : SessionChange

    /**
     * Takes its background jobs off the computer's list, which erases their folders for good. [confirmedFiles] is how
     * many scratch files in them the person agreed to lose; with more than that nothing is removed.
     */
    public data class Dismiss(val confirmedFiles: Int = 0) : SessionChange

    /** Goes on in [folder], an absolute path; an idle process of the session is ended first. */
    public data class Move(val folder: String) : SessionChange

    /**
     * Moves the files of the session to the trash of the computer, after its background jobs ended. [confirmed] is what
     * the person saw; when there is more to move by then, or another job runs, nothing is moved.
     */
    public data class Delete(val confirmed: DeletePlan, val title: String) : SessionChange
}

/** Why a [SessionChange] did not happen. */
public sealed interface ChangeError {
    /** The name has no visible character. */
    public data object NoName : ChangeError

    /** Another program on the computer, such as an editor or a terminal, runs the session. */
    public data object HeldElsewhere : ChangeError

    /** The session works or waits for an answer; the change would end that. */
    public data object Busy : ChangeError

    /** Another change of the same session is not finished yet. */
    public data object InProgress : ChangeError

    /** The session has no background process, so there is nothing to stop or to start again. */
    public data object NotRunning : ChangeError

    /** Taking the job off the list would delete a worktree of its own, or it cannot be told that it has none. */
    public data object OwnWorktree : ChangeError

    /** Removing the jobs would erase [count] scratch files, more than the person agreed to. */
    public data class ScratchFiles(val count: Int) : ChangeError

    /** The folder of the session, or the one it should move to, does not exist. */
    public data object FolderGone : ChangeError

    /** The process did not end in time, so nothing else was done. */
    public data object NotStopped : ChangeError

    /** The session moved, and its own screen now asks the person something, such as whether to trust the folder. */
    public data object AsksFirst : ChangeError

    /** The command ran, but the computer's list does not show the change; it may still come. */
    public data object NotSeen : ChangeError

    /** There is nothing of the session to move. */
    public data object NothingToDelete : ChangeError

    /** More files or a new job appeared while the session was stopped, so nothing was deleted. */
    public data object PlanGrew : ChangeError

    /** A file or folder on the way leads outside the config folder of the CLI, so nothing was touched. */
    public data object Outside : ChangeError

    /** A session with this id exists again, or a file is where one should go back to. */
    public data object InTheWay : ChangeError

    /** The trash folder has no readable manifest, or lacks a file the manifest names. */
    public data object TrashDamaged : ChangeError

    /**
     * A file could not be moved; [putBack] says whether everything moved before it is in its place again. When it is
     * not, the rest lies in the trash folder [folder].
     */
    public data class NotMoved(val path: String, val putBack: Boolean, val folder: String = "") : ChangeError

    /** The command refused, in these words. */
    public data class Refused(val message: String) : ChangeError

    /** The computer could not be used. */
    public data class Host(val cause: HostError) : ChangeError
}

/** Changes sessions on a computer; the agent adapter implements it. */
public fun interface SessionChanger {
    /** Does [change] to the session of [row]. The caller makes sure that a session has one change at a time. */
    public suspend fun change(link: HostLink, row: SessionRow, change: SessionChange): Outcome<Unit, ChangeError>
}
