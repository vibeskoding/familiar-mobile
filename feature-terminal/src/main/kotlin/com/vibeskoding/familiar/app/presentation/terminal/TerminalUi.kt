package com.vibeskoding.familiar.app.presentation.terminal

import androidx.compose.runtime.Immutable

/** How far the terminal is. */
@Immutable
sealed interface TerminalPhase {
    /** The computer starts the session, because the person asked for it. */
    data object Starting : TerminalPhase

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

enum class TerminalProblem {
    HeldElsewhere,
    NotRunning,

    /** The computer did not open a terminal. */
    Failed,

    /** The session cannot start, because its folder is gone. */
    FolderGone,

    /** The computer started a copy instead of the session, and the empty copy was removed. */
    CopyRemoved,

    /** The computer started a copy instead of the session, and the copy is still there. */
    CopyKept,

    /** The computer did not start the session. */
    NotStarted,
}

/** What the program on the computer asked for and only the person may allow (US-041.3). */
@Immutable
sealed interface TerminalQuestion {
    /** Put [text] on the clipboard of the phone. */
    data class CopyText(val text: String) : TerminalQuestion

    /** Leave the app for [address]; the person tapped a link and sees where it goes. */
    data class OpenLink(val address: String) : TerminalQuestion
}

/**
 * How far the person is with the question whether the folder is trusted (US-043). The app explains it, shows the real
 * dialog and moves on after the answer; it never answers.
 */
enum class TrustStep {
    /** The terminal was opened for the question, and nothing on the screen settles it yet. Keys reach the program. */
    Expected,

    /** The dialog is open and the app says what it is about. No key is typed yet. */
    Explain,

    /** The person answers in the terminal. */
    Answer,

    /** The session works in the folder now. */
    Accepted,

    /** The session ended instead, so nothing started. */
    Declined,
}

/** One question for a password: number [line] of what the program said since attachment [attachment] of this view. */
data class PasswordPrompt(val attachment: Long, val line: Long)

/** Everything the terminal view draws besides the terminal itself. */
data class TerminalUi(
    val phase: TerminalPhase = TerminalPhase.Attaching,
    val question: TerminalQuestion? = null,
    val trust: TrustStep? = null,
    /** The question for a password the output ends with, and the last one the person is done with. */
    private val passwordPrompt: PasswordPrompt? = null,
    private val answeredPrompt: PasswordPrompt? = null,
) {
    /**
     * The program asks for a password, so it is typed into a field that hides and forgets it (US-042). It is null once
     * the person is done with the question.
     */
    val openPrompt: PasswordPrompt? get() = passwordPrompt.takeIf { it != answeredPrompt }

    /** The output now ends with [prompt]; with none, the last answer is over too. */
    internal fun asked(prompt: PasswordPrompt?): TerminalUi = when (prompt) {
        passwordPrompt -> this
        null -> copy(passwordPrompt = null, answeredPrompt = null)
        else -> copy(passwordPrompt = prompt)
    }

    /** The person is done with [prompt]; nothing changes when another one is open by now. */
    internal fun answered(prompt: PasswordPrompt): TerminalUi =
        if (openPrompt == prompt) copy(answeredPrompt = prompt) else this

    /** Whether the program said nothing since [prompt], answered or not. */
    internal fun endsWith(prompt: PasswordPrompt): Boolean = passwordPrompt == prompt
}
