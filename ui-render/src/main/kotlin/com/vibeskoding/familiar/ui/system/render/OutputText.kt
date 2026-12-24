package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.vibeskoding.familiar.core.design.Palette
import com.vibeskoding.familiar.core.render.ColourRun
import com.vibeskoding.familiar.core.render.TerminalText
import com.vibeskoding.familiar.core.render.readableOn
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor

/**
 * The [output] of a program in the code font and in its own colours, each made readable on what it stands on. A long
 * output is given in pieces: one call lays out all of its text at once.
 */
@Composable
fun OutputText(output: TerminalText, modifier: Modifier = Modifier) {
    val palette = FamiliarTheme.palette
    val escape = escapeStyle()
    val text = remember(output, palette, escape) {
        val colours = output.colours.map { AnnotatedString.Range(styleOf(it, palette), it.start, it.end) }
        AnnotatedString(output.text, colours + output.marks.escapes(escape))
    }
    BasicText(text, modifier, style = codeStyle())
}

private fun styleOf(run: ColourRun, palette: Palette): SpanStyle {
    val page = run.background ?: palette.code.background
    val text = run.foreground ?: palette.surface.foreground
    return SpanStyle(color = text.readableOn(page).toColor(), background = page.toColor())
}
