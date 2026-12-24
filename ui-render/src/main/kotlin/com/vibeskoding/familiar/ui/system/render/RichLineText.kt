package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.vibeskoding.familiar.core.design.Palette
import com.vibeskoding.familiar.core.render.InlineStyle
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.isOutside
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor

/**
 * The folder of the project the text is about, an absolute path; a path outside of it says so (US-021.4). `null` while
 * it is not known: then no path says where it lies.
 */
val LocalProjectFolder: ProvidableCompositionLocal<String?> = compositionLocalOf { null }

/**
 * One line of Markdown in [style]. A tapped link gives its target to [onLink] and opens nothing by itself; a long press
 * on a link or a path offers to copy it. Where [LocalPathLinks] can ask the computer, a path is a link only while the
 * file is there.
 */
@Composable
internal fun RichLineText(
    line: RichLine,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = bodyStyle(),
) {
    val open by rememberUpdatedState(onLink)
    val palette = FamiliarTheme.palette
    val project = LocalProjectFolder.current
    val outside = stringResource(R.string.render_outside_project)
    val noted = remember(line, project, outside) { withNotes(line, project, " ($outside)") }
    val paths = LocalPathLinks.current
    val links = remember(noted, paths) { noted.links().filter { it.isOffered(paths) } }
    val named = remember(noted) { noted.namedPaths() }
    val isAsking = paths != null
    LaunchedEffect(named, isAsking, project) { if (named.isNotEmpty()) paths?.onCheck?.invoke(named) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var asked by remember(noted) { mutableStateOf<LineLink?>(null) }
    val scale = codeScale()
    val looks = remember(palette, scale) { Looks(palette, scale) }
    val text = remember(noted, looks, paths) { annotated(noted, looks, paths, { open(it) }, { asked = it }) }
    // Only a line with something to copy needs a way to the clipboard.
    val copier = if (links.isEmpty()) null else rememberCopier()
    val copy: (String) -> Unit = { copier?.copy?.invoke(Copied(it)) }
    BasicText(
        text = text,
        modifier = modifier.linkMenu(links, { layout }, { asked = it }, { copy(copyOf(it, project).main) }),
        style = style,
        onTextLayout = { layout = it },
    )
    asked?.let { link -> LinkMenu(link, project, choicesOf(link, paths, open, copy)) { asked = null } }
}

/** A path the computer does not have, or was not asked about yet, is words like the others: no menu (US-199.1). */
private fun LineLink.isOffered(paths: PathLinks?): Boolean = opens || paths == null || path in paths.found

/** A file that is there opens from the computer; a link to anything else is asked about by the caller. */
private fun choicesOf(
    link: LineLink,
    paths: PathLinks?,
    onLink: (String) -> Unit,
    copy: (String) -> Unit,
): LinkChoices {
    val file = paths?.takeIf { link.path != null && link.path in it.found }
    val open = when {
        file != null -> ({ file.onOpen(link.target) })
        link.opens -> ({ onLink(link.target) })
        else -> null
    }
    return LinkChoices(open, file?.let { { it.onShowInFolder(link.target) } }, copy)
}

/** [line] with [note] after every path outside [project]. O(characters + spans x log paths). */
internal fun withNotes(line: RichLine, project: String?, note: String): RichLine {
    val places = if (project == null) {
        emptyList()
    } else {
        line.spans.filter { isOutsidePath(it.style, project) }.map { it.end }.distinct().sorted()
    }
    if (places.isEmpty()) return line
    val text = StringBuilder()
    var taken = 0
    for (place in places) {
        text.append(line.text, taken, place).append(note)
        taken = place
    }
    text.append(line.text, taken, line.text.length)
    // A note at the end of a span stands behind it, not in it.
    val spans = line.spans.map { span ->
        val before = places.countBelow(span.start + 1)
        val inside = places.countBelow(span.end)
        span.copy(start = span.start + before * note.length, end = span.end + inside * note.length)
    }
    return RichLine(text.toString(), spans)
}

private fun isOutsidePath(style: InlineStyle, project: String): Boolean =
    style is InlineStyle.Path && isOutside(style.path, project)

/** How many of these sorted, different numbers are less than [limit]. */
private fun List<Int>.countBelow(limit: Int): Int = binarySearch(limit).let { if (it < 0) -it - 1 else it }

/**
 * [line] in its styles. A tapped link calls [onLink] and a path or a link to a file that is on the computer opens it.
 * Without [paths] to ask, a tapped path calls [onPath]. A path is a child of the text like a link, so a long press
 * on it
 * starts no selection.
 */
private fun annotated(
    line: RichLine,
    looks: Looks,
    paths: PathLinks?,
    onLink: (String) -> Unit,
    onPath: (LineLink) -> Unit,
): AnnotatedString {
    val palette = looks.palette
    val linkStyles = TextLinkStyles(
        style = SpanStyle(palette.accent.accent.toColor(), textDecoration = TextDecoration.Underline),
        focusedStyle = SpanStyle(background = palette.surface.surfaceVariant.toColor()),
    )
    val tapped = line.links().associateBy { it.start to it.end }
    return buildAnnotatedString {
        append(line.text)
        for (span in line.spans) {
            val style = span.style
            val link = tapped[span.start to span.end]?.takeIf { style is InlineStyle.Link || style is InlineStyle.Path }
            val isThere = link?.path != null && paths?.found?.containsKey(link.path) == true
            val open = link?.let { tapOf(it, paths.takeIf { isThere }, onLink) }
            when {
                style is InlineStyle.Link && open != null ->
                    addLink(LinkAnnotation.Clickable(style.target, linkStyles) { open() }, span.start, span.end)

                // A path the computer does not have, or was not asked about yet, stays as the words around it.
                style is InlineStyle.Path && paths != null && !isThere -> Unit

                style is InlineStyle.Path && link != null -> {
                    addStyle(spanStyle(style, looks), span.start, span.end)
                    val tap = open ?: { onPath(link) }
                    addLink(LinkAnnotation.Clickable(link.target) { tap() }, span.start, span.end)
                }

                else -> addStyle(spanStyle(style, looks), span.start, span.end)
            }
        }
    }
}

/** What a tap on [link] does at once, or `null` when it is a path that only its menu can act on. */
private fun tapOf(link: LineLink, there: PathLinks?, onLink: (String) -> Unit): (() -> Unit)? = when {
    there != null -> ({ there.onOpen(link.target) })
    link.opens -> ({ onLink(link.target) })
    else -> null
}

/** What the styles of a line follow from. */
private data class Looks(val palette: Palette, val codeScale: Float)

private fun spanStyle(style: InlineStyle, looks: Looks): SpanStyle = when (style) {
    InlineStyle.Bold -> SpanStyle(fontWeight = FontWeight.SemiBold)

    InlineStyle.Italic -> SpanStyle(fontStyle = FontStyle.Italic)

    InlineStyle.Strike -> SpanStyle(textDecoration = TextDecoration.LineThrough)

    // Code is never bold, also not in bold text or a heading: it would look larger than the words around it.
    InlineStyle.Code -> SpanStyle(
        fontWeight = FontWeight.Normal,
        fontFamily = FontFamily.Monospace,
        fontSize = looks.codeScale.em,
        background = looks.palette.surface.surfaceVariant.toColor(),
    )

    InlineStyle.Hidden -> SpanStyle(looks.palette.state.waitingText.toColor(), fontFamily = FontFamily.Monospace)

    // The size is relative to the text around it, so code in code would be smaller still.
    is InlineStyle.Path -> SpanStyle(
        color = looks.palette.code.string.toColor(),
        fontWeight = FontWeight.Normal,
        fontFamily = FontFamily.Monospace,
        fontSize = if (style.isInCode) TextUnit.Unspecified else looks.codeScale.em,
    )

    is InlineStyle.Link -> SpanStyle()
}
