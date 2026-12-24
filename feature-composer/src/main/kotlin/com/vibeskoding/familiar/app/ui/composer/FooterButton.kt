package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A button in the 36 dp footer of the message box. It is drawn in the height of the row; Compose extends its touch area
 * to 48 dp above and below.
 */
@Composable
internal fun FooterButton(
    icon: FamiliarIcon,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: FooterTone = FooterTone.Quiet,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val main = tone == FooterTone.Main && enabled
    val focus = FamiliarTheme.palette.accent.focus.toColor()
    Box(
        modifier = modifier
            .size(ControlTokens.composerFooter.toComposeDp())
            .clip(RoundedCornerShape(ShapeTokens.box.toComposeDp()))
            .background(if (main) FamiliarTheme.palette.accent.accent.toColor() else Color.Transparent)
            .border(SpacingTokens.s1.toComposeDp() / 2, if (focused) focus else Color.Transparent)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        FamiliarIconImage(icon, label, colour = iconColour(tone, enabled), size = IconTokens.bar)
    }
}

@Composable
private fun iconColour(tone: FooterTone, enabled: Boolean): Argb {
    val palette = FamiliarTheme.palette
    return when {
        !enabled -> palette.surface.foregroundMuted
        tone == FooterTone.Main -> palette.accent.onAccent
        tone == FooterTone.Danger -> palette.accent.danger
        else -> palette.surface.foreground
    }
}
