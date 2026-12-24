package com.vibeskoding.familiar.core.layout

import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.WindowTokens

/** The width of the window the app is drawn in, never of the device (Android window size classes). */
public enum class WidthClass(private val from: Dp) {
    /** A phone in portrait, or a narrow split. */
    Compact(WindowTokens.compactMin),

    /** A small tablet in portrait, or an open foldable. */
    Medium(WindowTokens.mediumMin),

    /** A tablet in landscape, or a desktop window. */
    Expanded(WindowTokens.expandedMin),

    /** A large tablet, or a maximised desktop window. */
    Large(WindowTokens.largeMin),
    ;

    public companion object {
        /** The class of a window that is [width] wide. */
        public fun of(width: Dp): WidthClass = entries.last { width >= it.from || it == Compact }
    }
}
