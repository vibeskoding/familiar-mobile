package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.terminal.PasteText
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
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
    /**
     * Sends [paste]. Before its first character every refusal is told as it is; from then on it is
     * [TypeError.Uncertain], because a part of the text is on the computer.
     */
    suspend fun submit(paste: PasteText, unanswered: String?, onProgress: (Float) -> Unit) {
        val prompt = session.prompt()
        if (prompt.isWorking) stop(TypeError.TurnRuns)
        if (prompt.draft.isNotEmpty()) clear(prompt.draft, unanswered)
        val box = session.now(::promptScreenOf)
        if (box?.isWorking == true) stop(TypeError.TurnRuns)
        if (box?.draft?.isEmpty() != true) stop(TypeError.NotAtPrompt)
        try {
            write(paste, onProgress)
            send()
        } catch (refused: DriveStop) {
            stop(TypeError.Uncertain, refused)
        }
    }

    /** Clears [draft] only when it is the prompt the CLI put back itself; anything else is someone's text. */
    private suspend fun clear(draft: String, unanswered: String?) {
        val isPutBack = unanswered != null && withoutBlanks(draft) == withoutBlanks(unanswered)
        if (!isPutBack) stop(TypeError.TypedElsewhere(draft))
        session.press(DriverKey.ClearLine) { promptScreenOf(it)?.draft == draft }
        session.await(EFFECT_LIMIT) { screen -> true.takeIf { isEmptyBox(screen) } }
            ?: stop(TypeError.NotAtPrompt)
    }

    private suspend fun write(paste: PasteText, onProgress: (Float) -> Unit) {
        try {
            var written = 0
            val pieces = paste.pieces().toList()
            pieces.forEachIndexed { index, piece ->
                session.write(piece)
                val isText = index in 1 until pieces.lastIndex
                if (isText) written += piece.length
                onProgress(written.toFloat() / paste.length)
            }
            session.await(EFFECT_LIMIT) { screen -> true.takeIf { holdsText(screen) } }
                ?: stop(TypeError.Uncertain)
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) { giveUp() }
            throw cancelled
        }
    }

    /** Ends the paste, and takes its text out of the box, which was empty before. The submit key is never written. */
    private suspend fun giveUp() {
        withTimeoutOrNull(GIVE_UP_LIMIT) {
            try {
                session.write(PasteText.END)
                session.await(GIVE_UP_LIMIT) { screen -> true.takeIf { holdsText(screen) } } ?: return@withTimeoutOrNull
                session.press(DriverKey.ClearLine, ::holdsText)
            } catch (_: DriveStop) {
                // The connection is gone, and with it the paste: there is nothing left to end.
            }
        }
    }

    /**
     * The key and what it did cannot be taken apart by a cancel: the message is sent from here on. A turn that began
     * meanwhile can open a dialog under the key, so it is not pressed then.
     */
    private suspend fun send() = withContext(NonCancellable) {
        session.press(DriverKey.Submit) { holdsText(it) && promptScreenOf(it)?.isWorking == false }
        val isTaken = session.await(EFFECT_LIMIT) { screen -> true.takeIf { isEmptyBox(screen) } } != null
        // A command may open its own screen in place of the box; text that is still in the box was not taken.
        if (!isTaken && session.now(::promptScreenOf) != null) stop(TypeError.Uncertain)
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

    private fun isEmptyBox(screen: TerminalScreen) = promptScreenOf(screen)?.draft?.isEmpty() == true

    private fun holdsText(screen: TerminalScreen) = promptScreenOf(screen)?.draft?.isNotEmpty() == true
}
