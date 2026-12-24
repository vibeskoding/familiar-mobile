package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.ComposerNote
import com.vibeskoding.familiar.app.presentation.composer.ComposerPresenter
import com.vibeskoding.familiar.app.presentation.composer.ComposerState
import com.vibeskoding.familiar.app.presentation.composer.MentionPlace
import com.vibeskoding.familiar.app.presentation.composer.MentionPresenter
import com.vibeskoding.familiar.app.presentation.composer.MentionState
import com.vibeskoding.familiar.app.presentation.composer.ModeState
import com.vibeskoding.familiar.app.presentation.composer.PromptAction
import com.vibeskoding.familiar.app.presentation.composer.insertMention
import com.vibeskoding.familiar.core.compose.QueueBlock
import com.vibeskoding.familiar.core.compose.compactPlanOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The message box of one session, joined to its [presenter]. [field] is read once; until then nothing is drawn. */
@Composable
internal fun ComposerDock(
    presenter: ComposerPresenter,
    mentions: MentionPresenter,
    field: suspend () -> TextFieldState,
    places: ComposerPlaces,
    modifier: Modifier = Modifier,
    approvals: @Composable () -> Unit = {},
) {
    val text by produceState<TextFieldState?>(null, presenter) { value = field() }
    val view by presenter.state.collectAsStateWithLifecycle(ComposerState())
    val note by presenter.note.collectAsStateWithLifecycle()
    val enterSends by presenter.enterSends.collectAsStateWithLifecycle(initialValue = true)
    val context by presenter.context.collectAsStateWithLifecycle(null)
    val mode by presenter.mode.state.collectAsStateWithLifecycle(ModeState())
    val hold by presenter.hold.collectAsStateWithLifecycle(null)
    val focus = remember { FocusRequester() }
    var mention by remember { mutableStateOf<MentionPlace?>(null) }
    var isShellOpen by rememberSaveable(presenter) { mutableStateOf(false) }
    val canRun by presenter.canRunCommands.collectAsStateWithLifecycle(initialValue = false)
    val isFreed by presenter.isFreed.collectAsStateWithLifecycle(initialValue = false)
    val computer by presenter.computer.collectAsStateWithLifecycle("")
    // The shell closes by itself where a command is no longer proven.
    val isShell = isShellOpen && canRun
    hold?.let {
        ReadOnlyLine(it, modifier)
        return
    }
    val state = text ?: return
    val actions = remember(presenter, state, canRun) {
        ComposerActions(
            // The outbox holds a command while a turn runs, so both ways are one.
            onSend = { if (isShellOpen && canRun) isShellOpen = !presenter.run(state) else presenter.send(state) },
            onQueue = { if (isShellOpen && canRun) isShellOpen = !presenter.run(state) else presenter.queue(state) },
            onStop = presenter::stop,
            onMention = { mention = MentionPlace(it) },
            onModel = presenter.commands::chooseModel,
            onShell = { isShellOpen = true }.takeIf { canRun },
        )
    }
    val shell = if (isShell) ShellBox(computer) { isShellOpen = false } else null
    val input = ComposerInput(state, focus, enterSends, mode.known, shell)
    val contextSheet = rememberSheetState()
    ComposerBox(input, view.outbox, noticesOf(view, note, isFreed), actions, modifier) {
        context?.let {
            val asks = ContextActions(presenter.commands::compact, presenter.commands::setWindow)
            ContextButton(it, CompactNow(compactPlanOf(view.outbox), computer), contextSheet, asks)
        }
        Spacer(Modifier.weight(1f))
        approvals()
        ModeControl(presenter.mode, mode.known)
    }
    ModeSheet(presenter.mode, mode)
    CommandAnswer(presenter.commands, places, context?.let { { contextSheet.isOpen = true } })
    mention?.let { place ->
        MentionSheet(mentions, state, place) {
            mention = null
            focus.requestFocus()
        }
    }
}

/** The picker for one mention; [onClose] runs once, after a choice too. */
@Composable
private fun MentionSheet(mentions: MentionPresenter, text: TextFieldState, place: MentionPlace, onClose: () -> Unit) {
    val filter = rememberTextFieldState()
    val scope = rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    val state by remember(mentions, attempt) { mentions.state(snapshotFlow { filter.text.toString() }) }
        .collectAsStateWithLifecycle(MentionState())
    MentionPicker(
        state = state,
        filter = filter,
        actions = MentionActions(
            onPick = { entry ->
                scope.launch {
                    text.insertMention(place, entry.path, mentions.folder())
                    onClose()
                }
            },
            onRetry = { attempt++ },
            onDismiss = onClose,
        ),
    )
}

/** What the box says, most urgent first: the answer to the last tap, then what went wrong, then what goes on. */
@Composable
private fun noticesOf(view: ComposerState, note: ComposerNote?, isFreed: Boolean): List<String> = listOfNotNull(
    note?.let(::textOf),
    view.outbox.compactionFailure?.let(::textOf),
    view.trouble?.let(::textOf),
    R.string.composer_waiting_for_session.takeIf { unknownForLong(view.outbox.typingBlock) },
    R.string.composer_freed.takeIf { isFreed },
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
    val view by presenter.state.collectAsStateWithLifecycle(ComposerState())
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
