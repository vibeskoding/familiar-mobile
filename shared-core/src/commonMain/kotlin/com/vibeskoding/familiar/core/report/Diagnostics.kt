package com.vibeskoding.familiar.core.report

import com.vibeskoding.familiar.core.connection.BackgroundStop
import kotlin.time.Instant

/** What the export is made of. [environment] is the app, the Android version and the phone, one line each. */
public class DiagnosticsInput(
    public val environment: String,
    public val computers: Int,
    public val stops: List<BackgroundStop>,
    public val problems: List<Problem>,
    public val log: List<JournalLine>,
)

/** One text file of the export. */
public data class DiagnosticsFile(public val name: String, public val text: String)

/**
 * The files of `familiar-diagnostics.zip` (US-081, TE-68). They hold versions, catalogued words, numbers and times in
 * UTC. A computer is a number only: no name, host, user or path is asked for, so none can be written.
 */
public object Diagnostics {
    public const val ARCHIVE_NAME: String = "familiar-diagnostics.zip"

    private const val NOTHING = "Nothing recorded."

    public fun files(input: DiagnosticsInput): List<DiagnosticsFile> {
        val content = listOf(
            DiagnosticsFile("app.txt", input.environment),
            DiagnosticsFile("computers.txt", computers(input.computers)),
            DiagnosticsFile("connection-health.txt", lines(input.stops.map(::stop))),
            DiagnosticsFile("problems.txt", lines(input.problems.map(::problem))),
            DiagnosticsFile("log.txt", lines(input.log.takeLast(JournalText.MAX_LINES).map(::line))),
        )
        val list = content.joinToString("\n", "Familiar diagnostics. Times are UTC. The files:\n") { it.name }
        return listOf(DiagnosticsFile("contents.txt", list)) + content
    }

    private fun computers(count: Int): String = if (count == 0) {
        NOTHING
    } else {
        (1..count).joinToString("\n") { "Computer $it: versions and probe results are not kept on the phone." }
    }

    private fun lines(lines: List<String>) = if (lines.isEmpty()) NOTHING else lines.joinToString("\n")

    private fun stop(stop: BackgroundStop): String {
        val end = stop.endedAtMillis?.let(::time) ?: "unknown"
        return "background connection stopped: from ${time(stop.startedAtMillis)} to $end, reason ${stop.reason.key}"
    }

    private fun problem(problem: Problem): String = listOfNotNull(
        problem.code.key,
        problem.state?.let { "state ${it.key}" },
        problem.error?.let { "error ${it.key}" },
        "count ${problem.count}",
        "first ${time(problem.firstAtMillis)}",
        "last ${time(problem.lastAtMillis)}",
        problem.actions.takeIf { it.isNotEmpty() }?.joinToString(" ", "after ") { it.key },
    ).joinToString(", ")

    private fun line(line: JournalLine): String = listOfNotNull(
        time(line.atMillis),
        line.kind.key,
        line.code?.key,
        line.reason?.key,
        line.action?.key,
    ).joinToString(" ")

    private fun time(millis: Long) = Instant.fromEpochMilliseconds(millis).toString()
}
