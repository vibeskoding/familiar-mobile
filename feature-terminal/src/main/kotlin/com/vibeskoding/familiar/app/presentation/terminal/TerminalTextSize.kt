package com.vibeskoding.familiar.app.presentation.terminal

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.design.Sp

/** The text sizes the person can pick, from the smallest to the largest; a step keeps the terminal running. */
@Immutable
class TerminalTextSize private constructor(private val step: Int, val size: Sp) {
    /** Whether there is a larger size. */
    val canGrow: Boolean get() = step < ALL.lastIndex

    /** Whether there is a smaller size. */
    val canShrink: Boolean get() = step > 0

    /** One step up, or the same at the largest. */
    fun larger(): TerminalTextSize = if (canGrow) ALL[step + 1] else this

    /** One step down, or the same at the smallest. */
    fun smaller(): TerminalTextSize = if (canShrink) ALL[step - 1] else this

    /** The size as it is stored; [of] reads it. */
    internal val key: String get() = size.value.toString()

    companion object {
        private val ALL = listOf(7f, 8f, 9f, 10f, 11f, 12f, 13f, 14f, 16f, 18f, 20f, 24f, 30f)
            .mapIndexed { step, size -> TerminalTextSize(step, Sp(size)) }
        private const val START_STEP = 5

        /** The size a terminal starts with. */
        val Default: TerminalTextSize = ALL[START_STEP]

        /** The size stored as [key], or [Default] for one that is not offered. */
        internal fun of(key: String): TerminalTextSize = ALL.find { it.key == key } ?: Default
    }
}
