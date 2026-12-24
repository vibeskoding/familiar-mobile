package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.headlineOf
import com.vibeskoding.familiar.app.presentation.chat.messagesAfter
import com.vibeskoding.familiar.app.presentation.chat.newestLine
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.plainText
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.launch

/** Returns to the newest message and counts those that came while the person read further up; gone at the end. */
@Composable
internal fun JumpToLatest(list: LazyListState, rows: List<ChatRow>, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var readTo by rememberSaveable { mutableStateOf(rows.newestLine()) }
    // The list is laid out from its end, so "backward" is towards the newest message.
    val isAway = list.canScrollBackward
    LaunchedEffect(isAway, rows) { if (!isAway) readTo = rows.newestLine() }
    if (!isAway) return
    val unread = remember(rows, readTo) { rows.messagesAfter(readTo).size }
    val label = if (unread == 0) {
        stringResource(R.string.chat_jump)
    } else {
        pluralStringResource(R.plurals.chat_jump_unread, unread, unread)
    }
    FamiliarButton(label, { scope.launch { list.scrollToItem(0) } }, modifier, ButtonWeight.Primary)
}

/** Says each new message of the agent once to a screen reader. It draws nothing. */
@Composable
internal fun AnnounceNewMessages(rows: List<ChatRow>, modifier: Modifier = Modifier) {
    val openedAt = remember { rows.newestLine() }
    val newest = remember(rows) { rows.messagesAfter(openedAt).firstNotNullOfOrNull { it as? ChatRow.Reply } } ?: return
    val text = stringResource(R.string.chat_new_message, headlineOf(plainText(newest.block)))
    Spacer(
        modifier.size(SpacingTokens.s1.toComposeDp()).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = text
        },
    )
}
