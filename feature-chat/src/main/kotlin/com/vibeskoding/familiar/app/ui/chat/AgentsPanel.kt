package com.vibeskoding.familiar.app.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.AgentLine
import com.vibeskoding.familiar.app.presentation.chat.AgentPlace
import com.vibeskoding.familiar.app.presentation.chat.AgentsState
import com.vibeskoding.familiar.app.presentation.chat.Working
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.transcript.AgentCount
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.NoticeAction
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** What a person can do in the agents panel. */
@Immutable
class AgentsActions(
    val onClose: () -> Unit,
    val onList: () -> Unit,
    val onOpen: (AgentId) -> Unit,
    val onToggle: (String) -> Unit,
    val onShowAllCalls: () -> Unit,
    val onRetry: () -> Unit,
    val onOpenLink: (String) -> Unit = {},
)

/** The main agent as the first row of the panel: the [title] of the session and what its turn does. */
@Immutable
data class MainAgent(val title: String, val working: Working?)

/** The agents of a session over its chat: the list of them or, at one [place], what that agent does (SC-85). */
@Composable
fun AgentsPanel(place: AgentPlace, state: AgentsState, main: MainAgent, actions: AgentsActions, now: () -> Long) {
    when (place) {
        AgentPlace.Closed -> Unit

        AgentPlace.List -> ContentSheet(stringResource(R.string.chat_agents_title), actions.onClose) {
            AgentList(state, main, actions, now)
        }

        is AgentPlace.One -> ContentSheet(
            place.detail.agent?.title.orEmpty().ifEmpty { stringResource(R.string.chat_agent_untitled) },
            actions.onClose,
        ) {
            BackHandler(onBack = actions.onList)
            GoesBackOnEscape(actions.onList) { AgentWorkView(place.detail, actions, now) }
        }
    }
}

/** Esc goes one step back here; the panel itself would close. */
@Composable
private fun ColumnScope.GoesBackOnEscape(onBack: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier.weight(1f, fill = false).onPreviewKeyEvent { event ->
            val isEscape = event.key == Key.Escape
            if (isEscape && event.type == KeyEventType.KeyUp) onBack()
            isEscape
        },
    ) { content() }
}

@Composable
private fun ColumnScope.AgentList(state: AgentsState, main: MainAgent, actions: AgentsActions, now: () -> Long) {
    when (state) {
        AgentsState.Loading -> PanelNotice(stringResource(R.string.chat_agents_loading))

        is AgentsState.Failed -> PanelProblem(stringResource(textOf(state.problem)), actions.onRetry)

        is AgentsState.Content -> {
            PanelNotice(countText(state.count))
            state.problem?.let { PanelNotice(stringResource(textOf(it))) }
            var isWhole by rememberSaveable { mutableStateOf(false) }
            val time by rememberTime(now)
            LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                item(MAIN_KEY) { MainRow(main, time) }
                agents(if (isWhole) state.all else state.first, actions.onOpen) { time }
                val hidden = state.all.size - state.first.size
                if (hidden > 0 && !isWhole) {
                    item(EARLIER_KEY) {
                        FamiliarButton(
                            pluralStringResource(R.plurals.chat_agents_earlier, hidden, hidden),
                            onClick = { isWhole = true },
                            Modifier.padding(SpacingTokens.padding.toComposeDp()),
                        )
                    }
                }
            }
        }
    }
}

private const val MAIN_KEY = "main"
private const val EARLIER_KEY = "earlier"

private fun LazyListScope.agents(lines: List<AgentLine>, onOpen: (AgentId) -> Unit, now: () -> Long) =
    items(lines, key = { "agent-${it.id}" }) { AgentRowView(it, now(), onOpen) }

/** "3 agents · 1 running"; a session without agents says so. */
@Composable
internal fun countText(count: AgentCount): String {
    if (count.total == 0) return stringResource(R.string.chat_agents_none)
    val all = pluralStringResource(R.plurals.chat_working_agents, count.total, count.total)
    val running = pluralStringResource(R.plurals.chat_group_running, count.running, count.running)
    return if (count.running == 0) all else all + SEPARATOR + running
}

@Composable
internal fun PanelNotice(text: String) = Notice(
    text,
    Modifier.padding(horizontal = SpacingTokens.s2.toComposeDp())
        .semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
internal fun PanelProblem(text: String, onRetry: () -> Unit) {
    NoticeLine(
        text = text,
        tone = NoticeTone.Error,
        modifier = Modifier.padding(SpacingTokens.padding.toComposeDp()),
        action = NoticeAction(stringResource(R.string.chat_retry), onRetry),
    )
}
