package com.vibeskoding.familiar.core.design

import kotlin.jvm.JvmInline

/** Density-independent length in dp. Platform bindings convert it to their own unit; no literal lives in a screen. */
@JvmInline
public value class Dp(public val value: Float) : Comparable<Dp> {
    public operator fun plus(other: Dp): Dp = Dp(value + other.value)

    public operator fun minus(other: Dp): Dp = Dp(value - other.value)

    public operator fun times(share: Float): Dp = Dp(value * share)

    public operator fun div(parts: Float): Dp = Dp(value / parts)

    override fun compareTo(other: Dp): Int = value.compareTo(other.value)

    public companion object {
        /** A whole-number dp length. */
        public fun of(value: Int): Dp = Dp(value.toFloat())
    }
}

/** Scalable text size in sp. */
@JvmInline
public value class Sp(public val value: Float)

/** Duration in milliseconds. A reduced-motion variant of every duration token is [Millis.ZERO]. */
@JvmInline
public value class Millis(public val value: Long) {
    public companion object {
        /** No motion. */
        public val ZERO: Millis = Millis(0L)
    }
}
