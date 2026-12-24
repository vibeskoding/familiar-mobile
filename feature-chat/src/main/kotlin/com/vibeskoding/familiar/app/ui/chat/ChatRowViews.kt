package com.vibeskoding.familiar.app.ui.chat

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.PointKind
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.quoteRuns
import com.vibeskoding.familiar.ui.system.render.LocalDocumentCards
import com.vibeskoding.familiar.ui.system.render.MarkdownBlockView
import com.vibeskoding.familiar.ui.system.render.PlainText
import com.vibeskoding.familiar.ui.system.render.ReplyCopies
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** What the person sent, exactly as typed, in a box at the end side. */
@Composable
internal fun MessageView(row: ChatRow.Message) {
    val label = stringResource(R.string.chat_from_you)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = SpacingTokens.s7.toComposeDp())
            .semantics { contentDescription = label },
        Alignment.CenterEnd,
    ) {
        SelectionContainer(
            Modifier
                .background(
                    FamiliarTheme.palette.surface.surfaceVariant.toColor(),
                    RoundedCornerShape(ShapeTokens.box.toComposeDp()),
                )
                .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.rowPad.toComposeDp()),
        ) { Typed(row.text) }
    }
}

/** A message as typed, except that its lines that start with `>` stand as quotes (US-204.3). */
@Composable
private fun Typed(text: String) {
    val runs = remember(text) { quoteRuns(text) }
    val edge = FamiliarTheme.palette.surface.border.toColor()
    Column {
        runs.forEach { run ->
            if (run.isQuoted) {
                val width = SpacingTokens.s1.toComposeDp() / 2
                val bar = Modifier.drawBehind {
                    val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width.toPx()
                    drawRect(edge, Offset(left, 0f), Size(width.toPx(), size.height))
                }
                PlainText(run.text, bar.padding(start = SpacingTokens.s2.toComposeDp()))
            } else {
                PlainText(run.text)
            }
        }
    }
}

/** What the agent wrote stands without a box. */
@Composable
internal fun ReplyView(row: ChatRow.Reply, onLink: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        CompositionLocalProvider(LocalDocumentCards provides true) {
            SelectionContainer { MarkdownBlockView(row.block, onLink, Modifier.fillMaxWidth()) }
        }
        row.source?.let { ReplyCopies(it) }
    }
}

@Composable
internal fun AttachedView(row: ChatRow.Attached) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        if (row.pictures > 0) Notice(picturesText(row.pictures))
        row.files.forEach { Notice(it) }
    }
}

@Composable
internal fun picturesText(count: Int): String = pluralStringResource(R.plurals.chat_pictures, count, count)

@Composable
internal fun sizeText(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
internal fun FailureView(row: ChatRow.Failure) =
    NoticeLine(row.text.ifBlank { stringResource(R.string.chat_failure_empty) }, NoticeTone.Error)

@Composable
internal fun PointView(row: ChatRow.Point) {
    val text = when (row.kind) {
        PointKind.Interrupted -> R.string.chat_point_interrupted
        PointKind.Unsupported -> R.string.chat_point_unsupported
        PointKind.RewoundEnd -> R.string.chat_point_rewound_end
    }
    NoticeLine(stringResource(text), NoticeTone.Info)
}

@Composable
internal fun LargeView(row: ChatRow.Large) = Notice(stringResource(R.string.chat_large_item, sizeText(row.bytes)))
