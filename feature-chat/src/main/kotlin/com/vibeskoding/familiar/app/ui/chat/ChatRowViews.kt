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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.DetailHeading
import com.vibeskoding.familiar.app.presentation.chat.PointKind
import com.vibeskoding.familiar.app.presentation.chat.Speaker
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.render.CodeInput
import com.vibeskoding.familiar.ui.system.render.CodeText
import com.vibeskoding.familiar.ui.system.render.MarkdownText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A prompt stands in a box at the end side; a reply is plain text. */
@Composable
internal fun MessageView(row: ChatRow.Message, onLink: (String) -> Unit) {
    when (row.speaker) {
        Speaker.Agent -> SelectionContainer { MarkdownText(row.text, onLink, Modifier.fillMaxWidth()) }

        Speaker.Person -> {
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
                        .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s2.toComposeDp()),
                ) { MarkdownText(row.text, onLink) }
            }
        }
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
private fun picturesText(count: Int): String = pluralStringResource(R.plurals.chat_pictures, count, count)

/** Exactly what the step holds: code font, hidden characters shown, never Markdown. */
@Composable
internal fun DetailView(row: ChatRow.Detail) {
    Column(Modifier.fillMaxWidth().padding(start = SpacingTokens.s6.toComposeDp())) {
        when (row.heading) {
            DetailHeading.None -> Unit
            DetailHeading.Field -> Notice(row.name)
            DetailHeading.Result -> Notice(stringResource(R.string.chat_detail_result))
        }
        SelectionContainer(
            Modifier
                .fillMaxWidth()
                .background(FamiliarTheme.palette.code.background.toColor())
                .padding(SpacingTokens.s2.toComposeDp()),
        ) { CodeText(CodeInput(row.text)) }
    }
}

@Composable
internal fun ResultNoteView(row: ChatRow.ResultNote) {
    Column(Modifier.padding(start = SpacingTokens.s6.toComposeDp())) {
        if (row.pictures > 0) Notice(picturesText(row.pictures))
        row.omittedBytes?.let { Notice(stringResource(R.string.chat_result_too_large, sizeText(it))) }
    }
}

@Composable
private fun sizeText(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
internal fun FailureView(row: ChatRow.Failure) {
    val text = row.text.ifEmpty { stringResource(R.string.chat_failure_empty) }
    SelectionContainer { FamiliarText(visibleText(text).text, colour = FamiliarTheme.palette.accent.danger) }
}

@Composable
internal fun PointView(row: ChatRow.Point) {
    val text = when (row.kind) {
        PointKind.Compacted -> R.string.chat_point_compacted
        PointKind.Interrupted -> R.string.chat_point_interrupted
        PointKind.Unsupported -> R.string.chat_point_unsupported
    }
    Notice(stringResource(text))
}

@Composable
internal fun LargeView(row: ChatRow.Large) = Notice(stringResource(R.string.chat_large_item, sizeText(row.bytes)))
