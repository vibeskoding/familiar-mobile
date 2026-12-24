package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A titled page in a pane: at most as wide as a form is readable, centred, with one scroller, and its [actions] pinned
 * below it, so the main action stays in reach at every window size.
 */
@Composable
internal fun Panel(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = CapTokens.dialog.toComposeDp()).padding(SpacingTokens.s4.toComposeDp())) {
            Column(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp()),
            ) {
                FamiliarText(title, Modifier.semantics { heading() }, TextRole.Title)
                content()
            }
            PanelActions(actions)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelActions(actions: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = SpacingTokens.s2.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp(), Alignment.End),
    ) { actions() }
}
