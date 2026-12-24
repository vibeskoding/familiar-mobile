package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.app.presentation.files.FileEvent
import com.vibeskoding.familiar.app.presentation.files.FilePhase
import com.vibeskoding.familiar.app.presentation.files.FileState
import com.vibeskoding.familiar.app.presentation.files.ViewMode
import com.vibeskoding.familiar.app.presentation.files.isLargeCopy
import com.vibeskoding.familiar.app.presentation.files.modes
import com.vibeskoding.familiar.core.files.Confidence
import com.vibeskoding.familiar.core.files.DetectedFile
import com.vibeskoding.familiar.core.files.FileFamily
import com.vibeskoding.familiar.core.files.FileFormat
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.Segment
import com.vibeskoding.familiar.ui.system.component.SegmentedRow
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor

private enum class FileSheet { Details, ViewAs, Encoding, LargeCopy }

/** The formats a person can choose when the detection is wrong. */
private val VIEW_AS = listOf(FileFormat.PlainText, FileFormat.Markdown, FileFormat.Diff, FileFormat.Unknown)

/** One file, read-only (SC-31, SC-36): the bar, the content and what the content cannot say. */
@Composable
fun FileScreen(
    name: String,
    state: FileState,
    onEvent: (FileEvent) -> Unit,
    actions: FileActions,
    modifier: Modifier = Modifier,
) {
    var sheet by rememberSaveable { mutableStateOf<FileSheet?>(null) }
    Column(modifier.fillMaxSize().background(FamiliarTheme.palette.surface.background.toColor())) {
        val menu = if (state.phase == FilePhase.Open) fileMenu(state, actions) { sheet = it } else emptyList()
        AppBar(visibleText(name), onBack = actions.onBack, more = menu) {
            ModeSwitch(state, onEvent)
            if (state.isText) IconAction(UiAction.Edit, stringResource(R.string.files_edit), actions.onEdit)
        }
        if (!state.inProject) StatusLine(stringResource(R.string.files_outside_note))
        if (state.stale) StatusLine(stringResource(R.string.files_old_file))
        CopyLine(state.copy) { onEvent(FileEvent.DismissCopy) }
        when (val phase = state.phase) {
            FilePhase.Loading -> Centred {
                FamiliarText(stringResource(R.string.files_loading))
                FamiliarButton(stringResource(R.string.files_cancel), actions.onBack)
            }

            is FilePhase.Problem -> Centred {
                FamiliarText(problemText(phase.problem))
                FamiliarButton(stringResource(R.string.files_retry), { onEvent(FileEvent.Refresh) })
            }

            FilePhase.Refused -> Centred { FamiliarText(stringResource(R.string.files_protected)) }

            is FilePhase.Outside -> Centred {
                FamiliarText(stringResource(R.string.files_outside_body, visibleText(phase.target)))
                FamiliarButton(stringResource(R.string.files_open), { onEvent(FileEvent.OpenOutside) })
            }

            FilePhase.Unreadable -> Centred { FamiliarText(stringResource(R.string.files_unreadable)) }

            FilePhase.Open -> FileContent(state, onEvent, actions)
        }
    }
    if (sheet == FileSheet.LargeCopy) {
        LargeCopyQuestion(state.node, actions.onSaveCopy) { sheet = null }
    } else {
        FileSheetView(sheet, state, onEvent) { sheet = null }
    }
}

/** Asks before a copy that takes long (US-068.2). */
@Composable
private fun LargeCopyQuestion(node: FileNode?, onSaveCopy: (FileNode) -> Unit, onDismiss: () -> Unit) {
    if (node == null) return
    val texts = ConfirmTexts(
        title = stringResource(R.string.files_copy_large_title),
        body = stringResource(R.string.files_copy_large_body, visibleText(node.name), formatBytes(node.size)),
        confirm = stringResource(R.string.files_save_copy),
    )
    val confirm = {
        onDismiss()
        onSaveCopy(node)
    }
    ConfirmDialog(texts, confirm, onDismiss, weight = ButtonWeight.Primary)
}

