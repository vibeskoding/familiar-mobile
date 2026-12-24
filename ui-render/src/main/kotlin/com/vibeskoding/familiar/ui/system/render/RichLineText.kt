package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import com.vibeskoding.familiar.core.design.Palette
import com.vibeskoding.familiar.core.render.InlineStyle
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor

/** One line of Markdown in [style]. A tapped link gives its target to [onLink] and opens nothing by itself. */
@Composable
internal fun RichLineText(
    line: RichLine,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = bodyStyle(),
) {
    val open by rememberUpdatedState(onLink)
    val palette = FamiliarTheme.palette
    val text = remember(line, palette) { annotated(line, palette) { open(it) } }
    BasicText(text, modifier, style)
}

private fun annotated(line: RichLine, palette: Palette, onLink: (String) -> Unit): AnnotatedString {
    val linkStyles = TextLinkStyles(
        style = SpanStyle(palette.accent.accent.toColor(), textDecoration = TextDecoration.Underline),
        focusedStyle = SpanStyle(background = palette.surface.surfaceVariant.toColor()),
    )
    return buildAnnotatedString {
        append(line.text)
        for (span in line.spans) {
            val style = span.style
            if (style is InlineStyle.Link) {
                val link = LinkAnnotation.Clickable(style.target, linkStyles) { onLink(style.target) }
                addLink(link, span.start, span.end)
            } else {
                addStyle(spanStyle(style, palette), span.start, span.end)
            }
        }
    }
}

private fun spanStyle(style: InlineStyle, palette: Palette): SpanStyle = when (style) {
    InlineStyle.Bold -> SpanStyle(fontWeight = FontWeight.SemiBold)

    InlineStyle.Italic -> SpanStyle(fontStyle = FontStyle.Italic)

    InlineStyle.Strike -> SpanStyle(textDecoration = TextDecoration.LineThrough)

    InlineStyle.Code -> SpanStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = CODE_SCALE.em,
        background = palette.surface.surfaceVariant.toColor(),
    )

    InlineStyle.Hidden -> SpanStyle(palette.state.waitingText.toColor(), fontFamily = FontFamily.Monospace)

    is InlineStyle.Link -> SpanStyle()
}
