package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.ArgvError
import com.vibeskoding.familiar.adapter.cli.moveArgs
import com.vibeskoding.familiar.adapter.cli.renameArgs
import com.vibeskoding.familiar.core.model.isSessionUuid
import com.vibeskoding.familiar.core.project.isAbsolutePath
import com.vibeskoding.familiar.core.project.tidyPath
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionActivity
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.activityOf
import com.vibeskoding.familiar.core.session.isBusy
import com.vibeskoding.familiar.core.session.isHeldElsewhere
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.SessionChange
import com.vibeskoding.familiar.host.session.SessionChanger

private typealias Changed = Outcome<Unit, ChangeError>

private val DONE: Changed = Outcome.Success(Unit)

/**
 * Changes sessions with the user's own command: `stop`, `respawn` and `rm` for a job, and `/rename` and `/cd` as the
 * next prompt of a session continued in the background. Every change starts with a fresh list.
 */
public object CliSessionChanger : SessionChanger {
    override suspend fun change(link: HostLink, row: SessionRow, change: SessionChange): Changed {
        val id = row.sessionId
        if (id == null || !isSessionUuid(id)) {
            return Outcome.Failure(ChangeError.Host(HostError.Rejected("not a session id")))
        }
        val jobs = SessionJobs(link, id)
        return when (change) {
            SessionChange.Stop -> stop(jobs)
            SessionChange.Restart -> restart(jobs)
            SessionChange.Dismiss -> dismiss(jobs)
            is SessionChange.Rename -> SessionTelling(link, jobs, row).rename(change.name)
            is SessionChange.Move -> SessionTelling(link, jobs, row).move(change.folder)
            is SessionChange.Delete -> SessionDeleting(link, jobs, row).delete(change)
        }
    }

    private suspend fun stop(jobs: SessionJobs): Changed = jobs.rows().flatMap { rows ->
        if (rows.any { it.isJob && it.hasProcess }) jobs.stop(rows) else Outcome.Failure(ChangeError.NotRunning)
    }

    private suspend fun restart(jobs: SessionJobs): Changed = jobs.rows().flatMap { rows ->
        val job = rows.firstOrNull { it.isJob && it.hasProcess }
        if (job == null) Outcome.Failure(ChangeError.NotRunning) else jobs.run(JobCommand.Restart, job.id.orEmpty())
    }

    /** A session that has no job on the list any more is dismissed already. */
    private suspend fun dismiss(jobs: SessionJobs): Changed = jobs.rows().flatMap { rows ->
        val own = rows.filter { it.isJob }
        when {
            own.any(::isBusy) -> Outcome.Failure(ChangeError.Busy)

            // Asked before anything ends: a session that stays on the list keeps its process too.
            !jobs.canRemove(own) -> Outcome.Failure(ChangeError.OwnWorktree)

            else -> jobs.stop(own).flatMap { jobs.remove(own) }
        }
    }
}

/**
 * Sends a session one command of the program itself, which costs no answer of the model: the conversation is
 * continued in the background with it, and a saved conversation is a saved one again afterwards. A process of the
 * session is ended before, because continuing a session that runs would start a copy (DEC-196).
 */
private class SessionTelling(private val link: HostLink, private val jobs: SessionJobs, private val row: SessionRow) {
    suspend fun rename(name: String): Changed = renameArgs(row.sessionId, name)
        .mapError(::errorOf)
        .flatMap { arguments -> tell(arguments) { cleanName(it.name) == cleanName(name) } }

    suspend fun move(folder: String): Changed = realFolderOf(folder).flatMap { real ->
        val places = setOf(tidyPath(folder), tidyPath(real))
        if (tidyPath(row.cwd.orEmpty()) in places) {
            DONE
        } else {
            moveArgs(row.sessionId, folder).mapError(::errorOf)
                .flatMap { arguments -> tell(arguments) { tidyPath(it.cwd.orEmpty()) in places } }
        }
    }

    private suspend fun realFolderOf(folder: String): Outcome<String, ChangeError> {
        val script = realFolderScript(folder)
        return when {
            !isAbsolutePath(folder) -> Outcome.Failure(ChangeError.FolderGone)

            script == null || folder.any(Char::isISOControl) ->
                Outcome.Failure(ChangeError.Refused("the folder holds a character no command can take"))

            else -> link.run(script, READ_TIMEOUT).mapError { ChangeError.Host(it) }.flatMap { output ->
                linesOf(output)[LaunchMark.FOLDER]?.firstOrNull()?.let { Outcome.Success(it) }
                    ?: Outcome.Failure(ChangeError.FolderGone)
            }
        }
    }

    private suspend fun tell(arguments: List<String>, isDone: (SessionRow) -> Boolean): Changed =
        jobs.allRows().flatMap { all ->
            val before = all.filter(jobs::isOfSession)
            when {
                before.any(::isHeldElsewhere) -> Outcome.Failure(ChangeError.HeldElsewhere)
                before.any(::isBusy) -> Outcome.Failure(ChangeError.Busy)
                else -> jobs.stop(before).flatMap { launch(arguments, all) }.flatMap { settle(before, isDone) }
            }
        }

    private suspend fun launch(arguments: List<String>, all: List<SessionRow>): Changed {
        val script = startScript(row.cwd.orEmpty(), arguments)
            ?: return Outcome.Failure(ChangeError.Refused("the text holds a character no command can take"))
        val check = CopyCheck(link, row.sessionId.orEmpty(), all.mapTo(mutableSetOf()) { it.id })
        return link.run(script, LAUNCH_TIMEOUT).mapError { ChangeError.Host(it) }
            .flatMap(::acceptedOutput)
            .flatMap { lines ->
                if (check.after(lines) == Continued.Same) DONE else Outcome.Failure(ChangeError.NotSeen)
            }
    }

    /**
     * Waits for the change and cleans up behind it: the job that this launch made for a saved conversation, or the
     * older jobs of one that had some. A job that asks the person something is never touched.
     */
    private suspend fun settle(before: List<SessionRow>, isDone: (SessionRow) -> Boolean): Changed {
        val told = jobs.awaitRow(isDone)
        if (told != null && activityOf(told) == SessionActivity.NeedsYou) return Outcome.Failure(ChangeError.AsksFirst)
        val known = before.filter { it.isJob }
        if (known.isEmpty()) {
            jobs.rows().flatMap { now ->
                val made = now.filter { it.isJob && mayEnd(it, isTold = told != null) }
                // Its work is done, so it ends even when it has to stay on the list.
                jobs.stop(made).flatMap { jobs.remove(made) }
            }
        } else if (told != null) {
            jobs.remove(known.filter { it.id != told.id })
        }
        return if (told == null) Outcome.Failure(ChangeError.NotSeen) else DONE
    }

    /** A job that did what it was told has nothing left to do; one that did not may be busy with something else. */
    private fun mayEnd(job: SessionRow, isTold: Boolean): Boolean =
        activityOf(job) != SessionActivity.NeedsYou && (isTold || !isBusy(job))
}

private fun errorOf(error: ArgvError): ChangeError = when (error) {
    ArgvError.EmptyName -> ChangeError.NoName
    ArgvError.InvalidSessionId -> ChangeError.Host(HostError.Rejected("not a session id"))
}
