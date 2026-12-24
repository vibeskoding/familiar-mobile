package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerSlot
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** What stands around the text of a page: its [title], the way back and what just happened. */
internal class PageFrame(val title: String, val onBack: () -> Unit, val banners: List<Banner> = emptyList())

/** A page with one scroller and its [actions] below it, always in reach, and lines that stay readable when wide. */
@Composable
internal fun SetupPage(
    frame: PageFrame,
    actions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val gap = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp())
    val readable = Modifier.widthIn(max = CapTokens.dialog.toComposeDp()).fillMaxWidth()
    Column(modifier.fillMaxSize()) {
        AppBar(title = frame.title, onBack = frame.onBack)
        BannerSlot(frame.banners)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(readable.padding(SpacingTokens.s4.toComposeDp()), gap, content = content)
        }
        Box(Modifier.fillMaxWidth().padding(SpacingTokens.s4.toComposeDp()), Alignment.Center) {
            Box(readable) { actions() }
        }
    }
}
