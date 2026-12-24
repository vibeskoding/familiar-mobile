package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.adapter.cli.FIND_COMMAND
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.OpenError
import com.vibeskoding.familiar.host.terminal.TerminalSize

private val JOB_ID = Regex("[0-9a-f]{6,64}")
private val SIZE = Regex("""^(\d{1,4}) (\d{1,4})\s*$""")
private val VERSION = Regex("""^(\d{1,9}\.\d{1,9}\.\d{1,9})(?![\w.-])""")
private const val MAX_SIDE = 2000

/** Folders `stty` and `ps` are taken from, so that a program of that name in the project never runs. */
private const val SYSTEM_PATH = "/usr/bin:/bin"

/** Replaces the shell by the CLI, which then draws on the terminal. */
private const val ON_SCREEN = """TERM=xterm-256color exec "${'$'}cli""""

/** A running background session: its [jobId], safe to put into a script, and its process. */
internal class AttachTarget private constructor(val jobId: String, val pid: Long) {
    companion object {
        /** The target of [row], or null when it is not a session that can be attached. */
        fun of(row: SessionRow): AttachTarget? {
            val id = row.id?.takeIf(JOB_ID::matches)
            val pid = row.pid?.takeIf { row.hasProcess && it > 1 }
            val isComplete = row.kind == SessionRow.KIND_BACKGROUND && id != null && pid != null
            return if (isComplete) AttachTarget(id, pid) else null
        }
    }
}

/** The scripts of the driver. Only checked values are put into a script. */
internal object AttachScripts {
    val VERSION: String = FIND_COMMAND + "\n" + """exec "${'$'}cli" --version""" + "\n"

    /** Succeeds on every computer that answers. */
    const val NOTHING: String = "exit 0\n"

    /** The CLI's own list of the background sessions of the user. */
    val AGENT_VIEW: String = onScreen("agents")

    fun attach(target: AttachTarget): String = onScreen("attach ${target.jobId}")

    /**
     * The CLI itself in [folder], or null when that is no absolute path: `cd` to another one can succeed and the person
     * would be asked about a wrong folder. A folder that is gone is named on the terminal, and nothing starts.
     */
    fun inFolder(folder: String): String? = folder.takeIf { it.startsWith('/') }
        ?.let { shellQuote(it).getOrNull() }
        ?.let { quoted -> scriptOf(FIND_COMMAND, "cd $quoted || exit 1", ON_SCREEN) }

    private fun onScreen(arguments: String): String = scriptOf(FIND_COMMAND, "$ON_SCREEN $arguments")

    private fun scriptOf(vararg lines: String): String = lines.joinToString("\n", postfix = "\n")

    /**
     * Prints the size of the terminal the session runs in, rows first. All clients share that size and the last one
     * to attach sets it, so the phone attaches with the size that is there: any other would redraw the person's own
     * terminal. It only asks; nothing is written to the device.
     */
    fun size(target: AttachTarget): String = """
        PATH=$SYSTEM_PATH; export PATH
        case "$(uname -s)" in
          Linux) flag=-F; device=$(readlink /proc/${target.pid}/fd/0) ;;
          Darwin) flag=-f; device=/dev/$(ps -o tty= -p ${target.pid} | tr -d ' ') ;;
          *) exit 1 ;;
        esac
        case "${'$'}device" in /dev/pts/[0-9]*|/dev/ttys[0-9]*) exec stty ${'$'}flag "${'$'}device" size ;; esac
        exit 1
    """.trimIndent() + "\n"
}

/** The size in the output of [AttachScripts.size], or null. */
internal fun terminalSizeOf(output: String): TerminalSize? {
    val (rows, columns) = SIZE.find(output)?.destructured?.toList()?.map { it.toInt() } ?: return null
    return TerminalSize(columns, rows).takeIf { rows in 1..MAX_SIDE && columns in 1..MAX_SIDE }
}

/** The version number the CLI printed, or null. */
internal fun versionOf(output: String): String? = VERSION.find(output)?.groupValues?.get(1)

/**
 * The one job that runs the conversation of [session], for what only shows or reads its screen. [rows] is a list read
 * just now: a job keeps its id when its conversation changes, so an older list could name a job that shows another one
 * by now. A job that waits for an answer is fine, because the terminal is where the person gives it. O(rows).
 */
internal fun jobOf(session: SessionRef, rows: List<SessionRow>): Outcome<AttachTarget, OpenError> {
    val running = rows.filter { it.sessionId == session.sessionId.value && it.hasProcess }
    val target = running.singleOrNull()?.let(AttachTarget::of)
    return when {
        running.isEmpty() -> Outcome.Failure(OpenError.NotRunning)
        running.any { it.kind != SessionRow.KIND_BACKGROUND } -> Outcome.Failure(OpenError.HeldElsewhere)
        target == null -> Outcome.Failure(OpenError.Host(HostError.Rejected("no single job can be attached")))
        else -> Outcome.Success(target)
    }
}
