package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vibeskoding.familiar.core.design.BarTokens
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.OverlayTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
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
                .padding(start = SpacingTokens.padding.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarText(title, Modifier.weight(1f).semantics { heading() }, TextRole.Row, maxLines = 2)
            IconAction(UiAction.Close, stringResource(R.string.system_close), onDismiss)
        }
        content()
    }
}

/** The window, scrim and box that sheets and dialogs share. */
@Composable
internal fun OverlayPanel(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val palette = FamiliarTheme.palette
    val compact = currentWidthClass() == WidthClass.Compact
    val corner = ShapeTokens.box.toComposeDp()
    val shape = if (compact) RoundedCornerShape(topStart = corner, topEnd = corner) else boxShape
    val cap = if (compact) CapTokens.bottomSheet else CapTokens.dialog
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize(), if (compact) Alignment.BottomCenter else Alignment.Center) {
            Scrim(onDismiss)
            Column(
                modifier = Modifier
                    .safeDrawingPadding()
                    .imePadding()
                    .widthIn(max = cap.toComposeDp())
                    .heightIn(max = windowHeight * OverlayTokens.SHEET_HEIGHT_SHARE)
                    .fillMaxWidth()
                    .background(palette.surface.background.toColor(), shape)
                    .semantics { paneTitle = title },
                content = content,
            )
        }
    }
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
