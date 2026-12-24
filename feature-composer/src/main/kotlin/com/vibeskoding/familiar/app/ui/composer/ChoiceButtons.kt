package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** One button for each of [choices], as many in a line as fit. */
@Composable
internal fun <T> ChoiceButtons(choices: List<T>, label: @Composable (T) -> String, onChoose: (T) -> Unit) {
    val gap = SpacingTokens.s2.toComposeDp()
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap), Arrangement.spacedBy(gap)) {
        for (choice in choices) FamiliarButton(label(choice), onClick = { onChoose(choice) })
    }
}
