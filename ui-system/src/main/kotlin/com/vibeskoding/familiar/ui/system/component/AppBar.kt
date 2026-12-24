package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The bar of a screen: back (when [onBack] is given), the [title] with an optional second line, the few [actions] used
 * most, and the rest under "More actions".
 */
@Composable
fun AppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    more: List<MenuEntry> = emptyList(),
    actions: @Composable RowScope.() -> Unit = {},
) {
    PaneBar(modifier) {
        onBack?.let { BackAction(it) }
        val start = if (onBack == null) SpacingTokens.edge else SpacingTokens.tight
        Column(Modifier.weight(1f).padding(start = start.toComposeDp())) {
            FamiliarText(title, Modifier.semantics { heading() }, TextRole.Row, maxLines = 1)
            val muted = FamiliarTheme.palette.surface.foregroundMuted
            subtitle?.let { FamiliarText(it, role = TextRole.Meta, colour = muted, maxLines = 1) }
        }
        actions()
        MoreActions(more)
    }
}
