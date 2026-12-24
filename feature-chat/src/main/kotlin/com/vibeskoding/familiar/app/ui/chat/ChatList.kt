package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.ChatState
import com.vibeskoding.familiar.app.presentation.chat.Older
import com.vibeskoding.familiar.app.presentation.chat.linkTarget
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/** Older messages are read when this few rows are left above the screen. */
private const val ROWS_AHEAD = 10

private const val END_KEY = "end"
private const val OLDER_KEY = "older"

/**
 * The messages, newest at the bottom, and the [end] under them. The list is laid out from its end: it opens at the
 * newest message, and older rows that arrive above do not move what the person reads.
 */
@Composable
internal fun ChatList(content: ChatState.Content, actions: ChatActions, end: @Composable () -> Unit) {
    val list = rememberLazyListState()
    val rows = content.rows
    LoadOlderNearTheTop(list, content.older, actions.onLoadOlder)
    Box(Modifier.widthIn(max = CapTokens.content.toComposeDp()), Alignment.BottomCenter) {
        Rows(list, content, actions, end)
        AnnounceNewMessages(rows, Modifier.align(Alignment.BottomEnd))
        JumpToLatest(list, rows, Modifier.padding(SpacingTokens.gapBlock.toComposeDp()))
    }
}

@Composable
private fun Rows(list: LazyListState, content: ChatState.Content, actions: ChatActions, end: @Composable () -> Unit) {
    val rows = content.rows
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    asked?.let { target -> LinkDialog(linkTarget(target), actions.onOpenLink, onDone = { asked = null }) }
    val onRow = remember(actions) { RowActions(actions.onToggle, onLink = { asked = it }, onAgent = actions.onAgent) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(SpacingTokens.padding.toComposeDp()),
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.gapBlock.toComposeDp(), Alignment.Top),
    ) {
        item(END_KEY) { Column(Modifier.fillMaxWidth()) { end() } }
        items(
            count = rows.size,
            key = { rows[rows.lastIndex - it].key },
            contentType = { rows[rows.lastIndex - it]::class },
        ) {
            val row = rows[rows.lastIndex - it]
            ChatRowView(row, content.contextWindow, onRow)
        }
        item(OLDER_KEY) { OlderRow(content.older, actions.onLoadOlder) }
    }
}

/** A failed read waits for the person; every other page is asked for when the top comes near. */
@Composable
private fun LoadOlderNearTheTop(list: LazyListState, older: Older, onLoadOlder: () -> Unit) {
    val load by rememberUpdatedState(onLoadOlder)
    LaunchedEffect(list, older) {
        if (older != Older.More) return@LaunchedEffect
        snapshotFlow {
            val layout = list.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()
            last != null && last.index >= layout.totalItemsCount - ROWS_AHEAD
        }.distinctUntilChanged().filter { it }.collect { load() }
    }
}

@Composable
private fun OlderRow(older: Older, onLoadOlder: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        when (older) {
            Older.None -> Unit

            Older.More -> FamiliarButton(stringResource(R.string.chat_older_load), onLoadOlder)

            Older.Loading -> Notice(stringResource(R.string.chat_older_loading))

            Older.Failed -> {
                Notice(stringResource(R.string.chat_older_failed))
                FamiliarButton(stringResource(R.string.chat_retry), onLoadOlder)
            }
        }
    }
}

/** What a person can do in a row: open or close a step, follow a link, look at an agent. */
@Immutable
internal class RowActions(val onToggle: (String) -> Unit, val onLink: (String) -> Unit, val onAgent: (AgentId) -> Unit)

@Composable
internal fun ChatRowView(row: ChatRow, contextWindow: Long?, actions: RowActions) {
    when (row) {
        is ChatRow.Message -> MessageView(row)
        is ChatRow.Reply -> ReplyView(row, actions.onLink)
        is ChatRow.Attached -> AttachedView(row)
        is ChatRow.Step -> StepView(row, actions)
        is ChatRow.Group -> GroupView(row, actions.onToggle)
        is ChatRow.Compacted -> CompactedView(row, contextWindow, actions.onToggle)
        is ChatRow.ShowAll -> ShowAllView(row, actions.onToggle)
        is ChatRow.Detail -> DetailView(row)
        is ChatRow.Output -> OutputView(row)
        is ChatRow.DiffHead -> DiffHeadView(row, actions.onToggle)
        is ChatRow.Diff -> DiffView(row)
        is ChatRow.ResultNote -> ResultNoteView(row)
        is ChatRow.Failure -> FailureView(row)
        is ChatRow.Rewound -> RewoundView(row, actions.onToggle)
        is ChatRow.Point -> PointView(row)
        is ChatRow.Large -> LargeView(row)
    }
}
