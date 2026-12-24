package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.PieceKind
import com.vibeskoding.familiar.core.approval.PlanSpan
import com.vibeskoding.familiar.core.approval.PlanSpanKind
import com.vibeskoding.familiar.core.approval.planSpans
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.render.InlineSpan
import com.vibeskoding.familiar.core.render.InlineStyle
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.render.MarkdownBlockView
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The level of a heading that is drawn like all below the second. */
private const val SMALL_HEADING = 3

/**
 * A run of lines of a plan, drawn as the chat draws a line of Markdown, but with its own characters: bold words and
 * code keep their marks. A web address can be copied without being opened (DEC-221); a tap on it only offers that and
 * names where it leads.
 */
@Composable
internal fun PlanLines(text: String, kind: PieceKind) {
    var asked by remember(text) { mutableStateOf<String?>(null) }
    val block = remember(text, kind) { blockOf(text, kind) }
    val copy = rememberSensitiveCopy()
    Box {
        MarkdownBlockView(block, onLink = { asked = it }, Modifier.fillMaxWidth())
        asked?.let { address ->
            val label = stringResource(R.string.approvals_link_copy, address)
            FamiliarMenu(listOf(MenuEntry(UiAction.Copy, label, { copy(address) })), onDismiss = { asked = null })
        }
    }
}

private fun blockOf(text: String, kind: PieceKind): MarkdownBlock {
    val spans = planSpans(text).map { InlineSpan(it.start, it.end, styleOf(it, text)) }
    return when (kind) {
        PieceKind.PlanHeadingLarge -> MarkdownBlock.Heading(1, RichLine(text, spans))

        PieceKind.PlanHeadingMedium -> MarkdownBlock.Heading(2, RichLine(text, spans))

        PieceKind.PlanHeadingSmall -> MarkdownBlock.Heading(SMALL_HEADING, RichLine(text, spans))

        // The columns of a table line up in the font of code.
        PieceKind.PlanTable -> MarkdownBlock.Paragraph(
            RichLine(text, listOf(InlineSpan(0, text.length, InlineStyle.Code)) + spans),
        )

        PieceKind.PlanProse,
        PieceKind.PlanCode,
        PieceKind.FieldName,
        PieceKind.DescriptionName,
        PieceKind.BeforeName,
        PieceKind.AfterName,
        PieceKind.Text,
        PieceKind.Removed,
        PieceKind.Added,
        -> MarkdownBlock.Paragraph(RichLine(text, spans))
    }
}

private fun styleOf(span: PlanSpan, text: String): InlineStyle = when (span.kind) {
    PlanSpanKind.Bold -> InlineStyle.Bold
    PlanSpanKind.Code -> InlineStyle.Code
    PlanSpanKind.Link -> InlineStyle.Link(text.substring(span.start, span.end))
}

/** A block of code of a plan: it wraps, and its Copy gives the source characters (DEC-227). */
@Composable
internal fun PlanCode(text: String, source: String?) {
    val copy = rememberSensitiveCopy()
    val background = FamiliarTheme.palette.code.background.toColor()
    Box(Modifier.fillMaxWidth().background(background)) {
        // Room for the button, so that no character lies below it.
        val end = if (source == null) Modifier else Modifier.padding(end = ControlTokens.hitTouch.toComposeDp())
        FamiliarText(text, Modifier.fillMaxWidth().then(end), TextRole.Code)
        source?.let {
            val label = stringResource(R.string.approvals_plan_copy_block)
            IconAction(UiAction.Copy, label, { copy(it) }, Modifier.align(Alignment.TopEnd))
        }
    }
}
