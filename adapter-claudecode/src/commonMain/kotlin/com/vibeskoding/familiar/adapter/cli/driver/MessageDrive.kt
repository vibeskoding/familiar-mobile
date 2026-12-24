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

/** Longest wait for a whole frame before a paste that is given up gets its end. */
private val FRAME_WAIT = 500.milliseconds

/** What the CLI draws in place of a long paste, flattened to one line. */
private val PASTE_MARK = Regex("""\[Pasted text #\d+(?: \+(\d+) lines)?]""")

/**
 * What the box may hold that is only the phone's. Another person can be attached to the same session and type at any
 * moment, and the session list cannot show it, so only the screen decides what is sent or cleared.
 */
private class OurPaste(paste: PasteText) {
    private val pasted = paste.pieces().toList().let { it.subList(1, it.lastIndex) }.joinToString("")
    private val text = withoutBlanks(pasted)
    private val lines = pasted.count { it == '\n' || it == '\r' } + 1

    /** The box holds the whole message, or a mark of a long paste that can be its own, and nothing else. */
    fun isAll(draft: String): Boolean = withoutBlanks(draft) == text || isMark(draft)

    private fun isMark(draft: String): Boolean {
        val mark = PASTE_MARK.matchEntire(draft) ?: return false
        return (mark.groupValues[1].toIntOrNull() ?: 0) <= lines
    }

    /** As [isAll], or the start of the message, which is what a paste that was given up half way leaves. */
    fun isPart(draft: String): Boolean = isAll(draft) || text.startsWith(withoutBlanks(draft))
}

/** Types messages into the message box of [session] and stops turns. */
internal class MessageDrive(private val session: AttachedSession) {
    private var isPasting = false

    /** The box as it was drawn when it held our text alone; from then on nothing else is taken for ours. */
    private var pinned: String? = null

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
        val our = OurPaste(paste)
        val pasted =
            try {
                write(paste, our, onProgress).also {
                    confirmIdle()
                    currentCoroutineContext().ensureActive()
                }
            } catch (refused: DriveStop) {
                withdraw(our, refused.error, refused)
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) { takeBack(our) }
                throw cancelled
            }
        // The key and what it did cannot be taken apart by a cancel: the message is sent from here on.
        withContext(NonCancellable) {
            if (!enter(pasted)) withdraw(our, whyNotReady())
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

    /** Pastes the text and returns the box as it is drawn once it holds that and nothing else. */
    private suspend fun write(paste: PasteText, our: OurPaste, onProgress: (Float) -> Unit): String {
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
        val shown = session.await(EFFECT_LIMIT) { screen -> promptScreenOf(screen)?.draft?.takeIf(our::isAll) }
            ?: stop(TypeError.Uncertain)
        return shown.also { pinned = it }
    }

    /** Ends the drive with [error] when the text is out of the box again, else with [TypeError.Uncertain]. */
    private suspend fun withdraw(our: OurPaste, error: TypeError, cause: Throwable? = null): Nothing =
        stop(if (takeBack(our)) error else TypeError.Uncertain, cause)

    /**
     * Takes the text out of the box, which was empty before; true when it was seen there and is seen gone. Ours is the
     * box as it was seen holding our text alone, or, for a paste given up half way, a part of the text; anything else
     * is left as it is. Only for a text whose submit key was never written: behind that key an empty box would prove
     * nothing.
     */
    private suspend fun takeBack(our: OurPaste): Boolean = withTimeoutOrNull(GIVE_UP_LIMIT) {
        try {
            val isCut = isPasting
            if (isCut) {
                // The program draws a paste once it has all of it: a text seen before the end is from someone else.
                val isForeign = !isSeenEmpty()
                session.write(PasteText.END)
                if (isForeign) return@withTimeoutOrNull false
            }
            val seen = pinned
            val isOurs: (String) -> Boolean = when {
                seen != null -> { draft -> draft == seen }
                isCut -> our::isPart
                else -> return@withTimeoutOrNull false
            }
            val draft = session.await(GIVE_UP_LIMIT) { screen ->
                promptScreenOf(screen)?.draft?.takeIf { it.isNotEmpty() && isOurs(it) }
            }
            draft != null && session.pressIf(DriverKey.ClearLine) { promptScreenOf(it)?.draft == draft } &&
                session.await(GIVE_UP_LIMIT) { screen -> true.takeIf { isEmptyBox(screen) } } != null
        } catch (_: DriveStop) {
            // The connection is gone, or a dialog is in place of the box: the text may still be there.
            false
        }
    } ?: false

    /** True when the box was seen and holds nothing; every doubt counts against it. */
    private suspend fun isSeenEmpty(): Boolean = withTimeoutOrNull(FRAME_WAIT) {
        try {
            session.now(::promptScreenOf)?.draft?.isEmpty()
        } catch (_: DriveStop) {
            null
        }
    } == true

    /**
     * Presses the submit key; false when anything but the [pasted] box is seen, or a turn, and no key left. The key
     * would send all of the box, so text that somebody typed beside ours stops it.
     */
    private suspend fun enter(pasted: String): Boolean = orUncertain {
        session.pressIf(DriverKey.Submit) { screen ->
            promptScreenOf(screen)?.let { it.draft == pasted && !it.isWorking } == true
        }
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

/** Runs [act] after a key may have gone: whatever stops it then, nobody knows what arrived. */
private suspend fun <T> orUncertain(act: suspend () -> T): T = try {
    act()
} catch (refused: DriveStop) {
    stop(TypeError.Uncertain, refused)
}
