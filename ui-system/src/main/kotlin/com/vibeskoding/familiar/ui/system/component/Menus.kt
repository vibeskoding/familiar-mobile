package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.OverlayTokens
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A menu next to the element it is placed in. It takes the focus; Esc, Back and a tap outside call [onDismiss]. A tap
 * on a row dismisses first and then runs the row, so the row may open the next overlay.
 */
@Composable
fun FamiliarMenu(entries: List<MenuEntry>, onDismiss: () -> Unit) {
    val palette = FamiliarTheme.palette
    val first = remember { FocusRequester() }
    Popup(besideAnchor(), onDismiss, PopupProperties(focusable = true)) {
        Column(
            modifier = Modifier
                .shadow(OverlayTokens.elevation.toComposeDp(), boxShape)
                .background(palette.surface.background.toColor(), boxShape)
                .border(edgeWidth(focused = false), palette.surface.border.toColor(), boxShape)
                .widthIn(OverlayTokens.menuMinWidth.toComposeDp(), CapTokens.menuMaxWidth.toComposeDp())
                .width(IntrinsicSize.Max)
                .heightIn(max = currentWindowShape().overlayArea.down.size.toComposeDp())
                .verticalScroll(rememberScrollState())
                .padding(vertical = SpacingTokens.tight.toComposeDp()),
        ) {
            entries.forEachIndexed { index, entry ->
                val place = if (index == 0) Modifier.focusRequester(first) else Modifier
                MenuRow(entry, onDismiss, place)
            }
        }
        LaunchedEffect(Unit) { if (entries.isNotEmpty()) first.requestFocus() }
    }
}

/** An icon button that opens a menu of [entries]. */
@Composable
fun MenuButton(action: UiAction, label: String, entries: List<MenuEntry>, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        IconAction(action, label, onClick = { open = true })
        if (open) FamiliarMenu(entries, onDismiss = { open = false })
    }
}

/** The one "More actions" button of a bar or a row. It is absent when there is nothing in it. */
@Composable
fun MoreActions(entries: List<MenuEntry>, modifier: Modifier = Modifier) {
    if (entries.isEmpty()) return
    MenuButton(UiAction.MoreActions, stringResource(R.string.system_more_actions), entries, modifier)
}

/** The place of a menu, in the half of a folded window that its anchor is in. */
@Composable
internal fun besideAnchor(): BesideAnchor {
    val fold = LocalFold.current ?: return BesideAnchor(hinge = null)
    return with(LocalDensity.current) {
        val start = fold.hinge.start.toComposeDp().roundToPx()
        BesideAnchor(HingePixels(fold.axis, start, fold.hinge.end.toComposeDp().roundToPx()))
    }
}

@Composable
private fun MenuRow(entry: MenuEntry, onDismiss: () -> Unit, modifier: Modifier) {
    val palette = FamiliarTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colour = when (entry.weight) {
        EntryWeight.Plain -> palette.surface.foreground
        EntryWeight.Danger -> palette.accent.danger
    }
    val role = if (entry.choice == EntryChoice.None) Role.Button else Role.RadioButton
    val run = {
        onDismiss()
        entry.onClick()
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(edgeWidth(focused), if (focused) palette.accent.focus.toColor() else Color.Transparent)
            .clickable(interaction, LocalIndication.current, enabled = entry.enabled, role = role, onClick = run)
            .semantics { if (entry.choice != EntryChoice.None) selected = entry.choice == EntryChoice.On }
            .alpha(if (entry.enabled) 1f else DISABLED_ALPHA)
            .defaultMinSize(minHeight = RowTokens.menuTouch.toComposeDp())
            .padding(horizontal = SpacingTokens.edge.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.rowIcon.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarIconImage(ActionIcons.of(entry.action), label = null, colour = colour)
        FamiliarText(entry.label, Modifier.weight(1f), TextRole.Body, colour)
        if (entry.choice == EntryChoice.On) {
            FamiliarIconImage(FamiliarIcon.Check, label = null, colour = palette.accent.accent)
        }
    }
}
