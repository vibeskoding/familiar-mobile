package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.core.design.ChatLines
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.TextMark
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

@Composable
internal fun bodyStyle(): TextStyle =
    TextRole.Chat.style.copy(color = FamiliarTheme.palette.surface.foreground.toColor())

/**
 * Code beside prose: its size as a part of the size of the prose, which the density sets. Its small letters are 0.85 to
 * 0.90 as high as those of the prose, so it never looks larger than the text around it (CAC-CODE).
 */
@Composable
internal fun codeScale(): Float = TextRole.ChatCode.style.fontSize.value / TextRole.Chat.style.fontSize.value

/** The room between two blocks of the chat. It grows with the line height the person chose, as the lines do. */
@Composable
fun chatGap(): Dp {
    val chat = TextRole.Chat.style
    val share = chat.lineHeight.value / chat.fontSize.value / ChatLines.DEFAULT
    return SpacingTokens.gapBlock.toComposeDp() * share
}

/** Code always reads from left to right: a name in another script must not move the words around it. */
@Composable
internal fun codeStyle(): TextStyle = TextRole.ChatCode.style.copy(
    color = FamiliarTheme.palette.surface.foreground.toColor(),
    textDirection = TextDirection.Ltr,
)

/** [raw] with every hidden character as an escape in its own colour, so it is not taken for text of the source. */
@Composable
internal fun visible(raw: String): AnnotatedString {
    val escape = escapeStyle()
    return remember(raw, escape) { visibleText(raw).let { AnnotatedString(it.text, it.marks.escapes(escape)) } }
}

@Composable
internal fun escapeStyle(): SpanStyle =
    SpanStyle(color = FamiliarTheme.palette.state.waitingText.toColor(), fontFamily = FontFamily.Monospace)

/** The marks in the look of [escape], so what the app wrote is not taken for text of the source. */
internal fun List<TextMark>.escapes(escape: SpanStyle): List<AnnotatedString.Range<SpanStyle>> =
    map { AnnotatedString.Range(escape, it.start, it.end) }

/**
 * Markdown [source] as native text; raw HTML stays text and a remote picture is never fetched (SR-23). [onLink] gets
 * the target of a tapped link as written, and the caller decides what may open. It parses while it is composed: a long
 * text is parsed elsewhere ([NativeMarkdown]) and drawn block by block ([MarkdownBlockView]).
 */
@Composable
fun MarkdownText(source: String, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    val blocks = remember(source) { NativeMarkdown.parse(source) }
    MarkdownBlocks(blocks, onLink, modifier)
}

/**
 * [code] in the code font, exactly as written, with every hidden character shown (SR-27). A long text is given in
 * pieces (`textPieces`): one call lays out all of its text at once.
 */
@Composable
fun CodeText(code: CodeInput, modifier: Modifier = Modifier) {
    BasicText(visible(code.text), modifier, style = codeStyle())
}

/** [text] exactly as written, in the font of prose, with every hidden character shown. For what a person typed. */
@Composable
fun PlainText(text: String, modifier: Modifier = Modifier) {
    BasicText(visible(text), modifier, style = bodyStyle())
}
