package com.vibeskoding.familiar.ui.system.render

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import com.vibeskoding.familiar.core.render.InlineStyle
import com.vibeskoding.familiar.core.render.LinkCopy
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.linkCopyOf
import com.vibeskoding.familiar.core.render.linkedPath
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.RowTexts

/** The title of the menu shows this much of a target at most; the copy is the whole of it. */
private const val TITLE_CHARS = 120

/**
 * A link or a path of a line: where it stands and the [target] it names, as written. [path] is the file it names,
 * without its line, or `null` for an address.
 */
internal data class LineLink(val start: Int, val end: Int, val target: String, val opens: Boolean, val path: String?)

/** The links and the paths of this line, in the order they stand. */
internal fun RichLine.links(): List<LineLink> = spans.mapNotNull { span ->
    when (val style = span.style) {
        is InlineStyle.Link ->
            LineLink(span.start, span.end, style.target, opens = true, path = linkedPath(style.target))

        // A path opens only once it is known to exist; it can be copied without that.
        is InlineStyle.Path ->
            LineLink(span.start, span.end, text.substring(span.start, span.end), opens = false, path = style.path)

        InlineStyle.Bold, InlineStyle.Italic, InlineStyle.Strike, InlineStyle.Code, InlineStyle.Hidden -> null
    }
}.sortedBy { it.start }

/**
 * A long press or a right click on one of [links] calls [onMenu] with it, and Shift+F10 or the menu key with the
 * first; Ctrl+C copies it (US-199.4). A screen reader gets an action for each. [layout] is what the text was last laid
 * out as.
 */
@Composable
internal fun Modifier.linkMenu(
    links: List<LineLink>,
    layout: () -> TextLayoutResult?,
    onMenu: (LineLink) -> Unit,
    onCopy: (LineLink) -> Unit,
): Modifier {
    if (links.isEmpty()) return this
    val label = stringResource(R.string.render_link_options)
    return pointerInput(links) {
        // A right click opens the same menu at once; the press is used up, so the link is not followed (US-132.2).
        awaitEachGesture {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                layout()?.linkAt(links, event.changes.first().position)?.let { link ->
                    event.changes.forEach { it.consume() }
                    onMenu(link)
                }
            }
        }
    }.pointerInput(links) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val link = layout()?.linkAt(links, down.position)
            if (link != null && isHeld(down)) {
                onMenu(link)
                swallowPress()
            }
        }
    }.onKeyEvent { asksFor(it, links.first(), onMenu, onCopy) }
        .semantics {
            customActions = links.map { link ->
                CustomAccessibilityAction("$label: ${link.target}") {
                    onMenu(link)
                    true
                }
            }
        }
}

/** Whether the finger of [down] stays where it is until the time of a long press is up. */
private suspend fun AwaitPointerEventScope.isHeld(down: PointerInputChange): Boolean {
    // Nothing is taken before the time is up: a tap still follows the link and a drag still scrolls.
    val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        var change: PointerInputChange? = down
        // Read before the link and the list do: the link takes the press for itself at once.
        while (change != null && change.pressed &&
            (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
        ) {
            change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
        }
    }
    return ended == null
}

/** The rest of this press belongs to the menu, so the link is not followed when the finger lifts. */
private suspend fun AwaitPointerEventScope.swallowPress() {
    do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}

/** Does what the keys of [event] ask for with [link]; true when they ask for something. */
private fun asksFor(event: KeyEvent, link: LineLink, onMenu: (LineLink) -> Unit, onCopy: (LineLink) -> Unit): Boolean {
    val isDown = event.type == KeyEventType.KeyDown
    val asksForMenu = isDown && (event.key == Key.Menu || (event.key == Key.F10 && event.isShiftPressed))
    val asksForCopy = isDown && event.key == Key.C && event.isCtrlPressed
    if (asksForMenu) onMenu(link)
    if (asksForCopy) onCopy(link)
    return asksForMenu || asksForCopy
}

private fun TextLayoutResult.linkAt(links: List<LineLink>, position: Offset): LineLink? {
    val nearest = getOffsetForPosition(position)
    // The nearest character may be the one before or after the place that was pressed.
    val offset = listOf(nearest, nearest - 1).firstOrNull {
        it >= 0 && it < layoutInput.text.length && getBoundingBox(it).contains(position)
    } ?: return null
    return links.find { offset >= it.start && offset < it.end }
}

/** What the menu copies of [link]: its real target, never its label. */
internal fun copyOf(link: LineLink, project: String?): LinkCopy = linkCopyOf(link.target, project)

internal val LinkCopy.main: String
    get() = when (this) {
        is LinkCopy.Address -> address
        is LinkCopy.File -> path
    }

/** What the menu of a link can do; [onShowInFolder] is `null` for what is no file on the computer. */
internal class LinkChoices(val onOpen: (() -> Unit)?, val onShowInFolder: (() -> Unit)?, val onCopy: (String) -> Unit)

/** The menu of one link: its title names the real target. Copying opens and checks nothing. */
@Composable
internal fun LinkMenu(link: LineLink, project: String?, choices: LinkChoices, onDismiss: () -> Unit) {
    val copied = copyOf(link, project)
    val choose = { action: () -> Unit ->
        action()
        onDismiss()
    }
    ContentSheet(shortened(copied.main), onDismiss) {
        choices.onOpen?.let { open ->
            ActionRow(RowTexts(stringResource(R.string.render_link_open)), { choose(open) })
        }
        choices.onShowInFolder?.let { show ->
            ActionRow(RowTexts(stringResource(R.string.render_link_show_in_folder)), { choose(show) })
        }
        val main = when (copied) {
            is LinkCopy.Address -> R.string.render_copy_link
            is LinkCopy.File -> R.string.render_copy_path
        }
        ActionRow(RowTexts(stringResource(main)), { choose { choices.onCopy(copied.main) } })
        (copied as? LinkCopy.File)?.relative?.let { relative ->
            val copyRelative = { choose { choices.onCopy(relative) } }
            ActionRow(RowTexts(stringResource(R.string.render_copy_relative_path)), copyRelative)
        }
    }
}

/** Both ends of a target say where it leads, so a long one is cut in the middle. */
private fun shortened(target: String): String = if (target.length <= TITLE_CHARS) {
    target
} else {
    target.take(TITLE_CHARS / 2) + "\u2026" + target.takeLast(TITLE_CHARS / 2)
}
