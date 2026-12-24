package com.vibeskoding.familiar.app.presentation.composer

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import com.vibeskoding.familiar.core.compose.OutboxEvent
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.PromptBar
import com.vibeskoding.familiar.core.compose.PromptKind
import com.vibeskoding.familiar.core.compose.barOf
import com.vibeskoding.familiar.core.compose.isDetachCommand
import com.vibeskoding.familiar.core.compose.promptText
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.composer.ComposerPorts
import com.vibeskoding.familiar.host.composer.OutboxView
import com.vibeskoding.familiar.host.composer.PromptOutbox
import com.vibeskoding.familiar.host.terminal.GuardedAction
import com.vibeskoding.familiar.host.terminal.TypeError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/** How long the box says that the session is free again. */
private const val FREED_MILLIS = 4_000L

private data class Holding(val isHeld: Boolean, val isRunning: Boolean)

/** Something the box says once, until the next action. */
internal enum class ComposerNote { Detached, Queued, StopFailed, StopUnknown, ShellMark, SideQuestion }

/**
 * The message box of one [session] (pattern: MVVM, events in and state out). Sending runs in [scope], which outlives
 * the screen, so leaving the chat right after a tap loses nothing.
 */
internal class ComposerPresenter(
    private val session: SessionRef,
    private val desk: PromptOutbox,
    private val ports: ComposerPorts,
    private val scope: CoroutineScope,
) {
    private val said = MutableStateFlow<ComposerNote?>(null)

    val mode = ModePresenter(session, ports, scope)
    val state: Flow<ComposerState> = desk.view(session).map(OutboxView::toState)
    val note: StateFlow<ComposerNote?> = said.asStateFlow()

    /** The name the person gave the computer of the session. */
    val computer: Flow<String> =
        flow { emitAll(ports.sessions().session(session).mapNotNull { it?.computerLabel }) }.distinctUntilChanged()

    /** Whether a shell command is proven for the program of this computer; else the box offers none. */
    val canRunCommands: Flow<Boolean> =
        flow { emitAll(ports.terminal().offered(session).map { GuardedAction.RunCommand in it }) }

    /** Set while something else holds the session, so that it can only be read here. */
    val hold: Flow<SessionHold?> =
        flow { emitAll(ports.sessions().session(session).map { it?.let(::holdOf) }) }.distinctUntilChanged()

    /** True for a moment once the program that held the session let go of it and it runs on by itself (US-049.3). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val isFreed: Flow<Boolean> = flow {
        var wasHeld = false
        val states = ports.sessions().session(session).filterNotNull()
            .map { Holding(isHeld = holdOf(it) != null, isRunning = it.row.hasProcess) }.distinctUntilChanged()
        emitAll(
            states.transformLatest { now ->
                val isFreed = wasHeld && !now.isHeld && now.isRunning
                wasHeld = now.isHeld
                emit(isFreed)
                delay(FREED_MILLIS)
                emit(false)
            }.distinctUntilChanged(),
        )
    }
    val enterSends: Flow<Boolean> = ports.settings.observe(Settings.enterSends)

    /** How full the context of the session is; null while its numbers are not known. */
    val context: Flow<ContextUse?> = flow { emitAll(ports.activity().context(session)) }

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

    /** Sends the text of [field] as a command for the computer's shell; false when it is empty. */
    fun run(field: TextFieldState): Boolean {
        val command = promptText(field.text)
        if (command.isEmpty()) return false
        field.clearText()
        said.value = null
        tell(OutboxEvent.Send(desk.written(command, PromptKind.Shell)))
        return true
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
            val outcome = ports.terminal().interrupt(session)
            if (outcome is Outcome.Failure) said.value = noteOf(outcome.error)
        }
    }

    /** Asks the session to compact its conversation; it waits like a message when it cannot run now. */
    fun compact(): Unit = tell(OutboxEvent.Send(desk.written(OutgoingPrompt.COMPACT_COMMAND)))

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

    /** The text to send, taken out of [field]; null when there is none or when it is never sent as a message. */
    private fun take(field: TextFieldState): String? {
        val text = promptText(field.text)
        val bar = barOf(text)
        bar?.let { said.value = noteOf(it) }
        if (text.isEmpty() || bar != null) return null
        field.clearText()
        return text
    }

    private fun tell(event: OutboxEvent): Unit = desk.tell(session, event)
}

/** Why a text stays in the box. */
internal fun noteOf(bar: PromptBar): ComposerNote = when (bar) {
    PromptBar.ShellCommand -> ComposerNote.ShellMark
    PromptBar.SideQuestion -> ComposerNote.SideQuestion
}

/** Why a turn was not stopped. */
internal fun noteOf(error: TypeError): ComposerNote =
    if (error == TypeError.UnknownScreen) ComposerNote.StopUnknown else ComposerNote.StopFailed
