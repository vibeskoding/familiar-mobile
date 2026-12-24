package com.vibeskoding.familiar.core.render

import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.contrastRatio
import com.vibeskoding.familiar.core.terminal.CellColour

/** The 16 named colours of a terminal: the values of VS Code's dark theme (MIT). A view makes them readable. */
private val NAMED = listOf<Long>(
    0x000000, 0xCD3131, 0x0DBC79, 0xE5E510, 0x2472C8, 0xBC3FBC, 0x11A8CD, 0xE5E5E5,
    0x666666, 0xF14C4C, 0x23D18B, 0xF5F543, 0x3B8EEA, 0xD670D6, 0x29B8DB, 0xFFFFFF,
).map(Argb::rgb)

/** After the named colours the palette has a cube of 6 x 6 x 6 colours and then a ramp of greys. */
private val CUBE_LEVELS = listOf(0, 95, 135, 175, 215, 255)
private const val GREY_FIRST = 232
private const val GREY_DARKEST = 8
private const val GREY_STEP = 10
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8

/** Contrast that WCAG 2.2 AA asks of text (US-204.1). */
private const val READABLE = 4.5
private const val MIX_STEPS = 10
private val BLACK = Argb.rgb(0x000000)
private val WHITE = Argb.rgb(0xFFFFFF)

/** The colour itself, or `null` for the terminal's own. */
internal fun CellColour.toArgb(): Argb? = when (this) {
    CellColour.Default -> null
    is CellColour.Palette -> paletteColour(index)
    is CellColour.Rgb -> colourOf(red, green, blue)
}

private fun paletteColour(index: Int): Argb {
    val cube = index - NAMED.size
    val side = CUBE_LEVELS.size
    return when {
        cube < 0 -> NAMED[index]

        index >= GREY_FIRST -> (GREY_DARKEST + (index - GREY_FIRST) * GREY_STEP).let { colourOf(it, it, it) }

        else -> colourOf(
            CUBE_LEVELS[cube / (side * side)],
            CUBE_LEVELS[cube / side % side],
            CUBE_LEVELS[cube % side],
        )
    }
}

private fun colourOf(red: Int, green: Int, blue: Int): Argb =
    Argb.rgb((red.toLong() shl RED_SHIFT) or (green.toLong() shl GREEN_SHIFT) or blue.toLong())

/**
 * This colour as text on [background] (both opaque): itself when it is readable there, else mixed with as little
 * black or white as makes it so. O(1).
 */
public fun Argb.readableOn(background: Argb): Argb {
    val end = if (contrastRatio(BLACK, background) > contrastRatio(WHITE, background)) BLACK else WHITE
    return (0..MIX_STEPS).asSequence().map { mixed(end, it) }
        .firstOrNull { contrastRatio(it, background) >= READABLE } ?: end
}

/** This colour with [part] of [MIX_STEPS] parts of [other]. */
private fun Argb.mixed(other: Argb, part: Int): Argb {
    fun mix(own: Int, its: Int) = (own * (MIX_STEPS - part) + its * part) / MIX_STEPS
    return colourOf(mix(red, other.red), mix(green, other.green), mix(blue, other.blue))
}
