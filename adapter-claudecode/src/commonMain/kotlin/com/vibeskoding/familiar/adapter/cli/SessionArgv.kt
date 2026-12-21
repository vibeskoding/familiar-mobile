package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.text.cleanName

private const val FLAG_BACKGROUND = "--bg"
private const val FLAG_NAME = "--name"
private const val FLAG_RESUME = "--resume"

/** Ends the options: everything after it is a prompt, whatever it looks like. */
private const val END_OF_OPTIONS = "--"

private const val UUID_LENGTH = 36
private val UUID_DASH_POSITIONS = setOf(8, 13, 18, 23)

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/** True for a canonical session UUID in either case (8-4-4-4-12 hex digits). O(1): the length is fixed at 36. */
public fun isSessionUuid(candidate: String?): Boolean = candidate != null &&
    candidate.length == UUID_LENGTH &&
    candidate.indices.all { if (it in UUID_DASH_POSITIONS) candidate[it] == '-' else candidate[it].isHexDigit() }

private fun validSessionId(sessionId: String?): Outcome<String, ArgvError> =
    if (sessionId != null && isSessionUuid(sessionId)) {
        Outcome.Success(sessionId)
    } else {
        Outcome.Failure(ArgvError.InvalidSessionId)
    }

/** The `--name <name>` pair for a name with content, no pair for a blank one, a failure for a dash-led one. */
private fun nameArguments(name: String?): Outcome<List<String>, ArgvError> {
    val clean = cleanName(name)
    return when {
        clean.isEmpty() -> Outcome.Success(emptyList())
        clean.startsWith('-') -> Outcome.Failure(ArgvError.NameStartsWithDash)
        else -> Outcome.Success(listOf(FLAG_NAME, clean))
    }
}

/**
 * The arguments that start a background session. The prompt follows `--` and is passed verbatim, so a prompt that looks
 * like a flag stays a prompt. O(n) in the length of [name]; the prompt is not copied or inspected.
 */
public fun newSessionArgs(prompt: String, name: String? = null): Outcome<List<String>, ArgvError> =
    nameArguments(name).map { named -> listOf(FLAG_BACKGROUND) + named + listOf(END_OF_OPTIONS, prompt) }

/**
 * The arguments that continue a saved conversation as a background session under the same id. A `null` or empty
 * [prompt] adds nothing. O(n) in the length of the name.
 */
public fun moveToBackgroundArgs(row: SessionRow, prompt: String? = null): Outcome<List<String>, ArgvError> =
    validSessionId(row.sessionId).flatMap { id ->
        nameArguments(row.name).map { named ->
            val promptArguments = if (prompt.isNullOrEmpty()) emptyList() else listOf(END_OF_OPTIONS, prompt)
            listOf(FLAG_RESUME, id, FLAG_BACKGROUND) + named + promptArguments
        }
    }

/**
 * The arguments that rename a background session in place by sending `/rename <name>` as its next prompt. The cleaned
 * name travels after `--`, so a leading dash is safe here. O(n) in the length of [name].
 */
public fun renameArgs(sessionId: String?, name: String?): Outcome<List<String>, ArgvError> =
    validSessionId(sessionId).map { id ->
        listOf(FLAG_RESUME, id, FLAG_BACKGROUND, END_OF_OPTIONS, "/rename ${cleanName(name)}")
    }
