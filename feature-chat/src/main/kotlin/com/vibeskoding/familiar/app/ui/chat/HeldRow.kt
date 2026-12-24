package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.vibeskoding.familiar.app.presentation.chat.ChatRow

/**
 * A row of [list] that stays where it is on the screen while it opens or closes, also near the end of the list and when
 * what it opens is drawn late (US-140.7).
 */
@Stable
internal class HeldRow(private val list: LazyListState) {
    /** Its [key], how far up its [top] is, its [size] and the height of the list, [room]. */
    private class Place(val key: String, val top: Int, val size: Int, val room: Int)

    private var place: Place? = null
    private var hasMoved = false

    /** The space under the list, so that a row near its end has room to stay where it was. */
    var spaceUnder by mutableIntStateOf(0)
        private set

    val isHolding: Boolean get() = place != null

    /**
     * Holds the row with [key] of [rows]; a "Show all" row goes away when it is tapped, so the row above it is held.
     * False when that row is not on the screen.
     */
    fun hold(rows: List<ChatRow>, key: String): Boolean {
        val row = rows.indexOfFirst { it.key == key }
        val kept = if (rows.getOrNull(row) is ChatRow.ShowAll) rows.getOrNull(row - 1)?.key else key
        val item = list.layoutInfo.visibleItemsInfo.find { it.key == kept }
        if (item != null) {
            val room = list.layoutInfo.viewportSize.height
            place = Place(item.key as String, top = item.offset + item.size, size = item.size, room = room)
        }
        return item != null
    }

    /** The rows are others now: the space comes with them, before them it would only push the list up. */
    fun rowsChanged() {
        hasMoved = true
        place?.let { spaceUnder = it.room }
    }

    /** Puts the held row of [rows] back where it was; [indexOf] is where the list has a row. */
    fun keep(rows: List<ChatRow>, indexOf: (Int) -> Int) {
        val kept = place.takeIf { hasMoved }
        hasMoved = false
        if (kept == null) return
        val row = rows.indexOfFirst { it.key == kept.key }
        if (row < 0) release() else list.requestScrollToItem(indexOf(row), kept.size - kept.top)
    }

    /** The reader moves on: nothing is held any more, and the space under the list goes. */
    fun release() {
        place = null
        spaceUnder = 0
    }
}
