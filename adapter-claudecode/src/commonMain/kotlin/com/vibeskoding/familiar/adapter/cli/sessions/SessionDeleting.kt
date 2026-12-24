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
 * Deletes one session (US-142): it ends the background jobs, takes them off the computer's list where that deletes no
 * worktree, plans again and moves what is there into the trash. A session that an editor or a terminal runs, or a plan
 * with more in it than the person saw, moves nothing.
 */
internal class SessionDeleting(private val link: HostLink, private val jobs: SessionJobs, private val row: SessionRow) {
    suspend fun delete(change: SessionChange.Delete): Deleted = jobs.rows().flatMap { before ->
        if (before.any(::isElsewhere)) {
            Outcome.Failure(ChangeError.HeldElsewhere)
        } else {
            jobs.stop(before).flatMap { afterStop(before, change) }
        }
    }

    private fun isElsewhere(row: SessionRow): Boolean = isHeldElsewhere(row) || (row.hasProcess && !row.isJob)

    private suspend fun afterStop(before: List<SessionRow>, change: SessionChange.Delete): Deleted {
        val known = before.mapNotNullTo(mutableSetOf()) { it.id }
        return jobs.rows().flatMap { now ->
            when {
                now.any(SessionRow::hasProcess) -> Outcome.Failure(ChangeError.NotStopped)

                now.any { it.isJob && it.id !in known } -> Outcome.Failure(ChangeError.PlanGrew)

                else -> {
                    unlist(now)
                    move(change)
                }
            }
        }
    }

    /** The command also deletes a job's own worktree, so only a job without one is taken off the list by it. */
    private suspend fun unlist(rows: List<SessionRow>) {
        rows.filter { it.isJob && recordOf(link, it.id.orEmpty())?.sharesFolder == true }
            .forEach { jobs.run(JobCommand.Remove, it.id.orEmpty()) }
    }

    private suspend fun move(change: SessionChange.Delete): Deleted = CliSessionTrash.plan(link, row).flatMap { plan ->
        val folder = row.cwd?.takeIf(::isAbsolutePath)
        when {
            plan.grewFrom(change.confirmed) -> Outcome.Failure(ChangeError.PlanGrew)
            folder == null -> Outcome.Failure(ChangeError.Host(HostError.Rejected("no folder")))
            else -> moveWhenIdle(plan, folder, change.title)
        }
    }

    /** Asked right before the files move: a process that started meanwhile would write to them. */
    private suspend fun moveWhenIdle(plan: DeletePlan, folder: String, title: String): Deleted =
        jobs.rows().flatMap { now ->
            if (now.any(SessionRow::hasProcess)) {
                Outcome.Failure(ChangeError.NotStopped)
            } else {
                CliSessionTrash.move(link, plan, row.sessionId.orEmpty(), folder, title)
            }
        }
}
