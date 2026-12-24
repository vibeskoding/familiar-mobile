package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.render.terminalText
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.host.session.RecentOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What [terminalText] writes in place of a sequence it leaves out; a log view shows the words alone. */
private const val DROPPED_MARK = "\u241b"

sealed interface OutputState {
    data object Reading : OutputState

    data class Shown(val text: String) : OutputState

    data object Empty : OutputState

    data class Unread(val problem: ChangeProblem) : OutputState
}

/** The recent output of one session, while the person looks at it (US-097.3). */
data class OutputPage(val session: SessionEntry, val state: OutputState)

/** Reads the recent output of one session at a time. */
internal class OutputPages(private val output: RecentOutput, private val scope: CoroutineScope) {
    private val shown = MutableStateFlow<OutputPage?>(null)
    private var reading: Job? = null

    val page: StateFlow<OutputPage?> = shown.asStateFlow()

    /** Reads the output of [session], again when it is shown already. */
    fun open(session: SessionEntry) {
        reading?.cancel()
        shown.value = OutputPage(session, OutputState.Reading)
        reading = scope.launch {
            val state = when (val outcome = output.of(session)) {
                is Outcome.Success -> stateOf(outcome.value)
                is Outcome.Failure -> OutputState.Unread(problemOf(outcome.error))
            }
            shown.value = OutputPage(session, state)
        }
    }

    fun close() {
        reading?.cancel()
        shown.value = null
    }

    private fun stateOf(raw: String): OutputState {
        val text = terminalText(raw).text.replace(DROPPED_MARK, "").trimEnd()
        return if (text.isBlank()) OutputState.Empty else OutputState.Shown(text)
    }
}
