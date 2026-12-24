package com.vibeskoding.familiar.core.layout

import com.vibeskoding.familiar.core.design.Dp

/** The width of the window the app is drawn in, never of the device (Android window size classes). */
public enum class WidthClass(private val from: Dp) {
    /** A phone in portrait, or a narrow split. */
    Compact(Dp.of(0)),

    /** A small tablet in portrait, or an open foldable. */
    Medium(Dp.of(MEDIUM_FROM_DP)),

    /** A tablet in landscape, or a desktop window. */
    Expanded(Dp.of(EXPANDED_FROM_DP)),
    ;

    public companion object {
        /** The class of a window that is [width] wide. */
        public fun of(width: Dp): WidthClass = when {
            width.value >= Expanded.from.value -> Expanded
            width.value >= Medium.from.value -> Medium
            else -> Compact
        }
    }
}

private const val MEDIUM_FROM_DP = 600
private const val EXPANDED_FROM_DP = 840
