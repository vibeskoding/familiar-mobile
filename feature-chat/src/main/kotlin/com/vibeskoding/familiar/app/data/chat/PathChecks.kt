package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.core.render.PathKind
import com.vibeskoding.familiar.core.render.lineNamed
import com.vibeskoding.familiar.core.render.linkedPath
import com.vibeskoding.familiar.core.render.pathOnComputer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.RemoteKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What a look for a path answers when a person asks to open it. */
sealed interface PathAnswer {
    /** It is at [path] on the computer; [line] is the line that was named. */
    data class There(val path: String, val kind: PathKind, val line: Int?) : PathAnswer

    data object Gone : PathAnswer

    data object Unreachable : PathAnswer
}

/** So many answers are handed on together: a long reply shows its links while the rest are still asked for. */
private const val ANSWERS_AT_ONCE = 32

/**
 * Which of the paths a chat names are on the computer (US-199.1). Each is asked for once, one after the other, so a
 * reply full of paths is never a burst of requests; only drawn lines ask, which bounds what waits. An unanswered one is
 * asked for again when it is drawn again. All calls come from the thread of [scope].
 */
class PathChecks(
    private val files: suspend () -> RemoteFiles?,
    private val project: () -> String?,
    private val scope: CoroutineScope,
) {
    private val answers = MutableStateFlow<Map<String, PathKind>>(emptyMap())

    /** The paths that are there, as they were written without their line. */
    val found: StateFlow<Map<String, PathKind>> = answers.asStateFlow()

    private val asked = mutableSetOf<String>()
    private val waiting = ArrayDeque<String>()
    private var worker: Job? = null

    fun check(written: List<String>) {
        // Without the folder of the project a relative path cannot be told, so it waits for a later drawing.
        written.filterTo(waiting) { pathOnComputer(it, project()) != null && asked.add(it) }
        if (waiting.isNotEmpty() && worker?.isActive != true) worker = scope.launch { askAll() }
    }

    /** Looks again, at the moment a person opens what was [written] (US-199.2). */
    suspend fun look(written: String): PathAnswer {
        val path = linkedPath(written)?.let { pathOnComputer(it, project()) }
        return if (path == null) PathAnswer.Gone else at(path, lineNamed(written))
    }

    private suspend fun at(path: String, line: Int?): PathAnswer = when (val outcome = files()?.stat(path)) {
        null -> PathAnswer.Unreachable
        is Outcome.Success -> kindOf(outcome.value.kind)?.let { PathAnswer.There(path, it, line) } ?: PathAnswer.Gone
        is Outcome.Failure -> if (outcome.error is FileError.Host) PathAnswer.Unreachable else PathAnswer.Gone
    }

    private suspend fun askAll() {
        val answered = mutableMapOf<String, PathKind>()
        var sinceHandedOn = 0
        while (waiting.isNotEmpty()) {
            val written = waiting.removeFirst()
            ask(written)?.let { answered[written] = it }
            if (++sinceHandedOn >= ANSWERS_AT_ONCE || waiting.isEmpty()) {
                if (answered.isNotEmpty()) answers.update { it + answered }
                answered.clear()
                sinceHandedOn = 0
            }
        }
    }

    private suspend fun ask(written: String): PathKind? {
        val path = pathOnComputer(written, project()) ?: return null
        return when (val outcome = files()?.stat(path)) {
            is Outcome.Success -> kindOf(outcome.value.kind)
            is Outcome.Failure -> null.also { if (outcome.error is FileError.Host) asked.remove(written) }
            null -> null.also { asked.remove(written) }
        }
    }

    private fun kindOf(kind: RemoteKind): PathKind? = when (kind) {
        RemoteKind.File -> PathKind.File
        RemoteKind.Folder -> PathKind.Folder
        RemoteKind.Link, RemoteKind.Other -> null
    }
}
