package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.sessions.ListEvent
import com.vibeskoding.familiar.app.presentation.sessions.OutputPage
import com.vibeskoding.familiar.app.presentation.sessions.OutputState
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.TerminalText
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.render.OutputText
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** What a background session printed last, read only, with the ways on from here (US-097.3). */
@Composable
internal fun OutputSheet(page: OutputPage, actions: SessionListActions) {
    val close = { actions.onEvent(ListEvent.CloseOutput) }
    val title = stringResource(R.string.sessions_output_title, titleOf(page.session.row))
    val gap = SpacingTokens.s3.toComposeDp()
    ContentSheet(title, close) {
        Column(Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp()), Arrangement.spacedBy(gap)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { OutputBody(page.state) }
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap, Alignment.End)) {
                (page.state as? OutputState.Shown)?.let { shown ->
                    FamiliarButton(stringResource(R.string.sessions_output_copy), {
                        actions.onCopy(CopiedText.Sensitive(shown.text))
                    })
                }
                FamiliarButton(stringResource(R.string.sessions_output_terminal), {
                    close()
                    actions.onTerminal(page.session.ref)
                })
            }
        }
    }
}

@Composable
private fun OutputBody(state: OutputState) {
    when (state) {
        OutputState.Reading -> FamiliarText(stringResource(R.string.sessions_output_reading), role = TextRole.Meta)
        OutputState.Empty -> FamiliarText(stringResource(R.string.sessions_output_empty), role = TextRole.Meta)
        is OutputState.Unread -> FamiliarText(problemText(state.problem, LocalResources.current))
        is OutputState.Shown -> SelectionContainer { OutputText(TerminalText(state.text)) }
    }
}
