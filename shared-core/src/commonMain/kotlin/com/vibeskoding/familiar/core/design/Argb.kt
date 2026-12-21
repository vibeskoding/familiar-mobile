package com.vibeskoding.familiar.core.design

import kotlin.jvm.JvmInline
import kotlin.math.pow

private const val CHANNEL_MASK = 0xFFL
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val ALPHA_SHIFT = 24
private const val CHANNEL_MAX = 255.0
private const val OPAQUE = 255

/** A colour as `0xAARRGGBB`. Kept as a plain number so Android and a later iOS binding read the same data. */
@JvmInline
public value class Argb(public val value: Long) {
    public val alpha: Int get() = channel(ALPHA_SHIFT)
    public val red: Int get() = channel(RED_SHIFT)
    public val green: Int get() = channel(GREEN_SHIFT)
    public val blue: Int get() = channel(0)

    /** True when the colour has no transparency. */
    public val isOpaque: Boolean get() = alpha == OPAQUE

    /** Lower-case `#rrggbb` for an opaque colour, `#rrggbbaa` otherwise; used by the brand guard and tests. */
    public fun toHex(): String {
        val rgb = listOf(red, green, blue).joinToString(separator = "") { it.toString(HEX_RADIX).padStart(2, '0') }
        return if (isOpaque) "#$rgb" else "#$rgb${alpha.toString(HEX_RADIX).padStart(2, '0')}"
    }

    private fun channel(shift: Int): Int = ((value shr shift) and CHANNEL_MASK).toInt()

    public companion object {
        private const val HEX_RADIX = 16

        /** An opaque colour from `0xRRGGBB`. */
        public fun rgb(rgb: Long): Argb = Argb(rgb or (CHANNEL_MASK shl ALPHA_SHIFT))
    }
}

private const val LINEAR_THRESHOLD = 0.03928
private const val LINEAR_DIVISOR = 12.92
private const val GAMMA_OFFSET = 0.055
private const val GAMMA_SCALE = 1.055
private const val GAMMA = 2.4
private const val LUMA_RED = 0.2126
private const val LUMA_GREEN = 0.7152
private const val LUMA_BLUE = 0.0722
private const val CONTRAST_OFFSET = 0.05

private fun linear(channel: Int): Double {
    val c = channel / CHANNEL_MAX
    return if (c <= LINEAR_THRESHOLD) c / LINEAR_DIVISOR else ((c + GAMMA_OFFSET) / GAMMA_SCALE).pow(GAMMA)
}

/** WCAG 2.x relative luminance of an opaque colour, 0.0 (black) to 1.0 (white). */
public fun relativeLuminance(colour: Argb): Double {
    require(colour.isOpaque) { "Luminance is defined for opaque colours only" }
    return LUMA_RED * linear(colour.red) + LUMA_GREEN * linear(colour.green) + LUMA_BLUE * linear(colour.blue)
}

/** WCAG 2.x contrast ratio between two opaque colours, 1.0 to 21.0; symmetric in its arguments. */
public fun contrastRatio(a: Argb, b: Argb): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (maxOf(la, lb) + CONTRAST_OFFSET) / (minOf(la, lb) + CONTRAST_OFFSET)
}
