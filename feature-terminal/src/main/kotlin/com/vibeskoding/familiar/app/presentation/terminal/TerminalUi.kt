package com.vibeskoding.familiar.app.presentation.terminal

import androidx.compose.runtime.Immutable

/** How far the terminal is. */
@Immutable
sealed interface TerminalPhase {
    /** The program was started and has drawn nothing yet. */
    data object Attaching : TerminalPhase

    /** The screen is the program's; keys reach it. */
    data object Live : TerminalPhase

    /** The connection broke and comes back by itself; what was drawn stays. */
    data object Reconnecting : TerminalPhase

    /** The connection does not come back by itself. */
    data object Offline : TerminalPhase

    /** The program ended or was detached. */
    data object Ended : TerminalPhase

    /** There is no terminal to show, because of [problem]. */
    data class Refused(val problem: TerminalProblem) : TerminalPhase
}

enum class TerminalProblem { HeldElsewhere, NotRunning, Failed }

/** What the program on the computer asked for and only the person may allow (US-041.3). */
@Immutable
sealed interface TerminalQuestion {
    /** Put [text] on the clipboard of the phone. */
    data class CopyText(val text: String) : TerminalQuestion

    /** Leave the app for [address]; the person tapped a link and sees where it goes. */
    data class OpenLink(val address: String) : TerminalQuestion
}

/** Everything the terminal view draws besides the terminal itself. */
data class TerminalUi(
    val phase: TerminalPhase = TerminalPhase.Attaching,
    val question: TerminalQuestion? = null,
    /** The number of the open question for a password, and of the last one the person is done with. */
    private val passwordPrompt: Long? = null,
    private val answeredPrompt: Long? = null,
) {
    /** The program asks for a password, so it is typed into a field that hides and forgets it (US-042). */
    val wantsPassword: Boolean get() = passwordPrompt != null && passwordPrompt != answeredPrompt

    /** The output now ends with [prompt]; with none, the last answer is over too. */
    internal fun asked(prompt: Long?): TerminalUi = when (prompt) {
        passwordPrompt -> this
        null -> copy(passwordPrompt = null, answeredPrompt = null)
        else -> copy(passwordPrompt = prompt)
    }

    internal fun answered(): TerminalUi = copy(answeredPrompt = passwordPrompt)
}
