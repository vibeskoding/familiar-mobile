package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.vibeskoding.familiar.app.presentation.chat.ChatRow
import com.vibeskoding.familiar.app.presentation.chat.Prompts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The item below the newest row: what the turn does now and what is on its way. */
internal const val END_KEY = "end"
private const val ITEMS_BELOW_ROWS = 1

/** The message of the person that the rows at the top belong to; [push] pixels of it are pushed out by the next one. */
internal data class PinnedPrompt(val row: Int, val push: Int)

/**
 * Where the reader is in the turns of a conversation, and how to move between them. The [list] is laid out from its
 * end: its item 0 is the lowest, and an item's offset is its distance from the lower edge.
 */
@Stable
internal class TurnScroll(val list: LazyListState, private val scope: CoroutineScope) {
    var rows: List<ChatRow> by mutableStateOf(emptyList())
        private set
    private var prompts by mutableStateOf(Prompts.of(emptyList()))

    /** Asks for the page before the first row. */
    private var loadOlder: () -> Unit = {}

    /** The height of each item that was on the screen, by its key. */
    private val heights = mutableMapOf<Any, Int>()

    fun show(rows: List<ChatRow>, loadOlder: () -> Unit) {
        this.loadOlder = loadOlder
        if (rows === this.rows) return
        this.rows = rows
        prompts = Prompts.of(rows)
    }

    /** The message whose start is above the upper edge, or `null`. O(log n) and one look at what is on the screen. */
    fun pinned(stripHeight: Int): PinnedPrompt? {
        val items = list.layoutInfo.visibleItemsInfo
        val top = items.lastOrNull { rowOf(it.index) in rows.indices } ?: return null
        // The row at the edge counts only when its own start is above it.
        val edge = if (topOf(top) < 0) rowOf(top.index) else rowOf(top.index) - 1
        return prompts.lastUpTo(edge)?.let { row ->
            val after = prompts.firstAfter(row)
            val next = items.find { rowOf(it.index) == after }
            PinnedPrompt(row, push = next?.let { (stripHeight - topOf(it)).coerceIn(0, stripHeight) } ?: 0)
        }
    }

    /** Remembers the heights of what is on the screen now. */
    fun measured(items: List<LazyListItemInfo>) = items.forEach { heights[it.key] = it.size }

    /**
     * Whether more than one screen lies below. An item that was never measured is one the reader jumped over, and that
     * is far. O(items on one screen).
     */
    val isFar: Boolean
        get() {
            val layout = list.layoutInfo
            val lowest = layout.visibleItemsInfo.firstOrNull() ?: return false
            var below = -lowest.offset
            var index = lowest.index - 1
            while (index >= 0 && below <= layout.viewportSize.height) {
                val height = heights[keyOf(index)] ?: return true
                below += height
                index--
            }
            return below > layout.viewportSize.height
        }

    private fun keyOf(index: Int): Any = rows.getOrNull(rowOf(index))?.key ?: END_KEY

    fun toLatest() {
        scope.launch { list.animateScrollToItem(0) }
    }

    /** Goes to the start of the message pinned now, or asks for older ones when there is none before this place. */
    fun toPrevious() {
        val row = pinned(stripHeight = 0)?.row
        if (row == null) loadOlder() else toStart(row)
    }

    /** Puts the start of [row] at the upper edge. */
    fun toStart(row: Int) {
        val index = rows.lastIndex - row + ITEMS_BELOW_ROWS
        scope.launch {
            val seen = itemAt(index)
            if (seen == null) list.scrollToItem(index)
            val item = seen ?: itemAt(index) ?: return@launch
            val distance = topOf(item).toFloat()
            // Positive is towards the start of the conversation, because the list grows upwards.
            if (seen == null) list.scrollBy(-distance) else list.animateScrollBy(-distance)
        }
    }

    private fun itemAt(index: Int) = list.layoutInfo.visibleItemsInfo.find { it.index == index }

    private fun rowOf(index: Int): Int = rows.lastIndex - index + ITEMS_BELOW_ROWS

    /** How far the start of [item] is below the upper edge. */
    private fun topOf(item: LazyListItemInfo): Int = list.layoutInfo.viewportEndOffset - item.offset - item.size
}

@Composable
internal fun rememberTurnScroll(): TurnScroll {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    return remember(list, scope) { TurnScroll(list, scope) }
}
