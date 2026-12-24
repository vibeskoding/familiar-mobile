package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.FIND_COMMAND
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.text.shellQuote

/** The longest job record that is read; a real one is a few kilobytes. */
private const val RECORD_BYTES = 262_144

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
    quoted(sessionId)?.let { "session=$it" },
    quoted(folder)?.let { "folder=$it" },
    quoted("--name=$name").takeIf { name.isNotEmpty() && !isListedJob }.let { "name=${it.orEmpty()}" },
    $$"""
    cd "$folder" 2>/dev/null || { echo $${LaunchMark.NO_FOLDER}; exit 0; }
    own=$(printf '%.8s' "$session")
    if record "$own" | grep -Eq "\"(sessionId|resumeSessionId)\": *\"$session\""; then name=; fi
    printf '$${LaunchMark.TIME}\t%s\n' "$(date +%s)"
    output=$("$cli" --resume "$session" --bg ${name:+"$name"} 2>&1 </dev/null); code=$?
    printf '$${LaunchMark.EXIT}\t%s\t%s\n' "$code" "$(printf '%s' "$output" | tr '\r\n\t' '   ')"
    """.trimIndent(),
)

/** Prints the record of the job [jobId], one that [com.vibeskoding.familiar.adapter.cli.attachIdFrom] checked. */
internal fun recordScript(jobId: String): String =
    HELPERS + "\n" + $$"""printf '$${LaunchMark.RECORD}\t%s\n' "$(record $$jobId)"""" + "\n"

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