@Composable
private fun ModeSwitch(state: FileState, onEvent: (FileEvent) -> Unit) {
    val modes = state.detected?.format?.modes.orEmpty()
    if (state.phase != FilePhase.Open || modes.size < 2) return
    val segments = modes.map { mode -> Segment(mode.name, stringResource(modeLabel(mode))) }
    SegmentedRow(segments, state.mode.name, { key -> onEvent(FileEvent.Show(modes.first { it.name == key })) })
}

private fun modeLabel(mode: ViewMode): Int = when (mode) {
    ViewMode.Preview -> R.string.files_mode_preview
    ViewMode.Source -> R.string.files_mode_source
    ViewMode.Bytes -> R.string.files_mode_bytes
}

@Composable
private fun fileMenu(state: FileState, actions: FileActions, onSheet: (FileSheet) -> Unit): List<MenuEntry> {
    val node = state.node ?: return emptyList()
    val encoding = MenuEntry(
        action = UiAction.Language,
        label = stringResource(R.string.files_encoding),
        onClick = { onSheet(FileSheet.Encoding) },
    )
    return listOfNotNull(
        MenuEntry(UiAction.Details, stringResource(R.string.files_details), { onSheet(FileSheet.Details) }),
        MenuEntry(UiAction.Open, stringResource(R.string.files_view_as), { onSheet(FileSheet.ViewAs) }),
        encoding.takeIf { state.mode != ViewMode.Bytes },
        MenuEntry(
            action = UiAction.SaveAs,
            label = stringResource(R.string.files_save_copy),
            onClick = { if (node.isLargeCopy) onSheet(FileSheet.LargeCopy) else actions.onSaveCopy(node) },
        ),
        MenuEntry(UiAction.Copy, stringResource(R.string.files_copy_path), { actions.onCopy(node.path) }),
        MenuEntry(UiAction.Mention, stringResource(R.string.files_mention), { actions.onMention(node) }),
    )
}

@Composable
private fun FileSheetView(sheet: FileSheet?, state: FileState, onEvent: (FileEvent) -> Unit, onDismiss: () -> Unit) {
    val node = state.node
    if (sheet == null || node == null) return
    when (sheet) {
        FileSheet.LargeCopy -> Unit

        FileSheet.Details -> {
            val detected = state.detected?.let { stringResource(R.string.files_fact_detected) to detectedText(it) }
            FactSheet(visibleText(node.name), listOfNotNull(detected) + nodeFacts(node), onDismiss)
        }

        FileSheet.ViewAs -> ChoiceSheet(
            title = stringResource(R.string.files_view_as),
            choices = VIEW_AS.map { Choice(formatText(it), it == state.detected?.format) },
            onChoose = { onEvent(FileEvent.ViewAs(VIEW_AS[it])) },
            onDismiss = onDismiss,
        )

        FileSheet.Encoding -> ChoiceSheet(
            title = stringResource(R.string.files_encoding),
            choices = TextEncoding.entries.map { Choice(encodingText(it), it == state.text.encoding) },
            onChoose = { onEvent(FileEvent.Decode(TextEncoding.entries[it])) },
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun encodingText(encoding: TextEncoding): String = if (encoding.markBytes.isEmpty()) {
    encoding.charset
} else {
    stringResource(R.string.files_encoding_with_mark, encoding.charset)
}

@Composable
private fun formatText(format: FileFormat): String = when {
    format.title.isNotEmpty() -> format.title
    format.family == FileFamily.Text -> stringResource(R.string.files_format_text)
    format.family == FileFamily.Empty -> stringResource(R.string.files_empty_file)
    else -> stringResource(R.string.files_format_binary)
}

@Composable
private fun detectedText(detected: DetectedFile): String {
    val sure = when (detected.confidence) {
        Confidence.Signature -> R.string.files_by_signature
        Confidence.Content -> R.string.files_by_content
        Confidence.Name -> R.string.files_by_name
    }
    return stringResource(sure, formatText(detected.format))
}
