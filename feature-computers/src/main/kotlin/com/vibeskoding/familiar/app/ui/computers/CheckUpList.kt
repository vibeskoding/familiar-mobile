package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.core.computer.CheckProblem
import com.vibeskoding.familiar.core.computer.CheckRow
import com.vibeskoding.familiar.core.computer.CheckState
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The rows of a check-up (US-011.8): the icon and the word of each, and behind a tap the fix. [firstProblem] is given
 * to the first failed row, so the keyboard starts there.
 */
@Composable
internal fun CheckUpList(
    rows: List<CheckRow>,
    chosenPath: String,
    actions: CheckActions,
    modifier: Modifier = Modifier,
    firstProblem: FocusRequester = remember { FocusRequester() },
) {
    val failed = rows.firstOrNull { it.state is CheckState.Failed }?.step
    Column(modifier) {
        rows.forEach { row ->
            val focus = if (row.step == failed) Modifier.focusRequester(firstProblem) else Modifier
            Row(row, chosenPath, actions, focus)
        }
    }
}

@Composable
private fun Row(row: CheckRow, chosenPath: String, actions: CheckActions, modifier: Modifier) {
    var isOpen by rememberSaveable(row.step) { mutableStateOf(false) }
    val detail = detailOf(row.state)
    ActionRow(
        texts = RowTexts(titleOf(row.step), summaryOf(row.state)),
        onClick = { isOpen = !isOpen },
        modifier = modifier,
        trailing = { StateMark(row.state) },
    )
    if (isOpen && detail.isNotEmpty()) {
        Column(Modifier.padding(horizontal = SpacingTokens.edge.toComposeDp())) {
            detail.forEach { FamiliarText(it, role = TextRole.Meta) }
            RowFix(row.state, chosenPath, actions)
        }
    }
}

@Composable
private fun RowFix(state: CheckState, chosenPath: String, actions: CheckActions) {
    val problem = (state as? CheckState.Failed)?.problem
    if (problem is CheckProblem.Command) PathField(chosenPath, actions.usePath)
    val setUp = actions.setUpCards
    if (problem is CheckProblem.Cards && setUp != null) {
        FamiliarButton(stringResource(R.string.computers_check_set_up_cards), setUp)
    }
}

/** The manual path of US-011.4; an empty field goes back to the search. */
@Composable
private fun PathField(chosenPath: String, usePath: (String) -> Unit) {
    val path: TextFieldState = rememberTextFieldState(chosenPath)
    LabelledField(
        state = path,
        texts = FieldTexts(
            label = stringResource(R.string.computers_check_path_label),
            hint = stringResource(R.string.computers_check_path_hint),
        ),
        onSubmit = { usePath(path.text.toString()) },
    )
    FamiliarButton(stringResource(R.string.computers_check_path_use), { usePath(path.text.toString()) })
}

@Composable
private fun StateMark(state: CheckState) {
    val palette = FamiliarTheme.palette
    val (icon, colour, word) = when (state) {
        CheckState.Waiting ->
            Triple(FamiliarIcon.MoreHoriz, palette.surface.foregroundMuted, R.string.computers_check_waiting)

        CheckState.Skipped ->
            Triple(FamiliarIcon.MoreHoriz, palette.surface.foregroundMuted, R.string.computers_check_skipped)

        is CheckState.Passed -> Triple(FamiliarIcon.Check, palette.accent.success, R.string.computers_check_passed)

        is CheckState.Warned -> Triple(FamiliarIcon.Warning, palette.accent.warning, R.string.computers_check_warned)

        is CheckState.Failed -> Triple(FamiliarIcon.Error, palette.accent.danger, R.string.computers_check_failed)
    }
    FamiliarIconImage(icon, label = stringResource(word), colour = colour)
}
