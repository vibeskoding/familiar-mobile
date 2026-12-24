package com.vibeskoding.familiar.app.ui.chat

/** How many lines of a pinned message show, closed and open; fewer in a low window (US-140.5). */
internal data class StripLines(val closed: Int, val open: Int)

internal val TALL_WINDOW_STRIP = StripLines(closed = 2, open = 6)
internal val LOW_WINDOW_STRIP = StripLines(closed = 1, open = 3)
