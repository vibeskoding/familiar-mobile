package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.vibeskoding.familiar.core.design.TypeTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toTextUnit

@Composable
private fun bodyStyle(): TextStyle =
    TextStyle(FamiliarTheme.palette.surface.foreground.toColor(), TypeTokens.chat.toTextUnit())

@Composable
private fun codeStyle(): TextStyle = bodyStyle().copy(fontFamily = FontFamily.Monospace)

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
        BasicText(source, modifier, style = bodyStyle())
    }
}

/** [code] in the code font, coloured for its language when that is known. */
@Composable
fun CodeText(code: CodeInput, modifier: Modifier = Modifier) {
    BasicText(code.text, modifier, style = codeStyle())
}

/** One unified [diff] of one file, with added and removed lines marked by sign and colour. */
@Composable
fun DiffText(diff: String, modifier: Modifier = Modifier) {
    BasicText(diff, modifier, style = codeStyle())
}
