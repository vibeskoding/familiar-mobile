package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.model.isSessionUuid
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.cleanName

private const val FLAG_BACKGROUND = "--bg"
private const val FLAG_NAME_PREFIX = "--name="
private const val FLAG_RESUME = "--resume"

/** Ends the options: everything after it is a prompt, whatever it looks like. */
private const val END_OF_OPTIONS = "--"

private fun validSessionId(sessionId: String?): Outcome<String, ArgvError> =
    sessionId?.takeIf { isSessionUuid(it) }?.let { Outcome.Success(it) } ?: Outcome.Failure(ArgvError.InvalidSessionId)

/**
 * The name flag as ONE argument, `--name=<clean name>`, or nothing for a blank name. The CLI splits at the first `=`
 * only, so a name that starts with `-` or holds `=` reaches it intact and cannot be read as another flag. No length
 * cap.
 */
private fun nameArguments(name: String?): List<String> =
    cleanName(name).takeIf { it.isNotEmpty() }?.let { listOf(FLAG_NAME_PREFIX + it) }.orEmpty()

/**
 * The arguments that start a background session. The prompt follows `--` and is passed verbatim, so a prompt that looks
 * like a flag stays a prompt. It cannot fail: any name is passed on as one `--name=` argument. O(n) in the length of
 * [name]; the prompt is not copied or inspected.
 */
public fun newSessionArgs(prompt: String, name: String? = null): List<String> =
    listOf(FLAG_BACKGROUND) + nameArguments(name) + listOf(END_OF_OPTIONS, prompt)

/**
 * The arguments that continue a saved conversation as a background session under the same id. A `null` or empty
 * [prompt] adds nothing. O(n) in the length of the name.
 */
public fun moveToBackgroundArgs(row: SessionRow, prompt: String? = null): Outcome<List<String>, ArgvError> =
    validSessionId(row.sessionId).flatMap { id ->
        val promptArguments = if (prompt.isNullOrEmpty()) emptyList() else listOf(END_OF_OPTIONS, prompt)
        Outcome.Success(listOf(FLAG_RESUME, id, FLAG_BACKGROUND) + nameArguments(row.name) + promptArguments)
    }

/**
 * The arguments that rename a background session in place by sending `/rename <name>` as its next prompt. The cleaned
 * name travels after `--` as prompt text, so a leading dash is safe here, and it is not cut. A name that is empty once
 * cleaned fails with [ArgvError.EmptyName] (the id is checked first). O(n) in the length of [name].
 */
public fun renameArgs(sessionId: String?, name: String?): Outcome<List<String>, ArgvError> =
    validSessionId(sessionId).flatMap { id ->
        val clean = cleanName(name)
        if (clean.isEmpty()) {
            Outcome.Failure(ArgvError.EmptyName)
        } else {
            Outcome.Success(listOf(FLAG_RESUME, id, FLAG_BACKGROUND, END_OF_OPTIONS, "/rename $clean"))
        }
    }

/**
 * The arguments that move a session to [folder] by sending `/cd <folder>` as its next prompt; the session keeps its id.
 * The path is passed on as it is, so the caller refuses one with a line break in it. O(length).
 */
public fun moveArgs(sessionId: String?, folder: String): Outcome<List<String>, ArgvError> =
    validSessionId(sessionId).flatMap { id ->
        Outcome.Success(listOf(FLAG_RESUME, id, FLAG_BACKGROUND, END_OF_OPTIONS, "/cd $folder"))
    }
