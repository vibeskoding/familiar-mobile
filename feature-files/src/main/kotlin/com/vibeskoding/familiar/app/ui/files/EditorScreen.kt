package com.vibeskoding.familiar.app.ui.files

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.app.presentation.files.EditBlock
import com.vibeskoding.familiar.app.presentation.files.EditorEvent
import com.vibeskoding.familiar.app.presentation.files.EditorPhase
import com.vibeskoding.familiar.app.presentation.files.EditorState
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.document.MAX_EDIT_BYTES
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Tag of the text that is edited, for tests. */
internal const val EDITOR_TAG = "files-editor"

/** Code is typed as it is: no corrections and no capital letters. */
private val CODE_KEYBOARD = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false)

/** Edits one text file (SC-32). Nothing is saved until the person says so, and nothing is lost when they leave. */
@Composable
fun EditorScreen(
    name: String,
    state: EditorState,
    onEvent: (EditorEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(state.closed) { if (state.closed) onClose() }
    BackHandler(enabled = !state.closed) { onEvent(EditorEvent.Leave) }
    Column(modifier.fillMaxSize().background(FamiliarTheme.palette.surface.background.toColor())) {
        EditorBar(name, state, onEvent)
        if (state.agentWorks) StatusLine(stringResource(R.string.files_edit_agent_works), LiveMessage)
        state.notice?.let { NoticeLine(it, onEvent) }
        EditorBody(name, state.phase, onEvent)
    }
    state.question?.let { EditorQuestionView(it, onEvent) }
}

/** The bar says whether there is something to save. */
@Composable
private fun EditorBar(name: String, state: EditorState, onEvent: (EditorEvent) -> Unit) {
    val unsaved = if (state.changed) stringResource(R.string.files_edit_unsaved) else null
    AppBar(visibleText(name), subtitle = unsaved, onBack = { onEvent(EditorEvent.Leave) }) {
        if (state.phase is EditorPhase.Ready) {
            FamiliarButton(
                label = stringResource(if (state.saving) R.string.files_edit_saving else R.string.files_edit_save),
                onClick = { onEvent(EditorEvent.Save) },
                weight = ButtonWeight.Primary,
                enabled = state.changed && !state.saving,
            )
        }
    }
}

@Composable
private fun ColumnScope.EditorBody(name: String, phase: EditorPhase, onEvent: (EditorEvent) -> Unit) {
    when (phase) {
        EditorPhase.Loading -> Centred { FamiliarText(stringResource(R.string.files_loading)) }

        is EditorPhase.Problem -> Centred {
            FamiliarText(problemText(phase.problem))
            FamiliarButton(stringResource(R.string.files_retry), { onEvent(EditorEvent.Retry) })
        }

        is EditorPhase.Blocked -> Centred { FamiliarText(blockText(phase.block)) }

        is EditorPhase.Ready -> Editor(phase.field, visibleText(name))
    }
}

@Composable
private fun ColumnScope.Editor(field: TextFieldState, label: String) {
    val surface = FamiliarTheme.palette.surface
    BasicTextField(
        state = field,
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag(EDITOR_TAG)
            .semantics { contentDescription = label },
        textStyle = TextRole.Code.style.copy(color = surface.foreground.toColor()),
        keyboardOptions = CODE_KEYBOARD,
        cursorBrush = SolidColor(FamiliarTheme.palette.accent.accent.toColor()),
        decorator = { text ->
            Column(Modifier.fillMaxSize().padding(SpacingTokens.padding.toComposeDp())) { text() }
        },
    )
    EditorKeys(field)
}

@Composable
private fun blockText(block: EditBlock): String = when (block) {
    is EditBlock.TooLarge ->
        stringResource(R.string.files_edit_too_large, formatBytes(block.size), formatBytes(MAX_EDIT_BYTES))

    EditBlock.Lossy -> stringResource(R.string.files_edit_lossy)

    EditBlock.NotWritable -> stringResource(R.string.files_edit_not_writable)

    EditBlock.OtherOwner -> stringResource(R.string.files_edit_other_owner)
}
