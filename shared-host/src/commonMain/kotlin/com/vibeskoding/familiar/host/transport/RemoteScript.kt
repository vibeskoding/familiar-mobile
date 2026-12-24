package com.vibeskoding.familiar.host.transport

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.text.ShellQuoteError
import com.vibeskoding.familiar.core.text.shellQuote
import kotlin.time.Duration

/** The one command the phone asks sshd to run; every script goes to its standard input (SR-21). */
public const val REMOTE_SHELL: String = "/bin/sh -s"

/**
 * Runs `$script` as a process group; reads `$script`, `$seconds` and standard input. See [remoteScript]. `kill` gets no
 * `--` before the group: dash and BusyBox read it as a process number and end nothing.
 */
private val GROUP_RUNNER = """
    export FAMILIAR_RUN
    exec 3<&0 </dev/null
    in_group() {
      if command -v setsid >/dev/null 2>&1; then setsid /bin/sh -c "$1" &
      else set -m; /bin/sh -c "$1" & set +m; fi
    }
    in_group "${'$'}script" 3<&-
    job=$!
    in_group "sleep ${'$'}seconds; kill -TERM -${'$'}job" >/dev/null 2>&1 3<&-
    clock=$!
    in_group "cat <&3 >/dev/null; kill -TERM -${'$'}job -${'$'}clock" >/dev/null 2>&1
    input=$!
    trap '' PIPE
    wait "${'$'}job"; code=$?
    kill -TERM "-${'$'}job" "-${'$'}input" "-${'$'}clock" 2>/dev/null
    exit "${'$'}code"
""".trimIndent()

/**
 * [script] wrapped so that nothing of it outlives its purpose (architecture section 5.7): it runs in a process group
 * of its own, which is ended after [timeout] or as soon as standard input closes, that is when the phone closes the
 * channel or the connection drops. The two watchers are groups too and end with the script. [runId] marks every process
 * in its environment as `FAMILIAR_RUN`.
 *
 * The clock names a group by number, so it must never outlive the script: a day later the number may belong to
 * another program. Two things see to that. The shell ignores `PIPE` while it waits, or its own "Terminated" on a
 * connection that is gone would end it before it cleans up. And the watcher of the input ends the clock together with
 * the script, so nothing stays even when that shell is killed, because sshd then closes the input.
 *
 * `setsid` makes the group on Linux; where it is missing (macOS) the job control of the shell does. The whole
 * wrapper is one brace group, so the shell has read all of it before the first command starts.
 * O(n) in the length of the script.
 */
public fun remoteScript(script: String, runId: Long, timeout: Duration): Outcome<String, ShellQuoteError> =
    shellQuote(script).map { quoted ->
        val settings = listOf("FAMILIAR_RUN=$runId", "seconds=${timeout.inWholeSeconds}", "script=$quoted")
        (listOf("{") + settings + GROUP_RUNNER + "}").joinToString("\n", postfix = "\n")
    }
