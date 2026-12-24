package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.vibeskoding.familiar.core.design.PointerTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The name of an icon button beside it, once a mouse rests on it (US-132.1). A click ends it until the mouse comes
 * back. A screen reader reads the name of the button itself, so this one stays silent.
 */
@Composable
internal fun Tooltip(label: String, interactions: InteractionSource) {
    val isHovered by interactions.collectIsHoveredAsState()
    var isShown by remember { mutableStateOf(false) }
    LaunchedEffect(isHovered) {
        isShown = false
        if (isHovered) {
            isShown = withTimeoutOrNull(PointerTokens.tooltipDelay.value) { interactions.awaitPress() } == null
            if (isShown) interactions.awaitPress()
            isShown = false
        }
    }
    if (isShown) {
        val palette = FamiliarTheme.palette
        Popup(besideAnchor(), properties = PopupProperties(focusable = false)) {
            Box(
                Modifier
                    .clearAndSetSemantics { }
                    .background(palette.surface.surfaceVariant.toColor(), boxShape)
                    .border(edgeWidth(focused = false), palette.surface.border.toColor(), boxShape)
                    .padding(SpacingTokens.inline.toComposeDp(), SpacingTokens.tight.toComposeDp()),
            ) {
                FamiliarText(label, role = TextRole.Meta)
            }
        }
    }
}

private suspend fun InteractionSource.awaitPress() = interactions.first { it is PressInteraction.Press }
