package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.FIND_COMMAND
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.text.shellQuote
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The longest job record that is read; a real one is a few kilobytes. */
private const val RECORD_BYTES = 262_144

/** How long the command may take to start a session; shorter than [LAUNCH_TIMEOUT], so the answer still arrives. */
private val COMMAND_LIMIT: Duration = 50.seconds

/** Longest wait for a script that starts a session: the command loads the whole conversation first. */
internal val LAUNCH_TIMEOUT: Duration = 60.seconds

private val HELPERS = $$"""
    config=${CLAUDE_CONFIG_DIR:-$HOME/.claude}
    record() {
      file=$config/jobs/$1/state.json
      if [ -f "$file" ] && [ ! -L "$file" ]; then head -c $$RECORD_BYTES "$file" | tr '\r\n\t' '   '; fi
    }
""".trimIndent()

private fun quoted(text: String): String? = shellQuote(text).getOrNull()

/** [parts] as one script, or `null` when an argument holds a NUL, which no shell can take. */
private fun script(vararg parts: String?): String? =
    if (parts.any { it == null }) null else parts.joinToString("\n", postfix = "\n")

/**
 * Resumes [sessionId] in the background, in its [folder]. The command keeps the saved options of a session it has a
 * job record of, and any flag would then start an empty copy (DEC-196). So [name] is passed only when no such record is
 * listed ([isListedJob]) or on the disk.
 */
internal fun launchScript(sessionId: String, folder: String, name: String, isListedJob: Boolean): String? = script(
    FIND_COMMAND,
    HELPERS,
    detachedLaunch(COMMAND_LIMIT),
    quoted(sessionId)?.let { "session=$it" },
    quoted(folder)?.let { "folder=$it" },
    quoted("--name=$name").takeIf { name.isNotEmpty() && !isListedJob }.let { "name=${it.orEmpty()}" },
    $$"""
    cd "$folder" 2>/dev/null || { echo $${LaunchMark.NO_FOLDER}; exit 0; }
    own=$(printf '%.8s' "$session")
    if record "$own" | grep -Eq "\"(sessionId|resumeSessionId)\": *\"$session\""; then name=; fi
    printf '$${LaunchMark.TIME}\t%s\n' "$(date +%s)"
    launch "$cli" --resume "$session" --bg ${name:+"$name"}
    """.trimIndent(),
)

/**
 * Starts a new session in [folder] with [arguments], or `null` when one of them holds a NUL. A folder that is no
 * absolute path is not there: `cd` to an empty or relative one can succeed, and the session would run elsewhere.
 */
internal fun startScript(folder: String, arguments: List<String>): String? {
    val words = arguments.map(::quoted)
    return script(
        FIND_COMMAND,
        detachedLaunch(COMMAND_LIMIT),
        quoted(folder)?.let { "folder=$it" },
        """case "${'$'}folder" in /*) cd "${'$'}folder" 2>/dev/null ;; *) false ;; esac ||""" +
            " { echo ${LaunchMark.NO_FOLDER}; exit 0; }",
        $$"""printf '$${LaunchMark.TIME}\t%s\n' "$(date +%s)"""",
        if (null in words) null else words.joinToString(" ", prefix = "launch \"${'$'}cli\" "),
    )
}

/** Prints the record of the job [jobId], one that [com.vibeskoding.familiar.adapter.cli.attachIdFrom] checked. */
internal fun recordScript(jobId: String): String =
    HELPERS + "\n" + $$"""printf '$${LaunchMark.RECORD}\t%s\n' "$(record $$jobId)"""" + "\n"

/**
 * Prints how many files the scratch folders of the jobs [jobIds] hold together, or nothing when one of them cannot be
 * read to its end. Removing a job erases that folder. The ids were checked for a safe alphabet. O(files).
 */
internal fun scratchScript(jobIds: List<String>): String = listOf(
    HELPERS,
    "jobs='${jobIds.joinToString(" ")}'",
    $$"""
    total=0
    for job in $jobs; do
      folder=$config/jobs/$job/tmp
      [ -e "$folder" ] || continue
      found=$(find "$folder" ! -type d -exec sh -c 'echo "$#"' sh {} +) || exit 0
      for part in $found; do total=$((total + part)); done
    done
    printf '$${LaunchMark.SCRATCH}\t%s\n' "$total"
    """.trimIndent(),
).joinToString("\n", postfix = "\n")

/** Removes the job [jobId] unless a conversation of [copyId] exists; both ids were checked for a safe alphabet. */
internal fun removeCopyScript(jobId: String, copyId: String): String = listOf(
    FIND_COMMAND,
    HELPERS,
    $$"""
    for file in "$config"/projects/*/$$copyId.jsonl; do
      if [ -e "$file" ]; then exit 0; fi
    done
    "$cli" rm $$jobId >/dev/null 2>&1 </dev/null && echo $${LaunchMark.REMOVED}
    """.trimIndent(),
).joinToString("\n", postfix = "\n")

/** What the command can do to a job that exists; [word] is its own name for it. */
internal enum class JobCommand(val word: String) { Stop("stop"), Restart("respawn"), Remove("rm") }

/** Runs [command] for the job [jobId], one that [isJobId] accepts. A restarted session goes on after the script. */
internal fun jobScript(command: JobCommand, jobId: String): String = listOf(
    FIND_COMMAND,
    detachedLaunch(COMMAND_LIMIT),
    $$"""launch "$cli" $${command.word} $$jobId""",
).joinToString("\n", postfix = "\n")

/** Prints where [folder] really is, or that it is not there; `null` when it holds a NUL. */
internal fun realFolderScript(folder: String): String? = script(
    quoted(folder)?.let { "folder=$it" },
    $$"""
    if cd "$folder" 2>/dev/null; then printf '$${LaunchMark.FOLDER}\t%s\n' "$(pwd -P)"
    else echo $${LaunchMark.NO_FOLDER}; fi
    """.trimIndent(),
)
