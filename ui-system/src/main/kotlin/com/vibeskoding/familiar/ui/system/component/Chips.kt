package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A small label that acts: a filter, an attached file, the model in use. */
@Composable
fun Chip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: FamiliarIcon? = null,
    selected: Boolean = false,
) {
    val palette = FamiliarTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val colour = if (selected) palette.accent.accent else palette.surface.foregroundMuted
    Row(
        modifier = modifier
            .clip(boxShape)
            .focusEdge(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .defaultMinSize(minHeight = ControlTokens.chip.toComposeDp())
            .padding(horizontal = SpacingTokens.s2.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { FamiliarIconImage(it, label = null, colour = colour) }
        FamiliarText(label, role = TextRole.Meta, colour = colour, maxLines = 1)
    }
}

/** One choice of a [SegmentedRow]; [key] is what the caller stores. */
@Immutable
data class Segment(val key: String, val label: String)

/** Two to about five choices side by side, one of them chosen; it scrolls sideways when they do not fit. */
@Composable
fun SegmentedRow(segments: List<Segment>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val palette = FamiliarTheme.palette
    Row(
        modifier = modifier
            .background(palette.surface.surface.toColor(), boxShape)
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(SpacingTokens.s1.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
    ) {
        segments.forEach { segment ->
            val chosen = segment.key == selected
            val interaction = remember(segment.key) { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .background(if (chosen) palette.surface.background.toColor() else Color.Transparent, boxShape)
                    .focusEdge(interaction)
                    .selectable(chosen, interaction, indication = null, role = Role.RadioButton) {
                        onSelect(segment.key)
                    }
                    .defaultMinSize(minHeight = RowTokens.cardOption.toComposeDp())
                    .padding(horizontal = SpacingTokens.s2.toComposeDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val colour = if (chosen) palette.accent.accent else palette.surface.foreground
                FamiliarText(segment.label, role = TextRole.Body, colour = colour, maxLines = 1)
            }
        }
    }
}
