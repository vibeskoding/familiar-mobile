package com.vibeskoding.familiar.host.project

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.text.shellQuote
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val CHECK_TIMEOUT: Duration = 20.seconds

/** The most quoted characters of paths in one script; a script is one argument, and Linux takes 128 KiB of bytes. */
private const val SCRIPT_CHARS = 30_000

/** What a path is for a person who wants to work in it; a link counts as what it leads to. */
public enum class FolderState(internal val mark: String) {
    Usable("u"),

    /** It is a folder that this account may not read or enter. */
    Locked("l"),

    /** Nothing is there. */
    Gone("g"),

    /** Something else, such as a file. */
    NoFolder("n"),
}

private val CHECK = """
    check() {
      for path; do
        if [ -d "${'$'}path" ]; then
          if [ -r "${'$'}path" ] && [ -x "${'$'}path" ]; then echo ${FolderState.Usable.mark}
          else echo ${FolderState.Locked.mark}; fi
        elif [ -e "${'$'}path" ]; then echo ${FolderState.NoFolder.mark}
        else echo ${FolderState.Gone.mark}; fi
      done
    }
""".trimIndent()

/**
 * The state of every one of [paths] on the computer, read in a few scripts and not with a call for each path. A path
 * without an answer is missing from the result. O(total length of the paths).
 */
public suspend fun HostLink.checkFolders(paths: List<String>): Outcome<Map<String, FolderState>, HostError> {
    val states = mutableMapOf<String, FolderState>()
    batchesOf(paths.distinct().filter { it.startsWith('/') }).forEach { batch ->
        val answer = run(scriptFor(batch), CHECK_TIMEOUT).map { it.stdout.lines() }
        when (answer) {
            is Outcome.Failure -> return answer

            is Outcome.Success -> batch.zip(answer.value).forEach { (path, line) ->
                FolderState.entries.firstOrNull { it.mark == line.trim() }?.let { states[path.plain] = it }
            }
        }
    }
    return Outcome.Success(states)
}

private class QuotedPath(val plain: String, val quoted: String)

private fun scriptFor(batch: List<QuotedPath>): String =
    CHECK + "\n" + batch.joinToString(" ", prefix = "check ", postfix = "\n") { it.quoted }

/** A path with a NUL cannot exist and is left out. */
private fun batchesOf(paths: List<String>): List<List<QuotedPath>> {
    val batches = mutableListOf<MutableList<QuotedPath>>()
    var size = SCRIPT_CHARS
    paths.forEach { path ->
        val quoted = shellQuote(path).getOrNull() ?: return@forEach
        size += quoted.length + 1
        if (size > SCRIPT_CHARS) {
            batches += mutableListOf<QuotedPath>()
            size = quoted.length + 1
        }
        batches.last() += QuotedPath(path, quoted)
    }
    return batches
}
