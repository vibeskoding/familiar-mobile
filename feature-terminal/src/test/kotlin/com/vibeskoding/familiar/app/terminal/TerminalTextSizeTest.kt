package com.vibeskoding.familiar.app.terminal

import com.vibeskoding.familiar.app.presentation.terminal.TerminalTextSize
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TerminalTextSizeTest {
    private val start = TerminalTextSize.Default

    @Test
    fun aStepUpAndDownIsTheSameSizeAgain() {
        assertTrue(start.larger().size.value > start.size.value)
        assertTrue(start.smaller().size.value < start.size.value)
        assertSame(start, start.larger().smaller())
    }

    @Test
    fun theStepsEndAtBothEnds() {
        val largest = walk { it.larger() }
        val smallest = walk { it.smaller() }
        assertFalse(largest.canGrow)
        assertTrue(largest.canShrink)
        assertFalse(smallest.canShrink)
        assertTrue(smallest.canGrow)
        assertEquals(listOf(7f, 30f), listOf(smallest.size.value, largest.size.value))
    }

    private fun walk(step: (TerminalTextSize) -> TerminalTextSize): TerminalTextSize {
        var at = start
        while (step(at) !== at) at = step(at)
        return at
    }
}
