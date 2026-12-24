package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

internal const val DISABLED_ALPHA = 0.5f

/** The corner shape of every box. */
internal val boxShape = RoundedCornerShape(ShapeTokens.box.toComposeDp())

/** A box has a hairline edge, and a thick one while it has the focus. */
internal fun edgeWidth(focused: Boolean): Dp = if (focused) ShapeTokens.focusEdge.toComposeDp() else Dp.Hairline

/** How much a button stands out. */
enum class ButtonWeight {
    /** The one main action of a panel. */
    Primary,
    Quiet,

    /** The action that deletes or ends something, in a question that asks first. */
    Danger,
}

/** A text button: 32 dp to see, 48 dp to touch. */
@Composable
fun FamiliarButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    weight: ButtonWeight = ButtonWeight.Quiet,
    enabled: Boolean = true,
    icon: FamiliarIcon? = null,
) {
    val palette = FamiliarTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val fill = if (weight == ButtonWeight.Primary) palette.accent.accent.toColor() else Color.Transparent
    val content = when (weight) {
        ButtonWeight.Primary -> palette.accent.onAccent
        ButtonWeight.Quiet -> palette.surface.foreground
        ButtonWeight.Danger -> palette.accent.danger
    }
    val edge = when {
        focused -> palette.accent.focus.toColor()
        weight == ButtonWeight.Primary -> fill
        weight == ButtonWeight.Danger -> content.toColor()
        else -> palette.surface.border.toColor()
    }
    Box(
        modifier = modifier
            .defaultMinSize(ControlTokens.hitTouch.toComposeDp(), ControlTokens.hitTouch.toComposeDp())
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(boxShape)
                .background(fill)
                .indication(interaction, LocalIndication.current)
                .border(edgeWidth(focused), edge, boxShape)
                .defaultMinSize(minHeight = ControlTokens.buttonVisual.toComposeDp())
                .padding(SpacingTokens.buttonPad.toComposeDp(), SpacingTokens.tight.toComposeDp()),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.inline.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.let { FamiliarIconImage(it, label = null, colour = content) }
            FamiliarText(label, role = TextRole.Row, colour = content, align = TextAlign.Center)
        }
    }
}

/** An icon button; the action picks the icon, and [label] is its accessible name. */
@Composable
fun IconAction(action: UiAction, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconAction(ActionIcons.of(action), label, onClick, modifier)
}

/** An icon button for an icon that is no menu action, such as going back. */
@Composable
fun IconAction(icon: FamiliarIcon, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconFace(icon, label, modifier) { interaction ->
        clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
    }
}

/**
 * An icon button that shows and hides something, such as the terminal beside the chat (DEC-71). While [pressed] it is
 * filled and tinted, and a screen reader hears that it is on.
 */
@Composable
fun IconToggle(action: UiAction, label: String, pressed: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = FamiliarTheme.palette
    val face = if (pressed) {
        IconColours(palette.accent.accent, palette.surface.surfaceVariant.toColor())
    } else {
        IconColours(palette.surface.foreground, Color.Transparent)
    }
    IconFace(ActionIcons.of(action), label, modifier, face) { interaction ->
        toggleable(pressed, interaction, indication = null, role = Role.Switch) { onClick() }
    }
}

private class IconColours(val icon: Argb, val fill: Color)

/** What every icon button looks like: 32 dp to see and 48 dp to touch; [act] makes it do something. */
@Composable
private fun IconFace(
    icon: FamiliarIcon,
    label: String,
    modifier: Modifier,
    face: IconColours = IconColours(FamiliarTheme.palette.surface.foreground, Color.Transparent),
    act: Modifier.(MutableInteractionSource) -> Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val ring = if (focused) FamiliarTheme.palette.accent.focus.toColor() else Color.Transparent
    Box(
        modifier = modifier
            .size(ControlTokens.hitTouch.toComposeDp())
            .clip(boxShape)
            .border(edgeWidth(focused = true), ring, boxShape)
            .act(interaction),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(ControlTokens.iconButtonVisual.toComposeDp())
                .clip(boxShape)
                .background(face.fill)
                .indication(interaction, LocalIndication.current),
        )
        FamiliarIconImage(icon, label, colour = face.icon, size = IconTokens.bar)
        Tooltip(label, interaction)
    }
}

/** Goes back; the arrow points to where reading starts, so it turns around in a right-to-left language. */
@Composable
fun BackAction(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val mirrored = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    IconAction(
        icon = FamiliarIcon.ArrowBack,
        label = stringResource(R.string.system_back),
        onClick = onBack,
        modifier = modifier.graphicsLayer { scaleX = mirrored },
    )
}
