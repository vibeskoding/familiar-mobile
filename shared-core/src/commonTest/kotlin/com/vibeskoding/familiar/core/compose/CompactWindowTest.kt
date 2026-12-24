package com.vibeskoding.familiar.core.compose

import kotlin.test.Test
import kotlin.test.assertEquals

class CompactWindowTest {
    private fun tokens(count: Long) = WindowSize.Valid(CompactWindow.Tokens(count))

    private fun refused(problem: WindowProblem) = WindowSize.Invalid(problem)

    @Test
    fun readsASizeAsTheProgramDoes() {
        val sizes = mapOf(
            "auto" to WindowSize.Valid(CompactWindow.Auto),
            " AUTO " to WindowSize.Valid(CompactWindow.Auto),
            "100000" to tokens(100_000),
            "250,000" to tokens(250_000),
            "500k" to tokens(500_000),
            "500 K" to tokens(500_000),
            "1.5M" to tokens(1_500_000),
            "1.1M" to tokens(1_100_000),
            "0.1M" to tokens(100_000),
            "000250k" to tokens(250_000),
            "1000000000" to tokens(1_000_000_000),
        )

        for ((typed, size) in sizes) assertEquals(size, windowSizeOf(typed), typed)
    }

    @Test
    fun refusesWhatIsNoSize() {
        val sizes = mapOf(
            "" to WindowProblem.Empty,
            "  " to WindowProblem.Empty,
            "99999" to WindowProblem.TooSmall,
            "0.09M" to WindowProblem.TooSmall,
            "400" to WindowProblem.TooSmall,
            "1000000001" to WindowProblem.TooLarge,
            "9999999999999999999999M" to WindowProblem.TooLarge,
            "5e5" to WindowProblem.NotANumber,
            "-200k" to WindowProblem.NotANumber,
            "200k tokens" to WindowProblem.NotANumber,
            "100000.5" to WindowProblem.NotANumber,
            "\u0662\u0660\u0660k" to WindowProblem.NotANumber,
            "200k\n/clear" to WindowProblem.NotANumber,
        )

        for ((typed, problem) in sizes) assertEquals(refused(problem), windowSizeOf(typed), typed)
    }

    @Test
    fun typesTheShortForm() {
        val commands = COMPACT_WINDOW_PRESETS.map(::autocompactCommandOf)

        assertEquals(
            listOf("auto", "200k", "400k", "600k", "1M").map { "/autocompact $it" },
            commands,
        )
        assertEquals("/autocompact 1500k", autocompactCommandOf(CompactWindow.Tokens(1_500_000)))
        assertEquals("/autocompact 123456", autocompactCommandOf(CompactWindow.Tokens(123_456)))
    }
}
