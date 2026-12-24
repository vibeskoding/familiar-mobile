package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A sheet of this package: its [content] in one column that scrolls when the window is low. */
@Composable
internal fun ScrollingSheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ContentSheet(title, onClose) {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(SpacingTokens.padding.toComposeDp()),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
            content = content,
        )
    }
}
