package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.terminal.PasteText
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.yield

internal const val COLUMNS = 60
internal const val ROWS = 24
private const val ESC = "\u001B"
private const val PASTE_START = "$ESC[200~"
private val RULE = "─".repeat(COLUMNS)

/** A permission dialog as recorded on 2.1.357: its rules and its pointer look like the message box at first sight. */
internal val PERMISSION_DIALOG: List<String> = listOf(
    RULE,
    " Bash command",
    " echo hello > out1.txt",
    " Do you want to proceed?",
    " ❯ 1. Yes",
    "   2. No",
    " tab to amend · esc to cancel",
    RULE,
)

/**
 * The attach screen of the CLI as a state machine: it draws what was recorded on 2.1.348 and does with a key what the
 * CLI did. [keys] holds everything that was written, so a test sees every stray key.
 */
internal class FakeCli(
    var draft: String = "",
    var mode: SessionMode = SessionMode.AskFirst,
    private val cycle: List<SessionMode> = listOf(SessionMode.AskFirst, SessionMode.EditFreely, SessionMode.PlanOnly),
) : TerminalChannel {
    private enum class View { Prompt, Prompts, Confirmation }

    val keys = mutableListOf<String>()
    val sent = mutableListOf<String>()
    var isWorking = false
    var closes = 0

    /** Shown in place of the message box. */
    var dialog: List<String>? = null
    var prompts = listOf("one", "two", "three")
    var options = listOf("Restore code and conversation", "Restore conversation", "Restore code", "Never mind")

    /** Runs before a write is taken; true makes the write fail. */
    var beforeWrite: suspend (String) -> Boolean = { false }

    /** Runs after a write was taken and drawn. */
    var afterWrite: (String) -> Unit = {}

    /** Keys the CLI loses. */
    val lost = mutableListOf<String>()

    /** What the person chose in the rewind dialog: the prompt and the label. */
    var restored: Pair<String, String>? = null
    private var view = View.Prompt
    private var at = 0
    private var escapes = 0
    private var paste: StringBuilder? = null
    private val frames = Channel<ByteArray>(Channel.UNLIMITED)

    override val output: Flow<ByteArray> = frames.receiveAsFlow()

    init {
        draw()
    }

    fun draw() = put(frame())

    /** Begins a frame with everything in it but its end. */
    fun beginFrame() = put("$ESC[?2026h" + frame())

    fun endFrame() = put("$ESC[?2026l")

    private fun frame() = "$ESC[H$ESC[2J" + lines().joinToString("\r\n")

    private fun put(text: String) {
        frames.trySend(text.encodeToByteArray())
    }

    fun truncatePaste(length: Int) {
        paste?.setLength(length)
    }

    fun hangUp() {
        frames.close()
    }

    private fun lines(): List<String> = listOf("● done", "") + (dialog ?: view())

    private fun view(): List<String> = when (view) {
        View.Prompt -> listOf(RULE, "❯ ${shownDraft()}", RULE, "  ${modeLine()}")

        View.Prompts ->
            listOf("  Rewind", "  Restore the code and/or conversation to the point before…") +
                (prompts + "(current)").mapIndexed { index, prompt -> (if (index == at) "  ❯ " else "    ") + prompt } +
                "  ↑/↓ to navigate · enter to continue · esc to cancel"

        View.Confirmation ->
            listOf("  Rewind", "  Restore to the point before you sent this message:") +
                listOf("  │ ${prompts[at]}", "  │ (11s ago)") +
                options.mapIndexed { index, option -> (if (index == 0) "  ❯ " else "    ") + "${index + 1}. $option" } +
                "  enter to confirm · esc to go back"
    }

    /** A long paste shows as one short mark. */
    private fun shownDraft() = if (draft.length > COLUMNS) "[Pasted text #1]" else draft.replace("\n", "\r\n  ")

    private fun modeLine(): String {
        val words = mapOf(
            SessionMode.AskFirst to "⏸ manual mode on",
            SessionMode.EditFreely to "⏵⏵ accept edits on",
            SessionMode.PlanOnly to "⏸ plan mode on",
            SessionMode.Auto to "⏵⏵ auto mode on",
            SessionMode.Bypass to "⏵⏵ bypass permissions on",
        )
        return words.getValue(mode) + if (isWorking) " · esc to interrupt" else ""
    }

    override suspend fun write(bytes: ByteArray): Outcome<Unit, HostError> {
        val text = bytes.decodeToString()
        if (beforeWrite(text)) return Outcome.Failure(HostError.NotConnected)
        keys += text
        if (!lost.remove(text)) take(text)
        draw()
        afterWrite(text)
        yield()
        return Outcome.Success(Unit)
    }

    private fun take(text: String) {
        val open = paste
        when {
            text == PASTE_START -> paste = StringBuilder()

            text == PasteText.END -> {
                draft += open?.toString().orEmpty()
                paste = null
            }

            open != null -> open.append(text)

            dialog != null -> Unit

            view == View.Prompt -> atPrompt(text)

            else -> inRewind(text)
        }
        if (text != ESC) escapes = 0
    }

    private fun atPrompt(key: String) {
        when (key) {
            "\u0015" -> draft = ""

            "\r" -> if (draft.isNotEmpty()) {
                sent += draft
                draft = ""
            }

            "$ESC[Z" -> mode = cycle[(cycle.indexOf(mode) + 1) % cycle.size]

            ESC -> escape()
        }
    }

    private fun escape() {
        if (isWorking) {
            isWorking = false
            return
        }
        escapes += 1
        if (escapes < 2) return
        escapes = 0
        if (draft.isEmpty()) {
            view = View.Prompts
            at = prompts.size
        } else {
            draft = ""
        }
    }

    private fun inRewind(key: String) {
        when {
            key == ESC -> view = if (view == View.Confirmation) View.Prompts else View.Prompt

            view == View.Confirmation && key.single().isDigit() -> {
                restored = prompts[at] to options[key.toInt() - 1]
                draft = prompts[at]
                view = View.Prompt
            }

            key == "$ESC[A" -> at = maxOf(at - 1, 0)

            key == "\r" -> view = View.Confirmation
        }
    }

    override suspend fun resize(size: TerminalSize): Outcome<Unit, HostError> = error("the driver never resizes")

    override suspend fun close() {
        closes += 1
    }
}
