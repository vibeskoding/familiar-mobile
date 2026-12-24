package com.vibeskoding.familiar.app.ui.composer

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.core.compose.COMPACT_WINDOW_PRESETS
import com.vibeskoding.familiar.core.compose.CompactWindow
import com.vibeskoding.familiar.core.compose.WindowProblem
import com.vibeskoding.familiar.core.compose.WindowSize
import com.vibeskoding.familiar.core.compose.sizeTextOf
import com.vibeskoding.familiar.core.compose.windowSizeOf
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.theme.TextRole

/**
 * The sizes of the auto-compact window (US-229). A choice runs `/autocompact` in the session, which saves it where the
 * program keeps it; nothing is written from the phone (US-229.5). The size in effect is not read yet, so none has a
 * check. [canChoose] is false where the session cannot take text.
 */
@Composable
internal fun ColumnScope.CompactWindowSection(canChoose: Boolean, onChoose: (CompactWindow) -> Unit) {
    FamiliarText(stringResource(R.string.composer_window_title), role = TextRole.Row)
    if (!canChoose) {
        Detail(stringResource(R.string.composer_window_unavailable))
        return
    }
    ChoiceButtons(
        COMPACT_WINDOW_PRESETS,
        label = { if (it == CompactWindow.Auto) stringResource(R.string.composer_window_auto) else sizeTextOf(it) },
        onChoose = onChoose,
    )
    OwnSize(onChoose)
}

@Composable
private fun ColumnScope.OwnSize(onChoose: (CompactWindow) -> Unit) {
    val field = rememberTextFieldState()
    var problem by remember { mutableStateOf<WindowProblem?>(null) }
    val set = {
        when (val size = windowSizeOf(field.text.toString())) {
            is WindowSize.Valid -> onChoose(size.window)
            is WindowSize.Invalid -> problem = size.problem
        }
    }
    val texts = FieldTexts(
        label = stringResource(R.string.composer_window_own),
        problem = problem?.let { stringResource(problemText(it)) },
    )
    LabelledField(field, texts, keyboard = KeyboardOptions(imeAction = ImeAction.Done), onSubmit = set)
    FamiliarButton(
        label = stringResource(R.string.composer_window_set),
        onClick = set,
        modifier = Modifier.align(Alignment.End),
    )
}

@StringRes
private fun problemText(problem: WindowProblem): Int = when (problem) {
    WindowProblem.Empty -> R.string.composer_window_empty
    WindowProblem.NotANumber -> R.string.composer_window_not_a_number
    WindowProblem.TooSmall -> R.string.composer_window_too_small
    WindowProblem.TooLarge -> R.string.composer_window_too_large
}
