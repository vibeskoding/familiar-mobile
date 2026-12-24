package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.core.design.OverlayTokens
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A row that opens something. [selected] fills the row, for a list that stays beside what it opens; a list of choices
 * marks the current one with a check in [trailing] instead, never both. [trailing] holds a value, a mark or a "More
 * actions" button.
 */
@Composable
fun ActionRow(
    texts: RowTexts,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    val fill = if (selected) FamiliarTheme.palette.surface.surfaceVariant.toColor() else Color.Transparent
    RowFrame(
        texts = texts,
        modifier = modifier
            .background(fill)
            .focusEdge(interaction)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick),
        trailing = trailing,
    )
}

/** A row that turns something on or off; the whole row is the target. */
@Composable
fun SwitchRow(
    texts: RowTexts,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ToggleRow(texts, ToggleState(checked, enabled, Role.Switch), onChange, modifier) { SwitchMark(checked) }
}

/** A row with a tick box, for choosing several of a list. */
@Composable
fun CheckRow(
    texts: RowTexts,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ToggleRow(texts, ToggleState(checked, enabled, Role.Checkbox), onChange, modifier) { CheckMark(checked) }
}

/** The name of a group of rows; a screen reader can jump to it. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    FamiliarText(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = OverlayTokens.menuSection.toComposeDp())
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(horizontal = SpacingTokens.edge.toComposeDp())
            .semantics { heading() },
        role = TextRole.Section,
        colour = FamiliarTheme.palette.surface.foregroundMuted,
    )
}

private class ToggleState(val checked: Boolean, val enabled: Boolean, val role: Role)

@Composable
private fun ToggleRow(
    texts: RowTexts,
    state: ToggleState,
    onChange: (Boolean) -> Unit,
    modifier: Modifier,
    mark: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    RowFrame(
        texts = texts,
        modifier = modifier
            .focusEdge(interaction)
            .toggleable(state.checked, interaction, LocalIndication.current, state.enabled, state.role, onChange)
            .alpha(if (state.enabled) 1f else DISABLED_ALPHA),
        trailing = { mark() },
    )
}

/** The layout of every row: icon, one or two lines that wrap with large text, then the end part. */
@Composable
private fun RowFrame(texts: RowTexts, modifier: Modifier, trailing: @Composable RowScope.() -> Unit) {
    val palette = FamiliarTheme.palette
    val height = if (texts.help == null) RowTokens.oneLine else RowTokens.twoLine
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = height.toComposeDp())
            .padding(SpacingTokens.edge.toComposeDp(), SpacingTokens.tight.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.rowIcon.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        texts.icon?.let { FamiliarIconImage(it, label = null, colour = palette.surface.foregroundMuted) }
        Column(Modifier.weight(1f)) {
            FamiliarText(texts.title, role = TextRole.Row)
            texts.help?.let { FamiliarText(it, role = TextRole.Meta, colour = palette.surface.foregroundMuted) }
        }
        trailing()
    }
}

/** A ring while the element has the keyboard focus. */
@Composable
internal fun Modifier.focusEdge(interaction: MutableInteractionSource): Modifier {
    val focused by interaction.collectIsFocusedAsState()
    val colour = if (focused) FamiliarTheme.palette.accent.focus.toColor() else Color.Transparent
    return border(edgeWidth(focused), colour)
}
