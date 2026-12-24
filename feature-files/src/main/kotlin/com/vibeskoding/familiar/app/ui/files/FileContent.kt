package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.app.presentation.files.FileEvent
import com.vibeskoding.familiar.app.presentation.files.FileState
import com.vibeskoding.familiar.app.presentation.files.PREVIEW_BYTES
import com.vibeskoding.familiar.app.presentation.files.ViewMode
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.document.ShownLine
import com.vibeskoding.familiar.core.document.TextLines
import com.vibeskoding.familiar.core.document.joinedText
import com.vibeskoding.familiar.core.files.FileFamily
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.files.extensionOf
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.render.CodeInput
import com.vibeskoding.familiar.ui.system.render.CodeText
import com.vibeskoding.familiar.ui.system.render.DiffText
import com.vibeskoding.familiar.ui.system.render.MarkdownText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Tag of the scrolling text, for tests. */
internal const val TEXT_TAG = "files-text"

private val NUMBER_WIDTH: Dp = Dp.of(32)

@Composable
internal fun ColumnScope.FileContent(state: FileState, onEvent: (FileEvent) -> Unit, actions: FileActions) {
    val fill = Modifier.weight(1f)
    val format = state.detected?.format
    // The place in the source survives a look at the preview, and the other way round (US-062.2).
    val source = rememberLazyListState()
    val preview = rememberScrollState()
    ScrollToLine(state.line, state.text.lines, source)
    when {
        format == FileFormat.Empty -> Centred { FamiliarText(stringResource(R.string.files_empty_file)) }

        state.mode == ViewMode.Bytes -> HexView(state, onEvent, fill)

        state.mode == ViewMode.Preview && format?.family == FileFamily.Image -> {
            val name = visibleText(state.node?.name.orEmpty())
            PictureContent(state.picture, onEvent, { actions.drawPicture(it.picture, name) }, fill)
        }

        state.mode == ViewMode.Preview && state.canPreview -> {
            val text = remember(state.text) { state.text.lines.joinedText() }
            Column(fill.fillMaxWidth().verticalScroll(preview), horizontalAlignment = Alignment.CenterHorizontally) {
                val page = Modifier.widthIn(max = CapTokens.content.toComposeDp()).fillMaxWidth()
                    .padding(SpacingTokens.padding.toComposeDp())
                if (format == FileFormat.Diff) DiffText(text, page) else MarkdownText(text, actions.onLink, page)
            }
        }

        else -> {
            SourceView(state, source, fill)
            SourceStatus(state, onEvent)
        }
    }
}

@Composable
private fun SourceView(state: FileState, list: LazyListState, modifier: Modifier) {
    val node = state.node ?: return
    val language = extensionOf(node.name).takeIf { node.size <= PREVIEW_BYTES }
    SelectionContainer(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize().testTag(TEXT_TAG), state = list) {
            items(state.text.lines) { line -> CodeLine(line, language) }
        }
    }
}

@Composable
private fun CodeLine(line: ShownLine, language: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = SpacingTokens.linePad.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
    ) {
        DisableSelection {
            FamiliarText(
                text = if (line.starts) line.number.toString() else "",
                modifier = Modifier.widthIn(min = NUMBER_WIDTH.toComposeDp()).clearAndSetSemantics {},
                role = TextRole.Code,
                colour = FamiliarTheme.palette.surface.foregroundMuted,
            )
        }
        CodeText(CodeInput(line.text, language), Modifier.weight(1f))
    }
}

/** Scrolls once to the line that a link asked for, as soon as it is read. */
@Composable
private fun ScrollToLine(line: Int?, lines: TextLines, list: LazyListState) {
    var done by rememberSaveable(line) { mutableStateOf(line == null) }
    val row = line?.takeIf { !done && (lines.lastOrNull()?.number ?: 0) >= it }?.let(lines::rowOf)
    LaunchedEffect(row) {
        if (row != null) {
            list.scrollToItem(row)
            done = true
        }
    }
}

/** Says what is missing: the rest of a long file, its preview or its colours. */
@Composable
private fun SourceStatus(state: FileState, onEvent: (FileEvent) -> Unit) {
    val size = state.node?.size ?: return
    val text = state.text
    when {
        !text.complete && text.readBytes >= PREVIEW_BYTES -> StatusLine(
            text = stringResource(R.string.files_part_shown, formatBytes(text.readBytes), formatBytes(size)),
        ) {
            FamiliarButton(stringResource(R.string.files_load_more), { onEvent(FileEvent.LoadMore) })
        }

        !text.complete -> StatusLine(stringResource(R.string.files_loading))

        size > PREVIEW_BYTES -> StatusLine(stringResource(R.string.files_no_colours, formatBytes(PREVIEW_BYTES)))
    }
}

/** One muted line of facts about the content, with an optional action. */
@Composable
internal fun StatusLine(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(FamiliarTheme.palette.surface.surface.toColor())
            .padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.s1.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val muted = FamiliarTheme.palette.surface.foregroundMuted
        FamiliarText(text, Modifier.weight(1f), TextRole.Meta, muted)
        action()
    }
}
