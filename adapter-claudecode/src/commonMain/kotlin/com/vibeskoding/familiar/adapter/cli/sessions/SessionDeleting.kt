package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.project.isAbsolutePath
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.isHeldElsewhere
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.SessionChange

private typealias Deleted = Outcome<Unit, ChangeError>

/**
 * Deletes one session (US-142): it ends the background jobs the question named, plans again and moves what is there
 * into the trash. A session that an editor or a terminal runs, one that started to run after the question, or a plan
 * with more in it than the person saw, moves nothing.
 *
 * The command's own removal of a job is never used: it erases the job's folder for good, and moving that folder away
 * already takes the job off the computer's list.
 */
internal class SessionDeleting(private val link: HostLink, private val jobs: SessionJobs, private val row: SessionRow) {
    private val sessionId = row.sessionId.orEmpty()

    suspend fun delete(change: SessionChange.Delete): Deleted = jobs.rows().flatMap { before ->
        val folder = row.cwd?.takeIf(::isAbsolutePath)
        when {
            before.any(::isElsewhere) -> Outcome.Failure(ChangeError.HeldElsewhere)

            before.any { startedSince(it, change.confirmed) } -> Outcome.Failure(ChangeError.Busy)

            // Asked before anything is stopped: a delete that cannot happen must not end the work of the session.
            folder == null -> Outcome.Failure(ChangeError.Host(HostError.Rejected("no folder")))

            !CliSessionTrash.canWriteDown(change.confirmed, sessionId, folder, change.title) ->
                Outcome.Failure(ChangeError.Refused("the name and the folder are too long to write down"))

            else -> jobs.stop(before).flatMap { afterStop(before, change, folder) }
        }
    }

    private fun isElsewhere(row: SessionRow): Boolean = isHeldElsewhere(row) || (row.hasProcess && !row.isJob)

    private fun startedSince(row: SessionRow, confirmed: DeletePlan): Boolean =
        row.isJob && row.hasProcess && row.id !in confirmed.running

    private suspend fun afterStop(before: List<SessionRow>, change: SessionChange.Delete, folder: String): Deleted {
        val known = before.mapNotNullTo(mutableSetOf()) { it.id }
        return jobs.rows().flatMap { now ->
            when {
                now.any(SessionRow::hasProcess) -> Outcome.Failure(ChangeError.NotStopped)
                now.any { it.isJob && it.id !in known } -> Outcome.Failure(ChangeError.PlanGrew)
                else -> move(change, folder)
            }
        }
    }

    private suspend fun move(change: SessionChange.Delete, folder: String): Deleted =
        CliSessionTrash.plan(link, row).flatMap { plan ->
            if (plan.grewFrom(change.confirmed)) {
                Outcome.Failure(ChangeError.PlanGrew)
            } else {
                moveWhenIdle(plan, folder, change.title)
            }
        }

    /**
     * Asked right before the files move: a process that started meanwhile would write to them, and so would the job of
     * another session whose folder is in the plan.
     */
    private suspend fun moveWhenIdle(plan: DeletePlan, folder: String, title: String): Deleted =
        jobs.allRows().flatMap { all ->
            val planned = plan.items.mapTo(mutableSetOf()) { it.item.path }
            val running = all.filter(SessionRow::hasProcess)
            when {
                running.any(jobs::isOfSession) -> Outcome.Failure(ChangeError.NotStopped)
                running.any { "jobs/${it.id}" in planned } -> Outcome.Failure(ChangeError.Busy)
                else -> CliSessionTrash.move(link, plan, sessionId, folder, title)
            }
        }
}
