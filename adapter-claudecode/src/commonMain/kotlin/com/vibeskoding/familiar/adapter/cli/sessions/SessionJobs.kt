package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.adapter.cli.EXIT_COMMAND_NOT_FOUND
import com.vibeskoding.familiar.adapter.cli.asHostError
import com.vibeskoding.familiar.adapter.cli.isJobId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How long the list may take to show what a command did (US-099.2). */
private val SEEN_TIMEOUT: Duration = 20.seconds

private val POLL_PAUSE: Duration = 1.seconds

/** True for a background job that the command can be told about. */
internal val SessionRow.isJob: Boolean get() = kind == SessionRow.KIND_BACKGROUND && isJobId(id)

/** The rows of the session [sessionId] on one computer, read again for every step that depends on them. */
internal class SessionJobs(private val link: HostLink, private val sessionId: String) {
    /** Every row of the computer, read now. */
    suspend fun allRows(): Outcome<List<SessionRow>, ChangeError> =
        CliSessionSource(link).list().mapError { ChangeError.Host(it.asHostError()) }

    suspend fun rows(): Outcome<List<SessionRow>, ChangeError> = allRows().map { all -> all.filter(::isOfSession) }

    fun isOfSession(row: SessionRow): Boolean = row.sessionId == sessionId

    /**
     * The row the list shows for the session, as soon as that one [matches], or null when it does not in time. An older
     * job of the conversation stays on the computer's list and may carry an old name or folder.
     */
    suspend fun awaitShown(matches: (SessionRow) -> Boolean): SessionRow? =
        awaitRows { rows -> shownOf(rows)?.let(matches) == true }?.let(::shownOf)

    private suspend fun awaitRows(matches: (List<SessionRow>) -> Boolean): List<SessionRow>? =
        withTimeoutOrNull(SEEN_TIMEOUT) {
            var found: List<SessionRow>? = null
            while (found == null) {
                found = rows().getOrNull()?.takeIf(matches)
                if (found == null) delay(POLL_PAUSE)
            }
            found
        }

    suspend fun run(command: JobCommand, jobId: String): Outcome<Unit, ChangeError> =
        link.run(jobScript(command, jobId), LAUNCH_TIMEOUT)
            .mapError { ChangeError.Host(it) }
            .flatMap(::acceptedOutput)
            .map { }

    /** Ends every running job of [rows] and waits until the list agrees. */
    suspend fun stop(rows: List<SessionRow>): Outcome<Unit, ChangeError> {
        val running = rows.filter { it.isJob && it.hasProcess }
        running.forEach { job ->
            val stopped = run(JobCommand.Stop, job.id.orEmpty())
            if (stopped is Outcome.Failure) return stopped
        }
        val hasEnded = running.isEmpty() || awaitRows { now -> now.none { it.isJob && it.hasProcess } } != null
        return if (hasEnded) Outcome.Success(Unit) else Outcome.Failure(ChangeError.NotStopped)
    }

    /** True when the record of every job of [jobs] says that removing it deletes no worktree. */
    suspend fun canRemove(jobs: List<SessionRow>): Boolean =
        jobs.filter { it.isJob }.all { recordOf(link, it.id.orEmpty())?.sharesFolder == true }

    /** How many files removing [jobs] would erase from their scratch folders. */
    suspend fun scratchFiles(jobs: List<SessionRow>): Outcome<Int, ChangeError> {
        val ids = jobs.filter { it.isJob }.map { it.id.orEmpty() }
        if (ids.isEmpty()) return Outcome.Success(0)
        return link.run(scratchScript(ids), READ_TIMEOUT)
            .mapError { ChangeError.Host(it) }
            .flatMap { output ->
                linesOf(output)[LaunchMark.SCRATCH]?.firstOrNull()?.toIntOrNull()?.let { Outcome.Success(it) }
                    ?: Outcome.Failure(ChangeError.Refused("the scratch folder of the job cannot be read"))
            }
    }

    /** Fails when removing [jobs] would erase more scratch files than the [confirmed] ones. */
    suspend fun erasesOnly(confirmed: Int, jobs: List<SessionRow>): Outcome<Unit, ChangeError> =
        scratchFiles(jobs).flatMap { found ->
            if (found > confirmed) Outcome.Failure(ChangeError.ScratchFiles(found)) else Outcome.Success(Unit)
        }

    /** Takes [jobs], which have ended, off the list, all of them or none when one may have a worktree. */
    suspend fun remove(jobs: List<SessionRow>): Outcome<Unit, ChangeError> {
        if (!canRemove(jobs)) return Outcome.Failure(ChangeError.OwnWorktree)
        val removed = jobs.filter { it.isJob }.map { run(JobCommand.Remove, it.id.orEmpty()) }
        return removed.firstOrNull { it is Outcome.Failure } ?: Outcome.Success(Unit)
    }
}

/** The lines of a launch script whose command ended well, or why there are none. */
internal fun acceptedOutput(output: ScriptOutput): Outcome<Map<String, List<String>>, ChangeError> {
    val lines = linesOf(output)
    val exit = lines[LaunchMark.EXIT].orEmpty()
    return when {
        output.exitCode == EXIT_COMMAND_NOT_FOUND ->
            Outcome.Failure(ChangeError.Host(HostError.Failed("command not found")))

        LaunchMark.NO_FOLDER in lines -> Outcome.Failure(ChangeError.FolderGone)

        exit.firstOrNull() != "0" -> Outcome.Failure(ChangeError.Refused(reasonIn(exit.getOrNull(1).orEmpty())))

        else -> Outcome.Success(lines)
    }
}
