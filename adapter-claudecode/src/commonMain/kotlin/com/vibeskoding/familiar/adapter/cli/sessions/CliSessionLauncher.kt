package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.adapter.cli.EXIT_COMMAND_NOT_FOUND
import com.vibeskoding.familiar.adapter.cli.attachIdFrom
import com.vibeskoding.familiar.core.model.isSessionUuid
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionLauncher
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Longest wait for the command to start a session: it loads the whole conversation first. */
private val LAUNCH_TIMEOUT: Duration = 60.seconds

/** Longest wait for a small read. */
private val READ_TIMEOUT: Duration = 20.seconds

/** How much of the command's own error text is kept. */
private const val MAX_REASON_CHARS = 200

/** The command names a session's own job after the first characters of the session id. */
private const val OWN_JOB_ID_LENGTH = 8

private typealias Launch = Outcome<Unit, WakeError>

/**
 * Resumes a session with `claude --resume <id> --bg`, run by the user's own command. A fresh list decides first whether
 * it runs already. Afterwards the job that the command names is checked: when it holds another session, the command
 * made a copy, and an empty one that this launch made is removed (DEC-196).
 */
public object CliSessionLauncher : SessionLauncher {
    override suspend fun resume(link: HostLink, row: SessionRow): Launch {
        val id = row.sessionId
        return if (id == null || !isSessionUuid(id)) {
            failed(HostError.Rejected("not a session id"))
        } else {
            CliSessionSource(link).list().mapError(::wakeErrorOf).flatMap { rows ->
                resumeUnlessRunning(link, row, rows)
            }
        }
    }

    /** [rows] is a list read just now. */
    private suspend fun resumeUnlessRunning(link: HostLink, row: SessionRow, rows: List<SessionRow>): Launch {
        val same = rows.filter { it.sessionId == row.sessionId }
        val running = same.filter { it.hasProcess }
        return when {
            running.any { it.kind != SessionRow.KIND_BACKGROUND } -> Outcome.Failure(WakeError.HeldElsewhere)

            running.isNotEmpty() -> Outcome.Success(Unit)

            // `cd` to an empty or relative path can succeed, and the session would go on in a wrong folder.
            !row.cwd.orEmpty().startsWith('/') -> Outcome.Failure(WakeError.FolderGone)

            else -> launch(link, row, same.any { it.kind == SessionRow.KIND_BACKGROUND }, rows)
        }
    }

    private suspend fun launch(
        link: HostLink,
        row: SessionRow,
        isListedJob: Boolean,
        before: List<SessionRow>,
    ): Launch {
        val name = cleanName(row.name ?: row.title)
        val script = launchScript(row.sessionId.orEmpty(), row.cwd.orEmpty(), name, isListedJob)
            ?: return failed(HostError.Rejected("the folder cannot be used"))
        return link.run(script, LAUNCH_TIMEOUT).mapError { WakeError.Host(it) }.flatMap { output ->
            val lines = linesOf(output)
            when {
                output.exitCode == EXIT_COMMAND_NOT_FOUND -> failed(HostError.Failed("command not found"))
                LaunchMark.NO_FOLDER in lines -> Outcome.Failure(WakeError.FolderGone)
                else -> afterLaunch(link, row.sessionId.orEmpty(), lines, before)
            }
        }
    }

    private suspend fun afterLaunch(
        link: HostLink,
        sessionId: String,
        lines: Map<String, List<String>>,
        before: List<SessionRow>,
    ): Launch {
        val exit = lines[LaunchMark.EXIT].orEmpty()
        val text = exit.getOrNull(1).orEmpty()
        val job = attachIdFrom(text)
        return when {
            exit.firstOrNull() != "0" -> failed(HostError.Failed(cleanName(text.take(MAX_REASON_CHARS))))
            job == null || job == sessionId.take(OWN_JOB_ID_LENGTH) -> Outcome.Success(Unit)
            else -> checkedForCopy(link, sessionId, LaunchedJob(job, before.any { it.id == job }, sinceOf(lines)))
        }
    }

    private fun sinceOf(lines: Map<String, List<String>>): Long? = lines[LaunchMark.TIME]?.firstOrNull()?.toLongOrNull()

    private suspend fun checkedForCopy(link: HostLink, sessionId: String, job: LaunchedJob): Launch {
        val output = link.run(recordScript(job.id), READ_TIMEOUT).getOrNull()
        val record = output?.let { JobRecord.parse(linesOf(it)[LaunchMark.RECORD]?.firstOrNull().orEmpty()) }
        val copy = record?.sessionId?.takeIf { it != sessionId }
        return when {
            copy == null -> Outcome.Success(Unit)
            !record.isEmptyCopyOf(sessionId, job) -> Outcome.Failure(WakeError.Copied(isRemoved = false))
            else -> Outcome.Failure(WakeError.Copied(isRemoved = remove(link, job.id, copy)))
        }
    }

    private suspend fun remove(link: HostLink, jobId: String, copyId: String): Boolean =
        link.run(removeCopyScript(jobId, copyId), READ_TIMEOUT).getOrNull()
            ?.let { LaunchMark.REMOVED in linesOf(it) } == true

    private fun failed(cause: HostError): Launch = Outcome.Failure(WakeError.Host(cause))

    /** The fields of each line by its mark. */
    private fun linesOf(output: ScriptOutput): Map<String, List<String>> =
        output.stdout.lines().map { it.split('\t') }.associate { it.first() to it.drop(1) }

    private fun wakeErrorOf(error: SessionListError): WakeError = WakeError.Host(
        when (error) {
            is SessionListError.Transport -> error.cause
            is SessionListError.CommandFailed -> HostError.Failed(error.message)
            SessionListError.CommandNotFound -> HostError.Failed("command not found")
            SessionListError.UnexpectedOutput -> HostError.Failed("the session list could not be read")
        },
    )
}
