package com.vibeskoding.familiar.core.report

/** A key moves or grows a box by this part of the longer side of the picture. */
private const val STEPS_PER_SIDE = 50

/** A box that the keyboard adds takes this part of each side. */
private const val ADDED_PARTS = 4

/** A rectangle of a picture that is painted black, in pixels of the picture. */
public data class BlackoutBox(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * The boxes of one picture of [width] by [height] pixels (US-213.2). Every box lies inside the picture and covers at
 * least one pixel. A change gives a new value that [undo] can take back.
 */
public data class Blackout(
    val width: Int,
    val height: Int,
    val boxes: List<BlackoutBox> = emptyList(),
    private val before: List<List<BlackoutBox>> = emptyList(),
) {
    public val canUndo: Boolean get() = before.isNotEmpty()

    /** How far one key press moves or grows a box. */
    public val step: Int get() = maxOf(1, maxOf(width, height) / STEPS_PER_SIDE)

    /** The box between two corners of a drag, in any order; a drag that covers no pixel changes nothing. */
    public fun drag(fromX: Int, fromY: Int, toX: Int, toY: Int): Blackout {
        val left = minOf(fromX, toX).coerceIn(0, width)
        val top = minOf(fromY, toY).coerceIn(0, height)
        val right = maxOf(fromX, toX).coerceIn(0, width)
        val bottom = maxOf(fromY, toY).coerceIn(0, height)
        if (right == left || bottom == top) return this
        return changed(boxes + BlackoutBox(left, top, right - left, bottom - top))
    }

    /** A box in the middle of the picture, for a keyboard. */
    public fun addCentred(): Blackout {
        val wide = maxOf(1, width / ADDED_PARTS)
        val high = maxOf(1, height / ADDED_PARTS)
        val left = (width - wide) / 2
        val top = (height - high) / 2
        return drag(left, top, left + wide, top + high)
    }

    /** Moves the box at [index]; it stops at the edges. */
    public fun move(index: Int, right: Int, down: Int): Blackout = replace(index) { box ->
        box.copy(
            left = (box.left + right).coerceIn(0, width - box.width),
            top = (box.top + down).coerceIn(0, height - box.height),
        )
    }

    /** Makes the box at [index] wider and higher by the given amounts, which may be negative. */
    public fun resize(index: Int, wider: Int, higher: Int): Blackout = replace(index) { box ->
        box.copy(
            width = (box.width + wider).coerceIn(1, width - box.left),
            height = (box.height + higher).coerceIn(1, height - box.top),
        )
    }

    public fun remove(index: Int): Blackout =
        if (index in boxes.indices) changed(boxes.filterIndexed { at, _ -> at != index }) else this

    public fun undo(): Blackout = if (canUndo) copy(boxes = before.last(), before = before.dropLast(1)) else this

    private fun replace(index: Int, change: (BlackoutBox) -> BlackoutBox): Blackout {
        val box = boxes.getOrNull(index) ?: return this
        val next = change(box)
        return if (next == box) this else changed(boxes.mapIndexed { at, old -> if (at == index) next else old })
    }

    private fun changed(next: List<BlackoutBox>): Blackout = copy(boxes = next, before = before + listOf(boxes))
}
