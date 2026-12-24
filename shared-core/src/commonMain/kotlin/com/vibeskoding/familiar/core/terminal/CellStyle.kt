package com.vibeskoding.familiar.core.terminal

/** A colour of a cell: the terminal's own, one of the 256 of its palette, or one given by its parts. */
internal sealed interface CellColour {
    data object Default : CellColour

    data class Palette(val index: Int) : CellColour

    data class Rgb(val red: Int, val green: Int, val blue: Int) : CellColour
}

/** How a character is drawn, as far as a reader of the screen needs it. */
internal data class CellStyle(
    val foreground: CellColour = CellColour.Default,
    val background: CellColour = CellColour.Default,
    val isInverse: Boolean = false,
    val isDim: Boolean = false,
    val isHidden: Boolean = false,
) {
    companion object {
        val PLAIN: CellStyle = CellStyle()
    }
}

private const val DIM_ON = 2
private const val INVERSE_ON = 7
private const val HIDDEN_ON = 8
private const val DIM_OFF = 22
private const val INVERSE_OFF = 27
private const val HIDDEN_OFF = 28
private const val FOREGROUND_FIRST = 30
private const val FOREGROUND_LAST = 37
private const val FOREGROUND_CUSTOM = 38
private const val FOREGROUND_DEFAULT = 39
private const val BACKGROUND_FIRST = 40
private const val BACKGROUND_LAST = 47
private const val BACKGROUND_CUSTOM = 48
private const val BACKGROUND_DEFAULT = 49
private const val BRIGHT_FOREGROUND_FIRST = 90
private const val BRIGHT_FOREGROUND_LAST = 97
private const val BRIGHT_BACKGROUND_FIRST = 100
private const val BRIGHT_BACKGROUND_LAST = 107
private const val BRIGHT_OFFSET = 8
private const val CUSTOM_PALETTE = 5
private const val CUSTOM_RGB = 2
private const val RGB_PARTS = 3
private const val COLOUR_MAX = 255

/** This style after a "select graphic rendition" function with [parameters]. O(n) in their length. */
internal fun CellStyle.after(parameters: String): CellStyle {
    // A colour with sub-parameters (38:2::r:g:b) becomes the common form; the empty part names a colour space.
    val numbers = parameters.split(';').flatMap { part ->
        if (':' in part) part.split(':').filter { it.isNotEmpty() } else listOf(part)
    }.map { it.toIntOrNull() ?: 0 }
    var style = this
    var at = 0
    while (at < numbers.size) {
        val code = numbers[at]
        at += 1
        if (code == FOREGROUND_CUSTOM || code == BACKGROUND_CUSTOM) {
            val (colour, used) = customColour(numbers, at)
            at += used
            style = when {
                colour == null -> style
                code == FOREGROUND_CUSTOM -> style.copy(foreground = colour)
                else -> style.copy(background = colour)
            }
        } else {
            style = style.with(code)
        }
    }
    return style
}

private fun CellStyle.with(code: Int): CellStyle = when (code) {
    0 -> CellStyle.PLAIN
    DIM_ON -> copy(isDim = true)
    DIM_OFF -> copy(isDim = false)
    INVERSE_ON -> copy(isInverse = true)
    INVERSE_OFF -> copy(isInverse = false)
    HIDDEN_ON -> copy(isHidden = true)
    HIDDEN_OFF -> copy(isHidden = false)
    in FOREGROUND_FIRST..FOREGROUND_LAST -> copy(foreground = CellColour.Palette(code - FOREGROUND_FIRST))
    FOREGROUND_DEFAULT -> copy(foreground = CellColour.Default)
    in BACKGROUND_FIRST..BACKGROUND_LAST -> copy(background = CellColour.Palette(code - BACKGROUND_FIRST))
    BACKGROUND_DEFAULT -> copy(background = CellColour.Default)
    in BRIGHT_FOREGROUND_FIRST..BRIGHT_FOREGROUND_LAST -> copy(foreground = bright(code - BRIGHT_FOREGROUND_FIRST))
    in BRIGHT_BACKGROUND_FIRST..BRIGHT_BACKGROUND_LAST -> copy(background = bright(code - BRIGHT_BACKGROUND_FIRST))
    else -> this
}

private fun bright(index: Int) = CellColour.Palette(index + BRIGHT_OFFSET)

/** The colour whose kind is at [at], and how many numbers it took; no colour when it is cut short. */
private fun customColour(numbers: List<Int>, at: Int): Pair<CellColour?, Int> {
    val parts = numbers.drop(at + 1)
    return when (numbers.getOrNull(at)) {
        CUSTOM_PALETTE -> parts.firstOrNull()?.takeIf { it in 0..COLOUR_MAX }?.let(CellColour::Palette) to 2

        CUSTOM_RGB -> {
            val rgb = parts.take(RGB_PARTS).takeIf { it.size == RGB_PARTS }?.map { it.coerceIn(0, COLOUR_MAX) }
            rgb?.let { (red, green, blue) -> CellColour.Rgb(red, green, blue) } to 1 + RGB_PARTS
        }

        else -> null to 1
    }
}
