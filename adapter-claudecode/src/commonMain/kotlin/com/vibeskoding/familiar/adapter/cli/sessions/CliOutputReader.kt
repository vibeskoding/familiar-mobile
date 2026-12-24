package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.EXIT_COMMAND_NOT_FOUND
import com.vibeskoding.familiar.adapter.cli.FIND_COMMAND
import com.vibeskoding.familiar.adapter.cli.isJobId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.OutputReader
import com.vibeskoding.familiar.host.transport.ScriptOutput

/** As many lines as familiar-vscode's users see at once in its log terminal (US-097.3). */
internal const val RECENT_LINES: Int = 200

/** The last words of a refusal, for the person to read. */
private const val REASON_TAIL = 800

/**
 * Prints the last [RECENT_LINES] lines of `claude logs` for job [jobId] and ends with that command's own exit code,
 * which a pipe would lose. It writes nothing on the computer.
 */
internal fun recentOutputScript(jobId: String): String = FIND_COMMAND + "\n" + $$"""
    cd
    exec 4>&1
    code=$({ { "$cli" logs $$jobId 2>&1 </dev/null; echo $? >&3; } | tail -n $$RECENT_LINES >&4; } 3>&1)
    exit "$code"
""".trimIndent() + "\n"

/** The recent output of a background job, from the documented command of the user's own CLI. */
public object CliOutputReader : OutputReader {
    override suspend fun recent(link: HostLink, row: SessionRow): Outcome<String, ChangeError> {
        val jobId = row.id?.takeIf(::isJobId) ?: return Outcome.Failure(ChangeError.NotRunning)
        return link.run(recentOutputScript(jobId), READ_TIMEOUT)
            .mapError { ChangeError.Host(it) }
            .flatMap(::printed)
    }

    private fun printed(output: ScriptOutput): Outcome<String, ChangeError> = when (output.exitCode) {
        0 -> Outcome.Success(output.stdout)
        EXIT_COMMAND_NOT_FOUND -> Outcome.Failure(ChangeError.Host(HostError.Failed("command not found")))
        else -> Outcome.Failure(ChangeError.Refused(cleanName(output.stdout.takeLast(REASON_TAIL))))
    }
}
