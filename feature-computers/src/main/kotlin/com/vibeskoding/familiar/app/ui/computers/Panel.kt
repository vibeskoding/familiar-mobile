package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A page in a pane under the shared bar with its [title], the way back and [barActions]. The body is at most as wide as
 * a form is readable, centred, with one scroller, and its [actions] are pinned below it, so the main action stays in
 * reach at every window size. A question that must be read in full has a [heading]: the bar cuts a long title.
 */
@Composable
internal fun Panel(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    heading: String? = null,
    barActions: @Composable RowScope.() -> Unit = {},
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        AppBar(title, onBack = onBack, actions = barActions)
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.TopCenter) {
            val inset = SpacingTokens.edgeWide.toComposeDp()
            Column(Modifier.widthIn(max = CapTokens.dialog.toComposeDp()).padding(inset)) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(SpacingTokens.section.toComposeDp()),
                ) {
                    heading?.let { FamiliarText(it, Modifier.semantics { heading() }, TextRole.Title) }
                    content()
                }
                PanelActions(actions)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PanelActions(actions: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = SpacingTokens.block.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.cardButtonGap.toComposeDp(), Alignment.End),
    ) { actions() }
}
