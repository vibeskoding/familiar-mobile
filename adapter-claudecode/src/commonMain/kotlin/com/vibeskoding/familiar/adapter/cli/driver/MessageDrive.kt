package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.PasteText
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Longest wait for the screen to show what a key or a paste did. */
private val EFFECT_LIMIT = 5.seconds

/** Longest time a paste that was given up may take to end. */
private val GIVE_UP_LIMIT = 2.seconds
private val STOP_LIMIT = 2500.milliseconds

/** Types messages into the message box of [session] and stops turns. */
internal class MessageDrive(private val session: AttachedSession) {
    private var isPasting = false

    /**
     * Sends [paste]. [ours] are the texts the phone or the program may have left in the box; any other draft is kept.
     * [confirmIdle] asks the session list once more just before Enter and stops the drive when it says no.
     *
     * A refusal is told as it is while nothing of the text is on the computer: before its first character, and when
     * Enter was not pressed and the text was seen to leave the box again. Else it is [TypeError.Uncertain].
     */
    suspend fun submit(
        paste: PasteText,
        ours: List<String>,
        confirmIdle: suspend () -> Unit,
        onProgress: (Float) -> Unit,
    ) {
        val prompt = session.prompt()
        if (prompt.isWorking) stop(TypeError.TurnRuns)
        if (prompt.draft.isNotEmpty()) clear(prompt.draft, ours)
        val box = session.now(::promptScreenOf)
        if (box?.isWorking == true) stop(TypeError.TurnRuns)
        if (box?.draft?.isEmpty() != true) stop(TypeError.NotAtPrompt)
        try {
            write(paste, onProgress)
            confirmIdle()
            currentCoroutineContext().ensureActive()
        } catch (refused: DriveStop) {
            withdraw(refused.error, refused)
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) { takeBack() }
            throw cancelled
        }
        // The key and what it did cannot be taken apart by a cancel: the message is sent from here on.
        withContext(NonCancellable) {
            if (!enter()) withdraw(whyNotReady())
            confirmTaken()
        }
    }

    /** Clears [draft] only when it is one of [ours]; anything else is someone's text. */
    private suspend fun clear(draft: String, ours: List<String>) {
        if (ours.none { withoutBlanks(it) == withoutBlanks(draft) }) stop(TypeError.TypedElsewhere(draft))
        session.press(DriverKey.ClearLine) { promptScreenOf(it)?.draft == draft }
        session.await(EFFECT_LIMIT) { screen -> true.takeIf { isEmptyBox(screen) } }
            ?: stop(TypeError.NotAtPrompt)
    }

    private suspend fun write(paste: PasteText, onProgress: (Float) -> Unit) {
        var written = 0
        val pieces = paste.pieces().toList()
        isPasting = true
        pieces.forEachIndexed { index, piece ->
            session.write(piece)
            val isText = index in 1 until pieces.lastIndex
            if (isText) written += piece.length
            onProgress(written.toFloat() / paste.length)
        }
        isPasting = false
        session.await(EFFECT_LIMIT) { screen -> true.takeIf { holdsText(screen) } }
            ?: stop(TypeError.Uncertain)
    }

    /** Ends the drive with [error] when the text is out of the box again, else with [TypeError.Uncertain]. */
    private suspend fun withdraw(error: TypeError, cause: Throwable? = null): Nothing =
        stop(if (takeBack()) error else TypeError.Uncertain, cause)

    /**
     * Takes the text out of the box, which was empty before; true when it was seen there and is seen gone. Only for a
     * text whose submit key was never written: behind that key an empty box would prove nothing.
     */
    private suspend fun takeBack(): Boolean = withTimeoutOrNull(GIVE_UP_LIMIT) {
        try {
            if (isPasting) session.write(PasteText.END)
            val draft = session.await(GIVE_UP_LIMIT) { promptScreenOf(it)?.draft?.ifEmpty { null } }
            draft != null && session.pressIf(DriverKey.ClearLine) { promptScreenOf(it)?.draft == draft } &&
                session.await(GIVE_UP_LIMIT) { screen -> true.takeIf { isEmptyBox(screen) } } != null
        } catch (_: DriveStop) {
            // The connection is gone, or a dialog is in place of the box: the text may still be there.
            false
        }
    } ?: false

    /** Presses the submit key; false when a dialog, a turn or an empty box is seen in its place, and no key left. */
    private suspend fun enter(): Boolean = orUncertain {
        session.pressIf(DriverKey.Submit) { holdsText(it) && promptScreenOf(it)?.isWorking == false }
    }

    private suspend fun whyNotReady(): TypeError =
        if (orUncertain { session.now(::promptScreenOf) }?.isWorking == true) {
            TypeError.TurnRuns
        } else {
            TypeError.NotAtPrompt
        }

    private suspend fun confirmTaken() = orUncertain {
        val isTaken = session.await(EFFECT_LIMIT) { screen -> true.takeIf { isEmptyBox(screen) } } != null
        // A command may open its own screen in place of the box; text that is still in the box was not taken.
        if (!isTaken && session.now(::promptScreenOf) != null) stop(TypeError.Uncertain)
    }

    private suspend fun <T> orUncertain(act: suspend () -> T): T = try {
        act()
    } catch (refused: DriveStop) {
        stop(TypeError.Uncertain, refused)
    }

    /** Stops the running turn; [isBusy] is what the session list says, because a streaming reply hides the status. */
    suspend fun interrupt(isBusy: Boolean) {
        if (!session.prompt().isWorking && !isBusy) return
        session.press(DriverKey.Escape) { promptScreenOf(it) != null }
        if (awaitIdle()) return
        // Twice in an idle session would open the rewind dialog, so only a turn that is seen gets the second key.
        session.press(DriverKey.Escape) { promptScreenOf(it)?.isWorking == true }
        if (!awaitIdle()) stop(TypeError.Uncertain)
    }

    private suspend fun awaitIdle(): Boolean =
        session.await(STOP_LIMIT) { screen -> true.takeIf { promptScreenOf(screen)?.isWorking == false } } != null
}

private fun isEmptyBox(screen: TerminalScreen) = promptScreenOf(screen)?.draft?.isEmpty() == true

private fun holdsText(screen: TerminalScreen) = promptScreenOf(screen)?.draft?.isNotEmpty() == true
