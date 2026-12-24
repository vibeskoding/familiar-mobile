package com.vibeskoding.familiar.app.composer.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.composer.data.OutboxView
import com.vibeskoding.familiar.app.composer.presentation.ComposerNote
import com.vibeskoding.familiar.app.composer.presentation.ComposerPresenter
import com.vibeskoding.familiar.app.composer.presentation.PromptAction
import com.vibeskoding.familiar.core.compose.QueueBlock
import kotlinx.coroutines.delay

/** The message box of one session, joined to its [presenter]. [field] is read once; until then nothing is drawn. */
@Composable
internal fun ComposerDock(
    presenter: ComposerPresenter,
    field: suspend () -> TextFieldState,
    modifier: Modifier = Modifier,
) {
    val text by produceState<TextFieldState?>(null, presenter) { value = field() }
    val view by presenter.view.collectAsStateWithLifecycle(OutboxView())
    val note by presenter.note.collectAsStateWithLifecycle()
    val enterSends by presenter.enterSends.collectAsStateWithLifecycle(initialValue = true)
    val state = text ?: return
    ComposerBox(
        field = state,
        outbox = view.outbox,
        notices = noticesOf(view, note),
        enterSends = enterSends,
        actions = remember(presenter, state) {
            ComposerActions({ presenter.send(state) }, { presenter.queue(state) }, presenter::stop)
        },
        modifier = modifier,
    )
}

@Composable
private fun noticesOf(view: OutboxView, note: ComposerNote?): List<String> = listOfNotNull(
    view.outbox.compactionFailure?.let(::textOf),
    view.problem?.let(::textOf),
    R.string.composer_waiting_for_session.takeIf { unknownForLong(view.outbox.typingBlock) },
    note?.let(::textOf),
).map { stringResource(it) }

/** True once nothing was known about the session for 10 s (US-027.6); a short gap while it connects says nothing. */
@Composable
private fun unknownForLong(block: QueueBlock?): Boolean {
    var long by remember { mutableStateOf(false) }
    LaunchedEffect(block) {
        long = false
        if (block == QueueBlock.Unknown) {
            delay(UNKNOWN_NOTICE_MILLIS)
            long = true
        }
    }
    return long
}

/** The messages of one session on their way, joined to its [presenter]. */
@Composable
internal fun OutgoingList(presenter: ComposerPresenter, modifier: Modifier = Modifier) {
    val view by presenter.view.collectAsStateWithLifecycle(OutboxView())
    var edited by rememberSaveable { mutableStateOf<String?>(null) }
    var original by rememberSaveable { mutableStateOf("") }
    OutgoingMessages(
        view = view,
        onAction = { action, prompt ->
            presenter.act(action, prompt)
            if (action == PromptAction.Edit) {
                original = prompt.text
                edited = prompt.id
            }
        },
        modifier = modifier,
    )
    edited?.let { id ->
        EditQueuedMessage(
            original = original,
            current = view.outbox.items.find { it.id == id },
            onSave = { presenter.edit(id, it) },
            onDismiss = { edited = null },
        )
    }
}

private const val UNKNOWN_NOTICE_MILLIS = 10_000L
