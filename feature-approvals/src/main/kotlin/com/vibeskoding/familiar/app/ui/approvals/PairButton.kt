package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** One of the two buttons of a card. */
internal class PairButton(val label: String, val enabled: Boolean, val onClick: () -> Unit)

/** The one pair of buttons that ends every card: the same size, the same type, no icon (US-035.9). */
@Composable
internal fun ButtonPair(first: PairButton, second: PairButton, weight: ButtonWeight = ButtonWeight.Primary) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(SpacingTokens.s2.toComposeDp())) {
        Half(first, ButtonWeight.Quiet)
        Half(second, weight)
    }
}

/** The focus leaves the pair with the press, so a key that is still down cannot press the next card. */
@Composable
private fun RowScope.Half(button: PairButton, weight: ButtonWeight) {
    val focus = LocalFocusManager.current
    FamiliarButton(
        label = button.label,
        onClick = {
            button.onClick()
            focus.clearFocus()
        },
        modifier = Modifier.weight(1f),
        weight = weight,
        enabled = button.enabled,
    )
}
