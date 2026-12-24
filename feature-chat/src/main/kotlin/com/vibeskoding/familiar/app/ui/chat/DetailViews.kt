package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.DetailHeading
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.render.CodeInput
import com.vibeskoding.familiar.ui.system.render.CodeText
import com.vibeskoding.familiar.ui.system.render.DiffHead
import com.vibeskoding.familiar.ui.system.render.DiffLinesView
import com.vibeskoding.familiar.ui.system.render.LongLines
import com.vibeskoding.familiar.ui.system.render.OutputText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Exactly what the step holds: code font, hidden characters shown, never Markdown. */
@Composable
internal fun DetailView(row: ChatRow.Detail) = CodeBox(row.heading, row.name) { CodeText(CodeInput(row.text)) }

@Composable
internal fun OutputView(row: ChatRow.Output) = CodeBox(row.heading, name = "") { OutputText(row.output) }

@Composable
private fun CodeBox(heading: DetailHeading, name: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = detailIndent())) {
        when (heading) {
            DetailHeading.None -> Unit
            DetailHeading.Field -> Notice(name)
            DetailHeading.Result -> Notice(stringResource(R.string.chat_detail_result))
        }
        SelectionContainer(
            Modifier
                .fillMaxWidth()
                .background(FamiliarTheme.palette.code.background.toColor())
                .padding(SpacingTokens.edge.toComposeDp(), SpacingTokens.rowPad.toComposeDp()),
            content = content,
        )
    }
}

@Composable
internal fun DiffHeadView(row: ChatRow.DiffHead, onToggle: (String) -> Unit) {
    DiffHead(row.stat, longLinesOf(row.isWrapped), { onToggle(row.wrapKey) }, Modifier.padding(start = detailIndent()))
}

/** A change is selected and copied row by row: the list keeps only what is on the screen. */
@Composable
internal fun DiffView(row: ChatRow.Diff) {
    SelectionContainer(Modifier.padding(start = detailIndent())) {
        DiffLinesView(row.lines, row.numberWidth, longLinesOf(row.isWrapped))
    }
}

private fun longLinesOf(isWrapped: Boolean): LongLines = if (isWrapped) LongLines.Wrap else LongLines.Scroll

/** What a step holds stands under its name, not under its mark. */
@Composable
private fun detailIndent(): Dp = SpacingTokens.s6.toComposeDp()

@Composable
internal fun ResultNoteView(row: ChatRow.ResultNote) {
    Column(Modifier.padding(start = detailIndent())) {
        if (row.pictures > 0) Notice(picturesText(row.pictures))
        row.omittedBytes?.let { Notice(stringResource(R.string.chat_result_too_large, sizeText(it))) }
    }
}
