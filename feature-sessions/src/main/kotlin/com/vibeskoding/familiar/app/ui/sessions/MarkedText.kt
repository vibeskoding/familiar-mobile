package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.organise.SessionSearch
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor

/** A text whose parts that [search] finds stand out by weight and ground, so not by colour alone (US-095.1). */
@Composable
internal fun MarkedText(
    text: String,
    search: SessionSearch?,
    modifier: Modifier = Modifier,
    role: TextRole = TextRole.Body,
    colour: Argb = FamiliarTheme.palette.surface.foreground,
    maxLines: Int = Int.MAX_VALUE,
) {
    val palette = FamiliarTheme.palette
    val marked = remember(text, search, palette) {
        buildAnnotatedString {
            append(text)
            val style = SpanStyle(
                color = palette.accent.onAccent.toColor(),
                background = palette.accent.accent.toColor(),
                fontWeight = FontWeight.Bold,
            )
            search?.rangesIn(text)?.forEach { addStyle(style, it.first, it.last + 1) }
        }
    }
    BasicText(
        text = marked,
        modifier = modifier,
        style = role.style.copy(color = colour.toColor()),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
