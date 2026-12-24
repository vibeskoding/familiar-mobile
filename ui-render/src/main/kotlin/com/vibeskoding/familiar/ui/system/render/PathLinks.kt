package com.vibeskoding.familiar.ui.system.render

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.vibeskoding.familiar.core.render.InlineStyle
import com.vibeskoding.familiar.core.render.PathKind
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.linkedPath

/**
 * The paths of the text on the computer (US-199.1): [found] holds those that are there, by the path without its line.
 * A line that is drawn hands its paths to [onCheck]. [onOpen] and [onShowInFolder] get what was written, with the line
 * it names; whoever answers looks again before it opens.
 */
@Immutable
class PathLinks(
    val found: Map<String, PathKind>,
    val onCheck: (List<String>) -> Unit,
    val onOpen: (String) -> Unit,
    val onShowInFolder: (String) -> Unit,
)

/** `null` where no computer can be asked: then a path cannot be opened, only copied. */
val LocalPathLinks: ProvidableCompositionLocal<PathLinks?> = compositionLocalOf { null }

/** The paths this line names, each once: those written as paths and those a link leads to. */
internal fun RichLine.namedPaths(): List<String> = spans.mapNotNull { span ->
    when (val style = span.style) {
        is InlineStyle.Path -> style.path
        is InlineStyle.Link -> linkedPath(style.target)
        InlineStyle.Bold, InlineStyle.Italic, InlineStyle.Strike, InlineStyle.Code, InlineStyle.Hidden -> null
    }
}.distinct()
