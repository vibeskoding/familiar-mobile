package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vibeskoding.familiar.core.design.BarTokens
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.OverlayTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.layout.Area
import com.vibeskoding.familiar.core.layout.WidthClass
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A panel over the screen with a title and a close button: at the bottom edge of a narrow window, in the middle of a
 * wider one. Esc, Back and a tap outside close it too. [content] scrolls itself when it can be long; it gets at most
 * the height that is left.
 */
@Composable
fun ContentSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    OverlayPanel(title, onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = BarTokens.sheetHead.toComposeDp())
                .padding(start = SpacingTokens.edge.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarText(title, Modifier.weight(1f).semantics { heading() }, TextRole.Row, maxLines = 2)
            IconAction(UiAction.Close, stringResource(R.string.system_close), onDismiss)
        }
        content()
    }
}

/** The window, scrim and box that sheets and dialogs share. In a folded window the box stays in one half. */
@Composable
internal fun OverlayPanel(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val palette = FamiliarTheme.palette
    val window = currentWindowShape()
    val area = window.overlayArea
    val isCompact = WidthClass.of(area.across.size) == WidthClass.Compact
    val corner = ShapeTokens.box.toComposeDp()
    val shape = if (isCompact) RoundedCornerShape(topStart = corner, topEnd = corner) else boxShape
    val cap = if (isCompact) CapTokens.bottomSheet else CapTokens.dialog
    val margin = SpacingTokens.edgeWide.at(FamiliarTheme.density)
    val height = minOf(window.height * OverlayTokens.SHEET_HEIGHT_SHARE, area.down.size - margin)
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize()) {
            Scrim(onDismiss)
            Box(Modifier.at(area), if (isCompact) Alignment.BottomCenter else Alignment.Center) {
                Column(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(sidesOf(area)))
                        .widthIn(max = cap.toComposeDp())
                        .heightIn(max = height.toComposeDp())
                        .fillMaxWidth()
                        .background(palette.surface.background.toColor(), shape)
                        .semantics { paneTitle = title }
                        .onEscape(onDismiss),
                    content = content,
                )
            }
        }
    }
}

/** Esc closes the panel wherever the focus is in it; a key that is held down does so once. */
private fun Modifier.onEscape(action: () -> Unit): Modifier = onKeyEvent { event ->
    val isEscape = event.key == Key.Escape
    if (isEscape && event.type == KeyEventType.KeyUp) action()
    isEscape
}

private fun Modifier.at(area: Area): Modifier = this
    .offset(area.across.start.toComposeDp(), area.down.start.toComposeDp())
    .size(area.across.size.toComposeDp(), area.down.size.toComposeDp())

/** The half after a hinge touches the edges of the window everywhere but at the hinge. */
private fun sidesOf(area: Area): WindowInsetsSides {
    var sides = WindowInsetsSides.Bottom + WindowInsetsSides.End
    if (area.down.start <= Dp.of(0)) sides += WindowInsetsSides.Top
    if (area.across.start <= Dp.of(0)) sides += WindowInsetsSides.Start
    return sides
}

/** The dimmed screen behind a panel. A screen reader closes the panel with its own Close button, so it skips this. */
@Composable
private fun Scrim(onTap: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize()
            .background(FamiliarTheme.palette.surface.scrim.toColor())
            .clickable(interaction, indication = null, onClick = onTap)
            .clearAndSetSemantics { },
    )
}
