package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.ChatState
import com.vibeskoding.familiar.app.presentation.chat.Older
import com.vibeskoding.familiar.app.presentation.chat.continues
import com.vibeskoding.familiar.app.presentation.chat.linkTarget
import com.vibeskoding.familiar.core.design.BarTokens
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.currentWindowShape
import com.vibeskoding.familiar.ui.system.render.chatGap
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/** Older messages are read when this few rows are left above the screen. */
private const val ROWS_AHEAD = 10

private const val OLDER_KEY = "older"

/** How long a block that arrives takes to show (US-140.8); the system setting against animations shortens it. */
private const val FADE_IN_MILLIS = 160

/**
 * The messages, newest at the bottom, and the [end] under them. The list is laid out from its end: it opens at the
 * newest message, and older rows that arrive above do not move what the person reads.
 */
@Composable
internal fun ChatList(
    content: ChatState.Content,
    actions: ChatActions,
    scroll: TurnScroll,
    end: @Composable () -> Unit,
) {
    val list = scroll.list
    val rows = content.rows
    scroll.show(rows, actions.onLoadOlder)
    SideEffect { scroll.keepPlace() }
    LaunchedEffect(scroll) { snapshotFlow { list.layoutInfo.visibleItemsInfo }.collect(scroll::measured) }
    LaunchedEffect(scroll) {
        snapshotFlow { list.isScrollInProgress }.filter { it }.collect { scroll.held.release() }
    }
    LoadOlderNearTheTop(list, content.older, actions.onLoadOlder)
    val isLow = currentWindowShape().height <= BarTokens.compactHeightMax
    val isTyping = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Box(Modifier.widthIn(max = CapTokens.content.toComposeDp()), Alignment.BottomCenter) {
        Rows(scroll, content, actions, end)
        AnnounceNewMessages(rows, Modifier.align(Alignment.BottomEnd))
        PinnedMessage(scroll, if (isLow) LOW_WINDOW_STRIP else TALL_WINDOW_STRIP, Modifier.align(Alignment.TopCenter))
        // A low window with the keyboard open has no room to spare (US-140.4).
        if (!(isLow && isTyping)) {
            TurnButtons(
                scroll = scroll,
                hasOlder = content.older == Older.More,
                unread = unreadMessages(list, rows),
                modifier = Modifier.padding(SpacingTokens.gapBlock.toComposeDp()),
            )
        }
    }
}

@Composable
private fun Rows(scroll: TurnScroll, content: ChatState.Content, actions: ChatActions, end: @Composable () -> Unit) {
    val rows = content.rows
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    asked?.let { target -> LinkDialog(linkTarget(target), actions.onOpenLink, onDone = { asked = null }) }
    val onRow = remember(actions) { RowActions(actions.onToggle, onLink = { asked = it }, onAgent = actions.onAgent) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = scroll.list,
        contentPadding = PaddingValues(SpacingTokens.padding.toComposeDp()),
        reverseLayout = true,
    ) {
        item(END_KEY) {
            Column(Modifier.fillMaxWidth().gapAbove()) {
                end()
                Spacer(Modifier.height(with(LocalDensity.current) { scroll.held.spaceUnder.toDp() }))
            }
        }
        items(
            count = rows.size,
            key = { rows[rows.lastIndex - it].key },
            contentType = { rows[rows.lastIndex - it]::class },
        ) {
            val row = rows[rows.lastIndex - it]
            val held = remember(onRow, row.key) { onRow.holding { scroll.hold(row.key) } }
            val fadeIn = Modifier.animateItem(tween(FADE_IN_MILLIS), placementSpec = null, fadeOutSpec = null)
            Box(fadeIn) { ChatRowBelow(rows.getOrNull(rows.lastIndex - it - 1), row, content.contextWindow, held) }
        }
        item(OLDER_KEY) { OlderRow(content.older, actions.onLoadOlder) }
    }
}

/** The gap that keeps a row from the one above it. A row that draws nothing takes no room at all. */
@Composable
internal fun Modifier.gapAbove(): Modifier {
    val gap = chatGap()
    return layout { measurable, limits ->
        val placed = measurable.measure(limits)
        val above = if (placed.height == 0) 0 else gap.roundToPx()
        layout(placed.width, placed.height + above) { placed.placeRelative(0, above) }
    }
}

/** [row] under [above], which it may go on with. */
@Composable
internal fun ChatRowBelow(above: ChatRow?, row: ChatRow, contextWindow: Long?, actions: RowActions) {
    Box(if (row.continues(above)) Modifier else Modifier.gapAbove()) { ChatRowView(row, contextWindow, actions) }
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
internal class RowActions(
    val onToggle: (String) -> Unit,
    val onLink: (String) -> Unit,
    val onAgent: (AgentId) -> Unit,
) {
    /** These actions, but [first] runs before a step opens or closes. */
    fun holding(first: () -> Unit): RowActions = RowActions(
        onToggle = { key ->
            first()
            onToggle(key)
        },
        onLink = onLink,
        onAgent = onAgent,
    )
}

@Composable
private fun ChatRowView(row: ChatRow, contextWindow: Long?, actions: RowActions) {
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
