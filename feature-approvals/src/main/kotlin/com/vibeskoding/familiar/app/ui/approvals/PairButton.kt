package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** One of the two buttons of a card. */
internal class PairButton(val label: String, val enabled: Boolean, val onClick: () -> Unit)

/**
 * The one pair of buttons that ends every card: the same height, the same type, no icon (US-035.9). Each is as wide as
 * its text (DEC-163), and the second one moves below the first when both do not fit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ButtonPair(first: PairButton, second: PairButton, weight: ButtonWeight = ButtonWeight.Primary) {
    val gap = SpacingTokens.cardButtonGap.toComposeDp()
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap, Alignment.End)) {
        OneOfTwo(first, ButtonWeight.Quiet)
        OneOfTwo(second, weight)
    }
}

/** The focus leaves the pair with the press, so a key that is still down cannot press the next card. */
@Composable
private fun OneOfTwo(button: PairButton, weight: ButtonWeight) {
    val focus = LocalFocusManager.current
    FamiliarButton(
        label = button.label,
        onClick = {
            button.onClick()
            focus.clearFocus()
        },
        weight = weight,
        enabled = button.enabled,
    )
}
