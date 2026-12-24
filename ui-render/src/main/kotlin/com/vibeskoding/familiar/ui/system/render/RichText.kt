package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import com.vibeskoding.familiar.core.design.TypeTokens
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toTextUnit

@Composable
private fun bodyStyle(): TextStyle {
    val size = TypeTokens.chat.toTextUnit()
    val colour = FamiliarTheme.palette.surface.foreground.toColor()
    return TextStyle(colour, size, lineHeight = size * TypeTokens.ASSISTANT_LEADING)
}

/** Code always reads from left to right: a name in another script must not move the words around it. */
@Composable
private fun codeStyle(): TextStyle = TextRole.Code.style.copy(
    color = FamiliarTheme.palette.surface.foreground.toColor(),
    textDirection = TextDirection.Ltr,
)

/** [raw] with every hidden character as an escape in its own colour, so it is not taken for text of the source. */
@Composable
private fun visible(raw: String): AnnotatedString {
    val colour = FamiliarTheme.palette.state.waitingText.toColor()
    return remember(raw, colour) {
        val seen = visibleText(raw)
        val escape = SpanStyle(color = colour, fontFamily = FontFamily.Monospace)
        AnnotatedString(seen.text, seen.marks.map { AnnotatedString.Range(escape, it.start, it.end) })
    }
}

/**
 * Markdown [source] as native text; raw HTML stays text and a remote picture is never fetched (SR-23). [onLink] gets
 * the target of a tapped link as written, and the caller decides what may open. Package P5 replaces the plain body.
 */
@Composable
fun MarkdownText(source: String, onLink: (String) -> Unit, modifier: Modifier = Modifier) {
    val handler = remember(onLink) {
        object : UriHandler {
            override fun openUri(uri: String) = onLink(uri)
        }
    }
    CompositionLocalProvider(LocalUriHandler provides handler) {
        BasicText(visible(source), modifier, style = bodyStyle())
    }
}

/**
 * [code] in the code font, exactly as written, with every hidden character shown (SR-27). A long text is given in
 * pieces (`textPieces`): one call lays out all of its text at once.
 */
@Composable
fun CodeText(code: CodeInput, modifier: Modifier = Modifier) {
    BasicText(visible(code.text), modifier, style = codeStyle())
}

/** One unified [diff] of one file, with added and removed lines marked by sign and colour. */
@Composable
fun DiffText(diff: String, modifier: Modifier = Modifier) {
    BasicText(visible(diff), modifier, style = codeStyle())
}
