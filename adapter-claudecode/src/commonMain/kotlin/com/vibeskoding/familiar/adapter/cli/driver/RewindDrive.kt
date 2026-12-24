package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.PromptTarget
import com.vibeskoding.familiar.core.driver.RewindScope
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** The dialog opens on two Escape keys this far apart; together they would be another key. */
private val ESCAPE_GAP = 150.milliseconds
private val OPEN_LIMIT = 6.seconds
private val STEP_LIMIT = 10.seconds
private val CLOSE_LIMIT = 2.seconds

/** From the confirmation to the list, and from the list to the message box. */
private const val CLOSE_KEYS = 2

/** Walks the Rewind dialog of the CLI. Every key needs the screen that was read for it. */
internal class RewindDrive(private val session: AttachedSession) {
    /**
     * Goes back to before [target]. The session must be idle and its box empty: Escape ends a turn or a draft.
     * [confirmIdle] asks the session list before the dialog is opened and again before the choice, and stops the drive
     * when the job holds another conversation by then or is not idle.
     */
    suspend fun rewind(target: PromptTarget, scope: RewindScope, confirmIdle: suspend () -> Unit) {
        val prompt = session.prompt()
        if (prompt.isWorking) stop(TypeError.NotAtPrompt)
        if (prompt.draft.isNotEmpty()) stop(TypeError.TypedElsewhere(prompt.draft))
        // Asked before the dialog is ours: a refusal here must not close a dialog that somebody else opened.
        confirmIdle()
        // A cancel half way would leave the dialog open on the computer. Every wait is bounded.
        withContext(NonCancellable) {
            // Nothing is closed before our own dialog was seen: one that stands there already is somebody else's.
            open()
            try {
                find(target)
                restore(target, scope, confirmIdle)
            } catch (refused: DriveStop) {
                close()
                throw refused
            }
        }
    }

    private suspend fun open() {
        escapeTwice(expectedDraft = "")
        session.await(OPEN_LIMIT) { rewindScreenOf(it) as? RewindScreen.PromptList }
            ?: stop(TypeError.UnknownScreen)
    }

    private suspend fun escapeTwice(expectedDraft: String) {
        repeat(2) { round ->
            if (round > 0) delay(ESCAPE_GAP)
            session.press(DriverKey.Escape) { screen ->
                promptScreenOf(screen)?.let { it.draft == expectedDraft && !it.isWorking } == true
            }
        }
    }

    private suspend fun list() = session.now { rewindScreenOf(it) as? RewindScreen.PromptList }
        ?: stop(TypeError.UnknownScreen)

    /** Moves up to the prompt and opens it. O(prompts after it) keys. */
    private suspend fun find(target: PromptTarget) {
        val firstLine = firstLineOf(target.text)
        var left = target.laterWithSameFirstLine
        var list = list()
        while (!isRowOf(list.cursor, firstLine) || left-- > 0) {
            val before = list
            session.press(DriverKey.Up) { rewindScreenOf(it) == before }
            list = session.await(STEP_LIMIT) { screen ->
                (rewindScreenOf(screen) as? RewindScreen.PromptList)?.takeIf { it.body != before.body }
            } ?: stop(TypeError.NotOffered)
        }
        val chosen = list
        session.press(DriverKey.Submit) { rewindScreenOf(it) == chosen }
    }

    private suspend fun restore(target: PromptTarget, scope: RewindScope, confirmIdle: suspend () -> Unit) {
        val question = session.await(STEP_LIMIT) { rewindScreenOf(it) as? RewindScreen.Confirmation }
            ?: stop(TypeError.UnknownScreen)
        val number = question.choices[scope]
        if (number == null || !isQuoteOf(question.quote, target.text)) stop(TypeError.NotOffered)
        confirmIdle()
        session.choose(number) { rewindScreenOf(it) == question }
        try {
            clearRestored(target)
        } catch (refused: DriveStop) {
            stop(TypeError.Uncertain, refused)
        }
    }

    /** The CLI puts the old prompt back into its box; only that text is cleared, and only when it is there. */
    private suspend fun clearRestored(target: PromptTarget) {
        val prompt = session.await(STEP_LIMIT) { screen ->
            promptScreenOf(screen).takeIf { rewindScreenOf(screen) == null }
        } ?: stop(TypeError.Uncertain)
        if (prompt.draft.isEmpty() || !isQuoteOf(prompt.draft, target.text)) return
        escapeTwice(expectedDraft = prompt.draft)
    }

    /** Leaves the dialog this drive opened. A restore that runs is left alone. */
    private suspend fun close() {
        try {
            repeat(CLOSE_KEYS) {
                val open = session.now(::rewindScreenOf)
                if (open == null || open == RewindScreen.Restoring) return
                session.press(DriverKey.Escape) { screen -> rewindScreenOf(screen) == open }
                session.await(CLOSE_LIMIT) { screen -> true.takeIf { rewindScreenOf(screen) != open } }
            }
        } catch (_: DriveStop) {
            // The screen or the connection is gone; the reason that ended the drive is the one to report.
        }
    }
}
