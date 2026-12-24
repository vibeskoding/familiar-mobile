package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.model.SessionId

/** Seconds between two looks while the conversation moves, and how many looks without a change end that. */
private const val QUICK_SECONDS = "0.3"
private const val CALM_SECONDS = "0.8"
private const val QUICK_LOOKS = 100

/** The transcript file as the computer last saw it: its path, its [file] number and its [size] in bytes. */
internal data class TranscriptSighting(val path: String, val file: String, val size: Long)

/**
 * Prints one line of `ls` for the transcript of [id] now and after every change, and an empty line while there is
 * none. Only the watching happens on the computer, so the phone's radio sleeps until there is something to read, and
 * the bytes themselves come over the file channel, where their positions are exact. A conversation that moved to
 * another folder may have left a file behind, so the one written last wins. A look costs two short processes.
 *
 * The id has only letters, digits, `-` and `_` ([SessionId]). `ls -n -i` has the same columns on Linux, macOS and
 * BusyBox. A `sleep` that only takes whole seconds waits one second.
 */
internal fun watchTranscriptScript(id: SessionId): String = """
    unset TIME_STYLE
    export LC_ALL=C
    root=${'$'}{CLAUDE_CONFIG_DIR:-${'$'}HOME/.claude}
    before=none calm=0
    while :; do
      now=$(ls -lnLitd -- "${'$'}root"/projects/*/'${id.value}.jsonl' 2>/dev/null | head -n 1)
      if [ "${'$'}now" = "${'$'}before" ]; then calm=$((calm + 1))
      else before=${'$'}now calm=0; printf '%s\n' "${'$'}now" || exit 0; fi
      if [ "${'$'}calm" -lt $QUICK_LOOKS ]; then pause=$QUICK_SECONDS; else pause=$CALM_SECONDS; fi
      sleep "${'$'}pause" 2>/dev/null || sleep 1
    done
""".trimIndent()

/** File number, mode, links, owner, group, size, three words of time and the absolute path. */
private val LISTED = Regex("""\s*(\d{1,20})\s+\S+\s+\d+\s+\d+\s+\d+\s+(\d{1,18})\s+\S+\s+\S+\s+\S+\s+(/.+)""")

/** What a line of [watchTranscriptScript] says, or `null` when there is no transcript. */
internal fun transcriptSighting(line: String): TranscriptSighting? = LISTED.matchEntire(line)?.destructured
    ?.let { (file, size, path) -> TranscriptSighting(path, file, size.toLong()) }
