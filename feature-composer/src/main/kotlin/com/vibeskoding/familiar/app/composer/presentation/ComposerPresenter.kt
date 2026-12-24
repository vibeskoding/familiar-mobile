package com.vibeskoding.familiar.app.composer.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import com.vibeskoding.familiar.app.composer.data.OutboxDesk
import com.vibeskoding.familiar.app.composer.data.OutboxView
import com.vibeskoding.familiar.core.compose.OutboxEvent
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.isDetachCommand
import com.vibeskoding.familiar.core.compose.promptText
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Something the box says once, until the next action. */
internal enum class ComposerNote { Detached, Queued, StopFailed }

/**
 * The message box of one [session] (pattern: MVVM, events in and state out). Sending runs in [scope], which outlives
 * the screen, so leaving the chat right after a tap loses nothing.
 */
internal class ComposerPresenter(
    private val session: SessionRef,
    private val desk: OutboxDesk,
    private val terminal: () -> SessionTerminal,
    private val scope: CoroutineScope,
    settings: SettingsStore,
) {
    private val said = MutableStateFlow<ComposerNote?>(null)

    val view: Flow<OutboxView> = desk.view(session)
    val note: StateFlow<ComposerNote?> = said.asStateFlow()
    val enterSends: Flow<Boolean> = settings.observe(Settings.enterSends)

    /** Sends the text of [field]. The box is empty when this returns, so a second press sends nothing. */
    fun send(field: TextFieldState) {
        val text = take(field) ?: return
        said.value = null
        if (isDetachCommand(text)) {
            said.value = ComposerNote.Detached
        } else {
            tell(OutboxEvent.Send(desk.written(text)))
        }
    }

    /** Puts the text of [field] into the queue. */
    fun queue(field: TextFieldState) {
        val text = take(field) ?: return
        said.value = ComposerNote.Queued
        tell(OutboxEvent.Hold(desk.written(text)))
    }

    /** Stops the turn that runs now; the session stays alive. */
    fun stop() {
        said.value = null
        scope.launch {
            if (terminal().interrupt(session) is Outcome.Failure) said.value = ComposerNote.StopFailed
        }
    }

    fun act(action: PromptAction, prompt: OutgoingPrompt) {
        when (action) {
            PromptAction.SendNow, PromptAction.Retry -> tell(OutboxEvent.SendNow(prompt.id))

            PromptAction.Remove -> tell(OutboxEvent.Remove(prompt.id))

            PromptAction.Cancel -> scope.launch { desk.cancel(session, prompt.id) }

            // The screen opens the editor; [edit] brings its result.
            PromptAction.Edit -> Unit
        }
    }

    /** Gives the waiting message [id] a new text. */
    fun edit(id: String, text: String): Unit = tell(OutboxEvent.Edit(id, text))

    private fun take(field: TextFieldState): String? =
        promptText(field.text).ifEmpty { null }?.also { field.clearText() }

    private fun tell(event: OutboxEvent): Unit = desk.tell(session, event)
}
