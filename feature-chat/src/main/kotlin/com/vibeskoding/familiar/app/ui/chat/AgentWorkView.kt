package com.vibeskoding.familiar.app.ui.chat

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.AgentDetail
import com.vibeskoding.familiar.app.presentation.chat.AgentLine
import com.vibeskoding.familiar.app.presentation.chat.AgentReport
import com.vibeskoding.familiar.app.presentation.chat.AgentWork
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.Older
import com.vibeskoding.familiar.app.presentation.chat.linkTarget
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.BackAction
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** One agent: its state and what it used, what it answered, what it was asked and its tool calls. */
@Composable
internal fun AgentWorkView(detail: AgentDetail, actions: AgentsActions, now: () -> Long) {
    Column(Modifier.fillMaxWidth()) {
        Head(detail.agent, actions.onList, now)
        when (val work = detail.work) {
            AgentWork.Loading -> PanelNotice(stringResource(R.string.chat_agents_loading))
            is AgentWork.Failed -> PanelProblem(stringResource(textOf(work.problem)), actions.onRetry)
            is AgentWork.Content -> Work(work, actions, Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun Head(agent: AgentLine?, onBack: () -> Unit, now: () -> Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BackAction(onBack)
        if (agent == null) return@Row
        val time by rememberTime(now)
        Column(Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AgentMark(agent.state)
                val facts = listOfNotNull(
                    stringResource(nameOf(agent.state)),
                    timeOf(agent, time),
                    tokensText(agent.tokens),
                    pluralStringResource(R.plurals.chat_agent_tools, agent.tools.toInt(), agent.tools),
                )
                FamiliarText(facts.joinToString(SEPARATOR), role = TextRole.Meta)
            }
            val kind = listOfNotNull(agent.type.ifEmpty { null }, agent.model).joinToString(SEPARATOR)
            if (kind.isNotEmpty()) FamiliarText(kind, role = TextRole.Meta, maxLines = 1)
        }
    }
}

@Composable
private fun Work(work: AgentWork.Content, actions: AgentsActions, modifier: Modifier) {
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    asked?.let { target -> LinkDialog(linkTarget(target), actions.onOpenLink, onDone = { asked = null }) }
    val chat = RowActions(actions.onToggle, onLink = { asked = it }, onAgent = actions.onOpen)
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(SpacingTokens.padding.toComposeDp()),
    ) {
        work.problem?.let { part("problem") { NoticeLine(stringResource(textOf(it)), NoticeTone.Error) } }
        section("report", R.string.chat_agent_report)
        when (val report = work.report) {
            AgentReport.Pending -> part("pending") { Notice(stringResource(R.string.chat_agent_report_pending)) }
            AgentReport.None -> part("none") { Notice(stringResource(R.string.chat_agent_report_none)) }
            is AgentReport.Written -> rows("report", report.rows, chat)
        }
        if (work.prompt.isNotEmpty()) section("prompt", R.string.chat_agent_prompt)
        rows("prompt", work.prompt, chat)
        part("calls") { CallsHead(work, actions.onShowAllCalls) }
        rows("call", work.calls, chat)
    }
}

private fun LazyListScope.section(key: String, @StringRes title: Int) = part("$key title") {
    FamiliarText(stringResource(title), Modifier.semantics { heading() }, TextRole.Row)
}

/** The same line can be the prompt and a call's, so [part] keeps their keys apart. */
private fun LazyListScope.rows(part: String, rows: List<ChatRow>, actions: RowActions) = items(
    count = rows.size,
    key = { "$part ${rows[it].key}" },
    contentType = { rows[it]::class },
) { ChatRowBelow(rows.getOrNull(it - 1), rows[it], contextWindow = null, actions) }

private fun LazyListScope.part(key: String, content: @Composable () -> Unit) =
    item(key) { Box(Modifier.gapAbove()) { content() } }

@Composable
private fun CallsHead(work: AgentWork.Content, onShowAll: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val text = stringResource(R.string.chat_agent_calls, work.shown, work.total)
        FamiliarText(text, Modifier.weight(1f).semantics { heading() }, TextRole.Row)
        when (work.older) {
            Older.None -> Unit
            Older.More -> FamiliarButton(stringResource(R.string.chat_agent_calls_all), onShowAll)
            Older.Loading -> Notice(stringResource(R.string.chat_older_loading))
            Older.Failed -> FamiliarButton(stringResource(R.string.chat_retry), onShowAll)
        }
    }
}
