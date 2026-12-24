package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.core.compose.EFFORT_LEVELS
import com.vibeskoding.familiar.core.compose.MODEL_ALIASES
import com.vibeskoding.familiar.core.compose.effortCommandOf
import com.vibeskoding.familiar.core.compose.modelCommandOf
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.TextRole

/**
 * Model and effort of the session (US-033). A choice is sent as the program's own command, so it waits like a message
 * and the chat shows it once the program took it. The choice in effect is not read yet, so none has a check.
 */
@Composable
internal fun ModelSheet(onClose: () -> Unit, onCommand: (String) -> Unit) {
    ScrollingSheet(stringResource(R.string.composer_model_and_effort), onClose) {
        FamiliarText(stringResource(R.string.composer_model), role = TextRole.Row)
        ChoiceButtons(MODEL_ALIASES, label = { it }) { onCommand(modelCommandOf(it)) }
        FamiliarText(stringResource(R.string.composer_effort), role = TextRole.Row)
        ChoiceButtons(EFFORT_LEVELS, label = { it }) { onCommand(effortCommandOf(it)) }
        Detail(stringResource(R.string.composer_model_note))
    }
}
