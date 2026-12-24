package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The one header of a box of code, a drawn block and a document card: its [name], a file, a language or a format, at
 * the left and its [actions] at the right (US-198.5). The name may come from the computer; hidden characters show.
 */
@Composable
fun BlockHeader(name: String?, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(start = SpacingTokens.padding.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarText(
            text = name?.let { visibleText(it).text }.orEmpty(),
            modifier = Modifier.weight(1f),
            role = TextRole.Meta,
            colour = FamiliarTheme.palette.surface.foregroundMuted,
            maxLines = 1,
        )
        actions()
    }
}
