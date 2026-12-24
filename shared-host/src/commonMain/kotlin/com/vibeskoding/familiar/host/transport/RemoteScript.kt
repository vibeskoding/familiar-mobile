package com.vibeskoding.familiar.host.transport

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.text.ShellQuoteError
import com.vibeskoding.familiar.core.text.shellQuote
import kotlin.time.Duration

/** The one command the phone asks sshd to run; every script goes to its standard input (SR-21). */
public const val REMOTE_SHELL: String = "/bin/sh -s"

/**
 * Leads the process group of one script: `$1` is the script, `$2` its time in seconds, descriptor 3 the input of the
 * channel.
 *
 * Both watchers are members of the group and signal only "my own group" (`kill -TERM 0`), never a group by its number:
 * a number can belong to another program once the group is gone, the own group cannot. The signal ends the watcher
 * that sends it too. No handler is set while the script runs, because a signal that arrives between a fork and the
 * reset of a handler is lost; the leader ignores the signal only for its last step, to pass on the exit code.
 */
private val GROUP_LEADER = """
    kill -0 "-${'$'}${'$'}" 2>/dev/null || { echo "no process group of its own" >&2; exit 126; }
    { cat <&3; kill -TERM 0; } >/dev/null 2>&1 &
    exec 3<&-
    { sleep "${'$'}2"; kill -TERM 0; } >/dev/null 2>&1 &
    /bin/sh -c "${'$'}1" &
    wait "$!"; code=$?
    trap "" TERM
    kill -TERM 0
    exit "${'$'}code"
""".trimIndent()

/** Starts [GROUP_LEADER] in a group of its own; reads `$leader`, `$script`, `$seconds` and standard input. */
private val GROUP_STARTER = """
    export FAMILIAR_RUN
    exec 3<&0 </dev/null
    if command -v setsid >/dev/null 2>&1; then setsid /bin/sh -c "${'$'}leader" sh "${'$'}script" "${'$'}seconds" &
    else set -m; /bin/sh -c "${'$'}leader" sh "${'$'}script" "${'$'}seconds" & set +m; fi
    wait "$!"
    exit "$?"
""".trimIndent()

/**
 * [script] wrapped so that nothing of it outlives its purpose (architecture section 5.7): it runs in a process group
 * of its own, which is ended after [timeout] or as soon as standard input closes, that is when the phone closes the
 * channel or the connection drops. The group also ends itself when the script does, so it needs nothing from the shell
 * that sshd started, which dies early when it writes to a dropped channel. [runId] marks every process of the group in
 * its environment as `FAMILIAR_RUN`.
 *
 * `setsid` makes the group on Linux; where it is missing (macOS) the job control of the shell does. The whole
 * wrapper is one brace group, so the shell has read all of it before the first command starts.
 * O(n) in the length of the script.
 */
public fun remoteScript(script: String, runId: Long, timeout: Duration): Outcome<String, ShellQuoteError> =
    shellQuote(script).flatMap { quoted ->
        shellQuote(GROUP_LEADER).map { leader ->
            val settings =
                listOf("FAMILIAR_RUN=$runId", "seconds=${timeout.inWholeSeconds}", "leader=$leader", "script=$quoted")
            (listOf("{") + settings + GROUP_STARTER + "}").joinToString("\n", postfix = "\n")
        }
    }

/**
 * The command that runs [script] on a terminal. sshd hands it to the user's login shell, which may be no POSIX one, so
 * that shell only starts `/bin/sh`. A quote and a backslash stand outside the quotes, where `fish` reads them as `sh`
 * does; between quotes it would take a backslash for an escape. O(n).
 */
public fun terminalCommand(script: String): Outcome<String, ShellQuoteError> =
    shellQuote(script).map { "exec /bin/sh -c " + script.split('\\').joinToString("\\\\", transform = ::inQuotes) }

private fun inQuotes(part: String): String = "'" + part.replace("'", "'\\''") + "'"
