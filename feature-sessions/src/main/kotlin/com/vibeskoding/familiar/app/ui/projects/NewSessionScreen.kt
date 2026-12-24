package com.vibeskoding.familiar.app.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.app.presentation.projects.NewSessionUi
import com.vibeskoding.familiar.app.presentation.projects.StartStage
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.text.cleanName
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.Chip
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/** A project, a prompt and Start (SC-14, US-030.5). While a start is on its way the prompt can only be read. */
@Composable
internal fun NewSessionScreen(
    ui: NewSessionUi,
    fields: NewSessionFields,
    commandName: String,
    actions: NewSessionActions,
    modifier: Modifier = Modifier,
) {
    val padding = SpacingTokens.padding.toComposeDp()
    val prompt = fields.prompt
    Column(modifier.fillMaxSize()) {
        AppBar(stringResource(R.string.sessions_new_session_title), onBack = actions.onBack)
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = padding),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
        ) {
            Chip(projectLabel(ui), actions.onProject, icon = FamiliarIcon.Folder)
            LabelledField(
                fields.name,
                FieldTexts(
                    label = stringResource(R.string.sessions_new_session_name),
                    hint = stringResource(R.string.sessions_new_session_name_hint),
                ),
            )
            PromptBox(prompt, isReadOnly = ui.isBusy, Modifier.weight(1f))
            Progress(ui.start, commandName)
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(padding),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp(), Alignment.End),
        ) {
            if (ui.start == StartStage.Waiting) {
                FamiliarButton(stringResource(SystemR.string.cancel), actions.onCancel)
            }
            FamiliarButton(
                label = stringResource(R.string.sessions_new_session_start),
                onClick = actions.onStart,
                weight = ButtonWeight.Primary,
                enabled = !ui.isBusy && ui.target != null && prompt.text.isNotBlank(),
            )
        }
    }
}

@Composable
private fun projectLabel(ui: NewSessionUi): String {
    val target = ui.target ?: return stringResource(R.string.sessions_new_session_choose_project)
    val known = ui.projects.orEmpty().find { it.ref == target }
    val name = known?.let { cleanName(it.name) } ?: nameOf(target.folder)
    val place = listOfNotNull(name, ui.labels[target.computerId]?.let(::cleanName))
    return stringResource(R.string.sessions_new_session_project, place.joinToString(" · "))
}

@Composable
private fun PromptBox(prompt: TextFieldState, isReadOnly: Boolean, modifier: Modifier) {
    val palette = FamiliarTheme.palette
    val focus = remember { FocusRequester() }
    val label = stringResource(R.string.sessions_new_session_prompt)
    LaunchedEffect(focus) { focus.requestFocus() }
    BasicTextField(
        state = prompt,
        modifier = modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label },
        readOnly = isReadOnly,
        textStyle = TextRole.Body.style.copy(color = palette.surface.foreground.toColor()),
        cursorBrush = SolidColor(palette.accent.accent.toColor()),
        decorator = { field ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.surface.surface.toColor())
                    .border(Dp.Hairline, palette.surface.border.toColor())
                    .padding(SpacingTokens.s3.toComposeDp()),
            ) {
                if (prompt.text.isEmpty()) {
                    FamiliarText(
                        text = stringResource(R.string.sessions_new_session_hint),
                        colour = palette.surface.foregroundMuted,
                    )
                }
                field()
            }
        },
    )
}

@Composable
private fun Progress(start: StartStage, commandName: String) {
    val palette = FamiliarTheme.palette
    val text = when (start) {
        StartStage.Ready, is StartStage.Started -> null
        StartStage.Waiting -> stringResource(R.string.sessions_new_session_waiting)
        StartStage.Starting -> stringResource(R.string.sessions_new_session_starting)
        is StartStage.Failed -> startProblemText(start.problem, commandName)
    }
    Box(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        text?.let {
            val colour = if (start is StartStage.Failed) palette.accent.danger else palette.surface.foregroundMuted
            FamiliarText(it, role = TextRole.Meta, colour = colour)
        }
    }
}
