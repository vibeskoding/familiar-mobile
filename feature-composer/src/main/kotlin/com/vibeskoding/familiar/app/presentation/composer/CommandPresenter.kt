package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.compose.BareCommand
import com.vibeskoding.familiar.core.compose.CommandTarget
import com.vibeskoding.familiar.core.compose.CompactWindow
import com.vibeskoding.familiar.core.compose.OutboxEvent
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.autocompactCommandOf
import com.vibeskoding.familiar.core.compose.bareCommandOf
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.composer.PromptOutbox
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The commands of the program as the message box handles them: a bare one is answered on the phone (US-226), and one
 * the person picks is sent like a message, so it waits while a turn runs.
 */
internal class CommandPresenter(val session: SessionRef, private val desk: PromptOutbox) {
    private val opened = MutableStateFlow<BareCommand?>(null)

    /** The bare command that is answered on the phone now, until [close]. */
    val asked: StateFlow<BareCommand?> = opened.asStateFlow()

    /** True for a bare command, which is then [asked]: nothing of it may be sent. */
    fun answers(text: String): Boolean {
        val command = bareCommandOf(text) ?: return false
        opened.value = command
        return true
    }

    fun close() {
        opened.value = null
    }

    /** Opens the picker of model and effort, as typing `/model` does. */
    fun chooseModel() {
        opened.value = BareCommand("model", CommandTarget.Model)
    }

    fun type(command: String): Unit = desk.tell(session, OutboxEvent.Send(desk.written(command)))

    /** Sets the auto-compact window by the program's own command (US-229.5). */
    fun setWindow(window: CompactWindow): Unit = type(autocompactCommandOf(window))

    /** Asks the session to compact its conversation. */
    fun compact(): Unit = type(OutgoingPrompt.COMPACT_COMMAND)
}
