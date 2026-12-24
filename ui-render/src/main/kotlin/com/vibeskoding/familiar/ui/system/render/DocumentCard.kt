package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.DocumentKind
import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.htmlOf
import com.vibeskoding.familiar.core.render.markdownCopy
import com.vibeskoding.familiar.core.render.messageBlocks
import com.vibeskoding.familiar.core.render.readableText
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.MoreActions
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * Whether a fence that is a text for a document shows as one (US-230.1). The chat turns this on. Where it is off, as in
 * a plan and in a preview, such a fence stays its source (US-037.7).
 */
val LocalDocumentCards: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** The card of [code]: the text as it reads first, its source on request, and its copies (US-230). */
@Composable
internal fun DocumentCard(
    code: MarkdownBlock.Code,
    kind: DocumentKind,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showsSource by rememberSaveable { mutableStateOf(false) }
    val blocks = remember(code, kind) {
        if (kind == DocumentKind.Markdown) NativeMarkdown.parse(code.text) else messageBlocks(code.text)
    }
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    val palette = FamiliarTheme.palette
    Column(
        modifier.fillMaxWidth()
            .background(palette.surface.background.toColor(), shape)
            .border(hairline(), palette.code.border.toColor(), shape),
    ) {
        BlockHeader(stringResource(nameOf(kind))) {
            val toggle = if (showsSource) R.string.render_show_preview else R.string.render_show_source
            FamiliarButton(stringResource(toggle), { showsSource = !showsSource })
            CopiesOfText(
                label = stringResource(R.string.render_copy_document),
                source = code.text,
                // An editor wants the Markdown as its plain text; a message reads as it is.
                blocks = { blocks },
            )
        }
        val inside = Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp())
        when {
            showsSource -> CodeText(CodeInput(code.text, code.language), inside)

            // A fence inside a card stays a box of code: cards in cards would draw without end.
            kind == DocumentKind.Markdown -> CompositionLocalProvider(LocalDocumentCards provides false) {
                MarkdownBlocks(blocks, onLink, inside)
            }

            else -> PlainText(code.text.trim(), inside)
        }
    }
}

private fun nameOf(kind: DocumentKind): Int = when (kind) {
    DocumentKind.Email -> R.string.render_document_email
    DocumentKind.Letter -> R.string.render_document_letter
    DocumentKind.Markdown -> R.string.render_document_markdown
    DocumentKind.Text -> R.string.render_document_text
}

/**
 * The copies of a text for a document: with its formatting by the button, and its [source] or its readable form from
 * the menu beside it (US-230.2). [blocks] are asked for only when something is copied.
 */
@Composable
internal fun CopiesOfText(label: String, source: String, blocks: () -> List<MarkdownBlock>) {
    val copier = rememberCopier()
    // A table in the Markdown is made safe for a spreadsheet like every other form of it (US-230.3).
    val markdown = { markdownCopy(source, NativeMarkdown) }
    CopyButton(copier, label) { Copied(markdown(), htmlOf(blocks())) }
    MoreActions(
        listOf(
            MenuEntry(
                UiAction.Copy,
                stringResource(R.string.render_copy_markdown),
                { copier.copy(Copied(markdown())) },
            ),
            MenuEntry(
                UiAction.Copy,
                stringResource(R.string.render_copy_plain),
                { copier.copy(Copied(readableText(blocks()))) },
            ),
        ),
    )
}
