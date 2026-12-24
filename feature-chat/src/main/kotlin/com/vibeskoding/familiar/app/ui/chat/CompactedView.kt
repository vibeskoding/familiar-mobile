package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.Expansion
import com.vibeskoding.familiar.core.format.LocalTimes
import com.vibeskoding.familiar.core.format.formatTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.StatusMark
import com.vibeskoding.familiar.ui.system.component.StatusShape
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import java.util.TimeZone

private const val MILLIS_PER_MINUTE = 60_000
private const val PERCENT = 100

/** Says that the conversation was compacted here, how full the context was and when; open, the tokens stand below. */
@Composable
internal fun CompactedView(row: ChatRow.Compacted, contextWindow: Long?, onToggle: (String) -> Unit) {
    val facts = row.facts
    val muted = FamiliarTheme.palette.surface.foregroundMuted
    val name = stringResource(if (facts.isAuto) R.string.chat_compacted_auto else R.string.chat_compacted)
    val share = facts.before?.let { before ->
        contextWindow?.takeIf { it >= before }?.let {
            stringResource(R.string.chat_compacted_share, (before * PERCENT / it).toInt(), formatTokens(it))
        }
    }
    val time = facts.atMillis?.let { at -> remember(at) { phoneTimes().time(at) } }
    Column {
        TimelineRow(row.key, row.expansion, onToggle) {
            StatusMark(StatusShape.Disc, FamiliarTheme.palette.state.saved)
            val text = listOfNotNull(name, share, time).joinToString(SEPARATOR)
            FamiliarText(text, Modifier.weight(1f), TextRole.Meta, muted)
        }
        if (row.expansion == Expansion.Open) {
            facts.before?.let { Notice(stringResource(R.string.chat_compacted_before, formatTokens(it))) }
            facts.after?.let { Notice(stringResource(R.string.chat_compacted_after, formatTokens(it))) }
        }
    }
}

private fun phoneTimes() = LocalTimes { at -> TimeZone.getDefault().getOffset(at) / MILLIS_PER_MINUTE }
