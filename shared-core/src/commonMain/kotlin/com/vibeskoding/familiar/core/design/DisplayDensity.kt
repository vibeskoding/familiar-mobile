package com.vibeskoding.familiar.core.design

/** How much room the app gives its content. The person chooses it, and the theme hands it to every screen. */
public enum class DisplayDensity {
    /** The measured values of the accepted prototype. */
    Compact,

    /** More room around the same text; what a new phone starts with. */
    Normal,
}

/** One length for each [DisplayDensity]. The binding of a platform picks the one of the theme. */
public data class DensityDp(val compact: Dp, val normal: Dp) {
    public fun at(density: DisplayDensity): Dp = when (density) {
        DisplayDensity.Compact -> compact
        DisplayDensity.Normal -> normal
    }

    /** This length and one that is the same at every density. */
    public operator fun plus(other: Dp): DensityDp = DensityDp(compact + other, normal + other)

    public operator fun plus(other: DensityDp): DensityDp = DensityDp(compact + other.compact, normal + other.normal)

    public companion object {
        /** Whole-number dp lengths. */
        public fun of(compact: Int, normal: Int): DensityDp = DensityDp(Dp.of(compact), Dp.of(normal))
    }
}
