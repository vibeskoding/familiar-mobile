package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A page of its own in place of the whole app, such as a question before it can start; it scrolls when it is long. */
@Composable
fun CentredPage(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val surface = FamiliarTheme.palette.surface.background.toColor()
    Box(modifier.fillMaxSize().background(surface).safeDrawingPadding(), Alignment.Center) {
        val gap = Arrangement.spacedBy(SpacingTokens.section.toComposeDp())
        val scroll = Modifier.widthIn(max = CapTokens.content.toComposeDp()).verticalScroll(rememberScrollState())
        Column(scroll.padding(SpacingTokens.s6.toComposeDp()), gap, Alignment.CenterHorizontally, content)
    }
}
