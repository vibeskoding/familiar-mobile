package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.CliSessionSource
import com.vibeskoding.familiar.adapter.cli.EXIT_COMMAND_NOT_FOUND
import com.vibeskoding.familiar.adapter.cli.asHostError
import com.vibeskoding.familiar.core.model.isSessionUuid
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionLauncher
import com.vibeskoding.familiar.host.session.WakeError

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
            CliSessionSource(link).list().mapError { WakeError.Host(it.asHostError()) }.flatMap { rows ->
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
        if (exit.firstOrNull() != "0") return failed(HostError.Failed(reasonIn(exit.getOrNull(1).orEmpty())))
        return when (CopyCheck(link, sessionId, before.mapTo(mutableSetOf()) { it.id }).after(lines)) {
            Continued.Same -> Outcome.Success(Unit)
            Continued.CopyRemoved -> Outcome.Failure(WakeError.Copied(isRemoved = true))
            Continued.CopyKept -> Outcome.Failure(WakeError.Copied(isRemoved = false))
        }
    }

    private fun failed(cause: HostError): Launch = Outcome.Failure(WakeError.Host(cause))
}
