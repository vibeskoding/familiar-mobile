package com.vibeskoding.familiar.core.layout

import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.PaneTokens
import com.vibeskoding.familiar.core.design.WindowTokens

/** How wide the session list beside a session is. */
public enum class SidebarMode(internal val width: Dp) {
    Open(PaneTokens.sidebar),

    /** Icons only. */
    Rail(PaneTokens.rail),
}

/** What the support pane shows, and the least width it needs beside the chat (DEC-71). */
public enum class SupportKind(internal val min: Dp) {
    Files(PaneTokens.supportMinFiles),
    Terminal(PaneTokens.supportMinTerminal),
}

/** What is open: nothing but the list, or a main pane with or without a support pane. */
public sealed interface OpenPanes {
    public data object ListOnly : OpenPanes

    public data class Main(val support: SupportKind? = null) : OpenPanes
}

/** Where each pane stands; null when it is not on the screen. [sidebar] is set when the list is beside the others. */
public data class ShellPanes(
    val list: Span?,
    val main: Span?,
    val support: Span?,
    val down: Span,
    val sidebar: SidebarMode? = null,
)

/**
 * The one rule for where the panes stand (DEC-69, DEC-71, DEC-102, LS-35); O(1).
 *
 * The list is a sidebar from 840 dp, or in the left half of a half-open book, when it keeps [listMin] (24 characters at
 * the person's text size). Below that one pane is shown at a time. A support pane stands beside the chat only when both
 * keep their least width; the sidebar becomes a rail when that makes the room, and else support replaces the chat. On a
 * table everything stays in the upper half, off the hinge.
 */
public fun shellPanes(window: WindowShape, open: OpenPanes, wanted: SidebarMode, listMin: Dp): ShellPanes {
    val down = window.fold?.takeIf { it.axis == FoldAxis.Horizontal }?.let { Span(START, it.hinge.start) }
        ?: window.area.down
    val hinge = window.fold?.takeIf { it.axis == FoldAxis.Vertical }?.hinge
    return when {
        hinge != null -> bookPanes(window, hinge, open, listMin).copy(down = down)

        window.width < WindowTokens.expandedMin || PaneTokens.sidebar < listMin ->
            onePane(window.area.across, open, down)

        else -> widePanes(window, open, wanted, down)
    }
}

private val START = Dp.of(0)

private fun onePane(at: Span, open: OpenPanes, down: Span): ShellPanes = when (open) {
    OpenPanes.ListOnly -> ShellPanes(list = at, main = null, support = null, down = down)
    is OpenPanes.Main -> mainOnly(at, open, down)
}

private fun mainOnly(at: Span, open: OpenPanes.Main, down: Span) = ShellPanes(
    list = null,
    main = at.takeIf { open.support == null },
    support = at.takeIf { open.support != null },
    down = down,
)

private fun bookPanes(window: WindowShape, hinge: Span, open: OpenPanes, listMin: Dp): ShellPanes {
    val left = Span(START, hinge.start)
    val right = Span(hinge.end, window.width)
    val whole = onePane(right, open, window.area.down)
    val support = (open as? OpenPanes.Main)?.support
    return when {
        support != null && left.size >= PaneTokens.chatMinBesidePane && right.size >= support.min ->
            whole.copy(main = left, support = right)

        left.size >= listMin && open is OpenPanes.Main -> whole.copy(list = left, sidebar = SidebarMode.Open)

        else -> whole
    }
}

private fun widePanes(window: WindowShape, open: OpenPanes, wanted: SidebarMode, down: Span): ShellPanes {
    val support = (open as? OpenPanes.Main)?.support
    val sidebar = if (support == null) wanted else modeWithRoom(window.width, support, wanted)
    val list = Span(START, sidebar.width)
    val rest = Span(sidebar.width, window.width)
    val beside = support?.takeIf { fitsBeside(rest.size, it) }
    val alone = when (open) {
        OpenPanes.ListOnly -> ShellPanes(list, rest, support = null, down)
        is OpenPanes.Main -> mainOnly(rest, open, down).copy(list = list)
    }
    if (beside == null) return alone.copy(sidebar = sidebar)
    val half = rest.size / 2f
    val width = maxOf(beside.min, minOf(half, rest.size - PaneTokens.chatMinBesidePane))
    val divider = rest.end - width
    return ShellPanes(list, Span(rest.start, divider), Span(divider, rest.end), down, sidebar)
}

/** The mode the person wants when the support pane fits beside it, or the rail when only that makes the room. */
private fun modeWithRoom(width: Dp, support: SupportKind, wanted: SidebarMode): SidebarMode =
    if (fitsBeside(width - wanted.width, support) || !fitsBeside(width - SidebarMode.Rail.width, support)) {
        wanted
    } else {
        SidebarMode.Rail
    }

private fun fitsBeside(width: Dp, support: SupportKind): Boolean = width >= PaneTokens.chatMinBesidePane + support.min
